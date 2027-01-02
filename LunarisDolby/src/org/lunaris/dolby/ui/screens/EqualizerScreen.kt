/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.BandMode
import org.lunaris.dolby.domain.models.EqualizerPreset
import org.lunaris.dolby.domain.models.EqualizerUiState
import org.lunaris.dolby.ui.components.EqualizerCurve
import org.lunaris.dolby.ui.components.HubChoice
import org.lunaris.dolby.ui.components.HubChoiceTitle
import org.lunaris.dolby.ui.components.HubColors
import org.lunaris.dolby.ui.components.HubConfirmDialog
import org.lunaris.dolby.ui.components.HubDialog
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSection
import org.lunaris.dolby.ui.components.HubSegments
import org.lunaris.dolby.ui.components.HubTextButton
import org.lunaris.dolby.ui.components.MAX_GAIN
import org.lunaris.dolby.ui.components.rememberTick
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel
import kotlin.math.abs

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, navController: NavController) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadEqualizer() }

    EqualizerPage(
        state = state,
        onBack = { navController.navigateUp() },
        onOpen = { navController.navigate(it.route) { launchSingleTop = true } },
        onGain = viewModel::setBandGain,
        onPreset = viewModel::setPreset,
        onBandMode = viewModel::setBandMode,
        onSave = viewModel::savePreset,
        onDelete = viewModel::deletePreset,
        onReset = viewModel::resetGains,
        onRetry = viewModel::loadEqualizer,
    )
}

@Composable
fun EqualizerPage(
    state: EqualizerUiState,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    onGain: (Int, Int) -> Unit,
    onPreset: (EqualizerPreset) -> Unit,
    onBandMode: (BandMode) -> Unit,
    onSave: (String) -> String?,
    onDelete: (EqualizerPreset) -> Unit,
    onReset: () -> Unit,
    onRetry: () -> Unit,
) {
    var saving by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<EqualizerPreset?>(null) }
    var resetting by remember { mutableStateOf(false) }

    HubPage(title = stringResource(R.string.dolby_preset), onBack = onBack) {
        when (state) {
            is EqualizerUiState.Loading -> {}
            is EqualizerUiState.Error -> item {
                HubMessage(state.message, action = stringResource(R.string.app_profiles_retry), onAction = onRetry)
            }
            is EqualizerUiState.Success -> {
                item(key = "curve") { CurveCard(state, onGain, onBandMode) }
                item(key = "preset") { Presets(state, onPreset) }
                item(key = "bands") {
                    Column {
                        HubSection(stringResource(R.string.band_configuration))
                        HubSegments(
                            entries = BandMode.entries.map {
                                stringResource(R.string.dolby_eq_bands_count, it.bandCount)
                            },
                            selected = state.bandMode.ordinal,
                            onSelect = { onBandMode(BandMode.entries[it]) }
                        )
                    }
                }
                item(key = "more") {
                    Column {
                        HubSection(stringResource(R.string.dolby_more_options))
                        HubGroup {
                            HubRow(stringResource(R.string.dolby_save_preset)) { saving = true }
                            if (state.currentPreset.isUserDefined) {
                                HubRow(stringResource(R.string.dolby_geq_delete_preset)) {
                                    deleting = state.currentPreset
                                }
                            }
                            HubRow(
                                title = stringResource(R.string.dolby_autoeq_title),
                                summary = stringResource(R.string.dolby_autoeq_summary),
                                arrow = true,
                                onClick = { onOpen(Screen.AutoEq) }
                            )
                            HubRow(
                                title = stringResource(R.string.preset_import_export),
                                summary = stringResource(R.string.import_export_subtitle),
                                arrow = true,
                                onClick = { onOpen(Screen.ImportExport) }
                            )
                        }
                        HubTextButton(stringResource(R.string.dolby_geq_reset_gains)) {
                            resetting = true
                        }
                    }
                }
            }
        }
    }

    if (saving) {
        SaveDialog(onSave = onSave, onDismiss = { saving = false })
    }
    deleting?.let { preset ->
        HubConfirmDialog(
            title = stringResource(R.string.dolby_geq_delete_preset),
            message = stringResource(R.string.dolby_geq_delete_preset_prompt),
            onConfirm = {
                deleting = null
                onDelete(preset)
            },
            onDismiss = { deleting = null }
        )
    }
    if (resetting) {
        HubConfirmDialog(
            title = stringResource(R.string.dolby_geq_reset_gains),
            message = stringResource(R.string.dolby_geq_reset_gains_prompt),
            onConfirm = {
                resetting = false
                onReset()
            },
            onDismiss = { resetting = false }
        )
    }
}

@Composable
private fun CurveCard(
    state: EqualizerUiState.Success,
    onGain: (Int, Int) -> Unit,
    onBandMode: (BandMode) -> Unit,
) {
    val preset = state.currentPreset
    val flat = preset.name == stringResource(R.string.dolby_preset_default)
    val editable = flat || preset.bandMode == state.bandMode
    // Shown at once, while the real ones are saved in the background
    var bands by remember(state.bandGains) { mutableStateOf(state.bandGains) }
    var selected by rememberSaveable(bands.size) { mutableIntStateOf(bands.size / 4) }
    val band = bands.getOrNull(selected) ?: return
    val tick = rememberTick()
    val set = { index: Int, gain: Int ->
        bands = bands.toMutableList().also { it[index] = it[index].copy(gain = gain) }
    }

    HubGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(HubColors.card, RoundedCornerShape(4.dp))
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)
        ) {
            EqualizerCurve(
                bands = bands,
                selected = selected,
                enabled = editable,
                description = stringResource(R.string.dolby_eq_drag_hint),
                onSelect = { selected = it },
                onChange = set,
                onChangeFinished = { onGain(selected, bands[selected].gain) }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = frequency(band.frequency),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    modifier = Modifier.weight(1f)
                )
                Step("−", stringResource(R.string.band_tuner_decrement), editable) {
                    val gain = (band.gain - 1).coerceAtLeast(-MAX_GAIN)
                    tick()
                    set(selected, gain)
                    onGain(selected, gain)
                }
                Text(
                    text = decibels(band.gain),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp, fontFeatureSettings = "tnum"
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 72.dp)
                )
                Step("+", stringResource(R.string.band_tuner_increment), editable) {
                    val gain = (band.gain + 1).coerceAtMost(MAX_GAIN)
                    tick()
                    set(selected, gain)
                    onGain(selected, gain)
                }
            }
        }
        if (!editable) {
            HubRow(
                title = stringResource(
                    R.string.dolby_eq_switch_to_mode,
                    stringResource(R.string.dolby_eq_bands_count, preset.bandMode.bandCount)
                ),
                summary = stringResource(R.string.dolby_eq_readonly_hint),
                arrow = true,
                onClick = { onBandMode(preset.bandMode) }
            )
        }
    }
}

@Composable
private fun Step(sign: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Text(text = sign, fontSize = 22.sp)
    }
}

@Composable
private fun Presets(state: EqualizerUiState.Success, onPreset: (EqualizerPreset) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val tick = rememberTick()
    Column {
        HubSection(stringResource(R.string.dolby_geq_preset))
        HubGroup {
            HubRow(
                title = state.currentPreset.name,
                value = stringResource(if (open) R.string.dolby_close else R.string.app_profiles_change),
                onClick = { open = !open }
            )
            AnimatedVisibility(visible = open) {
                Column {
                    val own = state.presets.filter { it.isUserDefined }
                    val others = state.presets.filter { !it.isUserDefined }.groupBy { it.group }
                    val pick = { preset: EqualizerPreset ->
                        tick()
                        open = false
                        onPreset(preset)
                    }
                    val styles = others[null].orEmpty()
                    styles.firstOrNull()?.let { flat ->
                        HubChoice(flat.name, flat.name == state.currentPreset.name) { pick(flat) }
                    }
                    PresetGroup(stringResource(R.string.your_custom_presets), own, state, pick)
                    others.forEach { (group, presets) ->
                        if (group != null) PresetGroup(group, presets, state, pick)
                    }
                    PresetGroup(
                        stringResource(R.string.dolby_preset_styles), styles.drop(1), state, pick
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetGroup(
    title: String,
    presets: List<EqualizerPreset>,
    state: EqualizerUiState.Success,
    onPick: (EqualizerPreset) -> Unit,
) {
    if (presets.isEmpty()) return
    HubChoiceTitle(title)
    presets.forEach { preset ->
        HubChoice(
            text = preset.name.removePrefix("${preset.group}: "),
            selected = preset.name == state.currentPreset.name
        ) { onPick(preset) }
    }
}

@Composable
private fun SaveDialog(onSave: (String) -> String?, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    HubDialog(
        title = stringResource(R.string.dolby_geq_new_preset),
        confirm = stringResource(R.string.dolby_save),
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            error = onSave(name)
            if (error == null) onDismiss()
        },
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                error = null
            },
            label = { Text(stringResource(R.string.dolby_geq_preset_name)) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun frequency(hertz: Int): String = if (hertz < 1000) {
    "$hertz Hz"
} else {
    "%.1f".format(hertz / 1000f).removeSuffix(".0").removeSuffix(",0") + " kHz"
}

private fun decibels(gain: Int): String {
    val sign = if (gain > 0) "+" else if (gain < 0) "−" else ""
    return "%s%.1f dB".format(sign, abs(gain) / 10f)
}
