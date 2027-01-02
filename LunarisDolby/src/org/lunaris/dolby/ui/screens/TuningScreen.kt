/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.DolbyUiState
import org.lunaris.dolby.ui.components.HubDetails
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubHint
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubSection
import org.lunaris.dolby.ui.components.HubSegments
import org.lunaris.dolby.ui.components.HubSlider
import org.lunaris.dolby.ui.components.HubSwitch
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel

/** Where the setters of the tuning page go. */
interface TuningActions {
    fun setBassLevel(level: Int)
    fun setBassCurve(curve: Int)
    fun setMidLevel(level: Int)
    fun setTrebleLevel(level: Int)
    fun setDialogueEnhancer(enabled: Boolean)
    fun setDialogueEnhancerAmount(amount: Int)
    fun setVolumeLeveler(enabled: Boolean)
    fun setSpeakerVirtualizer(enabled: Boolean)
    fun setHeadphoneVirtualizer(enabled: Boolean)
    fun setStereoWidening(amount: Int)
    fun setDolbyEnabled(enabled: Boolean)
    fun loadSettings()
}

@Composable
fun TuningScreen(viewModel: DolbyViewModel, navController: NavController) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TuningPage(state, viewModel, onBack = { navController.navigateUp() })
}

@Composable
fun TuningPage(state: DolbyUiState, actions: TuningActions, onBack: () -> Unit) {
    HubPage(title = stringResource(R.string.dolby_category_adv_settings), onBack = onBack) {
        when (state) {
            is DolbyUiState.Loading -> {}
            is DolbyUiState.Error -> item {
                HubMessage(
                    title = state.message,
                    action = stringResource(R.string.app_profiles_retry),
                    onAction = actions::loadSettings
                )
            }
            is DolbyUiState.Success -> item {
                if (state.settings.enabled) {
                    Column { Tuning(state, actions) }
                } else {
                    HubMessage(
                        title = stringResource(R.string.dolby_disabled_title),
                        action = stringResource(R.string.dolby_enable_action),
                        onAction = { actions.setDolbyEnabled(true) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Tuning(state: DolbyUiState.Success, actions: TuningActions) {
    val profile = state.profileSettings
    // The dynamic profile decides on voices and surround on its own
    val dynamic = state.settings.currentProfile == 0

    HubSection(stringResource(R.string.dolby_category_settings))
    HubGroup {
        Tone(
            title = stringResource(R.string.dolby_bass_enhancer),
            summary = stringResource(R.string.dolby_bass_enhancer_summary),
            levelTitle = stringResource(R.string.dolby_bass_level),
            level = profile.bassLevel,
            normal = 50,
            onLevel = actions::setBassLevel
        ) {
            val values = intArray(R.array.dolby_bass_curve_values)
            HubSegments(
                entries = stringArrayResource(R.array.dolby_bass_curve_entries).toList(),
                selected = values.indexOf(profile.bassCurve),
                onSelect = { actions.setBassCurve(values[it]) },
                inset = true
            )
            Spacer(Modifier.height(8.dp))
        }
        Tone(
            title = stringResource(R.string.dolby_mid_enhancer),
            summary = stringResource(R.string.dolby_mid_enhancer_summary),
            levelTitle = stringResource(R.string.dolby_mid_level),
            level = profile.midLevel,
            normal = 40,
            onLevel = actions::setMidLevel
        )
        Tone(
            title = stringResource(R.string.dolby_treble_enhancer),
            summary = stringResource(R.string.dolby_treble_enhancer_summary),
            levelTitle = stringResource(R.string.dolby_treble_level),
            level = profile.trebleLevel,
            normal = 30,
            onLevel = actions::setTrebleLevel
        )
    }

    HubSection(stringResource(R.string.dolby_section_voices))
    HubGroup {
        if (!dynamic) {
            HubSwitch(
                title = stringResource(R.string.dolby_dialogue_enhancer),
                summary = stringResource(R.string.dolby_dialogue_enhancer_summary),
                checked = profile.dialogueEnhancerEnabled,
                onCheckedChange = actions::setDialogueEnhancer
            )
            HubDetails(visible = profile.dialogueEnhancerEnabled) {
                HubSlider(
                    title = stringResource(R.string.dolby_dialogue_enhancer_dolby_strength),
                    value = profile.dialogueEnhancerAmount,
                    range = 1..12,
                    onValueChange = actions::setDialogueEnhancerAmount
                )
            }
        }
        HubSwitch(
            title = stringResource(R.string.dolby_volume_leveler),
            summary = stringResource(R.string.dolby_volume_leveler_summary),
            checked = state.settings.volumeLevelerEnabled,
            onCheckedChange = actions::setVolumeLeveler
        )
    }

    if (dynamic) {
        HubHint(stringResource(R.string.dolby_adv_settings_footer))
        return
    }

    HubSection(stringResource(R.string.dolby_surround_virtualizer))
    HubGroup {
        HubSwitch(
            title = stringResource(R.string.dolby_spk_virtualizer),
            summary = stringResource(
                if (state.isOnSpeaker) R.string.dolby_spk_virtualizer_summary
                else R.string.dolby_disconnect_headphones
            ),
            checked = profile.speakerVirtualizerEnabled,
            enabled = state.isOnSpeaker,
            onCheckedChange = actions::setSpeakerVirtualizer
        )
        HubSwitch(
            title = stringResource(R.string.dolby_hp_virtualizer),
            summary = stringResource(
                if (state.isOnSpeaker) R.string.dolby_connect_headphones
                else R.string.dolby_hp_virtualizer_summary
            ),
            checked = profile.headphoneVirtualizerEnabled,
            enabled = !state.isOnSpeaker,
            onCheckedChange = actions::setHeadphoneVirtualizer
        )
        HubDetails(visible = profile.headphoneVirtualizerEnabled && !state.isOnSpeaker) {
            HubSlider(
                title = stringResource(R.string.dolby_hp_virtualizer_dolby_strength),
                value = profile.stereoWideningAmount,
                range = 4..64,
                onValueChange = actions::setStereoWidening
            )
        }
    }
}

/** A level of 0 is off. Turning it on starts at [normal]. */
@Composable
private fun ColumnScope.Tone(
    title: String,
    summary: String,
    levelTitle: String,
    level: Int,
    normal: Int,
    onLevel: (Int) -> Unit,
    extra: @Composable () -> Unit = {},
) {
    HubSwitch(
        title = title,
        summary = summary,
        checked = level > 0,
        onCheckedChange = { onLevel(if (it) normal else 0) }
    )
    HubDetails(visible = level > 0) {
        HubSlider(
            title = levelTitle,
            value = level,
            range = 0..100,
            step = 5,
            onValueChange = onLevel,
            label = { "$it%" }
        )
        extra()
    }
}
