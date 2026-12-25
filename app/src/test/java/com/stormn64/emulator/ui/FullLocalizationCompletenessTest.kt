package com.stormn64.emulator.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Enforces 100% full 12-language localization completeness across Android XML,
 * Android Kotlin sources, Windows Rust/WebView2 i18n.js, and Windows Installer.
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
    private val expectedWindowsLangs = listOf("de", "en", "es", "fr", "it", "pt-BR", "vi", "be", "ru", "uk", "ur", "ar", "hi", "bn", "ja", "zh")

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

        val winAllowedFiles = setOf("i18n.js", "guide.js", "tray.rs")
        val winOffenders = mutableListOf<String>()
        listOf(File(root, "windows/src"), File(root, "windows/ui")).forEach { dir ->
            dir.walkTopDown()
                .filter { it.isFile && it.extension in setOf("rs", "js") && it.name !in winAllowedFiles }
                .forEach { file ->
                    file.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                        val s = line.trim()
                        if (s.startsWith("//") || s.startsWith("*")) return@forEachIndexed
                        cyrillicQuoteRegex.findAll(s).forEach { m ->
                            val lit = m.groupValues[1]
                            if (lit !in setOf("Русский", "А-Я", "Беларуская", "Українська")) {
                                winOffenders += "${file.name}:${idx + 1}: $lit"
                            }
                        }
                    }
                }
        }
        assertTrue("Unexpected hardcoded Cyrillic literals in Windows Rust/JS: $winOffenders", winOffenders.isEmpty())
    }

    @Test
    fun windowsN64LocHas11LanguagesWithFullParityAndNoMissingReferences() {
        val root = resolveRepoRoot()
        val cargoTxt = File(root, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue("Cargo.toml version must be 1.3.20", cargoTxt.contains("version = \"1.3.20\""))
        val locFile = File(root, "windows/ui/i18n.js")
        val locTxt = locFile.readText(Charsets.UTF_8)
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in windows/ui/i18n.js", locTxt.contains(ch))
        }

        val langStart = Regex("^\\s*\"([a-z]{2}(?:-[A-Z]{2})?)\"\\s*:\\s*\\{\\s*$")
        val langEnd = Regex("^\\s*\\},?\\s*$")
        val entryRegex = Regex("^\\s*\"([^\"]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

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
                    assertFalse("Duplicate key '$k' in i18n[$curLang]", blocks[curLang]!!.containsKey(k))
                    assertTrue("Empty value for '$k' in i18n[$curLang]", v.isNotBlank())
                    blocks[curLang]!![k] = v
                }
            }
        }

        assertEquals(expectedWindowsLangs.toSet(), blocks.keys)
        val enKeys = blocks["en"]!!.keys
        assertTrue("Expected >= 250 Windows i18n keys", enKeys.size >= 250)
        blocks.forEach { (lang, dict) ->
            assertEquals("Key parity mismatch in i18n[$lang]", enKeys, dict.keys)
        }

        val missingRefs = mutableListOf<String>()
        val htmlTxt = File(root, "windows/ui/index.html").readText(Charsets.UTF_8)
        Regex("""data-i18n(?:-[a-z]+)?="([A-Za-z0-9_]+)"""")
            .findAll(htmlTxt).forEach { m ->
                val k = m.groupValues[1]
                if (k !in enKeys) missingRefs += "index.html:$k"
            }
        val appTxt = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        Regex("""this\.t\(\s*"([A-Za-z0-9_]+)"\s*\)""")
            .findAll(appTxt).forEach { m ->
                val k = m.groupValues[1]
                if (k !in enKeys) missingRefs += "app.js:$k"
            }
        val shadersTxt = File(root, "windows/ui/shaders.js").readText(Charsets.UTF_8)
        Regex("""labelKey\s*:\s*"([A-Za-z0-9_]+)"""")
            .findAll(shadersTxt).forEach { m ->
                val k = m.groupValues[1]
                if (k !in enKeys) missingRefs += "shaders.js:$k"
            }
        assertTrue("Missing i18n keys referenced in Windows UI: $missingRefs", missingRefs.isEmpty())
    }

    @Test
    fun windowsInstallerHas11LanguagesWithFullEntryParity() {
        val root = resolveRepoRoot()
        val instFile = File(root, "windows/installer/Program.cs")
        val txt = instFile.readText(Charsets.UTF_8)
        assertTrue("Program.cs AppVersion must be 1.3.20", txt.contains("AppVersion = \"1.3.20\""))
        forbiddenDashes.forEach { ch ->
            assertFalse("Forbidden dash in Program.cs", txt.contains(ch))
        }

        val packRegex = Regex("""new LangPack\(\s*"([a-z]{2}(?:-[A-Z]{2})?)"\s*,\s*"([^"]+)"\s*,\s*(?:true|false)\s*,([\s\S]*?)\)(?:,|\s*\};)""")
        val strRegex = Regex("""(?:\$)?"((?:[^"\\]|\\.)*)"""")
        val counts = LinkedHashMap<String, Int>()
        packRegex.findAll(txt).forEach { m ->
            val code = m.groupValues[1]
            val body = m.groupValues[3]
            val strs = strRegex.findAll(body).map { it.groupValues[1] }.toList()
            assertTrue("Empty string in Installer LangPack[$code]", strs.all { it.isNotBlank() })
            counts[code] = strs.size
        }
        assertEquals(expectedWindowsLangs.toSet(), counts.keys)
        val distinctCounts = counts.values.toSet()
        assertEquals("Installer LangPack field counts must match across all 16 languages: $counts", 1, distinctCounts.size)
        assertTrue("Installer LangPack should have >= 25 localized strings", distinctCounts.first() >= 25)
    }
}
