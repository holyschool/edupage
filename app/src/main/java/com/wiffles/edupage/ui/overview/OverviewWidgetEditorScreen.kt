package com.wiffles.edupage.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.wiffles.edupage.R
import com.wiffles.edupage.data.OverviewWidget
import com.wiffles.edupage.data.OverviewWidgetConfig
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlin.math.roundToInt

/**
 * Full-screen editor for the Overview page. Every enabled card can be moved, scaled, removed,
 * and any card that was removed can be added back from the bottom sheet. The layout is persisted
 * by [OverviewViewModel] in the same format the Overview itself reads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewWidgetEditorScreen(
    onBack: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val layout by viewModel.widgetLayout.collectAsState()
    val haptics = rememberAppHaptics()
    var showAddSheet by remember { mutableStateOf(false) }

    val unused = remember(layout) {
        OverviewWidget.entries.filter { widget -> layout.none { it.widget == widget } }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.widget_editor_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.widget_editor_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { haptics.virtualKey(); onBack() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            haptics.virtualKey()
                            viewModel.resetWidgetLayout()
                        },
                    ) {
                        Icon(
                            Icons.Rounded.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.widget_editor_reset))
                    }
                    Spacer(Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (layout.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.widget_editor_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            itemsIndexed(
                items = layout,
                key = { _, config -> config.widget.key },
            ) { index, config ->
                WidgetEditorCard(
                    config = config,
                    canMoveUp = index > 0,
                    canMoveDown = index < layout.lastIndex,
                    onMoveUp = {
                        haptics.virtualKey()
                        viewModel.moveWidget(config.widget, -1)
                    },
                    onMoveDown = {
                        haptics.virtualKey()
                        viewModel.moveWidget(config.widget, 1)
                    },
                    onScaleDown = {
                        haptics.tick()
                        viewModel.setWidgetScale(
                            config.widget,
                            config.safeScale - OverviewWidgetConfig.STEP,
                        )
                    },
                    onScaleUp = {
                        haptics.tick()
                        viewModel.setWidgetScale(
                            config.widget,
                            config.safeScale + OverviewWidgetConfig.STEP,
                        )
                    },
                    onRemove = {
                        haptics.virtualKey()
                        viewModel.setWidgetEnabled(config.widget, false)
                    },
                )
            }

            item(key = "add") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        haptics.virtualKey()
                        showAddSheet = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Text(
                            text = stringResource(R.string.widget_editor_add),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AppBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.widget_editor_add_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (unused.isEmpty()) {
                    Text(
                        text = stringResource(R.string.widget_editor_no_unused),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column {
                            unused.forEachIndexed { index, widget ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    )
                                }
                                ListItem(
                                    headlineContent = { Text(widgetLabel(widget)) },
                                    supportingContent = {
                                        Text(stringResource(R.string.widget_editor_add_desc))
                                    },
                                    leadingContent = {
                                        Icon(
                                            imageVector = widgetIcon(widget),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    trailingContent = {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        haptics.virtualKey()
                                        viewModel.setWidgetEnabled(widget, true)
                                    },
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceBright,
                                    ),
                                )
                            }
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = { showAddSheet = false },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.messages_detail_close))
                }
            }
        }
    }
}

@Composable
private fun WidgetEditorCard(
    config: OverviewWidgetConfig,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onScaleDown: () -> Unit,
    onScaleUp: () -> Unit,
    onRemove: () -> Unit,
) {
    val widget = config.widget
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = widgetIcon(widget),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = widgetLabel(widget),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.widget_editor_move_up),
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.widget_editor_move_down),
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.widget_editor_remove),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(start = 52.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.widget_editor_scale),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = onScaleDown,
                    enabled = config.safeScale > OverviewWidgetConfig.MIN_SCALE,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.widget_editor_scale_down),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "${(config.safeScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = onScaleUp,
                    enabled = config.safeScale < OverviewWidgetConfig.MAX_SCALE,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.widget_editor_scale_up),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.widget_editor_preview),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 52.dp, top = 6.dp),
            )
            WidgetPreview(
                widget = widget,
                scale = config.safeScale,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

private enum class WidgetPreviewStyle { LIST, TILES, STAT }

private fun previewStyle(widget: OverviewWidget): WidgetPreviewStyle = when (widget) {
    OverviewWidget.GRADES, OverviewWidget.QUICK_ACTIONS -> WidgetPreviewStyle.TILES
    OverviewWidget.MEALS, OverviewWidget.AI_STUDY -> WidgetPreviewStyle.STAT
    else -> WidgetPreviewStyle.LIST
}

/**
 * A lightweight stand-in for the real card on the overview. It uses the same palette and
 * expressive silhouettes, and it grows with the configured scale so resizing is visible here
 * instead of only after going back.
 */
@Composable
private fun WidgetPreview(
    widget: OverviewWidget,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val s = scale.coerceIn(OverviewWidgetConfig.MIN_SCALE, OverviewWidgetConfig.MAX_SCALE)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy((7 * s).dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PastelIcon(
                    icon = widgetIcon(widget),
                    key = "preview-${widget.key}",
                    containerSize = (30 * s).dp,
                    iconSize = (16 * s).dp,
                    shape = expressiveShapeFor(widget.ordinal),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MiniBar(0.55f, (8 * s).dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f))
                    MiniBar(0.33f, (6 * s).dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f))
                }
            }
            when (previewStyle(widget)) {
                WidgetPreviewStyle.LIST -> Column(
                    verticalArrangement = Arrangement.spacedBy((5 * s).dp),
                ) {
                    repeat(3) { row ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((7 * s).dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(
                                        if (row == 0) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                        },
                                    ),
                            )
                            MiniBar(
                                fraction = 1f,
                                height = (7 * s).dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f),
                                modifier = Modifier.width(((58 + row * 14) * s).dp),
                            )
                            Spacer(Modifier.weight(1f))
                            MiniBar(
                                fraction = 1f,
                                height = (7 * s).dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                modifier = Modifier.width((30 * s).dp),
                            )
                        }
                    }
                }
                WidgetPreviewStyle.TILES -> Row(
                    horizontalArrangement = Arrangement.spacedBy((7 * s).dp),
                ) {
                    repeat(4) { index ->
                        Box(
                            modifier = Modifier
                                .size((30 * s).dp)
                                .background(
                                    color = MaterialTheme.colorScheme
                                        .primaryContainer.copy(alpha = 0.55f),
                                    shape = expressiveShapeFor(index + widget.ordinal),
                                ),
                        )
                    }
                }
                WidgetPreviewStyle.STAT -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    MiniBar(
                        fraction = 1f,
                        height = (12 * s).dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        modifier = Modifier.weight(1f),
                    )
                    MiniBar(
                        fraction = 1f,
                        height = (18 * s).dp,
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.30f),
                        modifier = Modifier.width((42 * s).dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniBar(
    fraction: Float,
    height: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .background(color),
    )
}

@Composable
private fun widgetLabel(widget: OverviewWidget): String = stringResource(
    when (widget) {
        OverviewWidget.PREPARE -> R.string.widget_prepare
        OverviewWidget.TIMETABLE -> R.string.widget_timetable
        OverviewWidget.GRADES -> R.string.widget_grades
        OverviewWidget.HOMEWORK -> R.string.widget_homework
        OverviewWidget.MESSAGES -> R.string.widget_messages
        OverviewWidget.EVENTS -> R.string.widget_events
        OverviewWidget.MEALS -> R.string.widget_meals
        OverviewWidget.QUICK_ACTIONS -> R.string.widget_quick_actions
        OverviewWidget.AI_STUDY -> R.string.widget_ai_study
    }
)

private fun widgetIcon(widget: OverviewWidget): ImageVector = when (widget) {
    OverviewWidget.PREPARE -> Icons.Rounded.EventNote
    OverviewWidget.TIMETABLE -> Icons.Rounded.Schedule
    OverviewWidget.GRADES -> Icons.Rounded.Grade
    OverviewWidget.HOMEWORK -> Icons.AutoMirrored.Rounded.Assignment
    OverviewWidget.MESSAGES -> Icons.Rounded.Email
    OverviewWidget.EVENTS -> Icons.Default.Event
    OverviewWidget.MEALS -> Icons.Rounded.Restaurant
    OverviewWidget.QUICK_ACTIONS -> Icons.Rounded.Bolt
    OverviewWidget.AI_STUDY -> Icons.Rounded.AutoAwesome
}