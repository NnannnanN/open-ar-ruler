package com.openarruler.feature.ruler

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.openarruler.core.domain.MeasurementUnit
import com.openarruler.core.domain.PolylineMeasurement
import com.openarruler.core.domain.Vector3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MeasurementResultSharingTest {

    @Test
    @Config(qualifiers = "en")
    fun format_inEnglishLocaleWithMetric_rendersTotalAndEachRulerSegment() {
        val context = RuntimeEnvironment.getApplication()
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(Vector3D(0f, 0f, -1f))
            .appendAnchor(Vector3D(0.3f, 0.4f, -1f)) // 50.0 cm
            .appendAnchor(Vector3D(0.3f, 0.4f, -1.3f)) // 30.0 cm

        val summary = MeasurementSummaryFormatter.format(
            context = context,
            measurement = measurement,
            unit = MeasurementUnit.METRIC,
        )

        assertEquals(
            "AR Ruler Measurement\nTotal: 80.0 cm\n- Ruler Segment 1: 50.0 cm\n- Ruler Segment 2: 30.0 cm",
            summary,
        )
    }

    @Test
    @Config(qualifiers = "ja")
    fun format_inJapaneseLocaleWithMetric_rendersLocalizedJapaneseTemplate() {
        val context = RuntimeEnvironment.getApplication()
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(Vector3D(0f, 0f, -1f))
            .appendAnchor(Vector3D(0.3f, 0.4f, -1f)) // 50.0 cm
            .appendAnchor(Vector3D(0.3f, 1.1f, -1f)) // 70.0 cm -> total 1.20 m

        val summary = MeasurementSummaryFormatter.format(
            context = context,
            measurement = measurement,
            unit = MeasurementUnit.METRIC,
        )

        assertEquals(
            "AR定規 計測結果\n合計: 1.20 m\n- 定規セグメント 1: 50.0 cm\n- 定規セグメント 2: 70.0 cm",
            summary,
        )
    }

    @Test
    @Config(qualifiers = "ja")
    fun format_inJapaneseLocaleWithImperial_keepsUnitIndependentFromLanguage() {
        val context = RuntimeEnvironment.getApplication()
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(Vector3D(0f, 0f, -1f))
            .appendAnchor(Vector3D(0.254f, 0f, -1f)) // 10.0 in
            .appendAnchor(Vector3D(0.508f, 0f, -1f)) // 10.0 in -> total 20 in = 1.67 ft

        val summary = MeasurementSummaryFormatter.format(
            context = context,
            measurement = measurement,
            unit = MeasurementUnit.IMPERIAL,
        )

        assertEquals(
            "AR定規 計測結果\n合計: 1.67 ft\n- 定規セグメント 1: 10.0 in\n- 定規セグメント 2: 10.0 in",
            summary,
        )
    }

    @Test
    @Config(qualifiers = "fr")
    fun format_inCommaDecimalLocale_enforcesFixedPeriodDecimalSeparator() {
        val context = RuntimeEnvironment.getApplication()
        val measurement = PolylineMeasurement.EMPTY
            .appendAnchor(Vector3D(0f, 0f, -1f))
            .appendAnchor(Vector3D(1.25f, 0f, -1f))

        val summary = MeasurementSummaryFormatter.format(
            context = context,
            measurement = measurement,
            unit = MeasurementUnit.METRIC,
        )

        assertTrue(summary.contains("1.25 m"))
        assertFalse(summary.contains("1,25"))
    }

    @Test
    @Config(qualifiers = "en")
    fun format_whenNoConfirmedSegments_returnsEmptyString() {
        val context = RuntimeEnvironment.getApplication()
        val singleAnchor = PolylineMeasurement.EMPTY.appendAnchor(Vector3D(0f, 0f, -1f))

        assertEquals(
            "",
            MeasurementSummaryFormatter.format(context, PolylineMeasurement.EMPTY, MeasurementUnit.METRIC),
        )
        assertEquals(
            "",
            MeasurementSummaryFormatter.format(context, singleAnchor, MeasurementUnit.METRIC),
        )
    }

    @Test
    @Config(qualifiers = "en")
    fun copyToClipboard_writesSummaryTextToSystemClipboard() {
        val context = RuntimeEnvironment.getApplication()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val summary = "AR Ruler Measurement\nTotal: 50.0 cm\n- Ruler Segment 1: 50.0 cm"

        assertFalse(MeasurementResultSharer.copyToClipboard(context, "   "))
        assertNull(clipboard.primaryClip)

        val copied = MeasurementResultSharer.copyToClipboard(context, summary)
        assertTrue(copied)
        assertNotNull(clipboard.primaryClip)
        assertEquals("AR Ruler Measurement", clipboard.primaryClip?.description?.label?.toString())
        assertEquals(summary, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    @Config(qualifiers = "ja")
    fun shareResult_launchesSystemShareChooserWithPlainTextIntent() {
        val app = RuntimeEnvironment.getApplication()
        val summary = "AR定規 計測結果\n合計: 50.0 cm\n- 定規セグメント 1: 50.0 cm"

        assertFalse(MeasurementResultSharer.shareResult(app, ""))
        assertNull(shadowOf(app).nextStartedActivity)

        val launched = MeasurementResultSharer.shareResult(app, summary)
        assertTrue(launched)

        val chooserIntent = shadowOf(app).nextStartedActivity
        assertNotNull(chooserIntent)
        assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
        assertEquals("計測結果を共有", chooserIntent.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString())
        assertTrue((chooserIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)

        @Suppress("DEPRECATION")
        val targetIntent = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals("text/plain", targetIntent?.type)
        assertEquals("AR定規 計測結果", targetIntent?.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(summary, targetIntent?.getStringExtra(Intent.EXTRA_TEXT))
    }
}
