package com.wiffles.edupage.ui.overview

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.wiffles.edupage.R
import com.wiffles.edupage.data.HomeworkItem
import com.wiffles.edupage.data.OverviewWidget
import com.wiffles.edupage.data.OverviewWidgetConfig
import com.wiffles.edupage.data.UpcomingLayout
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleButtonGroup
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleOption
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.prepare.PrepareUiState
import com.wiffles.edupage.ui.prepare.PrepareViewModel
import com.wiffles.edupage.ui.prepare.PrepareWidgetCard
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen editor for the Overview page. Every enabled card can be dragged (hold to grab),
 * scaled and removed, and any card that was removed can be added back from the bottom sheet.
 * The preview is the actual widget with live data, not a stand-in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewWidgetEditorScreen(
    onBack: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val layout by viewModel.widgetLayout.collectAsState()
    val timetableState by viewModel.timetableState.collectAsState()
    val gradesState by viewModel.gradesState.collectAsState()
    val messagesState by viewModel.messagesState.collectAsState()
    val mealsState by viewModel.mealsState.collectAsState()
    val eventsState by viewModel.eventsState.collectAsState()
    val homeworkItems by viewModel.homeworkItems.collectAsState()
    val timetableRedesign by viewModel.overviewTimetableRedesign.collectAsState()
    val currentTime by viewModel.currentTime.collectAsState()
    val showSeconds by viewModel.showSeconds.collectAsState()
    val prepareViewModel: PrepareViewModel = hiltViewModel()
    val prepareState by prepareViewModel.uiState.collectAsState()
    val preparedMap by prepareViewModel.preparedMap.collectAsState()
    val prepareSuccess = prepareState as? PrepareUiState.Success
    val prepareTotal = prepareSuccess?.lessons?.size
    val prepareDone = prepareSuccess?.let { s ->
        (preparedMap[s.date.toString()]?.size ?: 0).coerceAtMost(s.lessons.size)
    } ?: 0

    val haptics = rememberAppHaptics()
    var showAddSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Key of the card currently held down, plus how far it has travelled from its slot.
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragCenter by remember { mutableFloatStateOf(0f) }
    var autoScrollJob by remember { mutableStateOf<Job?>(null) }
    var lastSwapAtMs by remember { mutableLongStateOf(0L) }
    val currentLayout by rememberUpdatedState(layout)

    /** Scrolls the list while the dragged card rests near an edge of the viewport. */
    fun startAutoScroll() {
        autoScrollJob?.cancel()
        autoScrollJob = scope.launch {
            while (isActive) {
                val viewport = listState.layoutInfo
                val topEdge = viewport.viewportStartOffset + 140f
                val bottomEdge = viewport.viewportEndOffset - 140f
                val scroll = when {
                    dragCenter < topEdge -> -((topEdge - dragCenter) / 5f).coerceIn(0.5f, 14f)
                    dragCenter > bottomEdge -> ((dragCenter - bottomEdge) / 5f).coerceIn(0.5f, 14f)
                    else -> 0f
                }
                if (scroll != 0f) {
                    // Offset the drag by the scrolled distance so the lifted card stays
                    // under the finger while the list moves beneath it.
                    dragOffset += listState.dispatchRawDelta(scroll)
                }
                delay(16)
            }
        }
    }

    fun stopAutoScroll() {
        autoScrollJob?.cancel()
        autoScrollJob = null
    }

    val unused = remember(layout) {
        OverviewWidget.entries.filter { widget -> layout.none { it.widget == widget } }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptics.virtualKey()
                    showAddSheet = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.widget_editor_add)) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
        floatingActionButtonPosition = FabPosition.End,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.widget_editor_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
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
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            // Extra bottom room so the floating "add" button never covers the last card.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
            // A 2 dp gap keeps the rounded inner corners visible: adjacent cards read as one
            // connected segmented control instead of separate stacked surfaces.
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "hint") {
                EditorHintRow()
            }
            if (layout.isEmpty()) {
                item(key = "empty") {
                    EmptyEditorCard()
                }
            }
            itemsIndexed(
                items = layout,
                key = { _, config -> config.widget.key },
            ) { index, config ->
                val key = config.widget.key
                val isDragging = draggingKey == key
                WidgetEditorCard(
                    config = config,
                    index = index,
                    count = layout.size,
                    dragging = isDragging,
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
                    onUpcomingLayoutChange = if (config.widget == OverviewWidget.UPCOMING) {
                        { option ->
                            haptics.tick()
                            viewModel.setWidgetVariant(config.widget, option.key)
                        }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffset else 0f
                            if (isDragging) {
                                shadowElevation = 14.dp.toPx()
                                scaleX = 1.015f
                                scaleY = 1.015f
                            }
                        },
                    dragModifier = Modifier.pointerInput(key) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptics.confirm()
                                draggingKey = key
                                dragOffset = 0f
                                val info = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == key }
                                dragCenter = info?.let { it.offset + it.size / 2f } ?: 0f
                                startAutoScroll()
                            },
                            onDragEnd = {
                                stopAutoScroll()
                                draggingKey = null
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                stopAutoScroll()
                                draggingKey = null
                                dragOffset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                val from = currentLayout.indexOfFirst { it.widget.key == key }
                                if (from < 0) return@detectDragGesturesAfterLongPress
                                val info = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == key } ?: return@detectDragGesturesAfterLongPress
                                val visualCenter = info.offset + info.size / 2f + dragOffset
                                dragCenter = visualCenter
                                val targetInfo = listState.layoutInfo.visibleItemsInfo
                                    .filter { candidate ->
                                        currentLayout.any { it.widget.key == candidate.key }
                                    }
                                    .minByOrNull { candidate ->
                                        abs(candidate.offset + candidate.size / 2f - visualCenter)
                                    } ?: return@detectDragGesturesAfterLongPress
                                val to = currentLayout.indexOfFirst { it.widget.key == targetInfo.key }
                                if (to < 0 || to == from) return@detectDragGesturesAfterLongPress
                                // Let the list settle between swaps: layout info is a frame
                                // behind the preference flow, and back-to-back moves would
                                // use stale offsets.
                                val now = System.currentTimeMillis()
                                if (now - lastSwapAtMs < 90L) return@detectDragGesturesAfterLongPress
                                lastSwapAtMs = now
                                // Keep the card under the finger: the new natural slot is
                                // offset from the old one, so fold that delta into the drag.
                                dragOffset += info.offset - targetInfo.offset
                                haptics.tick()
                                viewModel.reorderWidgets(from, to)
                            },
                        )
                    },
                    preview = {
                        WidgetLivePreview(
                            config = config,
                            timetableState = timetableState,
                            eventsState = eventsState,
                            gradesState = gradesState,
                            messagesState = messagesState,
                            mealsState = mealsState,
                            homeworkItems = homeworkItems,
                            prepareTotal = prepareTotal,
                            prepareDone = prepareDone,
                            timetableRedesign = timetableRedesign,
                            currentTime = currentTime,
                            showSeconds = showSeconds,
                        )
                    },
                )
            }
        }
    }

    if (showAddSheet) {
        AddWidgetSheet(
            unused = unused,
            onAdd = { widget ->
                haptics.virtualKey()
                viewModel.setWidgetEnabled(widget, true)
            },
            onDismiss = { showAddSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWidgetSheet(
    unused: List<OverviewWidget>,
    onAdd: (OverviewWidget) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PastelIcon(
                    icon = Icons.Rounded.Tune,
                    key = "add-widget-header",
                    containerSize = 44.dp,
                    iconSize = 22.dp,
                    shape = expressiveShapeFor(6),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_editor_add_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.widget_editor_add_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (unused.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.widget_editor_no_unused),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    unused.forEachIndexed { index, widget ->
                        Surface(
                            shape = buttonGroupShape(
                                index = index,
                                count = unused.size,
                                outerRadius = 22.dp,
                                innerRadius = 6.dp,
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAdd(widget) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                PastelIcon(
                                    icon = widgetIcon(widget),
                                    key = "add-${widget.key}",
                                    containerSize = 40.dp,
                                    iconSize = 20.dp,
                                    shape = expressiveShapeFor(index),
                                )
                                Text(
                                    text = widgetLabel(widget),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FilledTonalIconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
            }
        }
    }
}

/** Small instructional row under the title: the only hint the editor needs. */
@Composable
private fun EditorHintRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.widget_editor_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyEditorCard() {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastelIcon(
                icon = Icons.Rounded.Tune,
                key = "empty-editor",
                containerSize = 56.dp,
                iconSize = 28.dp,
                shape = expressiveShapeFor(3),
            )
            Text(
                text = stringResource(R.string.widget_editor_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WidgetEditorCard(
    config: OverviewWidgetConfig,
    index: Int,
    count: Int,
    dragging: Boolean,
    onScaleDown: () -> Unit,
    onScaleUp: () -> Unit,
    onRemove: () -> Unit,
    preview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** Long-press drag detector; lives on the header so the live preview stays tappable. */
    dragModifier: Modifier = Modifier,
    /** Non-null only for widgets with a layout choice, e.g. the Upcoming strip vs grid. */
    onUpcomingLayoutChange: ((UpcomingLayout) -> Unit)? = null,
) {
    val widget = config.widget
    val shape = if (dragging) {
        // While held the card lifts out of the group with a fully rounded silhouette.
        RoundedCornerShape(28.dp)
    } else {
        buttonGroupShape(
            index = index,
            count = count,
            outerRadius = 26.dp,
            innerRadius = 6.dp,
        )
    }
    Surface(
        shape = shape,
        color = if (dragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The whole header is the drag handle: long-press anywhere on the title row
                // (not just the little grip) to lift the card and reorder it.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .then(dragModifier)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        PastelIcon(
                            icon = widgetIcon(widget),
                            key = "editor-${widget.key}",
                            containerSize = 44.dp,
                            iconSize = 22.dp,
                            shape = expressiveShapeFor(widget.ordinal),
                        )
                        PositionBadge(
                            position = index + 1,
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = widgetLabel(widget),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.widget_editor_drag),
                        tint = if (dragging) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(40.dp),
                    colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.widget_editor_remove),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(start = 56.dp, top = 6.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScaleStepper(
                    scale = config.safeScale,
                    onScaleDown = onScaleDown,
                    onScaleUp = onScaleUp,
                )
                if (onUpcomingLayoutChange != null) {
                    ExpressiveToggleButtonGroup(
                        options = listOf(
                            ExpressiveToggleOption(
                                value = UpcomingLayout.STRIP,
                                icon = Icons.Rounded.ViewStream,
                                contentDescription = stringResource(R.string.widget_upcoming_strip),
                                label = stringResource(R.string.widget_upcoming_strip),
                            ),
                            ExpressiveToggleOption(
                                value = UpcomingLayout.GRID,
                                icon = Icons.Rounded.GridView,
                                contentDescription = stringResource(R.string.widget_upcoming_grid),
                                label = stringResource(R.string.widget_upcoming_grid),
                            ),
                        ),
                        selected = config.upcomingLayout,
                        onSelect = onUpcomingLayoutChange,
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 10.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Box(modifier = Modifier.padding(top = 8.dp)) {
                preview()
            }
        }
    }
}

/** Number badge on the widget icon so the stacking order is readable at a glance. */
@Composable
private fun PositionBadge(position: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.size(18.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$position",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Pill-shaped − value + stepper; larger targets than the old bare icon buttons. */
@Composable
private fun ScaleStepper(
    scale: Float,
    onScaleDown: () -> Unit,
    onScaleUp: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onScaleDown,
                enabled = scale > OverviewWidgetConfig.MIN_SCALE,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.widget_editor_scale_down),
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedContent(
                targetState = (scale * 100).roundToInt(),
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) },
                label = "scale-percent",
            ) { percent ->
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(46.dp),
                )
            }
            IconButton(
                onClick = onScaleUp,
                enabled = scale < OverviewWidgetConfig.MAX_SCALE,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.widget_editor_scale_up),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * The actual widget, fed with the overview's live state, so the editor shows exactly what the
 * card will look like after closing it — including its configured scale.
 */
@Composable
private fun WidgetLivePreview(
    config: OverviewWidgetConfig,
    timetableState: TimetableOverviewState,
    eventsState: EventsOverviewState,
    gradesState: GradesOverviewState,
    messagesState: MessagesOverviewState,
    mealsState: MealsOverviewState,
    homeworkItems: List<HomeworkItem>,
    prepareTotal: Int?,
    prepareDone: Int,
    timetableRedesign: Boolean,
    currentTime: LocalTime,
    showSeconds: Boolean,
) {
    val haptics = rememberAppHaptics()
    ScaledOverviewWidget(config.safeScale) {
        when (config.widget) {
            OverviewWidget.PREPARE -> PrepareWidgetCard(
                totalCount = prepareTotal,
                preparedCount = prepareDone,
                onClick = {},
            )
            OverviewWidget.TIMETABLE -> TimetableCard(
                state = timetableState,
                eventsState = eventsState,
                currentTime = currentTime,
                onGoToTimetable = null,
                haptics = haptics,
                showSeconds = showSeconds,
                onRetry = {},
                redesign = timetableRedesign,
            )
            OverviewWidget.GRADES -> GradesCard(
                state = gradesState,
                onGoToGrades = null,
                haptics = haptics,
                onRetry = {},
            )
            OverviewWidget.HOMEWORK -> HomeworkCard(
                items = homeworkItems,
                onHomework = null,
                haptics = haptics,
            )
            OverviewWidget.MESSAGES -> MessagesCard(
                state = messagesState,
                onGoToMessages = null,
                haptics = haptics,
                onRetry = {},
            )
            OverviewWidget.EVENTS -> EventsCard(
                state = eventsState,
                onRetry = {},
                onOpenEvents = null,
                onEventClick = null,
            )
            OverviewWidget.UPCOMING -> UpcomingCard(
                state = eventsState,
                layout = config.upcomingLayout,
                onOpenEvents = null,
                onEventClick = null,
            )
            OverviewWidget.MEALS -> MealsCard(
                state = mealsState,
                onGoToMeals = null,
                haptics = haptics,
                onRetry = {},
            )
            OverviewWidget.QUICK_ACTIONS -> QuickActionsCard(
                onCompose = {},
                onTimetable = {},
                onGrades = {},
                onMeals = {},
                onHomework = {},
                onEvents = {},
                haptics = haptics,
            )
            OverviewWidget.AI_STUDY -> AiStudyCard(
                onQuiz = {},
                onFlashcards = {},
                onChat = {},
            )
        }
    }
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
        OverviewWidget.UPCOMING -> R.string.widget_upcoming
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
    OverviewWidget.UPCOMING -> Icons.Rounded.CalendarMonth
    OverviewWidget.MEALS -> Icons.Rounded.Restaurant
    OverviewWidget.QUICK_ACTIONS -> Icons.Rounded.Bolt
    OverviewWidget.AI_STUDY -> Icons.Rounded.AutoAwesome
}