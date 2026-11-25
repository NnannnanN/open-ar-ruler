package com.openarruler.feature.ruler

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Navigates to Android 13+ Per-App Language Preferences, falling back to system locale settings
 * on Android 12 and below or devices without per-app language settings per ADR-0005.
 */
object LanguageSettingsNavigator {

    @SuppressLint("InlinedApi")
    fun createIntent(
        packageName: String,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): Intent = if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
    } else {
        Intent(Settings.ACTION_LOCALE_SETTINGS)
    }

    fun openLanguageSettings(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ) {
        val primaryIntent = createIntent(context.packageName, sdkInt)
        val targetIntent = if (primaryIntent.resolveActivity(context.packageManager) != null) {
            primaryIntent
        } else {
            Intent(Settings.ACTION_LOCALE_SETTINGS)
        }
        if (context !is Activity) {
            targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(targetIntent)
        } catch (_: ActivityNotFoundException) {
            // No language settings activity available on this device.
        }
    }
}
