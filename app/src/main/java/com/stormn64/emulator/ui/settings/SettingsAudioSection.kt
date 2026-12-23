package com.stormn64.emulator.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun SettingsAudioSection(
    cfg: N64CoreConfig,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
) {
    StormDsPreferenceCategory(stringResource(R.string.aud_cat_output))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_enable),
        checked = !cfg.audioMuted,
        onCheckedChange = { enabled -> onUpdateConfig { it.copy(audioMuted = !enabled) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_mute_ff),
        checked = cfg.muteAudioOnFastForward,
        hintText = stringResource(R.string.aud_mute_ff),
        onCheckedChange = { m -> onUpdateConfig { it.copy(muteAudioOnFastForward = m) } },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.aud_master),
        valueText = "${(cfg.masterVolume * 100).roundToInt()}%",
        value = cfg.masterVolume * 100f,
        valueRange = 0f..200f,
        formatValue = { "${it.roundToInt()}%" },
        hintText = stringResource(R.string.aud_cat_output),
        onValueChangeFinished = { v ->
            onUpdateConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 2.0f)) }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_latency_title),
        summary = stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs),
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_LATENCY) },
    )
    val interpLabel = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    val interpHint = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest_desc
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite_desc
            else -> R.string.aud_interp_linear_desc
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_interp_title),
        summary = interpLabel,
        hintText = interpHint,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_INTERP) },
    )
    val hpLabel = stringResource(
        when (cfg.audioHighpassMode) {
            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
            NativeCore.HIGHPASS_REMOVE_DC -> R.string.aud_hp_dc
            else -> R.string.off_label
        },
    )
    val hpHint = stringResource(
        when (cfg.audioHighpassMode) {
            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate_desc
            NativeCore.HIGHPASS_REMOVE_DC -> R.string.aud_hp_dc_desc
            else -> R.string.aud_hp_off_desc
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_highpass),
        summary = hpLabel,
        hintText = hpHint,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_HIGHPASS) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_drc),
        checked = cfg.dynamicRateControl,
        hintText = stringResource(R.string.aud_drc),
        onCheckedChange = { c -> onUpdateConfig { it.copy(dynamicRateControl = c) } },
    )
    val panoLevel = cfg.audioStereoPanorama.coerceIn(0, 12)
    val panoSummary = if (panoLevel == 0) {
        stringResource(R.string.audio_stereo_panorama_off)
    } else {
        stringResource(R.string.audio_stereo_panorama_level, panoLevel)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.audio_stereo_panorama_title),
        summary = panoSummary,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_STEREO_PANORAMA) },
    )
}
