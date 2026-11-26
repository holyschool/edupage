package com.wiffles.edupage.ui.events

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edupage.api.model.EduEvent
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.overview.EventRow
import com.wiffles.edupage.ui.overview.EventsOverviewState
import com.wiffles.edupage.ui.overview.EventsSectionHeader
import com.wiffles.edupage.ui.overview.eventAccent
import com.wiffles.edupage.ui.overview.eventDetailLine
import com.wiffles.edupage.ui.overview.eventIcon
import com.wiffles.edupage.ui.overview.eventWhenLabel
import com.wiffles.edupage.ui.util.rememberAppHaptics

/**
 * Full-screen list of school events ("akcie"), reachable from the Overview quick actions and
 * the Events card. Upcoming events first, then the ones that already happened.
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
                val upcomingIds = remember(state) { state.upcoming.mapTo(mutableSetOf()) { it.id } }
                val earlier = remember(state) {
                    state.all
                        .filter { it.id !in upcomingIds }
                        .sortedWith(compareByDescending<EduEvent> { it.date }.thenBy { it.name })
                }
                if (state.upcoming.isEmpty() && earlier.isEmpty()) {
                    EventsMessageState(
                        paddingValues = paddingValues,
                        message = stringResource(R.string.events_empty),
                        onRetry = onRetry,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.upcoming.isNotEmpty()) {
                            item(key = "upcoming_header") {
                                EventsSectionHeader(
                                    title = stringResource(R.string.events_upcoming),
                                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                                )
                            }
                            items(state.upcoming, key = { "up_${it.id}" }) { event ->
                                EventCard(event) { selectedEvent = event }
                            }
                        }
                        if (earlier.isNotEmpty()) {
                            item(key = "earlier_header") {
                                EventsSectionHeader(
                                    title = stringResource(R.string.events_earlier),
                                    modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
                                )
                            }
                            items(earlier, key = { "past_${it.id}" }) { event ->
                                EventCard(event) { selectedEvent = event }
                            }
                        }
                        if (state.upcoming.isEmpty()) {
                            item(key = "no_upcoming") {
                                Text(
                                    text = stringResource(R.string.events_no_upcoming),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedEvent?.let { event ->
        EventDetailSheet(event = event, onDismiss = { selectedEvent = null })
    }
}

@Composable
private fun EventCard(event: EduEvent, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            EventRow(event = event, onClick = onClick)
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
private fun EventDetailSheet(event: EduEvent, onDismiss: () -> Unit) {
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
                    shape = RoundedCornerShape(16.dp),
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
                        text = stringResource(R.string.messages_detail_close),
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