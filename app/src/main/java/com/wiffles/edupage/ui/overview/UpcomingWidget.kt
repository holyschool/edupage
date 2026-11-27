package com.wiffles.edupage.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edupage.api.model.EduEvent
import com.edupage.api.model.EduEventKind
import com.wiffles.edupage.R
import com.wiffles.edupage.data.UpcomingLayout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val upcomingWeekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val upcomingDayFmt = DateTimeFormatter.ofPattern("EEEE d MMM", Locale.getDefault())

/** How many empty calendar columns to keep before the last known item. */
private const val UPCOMING_MIN_DAYS = 20L

/** Upper bound for the strip, so a single distant event cannot create a huge row. */
private const val UPCOMING_MAX_DAYS = 45L

private const val UPCOMING_CHIPS_PER_DAY = 3

/** Days shown by the fixed grid layout: the current calendar week plus the next one. */
private const val UPCOMING_GRID_DAYS = 14

/** Agenda rows rendered for the selected day before collapsing into "+N more". */
private const val UPCOMING_GRID_AGENDA = 4

/**
 * Calendar-style "Upcoming" panel. [layout] switches between the horizontally scrolled strip
 * and a fixed two-week grid; both merge tests/exams with school events, because EduPage keeps
 * exams out of its regular event list.
 */
@Composable
internal fun UpcomingCard(
    state: EventsOverviewState,
    layout: UpcomingLayout = UpcomingLayout.STRIP,
    onOpenEvents: (() -> Unit)? = null,
    onEventClick: ((EduEvent) -> Unit)? = null,
) {
    OverviewCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    CardSectionHeader(
                        title = stringResource(R.string.overview_upcoming_title),
                        icon = Icons.Rounded.CalendarMonth,
                    )
                }
                if (onOpenEvents != null) {
                    TextButton(onClick = onOpenEvents) {
                        Text(stringResource(R.string.overview_see_all))
                    }
                }
            }

            when (state) {
                is EventsOverviewState.Loading -> UpcomingSkeleton(layout)
                is EventsOverviewState.Unavailable -> {
                    ErrorMessageBanner(text = stringResource(R.string.overview_error_events))
                }
                is EventsOverviewState.OfflineNoCache -> {
                    ErrorMessageBanner(text = stringResource(R.string.offline_no_cache_short))
                }
                is EventsOverviewState.Success -> {
                    val items = state.calendarItems
                    if (items.isEmpty()) {
                        Text(
                            text = stringResource(R.string.overview_upcoming_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        when (layout) {
                            UpcomingLayout.STRIP -> UpcomingCalendarStrip(
                                items = items,
                                onEventClick = onEventClick,
                            )
                            UpcomingLayout.GRID -> UpcomingTwoWeekGrid(
                                items = items,
                                onEventClick = onEventClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- scrollable strip

@Composable
private fun UpcomingCalendarStrip(
    items: List<EduEvent>,
    onEventClick: ((EduEvent) -> Unit)?,
) {
    val today = LocalDate.now()
    val lastItemDate = items.maxOf { it.endDate ?: it.date }
    val span = (lastItemDate.toEpochDay() - today.toEpochDay())
        .coerceAtLeast(UPCOMING_MIN_DAYS)
        .coerceAtMost(UPCOMING_MAX_DAYS)
    val days = remember(today, span) {
        (0..span).map { today.plusDays(it) }
    }
    val hidden = items.count { it.date.toEpochDay() - today.toEpochDay() > span }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 2.dp),
    ) {
        items(days, key = { it.toEpochDay() }) { day ->
            UpcomingDayColumn(
                date = day,
                events = items.filter { it.covers(day) },
                isToday = day == today,
                onEventClick = onEventClick,
            )
        }
    }

    if (hidden > 0) {
        Text(
            text = stringResource(R.string.overview_events_more, hidden),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpcomingDayColumn(
    date: LocalDate,
    events: List<EduEvent>,
    isToday: Boolean,
    onEventClick: ((EduEvent) -> Unit)?,
) {
    val container = if (isToday) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (isToday) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.width(112.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 8.dp,
                bottomEnd = 8.dp,
            ),
            color = container,
            contentColor = content,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = if (isToday) {
                        stringResource(R.string.event_today)
                    } else {
                        date.format(upcomingWeekdayFmt).uppercase(Locale.getDefault())
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (events.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            events.take(UPCOMING_CHIPS_PER_DAY).forEach { event ->
                UpcomingEventChip(
                    event = event,
                    onClick = onEventClick?.let { click -> { click(event) } },
                )
            }
            val extra = events.size - UPCOMING_CHIPS_PER_DAY
            if (extra > 0) {
                Text(
                    text = "+$extra",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun UpcomingEventChip(event: EduEvent, onClick: (() -> Unit)?) {
    val accent = upcomingAccent(event)
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = accent.copy(alpha = 0.16f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = upcomingIcon(event.kind),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = event.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ---------------------------------------------------------------- fixed two-week grid

/**
 * A non-scrolling two-week calendar: the current week plus the next one, Monday first.
 * Days with tests or events carry coloured dots; tapping a day reveals its agenda underneath.
 */
@Composable
private fun UpcomingTwoWeekGrid(
    items: List<EduEvent>,
    onEventClick: ((EduEvent) -> Unit)?,
) {
    val today = LocalDate.now()
    val weekStart = remember(today) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val days = remember(weekStart) {
        (0 until UPCOMING_GRID_DAYS).map { weekStart.plusDays(it.toLong()) }
    }
    val firstInteresting = remember(items, today, days) {
        days.firstOrNull { day ->
            !day.isBefore(today) && items.any { it.covers(day) }
        } ?: today
    }
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = selectedEpoch?.let(LocalDate::ofEpochDay) ?: firstInteresting
    val byDay = remember(items) {
        days.associateWith { day -> items.filter { it.covers(day) } }
    }

    // Weekday initials, taken from the first row so they follow the device locale.
    Row(modifier = Modifier.fillMaxWidth()) {
        days.take(7).forEach { day ->
            Text(
                text = day.format(upcomingWeekdayFmt).uppercase(Locale.getDefault()).take(3),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }

    days.chunked(7).forEach { week ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            week.forEach { day ->
                val dayItems = byDay[day].orEmpty()
                UpcomingDayCell(
                    date = day,
                    events = dayItems,
                    isToday = day == today,
                    isSelected = day == selected,
                    isPast = day.isBefore(today),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedEpoch = day.toEpochDay()
                    },
                )
            }
        }
    }

    Text(
        text = selected.format(upcomingDayFmt),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 2.dp),
    )

    val dayItems = byDay[selected].orEmpty()
    if (dayItems.isEmpty()) {
        Text(
            text = stringResource(R.string.upcoming_day_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            dayItems.take(UPCOMING_GRID_AGENDA).forEach { event ->
                UpcomingAgendaRow(
                    event = event,
                    onClick = onEventClick?.let { click -> { click(event) } },
                )
            }
            val extra = dayItems.size - UPCOMING_GRID_AGENDA
            if (extra > 0) {
                Text(
                    text = stringResource(R.string.overview_events_more, extra),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun UpcomingDayCell(
    date: LocalDate,
    events: List<EduEvent>,
    isToday: Boolean,
    isSelected: Boolean,
    isPast: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val container = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> Color.Transparent
    }
    val content = when {
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = if (isToday && !isSelected) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .then(border)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            color = content,
        )
        if (events.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                events.take(3).forEach { event ->
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (event.kind == EduEventKind.EXAM) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    eventAccent(event.kind)
                                }
                            ),
                    )
                }
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun UpcomingAgendaRow(event: EduEvent, onClick: (() -> Unit)?) {
    val accent = upcomingAccent(event)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = upcomingIcon(event.kind),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = event.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val time = eventTimeLabel(event)
        if (time.isNotBlank()) {
            Text(
                text = time,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Short "when" for the agenda row: a clock time or the lesson range, else nothing. */
@Composable
private fun eventTimeLabel(event: EduEvent): String {
    val period = event.period
    val periods = event.periods
    return when {
        !event.startTime.isNullOrBlank() && !event.endTime.isNullOrBlank() ->
            "${event.startTime}–${event.endTime}"
        !event.startTime.isNullOrBlank() -> event.startTime.orEmpty()
        period != null && periods != null && periods > 1 ->
            stringResource(R.string.event_period_range, period, period + periods - 1)
        period != null -> stringResource(R.string.event_period_single, period)
        event.allDay -> stringResource(R.string.event_all_day)
        else -> ""
    }
}

// ---------------------------------------------------------------- shared bits

@Composable
private fun upcomingAccent(event: EduEvent): Color = when (event.kind) {
    EduEventKind.EXAM -> MaterialTheme.colorScheme.error
    else -> eventAccent(event.kind)
}

/** Tests get a quiz glyph instead of the generic calendar used for ordinary events. */
private fun upcomingIcon(kind: EduEventKind): ImageVector = when (kind) {
    EduEventKind.EXAM -> Icons.Rounded.Quiz
    else -> eventIcon(kind)
}

@Composable
private fun UpcomingSkeleton(layout: UpcomingLayout) {
    when (layout) {
        UpcomingLayout.STRIP -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                Column(
                    modifier = Modifier.width(112.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(20.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                }
            }
        }

        UpcomingLayout.GRID -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(7) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.92f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                }
            }
        }
    }
}