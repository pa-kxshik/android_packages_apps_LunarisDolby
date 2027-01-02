/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import org.lunaris.dolby.R
import org.lunaris.dolby.data.autoeq.IndexEntry
import org.lunaris.dolby.ui.components.HubHint
import org.lunaris.dolby.ui.components.HubMessage
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSearch
import org.lunaris.dolby.ui.components.hubItemShape
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel

@Composable
fun AutoEqScreen(viewModel: EqualizerViewModel, navController: NavController) {
    val context = LocalContext.current
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val entries by viewModel.filteredAutoEqList.collectAsStateWithLifecycle()
    val loading by viewModel.isSearchLoading.collectAsStateWithLifecycle()
    val active by viewModel.currentAppliedAutoEqId.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.initAutoEq(context)
        viewModel.updateSearchQuery("")
    }

    AutoEqPage(
        entries = entries,
        query = query,
        active = active,
        loading = loading,
        onBack = { navController.navigateUp() },
        onQuery = viewModel::updateSearchQuery,
        onPick = {
            viewModel.applyAutoEqProfileNetwork(context, it)
            navController.navigateUp()
        }
    )
}

@Composable
fun AutoEqPage(
    entries: List<IndexEntry>,
    query: String,
    active: String,
    loading: Boolean,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onPick: (IndexEntry) -> Unit,
) {
    HubPage(title = stringResource(R.string.dolby_autoeq_title), onBack = onBack) {
        item(key = "search") {
            Column { HubSearch(query, onQuery, stringResource(R.string.dolby_autoeq_search_hint)) }
        }
        if (entries.isEmpty()) {
            item(key = "message") {
                HubMessage(
                    stringResource(if (loading) R.string.loading else R.string.dolby_autoeq_no_results)
                )
            }
        } else {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                Box(modifier = Modifier.padding(bottom = 2.dp)) {
                    HubRow(
                        title = entry.name,
                        summary = "${entry.source} · ${entry.measurementRig}",
                        value = if (entry.id == active) {
                            stringResource(R.string.dolby_autoeq_active)
                        } else {
                            null
                        },
                        shape = hubItemShape(index, entries.size),
                        onClick = { onPick(entry) }
                    )
                }
            }
            item(key = "count") {
                HubHint(stringResource(R.string.dolby_autoeq_results_count, entries.size))
            }
        }
    }
}
