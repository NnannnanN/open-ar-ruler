package com.openarruler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {

    @Test
    @Config(qualifiers = "en-rUS")
    fun activityLaunches_inEnglishUsLocale() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertEquals("AR Ruler", activity.getString(R.string.app_name))
    }

    @Test
    @Config(qualifiers = "ja-rJP")
    fun activityLaunches_inJapaneseLocale() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertEquals("AR定規", activity.getString(R.string.app_name))
    }
}
