package com.stormn64.emulator.model

import android.content.pm.ActivityInfo

enum class AppOrientation(val prefValue: String, val systemOrientation: Int) {
    AUTO("auto", ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    PORTRAIT("portrait", ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT),
    LANDSCAPE("landscape", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);

    companion object {
        fun fromPrefValue(v: String?): AppOrientation =
            entries.firstOrNull { it.prefValue.equals(v, ignoreCase = true) } ?: AUTO
    }
}
