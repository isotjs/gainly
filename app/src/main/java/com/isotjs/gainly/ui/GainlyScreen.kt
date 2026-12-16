package com.isotjs.gainly.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.isotjs.gainly.ui.theme.GainlyTheme
import com.isotjs.gainly.usb.VolumeRange
import com.isotjs.gainly.usb.defaultVolumeRange
import com.isotjs.gainly.usb.formatDb
import com.isotjs.gainly.usb.snapToRange
import kotlin.math.roundToInt

data class UiState(
    val deviceName: String? = null,
    val detail: String = "",
    val range: VolumeRange = defaultVolumeRange(),
    val value: Int = 0,
    val hex: String = "0000",
    val status: String = "Connect a USB DAC to begin.",
    val busy: Boolean = false,
    val playbackControl: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GainlyScreen(
    state: UiState,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit,
    onMaximum: () -> Unit,
    confirmMaximum: Boolean,
    onDisableMaximumConfirm: () -> Unit,
    onHexChange: (String) -> Unit,
    onHexApply: () -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    var showMaximumDialog by rememberSaveable { mutableStateOf(false) }
    var dontAskAgain by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            GainlyTopBar(scrollBehavior, onOpenSettings)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 1040.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DeviceCard(state, onRescan)

                when {
                    state.deviceName == null -> EmptyDeviceCard()
                    !state.playbackControl -> NoControlCard()
                    else -> {
                        VolumeCard(
                            state,
                            onValueChange,
                            onApply,
                            onMaximum = {
                                if (confirmMaximum) {
                                    dontAskAgain = false
                                    showMaximumDialog = true
                                } else {
                                    onMaximum()
                                }
                            },
                        )
                        if (state.range.usable) {
                            FilledTonalButton(
                                onClick = { advanced = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.busy,
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("Advanced")
                            }
                        }
                    }
                }

                Text(
                    text = "Gainly writes the DAC hardware volume directly. It does not process the audio stream.",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (advanced) {
        AdvancedSheet(
            state = state,
            onDismiss = { advanced = false },
            onHexChange = onHexChange,
            onHexApply = {
                onHexApply()
                advanced = false
            },
        )
    }

    if (showMaximumDialog) {
        AlertDialog(
            onDismissRequest = { showMaximumDialog = false },
            title = { Text("Set maximum volume?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Maximum sets the DAC to 0.00 dB, its full output level. Loud " +
                                "playback can damage your hearing and your headphones. Start " +
                                "at a lower volume and raise it in small steps."
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = dontAskAgain,
                            onCheckedChange = { dontAskAgain = it },
                        )
                        Text("Don't ask again")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMaximumDialog = false
                        if (dontAskAgain) onDisableMaximumConfirm()
                        onMaximum()
                    },
                ) { Text("Set Maximum") }
            },
            dismissButton = {
                TextButton(onClick = { showMaximumDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GainlyTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    onOpenSettings: () -> Unit,
) {
    LargeFlexibleTopAppBar(
        title = {
            Column {
                Text(
                    text = "Gainly",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
                Text(
                    text = "Hardware volume for USB DACs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = "Open settings",
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceCard(state: UiState, onRescan: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = MaterialTheme.shapes.large,
                    color = if (state.deviceName != null) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (state.deviceName != null) Icons.Outlined.Headphones else Icons.Outlined.AudioFile,
                            contentDescription = null,
                            tint = if (state.deviceName != null) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                Spacer(Modifier.size(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.deviceName ?: "No DAC connected",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (state.detail.isNotEmpty()) {
                        Text(
                            text = state.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(
                    onClick = onRescan,
                    enabled = !state.busy,
                    modifier = Modifier.semantics { contentDescription = "Rescan for USB audio devices" },
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (state.busy) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ) {
                Text(
                    text = state.status,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (state.busy) {
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EmptyDeviceCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Connect a USB DAC",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Gainly will check for playback volume controls after Android grants USB access.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NoControlCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "No USB volume control",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Gainly found no volume control on the playback path. A microphone or fixed-output device has none. Use the device's own controls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VolumeCard(
    state: UiState,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit,
    onMaximum: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraExtraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "DAC volume",
                style = MaterialTheme.typography.labelLargeEmphasized,
            )

            Text(
                text = formatDb(state.value),
                style = MaterialTheme.typography.displayMediumEmphasized.copy(
                    fontFeatureSettings = "tnum",
                ),
            )

            if (state.range.usable) {
                val sliderState = rememberSliderState(
                    state.value.toFloat(),
                    0,
                    state.range.min.toFloat()..state.range.ceiling.toFloat(),
                )
                androidx.compose.runtime.LaunchedEffect(state.value) {
                    sliderState.value = state.value.toFloat()
                }

                Slider(
                    state = sliderState,
                    onValueChange = { onValueChange(snapToRange(it.roundToInt(), state.range)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription = "DAC volume"
                            stateDescription = formatDb(state.value)
                        },
                    enabled = !state.busy,
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(formatDb(state.range.min), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.weight(1f))
                    Text(formatDb(state.range.ceiling), style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Text(
                    text = "No usable volume setting at or below 0 dB is available for this device.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    enabled = state.deviceName != null && !state.busy && state.range.usable,
                ) { Text("Apply") }

                FilledTonalButton(
                    onClick = onMaximum,
                    modifier = Modifier.weight(1f),
                    enabled = state.deviceName != null && !state.busy && state.range.usable,
                ) { Text("Maximum") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedSheet(
    state: UiState,
    onDismiss: () -> Unit,
    onHexChange: (String) -> Unit,
    onHexApply: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Advanced",
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Text(
                text = "Raw 16-bit volume value, low byte first. 00F6 is -10.00 dB.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = state.hex,
                onValueChange = onHexChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Hex value") },
                singleLine = true,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    capitalization = KeyboardCapitalization.Characters,
                ),
            )
            Button(
                onClick = onHexApply,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.deviceName != null && !state.busy,
            ) { Text("Write hex value") }
        }
    }
}
 
@Preview(showBackground = true)
@Composable
private fun GainlyScreenPreview() {
    GainlyTheme(dynamicColor = false) {
        GainlyScreen(
            state = UiState(
                deviceName = "Apple USB-C to 3.5 mm Headphone Jack",
                detail = "UAC 2.0, AudioControl #0, unit 2 ch 1, unit 2 ch 2",
                range = VolumeRange(-64 * 256, 0, 256),
                value = -10 * 256,
                hex = "00F6",
                status = "Ready.",
            ),
            onValueChange = {},
            onApply = {},
            onMaximum = {},
            confirmMaximum = true,
            onDisableMaximumConfirm = {},
            onHexChange = {},
            onHexApply = {},
            onRescan = {},
            onOpenSettings = {},
        )
    }
}
