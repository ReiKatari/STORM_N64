package com.stormn64.emulator.ui.emulator

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SaveSlotsDialog(
    rom: RomEntry,
    activeSlot: Int,
    raHardcoreActive: Boolean,
    onHardcoreBlocked: (String) -> Unit,
    onSelectActive: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
    val slots = remember { (1..10).toList() }
    val firstFocus = remember { FocusRequester() }
    StormRequestInitialFocus(firstFocus, slots.size)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_slots),
        subtitle = rom.displayTitle,
        icon = Icons.Filled.Layers,
        iconTint = if (raHardcoreActive) Color(0xFFFACC15) else colors.green,
        maxWidth = 840.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (raHardcoreActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFACC15).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFFFACC15).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(12.dp))
                        Text("HC", color = Color(0xFFFACC15), fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("#$activeSlot", color = colors.green, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
    ) {
        if (raHardcoreActive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().background(Color(0xFFFACC15).copy(alpha = 0.10f)).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.ra_hardcore_blocked_load_state), color = Color(0xFFFACC15), fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
        ) {
            itemsIndexed(slots, key = { _, slot -> slot }) { idx, slot ->
                val file = remember(refreshTick, slot) { RomRepository.getStateFile(context, rom, slot) }
                val thumb = remember(refreshTick, slot) { RomRepository.getStateThumbFile(context, rom, slot) }
                val exists = file.exists() && file.length() > 0L
                val isAct = slot == activeSlot
                val cardSrc = remember(slot) { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface2)
                        .border(if (isAct) 1.5.dp else 1.dp, if (isAct) colors.green else colors.line, RoundedCornerShape(14.dp))
                        .let { if (idx == 0) it.focusRequester(firstFocus) else it }
                        .stormTvFocusRing(cardSrc, shape = RoundedCornerShape(14.dp))
                        .clickable(interactionSource = cardSrc, indication = LocalIndication.current) { onSelectActive(slot) },
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Color(0xFF0A0E17)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val thumbPath = thumb.absolutePath
                        val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = thumbPath, key2 = refreshTick) {
                            value = withContext(Dispatchers.IO) {
                                val thumbFile = File(thumbPath)
                                if (!thumbFile.exists() || thumbFile.length() <= 0L) return@withContext null
                                val opts = BitmapFactory.Options().apply {
                                    inPreferredConfig = Bitmap.Config.RGB_565
                                    inSampleSize = 2
                                }
                                BitmapFactory.decodeFile(thumbPath, opts)?.asImageBitmap()
                            }
                        }
                        val decodedThumb = bmp
                        if (decodedThumb != null) {
                            Image(bitmap = decodedThumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Layers, contentDescription = null, tint = colors.text3.copy(alpha = 0.45f), modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(3.dp))
                                Text("#$slot", color = colors.text3, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Box(
                            modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(7.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, if (isAct) colors.green.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text("#$slot", color = if (isAct) colors.green else Color.White, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.align(Alignment.TopEnd).padding(7.dp)) {
                            val topSaveSrc = remember(slot) { MutableInteractionSource() }
                            Box(
                                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.72f))
                                    .border(1.dp, colors.green.copy(alpha = 0.5f), CircleShape)
                                    .stormTvFocusRing(topSaveSrc, shape = CircleShape)
                                    .clickable(interactionSource = topSaveSrc, indication = LocalIndication.current) { onSelectActive(slot); onSaveSlot(slot); refreshTick++ },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = stringResource(R.string.save), tint = colors.green, modifier = Modifier.size(14.dp))
                            }
                            if (exists) {
                                val topDelSrc = remember(slot) { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.72f))
                                        .border(1.dp, colors.red.copy(alpha = 0.55f), CircleShape)
                                        .stormTvFocusRing(topDelSrc, shape = CircleShape)
                                        .clickable(interactionSource = topDelSrc, indication = LocalIndication.current) {
                                            onDeleteSlot(slot)
                                            runCatching { file.delete() }
                                            runCatching { thumb.delete() }
                                            runCatching { File("${file.absolutePath}.raprog").delete() }
                                            refreshTick++
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vk_mgr_delete), tint = colors.red, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.pause_quick_slot_fmt, slot), color = colors.text, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val timeText = if (exists) {
                            val mod = file.lastModified()
                            val rel = DateUtils.getRelativeTimeSpanString(mod, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
                            "${fmt.format(Date(mod))} - $rel"
                        } else stringResource(R.string.empty_slot)
                        Text(timeText, color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            val saveBtnSrc = remember(slot) { MutableInteractionSource() }
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(colors.greenDim)
                                    .border(1.dp, colors.green.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                    .stormTvFocusRing(saveBtnSrc, shape = RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = saveBtnSrc, indication = LocalIndication.current) { onSelectActive(slot); onSaveSlot(slot); refreshTick++ }.padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(stringResource(R.string.save), color = colors.green, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            if (exists) {
                                val loadBtnSrc = remember(slot) { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                        .background(if (raHardcoreActive) colors.surface else colors.green)
                                        .border(1.dp, if (raHardcoreActive) Color(0xFFFACC15).copy(alpha = 0.55f) else colors.green, RoundedCornerShape(8.dp))
                                        .stormTvFocusRing(loadBtnSrc, shape = RoundedCornerShape(8.dp))
                                        .clickable(interactionSource = loadBtnSrc, indication = LocalIndication.current) {
                                            if (raHardcoreActive) onHardcoreBlocked(resources.getString(R.string.ra_hardcore_blocked_load_state))
                                            else { onSelectActive(slot); onLoadSlot(slot) }
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (raHardcoreActive) "HC" else stringResource(R.string.load), color = if (raHardcoreActive) Color(0xFFFACC15) else Color(0xFF05060A), fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
