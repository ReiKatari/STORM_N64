package com.stormn64.emulator.update

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.stormn64.emulator.ui.theme.WatermelonMono
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal sealed interface ReleaseNoteBlock {
    data class Heading(val text: String, val level: Int) : ReleaseNoteBlock
    data class Bullet(val text: String) : ReleaseNoteBlock
    data class TableRow(val cells: List<String>) : ReleaseNoteBlock
    data class Paragraph(val text: String) : ReleaseNoteBlock
    data object Divider : ReleaseNoteBlock
}


private val HTML_TAG_REGEX = Regex("</?(?:details|summary|b|i|br\\s*/?)>", RegexOption.IGNORE_CASE)

private fun normalizeReleaseLocaleCode(raw: String): String {
    val clean = raw.trim().lowercase(Locale.ROOT).replace('_', '-')
    return when {
        clean == "in" || clean.startsWith("in-") -> "id" + clean.removePrefix("in")
        clean == "iw" || clean.startsWith("iw-") -> "he" + clean.removePrefix("iw")
        else -> clean
    }
}

private fun matchReleaseLanguageHeading(rawHeading: String): String? {
    val trimmed = rawHeading.trim()
        .removePrefix("###").removePrefix("##").removePrefix("#")
        .trim()
        .trim('[', ']', '(', ')')
        .lowercase(Locale.ROOT)
        .replace('_', '-')
    return when {
        trimmed == "ru" || trimmed.contains("русский") || trimmed.contains("russian") -> "ru"
        trimmed == "en" || trimmed.contains("english") || trimmed.contains("английск") -> "en"
        trimmed == "de" || trimmed.contains("deutsch") || trimmed.contains("german") -> "de"
        trimmed == "es" || trimmed.contains("español") || trimmed.contains("espanol") || trimmed.contains("spanish") -> "es"
        trimmed == "fr" || trimmed.contains("français") || trimmed.contains("francais") || trimmed.contains("french") -> "fr"
        trimmed == "id" || trimmed.contains("bahasa indonesia") || trimmed.contains("indonesian") -> "id"
        trimmed == "it" || trimmed.contains("italiano") || trimmed.contains("italian") -> "it"
        trimmed == "ja" || trimmed.contains("日本語") || trimmed.contains("japanese") -> "ja"
        trimmed == "ko" || trimmed.contains("한국어") || trimmed.contains("korean") -> "ko"
        trimmed == "hi" || trimmed.contains("हिन्दी") || trimmed.contains("हिंदी") || trimmed.contains("hindi") -> "hi"
        trimmed == "pt-br" || trimmed == "pt" || trimmed.contains("português") || trimmed.contains("portugues") || trimmed.contains("portuguese") ->
            if (trimmed.contains("br")) "pt-br" else "pt"
        trimmed == "zh-hans" || trimmed == "zh-cn" || trimmed == "zh" || trimmed.contains("简体中文") || trimmed.contains("中文") || trimmed.contains("chinese") ->
            if (trimmed.contains("hans") || trimmed.contains("cn") || trimmed.contains("简体")) "zh-hans" else "zh"
        else -> null
    }
}

internal fun selectLocalizedReleaseNotes(raw: String, locale: Locale = Locale.getDefault()): String {
    val normalized = raw.replace("\r\n", "\n")
    val lines = normalized.lines()
    val commentTagRegex = Regex("""<!--\s*lang\s*:\s*([a-zA-Z_-]+)\s*-->""", RegexOption.IGNORE_CASE)
    val commentEndRegex = Regex("""<!--\s*/lang\s*-->""", RegexOption.IGNORE_CASE)
    val htmlCommentLineRegex = Regex("""^\s*<!--.*-->\s*$""")

    // Pass 1: explicit <!-- lang:XX --> ... <!-- /lang --> blocks
    val markerSections = linkedMapOf<String, MutableList<String>>()
    var activeMarker: String? = null
    for (line in lines) {
        val startMatch = commentTagRegex.find(line)
        if (startMatch != null) {
            activeMarker = normalizeReleaseLocaleCode(startMatch.groupValues[1])
            markerSections.getOrPut(activeMarker) { mutableListOf() }
            val stripped = line.replace(commentTagRegex, "").replace(commentEndRegex, "").trimEnd()
            if (stripped.isNotBlank()) markerSections[activeMarker]?.add(stripped)
            if (commentEndRegex.containsMatchIn(line)) activeMarker = null
            continue
        }
        if (commentEndRegex.containsMatchIn(line)) {
            activeMarker = null
            continue
        }
        val current = activeMarker
        if (current != null && !htmlCommentLineRegex.matches(line)) {
            markerSections[current]?.add(line)
        }
    }

    // Pass 2: Markdown heading sections (## Русский / ## English / ...)
    val headingSections = linkedMapOf<String, MutableList<String>>()
    if (markerSections.size < 2) {
        var activeHeadingLang: String? = null
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
                val detected = matchReleaseLanguageHeading(trimmed)
                if (detected != null) {
                    activeHeadingLang = detected
                    headingSections.getOrPut(detected) { mutableListOf() }
                    continue
                }
            }
            val current = activeHeadingLang
            if (current != null && !htmlCommentLineRegex.matches(line)) {
                headingSections[current]?.add(line)
            }
        }
    }

    val chosenMap = when {
        markerSections.size >= 2 -> markerSections
        headingSections.size >= 2 -> headingSections
        else -> null
    }
    if (chosenMap == null) {
        return lines.filterNot { htmlCommentLineRegex.matches(it) }.joinToString("\n").trim()
    }

    val lang = normalizeReleaseLocaleCode(locale.language)
    val country = locale.country.lowercase(Locale.ROOT)
    val script = locale.script.lowercase(Locale.ROOT)
    val candidates = buildList {
        if (lang.isNotEmpty() && script.isNotEmpty()) add("$lang-$script")
        if (lang.isNotEmpty() && country.isNotEmpty()) add("$lang-$country")
        if (lang == "zh") {
            add("zh-hans")
            add("zh-cn")
        }
        if (lang.isNotEmpty()) add(lang)
        if (lang == "pt") add("pt-br")
        add("en")
        add("ru")
    }

    val picked = candidates.firstNotNullOfOrNull { key ->
        chosenMap[key]?.takeIf { list -> list.any { it.isNotBlank() } }
            ?: chosenMap.entries.firstOrNull { (k, list) ->
                k.substringBefore('-') == key.substringBefore('-') && list.any { it.isNotBlank() }
            }?.value
    } ?: chosenMap.values.firstOrNull { list -> list.any { it.isNotBlank() } }

    return picked
        ?.filterNot { htmlCommentLineRegex.matches(it) }
        ?.joinToString("\n")
        ?.trim()
        ?: normalized.trim()
}

internal fun parseReleaseNotes(raw: String): List<ReleaseNoteBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val result = mutableListOf<ReleaseNoteBlock>()
    for (line in lines) {
        var trimmed = HTML_TAG_REGEX.replace(line, "").trim()
        if (trimmed.startsWith(">")) {
            trimmed = trimmed.removePrefix(">").trim()
        }
        when {
            trimmed.isEmpty() -> continue
            trimmed.startsWith("<!--") && trimmed.endsWith("-->") -> continue
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                result += ReleaseNoteBlock.Divider
            }
            trimmed.startsWith("### ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("### ").trim(), 3)
            }
            trimmed.startsWith("## ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("## ").trim(), 2)
            }
            trimmed.startsWith("# ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("# ").trim(), 1)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                result += ReleaseNoteBlock.Bullet(trimmed.drop(2).trim())
            }
            trimmed.startsWith("|") && trimmed.endsWith("|") -> {
                val cells = trimmed.trim('|').split('|').map { it.trim() }
                val isAlignRow = cells.isNotEmpty() && cells.all { cell ->
                    cell.isNotEmpty() && cell.all { ch -> ch == '-' || ch == ':' || ch == ' ' }
                }
                if (!isAlignRow && cells.any { it.isNotEmpty() }) {
                    result += ReleaseNoteBlock.TableRow(cells)
                }
            }
            else -> {
                result += ReleaseNoteBlock.Paragraph(trimmed)
            }
        }
    }
    return result
}

internal fun buildInlineStyledText(
    text: String,
    baseColor: Color,
    boldColor: Color,
    codeColor: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    withStyle(SpanStyle(color = baseColor)) { append("**") }
                    i += 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            color = codeColor,
                            fontFamily = WatermelonMono,
                            fontWeight = FontWeight.Medium,
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    withStyle(SpanStyle(color = baseColor)) { append('`') }
                    i += 1
                }
            }
            else -> {
                val nextBold = text.indexOf("**", i)
                val nextCode = text.indexOf('`', i)
                val nextSpecial = listOf(nextBold, nextCode).filter { it >= 0 }.minOrNull() ?: text.length
                val end = if (nextSpecial == i) i + 1 else nextSpecial
                withStyle(SpanStyle(color = baseColor)) {
                    append(text.substring(i, end))
                }
                i = end
            }
        }
    }
}

internal fun formatPublishedDate(rawIso: String, locale: Locale = Locale.getDefault()): String {
    val clean = rawIso.trim()
    if (clean.isBlank()) return ""
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd",
    )
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(clean)
        }.getOrNull()
        if (parsed != null) {
            return runCatching {
                SimpleDateFormat("dd.MM.yyyy", locale).format(parsed)
            }.getOrDefault("")
        }
    }
    return ""
}

