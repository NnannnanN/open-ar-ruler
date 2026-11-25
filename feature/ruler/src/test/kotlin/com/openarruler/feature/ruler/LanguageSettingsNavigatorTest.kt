package com.openarruler.feature.ruler

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LanguageSettingsNavigatorTest {

    @Test
    fun createIntent_onAndroid13Plus_targetsPerAppLanguageSettingsWithPackageUri() {
        val intent = LanguageSettingsNavigator.createIntent(
            packageName = "com.openarruler",
            sdkInt = Build.VERSION_CODES.TIRAMISU,
        )

        assertEquals(Settings.ACTION_APP_LOCALE_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:com.openarruler"), intent.data)
    }

    @Test
    fun createIntent_onAndroid12AndBelow_targetsSystemLocaleSettings() {
        val intent = LanguageSettingsNavigator.createIntent(
            packageName = "com.openarruler",
            sdkInt = Build.VERSION_CODES.S_V2,
        )

        assertEquals(Settings.ACTION_LOCALE_SETTINGS, intent.action)
        assertNull(intent.data)
    }

    @Test
    fun openLanguageSettings_onAndroid13Plus_launchesAppLocaleSettingsWhenAvailable() {
        val app = RuntimeEnvironment.getApplication()
        val shadowPm = shadowOf(app.packageManager)
        val component = ComponentName("com.android.settings", "com.android.settings.AppLocaleSettings")
        shadowPm.addActivityIfNotPresent(component)
        shadowPm.addIntentFilterForActivity(
            component,
            IntentFilter(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("package")
            },
        )

        LanguageSettingsNavigator.openLanguageSettings(
            context = app,
            sdkInt = Build.VERSION_CODES.TIRAMISU,
        )

        val launchedIntent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APP_LOCALE_SETTINGS, launchedIntent.action)
        assertEquals(Uri.fromParts("package", app.packageName, null), launchedIntent.data)
        assertTrue((launchedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun openLanguageSettings_onAndroid13Plus_fallsBackToSystemLocaleSettingsWhenAppLocaleUnavailable() {
        val app = RuntimeEnvironment.getApplication()
        val shadowPm = shadowOf(app.packageManager)
        val fallbackComponent = ComponentName("com.android.settings", "com.android.settings.LocaleSettings")
        shadowPm.addActivityIfNotPresent(fallbackComponent)
        shadowPm.addIntentFilterForActivity(
            fallbackComponent,
            IntentFilter(Settings.ACTION_LOCALE_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )

        LanguageSettingsNavigator.openLanguageSettings(
            context = app,
            sdkInt = Build.VERSION_CODES.TIRAMISU,
        )

        val launchedIntent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_LOCALE_SETTINGS, launchedIntent.action)
        assertNull(launchedIntent.data)
        assertTrue((launchedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun openLanguageSettings_onAndroid12AndBelow_launchesSystemLocaleSettings() {
        val app = RuntimeEnvironment.getApplication()
        val shadowPm = shadowOf(app.packageManager)
        val systemComponent = ComponentName("com.android.settings", "com.android.settings.LocaleSettings")
        shadowPm.addActivityIfNotPresent(systemComponent)
        shadowPm.addIntentFilterForActivity(
            systemComponent,
            IntentFilter(Settings.ACTION_LOCALE_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )

        LanguageSettingsNavigator.openLanguageSettings(
            context = app,
            sdkInt = Build.VERSION_CODES.S_V2,
        )

        val launchedIntent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_LOCALE_SETTINGS, launchedIntent.action)
        assertNull(launchedIntent.data)
    }
}
