package com.stormn64.emulator.netplay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.stormgames.n64.NativeCore
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit

enum class UnifiedMultiplayerMode(val index: Int, val relayModeName: String?) {
    LOCAL(0, null),
    LAN(1, null),
    INTERNET(2, "internet"),
    LOCAL_OVER_INTERNET(3, "local_over_internet"),
    ;

    companion object {
        fun fromIndex(idx: Int): UnifiedMultiplayerMode =
            entries.firstOrNull { it.index == idx } ?: LOCAL
    }
}

data class SgwRoomInfo(
    val code: String,
    val emulator: String,
    val platform: String,
    val mode: String,
    val gameTitle: String,
    val hostName: String,
    val playerCount: Int,
    val status: String,
)

data class RelayPacketData(
    val frame: Int,
    val channel: Int,
    val playerSlot: Int,
    val flags: Int,
    val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RelayPacketData) return false
        return frame == other.frame &&
            channel == other.channel &&
            playerSlot == other.playerSlot &&
            flags == other.flags &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var r = frame
        r = 31 * r + channel
        r = 31 * r + playerSlot
        r = 31 * r + flags
        r = 31 * r + payload.contentHashCode()
        return r
    }
}

data class PulledRelayPacket(
    val seq: Long,
    val senderId: String,
    val channel: String,
    val payloadBase64: String,
    val ts: Long,
)

data class RelayPullResponse(
    val latestSeq: Long,
    val playerCount: Int,
    val packets: List<PulledRelayPacket>,
    val serverTimeMs: Long,
)

data class SgwRoomSessionResult(
    val roomCode: String,
    val peerId: String,
    val playerSlot: Int,
    val mode: String,
    val gameTitle: String,
    val hostName: String,
    val latestSeq: Long,
)

data class OutboundRelayPacket(
    val channelName: String,
    val payloadBase64: String,
)

object NetplayRelayCodec {
    const val HEADER_BYTES = 8
    private val json = Json { ignoreUnknownKeys = true }

    fun encodePacketBase64(
        frame: Int,
        channel: Int,
        playerSlot: Int,
        flags: Int,
        payload: ByteArray,
    ): String {
        val buf = ByteArray(HEADER_BYTES + payload.size)
        buf[0] = ((frame ushr 24) and 0xFF).toByte()
        buf[1] = ((frame ushr 16) and 0xFF).toByte()
        buf[2] = ((frame ushr 8) and 0xFF).toByte()
        buf[3] = (frame and 0xFF).toByte()
        buf[4] = ((channel ushr 8) and 0xFF).toByte()
        buf[5] = (channel and 0xFF).toByte()
        buf[6] = (playerSlot and 0xFF).toByte()
        buf[7] = (flags and 0xFF).toByte()
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, buf, HEADER_BYTES, payload.size)
        }
        return Base64.getEncoder().encodeToString(buf)
    }

    fun decodePacketBase64(encoded: String): RelayPacketData? {
        val raw = runCatching { Base64.getDecoder().decode(encoded.trim()) }.getOrNull() ?: return null
        if (raw.size < HEADER_BYTES) return null
        val frame = ((raw[0].toInt() and 0xFF) shl 24) or
            ((raw[1].toInt() and 0xFF) shl 16) or
            ((raw[2].toInt() and 0xFF) shl 8) or
            (raw[3].toInt() and 0xFF)
        val channel = ((raw[4].toInt() and 0xFF) shl 8) or (raw[5].toInt() and 0xFF)
        val slot = raw[6].toInt() and 0xFF
        val flags = raw[7].toInt() and 0xFF
        val payload = if (raw.size > HEADER_BYTES) raw.copyOfRange(HEADER_BYTES, raw.size) else ByteArray(0)
        return RelayPacketData(frame, channel, slot, flags, payload)
    }

    fun buildCreateRoomJson(
        emulator: String,
        platform: String,
        mode: String,
        gameTitle: String,
        hostName: String,
        peerId: String,
        roomCode: String? = null,
    ): String = buildJsonObject {
        put("action", "CREATE_ROOM")
        put("emulator", emulator)
        put("platform", platform)
        put("mode", if (mode == "local_over_internet") "local_over_internet" else "internet")
        put("gameTitle", gameTitle)
        put("hostName", hostName)
        put("peerId", peerId)
        if (!roomCode.isNullOrBlank()) {
            put("roomCode", roomCode.trim().uppercase())
        }
    }.toString()

    fun buildListRoomsJson(emulator: String): String = buildJsonObject {
        put("action", "LIST_ROOMS")
        put("emulator", emulator)
    }.toString()

    fun buildJoinRoomJson(roomCode: String, peerId: String, peerName: String): String = buildJsonObject {
        put("action", "JOIN_ROOM")
        put("roomCode", roomCode.trim().uppercase())
        put("peerId", peerId)
        put("peerName", peerName)
    }.toString()

    fun buildHeartbeatJson(roomCode: String, peerId: String): String = buildJsonObject {
        put("action", "HEARTBEAT")
        put("roomCode", roomCode.trim().uppercase())
        put("peerId", peerId)
    }.toString()

    fun buildRelayPushJson(roomCode: String, peerId: String, packets: List<OutboundRelayPacket>): String = buildJsonObject {
        put("action", "RELAY_PUSH")
        put("roomCode", roomCode.trim().uppercase())
        put("peerId", peerId)
        put(
            "packets",
            buildJsonArray {
                packets.take(16).forEach { p ->
                    add(
                        buildJsonObject {
                            put("channel", p.channelName)
                            put("payload", p.payloadBase64)
                        },
                    )
                }
            },
        )
    }.toString()

    fun buildRelayPullJson(roomCode: String, peerId: String, afterSeq: Long): String = buildJsonObject {
        put("action", "RELAY_PULL")
        put("roomCode", roomCode.trim().uppercase())
        put("peerId", peerId)
        put("afterSeq", afterSeq)
    }.toString()

    fun buildCloseRoomJson(roomCode: String): String = buildJsonObject {
        put("action", "CLOSE_ROOM")
        put("roomCode", roomCode.trim().uppercase())
    }.toString()

    fun parseRoomList(jsonStr: String): List<SgwRoomInfo> {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return emptyList()
        val arr: JsonArray = root["rooms"]?.jsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            val code = obj["code"]?.jsonPrimitive?.content ?: return@mapNotNull null
            SgwRoomInfo(
                code = code,
                emulator = obj["emulator"]?.jsonPrimitive?.content ?: "",
                platform = obj["platform"]?.jsonPrimitive?.content ?: "",
                mode = obj["mode"]?.jsonPrimitive?.content ?: "internet",
                gameTitle = obj["gameTitle"]?.jsonPrimitive?.content ?: "",
                hostName = obj["hostName"]?.jsonPrimitive?.content ?: "",
                playerCount = obj["playerCount"]?.jsonPrimitive?.intOrNull ?: 1,
                status = obj["status"]?.jsonPrimitive?.content ?: "waiting",
            )
        }
    }

    fun parsePullResponse(jsonStr: String): RelayPullResponse {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull()
            ?: return RelayPullResponse(0L, 1, emptyList(), 0L)
        val latestSeq = root["latestSeq"]?.jsonPrimitive?.longOrNull ?: 0L
        val playerCount = root["playerCount"]?.jsonPrimitive?.intOrNull ?: 1
        val serverTimeMs = root["serverTimeMs"]?.jsonPrimitive?.longOrNull ?: 0L
        val pkts = root["packets"]?.jsonArray?.mapNotNull { el ->
            val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            val seq = obj["seq"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val payload = obj["payload"]?.jsonPrimitive?.content ?: return@mapNotNull null
            PulledRelayPacket(
                seq = seq,
                senderId = obj["senderId"]?.jsonPrimitive?.content ?: "",
                channel = obj["channel"]?.jsonPrimitive?.content ?: "input",
                payloadBase64 = payload,
                ts = obj["ts"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        } ?: emptyList()
        return RelayPullResponse(latestSeq, playerCount, pkts, serverTimeMs)
    }

    fun parseSessionResult(jsonStr: String, fallbackMode: String): SgwRoomSessionResult? {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return null
        if (root["success"]?.jsonPrimitive?.content != "true") return null
        val code = root["roomCode"]?.jsonPrimitive?.content ?: return null
        val peerId = root["peerId"]?.jsonPrimitive?.content ?: ""
        val slot = root["playerSlot"]?.jsonPrimitive?.intOrNull ?: 0
        return SgwRoomSessionResult(
            roomCode = code,
            peerId = peerId,
            playerSlot = slot,
            mode = root["mode"]?.jsonPrimitive?.content ?: fallbackMode,
            gameTitle = root["gameTitle"]?.jsonPrimitive?.content ?: "",
            hostName = root["hostName"]?.jsonPrimitive?.content ?: "",
            latestSeq = root["latestSeq"]?.jsonPrimitive?.longOrNull ?: 0L,
        )
    }

    fun parseErrorMessage(jsonStr: String): String? {
        val root = runCatching { json.parseToJsonElement(jsonStr).jsonObject }.getOrNull() ?: return null
        return root["error"]?.jsonPrimitive?.content
    }
}

class StormInternetRelayClient(
    private val endpointUrl: String = SGW_NETPLAY_API_URL,
    private val defaultEmulator: String = "N64",
) {
    companion object {
        const val SGW_NETPLAY_API_URL = "https://stormgamesworld.ru/api/emulator/netplay"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile var activeRoomCode: String = ""
        private set

    @Volatile var activePeerId: String = "peer-${UUID.randomUUID().toString().take(8)}"
        private set

    @Volatile var activePlayerSlot: Int = 0
        private set

    @Volatile var activeMode: String = "internet"
        private set

    @Volatile var lastSeq: Long = 0L
        private set

    @Volatile var lastPingMs: Int = 0
        private set

    private val outboundQueue = ConcurrentLinkedQueue<OutboundRelayPacket>()
    private var relayJob: Job? = null

    private suspend fun postJson(bodyJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(endpointUrl)
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = NetplayRelayCodec.parseErrorMessage(raw) ?: "HTTP ${resp.code}"
                    throw IllegalStateException(err)
                }
                raw
            }
        }
    }

    suspend fun createRoom(
        gameTitle: String,
        hostName: String,
        localOverInternet: Boolean,
        platform: String = defaultEmulator,
        customRoomCode: String? = null,
    ): Result<SgwRoomSessionResult> {
        val mode = if (localOverInternet) "local_over_internet" else "internet"
        val peerId = "host-${UUID.randomUUID().toString().take(8)}"
        val payload = NetplayRelayCodec.buildCreateRoomJson(
            emulator = defaultEmulator,
            platform = platform,
            mode = mode,
            gameTitle = gameTitle.ifBlank { "$defaultEmulator Session" },
            hostName = hostName.ifBlank { "Player 1" },
            peerId = peerId,
            roomCode = customRoomCode,
        )
        return postJson(payload).mapCatching { raw ->
            val res = NetplayRelayCodec.parseSessionResult(raw, mode)
                ?: throw IllegalStateException(NetplayRelayCodec.parseErrorMessage(raw) ?: "CREATE_ROOM failed")
            activeRoomCode = res.roomCode
            activePeerId = res.peerId.ifBlank { peerId }
            activePlayerSlot = res.playerSlot
            activeMode = res.mode
            lastSeq = res.latestSeq
            res
        }
    }

    suspend fun listRooms(emulator: String = defaultEmulator): Result<List<SgwRoomInfo>> {
        val payload = NetplayRelayCodec.buildListRoomsJson(emulator)
        return postJson(payload).map { raw -> NetplayRelayCodec.parseRoomList(raw) }
    }

    suspend fun joinRoom(roomCode: String, peerName: String = "Player 2"): Result<SgwRoomSessionResult> {
        val peerId = "guest-${UUID.randomUUID().toString().take(8)}"
        val payload = NetplayRelayCodec.buildJoinRoomJson(
            roomCode = roomCode,
            peerId = peerId,
            peerName = peerName.ifBlank { "Player 2" },
        )
        return postJson(payload).mapCatching { raw ->
            val res = NetplayRelayCodec.parseSessionResult(raw, "internet")
                ?: throw IllegalStateException(NetplayRelayCodec.parseErrorMessage(raw) ?: "JOIN_ROOM failed")
            activeRoomCode = res.roomCode
            activePeerId = res.peerId.ifBlank { peerId }
            activePlayerSlot = res.playerSlot
            activeMode = res.mode
            lastSeq = res.latestSeq
            res
        }
    }

    suspend fun heartbeat(): Result<Pair<Int, Long>> {
        val code = activeRoomCode
        if (code.isBlank()) return Result.failure(IllegalStateException("No active room"))
        val t0 = System.currentTimeMillis()
        val payload = NetplayRelayCodec.buildHeartbeatJson(code, activePeerId)
        return postJson(payload).map { raw ->
            lastPingMs = (System.currentTimeMillis() - t0).toInt().coerceAtLeast(1)
            val root = Json.parseToJsonElement(raw).jsonObject
            val players = root["playerCount"]?.jsonPrimitive?.intOrNull ?: 1
            val seq = root["latestSeq"]?.jsonPrimitive?.longOrNull ?: lastSeq
            players to seq
        }
    }

    fun enqueueRawPacket(
        rawPacket: ByteArray,
        channelName: String = if (activeMode == "local_over_internet") "link" else "input",
    ) {
        if (rawPacket.size < NetplayRelayCodec.HEADER_BYTES) return
        val b64 = Base64.getEncoder().encodeToString(rawPacket)
        outboundQueue.offer(OutboundRelayPacket(channelName, b64))
    }

    fun enqueueOutboundPacket(
        frame: Int,
        channel: Int,
        playerSlot: Int,
        flags: Int,
        payload: ByteArray,
        channelName: String = if (activeMode == "local_over_internet") "link" else "input",
    ) {
        val b64 = NetplayRelayCodec.encodePacketBase64(frame, channel, playerSlot, flags, payload)
        outboundQueue.offer(OutboundRelayPacket(channelName, b64))
    }

    suspend fun flushOutboundPackets(): Result<Long> {
        val code = activeRoomCode
        if (code.isBlank()) return Result.success(lastSeq)
        val batch = ArrayList<OutboundRelayPacket>(16)
        while (batch.size < 16) {
            val next = outboundQueue.poll() ?: break
            batch.add(next)
        }
        if (batch.isEmpty()) return Result.success(lastSeq)
        val payload = NetplayRelayCodec.buildRelayPushJson(code, activePeerId, batch)
        return postJson(payload).map { raw ->
            val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
            root?.get("latestSeq")?.jsonPrimitive?.longOrNull ?: lastSeq
        }
    }

    suspend fun pullPackets(nativeHandle: Long = 0L): Result<RelayPullResponse> {
        val code = activeRoomCode
        if (code.isBlank()) return Result.failure(IllegalStateException("No active room"))
        val t0 = System.currentTimeMillis()
        val payload = NetplayRelayCodec.buildRelayPullJson(code, activePeerId, lastSeq)
        return postJson(payload).map { raw ->
            lastPingMs = (System.currentTimeMillis() - t0).toInt().coerceAtLeast(1)
            val parsed = NetplayRelayCodec.parsePullResponse(raw)
            if (parsed.latestSeq > lastSeq) lastSeq = parsed.latestSeq
            parsed.packets.forEach { pkt ->
                if (pkt.seq > lastSeq) lastSeq = pkt.seq
                val decoded = NetplayRelayCodec.decodePacketBase64(pkt.payloadBase64)
                if (decoded != null && nativeHandle != 0L) {
                    NativeCore.nativeNetplayPushRelayPacket(
                        nativeHandle,
                        decoded.frame,
                        decoded.channel,
                        decoded.playerSlot,
                        decoded.flags,
                        decoded.payload,
                    )
                }
            }
            parsed
        }
    }

    suspend fun closeRoom(): Result<Unit> {
        val code = activeRoomCode
        if (code.isBlank()) return Result.success(Unit)
        val payload = NetplayRelayCodec.buildCloseRoomJson(code)
        activeRoomCode = ""
        outboundQueue.clear()
        return postJson(payload).map { Unit }
    }

    fun startRelayLoop(
        scope: CoroutineScope,
        nativeHandle: Long,
        onTelemetry: ((playerCount: Int, pingMs: Int) -> Unit)? = null,
    ) {
        relayJob?.cancel()
        relayJob = scope.launch(Dispatchers.IO) {
            var tick = 0
            while (isActive && activeRoomCode.isNotBlank()) {
                if (nativeHandle != 0L) {
                    for (i in 0 until 16) {
                        val raw = NativeCore.nativeNetplayPollOutboundPacket(nativeHandle) ?: break
                        enqueueRawPacket(raw)
                    }
                }
                flushOutboundPackets()
                val pull = pullPackets(nativeHandle)
                pull.onSuccess { resp ->
                    if (nativeHandle != 0L) {
                        NativeCore.nativeNetplaySetRelayInfo(nativeHandle, resp.playerCount, lastPingMs)
                    }
                    onTelemetry?.invoke(resp.playerCount, lastPingMs)
                }
                if (tick % 40 == 0) {
                    heartbeat().onSuccess { (players, _) ->
                        if (nativeHandle != 0L) {
                            NativeCore.nativeNetplaySetRelayInfo(nativeHandle, players, lastPingMs)
                        }
                        onTelemetry?.invoke(players, lastPingMs)
                    }
                }
                tick++
                delay(50L)
            }
        }
    }

    fun stopRelayLoop() {
        relayJob?.cancel()
        relayJob = null
        outboundQueue.clear()
        activeRoomCode = ""
    }
}
