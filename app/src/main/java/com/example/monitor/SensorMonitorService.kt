package com.example.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SensorAuditRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AuditCategory
import com.example.data.local.AuditSeverity
import com.example.data.local.PrivacyPreferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SensorMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var repository: SensorAuditRepository
    private var cameraManager: CameraManager? = null
    private var audioManager: AudioManager? = null
    private var notificationManager: NotificationManager? = null

    private var activeCameras = mutableSetOf<String>()
    private var micActive = false

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) {
            if (activeCameras.remove(cameraId)) {
                updateMonitorNotification()
                logBackgroundEvent(
                    category = AuditCategory.CAMERA,
                    title = "Camera $cameraId Released",
                    detail = "Background monitor detected ${cameraFacing(cameraId)} camera returned to idle.",
                    severity = AuditSeverity.SAFE
                )
            }
        }

        override fun onCameraUnavailable(cameraId: String) {
            if (activeCameras.add(cameraId)) {
                updateMonitorNotification()
                val facing = cameraFacing(cameraId)
                logBackgroundEvent(
                    category = AuditCategory.CAMERA,
                    title = "$facing Camera Activated",
                    detail = "Camera ID $cameraId opened while background sentinel is active.",
                    severity = AuditSeverity.ALERT
                )
                postAlertNotification(
                    title = "Camera Sensor Active",
                    message = "$facing camera (ID $cameraId) is currently in use."
                )
            }
        }
    }

    private val micCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val nowActive = !configs.isNullOrEmpty()
            if (nowActive && !micActive) {
                micActive = true
                updateMonitorNotification()
                logBackgroundEvent(
                    category = AuditCategory.MICROPHONE,
                    title = "Background Mic Capture Started",
                    detail = "${configs?.size ?: 1} active audio recording stream detected.",
                    severity = AuditSeverity.ALERT
                )
                postAlertNotification(
                    title = "Microphone Capture Active",
                    message = "An active audio recording stream was detected."
                )
            } else if (!nowActive && micActive) {
                micActive = false
                updateMonitorNotification()
                logBackgroundEvent(
                    category = AuditCategory.MICROPHONE,
                    title = "Microphone Capture Ended",
                    detail = "Background audio input streams returned to idle.",
                    severity = AuditSeverity.SAFE
                )
            }
        }
    }

    private val hardwareReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                LocationManager.PROVIDERS_CHANGED_ACTION -> {
                    val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    val enabled = lm?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false
                    logBackgroundEvent(
                        category = AuditCategory.HARDWARE,
                        title = if (enabled) "Location Radio Enabled" else "Location Radio Disabled",
                        detail = if (enabled) "Device location services turned on." else "Device location services turned off.",
                        severity = if (enabled) AuditSeverity.WARNING else AuditSeverity.SAFE
                    )
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_ON || state == BluetoothAdapter.STATE_OFF) {
                        val on = state == BluetoothAdapter.STATE_ON
                        logBackgroundEvent(
                            category = AuditCategory.HARDWARE,
                            title = if (on) "Bluetooth Radio Enabled" else "Bluetooth Radio Disabled",
                            detail = "System Bluetooth adapter state changed.",
                            severity = AuditSeverity.INFO
                        )
                    }
                }
                AudioManager.ACTION_MICROPHONE_MUTE_CHANGED -> {
                    val muted = audioManager?.isMicrophoneMute ?: false
                    updateMonitorNotification()
                    logBackgroundEvent(
                        category = AuditCategory.MICROPHONE,
                        title = if (muted) "Mic Hardware Muted" else "Mic Hardware Unmuted",
                        detail = "System microphone mute state changed in background.",
                        severity = if (muted) AuditSeverity.SAFE else AuditSeverity.WARNING
                    )
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(applicationContext)
        repository = SensorAuditRepository(
            dao = db.sensorAuditDao(),
            preferences = PrivacyPreferencesDataStore(applicationContext)
        )
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildMonitorNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(MONITOR_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(MONITOR_NOTIFICATION_ID, notification)
        }

        if (!_isRunning.value) {
            _isRunning.value = true
            registerMonitors()
            logBackgroundEvent(
                category = AuditCategory.SYSTEM,
                title = "Background Sentinel Active",
                detail = "Monitoring camera, microphone, and hardware radio states in real time.",
                severity = AuditSeverity.SAFE
            )
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { audioManager?.unregisterAudioRecordingCallback(micCallback) }
        runCatching { unregisterReceiver(hardwareReceiver) }
        logBackgroundEvent(
            category = AuditCategory.SYSTEM,
            title = "Background Sentinel Stopped",
            detail = "Real-time background hardware monitoring paused.",
            severity = AuditSeverity.INFO
        )
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerMonitors() {
        runCatching { cameraManager?.registerAvailabilityCallback(cameraCallback, mainHandler) }
        runCatching { audioManager?.registerAudioRecordingCallback(micCallback, mainHandler) }
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(AudioManager.ACTION_MICROPHONE_MUTE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                hardwareReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val monitorChannel = NotificationChannel(
                MONITOR_CHANNEL_ID,
                getString(R.string.monitor_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.monitor_channel_desc)
            }
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.alert_channel_desc)
            }
            notificationManager?.createNotificationChannel(monitorChannel)
            notificationManager?.createNotificationChannel(alertChannel)
        }
    }

    private fun buildMonitorNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SensorMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val camState = if (activeCameras.isEmpty()) "Cam: Idle" else "Cam: ACTIVE (${activeCameras.size})"
        val micMuted = runCatching { audioManager?.isMicrophoneMute }.getOrNull() == true
        val micState = when {
            micActive -> "Mic: RECORDING"
            micMuted -> "Mic: Muted"
            else -> "Mic: Idle"
        }

        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("SensorGuard Sentinel Active")
            .setContentText("$camState • $micState")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Pause", stopIntent)
            .build()
    }

    private fun updateMonitorNotification() {
        notificationManager?.notify(MONITOR_NOTIFICATION_ID, buildMonitorNotification())
    }

    private fun postAlertNotification(title: String, message: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        notificationManager?.notify(ALERT_NOTIFICATION_BASE_ID + (System.currentTimeMillis() % 100).toInt(), notification)
    }

    private fun cameraFacing(cameraId: String): String {
        val chars = runCatching { cameraManager?.getCameraCharacteristics(cameraId) }.getOrNull()
        return when (chars?.get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_FRONT -> "Front"
            CameraCharacteristics.LENS_FACING_BACK -> "Rear"
            else -> "External"
        }
    }

    private fun logBackgroundEvent(
        category: AuditCategory,
        title: String,
        detail: String,
        severity: AuditSeverity
    ) {
        serviceScope.launch {
            repository.logEvent(
                category = category,
                title = title,
                detail = detail,
                severity = severity,
                isBackground = true
            )
        }
    }

    companion object {
        private const val MONITOR_CHANNEL_ID = "sensor_guard_monitor"
        private const val ALERT_CHANNEL_ID = "sensor_guard_alerts"
        private const val MONITOR_NOTIFICATION_ID = 4101
        private const val ALERT_NOTIFICATION_BASE_ID = 4200
        const val ACTION_STOP = "com.example.monitor.STOP_SENTINEL"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, SensorMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SensorMonitorService::class.java))
        }
    }
}
