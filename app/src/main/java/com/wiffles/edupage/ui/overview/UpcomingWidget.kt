package com.wiffles.edupage.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val upcomingWeekdayFmt = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

/** How many empty calendar columns to keep before the last known item. */
private const val UPCOMING_MIN_DAYS = 20L

/** Upper bound for the strip, so a single distant event cannot create a huge row. */
private const val UPCOMING_MAX_DAYS = 45L

private const val UPCOMING_CHIPS_PER_DAY = 3

/**
 * Calendar-style "Upcoming" panel: one column per day with the weekday above the date, and
 * coloured chips for the tests, exams and school events happening that day. EduPage keeps exams
 * out of its regular event list, so [EventsOverviewState.Success.calendarItems] merges both.
 */
@Composable
internal fun UpcomingCard(
    state: EventsOverviewState,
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
                is EventsOverviewState.Loading -> UpcomingSkeleton()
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
                        UpcomingCalendarStrip(
                            items = items,
                            onEventClick = onEventClick,
                        )
                    }
                }
            }
        }
    }
}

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
private fun UpcomingSkeleton() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
}