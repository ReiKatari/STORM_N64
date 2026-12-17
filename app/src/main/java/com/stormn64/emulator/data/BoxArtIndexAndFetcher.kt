package com.stormn64.emulator.data

import android.content.Context
import android.util.Log
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.model.ArcadeTitleResolver
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwApiClient
import com.stormn64.emulator.sgw.SgwSmartDns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal object BoxArtIndexAndFetcher {
    private const val TAG = "BoxArtRepository"
    private val USER_AGENT: String
        get() = "STORM-N64/${BuildConfig.VERSION_NAME.trim()} (Android)"
    private const val FUZZY_MATCH_THRESHOLD = 0.58
    private const val NEGATIVE_404_TTL_MS = 10L * 60L * 1000L

    data class IndexEntry(
        val fileName: String,
        val normalized: String,
        val tokens: Set<String>,
        val regionScore: Int,
        val regionTags: Set<String>,
        val isSecondaryRelease: Boolean,
    )

    private val client = OkHttpClient.Builder()
        .dns(SgwSmartDns)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val indexMutexes = ConsoleSystem.entries.associateWith { Mutex() }
    private val indexCache = ConcurrentHashMap<ConsoleSystem, List<IndexEntry>>()
    private val exactIndexMultiMap = ConcurrentHashMap<ConsoleSystem, Map<String, MutableList<IndexEntry>>>()
    private val tokenInvertedIndex = ConcurrentHashMap<ConsoleSystem, Map<String, List<IndexEntry>>>()
    private val failedUrl404 = ConcurrentHashMap<String, Long>()

    fun clearNegativeCache() {
        failedUrl404.clear()
    }

    private fun assetNamesFor(system: ConsoleSystem): List<String> = when (system) {
        ConsoleSystem.N64DD -> listOf("boxart_index/n64dd.txt", "boxart_index/64dd.txt")
        ConsoleSystem.IQUE -> listOf("boxart_index/ique.txt", "boxart_index/n64.txt")
        ConsoleSystem.ALECK64 -> listOf("boxart_index/aleck64.txt", "boxart_index/n64.txt")
        ConsoleSystem.N64 -> listOf("boxart_index/n64.txt")
    }

    suspend fun ensureIndex(
        context: Context,
        system: ConsoleSystem,
    ): List<IndexEntry> {
        indexCache[system]?.let { if (it.isNotEmpty()) return it }
        val mutex = indexMutexes[system] ?: return emptyList()
        return mutex.withLock {
            indexCache[system]?.let { if (it.isNotEmpty()) return@withLock it }
            for (assetPath in assetNamesFor(system)) {
                val assetText = runCatching {
                    context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrNull()
                if (!assetText.isNullOrBlank()) {
                    return@withLock parseIndex(system, assetText)
                }
            }
            Log.w(TAG, "Bundled boxart index missing for $system")
            emptyList()
        }
    }

    private fun parseIndex(system: ConsoleSystem, raw: String): List<IndexEntry> {
        val exactMulti = HashMap<String, MutableList<IndexEntry>>(2048)
        val inverted = HashMap<String, MutableList<IndexEntry>>(4096)
        val entries = ArrayList<IndexEntry>(2048)
        val parenGroupRegex = Regex("""\(([^)]+)\)""")

        raw.lineSequence().forEach { line ->
            val fileName = line.trim()
            if (fileName.isEmpty() || !fileName.endsWith(".png", ignoreCase = true)) return@forEach

            val regionTags = LinkedHashSet<String>()
            for (m in parenGroupRegex.findAll(fileName)) {
                val inner = m.groupValues[1]
                for (token in inner.split(Regex("""[,/]+"""))) {
                    when (token.trim().uppercase(Locale.ROOT)) {
                        "USA" -> regionTags.add("USA")
                        "EUROPE" -> regionTags.add("EUROPE")
                        "JAPAN" -> regionTags.add("JAPAN")
                        "AUSTRALIA" -> regionTags.add("AUSTRALIA")
                        "WORLD" -> regionTags.add("WORLD")
                        "CHINA" -> regionTags.add("CHINA")
                    }
                }
            }

            val regionScore = when {
                fileName.contains("(USA, Europe", ignoreCase = true) -> 5
                "USA" in regionTags -> 4
                "WORLD" in regionTags -> 3
                "EUROPE" in regionTags -> 2
                "AUSTRALIA" in regionTags -> 2
                "JAPAN" in regionTags -> 1
                else -> 0
            }
            val isSecondary = fileName.contains("(Virtual Console", ignoreCase = true) ||
                fileName.contains("(Beta", ignoreCase = true) ||
                fileName.contains("(Proto", ignoreCase = true) ||
                fileName.contains("(Sample", ignoreCase = true) ||
                fileName.contains("(Demo", ignoreCase = true)

            val clean = fileName.removeSuffix(".png").substringBefore(" (").substringBefore(" [")
            val norm = normalize(clean)
            if (norm.isNotEmpty()) {
                val toks = norm.split(' ').filter { it.isNotEmpty() }.toSet()
                val entry = IndexEntry(
                    fileName = fileName,
                    normalized = norm,
                    tokens = toks,
                    regionScore = regionScore,
                    regionTags = regionTags,
                    isSecondaryRelease = isSecondary,
                )
                entries.add(entry)
                exactMulti.getOrPut(norm) { ArrayList(2) }.add(entry)
                for (tok in toks) {
                    if (tok.length >= 2) {
                        inverted.getOrPut(tok) { ArrayList(4) }.add(entry)
                    }
                }
            }
        }

        exactIndexMultiMap[system] = exactMulti
        tokenInvertedIndex[system] = inverted
        indexCache[system] = entries
        return entries
    }

    private fun regionMatchRank(entry: IndexEntry, preferredRegions: List<String>): Int {
        if (preferredRegions.isEmpty()) return 0
        if ("RUSSIA" in preferredRegions &&
            preferredRegions.none { it == "USA" || it == "EUROPE" || it == "JAPAN" || it == "AUSTRALIA" }
        ) {
            return when {
                "USA" in entry.regionTags -> 3
                "EUROPE" in entry.regionTags -> 2
                "WORLD" in entry.regionTags -> 1
                else -> 0
            }
        }
        val primary = preferredRegions.first()
        return when {
            entry.regionTags.size == 1 && entry.regionTags.first() == primary -> 5
            preferredRegions.all { it in entry.regionTags } -> 4
            entry.regionTags.any { it in preferredRegions } -> 3
            "WORLD" in entry.regionTags -> 2
            "WORLD" in preferredRegions -> 1
            else -> 0
        }
    }

    private fun compareEntriesByRegion(a: IndexEntry, b: IndexEntry, preferredRegions: List<String>): Int {
        val rankCmp = regionMatchRank(a, preferredRegions).compareTo(regionMatchRank(b, preferredRegions))
        if (rankCmp != 0) return rankCmp
        val primaryReleaseCmp = (!a.isSecondaryRelease).compareTo(!b.isSecondaryRelease)
        if (primaryReleaseCmp != 0) return primaryReleaseCmp
        return a.regionScore.compareTo(b.regionScore)
    }

    fun findBestMatch(
        candidates: List<String>,
        system: ConsoleSystem,
        entries: List<IndexEntry>,
        preferredRegions: List<String> = emptyList(),
    ): IndexEntry? {
        val exactMap = exactIndexMultiMap[system] ?: emptyMap()

        for (c in candidates) {
            val norm = normalize(c)
            if (norm.isEmpty()) continue
            val variants = exactMap[norm]
            if (!variants.isNullOrEmpty()) {
                return variants.maxWithOrNull { a, b -> compareEntriesByRegion(a, b, preferredRegions) }
            }
        }

        val inverted = tokenInvertedIndex[system]
        var best: IndexEntry? = null
        var bestComposite = 0.0
        var bestTitleScore = 0.0
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.length < 2) continue
            val tokens = norm.split(' ').filter { it.isNotEmpty() }
            if (tokens.isEmpty()) continue
            val tokenSet = tokens.toSet()

            val hitCounts = HashMap<IndexEntry, Int>(64)
            if (inverted != null) {
                for (tok in tokenSet) {
                    val bucket = inverted[tok] ?: continue
                    for (e in bucket) {
                        hitCounts[e] = (hitCounts[e] ?: 0) + 1
                    }
                }
            } else {
                for (e in entries) {
                    var count = 0
                    for (tok in tokenSet) {
                        if (tok in e.tokens) count++
                    }
                    if (count > 0) hitCounts[e] = count
                }
            }

            for ((e, interCount) in hitCounts) {
                val inter = interCount.toDouble()
                val union = (tokenSet.size + e.tokens.size - interCount).toDouble().coerceAtLeast(1.0)
                val jaccard = inter / union
                val contain = inter / minOf(tokenSet.size, e.tokens.size).toDouble()
                var titleScore = jaccard * 0.72 + contain * 0.28
                if (e.normalized.startsWith(norm) || norm.startsWith(e.normalized)) {
                    titleScore += 0.08
                }
                val regRank = regionMatchRank(e, preferredRegions)
                val composite = titleScore +
                    regRank * 0.05 +
                    (if (!e.isSecondaryRelease) 0.01 else 0.0) +
                    e.regionScore * 0.002

                if (composite > bestComposite) {
                    bestComposite = composite
                    bestTitleScore = titleScore
                    best = e
                }
            }
        }
        return if (bestTitleScore >= FUZZY_MATCH_THRESHOLD) best else null
    }

    suspend fun downloadImageToFile(
        url: String,
        outFile: File,
        httpClientOverride: OkHttpClient? = null,
    ): String? {
        val last404 = failedUrl404[url]
        if (last404 != null && (System.currentTimeMillis() - last404) < NEGATIVE_404_TTL_MS) {
            return null
        }
        val parent = outFile.parentFile ?: return null
        parent.mkdirs()
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val ua = if (host == "retroachievements.org" || host.endsWith(".retroachievements.org")) {
            RetroAchievementsClient.buildUserAgent()
        } else {
            USER_AGENT
        }
        val activeClient = httpClientOverride ?: if (
            host == "stormgamesworld.ru" || host.endsWith(".stormgamesworld.ru")
        ) {
            SgwApiClient.imageHttpClient
        } else {
            client
        }

        for (attempt in 0 until 3) {
            if (attempt > 0) delay(150L * attempt)
            val tmpFile = File(parent, "${outFile.name}.tmp_${System.nanoTime()}")
            var shouldRetry = false
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .build()
                activeClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    if (!resp.isSuccessful) {
                        if (code == 404 || code == 410) {
                            failedUrl404[url] = System.currentTimeMillis()
                        }
                        shouldRetry = code == 408 || code == 429 || code in 500..599
                        if (code == 429) {
                            val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, 10L)
                            if (retryAfterSec != null) delay(retryAfterSec * 1000L)
                        }
                        return@use
                    }
                    val bytes = resp.body?.bytes() ?: return@use
                    if (!isValidImageBytes(bytes)) return@use
                    FileOutputStream(tmpFile, false).use {
                        it.write(bytes)
                        it.flush()
                    }
                    if (outFile.exists() && !outFile.delete()) {
                        return@use
                    }
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.copyTo(outFile, overwrite = true)
                    }
                    if (outFile.isFile && outFile.length() > 128L) {
                        return outFile.absolutePath
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                shouldRetry = true
            } finally {
                if (tmpFile.exists()) runCatching { tmpFile.delete() }
            }
            if (!shouldRetry) break
        }
        return null
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 256) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
        return isPng || isJpg || isWebp
    }

    private val japanRomajiAliases: Map<String, List<String>> = mapOf(
        "sin and punishment" to listOf("tsumi to batsu hoshi no keishousha"),
        "animal crossing" to listOf("doubutsu no mori"),
        "doshin the giant" to listOf("kyojin no doshin 1"),
        "mystical ninja starring goemon" to listOf("ganbare goemon neo momoyama bakufu no odori"),
        "goemons great adventure" to listOf("ganbare goemon derodero douchuu obake tenkomori"),
        "wonder project j2" to listOf("wonder project j2 koruro no mori no jozet"),
        "bangai o" to listOf("bakuretsu muteki bangai o"),
        "chameleon twist" to listOf("chameleon twist"),
        "star fox 64" to listOf("star fox 64", "lylat wars"),
        "f zero x expansion kit" to listOf("f zero x expansion kit"),
        "mario artist paint studio" to listOf("mario artist paint studio"),
        "mario artist talent studio" to listOf("mario artist talent studio"),
        "mario artist polygon studio" to listOf("mario artist polygon studio"),
        "mario artist communication kit" to listOf("mario artist communication kit"),
        "custom robo" to listOf("custom robo"),
        "custom robo v2" to listOf("custom robo v2"),
        "dr mario 64" to listOf("dr mario 64"),
        "the legend of zelda ocarina of time" to listOf("zelda no densetsu toki no ocarina"),
        "the legend of zelda majoras mask" to listOf("zelda no densetsu mujura no kamen"),
        "super mario 64" to listOf("super mario 64"),
        "mario kart 64" to listOf("mario kart 64"),
        "paper mario" to listOf("mario story"),
        "super smash bros" to listOf("nintendo all star dai rantou smash brothers"),
        "kirby 64 the crystal shards" to listOf("hoshi no kirby 64"),
        "pokemon snap" to listOf("pokemon snap"),
        "pokemon stadium" to listOf("pokemon stadium 2"),
        "ogre battle 64 person of lordly caliber" to listOf("ogre battle 64"),
        "shiren the wanderer 2" to listOf("fushigi no dungeon fuurai no shiren 2"),
    )

    fun buildSgwTitleVariants(
        title: String,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = title.trim()
        if (raw.isEmpty()) return emptyList()
        val stripped = raw
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("_", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val res = LinkedHashSet<String>()
        if ("JAPAN" in preferredRegions) {
            val lookupKeys = listOf(normalize(stripped), normalize(raw)).filter { it.isNotBlank() }.distinct()
            for (key in lookupKeys) {
                japanRomajiAliases[key]?.forEach(res::add)
            }
        }
        if (stripped.isNotBlank()) {
            res.add(stripped)
            if (stripped.startsWith("The ", ignoreCase = true)) {
                val tail = stripped.drop(4)
                val colonIdx = tail.indexOf(':')
                if (colonIdx > 0) {
                    val mainPart = tail.substring(0, colonIdx).trim()
                    val subPart = tail.substring(colonIdx + 1).trim()
                    res.add("$mainPart, The - $subPart")
                }
                res.add("$tail, The")
            }
            if (stripped.contains(":")) {
                res.add(stripped.replace(": ", " - ").replace(":", " -"))
            }
            if (stripped.contains(" - ")) {
                res.add(stripped.substringBefore(" - ").trim())
            }
            val noVer = stripped.replace(
                Regex("""\b(v\d[\d.]*|rev\s*\d+|rus|eng|mod|m\.\s*rus|hack|patched|n64|64dd|ique|aleck64)\b""", RegexOption.IGNORE_CASE),
                " ",
            ).replace(Regex("""\s+"""), " ").trim()
            if (noVer.isNotBlank()) res.add(noVer)
        }
        res.add(raw)
        if (raw.contains(":")) {
            res.add(raw.replace(": ", " - ").replace(":", " -"))
        }
        return res.filter { it.isNotBlank() }
    }

    fun buildCandidates(
        rom: RomEntry,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = rom.fileName.substringBeforeLast('.')
        val res = LinkedHashSet<String>()
        ArcadeTitleResolver.resolveOrNull(raw)?.let { alias ->
            res.addAll(buildSgwTitleVariants(alias, preferredRegions))
        }
        res.addAll(buildSgwTitleVariants(raw, preferredRegions))
        if (rom.internalTitle.isNotBlank() && rom.internalTitle.length >= 3) {
            res.add(rom.internalTitle.trim())
        }
        return res.toList()
    }

    fun directProbeNames(rom: RomEntry, preferredRegions: List<String>): List<String> {
        val raw = rom.fileName.substringBeforeLast('.').trim()
        val alias = ArcadeTitleResolver.resolveOrNull(raw)
        val clean = (alias ?: raw).replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(":", " -")
        val out = LinkedHashSet<String>()
        out.add(raw)
        if (alias != null) out.add(alias)
        for (reg in preferredRegions) {
            when (reg) {
                "USA" -> {
                    out.add("$clean (USA)")
                    out.add("$clean (USA, Europe)")
                }
                "EUROPE" -> out.add("$clean (Europe)")
                "JAPAN" -> out.add("$clean (Japan)")
                "AUSTRALIA" -> out.add("$clean (Australia)")
                "WORLD" -> out.add("$clean (World)")
                "CHINA" -> out.add("$clean (China)")
            }
        }
        out.add("$clean (USA, Europe)")
        out.add("$clean (USA)")
        out.add("$clean (Europe)")
        out.add("$clean (World)")
        out.add("$clean (Japan)")
        return out.filter { it.isNotBlank() }
    }

    fun sanitizeLibretroFileName(name: String): String {
        val sb = StringBuilder(name.length)
        for (c in name) {
            sb.append(if (c in "&*/:`<>?\\|") '_' else c)
        }
        return sb.toString().trim()
    }

    fun sha1Hex24(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{M}+"""), "")
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("'", "")
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""\b(19\d\d|20\d\d)\b"""), " ")
            .replace(Regex("""\biii\b"""), "3")
            .replace(Regex("""\bii\b"""), "2")
            .replace(Regex("""\biv\b"""), "4")
            .replace(Regex("""\bvi\b"""), "6")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }

}
