package com.openarruler.feature.ruler

import android.content.res.Resources
import android.os.LocaleList

/**
 * Resolves the device-level region country code from system resources so that
 * Android 13+ per-app language overrides do not affect initial Measurement Unit inference (ADR-0005).
 */
object DeviceLocaleResolver {
    fun resolveDeviceCountryCode(
        locales: LocaleList = Resources.getSystem().configuration.locales,
    ): String = if (locales.isEmpty) "" else locales[0].country
}
