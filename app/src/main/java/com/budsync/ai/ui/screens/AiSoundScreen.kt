package com.budsync.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budsync.ai.model.AiAudioState
import com.budsync.ai.model.AncProfile
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.ui.components.SpectrumVisualizer
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentViolet
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BgCardElevated
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun AiSoundScreen(
    state: AiAudioState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectMode: (AudioControlMode) -> Unit,
    onSelectProfile: (AncProfile) -> Unit,
    onAlwaysOnChange: (Boolean) -> Unit,
    onAutoPauseCallsChange: (Boolean) -> Unit,
    onSpikeProtectionChange: (Boolean) -> Unit,
    onAmbientGainChange: (Float) -> Unit,
    onMaskingIntensityChange: (Float) -> Unit,
    onVoiceFocusChange: (Boolean) -> Unit,
    onAdaptiveAutoMaskChange: (Boolean) -> Unit
) {
    val activeColor = when {
        state.isPausedForCall -> AccentAmber
        state.mode == AudioControlMode.TRANSPARENCY -> AccentAmber
        state.mode == AudioControlMode.AI_ANC -> AccentViolet
        else -> AccentCyan
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "AI Sound Studio", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Always-On FFT Noise Control & Transparency",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (state.isServiceActive && state.mode != AudioControlMode.OFF) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AccentEmerald.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AccentEmerald)
                        )
                        Text(
                            text = "ALWAYS-ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Mic permission banner if missing
        if (!hasMicPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = AccentAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = AccentAmber
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Enable live microphone",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AccentAmber
                                )
                                Text(
                                    text = "Needed for real-time FFT noise cancellation",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRequestMicPermission,
                            border = BorderStroke(1.dp, AccentAmber),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Allow", color = AccentAmber)
                        }
                    }
                }
            }
        }

        // Live FFT Ambient Visualizer & AI Diagnostics Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BgCard,
                border = BorderStroke(
                    1.dp,
                    if (state.isEngineRunning) activeColor.copy(alpha = 0.6f) else BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (state.isEngineRunning) activeColor else TextSecondary)
                                )
                                Text(
                                    text = when {
                                        state.isPausedForCall -> "PAUSED FOR CALL"
                                        state.isSimulatedFeed -> "PREVIEW FFT ANALYZER"
                                        else -> "512-PT FFT MONITOR"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = state.environment.label,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = state.environment.suggestion,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${state.ambientDb.roundToInt()}",
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeColor
                            )
                            Text(
                                text = "est. dB",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SpectrumVisualizer(
                        bars = state.spectrumBars,
                        accentColor = activeColor,
                        isActive = state.isEngineRunning && !state.isPausedForCall
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Telemetry pills row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryStatCard(
                            label = "Shield",
                            value = "${state.reductionEstimatePercent}%",
                            accent = AccentViolet,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatCard(
                            label = "AI Conf.",
                            value = "${state.aiConfidencePercent}%",
                            accent = AccentEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatCard(
                            label = "Floor",
                            value = "${state.noiseFloorDb.roundToInt()} dB",
                            accent = AccentCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        EnergyChip("Rumble", state.lowFreqEnergy, AccentViolet)
                        EnergyChip("Speech", state.midFreqEnergy, AccentAmber)
                        EnergyChip("Air/Hiss", state.highFreqEnergy, AccentCyan)
                    }
                }
            }
        }

        // Mode Selection Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Select Processing Mode", style = MaterialTheme.typography.titleMedium)

                ModeOptionRow(
                    title = "Standard Playback",
                    subtitle = "No background mic analysis • lowest battery use",
                    icon = Icons.Rounded.GraphicEq,
                    accent = AccentCyan,
                    selected = state.mode == AudioControlMode.OFF,
                    onClick = { onSelectMode(AudioControlMode.OFF) }
                )
                ModeOptionRow(
                    title = "AI Adaptive Noise Cancellation",
                    subtitle = "Always-on FFT classifier + spectral shield & spike damping",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = AccentViolet,
                    selected = state.mode == AudioControlMode.AI_ANC,
                    onClick = { onSelectMode(AudioControlMode.AI_ANC) }
                )
                ModeOptionRow(
                    title = "Transparency Mode (Pass-Through)",
                    subtitle = "Hear voices & surroundings via phone mic with Voice Focus",
                    icon = Icons.Rounded.Hearing,
                    accent = AccentAmber,
                    selected = state.mode == AudioControlMode.TRANSPARENCY,
                    onClick = { onSelectMode(AudioControlMode.TRANSPARENCY) }
                )
            }
        }

        // AI Cancellation Profiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "AI Cancellation Profile", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AncProfile.entries.forEach { profile ->
                        val selected = state.ancProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProfile(profile) },
                            label = {
                                Text(
                                    text = profile.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentViolet.copy(alpha = 0.22f),
                                selectedLabelColor = AccentViolet,
                                containerColor = BgCard,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = AccentViolet
                            )
                        )
                    }
                }
                Text(
                    text = state.ancProfile.description,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Always-On Background & Smart Protection Controls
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(text = "Always-On Protection", style = MaterialTheme.typography.titleMedium)
                    }

                    SettingToggleRow(
                        title = "Always-On Background Service",
                        subtitle = "Keeps AI Noise Control running with screen off or in other apps",
                        checked = state.isAlwaysOnEnabled,
                        accent = AccentEmerald,
                        onCheckedChange = onAlwaysOnChange
                    )

                    SettingToggleRow(
                        title = "Spike Protection (Fast Attack)",
                        subtitle = "Rapidly cushions sudden horns, doors & loud bursts",
                        checked = state.spikeProtectionEnabled,
                        accent = AccentViolet,
                        onCheckedChange = onSpikeProtectionChange
                    )

                    SettingToggleRow(
                        title = "Auto-Pause on Phone Calls",
                        subtitle = "Releases mic cleanly during calls and resumes after",
                        checked = state.autoPauseOnCalls,
                        accent = AccentCyan,
                        onCheckedChange = onAutoPauseCallsChange
                    )
                }
            }
        }

        // Tuning Sliders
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
                    Text(text = "Fine-Tuning", style = MaterialTheme.typography.titleMedium)

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("AI Shield Depth", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${(state.maskingIntensity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentViolet
                            )
                        }
                        Slider(
                            value = state.maskingIntensity,
                            onValueChange = onMaskingIntensityChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentViolet,
                                activeTrackColor = AccentViolet,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Transparency Mic Gain", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${(state.ambientGain * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentAmber
                            )
                        }
                        Slider(
                            value = state.ambientGain,
                            onValueChange = onAmbientGainChange,
                            valueRange = 0.2f..2.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentAmber,
                                activeTrackColor = AccentAmber,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }

                    SettingToggleRow(
                        title = "Adaptive Auto-Mask",
                        subtitle = "Auto-scales shield depth based on live FFT noise floor",
                        checked = state.adaptiveAutoMask,
                        accent = AccentViolet,
                        onCheckedChange = onAdaptiveAutoMaskChange
                    )

                    SettingToggleRow(
                        title = "Voice Focus Filter",
                        subtitle = "High-pass filter emphasizing speech in Transparency Mode",
                        checked = state.voiceFocusEnabled,
                        accent = AccentAmber,
                        onCheckedChange = onVoiceFocusChange
                    )
                }
            }
        }

        // Honest Hardware Note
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
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "How always-on AI cancellation works",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Because generic Bluetooth earbuds don't expose hardware ANC DSP chips, BudSync AI runs an always-on foreground service with 512-point FFT spectral classification, fast spike damping, and tailored brown/pink noise shielding—plus a quick Turn Off button right in your notification shade.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BgCardElevated)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}

@Composable
private fun ModeOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else BgCard,
        border = BorderStroke(1.dp, if (selected) accent else BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = if (selected) 0.25f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall)
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else Color.Transparent)
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun EnergyChip(label: String, level: Float, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = "$label ${(level * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(86.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(BorderSubtle)
        ) {
            Box(
                modifier = Modifier
                    .width((86f * level.coerceIn(0.05f, 1f)).dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}
