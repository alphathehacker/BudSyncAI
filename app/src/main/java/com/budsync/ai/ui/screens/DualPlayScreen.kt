package com.budsync.ai.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budsync.ai.model.DualPlayState
import com.budsync.ai.model.DualTrackState
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentIndigo
import com.budsync.ai.ui.theme.AccentRose
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BgCardElevated
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextMuted
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun DualPlayScreen(
    state: DualPlayState,
    onPickLeft: () -> Unit,
    onPickRight: () -> Unit,
    onToggleLeft: () -> Unit,
    onToggleRight: () -> Unit,
    onSeekLeft: (Int) -> Unit,
    onSeekRight: (Int) -> Unit,
    onVolumeLeft: (Float) -> Unit,
    onVolumeRight: (Float) -> Unit,
    onPlayPauseBoth: () -> Unit,
    onStopAll: () -> Unit,
    onSwapChannels: () -> Unit,
    onToggleIsolation: (Boolean) -> Unit,
    onToggleDemoTone: () -> Unit
) {
    val anyPlaying = state.left.isPlaying || state.right.isPlaying
    val anyLoaded = state.left.isLoaded || state.right.isLoaded

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Dual Play", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Two different songs in Left & Right earbuds",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BgCard,
                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSwapChannels() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap Left and Right",
                            tint = AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Swap",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Master Controls Row
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPlayPauseBoth,
                            enabled = anyLoaded,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentCyan,
                                disabledContainerColor = BgCardElevated
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (anyPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (anyLoaded) Color(0xFF042029) else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (anyPlaying) "Pause Both" else "Play Both",
                                color = if (anyLoaded) Color(0xFF042029) else TextMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onStopAll,
                            border = BorderStroke(1.dp, BorderSubtle),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop all",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Built-in Demo Melody Split Test
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.isDemoTonePlaying) {
                            AccentEmerald.copy(alpha = 0.14f)
                        } else {
                            BgCardElevated
                        },
                        border = BorderStroke(
                            1.dp,
                            if (state.isDemoTonePlaying) AccentEmerald else BorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleDemoTone() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = if (state.isDemoTonePlaying) AccentEmerald else AccentCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = if (state.isDemoTonePlaying) {
                                            "Playing L/R Split Test Melodies"
                                        } else {
                                            "Test L/R Split (Built-in Melodies)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (state.isDemoTonePlaying) AccentEmerald else TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Left: Warm Chord Pad • Right: Bright Arpeggio",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Text(
                                text = if (state.isDemoTonePlaying) "STOP" else "TRY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isDemoTonePlaying) AccentRose else AccentCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Pure Isolation Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pure Channel Split",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (state.pureIsolation) {
                                    "100% isolated (L=Song 1, R=Song 2)"
                                } else {
                                    "Comfort blend (14% crossfeed between buds)"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Switch(
                            checked = state.pureIsolation,
                            onCheckedChange = onToggleIsolation,
                            colors = SwitchDefaults.colors(checkedTrackColor = AccentCyan)
                        )
                    }
                }
            }
        }

        // Left Earbud Deck
        item {
            DualTrackDeckCard(
                sideCode = "L",
                sideLabel = "Left Earbud",
                accent = AccentCyan,
                track = state.left,
                onPick = onPickLeft,
                onTogglePlay = onToggleLeft,
                onSeek = onSeekLeft,
                onVolumeChange = onVolumeLeft
            )
        }

        // Right Earbud Deck
        item {
            DualTrackDeckCard(
                sideCode = "R",
                sideLabel = "Right Earbud",
                accent = AccentIndigo,
                track = state.right,
                onPick = onPickRight,
                onTogglePlay = onToggleRight,
                onSeek = onSeekRight,
                onVolumeChange = onVolumeRight
            )
        }

        // Helpful Android setting tip
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BgCardElevated,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tip: Make sure 'Mono audio' is turned OFF in Android Accessibility settings so Left and Right earbuds stay fully separated.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun DualTrackDeckCard(
    sideCode: String,
    sideLabel: String,
    accent: Color,
    track: DualTrackState,
    onPick: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Int) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = BgCard,
        border = BorderStroke(
            1.dp,
            if (track.isPlaying) accent.copy(alpha = 0.7f) else BorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sideCode,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sideLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPick,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (track.isLoaded) "Change" else "Pick",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (track.errorMessage != null) {
                Text(
                    text = track.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentRose
                )
            }

            // Seek Slider + Play Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (track.isLoaded) accent else BgCardElevated,
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = onTogglePlay,
                        enabled = track.isLoaded
                    ) {
                        Icon(
                            imageVector = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause $sideLabel",
                            tint = if (track.isLoaded) Color(0xFF042029) else TextMuted
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = if (track.durationMs > 0) {
                            track.positionMs.toFloat() / track.durationMs.toFloat()
                        } else {
                            0f
                        },
                        enabled = track.isLoaded && track.durationMs > 0,
                        onValueChange = { frac ->
                            onSeek((frac * track.durationMs).roundToInt())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = BorderSubtle
                        ),
                        modifier = Modifier.height(26.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatMs(track.positionMs),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = formatMs(track.durationMs),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Channel Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Vol",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = track.volume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = BorderSubtle
                    ),
                    modifier = Modifier.weight(1f).height(24.dp)
                )
                Text(
                    text = "${(track.volume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun formatMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
