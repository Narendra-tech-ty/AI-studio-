package com.example.monitor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object SystemSettingsNavigator {

    fun openPrivacySettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("android.settings.PRIVACY_DASHBOARD"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return launchFirstAvailable(context, candidates)
    }

    fun openAppPermissionSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        return launchFirstAvailable(context, listOf(intent, Intent(Settings.ACTION_SETTINGS)))
    }

    fun openAppDetailsForPackage(context: Context, packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        return launchFirstAvailable(context, listOf(intent, Intent(Settings.ACTION_SETTINGS)))
    }

    fun openLocationSettings(context: Context): Boolean =
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    fun openBluetoothSettings(context: Context): Boolean =
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    fun openWifiSettings(context: Context): Boolean =
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    fun openSecuritySettings(context: Context): Boolean =
        launchFirstAvailable(
            context,
            listOf(Intent(Settings.ACTION_SECURITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        )

    private fun launchFirstAvailable(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                runCatching {
                    context.startActivity(intent)
                    return true
                }
            }
        }
        return false
    }
}
