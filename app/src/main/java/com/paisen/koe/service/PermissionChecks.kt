package com.paisen.koe.service

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat

/** Snapshot of all runtime and special Android permissions Koe depends on. */
data class PermissionStatus(
    val microphoneGranted: Boolean,
    val overlayGranted: Boolean,
    val accessibilityEnabled: Boolean,
    val notificationsGranted: Boolean,
) {
    val coreReady: Boolean
        get() = microphoneGranted && overlayGranted && accessibilityEnabled
}

/** Centralizes permission checks across Onboarding, Home, and Background Services. */
object PermissionChecks {
    fun current(context: Context): PermissionStatus {
        return PermissionStatus(
            microphoneGranted = hasMicrophone(context),
            overlayGranted = Settings.canDrawOverlays(context),
            accessibilityEnabled = isAccessibilityEnabled(context),
            notificationsGranted = hasNotifications(context),
        )
    }

    fun hasMicrophone(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledServices = manager.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
        )
        val expectedComponent = "${context.packageName}/${KoeAccessibilityService::class.java.name}"
        val shortComponent = "${context.packageName}/.service.KoeAccessibilityService"
        val enabledViaApi = enabledServices.any { info ->
            val id = info.id
            id == expectedComponent || id == shortComponent ||
                info.resolveInfo?.serviceInfo?.name == KoeAccessibilityService::class.java.name
        }
        if (enabledViaApi) return true

        val secureSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        return secureSetting.contains(KoeAccessibilityService::class.java.name)
    }
}
