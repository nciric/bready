package org.kaziprst.bready.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.kaziprst.bready.R

@Composable
fun ShareRecipeDialog(
    recipeCount: Int,
    initialSenderName: String,
    allowPlainText: Boolean,
    onDismiss: () -> Unit,
    onShareFile: (senderName: String) -> Unit,
    onSharePlainText: ((senderName: String) -> Unit)? = null
) {
    var senderName by remember(initialSenderName) { mutableStateOf(initialSenderName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (recipeCount == 1) {
                    stringResource(R.string.share_dialog_title_single)
                } else {
                    stringResource(R.string.share_dialog_title_multi, recipeCount)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.share_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = senderName,
                    onValueChange = { senderName = it },
                    label = { Text(stringResource(R.string.field_shared_by_optional)) },
                    placeholder = { Text(stringResource(R.string.field_shared_by_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = { onShareFile(senderName.trim()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.action_share_bready_file))
                }
                if (allowPlainText && onSharePlainText != null) {
                    OutlinedButton(
                        onClick = { onSharePlainText(senderName.trim()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_share_as_text))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
