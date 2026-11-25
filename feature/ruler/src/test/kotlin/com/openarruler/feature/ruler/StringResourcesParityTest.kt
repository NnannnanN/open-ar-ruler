package com.openarruler.feature.ruler

import android.os.LocaleList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
class StringResourcesParityTest {

    @Test
    fun featureRulerStringResources_haveExactKeyParityBetweenEnglishAndJapanese() {
        val defaultStrings = parseStringEntries(File("src/main/res/values/strings.xml"))
        val japaneseStrings = parseStringEntries(File("src/main/res/values-ja/strings.xml"))

        assertTrue("English strings.xml must not be empty", defaultStrings.isNotEmpty())
        assertEquals(
            "English and Japanese string resource keys must match 100%",
            defaultStrings.keys,
            japaneseStrings.keys,
        )
        defaultStrings.forEach { (key, value) ->
            assertTrue("English string '$key' must not be blank", value.isNotBlank())
        }
        japaneseStrings.forEach { (key, value) ->
            assertTrue("Japanese string '$key' must not be blank", value.isNotBlank())
        }
    }

    @Test
    fun deviceLocaleResolver_returnsFirstSystemLocaleCountryCodeOrEmptyWhenEmpty() {
        assertEquals("US", DeviceLocaleResolver.resolveDeviceCountryCode(LocaleList(Locale.US, Locale.JAPAN)))
        assertEquals("JP", DeviceLocaleResolver.resolveDeviceCountryCode(LocaleList(Locale.JAPAN)))
        assertEquals("", DeviceLocaleResolver.resolveDeviceCountryCode(LocaleList.getEmptyLocaleList()))
    }

    private fun parseStringEntries(file: File): Map<String, String> {
        assertTrue("Expected resource file at ${file.path}", file.exists())
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i)
                val name = element.attributes.getNamedItem("name").nodeValue
                put(name, element.textContent)
            }
        }
    }
}
