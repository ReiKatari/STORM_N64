package com.stormn64.emulator.model

sealed class RomModFilter {
    data object NONE : RomModFilter()
    data object ANY_MOD : RomModFilter()
    data class SPECIFIC(val tag: String) : RomModFilter()
}

data class RomModFilterOption(
    val tag: String,
    val count: Int,
)
