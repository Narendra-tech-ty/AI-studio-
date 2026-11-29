package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.AuditCategory
import com.example.data.local.AuditSeverity
import com.example.data.local.SensorAuditEntity
import com.example.monitor.AppPermissionsSnapshot
import com.example.monitor.CameraLensInfo
import com.example.monitor.HardwarePrivacyMonitor
import com.example.monitor.HardwareSettingsState
import com.example.monitor.MicRecordingStatus
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.SensorGuardTheme
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.DashboardViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class SensorGuardRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `security posture score reflects active vs hardened state`() {
        val hardened = DashboardUiState(
            cameras = listOf(CameraLensInfo("0", "Rear", isAvailable = true)),
            micStatus = MicRecordingStatus(isRecordingActive = false, isHardwareMuted = true),
            hardwareSettings = HardwareSettingsState(isDeviceSecure = true, isLocationEnabled = false),
            isBackgroundServiceRunning = true
        )
        assertEquals(100, hardened.securityPostureScore)
        assertEquals("Shield Hardened", hardened.postureLabel)

        val activeCam = hardened.copy(
            cameras = listOf(CameraLensInfo("0", "Rear", isAvailable = false))
        )
        assertEquals("Sensor Active", activeCam.postureLabel)
        assertEquals(80, activeCam.securityPostureScore)
    }

    @Test
    fun `room audit dao inserts observes and clears background events`() = runTest {
        val dao = db.sensorAuditDao()
        dao.insertEvent(
            SensorAuditEntity(
                category = AuditCategory.CAMERA,
                title = "Camera 0 Active",
                detail = "Rear camera opened in background",
                severity = AuditSeverity.ALERT,
                isBackground = true
            )
        )
        dao.insertEvent(
            SensorAuditEntity(
                category = AuditCategory.MICROPHONE,
                title = "Mic Muted",
                detail = "Hardware mic muted",
                severity = AuditSeverity.SAFE,
                isBackground = false
            )
        )

        val all = dao.observeAllEvents().first()
        assertEquals(2, all.size)
        assertEquals(1, dao.observeAlertCount().first())

        val camOnly = dao.observeEventsByCategory(AuditCategory.CAMERA).first()
        assertEquals(1, camOnly.size)
        assertTrue(camOnly.first().isBackground)

        dao.clearAllEvents()
        assertEquals(0, dao.observeAllEvents().first().size)
    }

    @Test
    fun `dashboard renders real-time toggles and triggers callbacks`() {
        var micMutedToggled = false
        var sentinelToggled = false
        var liveCameraToggled = false
        var liveVoiceToggled = false

        val state = DashboardUiState(
            cameras = listOf(
                CameraLensInfo("0", "Rear", isAvailable = true),
                CameraLensInfo("1", "Front", isAvailable = true)
            ),
            micStatus = MicRecordingStatus(isRecordingActive = false, isHardwareMuted = false),
            hardwareSettings = HardwareSettingsState(
                isLocationEnabled = true,
                isBluetoothEnabled = false,
                isBluetoothSupported = true,
                isWifiEnabled = true,
                isDeviceSecure = true
            ),
            permissions = AppPermissionsSnapshot(
                cameraGranted = false,
                recordAudioGranted = false,
                coarseLocationGranted = false
            )
        )

        composeRule.setContent {
            SensorGuardTheme {
                DashboardScreen(
                    uiState = state,
                    onDismissBanner = {},
                    onToggleLiveCamera = { liveCameraToggled = it },
                    onFlipCameraLens = {},
                    onToggleCameraPermission = {},
                    onToggleLiveVoice = { liveVoiceToggled = it },
                    onToggleHardwareMicMute = { micMutedToggled = it },
                    onToggleMicPermission = {},
                    onToggleBackgroundMonitor = { sentinelToggled = it },
                    onToggleLocationPermission = {},
                    onOpenPrivacyDashboard = {},
                    onOpenAppPermissions = {},
                    onOpenLocationSettings = {},
                    onOpenBluetoothSettings = {},
                    onOpenWifiSettings = {},
                    onOpenSecuritySettings = {},
                    onViewAllAuditEvents = {}
                )
            }
        }

        composeRule.onNodeWithTag("security_posture_hero").assertIsDisplayed()
        composeRule.onNodeWithTag("background_monitor_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("camera_live_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mic_live_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mic_mute_switch").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(sentinelToggled)
        assertTrue(liveCameraToggled)
        assertTrue(liveVoiceToggled)
        assertTrue(micMutedToggled)
    }

    @Test
    fun `hardware monitor and viewmodel initialize cleanly without null pointers`() {
        val monitor = HardwarePrivacyMonitor(context)
        monitor.refreshAllStates()
        val vm = DashboardViewModel.Factory(context).create(DashboardViewModel::class.java)
        assertEquals(0, vm.uiState.value.activeCameraCount)
    }
}
