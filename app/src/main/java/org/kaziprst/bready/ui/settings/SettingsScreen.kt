package org.kaziprst.bready.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.kaziprst.bready.R
import org.kaziprst.bready.data.settings.AppSettings
import org.kaziprst.bready.data.settings.TemperatureUnit
import org.kaziprst.bready.data.settings.WeightUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onShareableNameChange: (String) -> Unit,
    onShareNameByDefaultChange: (Boolean) -> Unit,
    onWeightUnitChange: (WeightUnit) -> Unit,
    onAmbientTempUnitChange: (TemperatureUnit) -> Unit,
    onOvenTempUnitChange: (TemperatureUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    var nameInput by rememberSaveable { mutableStateOf(settings.shareableName) }
    LaunchedEffect(settings.shareableName) {
        if (settings.shareableName != nameInput.trim()) {
            nameInput = settings.shareableName
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Profile & Sharing
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_sharing),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { updated ->
                            nameInput = updated
                            onShareableNameChange(updated)
                        },
                        label = { Text(stringResource(R.string.settings_shareable_name_label)) },
                        placeholder = { Text(stringResource(R.string.settings_shareable_name_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_share_name_default_title),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.settings_share_name_default_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.shareNameByDefault,
                            onCheckedChange = onShareNameByDefaultChange
                        )
                    }
                }
            }

            // Section 2: Display Units
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_units),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.settings_units_display_only_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Ingredient Weight / Volume
                    Text(
                        text = stringResource(R.string.settings_weight_unit_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = settings.weightUnit == WeightUnit.GRAMS,
                            onClick = { onWeightUnitChange(WeightUnit.GRAMS) },
                            label = { Text(stringResource(R.string.unit_grams_option)) }
                        )
                        FilterChip(
                            selected = settings.weightUnit == WeightUnit.KITCHEN_VOLUME,
                            onClick = { onWeightUnitChange(WeightUnit.KITCHEN_VOLUME) },
                            label = { Text(stringResource(R.string.unit_volume_option)) }
                        )
                    }
                    if (settings.weightUnit == WeightUnit.KITCHEN_VOLUME) {
                        Text(
                            text = stringResource(R.string.settings_volume_approx_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )

                    // Ambient / Dough Temperature
                    Text(
                        text = stringResource(R.string.settings_ambient_temp_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.settings_ambient_temp_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TemperatureUnitSelector(
                        selected = settings.ambientTempUnit,
                        onSelect = onAmbientTempUnitChange
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )

                    // Oven Temperature
                    Text(
                        text = stringResource(R.string.settings_oven_temp_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.settings_oven_temp_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TemperatureUnitSelector(
                        selected = settings.ovenTempUnit,
                        onSelect = onOvenTempUnitChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemperatureUnitSelector(
    selected: TemperatureUnit,
    onSelect: (TemperatureUnit) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilterChip(
            selected = selected == TemperatureUnit.AS_WRITTEN,
            onClick = { onSelect(TemperatureUnit.AS_WRITTEN) },
            label = { Text(stringResource(R.string.unit_temp_as_written)) }
        )
        FilterChip(
            selected = selected == TemperatureUnit.CELSIUS,
            onClick = { onSelect(TemperatureUnit.CELSIUS) },
            label = { Text(stringResource(R.string.unit_temp_celsius)) }
        )
        FilterChip(
            selected = selected == TemperatureUnit.FAHRENHEIT,
            onClick = { onSelect(TemperatureUnit.FAHRENHEIT) },
            label = { Text(stringResource(R.string.unit_temp_fahrenheit)) }
        )
    }
}
