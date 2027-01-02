/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.lunaris.dolby.R
import org.lunaris.dolby.ui.components.HubGroup
import org.lunaris.dolby.ui.components.HubPage
import org.lunaris.dolby.ui.components.HubRow
import org.lunaris.dolby.ui.components.HubSection

private const val GITHUB = "https://github.com/"
private const val SOURCE = "Pong-Development/hardware_dolby"

private class Contributor(val name: String, val account: String, val part: String)

private val CONTRIBUTORS = listOf(
    Contributor("Ghost", "Ghosuto", "Rewrite Dolby in Compose (Lunaris Dolby)"),
    Contributor("Adithya R", "adithya2306", "AOSPA Dolby Manager (Initial Code)"),
    Contributor("Kenway", "kenway214", "Base & Treble Changes, EQ Tuning"),
    Contributor("tranQuila", "MrTopia", "Adding per-device dolby state memory"),
    Contributor("Pablo Escobar", "pabloescobar-reborn", "AutoEQ headphone correction profiles"),
)

private val TRANSLATORS = listOf(
    Contributor("sm6150-dreams", "sm6150-dreams", "Spanish (Spain)"),
    Contributor("SMarcosS", "S-Marcos-S", "Portuguese (Brazil)"),
    Contributor("Alhaidar Latif", "zylhdrXP", "Indonesian"),
    Contributor("Kacper", "ziomek3120", "Polish"),
    Contributor("rehork", "rehork", "Polish"),
    Contributor("DenlNister", "nnn950711", "Traditional Chinese"),
    Contributor("Ümit Taylan", "jinetty", "Turkish"),
    Contributor("Dmitry", "dkpost3", "Russian"),
    Contributor("Arman Altafi", "Arman-ATI", "Persian"),
    Contributor("ZetyaWyn", "ZetyaWyn", "Vietnamese"),
)

@Composable
fun CreditsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val open = { path: String ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB + path))) }
        Unit
    }
    HubPage(title = stringResource(R.string.dolby_credits), onBack = onBack) {
        item(key = "source") {
            HubGroup {
                HubRow("GitHub", summary = SOURCE, arrow = true) { open(SOURCE) }
            }
        }
        item(key = "contributors") {
            Column {
                HubSection(stringResource(R.string.dolby_contributors))
                HubGroup {
                    CONTRIBUTORS.forEach { HubRow(it.name, summary = it.part) { open(it.account) } }
                }
            }
        }
        item(key = "translators") {
            Column {
                HubSection(stringResource(R.string.dolby_translators))
                HubGroup {
                    TRANSLATORS.forEach { HubRow(it.name, summary = it.part) { open(it.account) } }
                }
            }
        }
    }
}
