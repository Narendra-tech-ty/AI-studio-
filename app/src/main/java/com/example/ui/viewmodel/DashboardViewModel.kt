package com.example.ui.viewmodel

import android.Manifest
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SensorAuditRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AuditCategory
import com.example.data.local.AuditSeverity
import com.example.data.local.PrivacyMonitorSettings
import com.example.data.local.PrivacyPreferencesDataStore
import com.example.data.local.SensorAuditEntity
import com.example.monitor.AppPermissionsSnapshot
import com.example.monitor.CameraLensInfo
import com.example.monitor.DeviceSensorInfo
import com.example.monitor.HardwarePrivacyMonitor
import com.example.monitor.HardwareSettingsState
import com.example.monitor.InstalledAppRiskInfo
import com.example.monitor.LiveSensorTelemetry
import com.example.monitor.LiveVoiceCaptureManager
import com.example.monitor.MicRecordingStatus
import com.example.monitor.SensorMonitorService
import com.example.monitor.VoiceCaptureState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardUiState(
    val cameras: List<CameraLensInfo> = emptyList(),
    val micStatus: MicRecordingStatus = MicRecordingStatus(),
    val hardwareSettings: HardwareSettingsState = HardwareSettingsState(),
    val permissions: AppPermissionsSnapshot = AppPermissionsSnapshot(),
    val monitorSettings: PrivacyMonitorSettings = PrivacyMonitorSettings(),
    val isBackgroundServiceRunning: Boolean = false,
    val hardwareSensors: List<DeviceSensorInfo> = emptyList(),
    val selectedLiveSensor: LiveSensorTelemetry? = null,
    val installedAppsAudit: List<InstalledAppRiskInfo> = emptyList(),
    val isAuditingApps: Boolean = false,
    val auditEvents: List<SensorAuditEntity> = emptyList(),
    val selectedAuditFilter: AuditCategory? = null,
    val alertCount: Int = 0,
    val statusBannerMessage: String? = null,
    val isCameraLiveOpen: Boolean = false,
    val useFrontCamera: Boolean = false,
    val voiceCapture: VoiceCaptureState = VoiceCaptureState()
) {
    val activeCameraCount: Int
        get() = cameras.count { !it.isAvailable }

    val securityPostureScore: Int
        get() {
            var score = 0
            if (hardwareSettings.isDeviceSecure) score += 25
            if (isBackgroundServiceRunning) score += 25
            if (activeCameraCount == 0) score += 20
            if (micStatus.isHardwareMuted) score += 20 else if (!micStatus.isRecordingActive) score += 12
            if (!hardwareSettings.isLocationEnabled) score += 10 else score += 4
            return score.coerceIn(0, 100)
        }

    val postureLabel: String
        get() = when {
            activeCameraCount > 0 || micStatus.isRecordingActive -> "Sensor Active"
            securityPostureScore >= 85 -> "Shield Hardened"
            securityPostureScore >= 60 -> "Guarded"
            else -> "Attention Needed"
        }
}

class DashboardViewModel(
    private val appContext: Context,
    private val monitor: HardwarePrivacyMonitor,
    private val repository: SensorAuditRepository
) : ViewModel() {

    private val _hardwareSensors = MutableStateFlow<List<DeviceSensorInfo>>(emptyList())
    private val _liveTelemetry = MutableStateFlow<LiveSensorTelemetry?>(null)
    private val _installedApps = MutableStateFlow<List<InstalledAppRiskInfo>>(emptyList())
    private val _isAuditingApps = MutableStateFlow(false)
    private val _selectedAuditFilter = MutableStateFlow<AuditCategory?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _isCameraLiveOpen = MutableStateFlow(false)
    private val _useFrontCamera = MutableStateFlow(false)

    private val voiceCaptureManager = LiveVoiceCaptureManager(appContext)
    private var telemetryJob: Job? = null

    val uiState: StateFlow<DashboardUiState> = combine(
        monitor.cameras,
        monitor.micStatus,
        monitor.hardwareSettings,
        monitor.permissions,
        repository.settings,
        SensorMonitorService.isRunning,
        _hardwareSensors,
        _liveTelemetry,
        _installedApps,
        _isAuditingApps,
        repository.allEvents,
        _selectedAuditFilter,
        repository.alertCount,
        _statusBanner,
        _isCameraLiveOpen,
        _useFrontCamera,
        voiceCaptureManager.state
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val cameras = values[0] as List<CameraLensInfo>
        val mic = values[1] as MicRecordingStatus
        val hw = values[2] as HardwareSettingsState
        val perms = values[3] as AppPermissionsSnapshot
        val settings = values[4] as PrivacyMonitorSettings
        val serviceRunning = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val sensors = values[6] as List<DeviceSensorInfo>
        val live = values[7] as LiveSensorTelemetry?
        @Suppress("UNCHECKED_CAST")
        val apps = values[8] as List<InstalledAppRiskInfo>
        val auditingApps = values[9] as Boolean
        @Suppress("UNCHECKED_CAST")
        val events = values[10] as List<SensorAuditEntity>
        val filter = values[11] as AuditCategory?
        val alerts = values[12] as Int
        val banner = values[13] as String?
        val cameraLiveOpen = values[14] as Boolean
        val useFront = values[15] as Boolean
        val voiceState = values[16] as VoiceCaptureState

        val filteredEvents = if (filter == null) events else events.filter { it.category == filter }

        DashboardUiState(
            cameras = cameras,
            micStatus = mic,
            hardwareSettings = hw,
            permissions = perms,
            monitorSettings = settings,
            isBackgroundServiceRunning = serviceRunning,
            hardwareSensors = sensors,
            selectedLiveSensor = live,
            installedAppsAudit = apps,
            isAuditingApps = auditingApps,
            auditEvents = filteredEvents,
            selectedAuditFilter = filter,
            alertCount = alerts,
            statusBannerMessage = banner,
            isCameraLiveOpen = cameraLiveOpen,
            useFrontCamera = useFront,
            voiceCapture = voiceState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    init {
        monitor.startForegroundObserving { categoryName, title, detail, isAlert ->
            val category = runCatching { AuditCategory.valueOf(categoryName) }
                .getOrDefault(AuditCategory.SYSTEM)
            val severity = if (isAlert) AuditSeverity.ALERT else AuditSeverity.INFO
            viewModelScope.launch {
                repository.logEvent(
                    category = category,
                    title = title,
                    detail = detail,
                    severity = severity,
                    isBackground = false
                )
            }
        }
        loadHardwareSensors()
        refreshInstalledAppsAudit()
    }

    override fun onCleared() {
        telemetryJob?.cancel()
        voiceCaptureManager.stop()
        monitor.stopForegroundObserving()
        super.onCleared()
    }

    fun refreshAllStates() {
        monitor.refreshAllStates()
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun setCameraLiveOpen(open: Boolean) {
        _isCameraLiveOpen.value = open
        viewModelScope.launch {
            repository.logEvent(
                category = AuditCategory.CAMERA,
                title = if (open) "Live Camera Opened" else "Live Camera Closed",
                detail = if (open) {
                    "Camera preview opened directly via dashboard toggle."
                } else {
                    "Camera preview closed and hardware lens released."
                },
                severity = if (open) AuditSeverity.WARNING else AuditSeverity.SAFE
            )
        }
    }

    fun toggleCameraLens() {
        _useFrontCamera.value = !_useFrontCamera.value
    }

    fun setVoiceCaptureOpen(open: Boolean) {
        if (open) {
            val started = voiceCaptureManager.start(viewModelScope)
            if (started) {
                viewModelScope.launch {
                    repository.logEvent(
                        category = AuditCategory.MICROPHONE,
                        title = "Live Voice Access Started",
                        detail = "Real-time microphone audio capture opened via dashboard toggle.",
                        severity = AuditSeverity.WARNING
                    )
                }
            }
        } else {
            voiceCaptureManager.stop()
            viewModelScope.launch {
                repository.logEvent(
                    category = AuditCategory.MICROPHONE,
                    title = "Live Voice Access Stopped",
                    detail = "Microphone audio stream closed and hardware released.",
                    severity = AuditSeverity.SAFE
                )
            }
        }
    }

    fun toggleMicrophoneHardwareMute(targetMuted: Boolean) {
        val success = monitor.setMicrophoneHardwareMute(targetMuted)
        viewModelScope.launch {
            repository.logEvent(
                category = AuditCategory.MICROPHONE,
                title = if (targetMuted) "Microphone Muted" else "Microphone Unmuted",
                detail = if (success) {
                    if (targetMuted) "System audio input muted in real time." else "System audio input restored."
                } else {
                    "Audio manager rejected mute change; verify OS mic privacy switch."
                },
                severity = if (targetMuted) AuditSeverity.SAFE else AuditSeverity.WARNING
            )
        }
        if (!success) {
            _statusBanner.value = "OS audio policy prevented mute change. Open Privacy Settings for global kill switch."
        }
    }

    fun onPermissionRequestResult(permission: String, granted: Boolean) {
        if (granted) {
            monitor.clearPendingRevoke(permission)
        }
        monitor.refreshAllStates()
        val label = when (permission) {
            Manifest.permission.CAMERA -> "Camera"
            Manifest.permission.RECORD_AUDIO -> "Microphone"
            Manifest.permission.ACCESS_COARSE_LOCATION -> "Coarse Location"
            Manifest.permission.POST_NOTIFICATIONS -> "Notifications"
            else -> permission
        }
        val category = when (permission) {
            Manifest.permission.CAMERA -> AuditCategory.CAMERA
            Manifest.permission.RECORD_AUDIO -> AuditCategory.MICROPHONE
            else -> AuditCategory.PERMISSION
        }
        viewModelScope.launch {
            repository.logEvent(
                category = category,
                title = "$label Permission ${if (granted) "Granted" else "Denied"}",
                detail = if (granted) {
                    "Runtime access enabled for $label telemetry and guard checks."
                } else {
                    "Runtime access remains blocked for $label."
                },
                severity = if (granted) AuditSeverity.INFO else AuditSeverity.SAFE
            )
        }
    }

    fun revokeAppPermission(permission: String, label: String, onOpenSettingsFallback: () -> Unit) {
        val queued = monitor.queuePermissionRevocation(permission)
        viewModelScope.launch {
            repository.logEvent(
                category = AuditCategory.PERMISSION,
                title = "$label Revocation Requested",
                detail = if (queued) {
                    "Self-revocation queued (effective on process restart) or via App Settings."
                } else {
                    "Opened Android App Permissions to revoke $label immediately."
                },
                severity = AuditSeverity.SAFE
            )
        }
        if (queued) {
            _statusBanner.value = "$label revocation queued for next app restart. Tap Settings to revoke immediately."
        } else {
            onOpenSettingsFallback()
        }
    }

    fun toggleBackgroundMonitor(enable: Boolean) {
        viewModelScope.launch {
            repository.setBackgroundMonitorEnabled(enable)
        }
        if (enable) {
            SensorMonitorService.start(appContext)
            _statusBanner.value = "Background Sentinel started — watching camera, mic & radio changes."
        } else {
            SensorMonitorService.stop(appContext)
            _statusBanner.value = "Background Sentinel paused."
        }
    }

    fun selectLiveSensor(sensor: DeviceSensorInfo?) {
        telemetryJob?.cancel()
        if (sensor == null) {
            _liveTelemetry.value = null
            return
        }
        telemetryJob = viewModelScope.launch {
            monitor.observeSensorTelemetry(sensor).collect { sample ->
                _liveTelemetry.value = sample
            }
        }
    }

    fun selectAuditFilter(category: AuditCategory?) {
        _selectedAuditFilter.value = category
    }

    fun clearAuditHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _statusBanner.value = "Background sensor audit log cleared."
        }
    }

    fun logSettingsRedirect(targetName: String) {
        viewModelScope.launch {
            repository.logEvent(
                category = AuditCategory.HARDWARE,
                title = "Opened $targetName",
                detail = "Navigated to Android system settings for hardware/privacy control.",
                severity = AuditSeverity.INFO
            )
        }
    }

    fun refreshInstalledAppsAudit() {
        viewModelScope.launch {
            _isAuditingApps.value = true
            val list = withContext(Dispatchers.Default) {
                monitor.auditInstalledAppsWithPermissions()
            }
            _installedApps.value = list
            _isAuditingApps.value = false
        }
    }

    private fun loadHardwareSensors() {
        viewModelScope.launch {
            val sensors = withContext(Dispatchers.Default) {
                monitor.getHardwareSensors()
            }
            _hardwareSensors.value = sensors
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            val db = AppDatabase.getInstance(appCtx)
            val repo = SensorAuditRepository(
                dao = db.sensorAuditDao(),
                preferences = PrivacyPreferencesDataStore(appCtx)
            )
            val monitor = HardwarePrivacyMonitor(appCtx)
            return DashboardViewModel(appCtx, monitor, repo) as T
        }
    }
}
