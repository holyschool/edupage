package com.wiffles.edupage.ui.academics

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Slideshow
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.Absence
import com.edupage.api.model.AbsenceStatus
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanChapter
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanMaterialFile
import com.edupage.api.model.SchoolPlan
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.data.SubjectStyle
import com.wiffles.edupage.ui.subjects.SubjectAvatar
import com.wiffles.edupage.ui.subjects.SubjectIconsViewModel
import com.wiffles.edupage.ui.util.ShimmerBox
import com.wiffles.edupage.ui.util.rememberAppHaptics
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicsScreen(
    onBack: () -> Unit,
    viewModel: AcademicsViewModel = hiltViewModel(),
    subjectIconsVm: SubjectIconsViewModel = hiltViewModel(),
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val absences by viewModel.absences.collectAsState()
    val plans by viewModel.plans.collectAsState()
    val planDetail by viewModel.planDetail.collectAsState()
    val materialFiles by viewModel.materialFiles.collectAsState()
    val materialFilesLoading by viewModel.materialFilesLoading.collectAsState()
    val downloading by viewModel.downloading.collectAsState()
    val subjectIconsEnabled by subjectIconsVm.enabled.collectAsState()
    val subjectStyles by subjectIconsVm.styles.collectAsState()
    val haptics = rememberAppHaptics()
    var detailPlan by remember { mutableStateOf<SchoolPlan?>(null) }

    val tabs = listOf(
        AcademicsTab.ABSENCES to stringResource(R.string.academics_tab_absences),
        AcademicsTab.CURRICULUM to stringResource(R.string.academics_tab_curriculum),
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.academics_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptics.virtualKey(); onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); viewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.academics_refresh))
                    }
                    Spacer(Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(Modifier.fillMaxSize().padding(paddingValues)) {
            TabRow(
                selectedTabIndex = tabs.indexOfFirst { it.first == selectedTab },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                tabs.forEach { (tab, label) ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { haptics.virtualKey(); viewModel.setTab(tab) },
                        text = { Text(label) }
                    )
                }
            }
            when (selectedTab) {
                AcademicsTab.ABSENCES -> AbsencesContent(absences, onRetry = { viewModel.refreshAbsences() })
                AcademicsTab.CURRICULUM -> CurriculumContent(
                    state = plans,
                    subjectIconsEnabled = subjectIconsEnabled,
                    subjectStyles = subjectStyles,
                    onRetry = { viewModel.refreshPlans() },
                    onSelectPlan = { plan ->
                        haptics.virtualKey()
                        detailPlan = plan
                        viewModel.openPlan(plan)
                    },
                )
            }
        }
    }

    detailPlan?.let { plan ->
        PlanDetailSheet(
            plan = plan,
            state = planDetail,
            materialFiles = materialFiles,
            materialFilesLoading = materialFilesLoading,
            downloading = downloading,
            subjectIconsEnabled = subjectIconsEnabled,
            subjectStyle = subjectStyles[plan.subjectName],
            onLoadMaterial = viewModel::loadMaterialFiles,
            onOpenMaterialFile = viewModel::downloadAndOpenMaterial,
            onDismiss = {
                detailPlan = null
                viewModel.resetPlan()
            },
        )
    }
}

@Composable
private fun AbsencesContent(state: AbsencesUiState, onRetry: () -> Unit) {
    when (state) {
        is AbsencesUiState.Loading -> ContentSkeleton()
        is AbsencesUiState.Error -> ErrorState(state.message, onRetry)
        is AbsencesUiState.Success -> {
            val list = state.absences
            val total = list.sumOf { it.absentLessons }
            val excused = list.sumOf { it.excusedLessons }
            val unexcused = list.sumOf { it.unexcusedLessons }
            Column(Modifier.fillMaxSize()) {
                if (state.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                SummaryRow(
                    total = total,
                    excused = excused,
                    unexcused = unexcused,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(R.string.absences_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item(key = "absences-list-${list.size}") {
                            RoundedCardContainer {
                                list.forEach {
                                    key(it.timelineId) {
                                        AbsenceCard(it)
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

@Composable
private fun AbsenceCard(absence: Absence) {
    val excused = absence.status == AbsenceStatus.EXCUSED
    val color = if (excused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                if (excused) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (excused) stringResource(R.string.absence_excused)
                           else stringResource(R.string.absence_unexcused),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = color
                )
                absence.date?.let {
                    Text(it.format(mediumDateFmt), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (absence.absentLessons > 0) {
                    Text(
                        text = stringResource(
                            R.string.absence_day_summary,
                            absence.absentLessons,
                            absence.excusedLessons,
                            absence.unexcusedLessons,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                (absence.text ?: absence.excuseReason)?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(total: Int, excused: Int, unexcused: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatItem(stringResource(R.string.absence_total), total.toString(), MaterialTheme.colorScheme.onSurface)
            StatItem(stringResource(R.string.absence_excused_label), excused.toString(), MaterialTheme.colorScheme.primary)
            StatItem(stringResource(R.string.absence_unexcused_label), unexcused.toString(), MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CurriculumContent(
    state: PlansUiState,
    subjectIconsEnabled: Boolean,
    subjectStyles: Map<String, SubjectStyle>,
    onRetry: () -> Unit,
    onSelectPlan: (SchoolPlan) -> Unit,
) {
    when (state) {
        is PlansUiState.Loading -> ContentSkeleton()
        is PlansUiState.Error -> ErrorState(state.message, onRetry)
        is PlansUiState.Success -> {
            val list = state.plans
            Column(Modifier.fillMaxSize()) {
                if (state.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(stringResource(R.string.curriculum_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item(key = "plans-list-${list.size}") {
                            RoundedCardContainer {
                                list.forEach {
                                    key(it.planId) {
                                        PlanCard(
                                            plan = it,
                                            subjectIconsEnabled = subjectIconsEnabled,
                                            subjectStyle = subjectStyles[it.subjectName],
                                            onClick = { onSelectPlan(it) },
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

@Composable
private fun PlanCard(
    plan: SchoolPlan,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SubjectAvatar(
                    subjectName = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 40.dp,
                    iconSize = 20.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    plan.teacherName?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            plan.className?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (plan.topicsCount > 0) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.curriculum_progress, plan.taughtCount, plan.topicsCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${(plan.progress.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(
                    progress = { plan.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ContentSkeleton() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(5) {
            Surface(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceBright,
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerBox(Modifier.size(28.dp), height = 28.dp, cornerRadius = 8.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerBox(Modifier.fillMaxWidth(0.6f), height = 16.dp)
                        ShimmerBox(Modifier.fillMaxWidth(0.35f), height = 11.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    val haptics = rememberAppHaptics()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Rounded.Warning, contentDescription = null,
                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(message, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { haptics.virtualKey(); onRetry() },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = stringResource(R.string.academics_retry),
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

private val mediumDateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDetailSheet(
    plan: SchoolPlan,
    state: PlanDetailUiState,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubjectAvatar(
                    subjectName = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 48.dp,
                    iconSize = 24.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    plan.teacherName?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.curriculum_taught_topics),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            when (state) {
                is PlanDetailUiState.Idle,
                is PlanDetailUiState.Loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.curriculum_topics_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is PlanDetailUiState.Error -> Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                is PlanDetailUiState.Success -> {
                    val curriculum = state.plan
                    if (curriculum.topics.isEmpty()) {
                        Text(
                            text = stringResource(R.string.curriculum_topics_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        CurriculumBody(
                            plan = curriculum,
                            materialFiles = materialFiles,
                            materialFilesLoading = materialFilesLoading,
                            downloading = downloading,
                            onLoadMaterial = onLoadMaterial,
                            onOpenMaterialFile = onOpenMaterialFile,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurriculumBody(
    plan: CurriculumPlan,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
) {
    val chapterById = plan.chapters.associateBy { it.chapterId }
    val grouped = plan.topics.groupBy { it.chapterId }
    val orderedChapterIds = buildList {
        plan.chapters.forEach { chapter ->
            if (grouped.containsKey(chapter.chapterId)) add(chapter.chapterId)
        }
        grouped.keys
            .filter { id -> plan.chapters.none { it.chapterId == id } }
            .forEach { add(it) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "curriculum-summary") {
            PlanSummary(plan)
        }
        orderedChapterIds.forEach { chapterId ->
            val topics = grouped[chapterId].orEmpty()
            item(key = "chapter-$chapterId") {
                ChapterHeader(chapterById[chapterId], topics.size)
            }
            items(
                count = topics.size,
                key = { index -> "topic-$chapterId-$index-${topics[index].topicId}" },
            ) { index ->
                PlanTopicRow(
                    topic = topics[index],
                    materialFiles = materialFiles,
                    materialFilesLoading = materialFilesLoading,
                    downloading = downloading,
                    onLoadMaterial = onLoadMaterial,
                    onOpenMaterialFile = onOpenMaterialFile,
                )
            }
        }
    }
}

@Composable
private fun PlanSummary(plan: CurriculumPlan) {
    val total = plan.topics.size
    val taught = plan.topics.count { it.done }
    val progress = if (total > 0) taught.toFloat() / total else 0f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(R.string.curriculum_progress, taught, total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun ChapterHeader(chapter: PlanChapter?, topicCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = chapter?.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.curriculum_topic_ungrouped),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.curriculum_topic_count, topicCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlanTopicRow(
    topic: com.edupage.api.model.PlanTopic,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
) {
    val badgeColor = if (topic.done) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.tertiary
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp).padding(top = 2.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = topic.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val planned = topic.plannedLessons
                    val taught = topic.taughtLessons
                    val lessons = when {
                        planned != null && taught != null ->
                            stringResource(R.string.curriculum_lessons_taught_of, taught, planned)
                        planned != null ->
                            stringResource(R.string.curriculum_lessons_planned, planned)
                        taught != null ->
                            stringResource(R.string.curriculum_lessons_taught, taught)
                        else -> null
                    }
                    lessons?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    topic.lastTaught?.takeIf { it.isNotBlank() }?.let { last ->
                        Text(
                            text = stringResource(R.string.curriculum_last_taught, last),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = stringResource(
                            if (topic.done) R.string.curriculum_taught
                            else R.string.curriculum_untaught
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            if (topic.materials.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.curriculum_materials),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                topic.materials.forEach { material ->
                    PlanMaterialRow(
                        material = material,
                        files = material.objectId?.let { materialFiles[it] },
                        filesLoading = material.objectId != null && material.objectId in materialFilesLoading,
                        downloading = downloading,
                        onLoadMaterial = onLoadMaterial,
                        onOpenMaterialFile = onOpenMaterialFile,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMaterialRow(
    material: PlanMaterial,
    files: List<PlanMaterialFile>?,
    filesLoading: Boolean,
    downloading: Set<String>,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
) {
    val icon = when (material.materialType) {
        1 -> Icons.Rounded.Slideshow
        0 -> Icons.Rounded.Quiz
        else -> Icons.Rounded.Description
    }
    val name = material.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.curriculum_material)
    Surface(
        onClick = { onLoadMaterial(material) },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (filesLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
                }
            }
            when {
                files == null -> Text(
                    text = stringResource(R.string.curriculum_material_tap),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                files.isEmpty() -> Text(
                    text = stringResource(R.string.curriculum_material_no_files),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> files.forEach { file ->
                    PlanMaterialFileRow(
                        file = file,
                        isDownloading = file.src in downloading,
                        onOpen = { onOpenMaterialFile(file) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMaterialFileRow(
    file: PlanMaterialFile,
    isDownloading: Boolean,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isDownloading, onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Rounded.AttachFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = file.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isDownloading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
        } else {
            Icon(
                Icons.Rounded.Download,
                contentDescription = stringResource(R.string.curriculum_download_open),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

