package com.stormn64.emulator.ui.sgw

import androidx.annotation.DrawableRes
import com.stormn64.emulator.R
import java.util.Locale

internal sealed interface SgwSourceSelection {
    data object All : SgwSourceSelection
    data object StormTeam : SgwSourceSelection
    data object Translations : SgwSourceSelection
    data object Installed : SgwSourceSelection
    data object OtherTeams : SgwSourceSelection
    data class Team(val teamName: String) : SgwSourceSelection
}

@DrawableRes
internal fun sgwRegionIconRes(regionCode: String?): Int {
    return when (regionCode?.trim()?.uppercase(Locale.ROOT).orEmpty()) {
        "", "ALL" -> R.drawable.ic_reg_all
        "US", "USA", "U" -> R.drawable.ic_reg_usa
        "EU", "EUR", "EUROPE", "E" -> R.drawable.ic_reg_eur
        "JP", "JPN", "JAPAN", "J" -> R.drawable.ic_reg_jpn
        "WW", "WLD", "WORLD", "W" -> R.drawable.ic_reg_ww
        "BR", "BRA", "BRAZIL" -> R.drawable.ic_reg_bra
        "KR", "KOR", "KOREA" -> R.drawable.ic_reg_kor
        else -> R.drawable.ic_reg_ww
    }
}

@DrawableRes
internal fun sgwSourceIconRes(selection: SgwSourceSelection): Int = when (selection) {
    SgwSourceSelection.All -> R.drawable.ic_src_all
    SgwSourceSelection.StormTeam -> R.drawable.ic_src_storm_team
    SgwSourceSelection.Translations -> R.drawable.ic_cat_translations
    SgwSourceSelection.Installed -> R.drawable.ic_src_installed
    SgwSourceSelection.OtherTeams -> R.drawable.ic_src_other_team
    is SgwSourceSelection.Team -> sgwTeamIconRes(selection.teamName)
}

@DrawableRes
internal fun sgwTeamIconRes(teamName: String?): Int {
    val clean = teamName?.trim().orEmpty()
    return if (clean.contains("storm", ignoreCase = true)) {
        R.drawable.ic_src_storm_team
    } else {
        R.drawable.ic_src_other_team
    }
}
