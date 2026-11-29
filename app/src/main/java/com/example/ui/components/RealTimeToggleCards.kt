package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monitor.AppPermissionsSnapshot
import com.example.monitor.CameraLensInfo
import com.example.monitor.MicRecordingStatus
import com.example.monitor.VoiceCaptureState
import com.example.ui.theme.LocalPrivacyColors
import com.example.ui.theme.TelemetryMonoStyle
import java.util.Locale

@Composable
fun CameraAccessControlCard(
    cameras: List<CameraLensInfo>,
    permissions: AppPermissionsSnapshot,
    supportsOsPrivacyToggle: Boolean,
    isCameraLiveOpen: Boolean,
    useFrontCamera: Boolean,
    onToggleLiveCamera: (Boolean) -> Unit,
    onFlipCameraLens: () -> Unit,
    onToggleCameraPermission: (Boolean) -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    onOpenAppPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val privacyColors = LocalPrivacyColors.current
    val activeCount = cameras.count { !it.isAvailable }
    val statusColor = when {
        isCameraLiveOpen || activeCount > 0 -> privacyColors.alert
        permissions.cameraGranted -> privacyColors.telemetry
        else -> privacyColors.safe
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isCameraLiveOpen) privacyColors.alert.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Camera hardware",
                            tint = statusColor,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Open Camera & Guard",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitle = when {
                            isCameraLiveOpen -> "LIVE FEED OPEN • Toggle off to close lens"
                            activeCount > 0 -> "LIVE: $activeCount camera lens in use by app"
                            permissions.cameraGranted -> "Toggle ON to open live camera preview"
                            else -> "Toggle ON to grant permission & open camera"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCameraLiveOpen || activeCount > 0) privacyColors.alert
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isCameraLiveOpen,
                    onCheckedChange = onToggleLiveCamera,
                    modifier = Modifier.testTag("camera_live_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = privacyColors.alert
                    )
                )
            }

            AnimatedVisibility(visible = isCameraLiveOpen) {
                CameraPreviewBox(
                    useFrontCamera = useFrontCamera,
                    onFlipLens = onFlipCameraLens
                )
            }

            if (cameras.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cameras.take(3).forEach { cam ->
                        val chipColor = if (cam.isAvailable) privacyColors.safe else privacyColors.alert
                        Surface(
                            color = chipColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = "${cam.facingLabel.uppercase()} #${cam.id}: ${if (cam.isAvailable) "IDLE" else "BUSY"}",
                                style = TelemetryMonoStyle,
                                color = chipColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ToggleRowItem(
                title = "Camera Permission",
                subtitle = when {
                    permissions.cameraRevokePending -> "Revocation queued on restart"
                    permissions.cameraGranted -> "CAMERA granted"
                    else -> "CAMERA blocked"
                },
                checked = permissions.cameraGranted && !permissions.cameraRevokePending,
                onCheckedChange = onToggleCameraPermission,
                checkedTrackColor = privacyColors.telemetry,
                testTag = "camera_permission_switch"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPrivacyDashboard,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("camera_os_privacy_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (supportsOsPrivacyToggle) "OS Camera Kill Switch" else "Privacy Settings",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onOpenAppPermissions,
                    modifier = Modifier.testTag("camera_app_settings_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open app permissions",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("App Perms", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun MicrophoneAccessControlCard(
    micStatus: MicRecordingStatus,
    voiceCapture: VoiceCaptureState,
    permissions: AppPermissionsSnapshot,
    onToggleLiveVoice: (Boolean) -> Unit,
    onToggleHardwareMute: (Boolean) -> Unit,
    onToggleMicPermission: (Boolean) -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val privacyColors = LocalPrivacyColors.current
    val headerTint = when {
        voiceCapture.isCapturing || micStatus.isRecordingActive -> privacyColors.alert
        micStatus.isHardwareMuted -> privacyColors.safe
        else -> privacyColors.telemetry
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (voiceCapture.isCapturing) privacyColors.alert.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = headerTint.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                voiceCapture.isCapturing -> Icons.Rounded.GraphicEq
                                micStatus.isHardwareMuted -> Icons.Rounded.MicOff
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = "Microphone and voice hardware",
                            tint = headerTint,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Mic & Voice Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val micDetail = when {
                            voiceCapture.isCapturing ->
                                "VOICE LIVE • ${String.format(Locale.US, "%.1f dBFS", voiceCapture.decibels)}"
                            micStatus.isRecordingActive ->
                                "ACTIVE CAPTURE (${micStatus.activeSessionCount} stream • ${micStatus.activeSourceLabel})"
                            micStatus.isHardwareMuted ->
                                "System audio input muted in real time"
                            else ->
                                "Toggle ON to open live voice & audio meter"
                        }
                        Text(
                            text = micDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceCapture.isCapturing || micStatus.isRecordingActive) privacyColors.alert
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = voiceCapture.isCapturing,
                    onCheckedChange = onToggleLiveVoice,
                    modifier = Modifier.testTag("mic_live_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = privacyColors.alert
                    )
                )
            }

            AnimatedVisibility(visible = voiceCapture.isCapturing || voiceCapture.errorMessage != null) {
                LiveVoiceMeterBox(
                    voiceCapture = voiceCapture,
                    isHardwareMuted = micStatus.isHardwareMuted
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ToggleRowItem(
                title = "Hardware Mic Mute",
                subtitle = if (micStatus.isHardwareMuted) "Input muted via AudioManager" else "Microphone input unmuted",
                checked = micStatus.isHardwareMuted,
                onCheckedChange = onToggleHardwareMute,
                checkedTrackColor = privacyColors.safe,
                testTag = "mic_mute_switch"
            )

            ToggleRowItem(
                title = "App Mic Permission",
                subtitle = when {
                    permissions.micRevokePending -> "Revocation queued on restart"
                    permissions.recordAudioGranted -> "RECORD_AUDIO granted"
                    else -> "RECORD_AUDIO blocked"
                },
                checked = permissions.recordAudioGranted && !permissions.micRevokePending,
                onCheckedChange = onToggleMicPermission,
                checkedTrackColor = privacyColors.telemetry,
                testTag = "mic_permission_switch"
            )

            OutlinedButton(
                onClick = onOpenPrivacyDashboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mic_os_privacy_button"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open OS Mic Privacy & Kill Switch", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LiveVoiceMeterBox(
    voiceCapture: VoiceCaptureState,
    isHardwareMuted: Boolean
) {
    val privacyColors = LocalPrivacyColors.current
    val barColor = if (isHardwareMuted) privacyColors.caution else privacyColors.alert

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_voice_meter_box"),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, barColor.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (voiceCapture.errorMessage != null) {
                Text(
                    text = voiceCapture.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = privacyColors.alert
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHardwareMuted) "VOICE STREAM (HW MUTED)" else "LIVE VOICE INPUT",
                        style = TelemetryMonoStyle,
                        color = barColor
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f dBFS", voiceCapture.decibels),
                        style = TelemetryMonoStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    val bars = voiceCapture.waveformBars
                    if (bars.isNotEmpty()) {
                        val gap = 4.dp.toPx()
                        val totalGap = gap * (bars.size - 1)
                        val barWidth = ((size.width - totalGap) / bars.size).coerceAtLeast(2.dp.toPx())
                        bars.forEachIndexed { idx, level ->
                            val barHeight = (level * size.height).coerceAtLeast(4.dp.toPx())
                            val x = idx * (barWidth + gap)
                            val y = (size.height - barHeight) / 2f
                            drawRoundRect(
                                color = barColor.copy(alpha = 0.35f + (level * 0.65f)),
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackgroundSentinelCard(
    isRunning: Boolean,
    alertCount: Int,
    sensorCount: Int,
    onToggleSentinel: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val privacyColors = LocalPrivacyColors.current
    val tint = if (isRunning) privacyColors.safe else MaterialTheme.colorScheme.primary

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isRunning) privacyColors.safeContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            if (isRunning) privacyColors.safe.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = tint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = "Background sensor sentinel",
                        tint = tint,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column {
                    Text(
                        text = "Background Sensor Sentinel",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isRunning) {
                            "Active foreground monitor • $alertCount alerts logged"
                        } else {
                            "Enable 24/7 background camera, mic & $sensorCount-sensor audit"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = isRunning,
                onCheckedChange = onToggleSentinel,
                modifier = Modifier.testTag("background_monitor_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = privacyColors.safe
                )
            )
        }
    }
}

@Composable
private fun ToggleRowItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    checkedTrackColor: Color,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = checkedTrackColor
            )
        )
    }
}
