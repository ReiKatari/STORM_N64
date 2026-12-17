package com.stormn64.emulator.ui.common

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

@Composable
fun StormModalDialog(
    onDismissRequest: () -> Unit,
    showBottomBackButton: Boolean = true,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = watermelon
    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp
    val reservedBackH = stormModalBackBarReservedHeight()
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(
                        start = if (isLandscape) 12.dp else 16.dp,
                        end = if (isLandscape) 12.dp else 16.dp,
                        top = if (isLandscape) 4.dp else 8.dp,
                        bottom = if (showBottomBackButton) reservedBackH else StormBackButtonBottomPadding,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentAlignment = Alignment.Center,
                    content = content,
                )
            }
            if (showBottomBackButton) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .stormHorizontalSafePadding()
                        .padding(bottom = StormBackButtonBottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    UnifiedBackButton(onClick = onDismissRequest)
                }
            }
        }
    }
}


data class StormChoiceOption(
    val title: String,
    val subtitle: String? = null,
    val enabled: Boolean = true,
    val swatchColor: Color? = null,
)

@Composable
fun StormPreferenceCardRow(
    title: String,
    summary: String? = null,
    valuePill: String? = null,
    leadingIcon: ImageVector? = null,
    accentBorder: Color? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val borderCol = accentBorder ?: colors.line
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(13.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, borderCol, shape)
            .stormTvFocusRing(interactionSource, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surface3)
                    .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = colors.text2,
                    fontSize = 12.5.sp,
                )
            }
        }
        if (!valuePill.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = valuePill,
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = colors.text2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun StormSettingsChoiceDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Filled.Tune,
    options: List<StormChoiceOption>,
    selectedIndex: Int,
    dismissOnSelect: Boolean = true,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val firstFocus = remember { FocusRequester() }
    StormRequestInitialFocus(firstFocus, options.size)
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle,
        icon = icon,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val targetInitialIdx = if (selectedIndex in options.indices) selectedIndex else 0
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                val shape = RoundedCornerShape(12.dp)
                val optSrc = remember(idx) { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .alpha(if (opt.enabled) 1f else 0.45f)
                        .clip(shape)
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.green.copy(alpha = 0.75f) else colors.line,
                            shape = shape,
                        )
                        .let { if (idx == targetInitialIdx) it.focusRequester(firstFocus) else it }
                        .stormTvFocusRing(optSrc, shape = shape)
                        .clickable(
                            interactionSource = optSrc,
                            indication = LocalIndication.current,
                            enabled = opt.enabled,
                        ) {
                            onSelect(idx)
                            if (dismissOnSelect) onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (opt.swatchColor != null) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(opt.swatchColor)
                                .border(1.dp, colors.line, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = opt.title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            softWrap = true,
                        )
                        if (!opt.subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = opt.subtitle,
                                color = colors.text2,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    if (selected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun StormDialogHeaderContent(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    iconTint: Color?,
    headerAction: (@Composable () -> Unit)? = null,
) {
    val colors = watermelon
    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = if (isLandscape) 8.dp else 12.dp,
                bottom = if (isLandscape) 8.dp else 10.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon ?: Icons.Filled.Tune,
                contentDescription = null,
                tint = iconTint ?: colors.green,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                softWrap = true,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    softWrap = true,
                )
            }
        }
        if (headerAction != null) {
            Spacer(Modifier.width(8.dp))
            headerAction()
        }
    }
}

@Composable
fun StormDsDialogScaffold(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    maxWidth: Dp = 760.dp,
    maxHeightFraction: Float = 0.85f,
    fillHeight: Boolean = true,
    fullScreen: Boolean = false,
    showBottomBackButton: Boolean = true,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    val cfg = LocalConfiguration.current
    val screenHeightDp = cfg.screenHeightDp
    val isLandscape = cfg.screenWidthDp > screenHeightDp
    val reservedBackH = stormModalBackBarReservedHeight()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        if (fullScreen) {
            Box(
                modifier = Modifier.fillMaxSize().background(colors.bg),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                        .stormTopSystemBarPadding()
                        .navigationBarsPadding()
                        .stormHorizontalSafePadding()
                        .padding(
                            top = if (isLandscape) 4.dp else 0.dp,
                            bottom = if (showBottomBackButton) reservedBackH else 0.dp,
                        ),
                ) {
                    StormDialogHeaderContent(title, subtitle, icon, iconTint, headerAction = headerAction)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                    Column(modifier = Modifier.fillMaxWidth().weight(1f)) { content() }
                }
                if (showBottomBackButton) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .stormHorizontalSafePadding()
                            .padding(top = StormBackButtonTopPadding, bottom = StormBackButtonBottomPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedBackButton(onClick = onDismiss)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
                contentAlignment = if (fillHeight || isLandscape) Alignment.BottomCenter else Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(max = if (isLandscape) maxOf(maxWidth, 680.dp) else maxWidth)
                        .fillMaxWidth()
                        .let { if (isLandscape) it.fillMaxHeight() else it }
                        .navigationBarsPadding()
                        .stormTopSystemBarPadding()
                        .stormHorizontalSafePadding()
                        .padding(top = if (isLandscape) 4.dp else 8.dp, bottom = StormBackButtonBottomPadding)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                ) {
                    val cardHeightModifier = when {
                        isLandscape -> Modifier.fillMaxHeight()
                        fillHeight -> Modifier.fillMaxHeight(maxHeightFraction)
                        else -> Modifier.heightIn(max = (screenHeightDp * maxHeightFraction).dp)
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = isLandscape).then(cardHeightModifier)
                            .padding(start = 12.dp, end = 12.dp, top = if (isLandscape) 2.dp else 10.dp, bottom = if (isLandscape) 4.dp else 6.dp)
                            .clip(RoundedCornerShape(20.dp)).background(colors.surface).border(1.2.dp, colors.line, RoundedCornerShape(20.dp)),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StormDialogHeaderContent(title, subtitle, icon, iconTint, headerAction = headerAction)
                            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                            content()
                        }
                    }
                    if (showBottomBackButton) {
                        Box(modifier = Modifier.padding(top = StormBackButtonTopPadding)) {
                            UnifiedBackButton(onClick = onDismiss)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormDsCompactConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    title: String,
    message: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Filled.Tune,
    iconTint: Color? = null,
    cancelLabel: String = stringResource(R.string.cancel),
    confirmLabel: String = stringResource(R.string.confirm),
    confirmColor: Color? = null,
    confirmTextColor: Color = Color.White,
    maxWidth: Dp = 350.dp,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = watermelon
    val accentTint = iconTint ?: colors.red
    val confirmBg = confirmColor ?: colors.red
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.68f else 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = Manrope,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = message,
                    color = colors.text3,
                    fontFamily = Manrope,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (extraContent != null) {
                    Spacer(Modifier.height(10.dp))
                    extraContent()
                }
                val cancelSrc = remember { MutableInteractionSource() }
                val confirmSrc = remember { MutableInteractionSource() }
                val firstFocus = remember { FocusRequester() }
                StormRequestInitialFocus(firstFocus, title)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .focusRequester(firstFocus)
                            .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(12.dp))
                            .clickable(interactionSource = cancelSrc, indication = LocalIndication.current, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cancelLabel,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(confirmBg)
                            .stormTvFocusRing(confirmSrc, shape = RoundedCornerShape(12.dp))
                            .clickable(interactionSource = confirmSrc, indication = LocalIndication.current, onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmLabel,
                            color = confirmTextColor,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}


