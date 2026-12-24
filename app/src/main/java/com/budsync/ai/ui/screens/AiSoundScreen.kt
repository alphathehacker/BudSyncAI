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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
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
    onAmbientGainChange: (Float) -> Unit,
    onMaskingIntensityChange: (Float) -> Unit,
    onVoiceFocusChange: (Boolean) -> Unit,
    onAdaptiveAutoMaskChange: (Boolean) -> Unit
) {
    val activeColor = when (state.mode) {
        AudioControlMode.TRANSPARENCY -> AccentAmber
        AudioControlMode.AI_ANC -> AccentViolet
        AudioControlMode.OFF -> AccentCyan
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(text = "AI Sound Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Software Transparency & Adaptive Noise Control",
                    style = MaterialTheme.typography.labelMedium
                )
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
                                    text = "Currently showing preview analyzer",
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

        // Live Ambient Visualizer Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BgCard,
                border = BorderStroke(1.dp, if (state.isEngineRunning) activeColor.copy(alpha = 0.55f) else BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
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
                                    text = if (state.isSimulatedFeed) "PREVIEW ANALYZER" else "AMBIENT MONITOR",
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

                    Spacer(modifier = Modifier.height(14.dp))

                    SpectrumVisualizer(
                        bars = state.spectrumBars,
                        accentColor = activeColor,
                        isActive = state.isEngineRunning
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        EnergyChip("Rumble", state.lowFreqEnergy, AccentViolet)
                        EnergyChip("Speech", state.midFreqEnergy, AccentAmber)
                        EnergyChip("Chatter", state.highFreqEnergy, AccentCyan)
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
                    subtitle = "No mic pass-through or masking • lowest battery use",
                    icon = Icons.Rounded.GraphicEq,
                    accent = AccentCyan,
                    selected = state.mode == AudioControlMode.OFF,
                    onClick = { onSelectMode(AudioControlMode.OFF) }
                )
                ModeOptionRow(
                    title = "Transparency Mode (Pass-Through)",
                    subtitle = "Hear voices & traffic via phone mic with Voice Focus",
                    icon = Icons.Rounded.Hearing,
                    accent = AccentAmber,
                    selected = state.mode == AudioControlMode.TRANSPARENCY,
                    onClick = { onSelectMode(AudioControlMode.TRANSPARENCY) }
                )
                ModeOptionRow(
                    title = "AI Adaptive Noise Control",
                    subtitle = "Classifies surroundings & blends brown/pink noise masking",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = AccentViolet,
                    selected = state.mode == AudioControlMode.AI_ANC,
                    onClick = { onSelectMode(AudioControlMode.AI_ANC) }
                )
            }
        }

        // Tuning Sliders & Toggles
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

                    // Ambient Gain Slider (Transparency)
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

                    // Noise Masking Slider (AI ANC)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("AI Noise Masking Level", style = MaterialTheme.typography.bodyMedium)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voice Focus Filter", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Emphasizes human speech frequencies (250Hz+)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Switch(
                            checked = state.voiceFocusEnabled,
                            onCheckedChange = onVoiceFocusChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = AccentAmber)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Adaptive Auto-Mask", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Auto-adjusts masking depth to surrounding dB",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Switch(
                            checked = state.adaptiveAutoMask,
                            onCheckedChange = onAdaptiveAutoMaskChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = AccentViolet)
                        )
                    }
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
                            text = "How this works on generic earbuds",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Generic Bluetooth earbuds don't expose hardware ANC chips over standard Bluetooth. BudSync AI runs software mic pass-through for Transparency (wear earbuds to avoid echo) and adaptive brown/pink noise masking based on live ambient sound analysis.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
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
