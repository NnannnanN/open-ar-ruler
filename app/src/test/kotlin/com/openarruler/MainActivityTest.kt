package com.openarruler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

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

    @Test
    fun appStringResourcesAndLocaleConfig_declareEnglishAndJapaneseConsistently() {
        val defaultKeys = parseAttributeValues(File("src/main/res/values/strings.xml"), "string", "name")
        val japaneseKeys = parseAttributeValues(File("src/main/res/values-ja/strings.xml"), "string", "name")
        assertTrue(defaultKeys.isNotEmpty())
        assertEquals(defaultKeys, japaneseKeys)

        val configuredLocales = parseAttributeValues(
            File("src/main/res/xml/locales_config.xml"),
            "locale",
            "android:name",
        )
        assertEquals(setOf("en", "ja"), configuredLocales)
    }

    private fun parseAttributeValues(file: File, tagName: String, attrName: String): Set<String> {
        assertTrue("Expected resource file at ${file.path}", file.exists())
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName(tagName)
        return buildSet {
            for (i in 0 until nodes.length) {
                add(nodes.item(i).attributes.getNamedItem(attrName).nodeValue)
            }
        }
    }
}
