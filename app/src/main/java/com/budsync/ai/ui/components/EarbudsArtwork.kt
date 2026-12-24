package com.budsync.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.model.EarbudsState
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentIndigo
import com.budsync.ai.ui.theme.AccentRose
import com.budsync.ai.ui.theme.AccentViolet
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BgCardElevated
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary

@Composable
fun EarbudsHeroGraphic(
    isConnected: Boolean,
    activeMode: AudioControlMode,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "earbudsPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.36f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val ringColor = when {
        !isConnected -> Color(0xFF475569)
        activeMode == AudioControlMode.TRANSPARENCY -> AccentAmber
        activeMode == AudioControlMode.AI_ANC -> AccentViolet
        else -> AccentCyan
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Outer breathing aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = if (isConnected) glowAlpha else 0.08f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.52f * pulse
                ),
                radius = w * 0.52f * pulse,
                center = Offset(cx, cy)
            )

            // Crisp orbit ring
            drawCircle(
                color = ringColor.copy(alpha = if (isConnected) 0.45f else 0.2f),
                radius = w * 0.39f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )

            // Left Earbud
            val budColorLeft = if (isConnected) Color(0xFFE2E8F0) else Color(0xFF64748B)
            val budAccentLeft = if (isConnected) AccentCyan else Color(0xFF475569)
            drawRoundRect(
                color = budColorLeft,
                topLeft = Offset(cx - w * 0.18f, cy - h * 0.04f),
                size = Size(w * 0.085f, h * 0.26f),
                cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
            )
            drawOval(
                color = budColorLeft,
                topLeft = Offset(cx - w * 0.23f, cy - h * 0.17f),
                size = Size(w * 0.175f, h * 0.165f)
            )
            drawCircle(
                color = budAccentLeft,
                radius = w * 0.022f,
                center = Offset(cx - w * 0.138f, cy + h * 0.07f)
            )

            // Right Earbud
            val budColorRight = if (isConnected) Color(0xFFE2E8F0) else Color(0xFF64748B)
            val budAccentRight = if (isConnected) AccentIndigo else Color(0xFF475569)
            drawRoundRect(
                color = budColorRight,
                topLeft = Offset(cx + w * 0.095f, cy - h * 0.04f),
                size = Size(w * 0.085f, h * 0.26f),
                cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
            )
            drawOval(
                color = budColorRight,
                topLeft = Offset(cx + w * 0.055f, cy - h * 0.17f),
                size = Size(w * 0.175f, h * 0.165f)
            )
            drawCircle(
                color = budAccentRight,
                radius = w * 0.022f,
                center = Offset(cx + w * 0.138f, cy + h * 0.07f)
            )

            // Center acoustic dot
            if (isConnected) {
                drawCircle(
                    color = ringColor,
                    radius = w * 0.025f * pulse,
                    center = Offset(cx, cy - h * 0.01f)
                )
            }
        }
    }
}

@Composable
fun BatteryArcGauge(
    batteryLevel: Int?,
    modifier: Modifier = Modifier,
    size: Dp = 74.dp
) {
    val sweep = ((batteryLevel ?: 0).coerceIn(0, 100) / 100f) * 260f
    val arcColor = when {
        batteryLevel == null -> Color(0xFF475569)
        batteryLevel <= 20 -> AccentRose
        batteryLevel <= 45 -> AccentAmber
        else -> AccentEmerald
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = BorderSubtle,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (batteryLevel != null) {
                drawArc(
                    color = arcColor,
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = batteryLevel?.let { "$it%" } ?: "N/A",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "BAT",
                fontSize = 9.sp,
                color = TextSecondary,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
fun SpectrumVisualizer(
    bars: List<Float>,
    accentColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.height(72.dp).fillMaxWidth()) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
        val centerY = size.height / 2f

        bars.forEachIndexed { index, raw ->
            val level = if (isActive) raw.coerceIn(0.08f, 1f) else 0.08f
            val barH = level * (size.height * 0.9f)
            val x = index * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isActive) 0.95f else 0.25f),
                        accentColor.copy(alpha = if (isActive) 0.4f else 0.15f)
                    )
                ),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ConnectionPopupDialog(
    state: EarbudsState,
    onDismiss: () -> Unit,
    onOpenAiSound: () -> Unit,
    onOpenEq: () -> Unit
) {
    if (!state.showConnectionPopup) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }) + scaleIn(initialScale = 0.94f),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = BgCard,
                    border = BorderStroke(1.dp, BorderSubtle),
                    shadowElevation = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AccentEmerald.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothConnected,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (state.isDemoMode) "Demo Popup" else "Connected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        EarbudsHeroGraphic(
                            isConnected = true,
                            activeMode = AudioControlMode.OFF,
                            size = 148.dp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (state.isConnected) state.deviceName else "My TWS Earbuds",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (state.isDemoMode) {
                                "Simulated Bluetooth connection card"
                            } else {
                                "Ready for AI Sound & EQ"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = BgCardElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(AccentEmerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BatteryChargingFull,
                                            contentDescription = null,
                                            tint = AccentEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Earbuds Battery",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = state.batteryLevel?.let {
                                                "Reported over Bluetooth"
                                            } ?: "Not reported by device",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Text(
                                    text = state.batteryLevel?.let { "$it%" } ?: "—",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (state.batteryLevel != null) AccentEmerald else TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenEq,
                                border = BorderStroke(1.dp, BorderSubtle),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Equalizer", color = TextPrimary)
                            }
                            Button(
                                onClick = onOpenAiSound,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("AI Sound", color = Color(0xFF042029), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
