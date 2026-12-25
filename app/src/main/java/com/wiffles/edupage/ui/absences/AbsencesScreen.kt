package com.wiffles.edupage.ui.absences

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.Absence
import com.edupage.api.model.AbsenceNote
import com.edupage.api.model.AbsenceStatus
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleButtonGroup
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleOption
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.cards.pastelPair
import com.wiffles.edupage.ui.core.containers.SectionLabel
import com.wiffles.edupage.ui.theme.ExpressiveCardShape
import com.wiffles.edupage.ui.theme.expressiveMessageShapeFor
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.ShimmerBox
import com.wiffles.edupage.ui.util.rememberAppHaptics
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val absenceDateFmt =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
private val absenceMonthFmt =
    DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())

/**
 * Attendance ("Absences") as its own experimental screen. The hero summarises the total,
 * excused and unexcused lessons; the months below form one connected group of expressive rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbsencesScreen(
    onBack: () -> Unit,
    viewModel: AbsencesViewModel = hiltViewModel(),
) {
    val state by viewModel.absences.collectAsState()
    val haptics = rememberAppHaptics()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.academics_tab_absences),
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
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); viewModel.refresh() }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.academics_refresh),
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
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = state) {
                is AbsencesUiState.Loading -> AbsenceSkeleton()
                is AbsencesUiState.Error -> AbsenceError(current.message, viewModel::refresh)
                is AbsencesUiState.Success -> AbsenceSuccessContent(current)
            }
        }
    }
}

private enum class AbsenceTab { DAYS, NOTES }

@Composable
private fun AbsenceSuccessContent(state: AbsencesUiState.Success) {
    var tab by rememberSaveable { mutableStateOf(AbsenceTab.DAYS) }

    Column(Modifier.fillMaxSize()) {
        if (state.isRefreshing) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            ExpressiveToggleButtonGroup(
                options = listOf(
                    ExpressiveToggleOption(
                        value = AbsenceTab.DAYS,
                        icon = Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.absence_tab_days),
                        label = stringResource(R.string.absence_tab_days),
                    ),
                    ExpressiveToggleOption(
                        value = AbsenceTab.NOTES,
                        icon = Icons.Rounded.StickyNote2,
                        contentDescription = stringResource(R.string.absence_tab_notes),
                        label = stringResource(R.string.absence_tab_notes),
                    ),
                ),
                selected = tab,
                onSelect = { tab = it },
            )
        }
        when (tab) {
            AbsenceTab.DAYS -> AbsenceContent(state)
            AbsenceTab.NOTES -> AbsenceNotesContent(state)
        }
    }
}

@Composable
private fun AbsenceContent(state: AbsencesUiState.Success) {
    val absences = state.absences
    val total = absences.sumOf { it.absentLessons }
    val excused = absences.sumOf { it.excusedLessons }
    val unexcused = absences.sumOf { it.unexcusedLessons }

    Column(Modifier.fillMaxSize()) {
        if (absences.isEmpty()) {
            AbsenceEmpty()
            return@Column
        }

        val grouped = absences
            .sortedByDescending { it.date }
            .groupBy { it.date?.let { date -> YearMonth.from(date) } }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "absence-summary") {
                AbsenceHero(total = total, excused = excused, unexcused = unexcused)
            }
            grouped.forEach { (month, entries) ->
                item(key = "absence-month-${month ?: "unknown"}") {
                    SectionLabel(
                        text = month?.format(absenceMonthFmt)
                            ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                            ?: "—",
                        startPadding = 4.dp,
                        topPadding = 2.dp,
                    )
                }
                item(key = "absence-rows-${month ?: "unknown"}") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        entries.forEachIndexed { index, absence ->
                            AbsenceRow(
                                absence = absence,
                                shape = buttonGroupShape(
                                    index = index,
                                    count = entries.size,
                                    outerRadius = 24.dp,
                                    innerRadius = 9.dp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbsenceHero(total: Int, excused: Int, unexcused: Int) {
    val haptics = rememberAppHaptics()
    val (pastel, vibrant) = pastelPair("absences", isSystemInDarkTheme())
    Surface(
        shape = ExpressiveCardShape,
        color = pastel,
        contentColor = vibrant,
        modifier = Modifier.fillMaxWidth(),
        onClick = { haptics.virtualKey() },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.absence_total),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPill(
                    label = stringResource(R.string.absence_excused_label),
                    value = excused,
                    color = Color(0xFF1B7F4B),
                )
                HeroPill(
                    label = stringResource(R.string.absence_unexcused_label),
                    value = unexcused,
                    color = Color(0xFFB3261E),
                )
            }
        }
    }
}

@Composable
private fun HeroPill(label: String, value: Int, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AbsenceRow(absence: Absence, shape: androidx.compose.ui.graphics.Shape) {
    val excused = absence.status == AbsenceStatus.EXCUSED
    val statusColor = if (excused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastelIcon(
                icon = if (excused) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                key = if (excused) "excused" else "unexcused",
                containerSize = 44.dp,
                iconSize = 22.dp,
                shape = expressiveMessageShapeFor(absence.timelineId),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (excused) {
                            stringResource(R.string.absence_excused)
                        } else {
                            stringResource(R.string.absence_unexcused)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.weight(1f),
                    )
                    absence.date?.let { date ->
                        Text(
                            text = date.format(absenceDateFmt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (absence.absentLessons > 0) {
                    Text(
                        text = stringResource(
                            R.string.absence_day_summary,
                            absence.absentLessons,
                            absence.excusedLessons,
                            absence.unexcusedLessons,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                (absence.text ?: absence.excuseReason)?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsenceNotesContent(state: AbsencesUiState.Success) {
    val notes = state.notes
    if (notes.isEmpty()) {
        AbsenceNotesEmpty()
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "absence-note-rows") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                notes.forEachIndexed { index, note ->
                    AbsenceNoteRow(
                        note = note,
                        shape = buttonGroupShape(
                            index = index,
                            count = notes.size,
                            outerRadius = 24.dp,
                            innerRadius = 9.dp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsenceNoteRow(note: AbsenceNote, shape: androidx.compose.ui.graphics.Shape) {
    val excused = note.isExcused
    val statusColor = if (excused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastelIcon(
                icon = if (excused) Icons.Rounded.CheckCircle else Icons.Rounded.StickyNote2,
                key = if (excused) "note-excused" else "note-unexcused",
                containerSize = 44.dp,
                iconSize = 22.dp,
                shape = expressiveMessageShapeFor(note.noteId),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (excused) {
                            stringResource(R.string.absence_excused)
                        } else {
                            stringResource(R.string.absence_unexcused)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.weight(1f),
                    )
                    note.date?.let { date ->
                        Text(
                            text = date.format(absenceDateFmt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                note.reason?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                note.text
                    ?.takeIf { it.isNotBlank() && it != note.reason }
                    ?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                note.authorName?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsenceNotesEmpty() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Surface(
                shape = expressiveShapeFor(7),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    Icons.Rounded.StickyNote2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(18.dp).size(40.dp),
                )
            }
            Text(
                text = stringResource(R.string.absence_notes_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AbsenceEmpty() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Surface(
                shape = expressiveShapeFor(3),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(18.dp).size(40.dp),
                )
            }
            Text(
                text = stringResource(R.string.absences_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AbsenceSkeleton() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(120.dp), height = 120.dp, cornerRadius = 28.dp)
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(64.dp), height = 64.dp, cornerRadius = 20.dp)
        }
    }
}

@Composable
private fun AbsenceError(message: String, onRetry: () -> Unit) {
    val haptics = rememberAppHaptics()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = { haptics.virtualKey(); onRetry() },
                shape = RoundedCornerShape(22.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.academics_retry))
            }
        }
    }
}