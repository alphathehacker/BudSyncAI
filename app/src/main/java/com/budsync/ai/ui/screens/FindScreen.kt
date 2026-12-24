package com.budsync.ai.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budsync.ai.model.FindBudsState
import com.budsync.ai.model.FindSide
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentRose
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun FindScreen(
    state: FindBudsState,
    onSelectSide: (FindSide) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onTogglePlay: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(text = "Find My Earbuds", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Play a high-frequency chime to locate misplaced earbuds",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // Hearing safety warning banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AccentRose.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AccentRose
                    )
                    Text(
                        text = "Remove both earbuds from your ears before playing the locating chime.",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        // Animated Radar Pulse Hero
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = BgCard,
                border = BorderStroke(
                    1.dp,
                    if (state.isPlaying) AccentCyan.copy(alpha = 0.6f) else BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(190.dp)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxR = size.minDimension / 2f

                            drawCircle(
                                color = BorderSubtle,
                                radius = maxR * 0.85f,
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = BorderSubtle.copy(alpha = 0.6f),
                                radius = maxR * 0.56f,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )

                            if (state.isPlaying) {
                                listOf(wave1, wave2 % 1f).forEach { w ->
                                    drawCircle(
                                        color = AccentCyan.copy(alpha = (1f - w).coerceIn(0f, 0.7f)),
                                        radius = maxR * (0.28f + w * 0.68f),
                                        center = center,
                                        style = Stroke(width = 3.dp.toPx())
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (state.isPlaying) AccentRose else AccentCyan,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .clickable { onTogglePlay() }
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = if (state.isPlaying) Color.White else Color(0xFF042029),
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = if (state.isPlaying) "STOP" else "PLAY",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (state.isPlaying) Color.White else Color(0xFF042029)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.isPlaying) {
                            "Playing chime on ${state.selectedSide.label} (${state.elapsedSeconds}s)"
                        } else {
                            "Tap PLAY to emit a 2.6–3.6 kHz pulse"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.isPlaying) AccentCyan else TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Tip: High-frequency chirps cut through pillows & couch cushions",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Stereo Side Picker (Left / Both / Right)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = "Target Earbud (Stereo Panning)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FindSide.entries.forEach { side ->
                            val selected = state.selectedSide == side
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) AccentCyan.copy(alpha = 0.18f) else Color(0xFF1B2540),
                                border = BorderStroke(1.dp, if (selected) AccentCyan else BorderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectSide(side) }
                            ) {
                                Text(
                                    text = side.label,
                                    color = if (selected) AccentCyan else TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Chime Intensity", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${(state.toneVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentAmber
                            )
                        }
                        Slider(
                            value = state.toneVolume,
                            onValueChange = onVolumeChange,
                            valueRange = 0.15f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentAmber,
                                activeTrackColor = AccentAmber,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }

                    Button(
                        onClick = onTogglePlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isPlaying) AccentRose else AccentCyan
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (state.isPlaying) "Stop Locating Chime" else "Play Locating Chime",
                            color = if (state.isPlaying) Color.White else Color(0xFF042029),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
