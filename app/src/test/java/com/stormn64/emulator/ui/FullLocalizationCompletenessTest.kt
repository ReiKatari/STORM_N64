package com.stormn64.emulator.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Enforces 100% full 12-language localization completeness across Android XML,
 * Android Kotlin sources, Windows N64Loc.cs, Windows C# UI/Core, and Windows Installer.
 */
class FullLocalizationCompletenessTest {

    private val forbiddenDashes = listOf('\u2014', '\u2013', '\u2012', '\u2015')
    private val expectedAndroidDirs = listOf(
        "values",
        "values-b+es",
        "values-b+fr",
        "values-b+hi",
        "values-b+id",
        "values-b+it",
        "values-b+pt+BR",
        "values-b+ru",
        "values-b+zh+Hans",
        "values-de",
        "values-ja",
        "values-ko",
    )
    private val expectedWindowsLangs = listOf("ru", "en", "de", "fr", "es", "it", "pt", "ja", "zh", "ko", "hi", "id")

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM N64 repository root from ${File(".").canonicalPath}")
    }

    private fun parseStringsDir(dir: File): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith("strings") && f.extension == "xml" }
            ?.sortedBy { it.name }
            ?: emptyList()
        files.forEach { file ->
            val raw = file.readText(Charsets.UTF_8)
            forbiddenDashes.forEach { ch ->
                assertFalse("Forbidden dash in ${dir.name}/${file.name}", raw.contains(ch))
            }
            val part = parseStringsXml(file)
            part.forEach { (k, v) ->
                assertFalse("Duplicate XML string key '$k' across ${dir.name}/${file.name}", map.containsKey(k))
                map[k] = v
            }
        }
        return map
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as org.w3c.dom.Element
            val name = el.getAttribute("name")
            assertFalse("Duplicate XML string key '$name' in ${file.path}", map.containsKey(name))
            map[name] = el.textContent ?: ""
        }
        return map
    }

    @Test
    fun androidHas11CompleteLocalesAndValidManifestLocaleConfig() {
        val root = resolveRepoRoot()
        val resDir = File(root, "app/src/main/res")
        val dirs = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") }
            ?.map { it.name }?.sorted() ?: emptyList()
        assertEquals(expectedAndroidDirs, dirs)

        val localeConfig = File(root, "app/src/main/res/xml/locales_config.xml")
        assertTrue("Missing res/xml/locales_config.xml", localeConfig.isFile)
        val lcXml = localeConfig.readText(Charsets.UTF_8)
        listOf("en", "ru", "de", "fr", "es", "it", "pt-BR", "ja", "zh-Hans", "ko", "hi", "id").forEach { tag ->
            assertTrue("Missing <locale android:name=\"$tag\"/> in locales_config.xml", lcXml.contains("android:name=\"$tag\""))
        }

        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("Manifest must declare android:localeConfig", manifest.contains("android:localeConfig=\"@xml/locales_config\""))

        val baseMap = parseStringsDir(File(resDir, "values"))
        assertTrue("Expected >= 1000 Android base strings", baseMap.size >= 1000)

        val usedKeys = mutableSetOf<String>()
        val keyRegex = Regex("""R\.string\.([A-Za-z0-9_]+)""")
        File(root, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                keyRegex.findAll(file.readText(Charsets.UTF_8)).forEach { m ->
                    usedKeys += m.groupValues[1]
                }
            }

        val fmtSpecRegex = Regex("""%\d*\$?[sdfoxegc]""")
        val nonTranslatableRegex = Regex(
            """(?:%\d*\$?[sdfoxegcbahnt]|https?://\S+|\b(?:N64|64DD|iQue|Aleck\s*64|SNES|NES|GBA|GBC|GB|DS|FPS|Hz|kHz|MHz|ms|MB|KB|PB|USB|OTG|HDMI|Bluetooth|Wi-?Fi|Vulkan|OpenGL|GLES|Adreno|Turnip|Mesa|Qualcomm|ARM|NEON|SSE2|FSR|RCAS|EASU|xBRZ|LCD|CRT|OLED|NTSC|PAL|RGB|BGR|PNG|JPG|ZIP|7Z|RAR|CHD|IPS|UPS|BPS|ROM|BIOS|SRAM|EEPROM|RAM|CPU|GPU|PPU|APU|DSP|RDP|RSP|RDRAM|VIP|Mupen64Plus|GLideN64|ParaLLEl-RDP|Angrylion|CXD4|librashader|Oboe|rcheevos|RetroArch|RetroAchievements|GitHub|Discord|JSON|XML|API|UI|HUD|SDK|OK|Auto|Off|On|Pro|Max|Ultra|Lite|STORM\s*(?:N64|SNES|NES|DS|DRIVER|GAMES\s*WORLD|AURORA|STYLE|SOLAR|CYBER|OBSIDIAN)|A/B|L/R|C-Up|C-Down|C-Left|C-Right|D-Pad)\b)""",
            RegexOption.IGNORE_CASE,
        )
        val comparableBase = baseMap.filter { (k, v) ->
            if (k == "app_name" || k == "app_version" || v.isBlank()) return@filter false
            val stripped = nonTranslatableRegex.replace(v.trim(), "")
            Regex("""[A-Za-z]+""").findAll(stripped).sumOf { it.value.length } >= 4
        }
        val forbiddenLeakTokens = listOf(
            "FAMICOM",
            "DENDY",
            "PLAYCHOICE",
            "Four Score",
            "8-Sprite Limit",
            "Front Loader",
            "Steepler",
            "STORM CORE",
            "STORM COMPILER",
            "STORM NES",
            "STORM GBCA",
            "STORM SNES",
            "12.0.0",
        )

        dirs.forEach { dirName ->
            val map = parseStringsDir(File(resDir, dirName))
            assertEquals("Key parity mismatch in $dirName", baseMap.keys, map.keys)
            assertFalse("Beta update channel must not exist in $dirName", map.containsKey("update_channel_beta"))
            assertEquals("library_filter_ra must be RetroAchievements in $dirName", "RetroAchievements", map["library_filter_ra"])

            map.forEach { (k, v) ->
                assertTrue("Empty string '$k' in $dirName", v.isNotBlank())
                forbiddenDashes.forEach { ch ->
                    assertFalse("Forbidden dash in $dirName/$k", v.contains(ch))
                }
                forbiddenLeakTokens.forEach { leak ->
                    if ((leak == "STORM COMPILER" || leak == "STORM CORE") && (k.contains("compiler") || k.contains("core"))) return@forEach
                    assertFalse("Foreign leak '$leak' in $dirName/$k: $v", v.contains(leak, ignoreCase = true))
                }
                if (dirName != "values" && k != "ra_hardcore_blocked_overclock") {
                    val enSpecs = fmtSpecRegex.findAll(baseMap.getValue(k)).map { it.value }.sorted().toList()
                    val locSpecs = fmtSpecRegex.findAll(v).map { it.value }.sorted().toList()
                    assertEquals("Format specifier mismatch for '$k' in $dirName", enSpecs, locSpecs)
                }
            }

            if (dirName != "values") {
                val sameCount = comparableBase.count { (k, enVal) -> map[k]?.trim() == enVal.trim() }
                val ratio = sameCount.toDouble() / comparableBase.size.toDouble()
                assertTrue(
                    "Untranslated ratio in $dirName is ${(ratio * 100.0)}%, expected <= 12.0% ($sameCount/${comparableBase.size})",
                    ratio <= 0.12,
                )
            }

            val missingUsed = usedKeys - map.keys
            assertTrue("Missing R.string keys in $dirName: $missingUsed", missingUsed.isEmpty())
        }
    }

    @Test
    fun androidKotlinHasNoBilingualRuEnTablesAndNoHardcodedCyrillicUiStrings() {
        val root = resolveRepoRoot()
        listOf(
            "app/src/main/java/com/stormn64/emulator/ui/emulator/skin/ConsoleSkinOverlayView.kt",
            "app/src/main/java/com/stormn64/emulator/ui/emulator/overlay/ButtonThemeManager.kt",
            "app/src/main/java/com/stormn64/emulator/ui/theme/WatermelonColors.kt",
        ).forEach { rel ->
            val txt = File(root, rel).readText(Charsets.UTF_8)
            assertFalse("$rel must not contain labelRu", txt.contains("labelRu"))
            assertFalse("$rel must not contain labelEn", txt.contains("labelEn"))
        }

        val cyrillicQuoteRegex = Regex("\"([^\"\\n]*[А-Яа-яЁё][^\"\\n]*)\"")
        val allowedFiles = setOf(
            "SgwApiClient.kt",
            "SgwJsonParser.kt",
            "SgwVersionMatcher.kt",
            "SettingsComponents.kt",
            "RomBrowserScreen.kt",
            "RomGridCard.kt",
            "FastAlphabetIndexBar.kt",
        )
        val offenders = mutableListOf<String>()
        File(root, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                if (file.name in allowedFiles) return@forEach
                file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                    val s = line.trim()
                    if (s.startsWith("//") || s.startsWith("*")) return@forEachIndexed
                    cyrillicQuoteRegex.findAll(s).forEach { m ->
                        val lit = m.groupValues[1]
                        if (lit !in setOf("Русский", "А-Я", "русский", "английск")) {
                            offenders += "${file.name}:${idx + 1}: $lit"
                        }
                    }
                }
            }
        assertTrue("Unexpected hardcoded Cyrillic literals in Android UI/services: $offenders", offenders.isEmpty())

        val winAllowedFiles = setOf(
            "N64Loc.cs",
            "AuroraLocalizationService.cs",
            "SgwCatalogService.cs",
            "BentoWorkspaceView.cs",
            "StormUpdateModal.cs",
        )
        val winOffenders = mutableListOf<String>()
        File(root, "windows/src").walkTopDown()
            .filter {
                it.isFile && it.extension == "cs" &&
                    !it.invariantSeparatorsPath.contains("/bin/") &&
                    !it.invariantSeparatorsPath.contains("/obj/") &&
                    it.name !in winAllowedFiles
            }
            .forEach { file ->
                file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                    val s = line.trim()
                    if (s.startsWith("//") || s.startsWith("*")) return@forEachIndexed
                    cyrillicQuoteRegex.findAll(s).forEach { m ->
                        val lit = m.groupValues[1]
                        if (lit !in setOf("Русский", "А-Я")) {
                            winOffenders += "${file.name}:${idx + 1}: $lit"
                        }
                    }
                }
            }
        assertTrue("Unexpected hardcoded Cyrillic literals in Windows C# UI/Core: $winOffenders", winOffenders.isEmpty())
    }

    @Test
    fun windowsN64LocHas11LanguagesWithFullParityAndNoMissingReferences() {
        val root = resolveRepoRoot()
        val locFile = File(root, "windows/src/StormN64.Core/Localization/N64Loc.cs")
        val locTxt = locFile.readText(Charsets.UTF_8)
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in N64Loc.cs", locTxt.contains(ch))
        }

        val langStart = Regex("^\\s*\\[\"([a-z]{2})\"\\]\\s*=\\s*new")
        val langEnd = Regex("^\\s*\\},?\\s*$")
        val entryRegex = Regex("^\\s*\\[\"([^\"]+)\"\\]\\s*=\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

        val blocks = LinkedHashMap<String, MutableMap<String, String>>()
        var curLang: String? = null
        locTxt.lines().forEach { line ->
            val ms = langStart.find(line)
            if (ms != null) {
                curLang = ms.groupValues[1]
                blocks[curLang!!] = LinkedHashMap()
                return@forEach
            }
            if (curLang != null) {
                if (langEnd.matches(line)) {
                    curLang = null
                    return@forEach
                }
                val me = entryRegex.find(line)
                if (me != null) {
                    val k = me.groupValues[1]
                    val v = me.groupValues[2]
                    assertFalse("Duplicate key '$k' in N64Loc[$curLang]", blocks[curLang]!!.containsKey(k))
                    assertTrue("Empty value for '$k' in N64Loc[$curLang]", v.isNotBlank())
                    blocks[curLang]!![k] = v
                }
            }
        }

        assertEquals(expectedWindowsLangs.toSet(), blocks.keys)
        val enKeys = blocks["en"]!!.keys
        assertTrue("Expected >= 600 Windows localization keys", enKeys.size >= 600)
        blocks.forEach { (lang, dict) ->
            assertEquals("Key parity mismatch in N64Loc[$lang]", enKeys, dict.keys)
        }

        val usedRegex = Regex("""N64Loc\.(?:T|Get|Format)\(\s*"([A-Za-z0-9_]+)"""")
        val missingRefs = mutableListOf<String>()
        File(root, "windows/src").walkTopDown()
            .filter {
                it.isFile && it.extension == "cs" &&
                    !it.invariantSeparatorsPath.contains("/bin/") &&
                    !it.invariantSeparatorsPath.contains("/obj/") &&
                    it.name != "N64Loc.cs"
            }
            .forEach { file ->
                usedRegex.findAll(file.readText(Charsets.UTF_8)).forEach { m ->
                    val k = m.groupValues[1]
                    if (k !in enKeys) {
                        missingRefs += "${file.name}:$k"
                    }
                }
            }
        assertTrue("Missing N64Loc keys referenced in C#: $missingRefs", missingRefs.isEmpty())
    }

    @Test
    fun windowsInstallerHas11LanguagesWithFullEntryParity() {
        val root = resolveRepoRoot()
        val instFile = File(root, "windows/installer/Program.cs")
        val lines = instFile.readLines(Charsets.UTF_8)
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in Program.cs", lines.any { it.contains(ch) })
        }

        val blockStart = Regex("^\\s*\\[\"([a-z]{2})\"\\]\\s*=\\s*new\\[\\]")
        val blockEnd = Regex("^\\s*\\},?\\s*$")
        val itemRegex = Regex("^\\s*(?:\\$)?\"((?:[^\"\\\\]|\\\\.)*)\"")

        val counts = LinkedHashMap<String, Int>()
        var cur: String? = null
        lines.forEach { line ->
            val ms = blockStart.find(line)
            if (ms != null) {
                cur = ms.groupValues[1]
                counts[cur!!] = 0
                return@forEach
            }
            if (cur != null) {
                if (blockEnd.matches(line)) {
                    cur = null
                    return@forEach
                }
                if (itemRegex.containsMatchIn(line)) {
                    counts[cur!!] = counts[cur!!]!! + 1
                }
            }
        }
        assertEquals(expectedWindowsLangs.toSet(), counts.keys)
        val distinctCounts = counts.values.toSet()
        assertEquals("Installer L10n arrays must all have identical size: $counts", 1, distinctCounts.size)
        assertTrue("Installer should have >= 39 localized entries per language", distinctCounts.first() >= 39)
    }
}
