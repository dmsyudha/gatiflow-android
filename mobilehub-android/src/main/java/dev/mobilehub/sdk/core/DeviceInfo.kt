package dev.mobilehub.sdk.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale
import java.util.UUID

class DeviceInfo(private val context: Context) {

    val deviceId: String by lazy { getOrCreateDeviceId() }
    val deviceModel: String by lazy { "${Build.MANUFACTURER} ${Build.MODEL}".trim() }
    val osVersion: String by lazy { "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" }
    val appVersion: String by lazy { resolveAppVersion() }
    val country: String by lazy { Locale.getDefault().country }

    private fun getOrCreateDeviceId(): String {
        val prefs = context.getSharedPreferences("mobilehub_core", Context.MODE_PRIVATE)
        return prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }
    }

    private fun resolveAppVersion(): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            "${info.versionName} (${info.versionCode})"
        } catch (_: PackageManager.NameNotFoundException) {
            "unknown"
        }
    }
}
