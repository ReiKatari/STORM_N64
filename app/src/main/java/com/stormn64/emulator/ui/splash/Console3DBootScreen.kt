package com.stormn64.emulator.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.stormAllSystemBarsPadding
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.delay

@Composable
fun Console3DBootScreen(
    statusText: String = stringResource(R.string.boot_initializing),
    onFinished: () -> Unit,
) {
    val revealAnim = remember { Animatable(0f) }
    val fadeOutAnim = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        revealAnim.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
        delay(950)
        fadeOutAnim.animateTo(0f, animationSpec = tween(350, easing = FastOutSlowInEasing))
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "n64_3d_boot")
    val spinY by infiniteTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "spin_y",
    )
    val tiltX by infiniteTransition.animateFloat(
        initialValue = 6f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "tilt_x",
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "led_pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(fadeOutAnim.value)
            .clickable { onFinished() }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF131D36),
                        Color(0xFF080C16),
                        Color(0xFF04050A),
                    ),
                    radius = 1200f,
                )
            )
            .stormAllSystemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            // 3D Rotating Nintendo 64 Console & 3-Prong Controller Silhouette
            Box(
                modifier = Modifier
                    .width(308.dp)
                    .height(188.dp)
                    .graphicsLayer {
                        rotationY = spinY
                        rotationX = tiltX
                        scaleX = 0.85f + 0.15f * revealAnim.value
                        scaleY = 0.85f + 0.15f * revealAnim.value
                        cameraDistance = 14f * density
                    }
                    .shadow(28.dp, RoundedCornerShape(30.dp), spotColor = Color(0xFF00E5FF))
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1F2437), Color(0xFF141826), Color(0xFF0B0E17)),
                            start = Offset(0f, 0f),
                            end = Offset(308f, 188f),
                        )
                    )
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF00E5FF), Color(0xFFE11D48), Color(0xFFFACC15), Color(0xFF22C55E)),
                        ),
                        shape = RoundedCornerShape(30.dp),
                    )
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top Cartridge Slot + Red Power LED + 4 Controller Ports
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444).copy(alpha = pulse))
                                .shadow(6.dp, CircleShape, spotColor = Color(0xFFEF4444)),
                        )
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF070910))
                                .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF1E293B)),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 7.dp, height = 5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFF334155)),
                                )
                            }
                        }
                    }

                    // Middle Iconic 3D N64 Tricolor "N" Cube + Lightning Bolt + 3-Prong Layout
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left Prong: Classic Cross D-Pad
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0B0E17))
                                .border(1.dp, Color(0x5500E5FF), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(28.dp)) {
                                val arm = size.width * 0.34f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawRoundRect(Color(0xFF94A3B8), Offset(cx - arm / 2f, 0f), Size(arm, size.height), CornerRadius(3f, 3f))
                                drawRoundRect(Color(0xFF94A3B8), Offset(0f, cy - arm / 2f), Size(size.width, arm), CornerRadius(3f, 3f))
                            }
                        }

                        // Center Prong: 3D N64 Tricolor Emblem + Analog Stick
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .height(98.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF06080F))
                                .border(1.3.dp, Color(0xFF00E5FF).copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color(0xFF0A1830), Color(0xFF14112E), Color(0xFF060912)),
                                    ),
                                )
                                val cx = w / 2f
                                val cy = h / 2f - 6f
                                // N64 4-Color Isometric Pillars
                                val leftPillar = Path().apply {
                                    moveTo(cx - 26f, cy - 16f)
                                    lineTo(cx - 12f, cy - 24f)
                                    lineTo(cx - 12f, cy + 16f)
                                    lineTo(cx - 26f, cy + 24f)
                                    close()
                                }
                                val rightPillar = Path().apply {
                                    moveTo(cx + 12f, cy - 24f)
                                    lineTo(cx + 26f, cy - 16f)
                                    lineTo(cx + 26f, cy + 24f)
                                    lineTo(cx + 12f, cy + 16f)
                                    close()
                                }
                                val diagBar = Path().apply {
                                    moveTo(cx - 12f, cy - 20f)
                                    lineTo(cx + 12f, cy + 4f)
                                    lineTo(cx + 12f, cy + 20f)
                                    lineTo(cx - 12f, cy - 4f)
                                    close()
                                }
                                val topCap = Path().apply {
                                    moveTo(cx, cy - 28f)
                                    lineTo(cx + 14f, cy - 20f)
                                    lineTo(cx, cy - 12f)
                                    lineTo(cx - 14f, cy - 20f)
                                    close()
                                }
                                drawPath(leftPillar, Color(0xFF22C55E))
                                drawPath(rightPillar, Color(0xFF3B82F6))
                                drawPath(diagBar, Color(0xFFFACC15))
                                drawPath(topCap, Color(0xFFEF4444))
                                val glowStroke = Stroke(width = 1.6f)
                                drawPath(leftPillar, Color(0xFF00E5FF).copy(alpha = 0.45f * pulse), style = glowStroke)
                                drawPath(rightPillar, Color(0xFF00E5FF).copy(alpha = 0.45f * pulse), style = glowStroke)
                            }
                            Text(
                                text = "N64 | 64DD | IQUE | ALECK",
                                color = Color(0xFF94A3B8),
                                fontFamily = WatermelonMono,
                                fontSize = 7.5.sp,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 5.dp),
                            )
                        }

                        // Right Prong: C-Buttons Diamond + A / B
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.width(54.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(11.dp).clip(CircleShape).background(Color(0xFFFACC15).copy(alpha = 0.85f)))
                                Box(Modifier.size(11.dp).clip(CircleShape).background(Color(0xFFFACC15).copy(alpha = 0.85f)))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E).copy(alpha = 0.28f))
                                        .border(1.2.dp, Color(0xFF22C55E), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("B", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF3B82F6).copy(alpha = 0.30f))
                                        .border(1.2.dp, Color(0xFF3B82F6), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("A", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Bottom 3-Prong Grip Indicator
                    Row(
                        modifier = Modifier.width(196.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(24.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF1E293B)))
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .border(1.2.dp, Color(0xFF94A3B8), CircleShape),
                        )
                        Box(Modifier.width(24.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF1E293B)))
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "STORM N64",
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.2.sp,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = statusText,
                color = Color(0xFF94A3B8),
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
            )

            Spacer(Modifier.height(16.dp))

            LinearProgressIndicator(
                progress = revealAnim.value,
                color = Color(0xFF00E5FF),
                backgroundColor = Color(0xFF1E293B),
                modifier = Modifier
                    .width(200.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}
