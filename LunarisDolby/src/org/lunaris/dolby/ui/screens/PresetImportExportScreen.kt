/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.data.PresetExportManager
import org.lunaris.dolby.domain.models.EqualizerPreset
import org.lunaris.dolby.domain.models.EqualizerUiState
import org.lunaris.dolby.ui.components.HubConfirmDialog
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSection
import org.lunaris.dolby.ui.components.HubTextButton
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel
import org.lunaris.dolby.utils.ToastHelper

@Composable
fun PresetImportExportScreen(viewModel: EqualizerViewModel, navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportManager = remember(context) { PresetExportManager(context) }
    val toast: (String) -> Unit = { ToastHelper.showToast(context, it) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var exporting by remember { mutableStateOf<EqualizerPreset?>(null) }
    var working by remember { mutableStateOf(false) }
    val userPresets = remember(uiState) {
        (uiState as? EqualizerUiState.Success)?.presets?.filter { it.isUserDefined }.orEmpty()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            exporting?.let { preset ->
                scope.launch {
                    working = true
                    exportManager.exportPresetToFile(preset, uri).fold(
                        onSuccess = {
                            toast(context.getString(R.string.preset_export_success))
                        },
                        onFailure = { e ->
                            toast("${context.getString(R.string.preset_export_failed)}: ${e.message}")
                        }
                    )
                    working = false
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                working = true
                exportManager.importPresetFromFile(uri).fold(
                    onSuccess = { preset ->
                        val error = viewModel.saveImportedPreset(preset)
                        if (error != null) {
                            toast(error)
                        } else {
                            toast("Preset '${preset.name}' imported! (${preset.bandMode.displayName})")
                            viewModel.loadEqualizer()
                        }
                    },
                    onFailure = { e ->
                        toast("${context.getString(R.string.preset_import_failed)}: ${e.message}")
                    }
                )
                working = false
            }
        }
    }

    val batchExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            scope.launch {
                working = true
                val state = uiState as? EqualizerUiState.Success
                val presets = state?.presets?.filter { it.isUserDefined } ?: emptyList()

                exportManager.exportMultiplePresets(presets, uri).fold(
                    onSuccess = {
                        toast("${presets.size} presets exported!")
                    },
                    onFailure = { e ->
                        toast("Batch export failed: ${e.message}")
                    }
                )
                working = false
            }
        }
    }

    val batchImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                working = true
                exportManager.importMultiplePresets(uri).fold(
                    onSuccess = { presets ->
                        var successCount = 0
                        presets.forEach { preset ->
                            if (viewModel.saveImportedPreset(preset) == null) {
                                successCount++
                            }
                        }
                        toast("Imported $successCount of ${presets.size} presets")
                        viewModel.loadEqualizer()
                    },
                    onFailure = { e ->
                        toast("Batch import failed: ${e.message}")
                    }
                )
                working = false
            }
        }
    }

    PresetImportExportPage(
        presets = userPresets,
        working = working,
        onBack = { navController.navigateUp() },
        onImport = { importLauncher.launch("*/*") },
        onImportAll = { batchImportLauncher.launch("*/*") },
        onPaste = {
            scope.launch {
                working = true
                exportManager.importPresetFromClipboard().fold(
                    onSuccess = { preset ->
                        val error = viewModel.saveImportedPreset(preset)
                        toast(error ?: context.getString(R.string.preset_import_success))
                    },
                    onFailure = { e ->
                        toast("${context.getString(R.string.preset_import_failed)}: ${e.message}")
                    }
                )
                working = false
            }
        },
        onExport = { preset ->
            exporting = preset
            exportLauncher.launch("${preset.name.replace(" ", "_")}_${preset.bandMode.value}band.ldp")
        },
        onExportAll = { batchExportLauncher.launch("dolby_presets_backup.ldp") },
        onCopy = { preset ->
            scope.launch {
                exportManager.copyPresetToClipboard(preset).onFailure { e ->
                    toast("${context.getString(R.string.preset_export_failed)}: ${e.message}")
                }
            }
        },
        onShare = { preset ->
            scope.launch {
                exportManager.createShareIntent(preset).fold(
                    onSuccess = { context.startActivity(it) },
                    onFailure = { e ->
                        toast("${context.getString(R.string.preset_export_failed)}: ${e.message}")
                    }
                )
            }
        },
        onDelete = viewModel::deletePreset
    )
}

@Composable
fun PresetImportExportPage(
    presets: List<EqualizerPreset>,
    working: Boolean,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onImportAll: () -> Unit,
    onPaste: () -> Unit,
    onExport: (EqualizerPreset) -> Unit,
    onExportAll: () -> Unit,
    onCopy: (EqualizerPreset) -> Unit,
    onShare: (EqualizerPreset) -> Unit,
    onDelete: (EqualizerPreset) -> Unit,
) {
    var deleting by remember { mutableStateOf<EqualizerPreset?>(null) }

    HubPage(title = stringResource(R.string.preset_import_export), onBack = onBack) {
        if (working) {
            item(key = "working") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
        }
        item(key = "import") {
            Column {
                HubSection(stringResource(R.string.import_presets))
                HubGroup {
                    HubRow(stringResource(R.string.import_single_file), onClick = onImport)
                    HubRow(stringResource(R.string.import_batch), onClick = onImportAll)
                    HubRow(stringResource(R.string.import_from_clipboard), onClick = onPaste)
                }
            }
        }
        item(key = "presets") {
            Column {
                HubSection(stringResource(R.string.your_custom_presets))
                if (presets.isEmpty()) {
                    HubMessage(
                        stringResource(R.string.import_export_empty_title),
                        stringResource(R.string.import_export_empty_desc)
                    )
                } else {
                    HubGroup {
                        presets.forEach { preset ->
                            PresetRow(preset, onExport, onCopy, onShare, onDelete = { deleting = it })
                        }
                    }
                    HubTextButton(stringResource(R.string.export_all), onClick = onExportAll)
                }
            }
        }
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
}

@Composable
private fun PresetRow(
    preset: EqualizerPreset,
    onExport: (EqualizerPreset) -> Unit,
    onCopy: (EqualizerPreset) -> Unit,
    onShare: (EqualizerPreset) -> Unit,
    onDelete: (EqualizerPreset) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        HubRow(
            title = preset.name,
            summary = stringResource(R.string.dolby_eq_bands_count, preset.bandMode.bandCount),
            onClick = { open = true }
        )
        Box(modifier = Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                listOf(
                    R.string.preset_export_single to onExport,
                    R.string.preset_copy_clipboard to onCopy,
                    R.string.preset_share to onShare,
                    R.string.dolby_geq_delete_preset to onDelete
                ).forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            open = false
                            action(preset)
                        }
                    )
                }
            }
        }
    }
}
