package com.stormn64.emulator.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.ui.common.platformCoverPillColor
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono

@Composable
fun RegionBadge(
    flag: String,
    code: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.40f))
            .padding(horizontal = 4.5.dp, vertical = 2.dp),
    ) {
        Text(
            text = flag,
            fontSize = 10.5.sp,
            lineHeight = 11.sp,
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = code,
            color = Color(0xFFE2E8F0),
            fontFamily = WatermelonMono,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
fun PlatformBadge(
    platform: Int,
    label: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.5.sp,
) {
    val bgColor = platformCoverPillColor(platform)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = fontSize,
            lineHeight = fontSize * 1.15f,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
fun RaTrophyBadge(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.sp,
    iconSize: Dp = 10.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, WatermelonColors.gold.copy(alpha = 0.70f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Achievements",
                tint = WatermelonColors.gold,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "RA",
                color = WatermelonColors.gold,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
internal fun CoverHardwareChip(tag: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = tag,
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
