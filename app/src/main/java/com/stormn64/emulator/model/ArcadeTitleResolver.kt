package com.stormn64.emulator.model

import java.util.Locale

object ArcadeTitleResolver {
    private val SHORTNAME_TO_TITLE: Map<String, String> = mapOf(
        "11beat" to "Eleven Beat",
        "donchan" to "Don-Chan Puzzle Hanabi de Doon",
        "hipai" to "Hi Pai Paradise",
        "hipai2" to "Hi Pai Paradise 2",
        "kurikint" to "Kuri Kinton",
        "kuru" to "Kuru Kuru Fever",
        "kuru2" to "Kuru Kuru Fever",
        "mayjin3" to "Mayjinsen 3",
        "mayjinsn" to "Mayjinsen 3",
        "mtetrisc" to "Magical Tetris Challenge",
        "srmvs" to "Super Real Mahjong VS",
        "starsldr" to "Star Soldier: Vanishing Earth",
        "twcup98" to "Tecmo World Cup '98",
        "twrshaft" to "Tower & Shaft",
        "vivdolls" to "Vivid Dolls",
    )

    fun resolveOrNull(fileNameOrStem: String): String? {
        val stem = fileNameOrStem.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').trim()
        if (stem.isBlank()) return null
        val low = stem.lowercase(Locale.ROOT)
        SHORTNAME_TO_TITLE[low]?.let { return it }
        val beforeTag = low.substringBefore('(').substringBefore('[').trim()
        if (beforeTag.isNotEmpty()) {
            SHORTNAME_TO_TITLE[beforeTag]?.let { return it }
        }
        return null
    }
}
