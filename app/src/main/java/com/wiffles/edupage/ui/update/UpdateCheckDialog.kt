package com.wiffles.edupage.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.feedback.ExpressiveLoadingIndicator

enum class UpdateCheckPhase {
    CHECKING,
    UP_TO_DATE,
    FAILED,
    AVAILABLE,
}

/**
 * Compact status dialog for a manual update check: a loader while the GitHub
 * request runs, then a clear up-to-date / error result.
 */
@Composable
fun UpdateCheckDialog(
    phase: UpdateCheckPhase,
    message: String? = null,
    onDismiss: () -> Unit,
) {
    val dismissible = phase != UpdateCheckPhase.CHECKING
    Dialog(onDismissRequest = { if (dismissible) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (phase) {
                    UpdateCheckPhase.CHECKING -> ExpressiveLoadingIndicator(indicatorSize = 56.dp)
                    UpdateCheckPhase.UP_TO_DATE -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    UpdateCheckPhase.AVAILABLE -> Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    UpdateCheckPhase.FAILED -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }

                Text(
                    text = when (phase) {
                        UpdateCheckPhase.CHECKING -> stringResource(R.string.update_checking_title)
                        UpdateCheckPhase.UP_TO_DATE -> stringResource(R.string.update_up_to_date)
                        UpdateCheckPhase.AVAILABLE -> stringResource(R.string.update_check_available_short)
                        UpdateCheckPhase.FAILED -> stringResource(R.string.update_check_failed)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                if (phase == UpdateCheckPhase.FAILED && !message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                if (phase == UpdateCheckPhase.FAILED) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}