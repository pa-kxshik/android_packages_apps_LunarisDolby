/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AppProfileManager
import org.lunaris.dolby.domain.models.DolbyUiState
import org.lunaris.dolby.service.DolbyNotificationListener
import org.lunaris.dolby.ui.components.HubConfirmDialog
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubHint
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSection
import org.lunaris.dolby.ui.components.HubSegments
import org.lunaris.dolby.ui.components.HubSwitch
import org.lunaris.dolby.ui.components.HubTextButton
import org.lunaris.dolby.ui.components.LocalHubEnabled
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel

/** What the home page shows besides the Dolby settings. */
data class HomeExtras(
    val notificationAccess: Boolean = true,
    val appProfiles: Int = 0,
    val switchByApp: Boolean = false,
    val rememberDevices: Boolean = false,
)

@Composable
fun HomeScreen(viewModel: DolbyViewModel, navController: NavController) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = remember(context) { dolbyPrefs(context) }
    var extras by remember { mutableStateOf(readExtras(context)) }

    // The equalizer page may have changed the preset
    LaunchedEffect(Unit) { viewModel.loadSettings() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { extras = readExtras(context) }

    HomePage(
        state = state,
        extras = extras,
        onBack = { activity?.finish() },
        onOpen = { navController.navigate(it.route) { launchSingleTop = true } },
        onEnable = viewModel::setDolbyEnabled,
        onProfile = viewModel::setProfile,
        onIeq = viewModel::setIeqPreset,
        onRememberDevices = {
            prefs.edit().putBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, it).apply()
            extras = extras.copy(rememberDevices = it)
        },
        onNotificationAccess = {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        },
        onReset = viewModel::resetAllProfiles,
        onRetry = viewModel::loadSettings,
    )
}

@Composable
fun HomePage(
    state: DolbyUiState,
    extras: HomeExtras,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    onEnable: (Boolean) -> Unit,
    onProfile: (Int) -> Unit,
    onIeq: (Int) -> Unit,
    onRememberDevices: (Boolean) -> Unit,
    onNotificationAccess: () -> Unit,
    onReset: () -> Unit,
    onRetry: () -> Unit,
) {
    var askReset by remember { mutableStateOf(false) }

    HubPage(title = stringResource(R.string.dolby_title), onBack = onBack) {
        when (state) {
            is DolbyUiState.Loading -> {}
            is DolbyUiState.Error -> item {
                HubMessage(state.message, action = stringResource(R.string.app_profiles_retry), onAction = onRetry)
            }
            is DolbyUiState.Success -> {
                item(key = "main") { MainSwitch(state, onEnable) }
                if (!extras.notificationAccess) {
                    item(key = "access") {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            HubGroup {
                                HubRow(
                                    title = stringResource(R.string.enable_notification_access),
                                    summary = stringResource(R.string.enable_notification_access_desc),
                                    arrow = true,
                                    onClick = onNotificationAccess
                                )
                            }
                        }
                    }
                }
                item(key = "settings") {
                    CompositionLocalProvider(LocalHubEnabled provides state.settings.enabled) {
                        Column { Settings(state, extras, onOpen, onProfile, onIeq, onRememberDevices) }
                    }
                }
                item(key = "reset") {
                    HubTextButton(stringResource(R.string.dolby_reset_all)) { askReset = true }
                }
                item(key = "credits") {
                    HubTextButton(stringResource(R.string.dolby_credits)) { onOpen(Screen.Credits) }
                }
            }
        }
    }

    if (askReset) {
        HubConfirmDialog(
            title = stringResource(R.string.dolby_reset_all),
            message = stringResource(R.string.dolby_reset_all_message),
            onConfirm = {
                askReset = false
                onReset()
            },
            onDismiss = { askReset = false }
        )
    }
}

@Composable
private fun MainSwitch(state: DolbyUiState.Success, onEnable: (Boolean) -> Unit) {
    HubGroup {
        HubSwitch(
            title = stringResource(R.string.dolby_title),
            summary = stringResource(
                when {
                    !state.settings.enabled -> R.string.dolby_off
                    state.isOnSpeaker -> R.string.dolby_on_speakers
                    else -> R.string.dolby_on_headphones
                }
            ),
            checked = state.settings.enabled,
            onCheckedChange = onEnable
        )
    }
}

@Composable
private fun Settings(
    state: DolbyUiState.Success,
    extras: HomeExtras,
    onOpen: (Screen) -> Unit,
    onProfile: (Int) -> Unit,
    onIeq: (Int) -> Unit,
    onRememberDevices: (Boolean) -> Unit,
) {
    val profiles = intArray(R.array.dolby_profile_values)
    HubSection(stringResource(R.string.dolby_profile_title))
    HubSegments(
        entries = stringArrayResource(R.array.dolby_profile_entries).toList(),
        selected = profiles.indexOf(state.settings.currentProfile),
        onSelect = { onProfile(profiles[it]) },
        columns = 4
    )

    // The dynamic profile decides on its own
    AnimatedVisibility(visible = state.settings.currentProfile != 0) {
        Column {
            val values = intArray(R.array.dolby_ieq_values)
            HubSection(stringResource(R.string.dolby_ieq))
            HubSegments(
                entries = stringArrayResource(R.array.dolby_ieq_entries).toList(),
                selected = values.indexOf(state.profileSettings.ieqPreset),
                onSelect = { onIeq(values[it]) }
            )
            HubHint(
                stringResource(
                    when (state.profileSettings.ieqPreset) {
                        1 -> R.string.dolby_ieq_detailed_summary
                        2 -> R.string.dolby_ieq_balanced_summary
                        3 -> R.string.dolby_ieq_warm_summary
                        else -> R.string.dolby_ieq_off_summary
                    }
                )
            )
        }
    }

    HubSection(stringResource(R.string.dolby_section_sound))
    HubGroup {
        HubRow(
            title = stringResource(R.string.dolby_preset),
            summary = state.currentPresetName,
            icon = Icons.Rounded.Tune,
            arrow = true,
            onClick = { onOpen(Screen.Equalizer) }
        )
        HubRow(
            title = stringResource(R.string.dolby_category_adv_settings),
            summary = stringResource(R.string.dolby_advanced_summary),
            icon = Icons.Rounded.GraphicEq,
            arrow = true,
            onClick = { onOpen(Screen.Tuning) }
        )
    }

    HubSection(stringResource(R.string.dolby_section_automatic))
    HubGroup {
        HubRow(
            title = stringResource(R.string.app_profiles_title),
            summary = if (extras.appProfiles == 0) {
                stringResource(R.string.app_profiles_desc)
            } else {
                pluralStringResource(
                    R.plurals.app_profiles_count, extras.appProfiles, extras.appProfiles
                )
            },
            icon = Icons.Rounded.Apps,
            arrow = true,
            onClick = { onOpen(Screen.AppProfiles) }
        )
        // Both would change the profile, so only one of them can be on
        HubSwitch(
            title = stringResource(R.string.device_state_memory_title),
            summary = stringResource(
                if (extras.switchByApp) R.string.app_profile_conflict_summary
                else R.string.device_state_memory_summary
            ),
            icon = Icons.Rounded.Headphones,
            checked = extras.rememberDevices,
            enabled = !extras.switchByApp,
            onCheckedChange = onRememberDevices
        )
    }
}

@Composable
internal fun intArray(id: Int): List<Int> = stringArrayResource(id).map { it.toInt() }

internal fun dolbyPrefs(context: Context) =
    context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE)

private fun readExtras(context: Context): HomeExtras {
    val prefs = dolbyPrefs(context)
    val listeners = Settings.Secure.getString(
        context.contentResolver, "enabled_notification_listeners"
    )
    val listener = ComponentName(context, DolbyNotificationListener::class.java).flattenToString()
    return HomeExtras(
        notificationAccess = listeners?.contains(listener) == true,
        appProfiles = AppProfileManager(context).getAppsWithProfiles().size,
        switchByApp = prefs.getBoolean(PREF_SWITCH_BY_APP, false),
        rememberDevices = prefs.getBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, false)
    )
}
