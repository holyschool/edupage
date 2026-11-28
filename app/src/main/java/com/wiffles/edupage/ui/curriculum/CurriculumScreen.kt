package com.wiffles.edupage.ui.curriculum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanChapter
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanMaterialFile
import com.edupage.api.model.PlanTopic
import com.edupage.api.model.SchoolPlan
import com.wiffles.edupage.R
import com.wiffles.edupage.data.SubjectStyle
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.cards.pastelPair
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.subjects.SubjectAvatar
import com.wiffles.edupage.ui.subjects.SubjectIconsViewModel
import com.wiffles.edupage.ui.theme.expressiveMessageShapeFor
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.ShimmerBox
import com.wiffles.edupage.ui.util.rememberAppHaptics

/**
 * Curriculum ("Plans") as its own screen, with an on-device cache. The list and every opened
 * plan show the last saved copy instantly and a background refresh replaces it. Subjects are
 * grouped as expressive rows and each plan opens in a full topic-tree sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurriculumScreen(
    onBack: () -> Unit,
    viewModel: CurriculumViewModel = hiltViewModel(),
    subjectIconsVm: SubjectIconsViewModel = hiltViewModel(),
) {
    val plans by viewModel.plans.collectAsState()
    val planDetail by viewModel.planDetail.collectAsState()
    val materialFiles by viewModel.materialFiles.collectAsState()
    val materialFilesLoading by viewModel.materialFilesLoading.collectAsState()
    val downloading by viewModel.downloading.collectAsState()
    val subjectIconsEnabled by subjectIconsVm.enabled.collectAsState()
    val subjectStyles by subjectIconsVm.styles.collectAsState()

    val haptics = rememberAppHaptics()
    var detailPlan by remember { mutableStateOf<SchoolPlan?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.academics_tab_curriculum),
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
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); viewModel.refreshPlans() }) {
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
            when (val current = plans) {
                is PlansUiState.Loading -> CurriculumSkeleton()
                is PlansUiState.Error -> CurriculumError(current.message, viewModel::refreshPlans)
                is PlansUiState.Success -> CurriculumContent(
                    state = current,
                    subjectIconsEnabled = subjectIconsEnabled,
                    subjectStyles = subjectStyles,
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
            onRetry = { viewModel.openPlan(plan) },
            onDismiss = {
                detailPlan = null
                viewModel.resetPlan()
            },
        )
    }
}

@Composable
private fun CurriculumContent(
    state: PlansUiState.Success,
    subjectIconsEnabled: Boolean,
    subjectStyles: Map<String, SubjectStyle>,
    onSelectPlan: (SchoolPlan) -> Unit,
) {
    val plans = state.plans
    Column(Modifier.fillMaxSize()) {
        if (state.isRefreshing) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (plans.isEmpty()) {
            CurriculumEmpty()
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "curriculum-hero") {
                CurriculumHero(plans = plans, fromCache = state.fromCache)
            }
            itemsIndexedCompat(plans) { index, plan ->
                PlanCard(
                    plan = plan,
                    index = index,
                    subjectIconsEnabled = subjectIconsEnabled,
                    subjectStyle = subjectStyles[plan.subjectName],
                    onClick = { onSelectPlan(plan) },
                )
            }
        }
    }
}

/** Small wrapper so the list can keep a stable per-item key without importing lazy.items. */
private inline fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedCompat(
    plans: List<SchoolPlan>,
    crossinline content: @Composable (Int, SchoolPlan) -> Unit,
) {
    plans.forEachIndexed { index, plan ->
        item(key = "plan-${plan.planId}") { content(index, plan) }
    }
}

@Composable
private fun CurriculumHero(plans: List<SchoolPlan>, fromCache: Boolean) {
    val dark = isSystemInDarkTheme()
    val (pastel, vibrant) = pastelPair("curriculum", dark)
    val total = plans.sumOf { it.topicsCount }
    val taught = plans.sumOf { it.taughtCount }
    val progress = if (total > 0) taught.toFloat() / total else 0f

    Surface(
        shape = expressiveShapeFor(1),
        color = pastel,
        contentColor = vibrant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = taught.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.curriculum_progress, taught, total),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Surface(
                    shape = expressiveMessageShapeFor(plans.size),
                    color = vibrant.copy(alpha = 0.14f),
                    contentColor = vibrant,
                ) {
                    Text(
                        text = stringResource(R.string.curriculum_topic_count, total),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = vibrant,
                trackColor = vibrant.copy(alpha = 0.18f),
            )
            if (fromCache) {
                Text(
                    text = stringResource(R.string.curriculum_cached),
                    style = MaterialTheme.typography.labelSmall,
                    color = vibrant.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun PlanCard(
    plan: SchoolPlan,
    index: Int,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    onClick: () -> Unit,
) {
    val subject = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject)
    val progress = plan.progress.coerceIn(0f, 1f)
    Surface(
        shape = expressiveShapeFor(index),
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SubjectAvatar(
                    subjectName = subject,
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 42.dp,
                    iconSize = 21.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    plan.teacherName?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (plan.topicsCount > 0) {
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            plan.className?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (plan.topicsCount > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text(
                    text = stringResource(R.string.curriculum_progress, plan.taughtCount, plan.topicsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------- detail sheet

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
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SubjectAvatar(
                    subjectName = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 44.dp,
                    iconSize = 22.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    plan.teacherName?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            when (state) {
                PlanDetailUiState.Idle, PlanDetailUiState.Loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }

                is PlanDetailUiState.Error -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onRetry, shape = RoundedCornerShape(22.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.academics_retry))
                    }
                }

                is PlanDetailUiState.Success -> {
                    val curriculum = state.plan
                    if (state.fromCache) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.curriculum_cached),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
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
        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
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
            topics.forEachIndexed { index, topic ->
                item(key = "topic-$chapterId-$index-${topic.topicId}") {
                    PlanTopicRow(
                        topic = topic,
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

@Composable
private fun PlanSummary(plan: CurriculumPlan) {
    val total = plan.topics.size
    val taught = plan.topics.count { it.done }
    val progress = if (total > 0) taught.toFloat() / total else 0f
    Surface(
        shape = expressiveShapeFor(2),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
            modifier = Modifier.weight(1f),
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
    topic: PlanTopic,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
) {
    val badgeColor = if (topic.done) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    Surface(
        shape = expressiveMessageShapeFor(topic.topicId ?: topic.name.hashCode()),
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PastelIcon(
                    icon = Icons.Rounded.MenuBook,
                    key = if (topic.done) "taught" else "planned",
                    containerSize = 30.dp,
                    iconSize = 16.dp,
                    shape = expressiveMessageShapeFor(topic.name.hashCode()),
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
                            if (topic.done) R.string.curriculum_taught else R.string.curriculum_untaught,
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
        shape = RoundedCornerShape(14.dp),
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

// ---------------------------------------------------------------------------- states

@Composable
private fun CurriculumEmpty() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Surface(
                shape = expressiveShapeFor(5),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(18.dp).size(40.dp),
                )
            }
            Text(
                text = stringResource(R.string.curriculum_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CurriculumSkeleton() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(120.dp), height = 120.dp, cornerRadius = 28.dp)
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(88.dp), height = 88.dp, cornerRadius = 22.dp)
        }
    }
}

@Composable
private fun CurriculumError(message: String, onRetry: () -> Unit) {
    val haptics = rememberAppHaptics()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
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