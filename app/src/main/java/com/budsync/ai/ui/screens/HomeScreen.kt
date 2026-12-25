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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.budsync.ai.model.AiAudioState
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.model.EarbudsState
import com.budsync.ai.model.MediaState
import com.budsync.ai.ui.components.BatteryArcGauge
import com.budsync.ai.ui.components.EarbudsHeroGraphic
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentViolet
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BgCardElevated
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextMuted
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    earbudsState: EarbudsState,
    aiState: AiAudioState,
    mediaState: MediaState,
    onRefresh: () -> Unit,
    onEnableDemo: () -> Unit,
    onDisableDemo: () -> Unit,
    onShowPopup: () -> Unit,
    onSelectMode: (AudioControlMode) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestBtPermission: () -> Unit,
    aiHasKey: Boolean = false,
    onOpenAiTalk: () -> Unit = {}
) {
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
                Column {
                    Text(
                        text = "BudSync AI",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = if (earbudsState.isDemoMode) {
                            "Demo Preview Mode"
                        } else {
                            "Universal Bluetooth Companion"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (earbudsState.isDemoMode) AccentAmber else TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = BgCard,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        IconButton(onClick = onRefresh, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh earbuds",
                                tint = AccentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hero Earbuds Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    AccentCyan.copy(alpha = if (earbudsState.isConnected) 0.10f else 0.03f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Status Pill
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (earbudsState.isConnected) {
                                            AccentEmerald.copy(alpha = 0.14f)
                                        } else {
                                            BgCardElevated
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (earbudsState.isConnected) AccentEmerald else TextMuted
                                        )
                                )
                                Text(
                                    text = if (earbudsState.isConnected) "Connected" else "Disconnected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (earbudsState.isConnected) AccentEmerald else TextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                text = "Updated ${earbudsState.lastUpdatedLabel}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EarbudsHeroGraphic(
                                isConnected = earbudsState.isConnected,
                                activeMode = aiState.mode,
                                size = 148.dp
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                BatteryArcGauge(batteryLevel = earbudsState.batteryLevel)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = earbudsState.deviceName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = earbudsState.connectionNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onShowPopup,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Preview Popup",
                                    color = Color(0xFF042029),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (earbudsState.isDemoMode) {
                                OutlinedButton(
                                    onClick = onDisableDemo,
                                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Exit Demo", color = AccentAmber)
                                }
                            } else if (!earbudsState.isConnected) {
                                OutlinedButton(
                                    onClick = onEnableDemo,
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Demo Mode", color = TextPrimary)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("BT Settings", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Talk with AI (Earbuds Voice Assistant)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = AccentViolet.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AccentViolet.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onOpenAiTalk() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AccentViolet.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Talk with AI",
                                tint = AccentViolet,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Talk with AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (aiHasKey) {
                                    "Nemotron connected • Tap to speak via earbuds"
                                } else {
                                    "Voice commands + add Nemotron key for AI chat"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aiHasKey) AccentEmerald else TextSecondary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentViolet
                    ) {
                        Text(
                            text = "TALK",
                            color = Color(0xFF1E1038),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Quick Sound Mode Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Listening Mode",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (aiState.isServiceActive && aiState.mode != AudioControlMode.OFF) {
                        val badgeLabel = when {
                            aiState.mode == AudioControlMode.TRANSPARENCY -> "● Always-On • Hiss Gate"
                            aiState.maskSoundType == com.budsync.ai.model.MaskSoundType.SILENT -> "● Always-On • Silent"
                            else -> "● Always-On • ${aiState.maskSoundType.label}"
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickModeCard(
                        title = "Standard",
                        icon = Icons.Rounded.GraphicEq,
                        selected = aiState.mode == AudioControlMode.OFF,
                        accent = AccentCyan,
                        onClick = { onSelectMode(AudioControlMode.OFF) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickModeCard(
                        title = "Transparency",
                        icon = Icons.Rounded.Hearing,
                        selected = aiState.mode == AudioControlMode.TRANSPARENCY,
                        accent = AccentAmber,
                        onClick = { onSelectMode(AudioControlMode.TRANSPARENCY) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickModeCard(
                        title = "AI ANC",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = aiState.mode == AudioControlMode.AI_ANC,
                        accent = AccentViolet,
                        onClick = { onSelectMode(AudioControlMode.AI_ANC) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Media & Volume Quick Controls
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Media & Volume",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = mediaState.lastActionHint,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = "${mediaState.volumePercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                imageVector = if (mediaState.isMuted) {
                                    Icons.Rounded.VolumeOff
                                } else {
                                    Icons.Rounded.VolumeUp
                                },
                                contentDescription = "Toggle mute",
                                tint = if (mediaState.isMuted) TextMuted else AccentCyan
                            )
                        }
                        Slider(
                            value = mediaState.volumeFraction,
                            onValueChange = onVolumeChange,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentCyan,
                                activeTrackColor = AccentCyan,
                                inactiveTrackColor = BorderSubtle
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BgCardElevated,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(onClick = onPrev) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous track",
                                    tint = TextPrimary
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = AccentCyan,
                            modifier = Modifier.size(58.dp)
                        ) {
                            IconButton(onClick = onPlayPause) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) {
                                        Icons.Rounded.Pause
                                    } else {
                                        Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = "Play or pause",
                                    tint = Color(0xFF042029),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = BgCardElevated,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(onClick = onNext) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next track",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Paired Earbuds List
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Paired Audio Devices",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentCyan,
                            modifier = Modifier.clickable { onOpenSettings() }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (earbudsState.pairedDevices.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No Bluetooth audio devices found yet. Grant Bluetooth permission or pair your earbuds in Android settings.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            OutlinedButton(
                                onClick = onRequestBtPermission,
                                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = AccentCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Grant Bluetooth Access", color = AccentCyan)
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            earbudsState.pairedDevices.forEach { dev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BgCardElevated)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bluetooth,
                                            contentDescription = null,
                                            tint = if (dev.isConnected) AccentEmerald else TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = dev.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (dev.isConnected) "Active audio output" else "Paired",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dev.isConnected) AccentEmerald else TextMuted
                                            )
                                        }
                                    }
                                    Text(
                                        text = dev.batteryLevel?.let { "$it%" } ?: "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (dev.batteryLevel != null) AccentEmerald else TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickModeCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else BgCard,
        border = BorderStroke(1.dp, if (selected) accent else BorderSubtle),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else TextPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
