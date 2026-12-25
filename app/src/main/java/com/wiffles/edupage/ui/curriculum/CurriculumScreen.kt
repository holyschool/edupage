package com.wiffles.edupage.ui.curriculum

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanChapter
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanMaterialFile
import com.edupage.api.model.PlanTopic
import com.edupage.api.model.SchoolPlan
import com.wiffles.edupage.R
import com.wiffles.edupage.data.SubjectStyle
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.cards.pastelPair
import com.wiffles.edupage.ui.core.feedback.ExpressiveRefreshIcon
import com.wiffles.edupage.ui.core.feedback.ExpressiveWavyProgressBar
import com.wiffles.edupage.ui.subjects.SubjectAvatar
import com.wiffles.edupage.ui.subjects.SubjectIconsViewModel
import com.wiffles.edupage.ui.theme.ExpressiveCardShape
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.ShimmerBox
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlin.math.roundToInt

/**
 * Curriculum ("Plans") as its own screen, with an on-device cache. The list and every opened
 * plan show the last saved copy instantly and a background refresh replaces it. Subjects are
 * presented as large expressive cards; each plan opens in a full-screen topic tree with its own
 * search and a taught/not-taught filter.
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

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val refreshState = rememberPullToRefreshState()
    val isRefreshing = (plans as? PlansUiState.Success)?.isRefreshing == true

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.academics_tab_curriculum),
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
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); viewModel.refreshPlans() }) {
                        ExpressiveRefreshIcon(
                            isRefreshing = isRefreshing,
                            contentDescription = stringResource(R.string.academics_refresh),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshPlans() },
            state = refreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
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
        PlanDetailDialog(
            plan = plan,
            state = planDetail,
            materialFiles = materialFiles,
            materialFilesLoading = materialFilesLoading,
            downloading = downloading,
            subjectIconsEnabled = subjectIconsEnabled,
            subjectStyle = subjectStyles[plan.subjectName],
            onLoadMaterial = viewModel::loadMaterialFiles,
            onOpenMaterialFile = viewModel::downloadAndOpenMaterial,
            onRefresh = { viewModel.openPlan(plan) },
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
            ExpressiveWavyProgressBar()
        }
        if (plans.isEmpty()) {
            CurriculumEmpty()
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "curriculum-hero") {
                CurriculumHero(plans = plans, fromCache = state.fromCache)
            }
            items(
                items = plans,
                key = { it.planId },
            ) { plan ->
                PlanCard(
                    plan = plan,
                    subjectIconsEnabled = subjectIconsEnabled,
                    subjectStyle = subjectStyles[plan.subjectName],
                    onClick = { onSelectPlan(plan) },
                )
            }
        }
    }
}

@Composable
private fun CurriculumSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotBlank()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }
        },
        shape = RoundedCornerShape(24.dp),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedIndicatorColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            focusedIndicatorColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun CurriculumHero(plans: List<SchoolPlan>, fromCache: Boolean) {
    val dark = isSystemInDarkTheme()
    val (pastel, vibrant) = pastelPair("curriculum", dark)
    val total = plans.sumOf { it.topicsCount }
    val taught = plans.sumOf { it.taughtCount }
    val progress = if (total > 0) taught.toFloat() / total else 0f
    val percent = (progress.coerceIn(0f, 1f) * 100).roundToInt()

    Surface(
        shape = ExpressiveCardShape,
        color = pastel,
        contentColor = vibrant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.curriculum_progress, taught, total),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.curriculum_subject_count, plans.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = vibrant.copy(alpha = 0.8f),
                )
                if (fromCache) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = vibrant.copy(alpha = 0.14f),
                        contentColor = vibrant,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.curriculum_cached),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = vibrant,
                    trackColor = vibrant.copy(alpha = 0.18f),
                    strokeWidth = 8.dp,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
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
    val subject = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject)
    val dark = isSystemInDarkTheme()
    val (_, vibrant) = pastelPair(subject, dark)
    val progress = plan.progress.coerceIn(0f, 1f)
    val percent = (progress * 100).roundToInt().coerceIn(0, 100)
    val meta = listOfNotNull(
        plan.teacherName?.takeIf { it.isNotBlank() },
        plan.className?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Surface(
        shape = ExpressiveCardShape,
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SubjectAvatar(
                    subjectName = subject,
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 56.dp,
                    iconSize = 28.dp,
                    shape = expressiveShapeFor(subject.hashCode()),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (plan.topicsCount > 0) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = vibrant,
                    )
                }
            }
            if (plan.topicsCount > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = vibrant,
                    trackColor = vibrant.copy(alpha = 0.16f),
                    strokeCap = StrokeCap.Round,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.curriculum_progress, plan.taughtCount, plan.topicsCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (progress >= 1f) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = vibrant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.curriculum_topic_count, 0),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------- detail dialog

private enum class TopicFilter { ALL, TAUGHT, UNTAUGHT }

@Composable
private fun PlanDetailDialog(
    plan: SchoolPlan,
    state: PlanDetailUiState,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            PlanDetailScreen(
                plan = plan,
                state = state,
                materialFiles = materialFiles,
                materialFilesLoading = materialFilesLoading,
                downloading = downloading,
                subjectIconsEnabled = subjectIconsEnabled,
                subjectStyle = subjectStyle,
                onLoadMaterial = onLoadMaterial,
                onOpenMaterialFile = onOpenMaterialFile,
                onRefresh = onRefresh,
                onDismiss = onDismiss,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDetailScreen(
    plan: SchoolPlan,
    state: PlanDetailUiState,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val subject = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject)
    val isRefreshing = state is PlanDetailUiState.Loading ||
        (state as? PlanDetailUiState.Success)?.isRefreshing == true
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptics.virtualKey(); onDismiss() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = { haptics.virtualKey(); onRefresh() }) {
                        ExpressiveRefreshIcon(
                            isRefreshing = isRefreshing,
                            contentDescription = stringResource(R.string.academics_refresh),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (state) {
                PlanDetailUiState.Idle, PlanDetailUiState.Loading -> PlanDetailSkeleton()
                is PlanDetailUiState.Error -> CurriculumError(state.message, onRefresh)
                is PlanDetailUiState.Success -> PlanDetailContent(
                    plan = plan,
                    curriculum = state.plan,
                    fromCache = state.fromCache,
                    subjectIconsEnabled = subjectIconsEnabled,
                    subjectStyle = subjectStyle,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanDetailContent(
    plan: SchoolPlan,
    curriculum: CurriculumPlan,
    fromCache: Boolean,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
    materialFiles: Map<String, List<PlanMaterialFile>>,
    materialFilesLoading: Set<String>,
    downloading: Set<String>,
    onLoadMaterial: (PlanMaterial) -> Unit,
    onOpenMaterialFile: (PlanMaterialFile) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val planKey = curriculum.planId ?: 0
    var query by rememberSaveable(planKey) { mutableStateOf("") }
    var filter by rememberSaveable(planKey) { mutableStateOf(TopicFilter.ALL) }

    val chapterById = remember(curriculum.chapters) {
        curriculum.chapters.associateBy { it.chapterId }
    }
    val grouped = remember(curriculum.topics) {
        curriculum.topics.groupBy { it.chapterId }
    }
    val orderedChapterIds = remember(curriculum.chapters, grouped) {
        buildList {
            curriculum.chapters.forEach { chapter ->
                if (grouped.containsKey(chapter.chapterId)) add(chapter.chapterId)
            }
            grouped.keys
                .filter { id -> curriculum.chapters.none { it.chapterId == id } }
                .forEach { add(it) }
        }
    }
    val needle = query.trim().lowercase()
    val visibleChapters = remember(orderedChapterIds, grouped, filter, needle) {
        orderedChapterIds.mapNotNull { chapterId ->
            val topics = grouped[chapterId].orEmpty().filter { topic ->
                val matchesFilter = when (filter) {
                    TopicFilter.ALL -> true
                    TopicFilter.TAUGHT -> topic.done
                    TopicFilter.UNTAUGHT -> !topic.done
                }
                matchesFilter && (needle.isEmpty() || topic.name.lowercase().contains(needle))
            }
            if (topics.isEmpty()) null else chapterId to topics
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "detail-hero") {
            PlanDetailHero(
                plan = plan,
                curriculum = curriculum,
                fromCache = fromCache,
                subjectIconsEnabled = subjectIconsEnabled,
                subjectStyle = subjectStyle,
            )
        }
        item(key = "detail-controls") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurriculumSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.curriculum_topic_search_hint),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TopicFilter.entries.forEach { option ->
                        val selected = filter == option
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics.virtualKey()
                                filter = if (selected && option != TopicFilter.ALL) {
                                    TopicFilter.ALL
                                } else {
                                    option
                                }
                            },
                            label = {
                                Text(
                                    text = topicFilterLabel(option),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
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
        }
        if (visibleChapters.isEmpty()) {
            item(key = "detail-empty-filter") {
                Text(
                    text = stringResource(
                        if (curriculum.topics.isEmpty()) {
                            R.string.curriculum_topics_empty
                        } else {
                            R.string.curriculum_filter_empty
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                )
            }
        } else {
            visibleChapters.forEach { (chapterId, topics) ->
                stickyHeader(key = "chapter-$chapterId") {
                    ChapterHeader(
                        chapter = chapterById[chapterId],
                        topicCount = topics.size,
                    )
                }
                item(key = "topics-$chapterId") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        topics.forEachIndexed { index, topic ->
                            PlanTopicRow(
                                topic = topic,
                                index = index,
                                count = topics.size,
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
}

@Composable
private fun topicFilterLabel(filter: TopicFilter): String = when (filter) {
    TopicFilter.ALL -> stringResource(R.string.curriculum_filter_all)
    TopicFilter.TAUGHT -> stringResource(R.string.curriculum_taught)
    TopicFilter.UNTAUGHT -> stringResource(R.string.curriculum_untaught)
}

@Composable
private fun PlanDetailHero(
    plan: SchoolPlan,
    curriculum: CurriculumPlan,
    fromCache: Boolean,
    subjectIconsEnabled: Boolean,
    subjectStyle: SubjectStyle?,
) {
    val dark = isSystemInDarkTheme()
    val subject = plan.subjectName ?: stringResource(R.string.curriculum_unknown_subject)
    val (pastel, vibrant) = pastelPair(plan.subjectName ?: "curriculum", dark)
    val total = curriculum.topics.size
    val taught = curriculum.topics.count { it.done }
    val progress = if (total > 0) taught.toFloat() / total else 0f
    val percent = (progress.coerceIn(0f, 1f) * 100).roundToInt()
    val meta = listOfNotNull(
        plan.teacherName?.takeIf { it.isNotBlank() },
        plan.className?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Surface(
        shape = ExpressiveCardShape,
        color = pastel,
        contentColor = vibrant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SubjectAvatar(
                    subjectName = subject,
                    style = subjectStyle,
                    enabled = subjectIconsEnabled,
                    containerSize = 50.dp,
                    iconSize = 25.dp,
                    shape = expressiveShapeFor(subject.hashCode()),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.curriculum_progress, taught, total),
                        style = if (meta.isBlank()) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        color = if (meta.isBlank()) vibrant else vibrant.copy(alpha = 0.85f),
                    )
                }
                Box(
                    modifier = Modifier.size(58.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxSize(),
                        color = vibrant,
                        trackColor = vibrant.copy(alpha = 0.18f),
                        strokeWidth = 6.dp,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (fromCache) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = vibrant.copy(alpha = 0.14f),
                    contentColor = vibrant,
                ) {
                    Text(
                        text = stringResource(R.string.curriculum_cached),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterHeader(
    chapter: PlanChapter?,
    topicCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = chapter?.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.curriculum_topic_ungrouped),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Text(
                text = stringResource(R.string.curriculum_topic_count, topicCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun PlanTopicRow(
    topic: PlanTopic,
    index: Int,
    count: Int,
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
    val lastTaught = topic.lastTaught?.takeIf { it.isNotBlank() }
    val lastTaughtText = if (lastTaught != null) {
        stringResource(R.string.curriculum_last_taught, lastTaught)
    } else {
        null
    }
    val metaLine = listOfNotNull(lessons, lastTaughtText).joinToString(" · ")

    Surface(
        shape = buttonGroupShape(
            index = index,
            count = count,
            outerRadius = 22.dp,
            innerRadius = 8.dp,
        ),
        color = MaterialTheme.colorScheme.surfaceBright,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PastelIcon(
                    icon = if (topic.done) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                    key = if (topic.done) "taught" else "planned",
                    containerSize = 32.dp,
                    iconSize = 17.dp,
                    shape = expressiveShapeFor(topic.topicId ?: topic.name.hashCode()),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = topic.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (topic.done) FontWeight.Medium else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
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
                Column(
                    modifier = Modifier.padding(start = 42.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.curriculum_materials),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PastelIcon(
                    icon = icon,
                    key = "material-${material.materialType ?: 0}",
                    containerSize = 32.dp,
                    iconSize = 17.dp,
                    shape = expressiveShapeFor(material.objectId?.hashCode() ?: name.hashCode()),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val hint = when {
                        files == null -> stringResource(R.string.curriculum_material_tap)
                        files.isEmpty() -> stringResource(R.string.curriculum_material_no_files)
                        else -> null
                    }
                    if (hint != null) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                when {
                    filesLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    files == null -> Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.curriculum_material_tap),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (!files.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    files.forEach { file ->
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
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(enabled = !isDownloading, onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.5.dp,
            )
        } else {
            Icon(
                Icons.Rounded.Download,
                contentDescription = stringResource(R.string.curriculum_download_open),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------- states

@Composable
private fun PlanDetailSkeleton() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(118.dp), height = 118.dp, cornerRadius = 28.dp)
        ShimmerBox(Modifier.fillMaxWidth().height(56.dp), height = 56.dp, cornerRadius = 24.dp)
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(72.dp), height = 72.dp, cornerRadius = 20.dp)
        }
    }
}

@Composable
private fun CurriculumEmpty() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Surface(
                shape = ExpressiveCardShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(18.dp)
                        .size(40.dp),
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
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(112.dp), height = 112.dp, cornerRadius = 28.dp)
        ShimmerBox(Modifier.fillMaxWidth().height(56.dp), height = 56.dp, cornerRadius = 24.dp)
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
