package com.wiffles.edupage.ui.events

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edupage.api.model.EduEvent
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.overview.EventsOverviewState
import com.wiffles.edupage.ui.overview.eventAccent
import com.wiffles.edupage.ui.overview.eventDetailLine
import com.wiffles.edupage.ui.overview.eventIcon
import com.wiffles.edupage.ui.overview.eventWhenLabel
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val groupWeekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val groupDayFmt = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())
private val groupDateFmt = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())

private enum class EventsFilter { UPCOMING, EARLIER }

/**
 * Full-screen agenda of school events ("akcie"), reachable from the Overview quick actions and
 * the Events card. A hero card surfaces the next event, a segmented control switches between
 * upcoming and past events, and each day gets its own date tile with a connected list of rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    state: EventsOverviewState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    initialEvent: EduEvent? = null,
    onInitialEventConsumed: () -> Unit = {},
) {
    val haptics = rememberAppHaptics()
    var selectedEvent by remember { mutableStateOf<EduEvent?>(null) }

    LaunchedEffect(initialEvent?.id) {
        if (initialEvent != null) {
            selectedEvent = initialEvent
            onInitialEventConsumed()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.events_title),
                        style = MaterialTheme.typography.titleLarge,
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
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); onRetry() }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.overview_refresh),
                        )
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
        when (state) {
            is EventsOverviewState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                }
            }

            is EventsOverviewState.Unavailable,
            is EventsOverviewState.OfflineNoCache -> {
                EventsMessageState(
                    paddingValues = paddingValues,
                    message = stringResource(
                        if (state is EventsOverviewState.Unavailable) {
                            R.string.overview_error_events
                        } else {
                            R.string.offline_no_cache_short
                        }
                    ),
                    onRetry = onRetry,
                )
            }

            is EventsOverviewState.Success -> {
                EventsAgenda(
                    state = state,
                    paddingValues = paddingValues,
                    onRetry = onRetry,
                    onEventClick = { selectedEvent = it },
                )
            }
        }
    }

    selectedEvent?.let { event ->
        EventDetailSheet(event = event, onDismiss = { selectedEvent = null })
    }
}

@Composable
private fun EventsAgenda(
    state: EventsOverviewState.Success,
    paddingValues: PaddingValues,
    onRetry: () -> Unit,
    onEventClick: (EduEvent) -> Unit,
) {
    val upcoming = state.upcoming
    val upcomingIds = remember(state) { upcoming.mapTo(mutableSetOf()) { it.id } }
    val earlier = remember(state) {
        state.all
            .filter { it.id !in upcomingIds }
            .sortedWith(compareByDescending<EduEvent> { it.date }.thenBy { it.name })
    }
    var filterName by rememberSaveable { mutableStateOf(EventsFilter.UPCOMING.name) }
    val filter = runCatching { EventsFilter.valueOf(filterName) }.getOrDefault(EventsFilter.UPCOMING)
    val next = upcoming.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "hero") {
            EventsHero(next = next, onClick = { next?.let(onEventClick) })
        }
        item(key = "filters") {
            EventsFilterRow(
                filter = filter,
                upcomingCount = upcoming.size,
                earlierCount = earlier.size,
                onSelect = { filterName = it.name },
            )
        }

        val groups = when (filter) {
            EventsFilter.UPCOMING -> upcoming.groupBy { it.date }.toSortedMap()
            EventsFilter.EARLIER -> earlier.groupBy { it.date }
                .toSortedMap(compareByDescending { it })
        }

        if (groups.isEmpty()) {
            item(key = "empty_${filter.name}") {
                EventEmptyCard(
                    text = stringResource(
                        when (filter) {
                            EventsFilter.UPCOMING -> R.string.events_no_upcoming
                            EventsFilter.EARLIER -> R.string.events_no_earlier
                        }
                    )
                )
            }
        } else {
            groups.forEach { (date, events) ->
                item(key = "date_${filter.name}_$date") {
                    DateGroupHeader(date = date)
                }
                item(key = "events_${filter.name}_$date") {
                    EventGroupList(events = events, onEventClick = onEventClick)
                }
            }
        }

        if (state.all.isEmpty()) {
            item(key = "retry") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.overview_retry),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventsHero(next: EduEvent?, onClick: () -> Unit) {
    val accent = next?.let { eventAccent(it.kind) } ?: MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (next != null) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (next != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (next != null) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = stringResource(R.string.events_next_up),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (next != null) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (next == null) {
                Text(
                    text = stringResource(R.string.events_no_upcoming),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = next.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (next.cancelled) TextDecoration.LineThrough else null,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = eventWhenLabel(next),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                val detail = eventDetailLine(next)
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EventsFilterRow(
    filter: EventsFilter,
    upcomingCount: Int,
    earlierCount: Int,
    onSelect: (EventsFilter) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val options = listOf(
        EventsFilter.UPCOMING to stringResource(R.string.events_upcoming),
        EventsFilter.EARLIER to stringResource(R.string.events_earlier),
    )
    val counts = mapOf(EventsFilter.UPCOMING to upcomingCount, EventsFilter.EARLIER to earlierCount)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (option, label) ->
            SegmentedButton(
                selected = filter == option,
                onClick = {
                    if (filter != option) haptics.tick()
                    onSelect(option)
                },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = options.size,
                ),
                colors = SegmentedButtonDefaults.colors(
                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceBright,
                ),
                label = {
                    Text(
                        text = if (counts[option] == 0) label else "$label (${counts[option]})",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun DateGroupHeader(date: LocalDate) {
    val today = LocalDate.now()
    val primary = when (date) {
        today -> stringResource(R.string.event_today)
        today.plusDays(1) -> stringResource(R.string.event_tomorrow)
        else -> date.format(groupDayFmt).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DateBadge(date = date, isToday = date == today)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = date.format(groupDateFmt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DateBadge(date: LocalDate, isToday: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isToday) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isToday) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.size(width = 48.dp, height = 52.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = date.format(groupWeekdayFmt).uppercase(Locale.getDefault()).take(3),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun EventGroupList(events: List<EduEvent>, onEventClick: (EduEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        events.forEachIndexed { index, event ->
            EventGroupRow(
                event = event,
                shape = buttonGroupShape(
                    index = index,
                    count = events.size,
                    outerRadius = 22.dp,
                    innerRadius = 8.dp,
                ),
                onClick = { onEventClick(event) },
            )
        }
    }
}

@Composable
private fun EventGroupRow(
    event: EduEvent,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    val accent = eventAccent(event.kind)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = expressiveShapeFor(event.kind.ordinal),
                color = accent.copy(alpha = 0.15f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = eventIcon(event.kind),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = accent,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    event.typeName?.takeIf { it.isNotBlank() }?.let { type ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.14f),
                            contentColor = accent,
                        ) {
                            Text(
                                text = type,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = eventWhenLabel(event),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val detail = eventDetailLine(event)
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (event.cancelsTimetable) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventBusy,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = accent,
                        )
                        Text(
                            text = stringResource(R.string.event_cancels_lessons),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EventEmptyCard(text: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EventBusy,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EventsMessageState(
    paddingValues: PaddingValues,
    message: String,
    onRetry: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Event,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                onClick = {
                    haptics.virtualKey()
                    onRetry()
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.overview_retry),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventDetailSheet(event: EduEvent, onDismiss: () -> Unit) {
    val accent = eventAccent(event.kind)
    val detail = eventDetailLine(event)

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = expressiveShapeFor(event.kind.ordinal),
                    color = accent.copy(alpha = 0.15f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = eventIcon(event.kind),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = eventWhenLabel(event),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            event.typeName?.takeIf { it.isNotBlank() }?.let { type ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.12f),
                    contentColor = accent,
                ) {
                    Text(
                        text = type,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (event.cancelled) {
                DetailWarning(
                    text = stringResource(R.string.event_detail_cancelled),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (event.cancelsTimetable) {
                DetailWarning(
                    text = stringResource(R.string.event_cancels_lessons),
                    color = accent,
                )
            }

            if (!event.details.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                ) {
                    Text(
                        text = event.details.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (detail.isNotBlank()) {
                DetailSection(
                    title = stringResource(R.string.event_detail_people_places),
                    value = detail,
                )
            }
            if (event.subjectName?.isNotBlank() == true) {
                DetailSection(
                    title = stringResource(R.string.event_detail_subject),
                    value = event.subjectName.orEmpty(),
                )
            }
            if (event.classNames.isNotEmpty()) {
                DetailSection(
                    title = stringResource(R.string.event_detail_classes),
                    value = event.classNames.joinToString(", "),
                )
            }
            if (event.teacherNames.isNotEmpty()) {
                DetailSection(
                    title = stringResource(R.string.event_detail_teachers),
                    value = event.teacherNames.joinToString(", "),
                )
            }
            if (event.roomNames.isNotEmpty()) {
                DetailSection(
                    title = stringResource(R.string.event_detail_rooms),
                    value = event.roomNames.joinToString(", "),
                )
            }
            if (event.groups.isNotEmpty()) {
                DetailSection(
                    title = stringResource(R.string.event_detail_groups),
                    value = event.groups.joinToString(", "),
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailWarning(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.12f),
        contentColor = color,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun DetailSection(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}