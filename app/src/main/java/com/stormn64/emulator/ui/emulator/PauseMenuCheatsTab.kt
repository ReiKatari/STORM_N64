package com.stormn64.emulator.ui.emulator

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedTextField
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.stormGamepadTextField
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsSwitch
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.util.UUID

@Composable
internal fun CheatsDialog(
    rom: RomEntry,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val resources = LocalResources.current
    val key = remember(rom) { RomRepository.getRomStorageKey(rom) }
    var cheats by remember { mutableStateOf(N64Prefs.getCheatsForRom(key)) }
    var newName by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf(TextFieldValue("")) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_cheats),
        icon = Icons.Filled.Build,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val nameFocus = remember { FocusRequester() }
            val codeFocus = remember { FocusRequester() }
            StormRequestInitialFocus(nameFocus)
            val tfColors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                focusedLabelColor = colors.green,
                unfocusedLabelColor = colors.text2,
            )
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.cheat_name_hint)) },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(nameFocus, singleLine = true),
            )
            OutlinedTextField(
                value = newCode,
                onValueChange = { newCode = it },
                label = { Text(stringResource(R.string.cheat_code_hint)) },
                singleLine = false,
                minLines = 2,
                maxLines = 8,
                textStyle = TextStyle(fontFamily = WatermelonMono, color = colors.text, fontSize = 13.sp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(codeFocus, singleLine = false),
            )
            val addToCodeSrc = remember { MutableInteractionSource() }
            val addSrc = remember { MutableInteractionSource() }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .stormTvFocusRing(addToCodeSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = addToCodeSrc, indication = LocalIndication.current) {
                            val base = newCode.text.trimEnd('\r', '\n')
                            val nextText = if (base.isEmpty()) "" else "$base\n"
                            newCode = TextFieldValue(text = nextText, selection = TextRange(nextText.length))
                            runCatching { codeFocus.requestFocus() }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlaylistAdd, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cheat_add_to_code), color = colors.green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.green)
                        .stormTvFocusRing(addSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = addSrc, indication = LocalIndication.current) {
                            val clean = newCode.text.trim()
                            if (clean.isNotBlank()) {
                                val title = newName.ifBlank {
                                    resources.getString(R.string.cheat_default_name_fmt, cheats.size + 1)
                                }
                                val next = cheats + CheatItem(UUID.randomUUID().toString(), title, clean, true)
                                cheats = next
                                N64Prefs.saveCheatsForRom(key, next)
                                onCheatsUpdated(next)
                                newName = ""
                                newCode = TextFieldValue("")
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add), color = Color(0xFF05060A), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }
            }
            cheats.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surface2).padding(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(item.code, color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp)
                    }
                    StormDsSwitch(
                        checked = item.enabled,
                        onCheckedChange = { c ->
                            val next = cheats.map { if (it.id == item.id) it.copy(enabled = c) else it }
                            cheats = next
                            N64Prefs.saveCheatsForRom(key, next)
                            onCheatsUpdated(next)
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    val delSrc = remember(item.id) { MutableInteractionSource() }
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = colors.red,
                        modifier = Modifier.size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .stormTvFocusRing(delSrc, shape = RoundedCornerShape(6.dp))
                            .clickable(interactionSource = delSrc, indication = LocalIndication.current) {
                                val next = cheats.filterNot { it.id == item.id }
                                cheats = next
                                N64Prefs.saveCheatsForRom(key, next)
                                onCheatsUpdated(next)
                            },
                    )
                }
            }
        }
    }
}
