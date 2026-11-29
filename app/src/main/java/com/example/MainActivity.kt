package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.monitor.SystemSettingsNavigator
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SensorsScreen
import com.example.ui.theme.SensorGuardTheme
import com.example.ui.viewmodel.DashboardViewModel

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SENSORS = "sensors"
const val ROUTE_AUDIT = "audit"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_dashboard"
    ),
    NavDestination(
        route = ROUTE_SENSORS,
        labelRes = R.string.nav_sensors,
        selectedIcon = Icons.Rounded.Sensors,
        unselectedIcon = Icons.Outlined.Sensors,
        testTag = "nav_tab_sensors"
    ),
    NavDestination(
        route = ROUTE_AUDIT,
        labelRes = R.string.nav_audit,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_audit"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SensorGuardTheme {
                SensorGuardApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorGuardApp() {
    val context = LocalContext.current
    val viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAllStates()
    }

    var openCameraAfterPerm by remember { mutableStateOf(false) }
    var openVoiceAfterPerm by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionRequestResult(Manifest.permission.CAMERA, granted)
        if (granted && openCameraAfterPerm) {
            viewModel.setCameraLiveOpen(true)
        }
        openCameraAfterPerm = false
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionRequestResult(Manifest.permission.RECORD_AUDIO, granted)
        if (granted && openVoiceAfterPerm) {
            viewModel.setVoiceCaptureOpen(true)
        }
        openVoiceAfterPerm = false
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionRequestResult(Manifest.permission.ACCESS_COARSE_LOCATION, granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            viewModel.onPermissionRequestResult(Manifest.permission.POST_NOTIFICATIONS, granted)
        }
        viewModel.toggleBackgroundMonitor(true)
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                SystemSettingsNavigator.openPrivacySettings(context)
                                viewModel.logSettingsRedirect("OS Privacy Dashboard")
                            },
                            modifier = Modifier.testTag("topbar_privacy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Open Android Privacy Settings"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        selected = selected,
                                        alertCount = uiState.alertCount
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    DestinationIcon(
                                        dest = dest,
                                        selected = selected,
                                        alertCount = uiState.alertCount
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onDismissBanner = viewModel::dismissBanner,
                            onToggleLiveCamera = { open ->
                                if (open) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.setCameraLiveOpen(true)
                                    } else {
                                        openCameraAfterPerm = true
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                } else {
                                    viewModel.setCameraLiveOpen(false)
                                }
                            },
                            onFlipCameraLens = viewModel::toggleCameraLens,
                            onToggleCameraPermission = { enable ->
                                if (enable) {
                                    openCameraAfterPerm = false
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    viewModel.setCameraLiveOpen(false)
                                    viewModel.revokeAppPermission(
                                        permission = Manifest.permission.CAMERA,
                                        label = "Camera",
                                        onOpenSettingsFallback = {
                                            SystemSettingsNavigator.openAppPermissionSettings(context)
                                        }
                                    )
                                }
                            },
                            onToggleLiveVoice = { open ->
                                if (open) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.setVoiceCaptureOpen(true)
                                    } else {
                                        openVoiceAfterPerm = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    viewModel.setVoiceCaptureOpen(false)
                                }
                            },
                            onToggleHardwareMicMute = viewModel::toggleMicrophoneHardwareMute,
                            onToggleMicPermission = { enable ->
                                if (enable) {
                                    openVoiceAfterPerm = false
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.setVoiceCaptureOpen(false)
                                    viewModel.revokeAppPermission(
                                        permission = Manifest.permission.RECORD_AUDIO,
                                        label = "Microphone",
                                        onOpenSettingsFallback = {
                                            SystemSettingsNavigator.openAppPermissionSettings(context)
                                        }
                                    )
                                }
                            },
                            onToggleBackgroundMonitor = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val notifGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!notifGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.toggleBackgroundMonitor(true)
                                    }
                                } else {
                                    viewModel.toggleBackgroundMonitor(enable)
                                }
                            },
                            onToggleLocationPermission = { enable ->
                                if (enable) {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                } else {
                                    viewModel.revokeAppPermission(
                                        permission = Manifest.permission.ACCESS_COARSE_LOCATION,
                                        label = "Coarse Location",
                                        onOpenSettingsFallback = {
                                            SystemSettingsNavigator.openAppPermissionSettings(context)
                                        }
                                    )
                                }
                            },
                            onOpenPrivacyDashboard = {
                                SystemSettingsNavigator.openPrivacySettings(context)
                                viewModel.logSettingsRedirect("OS Privacy Dashboard")
                            },
                            onOpenAppPermissions = {
                                SystemSettingsNavigator.openAppPermissionSettings(context)
                                viewModel.logSettingsRedirect("App Permissions Settings")
                            },
                            onOpenLocationSettings = {
                                SystemSettingsNavigator.openLocationSettings(context)
                                viewModel.logSettingsRedirect("Location Settings")
                            },
                            onOpenBluetoothSettings = {
                                SystemSettingsNavigator.openBluetoothSettings(context)
                                viewModel.logSettingsRedirect("Bluetooth Settings")
                            },
                            onOpenWifiSettings = {
                                SystemSettingsNavigator.openWifiSettings(context)
                                viewModel.logSettingsRedirect("Wi-Fi Settings")
                            },
                            onOpenSecuritySettings = {
                                SystemSettingsNavigator.openSecuritySettings(context)
                                viewModel.logSettingsRedirect("Device Security Settings")
                            },
                            onViewAllAuditEvents = { navigateTo(ROUTE_AUDIT) }
                        )
                    }

                    composable(ROUTE_SENSORS) {
                        SensorsScreen(
                            uiState = uiState,
                            onSelectLiveSensor = viewModel::selectLiveSensor,
                            onRefreshAppsAudit = viewModel::refreshInstalledAppsAudit,
                            onOpenAppSettings = { pkg ->
                                SystemSettingsNavigator.openAppDetailsForPackage(context, pkg)
                                viewModel.logSettingsRedirect("App Settings ($pkg)")
                            }
                        )
                    }

                    composable(ROUTE_AUDIT) {
                        AuditLogScreen(
                            uiState = uiState,
                            onSelectFilter = viewModel::selectAuditFilter,
                            onClearHistory = viewModel::clearAuditHistory
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: NavDestination,
    selected: Boolean,
    alertCount: Int
) {
    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == ROUTE_AUDIT && alertCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = if (alertCount > 99) "99+" else "$alertCount")
                }
            }
        ) {
            Icon(imageVector = iconVector, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = iconVector, contentDescription = stringResource(dest.labelRes))
    }
}
