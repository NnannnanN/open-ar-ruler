package com.openarruler.feature.ruler.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openarruler.feature.ruler.R

/**
 * Confirmation banner displayed briefly after copying a measurement summary to the clipboard.
 */
@Composable
fun CopiedFeedbackBanner(
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.testTag("copied_feedback_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xE61B5E20)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF81C784),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.feedback_copied_to_clipboard),
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * Dialog displaying a localized measurement summary with clipboard copy and system share sheet actions.
 */
@Composable
fun ShareResultDialog(
    summaryText: String,
    onCopy: () -> Unit,
    onShareViaApps: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("share_result_dialog"),
        title = {
            Text(text = stringResource(R.string.share_result_dialog_title))
        },
        text = {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("share_result_summary_text"),
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("dialog_button_copy_result"),
                ) {
                    Text(text = stringResource(R.string.action_copy_result))
                }
                Button(
                    onClick = onShareViaApps,
                    modifier = Modifier.testTag("dialog_button_share_via_apps"),
                ) {
                    Text(text = stringResource(R.string.action_share_via_apps))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_button_close"),
            ) {
                Text(text = stringResource(R.string.action_close))
            }
        },
    )
}
