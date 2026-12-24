package com.budsync.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.budsync.ai.model.EqPreset
import com.budsync.ai.model.EqualizerState
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentIndigo
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextMuted
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    state: EqualizerState,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBassBoostChange: (Float) -> Unit,
    onVirtualizerChange: (Float) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(text = "Sound Equalizer", style = MaterialTheme.typography.headlineMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (state.isHardwareSupported) AccentEmerald else AccentAmber)
                    )
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Preset chips row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
                    val selected = state.activePreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = {
                            Text(
                                text = preset.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan.copy(alpha = 0.20f),
                            selectedLabelColor = AccentCyan,
                            containerColor = BgCard,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = AccentCyan
                        )
                    )
                }
            }
        }

        // Smooth EQ Curve Preview
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Frequency Response Curve",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = state.activePreset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    EqResponseCurve(
                        levelsDb = state.bands.map { it.levelDb },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )
                }
            }
        }

        // Vertical 5-Band Sliders
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    state.bands.forEach { band ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${if (band.levelDb > 0) "+" else ""}${band.levelDb.roundToInt()}dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            VerticalEqSlider(
                                value = band.levelDb,
                                onValueChange = { onBandChange(band.index, it) },
                                valueRange = -12f..12f,
                                modifier = Modifier.height(170.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = band.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Bass Boost & 3D Virtualizer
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
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bass Boost", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${(state.bassBoost * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentCyan
                            )
                        }
                        Slider(
                            value = state.bassBoost,
                            onValueChange = onBassBoostChange,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentCyan,
                                activeTrackColor = AccentCyan,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("3D Spatial Virtualizer", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${(state.virtualizer * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentIndigo
                            )
                        }
                        Slider(
                            value = state.virtualizer,
                            onValueChange = onVirtualizerChange,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentIndigo,
                                activeTrackColor = AccentIndigo,
                                inactiveTrackColor = BorderSubtle
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalEqSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        colors = SliderDefaults.colors(
            thumbColor = AccentCyan,
            activeTrackColor = AccentCyan,
            inactiveTrackColor = BorderSubtle
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width - placeable.height) / 2,
                        y = (placeable.width - placeable.height) / 2
                    )
                }
            }
            .width(170.dp)
            .height(42.dp)
    )
}

@Composable
private fun EqResponseCurve(levelsDb: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        // Baseline 0dB guide
        drawLine(
            color = BorderSubtle,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = BorderSubtle.copy(alpha = 0.5f),
            start = Offset(0f, midY * 0.45f),
            end = Offset(size.width, midY * 0.45f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = BorderSubtle.copy(alpha = 0.5f),
            start = Offset(0f, midY * 1.55f),
            end = Offset(size.width, midY * 1.55f),
            strokeWidth = 1.dp.toPx()
        )

        if (levelsDb.isEmpty()) return@Canvas
        val points = levelsDb.mapIndexed { idx, db ->
            val x = if (levelsDb.size == 1) size.width / 2f else idx.toFloat() / (levelsDb.size - 1) * size.width
            val norm = (-db.coerceIn(-12f, 12f) / 12f)
            val y = midY + norm * (size.height * 0.40f)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(AccentCyan.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(AccentCyan, AccentIndigo)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        points.forEach { pt ->
            drawCircle(color = AccentCyan, radius = 5.dp.toPx(), center = pt)
            drawCircle(color = BgCard, radius = 2.5.dp.toPx(), center = pt)
        }
    }
}
