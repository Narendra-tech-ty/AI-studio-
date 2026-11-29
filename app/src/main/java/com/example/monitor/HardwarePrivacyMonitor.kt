package com.example.monitor

import android.Manifest
import android.app.KeyguardManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.SensorPrivacyManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.sqrt

class HardwarePrivacyMonitor(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val cameraManager =
        appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val keyguardManager =
        appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    private val pendingRevokes = mutableSetOf<String>()
    private var isMonitoringCallbacksRegistered = false
    private var onHardwareEventCallback: ((category: String, title: String, detail: String, isAlert: Boolean) -> Unit)? = null

    private val _cameras = MutableStateFlow<List<CameraLensInfo>>(emptyList())
    val cameras: StateFlow<List<CameraLensInfo>> = _cameras.asStateFlow()

    private val _micStatus = MutableStateFlow(readCurrentMicStatus())
    val micStatus: StateFlow<MicRecordingStatus> = _micStatus.asStateFlow()

    private val _hardwareSettings = MutableStateFlow(readHardwareSettings())
    val hardwareSettings: StateFlow<HardwareSettingsState> = _hardwareSettings.asStateFlow()

    private val _permissions = MutableStateFlow(readPermissionsSnapshot())
    val permissions: StateFlow<AppPermissionsSnapshot> = _permissions.asStateFlow()

    private val cameraAvailabilityCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) {
            updateCameraAvailability(cameraId, isAvailable = true)
        }

        override fun onCameraUnavailable(cameraId: String) {
            updateCameraAvailability(cameraId, isAvailable = false)
            onHardwareEventCallback?.invoke(
                "CAMERA",
                "Camera $cameraId Active",
                "Lens ${facingForCamera(cameraId)} became unavailable (actively accessed by an app).",
                true
            )
        }
    }

    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val prevActive = _micStatus.value.isRecordingActive
            val updated = readCurrentMicStatus(configs)
            _micStatus.value = updated
            if (!prevActive && updated.isRecordingActive) {
                onHardwareEventCallback?.invoke(
                    "MICROPHONE",
                    "Microphone Capture Detected",
                    "Active audio recording session (${updated.activeSourceLabel}).",
                    true
                )
            } else if (prevActive && !updated.isRecordingActive) {
                onHardwareEventCallback?.invoke(
                    "MICROPHONE",
                    "Microphone Capture Stopped",
                    "No active audio recording sessions remain.",
                    false
                )
            }
        }
    }

    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                AudioManager.ACTION_MICROPHONE_MUTE_CHANGED -> {
                    _micStatus.value = readCurrentMicStatus()
                    val muted = _micStatus.value.isHardwareMuted
                    onHardwareEventCallback?.invoke(
                        "MICROPHONE",
                        if (muted) "Microphone Hardware Muted" else "Microphone Hardware Unmuted",
                        if (muted) "System audio input mute engaged." else "System audio input mute released.",
                        false
                    )
                }
                LocationManager.PROVIDERS_CHANGED_ACTION,
                BluetoothAdapter.ACTION_STATE_CHANGED,
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    _hardwareSettings.value = readHardwareSettings()
                }
            }
        }
    }

    fun startForegroundObserving(
        onEvent: ((category: String, title: String, detail: String, isAlert: Boolean) -> Unit)? = null
    ) {
        onHardwareEventCallback = onEvent
        seedInitialCameraList()
        refreshAllStates()
        if (isMonitoringCallbacksRegistered) return

        runCatching {
            cameraManager?.registerAvailabilityCallback(cameraAvailabilityCallback, mainHandler)
        }
        runCatching {
            audioManager?.registerAudioRecordingCallback(audioRecordingCallback, mainHandler)
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_MICROPHONE_MUTE_CHANGED)
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                systemStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        isMonitoringCallbacksRegistered = true
    }

    fun stopForegroundObserving() {
        if (!isMonitoringCallbacksRegistered) return
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraAvailabilityCallback) }
        runCatching { audioManager?.unregisterAudioRecordingCallback(audioRecordingCallback) }
        runCatching { appContext.unregisterReceiver(systemStateReceiver) }
        isMonitoringCallbacksRegistered = false
        onHardwareEventCallback = null
    }

    fun refreshAllStates() {
        if (_cameras.value.isEmpty()) {
            seedInitialCameraList()
        }
        _micStatus.value = readCurrentMicStatus()
        _hardwareSettings.value = readHardwareSettings()
        _permissions.value = readPermissionsSnapshot()
    }

    fun setMicrophoneHardwareMute(muted: Boolean): Boolean {
        val am = audioManager ?: return false
        return runCatching {
            am.isMicrophoneMute = muted
            _micStatus.value = readCurrentMicStatus()
            am.isMicrophoneMute == muted
        }.getOrDefault(false)
    }

    fun queuePermissionRevocation(permission: String): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                appContext.revokeSelfPermissionOnKill(permission)
                pendingRevokes.add(permission)
                _permissions.value = readPermissionsSnapshot()
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    fun clearPendingRevoke(permission: String) {
        pendingRevokes.remove(permission)
        _permissions.value = readPermissionsSnapshot()
    }

    fun getHardwareSensors(): List<DeviceSensorInfo> {
        val list = sensorManager?.getSensorList(Sensor.TYPE_ALL).orEmpty()
        return list.map { sensor ->
            DeviceSensorInfo(
                name = sensor.name,
                vendor = sensor.vendor,
                type = sensor.type,
                typeLabel = sensorTypeLabel(sensor.type),
                powerMa = sensor.power,
                isWakeUp = sensor.isWakeUpSensor,
                maxRange = sensor.maximumRange
            )
        }.sortedWith(compareByDescending<DeviceSensorInfo> { it.isWakeUp }.thenBy { it.typeLabel })
    }

    fun observeSensorTelemetry(sensorInfo: DeviceSensorInfo): Flow<LiveSensorTelemetry> = callbackFlow {
        val sm = sensorManager
        val targetSensor = sm?.getSensorList(sensorInfo.type)?.firstOrNull { it.name == sensorInfo.name }
            ?: sm?.getDefaultSensor(sensorInfo.type)

        if (sm == null || targetSensor == null) {
            trySend(LiveSensorTelemetry(sensor = sensorInfo))
            close()
            return@callbackFlow
        }

        val history = ArrayDeque<Float>(40)
        var sampleCounter = 0

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values.toList()
                val magnitude = when (values.size) {
                    0 -> 0f
                    1 -> values[0]
                    else -> sqrt(values.take(3).sumOf { (it * it).toDouble() }).toFloat()
                }
                if (history.size >= 36) history.removeFirst()
                history.addLast(magnitude)
                sampleCounter++
                trySend(
                    LiveSensorTelemetry(
                        sensor = sensorInfo,
                        values = values,
                        magnitudeHistory = history.toList(),
                        sampleCount = sampleCounter,
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sm.registerListener(listener, targetSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sm.unregisterListener(listener)
        }
    }

    fun auditInstalledAppsWithPermissions(): List<InstalledAppRiskInfo> {
        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, 0)
        val seenPackages = mutableSetOf<String>()
        val results = mutableListOf<InstalledAppRiskInfo>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (!seenPackages.add(pkg)) continue
            val pkgInfo = runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }.getOrNull() ?: continue

            val reqPerms = pkgInfo.requestedPermissions ?: continue
            val reqFlags = pkgInfo.requestedPermissionsFlags ?: IntArray(0)

            var hasCam = false
            var hasMic = false
            var hasLoc = false

            reqPerms.forEachIndexed { idx, perm ->
                val granted = idx < reqFlags.size &&
                    (reqFlags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                if (granted) {
                    when (perm) {
                        Manifest.permission.CAMERA -> hasCam = true
                        Manifest.permission.RECORD_AUDIO -> hasMic = true
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION -> hasLoc = true
                    }
                }
            }

            if (hasCam || hasMic || hasLoc) {
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                results.add(
                    InstalledAppRiskInfo(
                        packageName = pkg,
                        appName = label,
                        hasCameraGranted = hasCam,
                        hasMicGranted = hasMic,
                        hasLocationGranted = hasLoc
                    )
                )
            }
        }
        return results.sortedWith(compareByDescending<InstalledAppRiskInfo> { it.riskScore }.thenBy { it.appName })
    }

    private fun seedInitialCameraList() {
        val cm = cameraManager ?: return
        val ids = runCatching { cm.cameraIdList }.getOrDefault(emptyArray())
        val currentMap = _cameras.value.associateBy { it.id }
        _cameras.value = ids.map { id ->
            currentMap[id] ?: CameraLensInfo(
                id = id,
                facingLabel = facingForCamera(id),
                isAvailable = true
            )
        }
    }

    private fun updateCameraAvailability(cameraId: String, isAvailable: Boolean) {
        val current = _cameras.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cameraId }
        val updated = CameraLensInfo(
            id = cameraId,
            facingLabel = facingForCamera(cameraId),
            isAvailable = isAvailable,
            lastChangedMs = System.currentTimeMillis()
        )
        if (idx >= 0) {
            current[idx] = updated
        } else {
            current.add(updated)
        }
        _cameras.value = current
    }

    private fun facingForCamera(cameraId: String): String {
        val chars = runCatching { cameraManager?.getCameraCharacteristics(cameraId) }.getOrNull()
        return when (chars?.get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_FRONT -> "Front"
            CameraCharacteristics.LENS_FACING_BACK -> "Rear"
            CameraCharacteristics.LENS_FACING_EXTERNAL -> "External"
            else -> "Camera $cameraId"
        }
    }

    private fun readCurrentMicStatus(
        explicitConfigs: List<AudioRecordingConfiguration>? = null
    ): MicRecordingStatus {
        val am = audioManager
        val configs = explicitConfigs ?: runCatching { am?.activeRecordingConfigurations }.getOrNull().orEmpty()
        val firstConfig = configs.firstOrNull()
        val sourceLabel = if (firstConfig != null) {
            audioSourceLabel(firstConfig.clientAudioSource)
        } else {
            "Idle"
        }
        val silenced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            configs.any { it.isClientSilenced }
        } else {
            false
        }
        return MicRecordingStatus(
            isRecordingActive = configs.isNotEmpty(),
            activeSessionCount = configs.size,
            isHardwareMuted = runCatching { am?.isMicrophoneMute }.getOrNull() ?: false,
            activeSourceLabel = sourceLabel,
            isSilencedByPolicy = silenced
        )
    }

    private fun readHardwareSettings(): HardwareSettingsState {
        val locEnabled = locationManager?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false
        val btAdapter = runCatching { bluetoothManager?.adapter }.getOrNull()
        val btEnabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)
        @Suppress("DEPRECATION")
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val deviceSecure = keyguardManager?.isDeviceSecure ?: false

        var camPrivacySupport = false
        var micPrivacySupport = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val spm = appContext.getSystemService(SensorPrivacyManager::class.java)
            if (spm != null) {
                camPrivacySupport = runCatching {
                    spm.supportsSensorToggle(SensorPrivacyManager.Sensors.CAMERA)
                }.getOrDefault(false)
                micPrivacySupport = runCatching {
                    spm.supportsSensorToggle(SensorPrivacyManager.Sensors.MICROPHONE)
                }.getOrDefault(false)
            }
        }

        return HardwareSettingsState(
            isLocationEnabled = locEnabled,
            isBluetoothEnabled = btEnabled,
            isBluetoothSupported = btAdapter != null,
            isWifiEnabled = wifiEnabled,
            isDeviceSecure = deviceSecure,
            supportsCameraPrivacyToggle = camPrivacySupport,
            supportsMicPrivacyToggle = micPrivacySupport
        )
    }

    private fun readPermissionsSnapshot(): AppPermissionsSnapshot {
        fun granted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        val camGranted = granted(Manifest.permission.CAMERA)
        val micGranted = granted(Manifest.permission.RECORD_AUDIO)
        val locGranted = granted(Manifest.permission.ACCESS_COARSE_LOCATION)

        if (!camGranted) pendingRevokes.remove(Manifest.permission.CAMERA)
        if (!micGranted) pendingRevokes.remove(Manifest.permission.RECORD_AUDIO)
        if (!locGranted) pendingRevokes.remove(Manifest.permission.ACCESS_COARSE_LOCATION)

        return AppPermissionsSnapshot(
            cameraGranted = camGranted,
            recordAudioGranted = micGranted,
            coarseLocationGranted = locGranted,
            notificationsGranted = notificationsGranted,
            cameraRevokePending = camGranted && pendingRevokes.contains(Manifest.permission.CAMERA),
            micRevokePending = micGranted && pendingRevokes.contains(Manifest.permission.RECORD_AUDIO),
            locationRevokePending = locGranted && pendingRevokes.contains(Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    private fun audioSourceLabel(source: Int): String = when (source) {
        MediaRecorder.AudioSource.MIC -> "Standard Mic"
        MediaRecorder.AudioSource.CAMCORDER -> "Camcorder Mic"
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "Voice Recognition"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VoIP / Call"
        MediaRecorder.AudioSource.UNPROCESSED -> "Raw Audio"
        else -> "Audio Source #$source"
    }

    private fun sensorTypeLabel(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "Accelerometer"
        Sensor.TYPE_MAGNETIC_FIELD -> "Magnetometer"
        Sensor.TYPE_GYROSCOPE -> "Gyroscope"
        Sensor.TYPE_LIGHT -> "Ambient Light"
        Sensor.TYPE_PRESSURE -> "Barometer"
        Sensor.TYPE_PROXIMITY -> "Proximity"
        Sensor.TYPE_GRAVITY -> "Gravity"
        Sensor.TYPE_LINEAR_ACCELERATION -> "Linear Accel"
        Sensor.TYPE_ROTATION_VECTOR -> "Rotation Vector"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "Humidity"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "Temperature"
        Sensor.TYPE_STEP_COUNTER -> "Step Counter"
        Sensor.TYPE_STEP_DETECTOR -> "Step Detector"
        Sensor.TYPE_HEART_RATE -> "Heart Rate"
        else -> "Sensor #$type"
    }
}
