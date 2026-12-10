package com.stormn64.emulator.netplay

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetplayRelayCodecTest {

    @Test
    fun base64PacketCodecRoundTripsHeaderAndPayload() {
        val payload = byteArrayOf(0x11, 0x22, 0x7F, -0x80, 0x00, 0x55)
        val encoded = NetplayRelayCodec.encodePacketBase64(
            frame = 123456,
            channel = 2,
            playerSlot = 1,
            flags = 0x05,
            payload = payload,
        )
        val decoded = NetplayRelayCodec.decodePacketBase64(encoded)
        assertNotNull(decoded)
        assertEquals(123456, decoded!!.frame)
        assertEquals(2, decoded.channel)
        assertEquals(1, decoded.playerSlot)
        assertEquals(0x05, decoded.flags)
        assertArrayEquals(payload, decoded.payload)
    }

    @Test
    fun base64PacketCodecRejectsCorruptOrShortData() {
        assertNull(NetplayRelayCodec.decodePacketBase64("not-valid-b64!!!"))
        assertNull(NetplayRelayCodec.decodePacketBase64("AQID")) // < 8-byte header
    }

    @Test
    fun jsonBuildersProduceExactSgwRelaySchemas() {
        val createJson = NetplayRelayCodec.buildCreateRoomJson(
            emulator = "N64",
            platform = "N64",
            mode = "local_over_internet",
            gameTitle = "Co-Op Test",
            hostName = "HostPlayer",
            peerId = "host-1234",
            roomCode = "ab12cd",
        )
        assertTrue(createJson.contains("\"action\":\"CREATE_ROOM\""))
        assertTrue(createJson.contains("\"emulator\":\"N64\""))
        assertTrue(createJson.contains("\"mode\":\"local_over_internet\""))
        assertTrue(createJson.contains("\"roomCode\":\"AB12CD\""))

        val listJson = NetplayRelayCodec.buildListRoomsJson("N64")
        assertTrue(listJson.contains("\"action\":\"LIST_ROOMS\""))

        val joinJson = NetplayRelayCodec.buildJoinRoomJson("ab12cd", "guest-9", "P2")
        assertTrue(joinJson.contains("\"action\":\"JOIN_ROOM\""))
        assertTrue(joinJson.contains("\"roomCode\":\"AB12CD\""))

        val hbJson = NetplayRelayCodec.buildHeartbeatJson("AB12CD", "host-1234")
        assertTrue(hbJson.contains("\"action\":\"HEARTBEAT\""))

        val pushJson = NetplayRelayCodec.buildRelayPushJson(
            "AB12CD",
            "host-1234",
            listOf(OutboundRelayPacket("link", "AAAA")),
        )
        assertTrue(pushJson.contains("\"action\":\"RELAY_PUSH\""))
        assertTrue(pushJson.contains("\"channel\":\"link\""))

        val pullJson = NetplayRelayCodec.buildRelayPullJson("AB12CD", "host-1234", 42L)
        assertTrue(pullJson.contains("\"action\":\"RELAY_PULL\""))
        assertTrue(pullJson.contains("\"afterSeq\":42"))

        val closeJson = NetplayRelayCodec.buildCloseRoomJson("AB12CD")
        assertTrue(closeJson.contains("\"action\":\"CLOSE_ROOM\""))
    }

    @Test
    fun parseRoomListAndPullResponseAnd4ModeSwitching() {
        assertEquals(UnifiedMultiplayerMode.LOCAL, UnifiedMultiplayerMode.fromIndex(0))
        assertEquals(UnifiedMultiplayerMode.LAN, UnifiedMultiplayerMode.fromIndex(1))
        assertEquals(UnifiedMultiplayerMode.INTERNET, UnifiedMultiplayerMode.fromIndex(2))
        assertEquals(UnifiedMultiplayerMode.LOCAL_OVER_INTERNET, UnifiedMultiplayerMode.fromIndex(3))
        assertEquals("internet", UnifiedMultiplayerMode.INTERNET.relayModeName)
        assertEquals("local_over_internet", UnifiedMultiplayerMode.LOCAL_OVER_INTERNET.relayModeName)

        val roomsRaw = """{"success":true,"rooms":[{"code":"XYZ999","emulator":"N64","platform":"N64","mode":"internet","gameTitle":"Test","hostName":"Host","playerCount":2,"status":"connected"}]}"""
        val rooms = NetplayRelayCodec.parseRoomList(roomsRaw)
        assertEquals(1, rooms.size)
        assertEquals("XYZ999", rooms[0].code)
        assertEquals(2, rooms[0].playerCount)

        val b64 = NetplayRelayCodec.encodePacketBase64(77, 1, 1, 0, byteArrayOf(9, 8))
        val pullRaw = """{"success":true,"latestSeq":15,"playerCount":2,"serverTimeMs":999,"packets":[{"seq":15,"senderId":"guest-1","channel":"input","payload":"$b64","ts":998}]}"""
        val pulled = NetplayRelayCodec.parsePullResponse(pullRaw)
        assertEquals(15L, pulled.latestSeq)
        assertEquals(2, pulled.playerCount)
        assertEquals(1, pulled.packets.size)
        val pkt = NetplayRelayCodec.decodePacketBase64(pulled.packets[0].payloadBase64)
        assertNotNull(pkt)
        assertEquals(77, pkt!!.frame)
        assertArrayEquals(byteArrayOf(9, 8), pkt.payload)
    }
}
