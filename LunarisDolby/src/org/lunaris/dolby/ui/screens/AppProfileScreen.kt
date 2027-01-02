/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AppInfo
import org.lunaris.dolby.domain.models.AppProfileUiState
import org.lunaris.dolby.service.AppProfileMonitorService
import org.lunaris.dolby.ui.components.HubColors
import org.lunaris.dolby.ui.components.HubConfirmDialog
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSearch
import org.lunaris.dolby.ui.components.HubSection
import org.lunaris.dolby.ui.components.HubSwitch
import org.lunaris.dolby.ui.components.HubTextButton
import org.lunaris.dolby.ui.components.hubItemShape
import org.lunaris.dolby.ui.components.rememberTick
import org.lunaris.dolby.ui.viewmodel.AppProfileViewModel

internal const val PREF_SWITCH_BY_APP = "app_profile_monitoring_enabled"
private const val PREF_HEADPHONES_ONLY = "app_profile_headphone_only"
private const val PREF_TOASTS = "app_profile_show_toasts"

data class AppProfileOptions(
    val switchByApp: Boolean,
    val headphonesOnly: Boolean,
    val toasts: Boolean,
    /** Has its own settings for each device, which excludes switching by app. */
    val rememberDevices: Boolean,
)

@Composable
fun AppProfileScreen(viewModel: AppProfileViewModel, navController: NavController) {
    val context = LocalContext.current
    val prefs = remember(context) { dolbyPrefs(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var askAccess by rememberSaveable { mutableStateOf(false) }
    val read = {
        AppProfileOptions(
            switchByApp = prefs.getBoolean(PREF_SWITCH_BY_APP, false),
            headphonesOnly = prefs.getBoolean(PREF_HEADPHONES_ONLY, false),
            toasts = prefs.getBoolean(PREF_TOASTS, true),
            rememberDevices = prefs.getBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, false)
        )
    }
    var options by remember { mutableStateOf(read()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { options = read() }

    AppProfilePage(
        state = state,
        options = options,
        onBack = { navController.navigateUp() },
        onSwitchByApp = {
            if (it && !hasUsageAccess(context)) {
                askAccess = true
            } else {
                prefs.edit().putBoolean(PREF_SWITCH_BY_APP, it).apply()
                if (it) {
                    AppProfileMonitorService.startMonitoring(context)
                } else {
                    AppProfileMonitorService.stopMonitoring(context)
                }
                options = read()
            }
        },
        onHeadphonesOnly = {
            prefs.edit().putBoolean(PREF_HEADPHONES_ONLY, it).apply()
            options = read()
        },
        onToasts = {
            prefs.edit().putBoolean(PREF_TOASTS, it).apply()
            options = read()
        },
        onProfile = viewModel::setAppProfile,
        onClear = viewModel::clearAllAppProfiles,
        onRetry = viewModel::loadApps
    )

    if (askAccess) {
        HubConfirmDialog(
            title = stringResource(R.string.app_profiles_permission_required),
            message = stringResource(R.string.app_profiles_permission_required_details),
            confirm = stringResource(R.string.app_profiles_grant_permission),
            onConfirm = {
                askAccess = false
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
            onDismiss = { askAccess = false }
        )
    }
}

@Composable
fun AppProfilePage(
    state: AppProfileUiState,
    options: AppProfileOptions,
    onBack: () -> Unit,
    onSwitchByApp: (Boolean) -> Unit,
    onHeadphonesOnly: (Boolean) -> Unit,
    onToasts: (Boolean) -> Unit,
    onProfile: (String, Int) -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var clearing by remember { mutableStateOf(false) }
    val names = stringArrayResource(R.array.dolby_profile_entries)
    val profiles = intArray(R.array.dolby_profile_values).zip(names)

    val apps = (state as? AppProfileUiState.Success)?.apps.orEmpty()
    // Apps with a profile come first, but don't move while one is picked
    val order = remember(apps.size) {
        apps.sortedByDescending { it.assignedProfile >= 0 }.map { it.packageName }
    }
    val shown = remember(apps, order, query) {
        val byName = apps.associateBy { it.packageName }
        order.mapNotNull { byName[it] }.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    HubPage(title = stringResource(R.string.app_profiles_title), onBack = onBack) {
        item(key = "options") {
            HubGroup {
                HubSwitch(
                    title = stringResource(R.string.app_profiles_auto_switch),
                    summary = stringResource(
                        if (options.rememberDevices) R.string.device_state_memory_conflict_summary
                        else R.string.app_profiles_auto_switch_summary
                    ),
                    checked = options.switchByApp,
                    enabled = !options.rememberDevices,
                    onCheckedChange = onSwitchByApp
                )
                if (options.switchByApp) {
                    HubSwitch(
                        title = stringResource(R.string.app_profiles_headphone_only),
                        summary = stringResource(R.string.app_profiles_headphone_only_description),
                        checked = options.headphonesOnly,
                        onCheckedChange = onHeadphonesOnly
                    )
                    HubSwitch(
                        title = stringResource(R.string.app_profiles_show_toasts),
                        checked = options.toasts,
                        onCheckedChange = onToasts
                    )
                }
            }
        }
        item(key = "search") {
            Column {
                HubSection(stringResource(R.string.app_profiles_apps))
                HubSearch(query, { query = it }, stringResource(R.string.app_profiles_search_placeholder))
            }
        }
        when {
            state is AppProfileUiState.Loading -> item(key = "message") {
                HubMessage(stringResource(R.string.app_profiles_loading))
            }
            state is AppProfileUiState.Error -> item(key = "message") {
                HubMessage(state.message, action = stringResource(R.string.app_profiles_retry), onAction = onRetry)
            }
            shown.isEmpty() -> item(key = "message") {
                HubMessage(stringResource(R.string.app_profiles_no_apps_found))
            }
            else -> itemsIndexed(shown, key = { _, app -> app.packageName }) { index, app ->
                AppRow(
                    app = app,
                    profiles = profiles,
                    index = index,
                    count = shown.size,
                    onProfile = { onProfile(app.packageName, it) }
                )
            }
        }
        if (apps.any { it.assignedProfile >= 0 }) {
            item(key = "clear") {
                HubTextButton(stringResource(R.string.app_profiles_clear_all)) { clearing = true }
            }
        }
    }

    if (clearing) {
        HubConfirmDialog(
            title = stringResource(R.string.app_profiles_clear_all),
            message = stringResource(R.string.app_profiles_clear_all_message),
            onConfirm = {
                clearing = false
                onClear()
            },
            onDismiss = { clearing = false }
        )
    }
}

@Composable
private fun AppRow(
    app: AppInfo,
    profiles: List<Pair<Int, String>>,
    index: Int,
    count: Int,
    onProfile: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val tick = rememberTick()
    val default = stringResource(R.string.app_profiles_default)
    val pixels = with(LocalDensity.current) { 36.dp.roundToPx() }
    val icon = remember(app.packageName, pixels) {
        runCatching { app.icon?.toBitmap(pixels, pixels)?.asImageBitmap() }.getOrNull()
    }

    Box(modifier = Modifier.padding(bottom = 2.dp)) {
        HubRow(
            title = app.appName,
            value = profiles.firstOrNull { it.first == app.assignedProfile }?.second ?: default,
            image = {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Spacer(Modifier.size(36.dp))
                }
            },
            shape = hubItemShape(index, count),
            onClick = { open = true }
        )
        Box(modifier = Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                (listOf(-1 to default) + profiles).forEach { (value, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        trailingIcon = if (value == app.assignedProfile) {
                            { Icon(Icons.Rounded.Check, null, tint = HubColors.accent) }
                        } else {
                            null
                        },
                        onClick = {
                            tick()
                            open = false
                            if (value != app.assignedProfile) onProfile(value)
                        }
                    )
                }
            }
        }
    }
}

private fun hasUsageAccess(context: Context): Boolean =
    context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
    ) == AppOpsManager.MODE_ALLOWED
