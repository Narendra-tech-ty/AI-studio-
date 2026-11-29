package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.AuditEventRow
import com.example.ui.components.BackgroundSentinelCard
import com.example.ui.components.CameraAccessControlCard
import com.example.ui.components.HardwareSettingsMatrix
import com.example.ui.components.MicrophoneAccessControlCard
import com.example.ui.components.SecurityPostureHero
import com.example.ui.theme.LocalPrivacyColors
import com.example.ui.viewmodel.DashboardUiState

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onDismissBanner: () -> Unit,
    onToggleLiveCamera: (Boolean) -> Unit,
    onFlipCameraLens: () -> Unit,
    onToggleCameraPermission: (Boolean) -> Unit,
    onToggleLiveVoice: (Boolean) -> Unit,
    onToggleHardwareMicMute: (Boolean) -> Unit,
    onToggleMicPermission: (Boolean) -> Unit,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    onToggleLocationPermission: (Boolean) -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    onOpenAppPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onViewAllAuditEvents: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp
        val recentEvents = uiState.auditEvents.take(4)

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        StatusBanner(
                            message = uiState.statusBannerMessage,
                            onDismiss = onDismissBanner
                        )
                    }
                    item {
                        SecurityPostureHero(
                            score = uiState.securityPostureScore,
                            postureLabel = uiState.postureLabel,
                            activeCameraCount = uiState.activeCameraCount,
                            totalCameraCount = uiState.cameras.size,
                            isMicRecording = uiState.micStatus.isRecordingActive,
                            isMicMuted = uiState.micStatus.isHardwareMuted,
                            isSentinelRunning = uiState.isBackgroundServiceRunning,
                            hardwareSensorCount = uiState.hardwareSensors.size
                        )
                    }
                    item {
                        BackgroundSentinelCard(
                            isRunning = uiState.isBackgroundServiceRunning,
                            alertCount = uiState.alertCount,
                            sensorCount = uiState.hardwareSensors.size,
                            onToggleSentinel = onToggleBackgroundMonitor
                        )
                    }
                    item {
                        CameraAccessControlCard(
                            cameras = uiState.cameras,
                            permissions = uiState.permissions,
                            supportsOsPrivacyToggle = uiState.hardwareSettings.supportsCameraPrivacyToggle,
                            isCameraLiveOpen = uiState.isCameraLiveOpen,
                            useFrontCamera = uiState.useFrontCamera,
                            onToggleLiveCamera = onToggleLiveCamera,
                            onFlipCameraLens = onFlipCameraLens,
                            onToggleCameraPermission = onToggleCameraPermission,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard,
                            onOpenAppPermissions = onOpenAppPermissions
                        )
                    }
                    item {
                        MicrophoneAccessControlCard(
                            micStatus = uiState.micStatus,
                            voiceCapture = uiState.voiceCapture,
                            permissions = uiState.permissions,
                            onToggleLiveVoice = onToggleLiveVoice,
                            onToggleHardwareMute = onToggleHardwareMicMute,
                            onToggleMicPermission = onToggleMicPermission,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        SectionTitle(title = "Hardware & System Privacy")
                    }
                    item {
                        HardwareSettingsMatrix(
                            hardwareState = uiState.hardwareSettings,
                            permissions = uiState.permissions,
                            onToggleLocationPermission = onToggleLocationPermission,
                            onOpenLocationSettings = onOpenLocationSettings,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onOpenWifiSettings = onOpenWifiSettings,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard,
                            onOpenSecuritySettings = onOpenSecuritySettings,
                            onOpenAppPermissions = onOpenAppPermissions
                        )
                    }
                    item {
                        RecentActivityHeader(onViewAll = onViewAllAuditEvents)
                    }
                    if (recentEvents.isEmpty()) {
                        item { EmptyRecentEventsCard() }
                    } else {
                        items(recentEvents, key = { it.id }) { event ->
                            AuditEventRow(event = event)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        StatusBanner(
                            message = uiState.statusBannerMessage,
                            onDismiss = onDismissBanner
                        )
                    }
                    item {
                        SecurityPostureHero(
                            score = uiState.securityPostureScore,
                            postureLabel = uiState.postureLabel,
                            activeCameraCount = uiState.activeCameraCount,
                            totalCameraCount = uiState.cameras.size,
                            isMicRecording = uiState.micStatus.isRecordingActive,
                            isMicMuted = uiState.micStatus.isHardwareMuted,
                            isSentinelRunning = uiState.isBackgroundServiceRunning,
                            hardwareSensorCount = uiState.hardwareSensors.size
                        )
                    }
                    item {
                        BackgroundSentinelCard(
                            isRunning = uiState.isBackgroundServiceRunning,
                            alertCount = uiState.alertCount,
                            sensorCount = uiState.hardwareSensors.size,
                            onToggleSentinel = onToggleBackgroundMonitor
                        )
                    }
                    item {
                        SectionTitle(title = "Real-Time Camera & Mic Controls")
                    }
                    item {
                        CameraAccessControlCard(
                            cameras = uiState.cameras,
                            permissions = uiState.permissions,
                            supportsOsPrivacyToggle = uiState.hardwareSettings.supportsCameraPrivacyToggle,
                            isCameraLiveOpen = uiState.isCameraLiveOpen,
                            useFrontCamera = uiState.useFrontCamera,
                            onToggleLiveCamera = onToggleLiveCamera,
                            onFlipCameraLens = onFlipCameraLens,
                            onToggleCameraPermission = onToggleCameraPermission,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard,
                            onOpenAppPermissions = onOpenAppPermissions
                        )
                    }
                    item {
                        MicrophoneAccessControlCard(
                            micStatus = uiState.micStatus,
                            voiceCapture = uiState.voiceCapture,
                            permissions = uiState.permissions,
                            onToggleLiveVoice = onToggleLiveVoice,
                            onToggleHardwareMute = onToggleHardwareMicMute,
                            onToggleMicPermission = onToggleMicPermission,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard
                        )
                    }
                    item {
                        SectionTitle(title = "Hardware & System Settings")
                    }
                    item {
                        HardwareSettingsMatrix(
                            hardwareState = uiState.hardwareSettings,
                            permissions = uiState.permissions,
                            onToggleLocationPermission = onToggleLocationPermission,
                            onOpenLocationSettings = onOpenLocationSettings,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onOpenWifiSettings = onOpenWifiSettings,
                            onOpenPrivacyDashboard = onOpenPrivacyDashboard,
                            onOpenSecuritySettings = onOpenSecuritySettings,
                            onOpenAppPermissions = onOpenAppPermissions
                        )
                    }
                    item {
                        RecentActivityHeader(onViewAll = onViewAllAuditEvents)
                    }
                    if (recentEvents.isEmpty()) {
                        item { EmptyRecentEventsCard() }
                    } else {
                        items(recentEvents, key = { it.id }) { event ->
                            AuditEventRow(event = event)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(
    message: String?,
    onDismiss: () -> Unit
) {
    val privacyColors = LocalPrivacyColors.current
    AnimatedVisibility(visible = message != null) {
        if (message != null) {
            Surface(
                color = privacyColors.telemetryContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, privacyColors.telemetry.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = privacyColors.telemetry
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notification"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun RecentActivityHeader(onViewAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Recent Sensor Activity",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(
            onClick = onViewAll,
            modifier = Modifier.testTag("view_all_audit_button")
        ) {
            Text("View Full Log")
        }
    }
}

@Composable
private fun EmptyRecentEventsCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "No background sensor events yet",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Enable Background Sensor Sentinel or toggle camera/mic controls above to record real-time hardware transitions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
