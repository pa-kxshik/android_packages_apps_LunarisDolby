/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.utils.HapticFeedbackHelper.HapticIntensity
import org.lunaris.dolby.utils.rememberHapticFeedback
import kotlin.math.roundToInt

/*
 * The parts all pages are made of: neutral cards on a plain page, one accent color.
 * Cards of a group are 2 dp apart, groups have a title above them.
 */

private val Outer = 20.dp
private val Inner = 4.dp
private const val DISABLED_ALPHA = 0.4f

/** False greys out and blocks everything inside. */
val LocalHubEnabled = compositionLocalOf { true }

object HubColors {
    private val dark: Boolean
        @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val card: Color
        @Composable get() = MaterialTheme.colorScheme.run {
            if (dark) surfaceContainerLow else surfaceBright
        }
    val track: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainerHighest
    val muted: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val accent: Color
        @Composable get() = MaterialTheme.colorScheme.primary
}

/** The shape of a card in a list that is too long to be one [HubGroup]. */
fun hubItemShape(index: Int, count: Int): Shape {
    val top = if (index == 0) Outer else Inner
    val bottom = if (index == count - 1) Outer else Inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
fun rememberTick(): () -> Unit {
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    return { scope.launch { haptic.performHaptic(HapticIntensity.TICK) } }
}

@Composable
fun HubPage(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.dolby_back)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
        }
        // The list scrolls below the navigation bar, and its end stays above it.
        val bottom = WindowInsets.navigationBars.union(WindowInsets.ime)
            .asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottom + 24.dp),
            content = content
        )
    }
}

@Composable
fun HubSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = HubColors.accent,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

@Composable
fun HubHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
        color = HubColors.muted,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
    )
}

/** Rounds its outer corners, so that rows can come and go inside. */
@Composable
fun HubGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Outer)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
private fun RowContent(
    title: String,
    summary: String?,
    icon: (@Composable () -> Unit)?,
    enabled: Boolean,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        icon?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = HubColors.muted
                )
            }
        }
        trailing()
    }
}

@Composable
private fun HubIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = HubColors.muted,
        modifier = Modifier.size(22.dp)
    )
}

@Composable
fun HubRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    image: (@Composable () -> Unit)? = null,
    value: String? = null,
    arrow: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(Inner),
    onClick: () -> Unit,
) {
    val active = enabled && LocalHubEnabled.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(HubColors.card)
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
    ) {
        RowContent(title, summary, image ?: icon?.let { { HubIcon(it) } }, active) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = HubColors.muted,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 160.dp)
                )
            }
            if (arrow) HubIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight)
        }
    }
}

@Composable
fun HubSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val tick = rememberTick()
    val active = enabled && LocalHubEnabled.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Inner))
            .background(HubColors.card)
            .toggleable(value = checked, enabled = active, role = Role.Switch) {
                tick()
                onCheckedChange(it)
            }
    ) {
        RowContent(title, summary, icon?.let { { HubIcon(it) } }, active) { Toggle(checked) }
    }
}

@Composable
private fun Toggle(checked: Boolean) {
    val track by animateColorAsState(
        if (checked) HubColors.accent else HubColors.track, label = "track"
    )
    val thumb by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline,
        label = "thumb"
    )
    val size by animateDpAsState(if (checked) 18.dp else 12.dp, label = "size")
    val start by animateDpAsState(if (checked) 22.dp else 7.dp, label = "start")
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .background(track, CircleShape),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = start)
                .size(size)
                .background(thumb, CircleShape)
        )
    }
}

/** A card below a switch, for what belongs to it. */
@Composable
fun ColumnScope.HubDetails(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible = visible && LocalHubEnabled.current) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Inner))
                .background(HubColors.card)
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubSlider(
    title: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    step: Int = 1,
    label: (Int) -> String = { it.toString() },
) {
    val tick = rememberTick()
    // Settings are saved in the background, so follow them only while nobody drags.
    var position by remember { mutableFloatStateOf(value.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) position = value.toFloat() }
    val shown = position.roundToInt()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = label(shown),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp, fontFeatureSettings = "tnum"
            ),
            color = HubColors.muted
        )
    }
    val accent = HubColors.accent
    val track = HubColors.track
    Slider(
        value = position,
        onValueChange = {
            dragging = true
            val new = it.roundToInt()
            val changed = new != position.roundToInt()
            position = it
            if (changed) {
                tick()
                onValueChange(new)
            }
        },
        onValueChangeFinished = { dragging = false },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first) / step - 1,
        thumb = { Box(Modifier.size(18.dp).background(accent, CircleShape)) },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            val fraction = ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .drawBehind {
                        val radius = CornerRadius(size.height / 2)
                        drawRoundRect(track, cornerRadius = radius)
                        val width = size.width * fraction
                        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                        drawRoundRect(accent, Offset(left, 0f), Size(width, size.height), radius)
                    }
            )
        },
        modifier = Modifier
            .height(44.dp)
            .semantics { contentDescription = title }
    )
}

/**
 * One choice out of a few, [columns] to a row, or half as many if the words are too long for
 * that. The last one fills the rest of its row.
 * @param inset for use on a card instead of the page
 */
@Composable
fun HubSegments(
    entries: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    columns: Int = entries.size,
    inset: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    BoxWithConstraints {
        val longest = remember(entries, style, density) {
            entries.flatMap { it.split(' ', '/') }
                .maxOf { measurer.measure(it, style, density = density).size.width }
        }
        val room = with(density) { ((maxWidth - 3.dp * (columns - 1)) / columns - 8.dp).toPx() }
        SegmentRows(
            entries, selected, onSelect, if (longest > room) (columns + 1) / 2 else columns, inset
        )
    }
}

@Composable
private fun SegmentRows(
    entries: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    columns: Int,
    inset: Boolean,
) {
    val tick = rememberTick()
    val enabled = LocalHubEnabled.current
    val rows = entries.indices.chunked(columns)
    Column(
        modifier = Modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                row.forEach { index ->
                    val on = index == selected
                    val top = rowIndex == 0
                    val bottom = rowIndex == rows.lastIndex
                    val start = index == row.first()
                    val end = index == row.last()
                    val background by animateColorAsState(
                        when {
                            on -> MaterialTheme.colorScheme.secondaryContainer
                            inset -> HubColors.track
                            else -> HubColors.card
                        },
                        label = "segment"
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (end) (columns - row.size + 1).toFloat() else 1f)
                            .fillMaxHeight()
                            .heightIn(min = 44.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = corner(on || top && start),
                                    topEnd = corner(on || top && end),
                                    bottomEnd = corner(on || bottom && end),
                                    bottomStart = corner(on || bottom && start)
                                )
                            )
                            .background(background)
                            .selectable(selected = on, enabled = enabled, role = Role.RadioButton) {
                                if (!on) {
                                    tick()
                                    onSelect(index)
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = entries[index],
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (on) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun corner(round: Boolean) =
    animateDpAsState(if (round) 20.dp else 8.dp, label = "corner").value

/** An entry of a list that opens in place. */
@Composable
fun HubChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(HubColors.card)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (selected) HubColors.accent else HubColors.muted,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = HubColors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Names the entries below it. */
@Composable
fun HubChoiceTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .background(HubColors.card)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

@Composable
fun HubTextButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
    }
}

@Composable
fun HubSearch(query: String, onQueryChange: (String) -> Unit, hint: String) {
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(HubColors.accent),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .semantics { contentDescription = hint }
    ) { field ->
        Row(
            modifier = Modifier
                .height(48.dp)
                .background(HubColors.card, CircleShape)
                .padding(start = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = HubColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                field()
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = stringResource(R.string.dolby_autoeq_clear),
                        tint = HubColors.muted
                    )
                }
            }
        }
    }
}

/** For loading, errors and empty lists. */
@Composable
fun HubMessage(title: String, text: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            textAlign = TextAlign.Center
        )
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = HubColors.muted,
                textAlign = TextAlign.Center
            )
        }
        if (action != null) HubTextButton(action, onClick = onAction)
    }
}

@Composable
fun HubDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = content,
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun HubConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirm: String = title,
) {
    HubDialog(title, confirm, onConfirm, onDismiss) { Text(message) }
}
