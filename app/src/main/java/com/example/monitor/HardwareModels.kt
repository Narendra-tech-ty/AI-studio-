package com.example.monitor

data class CameraLensInfo(
    val id: String,
    val facingLabel: String,
    val isAvailable: Boolean,
    val lastChangedMs: Long = System.currentTimeMillis()
)

data class MicRecordingStatus(
    val isRecordingActive: Boolean = false,
    val activeSessionCount: Int = 0,
    val isHardwareMuted: Boolean = false,
    val activeSourceLabel: String = "Idle",
    val isSilencedByPolicy: Boolean = false
)

data class HardwareSettingsState(
    val isLocationEnabled: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isBluetoothSupported: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val isDeviceSecure: Boolean = false,
    val supportsCameraPrivacyToggle: Boolean = false,
    val supportsMicPrivacyToggle: Boolean = false
)

data class AppPermissionsSnapshot(
    val cameraGranted: Boolean = false,
    val recordAudioGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val cameraRevokePending: Boolean = false,
    val micRevokePending: Boolean = false,
    val locationRevokePending: Boolean = false
)

data class DeviceSensorInfo(
    val name: String,
    val vendor: String,
    val type: Int,
    val typeLabel: String,
    val powerMa: Float,
    val isWakeUp: Boolean,
    val maxRange: Float
)

data class LiveSensorTelemetry(
    val sensor: DeviceSensorInfo,
    val values: List<Float> = emptyList(),
    val magnitudeHistory: List<Float> = emptyList(),
    val sampleCount: Int = 0,
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

data class InstalledAppRiskInfo(
    val packageName: String,
    val appName: String,
    val hasCameraGranted: Boolean,
    val hasMicGranted: Boolean,
    val hasLocationGranted: Boolean
) {
    val riskScore: Int
        get() = (if (hasCameraGranted) 1 else 0) +
            (if (hasMicGranted) 1 else 0) +
            (if (hasLocationGranted) 1 else 0)
}
