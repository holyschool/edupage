package com.wiffles.edupage.ui.assignments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.grades.Assignment
import com.edupage.api.model.grades.AssignmentType
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.theme.ExpressiveCardShape
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.ShimmerBox
import com.wiffles.edupage.ui.util.rememberAppHaptics
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignmentsScreen(
    onBack: () -> Unit,
    viewModel: AssignmentsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val historyMonths by viewModel.historyMonths.collectAsState()
    val detailState by viewModel.detailState.collectAsState()
    val haptics = rememberAppHaptics()
    var detailAssignment by remember { mutableStateOf<Assignment?>(null) }
    var viewerAttachment by remember { mutableStateOf<com.edupage.api.model.MessageAttachment?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.assignments_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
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
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); viewModel.refresh() }) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.assignments_refresh),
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
        Column(Modifier.fillMaxSize().padding(paddingValues)) {
            val isRefreshing = (uiState as? AssignmentsUiState.Success)?.isRefreshing == true
            if (isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when (val state = uiState) {
                is AssignmentsUiState.Loading -> AssignmentsSkeleton(Modifier.fillMaxSize())
                is AssignmentsUiState.Error -> ErrorState(
                    message = state.message,
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                )
                is AssignmentsUiState.Success -> {
                    val filtered = filterAssignments(state.assignments, selectedFilter)
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "assignments_overview") {
                            AssignmentOverview(
                                assignments = state.assignments,
                                selected = selectedFilter,
                                onSelect = { haptics.virtualKey(); viewModel.setFilter(it) },
                            )
                        }
                        item(key = "assignments_filters") {
                            FilterSelector(
                                selected = selectedFilter,
                                onSelect = { haptics.virtualKey(); viewModel.setFilter(it) },
                            )
                        }
                        if (filtered.isEmpty()) {
                            item(key = "assignments_empty") {
                                EmptyState(modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
                            }
                        } else {
                            item(key = "assignments_list") {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    filtered.forEachIndexed { index, assignment ->
                                        key(
                                            assignment.id
                                                ?: "${assignment.title}-${assignment.date}-${assignment.type}",
                                        ) {
                                            AssignmentCard(
                                                assignment = assignment,
                                                index = index,
                                                count = filtered.size,
                                                onClick = {
                                                    haptics.virtualKey()
                                                    val superId = assignment.superId
                                                    if (superId != null) {
                                                        detailAssignment = assignment
                                                        viewModel.loadDetail(superId)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (historyMonths < 12) {
                                item(key = "assignments_load_more") {
                                    LoadMoreButton(onClick = { haptics.virtualKey(); viewModel.loadMore() })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detailAssignment?.let { assignment ->
        AssignmentDetailSheet(
            assignment = assignment,
            detailState = detailState,
            onDismiss = {
                detailAssignment = null
                viewModel.resetDetail()
            },
            onOpenAttachment = { viewerAttachment = it },
        )
    }

    viewerAttachment?.let { attachment ->
        com.wiffles.edupage.ui.attachments.AttachmentViewerSheet(
            attachment = attachment,
            onDismiss = { viewerAttachment = null },
        )
    }
}

/** The three headline numbers double as one-tap filters. */
@Composable
private fun AssignmentOverview(
    assignments: List<Assignment>,
    selected: AssignmentFilter,
    onSelect: (AssignmentFilter) -> Unit,
) {
    val pending = assignments.count { !it.isFinished }
    val done = assignments.count { it.isFinished }
    val tests = assignments.count {
        it.type in setOf(
            AssignmentType.TEST, AssignmentType.EXAM, AssignmentType.SMALL_EXAM,
            AssignmentType.BIG_EXAM, AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM,
            AssignmentType.ETEST, AssignmentType.TESTING,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SummaryTile(
            value = pending,
            label = stringResource(R.string.assignments_filter_pending),
            icon = Icons.Rounded.Schedule,
            index = 0,
            selected = selected == AssignmentFilter.PENDING,
            onClick = { onSelect(AssignmentFilter.PENDING) },
            modifier = Modifier.weight(1f),
        )
        SummaryTile(
            value = tests,
            label = stringResource(R.string.assignments_filter_tests),
            icon = Icons.Rounded.Quiz,
            index = 1,
            selected = selected == AssignmentFilter.TESTS,
            onClick = { onSelect(AssignmentFilter.TESTS) },
            modifier = Modifier.weight(1f),
        )
        SummaryTile(
            value = done,
            label = stringResource(R.string.assignments_filter_done),
            icon = Icons.Rounded.CheckCircle,
            index = 2,
            selected = selected == AssignmentFilter.DONE,
            onClick = { onSelect(AssignmentFilter.DONE) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryTile(
    value: Int,
    label: String,
    icon: ImageVector,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = ExpressiveCardShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PastelIcon(
                icon = icon,
                key = label,
                containerSize = 36.dp,
                iconSize = 19.dp,
                shape = expressiveShapeFor(index),
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilterSelector(
    selected: AssignmentFilter,
    onSelect: (AssignmentFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AssignmentFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) AssignmentFilter.ALL else filter) },
                label = {
                    Text(
                        text = filterLabel(filter),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = filterIcon(filter),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun filterLabel(filter: AssignmentFilter): String = when (filter) {
    AssignmentFilter.ALL -> stringResource(R.string.assignments_filter_all)
    AssignmentFilter.PENDING -> stringResource(R.string.assignments_filter_pending)
    AssignmentFilter.DONE -> stringResource(R.string.assignments_filter_done)
    AssignmentFilter.TESTS -> stringResource(R.string.assignments_filter_tests)
}

private fun filterIcon(filter: AssignmentFilter): ImageVector = when (filter) {
    AssignmentFilter.ALL -> Icons.Rounded.Assignment
    AssignmentFilter.PENDING -> Icons.Rounded.Schedule
    AssignmentFilter.DONE -> Icons.Rounded.CheckCircle
    AssignmentFilter.TESTS -> Icons.Rounded.Quiz
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignmentDetailSheet(
    assignment: Assignment,
    detailState: AssignmentDetailState,
    onDismiss: () -> Unit,
    onOpenAttachment: (com.edupage.api.model.MessageAttachment) -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                PastelIcon(
                    icon = typeIcon(assignment.type),
                    key = "detail-${assignment.subjectName}-${assignment.type}",
                    containerSize = 52.dp,
                    iconSize = 26.dp,
                    shape = expressiveShapeFor(typeShapeIndex(assignment.type)),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = assignment.title?.ifBlank { "-" } ?: "-",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    assignment.subjectName?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            val meta = buildList {
                assignment.date?.let { add(it.format(dateFmt)) }
                add(typeLabel(assignment.type))
            }.joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            assignment.details?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = ExpressiveCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.assignments_attachments),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            when (detailState) {
                is AssignmentDetailState.Idle,
                is AssignmentDetailState.Loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.assignments_attachments_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is AssignmentDetailState.Error -> Text(
                    text = detailState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                is AssignmentDetailState.Ready -> {
                    if (detailState.attachments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.assignments_no_attachments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
                            detailState.attachments.forEach { attachment ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceBright,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenAttachment(attachment) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.AttachFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = attachment.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.messages_attachment_open),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun filterAssignments(list: List<Assignment>, filter: AssignmentFilter): List<Assignment> {
    val sorted = list.sortedByDescending { it.date }
    return when (filter) {
        AssignmentFilter.ALL -> sorted
        AssignmentFilter.PENDING -> sorted.filter { !it.isFinished }
        AssignmentFilter.DONE -> sorted.filter { it.isFinished }
        AssignmentFilter.TESTS -> sorted.filter {
            it.type in setOf(
                AssignmentType.TEST, AssignmentType.EXAM, AssignmentType.SMALL_EXAM,
                AssignmentType.BIG_EXAM, AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM,
                AssignmentType.ETEST, AssignmentType.TESTING,
            )
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: Assignment,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val accent = typeColor(assignment.type)
    val overdue = !assignment.isFinished &&
        assignment.date?.toLocalDate()?.isBefore(LocalDate.now()) == true
    val clickable = assignment.superId != null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = buttonGroupShape(index = index, count = count, outerRadius = 26.dp, innerRadius = 12.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(buttonGroupShape(index = index, count = count, outerRadius = 26.dp, innerRadius = 12.dp))
                .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            PastelIcon(
                icon = typeIcon(assignment.type),
                key = "${assignment.subjectName}-${assignment.type}",
                containerSize = 46.dp,
                iconSize = 23.dp,
                shape = expressiveShapeFor(typeShapeIndex(assignment.type)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = assignment.title?.ifBlank { "-" } ?: "-",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                assignment.subjectName?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        text = assignment.date?.format(dateFmt) ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = typeLabel(assignment.type),
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                    )
                    if (overdue) {
                        Text(
                            text = stringResource(R.string.assignments_overdue),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                assignment.details?.takeIf { it.isNotBlank() }?.let { details ->
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            if (assignment.isFinished) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.assignments_finished),
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else if (clickable) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

private val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())

@Composable
private fun typeColor(type: AssignmentType): androidx.compose.ui.graphics.Color = when (type) {
    AssignmentType.TEST, AssignmentType.ETEST, AssignmentType.TESTING ->
        MaterialTheme.colorScheme.error
    AssignmentType.HOMEWORK, AssignmentType.ETEST_HOMEWORK ->
        MaterialTheme.colorScheme.primary
    AssignmentType.EXAM, AssignmentType.BIG_EXAM, AssignmentType.SMALL_EXAM,
    AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM ->
        MaterialTheme.colorScheme.tertiary
    AssignmentType.PROJECT, AssignmentType.PROJECT_EXAM ->
        MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Stable silhouette per type so the same kind of work always shares a shape. */
private fun typeShapeIndex(type: AssignmentType): Int = when (type) {
    AssignmentType.TEST, AssignmentType.ETEST, AssignmentType.TESTING -> 5
    AssignmentType.HOMEWORK, AssignmentType.ETEST_HOMEWORK -> 3
    AssignmentType.EXAM, AssignmentType.BIG_EXAM, AssignmentType.SMALL_EXAM,
    AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM -> 7
    AssignmentType.PROJECT, AssignmentType.PROJECT_EXAM -> 10
    else -> 6
}

private fun typeIcon(type: AssignmentType): ImageVector = when (type) {
    AssignmentType.TEST, AssignmentType.ETEST, AssignmentType.TESTING,
    AssignmentType.EXAM, AssignmentType.BIG_EXAM, AssignmentType.SMALL_EXAM,
    AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM -> Icons.Rounded.Quiz
    else -> Icons.Rounded.Assignment
}

@Composable
private fun typeLabel(type: AssignmentType): String = when (type) {
    AssignmentType.TEST, AssignmentType.ETEST, AssignmentType.TESTING -> stringResource(R.string.assignment_type_test)
    AssignmentType.HOMEWORK, AssignmentType.ETEST_HOMEWORK -> stringResource(R.string.assignment_type_homework)
    AssignmentType.EXAM, AssignmentType.BIG_EXAM, AssignmentType.SMALL_EXAM,
    AssignmentType.ORAL_EXAM, AssignmentType.REPORT_EXAM -> stringResource(R.string.assignment_type_exam)
    AssignmentType.PROJECT, AssignmentType.PROJECT_EXAM -> stringResource(R.string.assignment_type_project)
    AssignmentType.LESSON -> stringResource(R.string.assignment_type_lesson)
    AssignmentType.CURRICULUM -> stringResource(R.string.assignment_type_curriculum)
    else -> stringResource(R.string.assignment_type_other)
}

@Composable
private fun LoadMoreButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Text(
            text = stringResource(R.string.assignments_load_more),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.weight(1f))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PastelIcon(
            icon = Icons.Rounded.Assignment,
            key = "assignments-empty",
            containerSize = 96.dp,
            iconSize = 44.dp,
            shape = expressiveShapeFor(3),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.assignments_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberAppHaptics()
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            PastelIcon(
                icon = Icons.Rounded.Warning,
                key = "assignments-error",
                containerSize = 88.dp,
                iconSize = 40.dp,
                shape = expressiveShapeFor(11),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { haptics.virtualKey(); onRetry() },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(
                    text = stringResource(R.string.assignments_retry),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun AssignmentsSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = ExpressiveCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShimmerBox(Modifier.size(36.dp), height = 36.dp, cornerRadius = 14.dp)
                        ShimmerBox(Modifier.fillMaxWidth(0.5f), height = 20.dp)
                        ShimmerBox(Modifier.fillMaxWidth(0.8f), height = 11.dp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                ShimmerBox(
                    Modifier.width(84.dp),
                    height = 32.dp,
                    cornerRadius = 16.dp,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(6) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ShimmerBox(Modifier.size(46.dp), height = 46.dp, cornerRadius = 18.dp)
                        Spacer(Modifier.width(13.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShimmerBox(Modifier.fillMaxWidth(0.7f), height = 16.dp)
                            ShimmerBox(Modifier.fillMaxWidth(0.4f), height = 11.dp)
                        }
                    }
                }
            }
        }
    }
}