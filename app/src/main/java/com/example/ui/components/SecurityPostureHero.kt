package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPrivacyColors
import com.example.ui.theme.TelemetryMonoStyle

@Composable
fun SecurityPostureHero(
    score: Int,
    postureLabel: String,
    activeCameraCount: Int,
    totalCameraCount: Int,
    isMicRecording: Boolean,
    isMicMuted: Boolean,
    isSentinelRunning: Boolean,
    hardwareSensorCount: Int,
    modifier: Modifier = Modifier
) {
    val privacyColors = LocalPrivacyColors.current
    val hasActiveCapture = activeCameraCount > 0 || isMicRecording

    val accentColor by animateColorAsState(
        targetValue = when {
            hasActiveCapture -> privacyColors.alert
            score >= 85 -> privacyColors.safe
            score >= 60 -> privacyColors.telemetry
            else -> privacyColors.caution
        },
        animationSpec = tween(350),
        label = "hero_accent"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = score / 100f,
        animationSpec = spring(stiffness = 220f),
        label = "posture_sweep"
    )

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("security_posture_hero"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        start = Offset.Zero,
                        end = Offset(900f, 600f)
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isSentinelRunning) privacyColors.safeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (isSentinelRunning) privacyColors.safe.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSentinelRunning) privacyColors.safe.copy(alpha = pulseAlpha)
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                )
                                Text(
                                    text = if (isSentinelRunning) "SENTINEL LIVE" else "SENTINEL STANDBY",
                                    style = TelemetryMonoStyle,
                                    color = if (isSentinelRunning) privacyColors.safe else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = postureLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$hardwareSensorCount hardware sensors indexed • Real-time telemetry",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = MaterialTheme.colorScheme.outlineVariant
                        Canvas(modifier = Modifier.size(92.dp)) {
                            val strokeWidth = 9.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accentColor,
                                startAngle = 135f,
                                sweepAngle = 270f * animatedProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$score",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "SCORE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveSensorPill(
                        modifier = Modifier.weight(1f),
                        icon = if (activeCameraCount > 0) Icons.Rounded.PhotoCamera else Icons.Rounded.VideocamOff,
                        label = "CAMERA",
                        status = if (activeCameraCount > 0) "IN USE ($activeCameraCount)" else "IDLE ($totalCameraCount)",
                        tint = if (activeCameraCount > 0) privacyColors.alert else privacyColors.safe,
                        containerColor = if (activeCameraCount > 0) privacyColors.alertContainer else privacyColors.safeContainer,
                        isPulsing = activeCameraCount > 0,
                        pulseAlpha = pulseAlpha
                    )

                    val micTint = when {
                        isMicRecording -> privacyColors.alert
                        isMicMuted -> privacyColors.safe
                        else -> privacyColors.telemetry
                    }
                    val micContainer = when {
                        isMicRecording -> privacyColors.alertContainer
                        isMicMuted -> privacyColors.safeContainer
                        else -> privacyColors.telemetryContainer
                    }
                    val micStatusText = when {
                        isMicRecording -> "RECORDING"
                        isMicMuted -> "HW MUTED"
                        else -> "IDLE"
                    }
                    LiveSensorPill(
                        modifier = Modifier.weight(1f),
                        icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = "MICROPHONE",
                        status = micStatusText,
                        tint = micTint,
                        containerColor = micContainer,
                        isPulsing = isMicRecording,
                        pulseAlpha = pulseAlpha
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveSensorPill(
    icon: ImageVector,
    label: String,
    status: String,
    tint: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    isPulsing: Boolean,
    pulseAlpha: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor.copy(alpha = if (isPulsing) pulseAlpha else 0.72f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$label status",
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = status,
                    style = TelemetryMonoStyle,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
