package com.wiffles.edupage.ui.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.Meal
import com.edupage.api.model.EduEvent
import com.edupage.api.model.EduEventKind
import com.edupage.api.model.TimelineEvent
import com.edupage.api.model.grades.EduGrade
import com.wiffles.edupage.ui.grades.GradeDetailsSheet
import com.edupage.api.model.timetable.Lesson
import com.wiffles.edupage.R
import com.wiffles.edupage.data.OverviewQuickAction
import com.wiffles.edupage.data.OverviewWidget
import com.wiffles.edupage.ui.core.cards.FeatureCard
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.feedback.ExpressiveRefreshIcon
import com.wiffles.edupage.ui.modifiers.scrollMotionBlur
import com.wiffles.edupage.ui.prepare.PrepareFullscreenDialog
import com.wiffles.edupage.ui.prepare.PrepareUiState
import com.wiffles.edupage.ui.prepare.PrepareViewModel
import com.wiffles.edupage.ui.prepare.PrepareWidgetCard
import com.wiffles.edupage.ui.core.containers.SectionLabel
import com.wiffles.edupage.ui.messages.messageCategoryShapeIndex
import com.wiffles.edupage.ui.messages.messageTypeInfoFor
import com.wiffles.edupage.ui.timetable.planDayRows
import com.wiffles.edupage.ui.theme.Edupage2Theme
import com.wiffles.edupage.ui.theme.ExpressiveCardShape
import com.wiffles.edupage.ui.theme.expressiveMessageShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import com.wiffles.edupage.util.cleanEdupageMentions
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
private val dateFmt = DateTimeFormatter.ofPattern("d MMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    bottomPadding: PaddingValues,
    onSettings: () -> Unit = {},
    onGoToMessages: (() -> Unit)? = null,
    onGoToTimetable: (() -> Unit)? = null,
    onGoToGrades: (() -> Unit)? = null,
    onGoToMeals: (() -> Unit)? = null,
    onHomework: (() -> Unit)? = null,
    aiStudyEnabled: Boolean = false,
    onAiQuiz: (() -> Unit)? = null,
    onAiFlashcards: (() -> Unit)? = null,
    onAiChat: (() -> Unit)? = null,
    onDms: (() -> Unit)? = null,
    onCurriculum: (() -> Unit)? = null,
    onOpenEvents: (() -> Unit)? = null,
    onOpenNews: (() -> Unit)? = null,
    onOpenPhotos: (() -> Unit)? = null,
    onOpenEvent: ((EduEvent) -> Unit)? = null,
    onOpenMessage: ((TimelineEvent) -> Unit)? = null,
    mealsEnabled: Boolean = true,
    prepareEnabled: Boolean = true,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val timetableState by viewModel.timetableState.collectAsState()
    val gradesState    by viewModel.gradesState.collectAsState()
    val messagesState  by viewModel.messagesState.collectAsState()
    val mealsState     by viewModel.mealsState.collectAsState()
    val eventsState    by viewModel.eventsState.collectAsState()
    val homeworkItems  by viewModel.homeworkItems.collectAsState()
    val isRefreshing   by viewModel.isRefreshing.collectAsState()
    // `currentTime` and `showSeconds` are deliberately NOT collected here. Reading a
    // clock that ticks every second at this level invalidated the whole screen (and
    // re-ran the LazyColumn content lambda) once a second. They are collected inside
    // the timetable item only, so a tick recomposes one card at most.
    val timetableRedesign by viewModel.overviewTimetableRedesign.collectAsState()
    val widgetLayout by viewModel.widgetLayout.collectAsState()
    val quickActions by viewModel.quickActions.collectAsState()
    val haptics        = rememberAppHaptics()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val overviewListState = rememberLazyListState()
    var showPrepare    by remember { mutableStateOf(false) }
    var selectedGrade  by remember { mutableStateOf<EduGrade?>(null) }

    val isInitialLoading = timetableState is TimetableOverviewState.Loading &&
        gradesState is GradesOverviewState.Loading &&
        messagesState is MessagesOverviewState.Loading &&
        eventsState is EventsOverviewState.Loading &&
        (!mealsEnabled || mealsState is MealsOverviewState.Loading)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.overview_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    FilledTonalIconButton(onClick = { haptics.click(); viewModel.refresh() }) {
                        ExpressiveRefreshIcon(
                            isRefreshing = isRefreshing,
                            contentDescription = stringResource(R.string.overview_refresh),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalIconButton(onClick = { haptics.click(); onSettings() }) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.overview_settings))
                    }
                    Spacer(Modifier.width(8.dp))
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(paddingValues),
        ) {
            AnimatedVisibility(visible = isRefreshing) {
                com.wiffles.edupage.ui.core.feedback.ExpressiveWavyProgressBar()
            }

            if (isInitialLoading) {
                OverviewSkeleton(
                    bottomPadding = bottomPadding,
                    redesign = timetableRedesign,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // A lazy list, not a scrollable column: the column measured and laid out every
                // card below the fold before the first frame could be drawn. The lazy list only
                // builds what is on screen and fills in the rest while the user scrolls.
                LazyColumn(
                    state = overviewListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollMotionBlur(
                            lazyListState = overviewListState,
                            enabled = com.wiffles.edupage.ui.modifiers.MotionBlurGate.forTabs(),
                        ),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 16.dp + bottomPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "hero") {
                        OverviewHero(
                            timetableState = timetableState,
                            messagesState = messagesState,
                            todoCount = homeworkItems.count { !it.done },
                        )
                    }

                    widgetLayout.forEach { config ->
                        val available = when (config.widget) {
                            OverviewWidget.PREPARE -> prepareEnabled
                            OverviewWidget.MEALS -> mealsEnabled
                            OverviewWidget.AI_STUDY ->
                                aiStudyEnabled && (onAiQuiz != null || onAiFlashcards != null || onAiChat != null)
                            else -> true
                        }
                        if (!available) return@forEach

                        item(key = config.widget.key) {
                            ScaledOverviewWidget(config.safeScale) {
                                when (config.widget) {
                                    OverviewWidget.PREPARE -> {
                                        val prepareViewModel: PrepareViewModel = hiltViewModel()
                                        val prepareState by prepareViewModel.uiState.collectAsState()
                                        val preparedMap by prepareViewModel.preparedMap.collectAsState()
                                        val prepareSuccess = prepareState as? PrepareUiState.Success
                                        val prepareTotal = prepareSuccess?.lessons?.size
                                        val prepareDone = prepareSuccess?.let { s ->
                                            (preparedMap[s.date.toString()]?.size ?: 0).coerceAtMost(s.lessons.size)
                                        } ?: 0
                                        PrepareWidgetCard(
                                            totalCount = prepareTotal,
                                            preparedCount = prepareDone,
                                            onClick = { showPrepare = true },
                                        )
                                    }

                                    OverviewWidget.TIMETABLE -> {
                                        val currentTime by viewModel.currentTime.collectAsState()
                                        val showSeconds by viewModel.showSeconds.collectAsState()
                                        TimetableCard(
                                            state = timetableState,
                                            eventsState = eventsState,
                                            currentTime = currentTime,
                                            onGoToTimetable = onGoToTimetable,
                                            haptics = haptics,
                                            showSeconds = showSeconds,
                                            onRetry = viewModel::refresh,
                                            redesign = timetableRedesign,
                                        )
                                    }

                                    OverviewWidget.GRADES -> GradesCard(
                                        state = gradesState,
                                        onGoToGrades = onGoToGrades,
                                        haptics = haptics,
                                        onRetry = viewModel::refresh,
                                        onGradeClick = { grade ->
                                            haptics.virtualKey()
                                            selectedGrade = grade
                                        },
                                    )

                                    OverviewWidget.HOMEWORK -> HomeworkCard(
                                        items = homeworkItems,
                                        onHomework = onHomework,
                                        haptics = haptics,
                                    )

                                    OverviewWidget.MESSAGES -> MessagesCard(
                                        state = messagesState,
                                        onGoToMessages = onGoToMessages,
                                        onOpenMessage = onOpenMessage,
                                        haptics = haptics,
                                        onRetry = viewModel::refresh,
                                    )

                                    OverviewWidget.EVENTS -> EventsCard(
                                        state = eventsState,
                                        onRetry = viewModel::refresh,
                                        onOpenEvents = onOpenEvents,
                                        onEventClick = onOpenEvent,
                                    )

                                    OverviewWidget.MEALS -> MealsCard(
                                        state = mealsState,
                                        onGoToMeals = onGoToMeals,
                                        haptics = haptics,
                                        onRetry = viewModel::refresh,
                                    )

                                    OverviewWidget.QUICK_ACTIONS -> QuickActionsCard(
                                        onCompose   = onGoToMessages,
                                        onTimetable = onGoToTimetable,
                                        onGrades    = onGoToGrades,
                                        onMeals     = if (mealsEnabled) onGoToMeals else null,
                                        onHomework  = onHomework,
                                        onEvents    = onOpenEvents,
                                        onNews      = onOpenNews,
                                        onPhotos    = onOpenPhotos,
                                        onDms       = onDms,
                                        onCurriculum = onCurriculum,
                                        enabled     = quickActions,
                                        haptics     = haptics,
                                    )

                                    OverviewWidget.AI_STUDY -> AiStudyCard(
                                        onQuiz       = onAiQuiz,
                                        onFlashcards = onAiFlashcards,
                                        onChat       = onAiChat,
                                    )

                                    OverviewWidget.UPCOMING -> UpcomingCard(
                                        state = eventsState,
                                        layout = config.upcomingLayout,
                                        onOpenEvents = onOpenEvents,
                                        onEventClick = onOpenEvent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrepare) {
        PrepareFullscreenDialog(onClose = { showPrepare = false })
    }

    selectedGrade?.let { grade ->
        GradeDetailsSheet(grade = grade, onDismiss = { selectedGrade = null })
    }
}

@Composable
private fun OverviewHero(
    timetableState: TimetableOverviewState,
    messagesState: MessagesOverviewState,
    todoCount: Int,
) {
    val today = LocalDate.now()
    val dateTitle = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    val lessonCount = (timetableState as? TimetableOverviewState.Success)?.lessons?.size
    val unreadCount = (messagesState as? MessagesOverviewState.Success)?.unreadCount

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CookieBadge(number = today.dayOfMonth.toString())
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dateTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val stats = buildList {
                lessonCount?.let { add(stringResource(R.string.overview_stat_lessons, it)) }
                unreadCount?.let { add(stringResource(R.string.overview_stat_unread, it)) }
                add(stringResource(R.string.overview_stat_todo, todoCount))
            }.joinToString(" · ")
            Text(
                text = stats,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CookieBadge(
    number: String,
    modifier: Modifier = Modifier,
) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier = modifier
            .size(64.dp)
            .drawWithCache {
                val poly = RoundedPolygon(
                    numVertices = 6,
                    rounding = CornerRounding(0.35f),
                )
                val androidPath = poly.toPath()
                val path = Path()
                val matrix = Matrix()
                onDrawBehind {
                    path.reset()
                    path.addPath(androidPath.asComposePath())
                    matrix.reset()
                    val s = size.minDimension / 2f * 0.98f
                    matrix.scale(s, s)
                    matrix.translate(1f, 1f)
                    path.transform(matrix)
                    val bounds = path.getBounds()
                    path.translate(
                        Offset(
                            (size.width - bounds.width) / 2f - bounds.left,
                            (size.height - bounds.height) / 2f - bounds.top,
                        )
                    )
                    drawPath(path, color = container)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = content,
        )
    }
}

@Composable
internal fun TimetableCard(
    state: TimetableOverviewState,
    eventsState: EventsOverviewState,
    currentTime: LocalTime,
    onGoToTimetable: (() -> Unit)?,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
    showSeconds: Boolean,
    onRetry: () -> Unit,
    redesign: Boolean,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    OverviewCard {
        when (state) {
            is TimetableOverviewState.Loading -> TimetableCardLoading(redesign)
            is TimetableOverviewState.Error   -> TimetableCardError(
                text = stringResource(R.string.overview_error_timetable),
                onRetry = onRetry,
            )
            is TimetableOverviewState.OfflineNoCache -> TimetableCardError(
                text = stringResource(R.string.offline_no_cache_short),
                onRetry = onRetry,
            )
            // Wait for the events so the card is built once. Drawing the raw lessons first and
            // then collapsing EduPage's "Event" placeholders into their event row made the
            // timetable visibly replace itself a moment after appearing.
            is TimetableOverviewState.Success -> if (eventsState is EventsOverviewState.Loading) {
                TimetableCardLoading(redesign)
            } else {
                TimetableCardContent(
                    state        = state,
                    dayEvents    = (eventsState as? EventsOverviewState.Success)
                        ?.on(state.date).orEmpty(),
                    currentTime  = currentTime,
                    expanded     = expanded,
                    onToggle     = { haptics.virtualKey(); expanded = !expanded },
                    onGoToTimetable = onGoToTimetable,
                    haptics      = haptics,
                    showSeconds  = showSeconds,
                    redesign     = redesign,
                )
            }
        }
    }
}

@Composable
private fun TimetableCardLoading(redesign: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardSectionHeader(
            title = stringResource(R.string.overview_today_schedule),
            icon  = Icons.Default.DateRange,
        )
        Spacer(Modifier.height(2.dp))
        if (redesign) {
            // Match the experimental compact period grid so the card doesn't visibly jump
            // when the real lessons arrive.
            TimetableGridSkeleton()
        } else {
            CurrentLessonBannerSkeleton()
            repeat(3) { CompactLessonRowSkeleton() }
        }
    }
}

@Composable
private fun TimetableCardError(text: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardSectionHeader(
            title = stringResource(R.string.overview_today_schedule),
            icon  = Icons.Default.DateRange,
        )
        ErrorMessageBanner(text = text)
        RetryButton(onRetry = onRetry)
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    OutlinedButton(
        onClick = onRetry,
        shape = RoundedCornerShape(20.dp),
    ) {
        Text(stringResource(R.string.overview_retry))
    }
}

@Composable
internal fun ErrorMessageBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun TimetableCardContent(
    state: TimetableOverviewState.Success,
    dayEvents: List<EduEvent>,
    currentTime: LocalTime,
    expanded: Boolean,
    onToggle: () -> Unit,
    onGoToTimetable: (() -> Unit)?,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
    showSeconds: Boolean,
    redesign: Boolean,
) {
    val plan = remember(state.lessons, dayEvents) {
        // Reuse the timetable's day plan so EduPage's "Event" placeholders become the event's
        // own row instead of a "?" subject. Events without a period stay as banners.
        planDayRows(state.lessons, dayEvents)
    }
    val lessons = plan.rows
    val bannerEvents = plan.bannerEvents
    val title = when {
        !state.isNextDay -> stringResource(R.string.overview_today_schedule)
        state.date == LocalDate.now().plusDays(1) -> stringResource(R.string.overview_tomorrow_schedule)
        else -> stringResource(
            R.string.overview_schedule_for,
            state.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
        )
    }

    Column(modifier = Modifier.animateContentSize(tween(250))) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !redesign && lessons.size > TIMETABLE_COLLAPSED_COUNT) { onToggle() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text       = title,
                    style      = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (!redesign && lessons.size > TIMETABLE_COLLAPSED_COUNT) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // A trip or school event explains an empty or shortened day, so surface it in the card.
        bannerEvents.forEach { event ->
            DayEventBanner(event)
            Spacer(Modifier.height(8.dp))
        }

        if (lessons.isEmpty()) {
            Text(
                text  = stringResource(R.string.overview_no_lessons),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        val currentLesson = if (!state.isNextDay)
            lessons.firstOrNull { it.startTime != null && it.endTime != null &&
                !it.isCancelled &&
                currentTime >= it.startTime!! && currentTime < it.endTime!! }
        else null

        val nextLesson = if (!state.isNextDay)
            lessons.firstOrNull { it.startTime != null && !it.isCancelled &&
                currentTime < it.startTime!! }
        else null

        if (!state.isNextDay && currentLesson == null) {
            val upcoming = lessons
                .mapNotNull { lesson -> lesson.startTime?.let { start -> lesson to start } }
                .filter { (lesson, start) ->
                    !lesson.isCancelled &&
                        start > currentTime &&
                        Duration.between(currentTime, start).toSeconds() in 0..(180 * 60)
                }
                .take(3)
                .map { it.first }
            if (upcoming.isNotEmpty()) {
                NextStartsGroup(
                    lessons = upcoming,
                    currentTime = currentTime,
                    showSeconds = showSeconds,
                )
            }
        }

        val hasPeriodGrid = lessons.any { (it.period ?: 0) > 0 }
        if (redesign && hasPeriodGrid) {
            Spacer(Modifier.height(10.dp))
            OverviewTimetableGrid(
                lessons = lessons,
                eventSegments = plan.eventSegments,
                currentLesson = currentLesson,
                nextLesson = nextLesson,
            )
            if (onGoToTimetable != null) {
                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = { haptics.virtualKey(); onGoToTimetable() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text  = stringResource(R.string.overview_see_timetable),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return@Column
        }

        if (currentLesson != null) {
            CurrentLessonBanner(lesson = currentLesson, currentTime = currentTime, showSeconds = showSeconds)
            Spacer(Modifier.height(10.dp))
        }

        val visibleLessons = if (expanded) lessons else lessons.take(TIMETABLE_COLLAPSED_COUNT)
        visibleLessons.forEachIndexed { index, lesson ->
            CompactLessonRow(
                lesson    = lesson,
                isCurrent = lesson == currentLesson,
                isNext    = lesson == nextLesson && currentLesson == null,
            )
            if (index < visibleLessons.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
        }

        val hiddenCount = lessons.size - TIMETABLE_COLLAPSED_COUNT
        if (hiddenCount > 0) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { haptics.virtualKey(); onToggle() },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text(
                        text  = if (expanded) stringResource(R.string.overview_show_less)
                                else stringResource(R.string.overview_lessons_more, hiddenCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (onGoToTimetable != null) {
                    TextButton(
                        onClick = { haptics.virtualKey(); onGoToTimetable() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text  = stringResource(R.string.overview_see_timetable),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else if (onGoToTimetable != null) {
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = { haptics.virtualKey(); onGoToTimetable() },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text(
                        text  = stringResource(R.string.overview_see_timetable),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentLessonBanner(lesson: Lesson, currentTime: LocalTime, showSeconds: Boolean) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text  = stringResource(R.string.overview_current_lesson),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text       = getDisplayName(lesson),
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color      = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis,
                )
                val details = buildList {
                    lesson.teachers?.firstOrNull()?.name?.let { add(it) }
                    lesson.classrooms?.firstOrNull()?.name?.let { add(it) }
                }.joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(
                        text     = details,
                        style    = MaterialTheme.typography.bodySmall,
                        color    = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            lesson.endTime?.let { end ->
                val minsLeft = java.time.Duration.between(currentTime, end).toSeconds()
                if (minsLeft >= 0) {
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text       = formatTimeLeft(minsLeft, showSeconds),
                            style      = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color      = MaterialTheme.colorScheme.onPrimary,
                            modifier   = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLessonRow(
    lesson: Lesson,
    isCurrent: Boolean,
    isNext: Boolean,
) {
    val alpha = if (lesson.isCancelled) 0.45f else 1f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) {
                    Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                } else Modifier
            )
            .padding(vertical = 7.dp, horizontal = if (isCurrent) 10.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text       = lesson.period?.let { "$it." } ?: "–",
            style      = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color      = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                         else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            modifier   = Modifier.width(26.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = getDisplayName(lesson),
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent || isNext) FontWeight.SemiBold else FontWeight.Normal,
                color      = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                             else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
            )
            val teacher = lesson.teachers?.firstOrNull()?.name
            val room    = lesson.classrooms?.firstOrNull()?.name
            val meta    = listOfNotNull(teacher, room).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text     = meta,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                              else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            val startStr = lesson.startTime?.format(timeFmt) ?: "?"
            val endStr   = lesson.endTime?.format(timeFmt)   ?: "?"
            Text(
                text  = "$startStr–$endStr",
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            )
            if (lesson.isCancelled) {
                Text(
                    text       = stringResource(R.string.timetable_badge_cancelled),
                    style      = MaterialTheme.typography.labelSmall,
                    color      = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            } else if (isNext) {
                Text(
                    text       = stringResource(R.string.overview_next_lesson),
                    style      = MaterialTheme.typography.labelSmall,
                    color      = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** One cell of the overview period grid; events can own a run of period columns. */
private data class OverviewGridSlot(val lesson: Lesson, val periods: List<Int>)

@Composable
private fun OverviewTimetableGrid(
    lessons: List<Lesson>,
    eventSegments: Map<Lesson, List<Lesson>>,
    currentLesson: Lesson?,
    nextLesson: Lesson?,
) {
    // A multi-period event replaces one placeholder per period, so give it the same number of
    // columns as the lessons it stands in for instead of a single cramped cell.
    val eventColumns = remember(lessons, eventSegments) {
        eventSegments.mapNotNull { (row, segments) ->
            val periods = segments
                .mapNotNull { it.period }
                .filter { it > 0 }
                .distinct()
                .sorted()
            if (periods.isEmpty()) null else row to periods
        }.toMap()
    }
    val claimedPeriods = remember(eventColumns) { eventColumns.values.flatten().toSet() }

    val slots = remember(lessons, eventColumns, claimedPeriods) {
        val ordered = lessons.filter { (it.period ?: 0) > 0 }.sortedBy { it.period }
        val emittedEvents = mutableSetOf<Lesson>()
        buildList {
            ordered.forEach { lesson ->
                val periods = eventColumns[lesson]
                if (periods != null) {
                    if (emittedEvents.add(lesson)) add(OverviewGridSlot(lesson, periods))
                } else if (lesson.period !in claimedPeriods) {
                    add(OverviewGridSlot(lesson, listOf(lesson.period!!)))
                }
            }
        }
    }
    if (slots.isEmpty()) return

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Only periods that actually have a lesson are shown, so free periods (long breaks) do
        // not take up a column and the day packs tightly enough to fit a full 9-period day.
        val count = slots.sumOf { it.periods.size }
        val columnWidth = (maxWidth / count).coerceAtLeast(30.dp)
        val scrollable = columnWidth * count > maxWidth
        val scrollState = rememberScrollState()

        val rowModifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier)

        Row(modifier = rowModifier) {
            slots.forEachIndexed { index, slot ->
                val span = slot.periods.size
                PeriodCell(
                    lesson = slot.lesson,
                    width = columnWidth * span,
                    periodLabel = if (span > 1) {
                        "${slot.periods.first()}.–${slot.periods.last()}."
                    } else {
                        "${slot.periods.first()}."
                    },
                    name = if (span > 1) {
                        slot.lesson.curriculum?.takeIf { it.isNotBlank() }
                            ?: lessonShortName(slot.lesson)
                    } else {
                        lessonShortName(slot.lesson)
                    },
                    isCurrent = slot.lesson == currentLesson,
                    isNext = slot.lesson == nextLesson && currentLesson == null,
                )
                if (index < slots.lastIndex) {
                    VerticalDivider(
                        modifier = Modifier.height(72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodCell(
    lesson: Lesson,
    width: Dp,
    periodLabel: String = "${lesson.period}.",
    name: String = lessonShortName(lesson),
    isCurrent: Boolean,
    isNext: Boolean,
) {
    val cancelled = lesson.isCancelled
    val changed = lesson.hasChange() && !cancelled
    val containerColor = when {
        isCurrent -> MaterialTheme.colorScheme.primaryContainer
        changed   -> MaterialTheme.colorScheme.tertiaryContainer
        cancelled -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        else      -> Color.Transparent
    }
    val primaryColor = when {
        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
        changed   -> MaterialTheme.colorScheme.onTertiaryContainer
        cancelled -> MaterialTheme.colorScheme.error
        isNext    -> MaterialTheme.colorScheme.primary
        else      -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        changed   -> MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
        cancelled -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
        else      -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .width(width)
            .height(72.dp)
            .background(containerColor)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text       = periodLabel,
            style      = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color      = primaryColor.copy(alpha = 0.75f),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text       = name,
            style      = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color      = primaryColor,
            maxLines   = 1,
            overflow   = TextOverflow.Ellipsis,
            textAlign  = TextAlign.Center,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text     = lesson.startTime?.format(timeFmt) ?: "–",
            fontSize = 9.sp,
            color    = secondaryColor,
            maxLines = 1,
        )
        Text(
            text     = lesson.endTime?.format(timeFmt).orEmpty(),
            fontSize = 9.sp,
            color    = secondaryColor,
            maxLines = 1,
        )
    }
}

private fun lessonShortName(lesson: Lesson): String {
    lesson.subject?.shortName?.takeIf { it.isNotBlank() }?.let { return it }
    lesson.subject?.name?.takeIf { it.isNotBlank() }?.let { return it.take(4) }
    lesson.curriculum?.takeIf { it.isNotBlank() }?.let { return it.take(4) }
    return "?"
}

@Composable
internal fun GradesCard(
    state: GradesOverviewState,
    onGoToGrades: (() -> Unit)?,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
    onRetry: () -> Unit,
    onGradeClick: ((EduGrade) -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    OverviewCard {
        Column(modifier = Modifier.animateContentSize(tween(250))) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .let { m ->
                        val grades = (state as? GradesOverviewState.Success)?.recentGrades
                        if (grades != null && grades.size > GRADES_COLLAPSED_COUNT)
                            m.clickable { haptics.virtualKey(); expanded = !expanded }
                        else m
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text       = stringResource(R.string.overview_recent_grades),
                        style      = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                val grades = (state as? GradesOverviewState.Success)?.recentGrades
                if (grades != null && grades.size > GRADES_COLLAPSED_COUNT) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when (state) {
                is GradesOverviewState.Loading -> repeat(3) { GradeRowSkeleton() }
                is GradesOverviewState.Unavailable -> {
                    ErrorMessageBanner(text = stringResource(R.string.overview_no_grades))
                    RetryButton(onRetry = onRetry)
                }
                is GradesOverviewState.OfflineNoCache -> {
                    ErrorMessageBanner(text = stringResource(R.string.offline_no_cache_short))
                    RetryButton(onRetry = onRetry)
                }
                is GradesOverviewState.Success -> {
                    if (state.recentGrades.isEmpty()) {
                        Text(
                            text  = stringResource(R.string.overview_no_grades),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val visible = if (expanded) state.recentGrades else state.recentGrades.take(GRADES_COLLAPSED_COUNT)
                        visible.forEachIndexed { index, grade ->
                            GradeRow(
                                grade = grade,
                                onClick = onGradeClick?.let { click -> { click(grade) } },
                            )
                            if (index < visible.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }
                        val hiddenCount = state.recentGrades.size - GRADES_COLLAPSED_COUNT
                        if (hiddenCount > 0 || onGoToGrades != null) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (hiddenCount > 0) {
                                    TextButton(
                                        onClick = { haptics.virtualKey(); expanded = !expanded },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text  = if (expanded) stringResource(R.string.overview_show_less)
                                                    else stringResource(R.string.overview_grades_more, hiddenCount),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Icon(
                                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.width(0.dp))
                                }
                                if (onGoToGrades != null) {
                                    TextButton(
                                        onClick = { haptics.virtualKey(); onGoToGrades() },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text  = stringResource(R.string.overview_see_grades),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun GradeRow(grade: EduGrade, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val isScoreGrade = grade.isScoreGrade
        val scorePercent = grade.percent?.takeIf { !it.isInfinite() && !it.isNaN() }
        val gradeText = when {
            isScoreGrade && scorePercent != null -> "${"%.0f".format(scorePercent)}%"
            else -> when (val v = grade.gradeN) {
                is Double -> if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
                is String -> v
                else      -> "–"
            }
        }
        val numericValue = (grade.gradeN as? Double)
        val bubbleColor = when {
            isScoreGrade && scorePercent != null -> gradeColorForPercent(scorePercent)
            isScoreGrade -> MaterialTheme.colorScheme.primary
            numericValue != null -> gradeColor(numericValue)
            else -> MaterialTheme.colorScheme.secondary
        }

        Surface(
            shape    = CircleShape,
            color    = bubbleColor.copy(alpha = 0.15f),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text       = gradeText,
                    style      = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color      = bubbleColor,
                    fontSize   = if (gradeText.length > 2) 10.sp else 13.sp,
                    maxLines   = 1,
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = grade.subjectName ?: stringResource(R.string.grades_unknown_subject),
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
            )
            if (grade.title.isNotBlank()) {
                Text(
                    text     = grade.title,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text  = grade.date.toLocalDate().format(dateFmt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun HomeworkCard(
    items: List<com.wiffles.edupage.data.HomeworkItem>,
    onHomework: (() -> Unit)?,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
) {
    OverviewCard {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { m -> if (onHomework != null) m.clip(RoundedCornerShape(12.dp)).clickable { haptics.virtualKey(); onHomework() } else m },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.overview_my_homework),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (onHomework != null) {
                    FilledTonalIconButton(
                        onClick = { haptics.virtualKey(); onHomework() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.overview_action_homework),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val pendingHomework = items
                .filter { !it.done }
                .sortedBy { it.date }

            if (pendingHomework.isEmpty()) {
                Text(
                    text = stringResource(R.string.overview_no_homework),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                pendingHomework.take(3).forEach { item ->
                    HomeworkOverviewRow(item = item)
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = { haptics.virtualKey(); onHomework?.invoke() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.overview_see_homework),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkOverviewRow(item: com.wiffles.edupage.data.HomeworkItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PastelIcon(
            icon = Icons.AutoMirrored.Filled.Assignment,
            key = item.subject.ifBlank { item.title },
            containerSize = 40.dp,
            iconSize = 20.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subject.isNotBlank()) {
                Text(
                    text = item.subject,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = formatOverviewDate(item.date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatOverviewDate(iso: String): String {
    return try {
        java.time.LocalDate.parse(iso).format(dateFmt)
    } catch (e: Exception) {
        iso
    }
}

@Composable
internal fun MessagesCard(
    state: MessagesOverviewState,
    onGoToMessages: (() -> Unit)?,
    onOpenMessage: ((TimelineEvent) -> Unit)? = null,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
    onRetry: () -> Unit,
) {
    OverviewCard {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { m -> if (onGoToMessages != null) m.clip(RoundedCornerShape(12.dp)).clickable { haptics.virtualKey(); onGoToMessages() } else m },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val unread = (state as? MessagesOverviewState.Success)?.unreadCount ?: 0
                    BadgedBox(
                        badge = {
                            if (unread > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor   = MaterialTheme.colorScheme.onError,
                                ) {
                                    Text(
                                        text  = if (unread > 99) "99+" else unread.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MailOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text       = stringResource(R.string.overview_recent_messages),
                        style      = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (onGoToMessages != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when (state) {
                is MessagesOverviewState.Loading -> repeat(3) { MessageRowSkeleton() }
                is MessagesOverviewState.Unavailable -> {
                    ErrorMessageBanner(text = stringResource(R.string.overview_no_messages))
                    RetryButton(onRetry = onRetry)
                }
                is MessagesOverviewState.OfflineNoCache -> {
                    ErrorMessageBanner(text = stringResource(R.string.offline_no_cache_short))
                    RetryButton(onRetry = onRetry)
                }
                is MessagesOverviewState.Success -> {
                    if (state.recentMessages.isEmpty()) {
                        Text(
                            text  = stringResource(R.string.overview_no_messages),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.recentMessages.forEachIndexed { index, event ->
                            MessageRow(
                                event = event,
                                onOpen = onOpenMessage?.let { open ->
                                    { haptics.virtualKey(); open(event) }
                                },
                            )
                            if (index < state.recentMessages.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }
                        if (onGoToMessages != null) {
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { haptics.virtualKey(); onGoToMessages() },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text  = stringResource(R.string.overview_see_messages),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun MessageRow(event: TimelineEvent, onOpen: (() -> Unit)? = null) {
    val typeInfo = messageTypeInfoFor(event.type)
    val typeLabel = stringResource(typeInfo.labelRes)
    val unknownSender = stringResource(R.string.messages_unknown_sender)
    val author = (event.authorName?.cleanEdupageMentions().orEmpty()).ifBlank { unknownSender }
    val preview = (event.title ?: event.text)
        ?.replace(Regex("<[^>]+>"), "")
        ?.cleanEdupageMentions()
        ?.take(80)
        ?.takeIf { it.isNotBlank() }
    val clickable = onOpen != null && event.timelineId > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (clickable) Modifier.clickable { onOpen?.invoke() } else Modifier)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PastelIcon(
            icon = typeInfo.icon,
            key = "message-type:${typeInfo.labelRes}",
            containerSize = 40.dp,
            iconSize = 20.dp,
            shape = expressiveMessageShapeFor(messageCategoryShapeIndex(typeInfo.labelRes)),
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text       = author,
                    style      = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis,
                    modifier   = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                event.timestamp?.let {
                    Text(
                        text  = it.toLocalDate().format(dateFmt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (preview != null) {
                Text(
                    text     = preview,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun MealsCard(
    state: MealsOverviewState,
    onGoToMeals: (() -> Unit)?,
    haptics: com.wiffles.edupage.ui.util.AppHaptics,
    onRetry: () -> Unit,
) {
    OverviewCard {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { m -> if (onGoToMeals != null) m.clip(RoundedCornerShape(12.dp)).clickable { haptics.virtualKey(); onGoToMeals() } else m },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Restaurant,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text       = stringResource(R.string.overview_today_meals),
                        style      = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (onGoToMeals != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when (state) {
                is MealsOverviewState.Loading -> {
                    repeat(2) { MealCardRowSkeleton() }
                }
                is MealsOverviewState.Unavailable -> {
                    ErrorMessageBanner(text = stringResource(R.string.overview_no_meals))
                    RetryButton(onRetry = onRetry)
                }
                is MealsOverviewState.OfflineNoCache -> {
                    ErrorMessageBanner(text = stringResource(R.string.offline_no_cache_short))
                    RetryButton(onRetry = onRetry)
                }
                is MealsOverviewState.Success -> {
                    if (state.meals.isEmpty()) {
                        Text(
                            text  = stringResource(R.string.overview_no_meals),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val visibleMeals = state.meals.take(3)
                        visibleMeals.forEachIndexed { index, meal ->
                            MealsCardRow(meal = meal)
                            if (index < visibleMeals.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }
                        if (onGoToMeals != null) {
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { haptics.virtualKey(); onGoToMeals() },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text  = stringResource(R.string.overview_see_meals),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun MealsCardRow(meal: Meal) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PastelIcon(
            icon = Icons.Default.Restaurant,
            key = meal.name,
            containerSize = 40.dp,
            iconSize = 20.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = meal.name,
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines   = 2,
                overflow   = TextOverflow.Ellipsis,
            )
            val details = buildList {
                meal.weight?.let { add(it) }
                meal.allergens?.let { add("A: ${it.joinToString(", ")}") }
            }.joinToString(" · ")
            if (details.isNotBlank()) {
                Text(
                    text     = details,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MealCardRowSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(14.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        RoundedCornerShape(4.dp),
                    ),
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(10.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        RoundedCornerShape(4.dp),
                    ),
            )
        }
    }
}

@Composable
internal fun AiStudyCard(
    onQuiz: (() -> Unit)?,
    onFlashcards: (() -> Unit)?,
    onChat: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        CardSectionHeader(
            title = stringResource(R.string.overview_ai_study),
            icon  = Icons.Rounded.AutoAwesome,
        )
        Spacer(Modifier.height(4.dp))

        RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
            if (onQuiz != null) {
                FeatureCard(
                    title = stringResource(R.string.quiz_title),
                    description = stringResource(R.string.overview_ai_quiz_desc),
                    icon  = Icons.Rounded.Quiz,
                    onClick = onQuiz,
                )
            }
            if (onFlashcards != null) {
                FeatureCard(
                    title = stringResource(R.string.flash_title),
                    description = stringResource(R.string.overview_ai_flashcards_desc),
                    icon  = Icons.Rounded.Style,
                    onClick = onFlashcards,
                )
            }
            if (onChat != null) {
                FeatureCard(
                    title = stringResource(R.string.chat_title),
                    description = stringResource(R.string.overview_ai_chat_desc),
                    icon  = Icons.Rounded.Psychology,
                    onClick = onChat,
                )
            }
        }
    }
}

@Composable
internal fun ScaledOverviewWidget(scale: Float, content: @Composable () -> Unit) {
    if (scale == 1f) {
        content()
        return
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density * scale,
            fontScale = density.fontScale,
        )
    ) {
        content()
    }
}

@Composable
internal fun QuickActionsCard(
    onCompose:   (() -> Unit)?,
    onTimetable: (() -> Unit)?,
    onGrades:    (() -> Unit)?,
    onMeals:     (() -> Unit)?,
    onHomework:  (() -> Unit)?,
    onEvents:    (() -> Unit)? = null,
    onNews:      (() -> Unit)? = null,
    onPhotos:    (() -> Unit)? = null,
    onDms:       (() -> Unit)? = null,
    onCurriculum: (() -> Unit)? = null,
    enabled:     Set<OverviewQuickAction> = OverviewQuickAction.entries.toSet(),
    haptics:     com.wiffles.edupage.ui.util.AppHaptics,
) {
    val actions = buildList {
        fun add(
            action: OverviewQuickAction,
            title: String,
            icon: ImageVector,
            onClick: (() -> Unit)?,
        ) {
            if (action in enabled && onClick != null) {
                add(QuickAction(title, icon, onClick))
            }
        }

        add(OverviewQuickAction.COMPOSE, stringResource(R.string.overview_action_compose), Icons.Default.Edit, onCompose)
        add(OverviewQuickAction.HOMEWORK, stringResource(R.string.overview_action_homework), Icons.AutoMirrored.Filled.Assignment, onHomework)
        add(OverviewQuickAction.TIMETABLE, stringResource(R.string.overview_action_timetable), Icons.Default.DateRange, onTimetable)
        add(OverviewQuickAction.GRADES, stringResource(R.string.overview_action_grades), Icons.Default.Star, onGrades)
        add(OverviewQuickAction.EVENTS, stringResource(R.string.overview_action_events), Icons.Default.Event, onEvents)
        add(OverviewQuickAction.NEWS, stringResource(R.string.overview_action_news), Icons.Rounded.Newspaper, onNews)
        add(OverviewQuickAction.PHOTOS, stringResource(R.string.overview_action_photos), Icons.Rounded.PhotoLibrary, onPhotos)
        add(OverviewQuickAction.DMS, stringResource(R.string.overview_action_dms), Icons.Rounded.Forum, onDms)
        add(OverviewQuickAction.CURRICULUM, stringResource(R.string.overview_action_curriculum), Icons.Rounded.MenuBook, onCurriculum)
        add(OverviewQuickAction.MEALS, stringResource(R.string.meals_action_meals), Icons.Default.Restaurant, onMeals)
    }

    // Removing every action would leave a header over an empty card; hide it instead.
    if (actions.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        CardSectionHeader(
            title = stringResource(R.string.overview_quick_actions),
            icon  = Icons.AutoMirrored.Filled.Assignment,
        )
        Spacer(Modifier.height(4.dp))

        // A connected button group: the first and last rows keep the large outer
        // radius, the ones between them get a small inner radius, so the separate
        // actions read as one expressive control instead of a stack of cards.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            actions.forEachIndexed { index, action ->
                FeatureCard(
                    title = action.title,
                    icon  = action.icon,
                    onClick = action.onClick,
                    shape = buttonGroupShape(index, actions.size),
                )
            }
        }
    }
}

private data class QuickAction(
    val title: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

private const val TIMETABLE_COLLAPSED_COUNT = 4
private const val GRADES_COLLAPSED_COUNT    = 3
private const val EVENTS_VISIBLE_COUNT      = 4

/**
 * School events ("akcie") — trips, excursions, holidays, parents' evenings — listed next to the
 * timetable, where they actually matter. They come from the cached window the data warmer keeps,
 * so they show instantly and offline.
 */
@Composable
internal fun EventsCard(
    state: EventsOverviewState,
    onRetry: () -> Unit,
    onOpenEvents: (() -> Unit)? = null,
    onEventClick: ((EduEvent) -> Unit)? = null,
) {
    OverviewCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    CardSectionHeader(
                        title = stringResource(R.string.overview_events),
                        icon  = Icons.Default.Event,
                    )
                }
                if (onOpenEvents != null) {
                    TextButton(onClick = onOpenEvents) {
                        Text(stringResource(R.string.overview_see_all))
                    }
                }
            }
            when (state) {
                is EventsOverviewState.Loading -> {
                    repeat(2) { CompactLessonRowSkeleton() }
                }
                is EventsOverviewState.Unavailable -> {
                    ErrorMessageBanner(text = stringResource(R.string.overview_error_events))
                    RetryButton(onRetry = onRetry)
                }
                is EventsOverviewState.OfflineNoCache -> {
                    ErrorMessageBanner(text = stringResource(R.string.offline_no_cache_short))
                    RetryButton(onRetry = onRetry)
                }
                is EventsOverviewState.Success -> {
                    val shown = state.upcoming.take(EVENTS_VISIBLE_COUNT)
                    if (shown.isEmpty()) {
                        Text(
                            text  = stringResource(R.string.overview_events_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        shown.forEach { event ->
                            EventRow(event) { onEventClick?.invoke(event) }
                        }
                        val hidden = state.upcoming.size - shown.size
                        if (hidden > 0) {
                            Text(
                                text  = stringResource(R.string.overview_events_more, hidden),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
internal fun OverviewCard(content: @Composable () -> Unit) {
    RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ExpressiveCardShape,
            color = MaterialTheme.colorScheme.surfaceBright,
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun CardSectionHeader(title: String, icon: ImageVector) {
    SectionLabel(
        text = title,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        startPadding = 0.dp,
        topPadding = 0.dp,
    )
}

@Composable
private fun gradeColor(grade: Double): Color = when {
    grade <= 1.0 -> MaterialTheme.colorScheme.tertiary
    grade <= 2.0 -> MaterialTheme.colorScheme.primary
    grade <= 3.0 -> MaterialTheme.colorScheme.secondary
    grade <= 4.0 -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
    else         -> MaterialTheme.colorScheme.error
}

/** Colour a percentage score by the same bands a 1–5 classification would fall into. */
@Composable
private fun gradeColorForPercent(percent: Double): Color = when {
    percent >= 90.0 -> MaterialTheme.colorScheme.tertiary
    percent >= 75.0 -> MaterialTheme.colorScheme.primary
    percent >= 50.0 -> MaterialTheme.colorScheme.secondary
    percent >= 30.0 -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
    else            -> MaterialTheme.colorScheme.error
}

@Composable
private fun NextStartsGroup(
    lessons: List<Lesson>,
    currentTime: LocalTime,
    showSeconds: Boolean,
) {
    // One connected list group (Material 3 Expressive button-group shapes) instead of a single
    // pill: the next lesson is emphasised, the following ones join it as segments.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        lessons.forEachIndexed { index, lesson ->
            val start = lesson.startTime ?: return@forEachIndexed
            val secondsTo = Duration.between(currentTime, start).toSeconds()
            val first = index == 0
            Surface(
                shape = buttonGroupShape(
                    index = index,
                    count = lessons.size,
                    outerRadius = 20.dp,
                    innerRadius = 12.dp,
                ),
                color = if (first) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(
                        imageVector = if (first) Icons.Rounded.Notifications else Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (first) MaterialTheme.colorScheme.onPrimaryContainer
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.overview_next_starts_in,
                            getDisplayName(lesson),
                            formatTimeLeft(secondsTo, showSeconds),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (first) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (first) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun formatTimeLeft(seconds: Long, showSeconds: Boolean): String = when {
    seconds < 0 -> ""
    !showSeconds -> formatWholeMinutes(seconds / 60)
    else -> {
        val m = seconds / 60
        val s = seconds % 60
        when {
            m < 1 -> "${s}s"
            m < 60 -> "${m}m ${s}s"
            s == 0L && m % 60 == 0L -> "${m / 60}h"
            m % 60 == 0L -> "${m / 60}h ${s}s"
            else -> "${m / 60}h ${m % 60}m ${s}s"
        }
    }
}

private fun formatWholeMinutes(minutes: Long): String = when {
    minutes < 1 -> "<1m"
    minutes < 60 -> "${minutes}m"
    minutes % 60 == 0L -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

@Preview(name = "Overview – Light", showBackground = true)
@Preview(name = "Overview – Dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OverviewScreenPreview() {
    Edupage2Theme {
        OverviewScreen(bottomPadding = PaddingValues())
    }
}

@Composable
private fun getDisplayName(lesson: Lesson): String {
    return when {

        lesson.isEvent && !lesson.curriculum.isNullOrBlank() -> lesson.curriculum!!

        else -> {
            val subjectName = lesson.subject?.name
            when {
                subjectName != null && subjectName.isNotBlank() &&
                !subjectName.equals("unknown", ignoreCase = true) &&
                !subjectName.equals("undefined", ignoreCase = true) -> subjectName

                !lesson.curriculum.isNullOrBlank() -> lesson.curriculum!!

                else -> stringResource(R.string.timetable_unknown_subject)
            }
        }
    }
}

