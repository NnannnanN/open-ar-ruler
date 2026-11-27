package com.openarruler.feature.ruler

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent

/**
 * Handles copying localized measurement summaries to the system clipboard
 * and launching the Android system share sheet.
 */
object MeasurementResultSharer {

    fun copyToClipboard(
        context: Context,
        summaryText: String,
    ): Boolean {
        if (summaryText.isBlank()) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText(
            context.getString(R.string.share_clipboard_label),
            summaryText,
        )
        clipboard.setPrimaryClip(clip)
        return true
    }

    fun createShareIntent(
        context: Context,
        summaryText: String,
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_summary_title))
            putExtra(Intent.EXTRA_TEXT, summaryText)
        }
        return Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title))
    }

    fun shareResult(
        context: Context,
        summaryText: String,
    ): Boolean {
        if (summaryText.isBlank()) return false
        val chooserIntent = createShareIntent(context, summaryText)
        if (context !is Activity) {
            chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooserIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
