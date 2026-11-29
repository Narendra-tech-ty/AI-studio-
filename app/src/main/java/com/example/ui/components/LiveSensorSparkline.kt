package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monitor.LiveSensorTelemetry
import com.example.ui.theme.LocalPrivacyColors
import com.example.ui.theme.TelemetryMonoStyle
import java.util.Locale

@Composable
fun LiveSensorSparklineCard(
    telemetry: LiveSensorTelemetry,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val privacyColors = LocalPrivacyColors.current
    val strokeColor = privacyColors.telemetry
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_sensor_sparkline_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, strokeColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE STREAM • ${telemetry.sensor.typeLabel.uppercase()}",
                        style = TelemetryMonoStyle,
                        color = strokeColor
                    )
                    Text(
                        text = telemetry.sensor.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_live_sensor_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop live sensor stream"
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val width = size.width
                val height = size.height

                // Subtle telemetry grid lines
                for (i in 1..3) {
                    val y = height * (i / 4f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val samples = telemetry.magnitudeHistory
                if (samples.size >= 2) {
                    val minVal = samples.minOrNull() ?: 0f
                    val maxVal = samples.maxOrNull() ?: 1f
                    val span = (maxVal - minVal).takeIf { it > 0.001f } ?: 1f

                    val linePath = Path()
                    val fillPath = Path()
                    val stepX = width / (samples.size - 1).coerceAtLeast(1)

                    samples.forEachIndexed { idx, value ->
                        val x = idx * stepX
                        val norm = ((value - minVal) / span).coerceIn(0f, 1f)
                        val y = height - (norm * (height - 16.dp.toPx()) + 8.dp.toPx())
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, height)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(width, height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                strokeColor.copy(alpha = 0.28f),
                                strokeColor.copy(alpha = 0.0f)
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = strokeColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val axisLabels = listOf("X", "Y", "Z")
                if (telemetry.values.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Waiting for sensor samples...",
                            style = TelemetryMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    telemetry.values.take(3).forEachIndexed { idx, v ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "${axisLabels.getOrElse(idx) { "V$idx" }}: ${String.format(Locale.US, "%.2f", v)}",
                                style = TelemetryMonoStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
