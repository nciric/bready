package org.kaziprst.bready.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.kaziprst.bready.R
import org.kaziprst.bready.data.backup.ImportCandidate
import org.kaziprst.bready.data.backup.ImportConflictKind
import org.kaziprst.bready.data.backup.ImportResolutionAction

data class PendingImportSession(
    val candidates: List<ImportCandidate>,
    val sourceAppVersionName: String?,
    val isFromNewerVersion: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportPreviewDialog(
    session: PendingImportSession,
    onUpdateAction: (candidateIndex: Int, action: ImportResolutionAction) -> Unit,
    onKeepAllConflicts: () -> Unit,
    onSkipAllConflicts: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeCount = session.candidates.count { it.action != ImportResolutionAction.SKIP }
    val conflictCount = session.candidates.count { it.conflictKind != ImportConflictKind.NEW }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (session.candidates.size == 1) {
                    stringResource(R.string.import_preview_title_single)
                } else {
                    stringResource(R.string.import_preview_title_multi, session.candidates.size)
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (session.isFromNewerVersion) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val noticeText = if (session.sourceAppVersionName != null) {
                            stringResource(
                                R.string.import_newer_version_notice_named,
                                session.sourceAppVersionName
                            )
                        } else {
                            stringResource(R.string.import_newer_version_notice)
                        }
                        Text(
                            text = noticeText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (conflictCount >= 2) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = onKeepAllConflicts,
                            label = { Text(stringResource(R.string.import_batch_keep_all)) }
                        )
                        AssistChip(
                            onClick = onSkipAllConflicts,
                            label = { Text(stringResource(R.string.import_batch_skip_conflicts)) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(session.candidates, key = { it.index }) { candidate ->
                        ImportCandidateRow(
                            candidate = candidate,
                            onSelectAction = { action -> onUpdateAction(candidate.index, action) }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmImport,
                enabled = activeCount > 0
            ) {
                Text(stringResource(R.string.action_import_count, activeCount))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportCandidateRow(
    candidate: ImportCandidate,
    onSelectAction: (ImportResolutionAction) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = candidate.incoming.recipe.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val sharedBy = candidate.incoming.recipe.sharedBy
        if (!sharedBy.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.label_shared_by, sharedBy),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        val statusText = when (candidate.conflictKind) {
            ImportConflictKind.NEW -> stringResource(R.string.import_status_new)
            ImportConflictKind.IDENTICAL_DUPLICATE -> stringResource(R.string.import_status_identical)
            ImportConflictKind.TITLE_CONFLICT -> stringResource(R.string.import_status_conflict)
        }
        val statusColor = when (candidate.conflictKind) {
            ImportConflictKind.NEW -> MaterialTheme.colorScheme.onSurfaceVariant
            ImportConflictKind.IDENTICAL_DUPLICATE -> MaterialTheme.colorScheme.secondary
            ImportConflictKind.TITLE_CONFLICT -> MaterialTheme.colorScheme.error
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor
        )

        if (candidate.action == ImportResolutionAction.KEEP_BOTH_RENAMED &&
            !candidate.suggestedRenamedTitle.isNullOrBlank()
        ) {
            Text(
                text = stringResource(
                    R.string.import_renamed_preview,
                    candidate.suggestedRenamedTitle
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (candidate.conflictKind) {
                ImportConflictKind.NEW -> {
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.IMPORT_AS_NEW,
                        onClick = { onSelectAction(ImportResolutionAction.IMPORT_AS_NEW) },
                        label = { Text(stringResource(R.string.import_action_import)) }
                    )
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.SKIP,
                        onClick = { onSelectAction(ImportResolutionAction.SKIP) },
                        label = { Text(stringResource(R.string.import_action_skip)) }
                    )
                }

                ImportConflictKind.IDENTICAL_DUPLICATE -> {
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.SKIP,
                        onClick = { onSelectAction(ImportResolutionAction.SKIP) },
                        label = { Text(stringResource(R.string.import_action_skip)) }
                    )
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.KEEP_BOTH_RENAMED,
                        onClick = { onSelectAction(ImportResolutionAction.KEEP_BOTH_RENAMED) },
                        label = { Text(stringResource(R.string.import_action_keep_both)) }
                    )
                }

                ImportConflictKind.TITLE_CONFLICT -> {
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.KEEP_BOTH_RENAMED,
                        onClick = { onSelectAction(ImportResolutionAction.KEEP_BOTH_RENAMED) },
                        label = { Text(stringResource(R.string.import_action_keep_both)) }
                    )
                    if (candidate.existingMatch != null) {
                        FilterChip(
                            selected = candidate.action == ImportResolutionAction.REPLACE_EXISTING,
                            onClick = { onSelectAction(ImportResolutionAction.REPLACE_EXISTING) },
                            label = { Text(stringResource(R.string.import_action_replace)) }
                        )
                    }
                    FilterChip(
                        selected = candidate.action == ImportResolutionAction.SKIP,
                        onClick = { onSelectAction(ImportResolutionAction.SKIP) },
                        label = { Text(stringResource(R.string.import_action_skip)) }
                    )
                }
            }
        }
    }
}
