package org.kaziprst.bready.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
fun BreadyOverflowMenu(
    onOpenSettings: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    IconButton(onClick = { menuExpanded = true }) {
        Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.menu_more_options)
        )
    }

    DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false }
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_settings)) },
            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
            onClick = {
                menuExpanded = false
                onOpenSettings()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_export_json)) },
            leadingIcon = { Icon(Icons.Default.Upload, contentDescription = null) },
            onClick = {
                menuExpanded = false
                onExportJson()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_import_json)) },
            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
            onClick = {
                menuExpanded = false
                onImportJson()
            }
        )
    }
}

@Composable
fun BakersPercentageChip(
    percentageText: String?,
    modifier: Modifier = Modifier
) {
    val text = percentageText ?: stringResource(R.string.bakers_pct_unavailable)
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun formatStepDuration(minutes: Int): String {
    return when {
        minutes >= 60 && minutes % 60 == 0 ->
            stringResource(R.string.step_duration_hours, minutes / 60)
        minutes >= 60 ->
            stringResource(R.string.step_duration_hours_minutes, minutes / 60, minutes % 60)
        else ->
            stringResource(R.string.step_duration_minutes, minutes)
    }
}
