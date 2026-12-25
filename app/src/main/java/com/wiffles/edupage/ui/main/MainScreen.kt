package com.wiffles.edupage.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import com.wiffles.edupage.network.UpdateCenter
import com.wiffles.edupage.ui.update.UpdateAvailableSheet
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.wiffles.edupage.MainActivity
import com.wiffles.edupage.R
import com.wiffles.edupage.data.AccountEvents
import androidx.hilt.navigation.compose.hiltViewModel
import com.wiffles.edupage.notification.DeepLinkHelper
import com.wiffles.edupage.ui.about.AboutScreen
import com.wiffles.edupage.ui.announcements.AnnouncementSheetHost
import com.wiffles.edupage.ui.grades.GradesScreen
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.cards.SettingsNavigationRow
import com.wiffles.edupage.ui.core.navigation.ExpressiveNavItem
import com.wiffles.edupage.ui.core.navigation.ExpressiveNavigationBar
import com.wiffles.edupage.ui.core.navigation.FloatingNavItem
import com.wiffles.edupage.ui.core.navigation.FloatingNavigationBar
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.homework.LocalHomeworkScreen
import com.wiffles.edupage.ui.messages.MessagesScreen
import com.wiffles.edupage.ui.events.EventDetailSheet
import com.wiffles.edupage.ui.events.EventsScreen
import com.wiffles.edupage.ui.overview.OverviewWidgetEditorScreen
import com.edupage.api.model.EduEvent
import com.wiffles.edupage.ui.modifiers.OverlayTransition
import com.wiffles.edupage.ui.modifiers.progressiveBottomBlur
import com.wiffles.edupage.ui.transitions.ScreenSurface
import com.wiffles.edupage.ui.transitions.rememberBackToHomeState
import com.wiffles.edupage.ui.overview.OverviewScreen
import com.wiffles.edupage.ui.meals.MealsScreen
import com.wiffles.edupage.ui.overview.OverviewViewModel
import com.wiffles.edupage.ui.settings.SettingsScreen
import com.wiffles.edupage.ui.settings.SettingsViewModel
import com.wiffles.edupage.ui.settings.developer.DeveloperOptionsScreen
import com.wiffles.edupage.ui.theme.Edupage2Theme
import com.wiffles.edupage.ui.timetable.TimetableScreen
import com.wiffles.edupage.ui.util.ConnectivityObserver
import com.wiffles.edupage.ui.util.rememberAppHaptics
import com.wiffles.edupage.util.StartupTrace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class TabItem(
    val labelRes: Int,
    val icon: ImageVector,
)

private fun tabList(mealsEnabled: Boolean): List<TabItem> = buildList {
    add(TabItem(R.string.tab_overview,  Icons.Rounded.Home))
    add(TabItem(R.string.tab_messages,  Icons.Rounded.Email))
    add(TabItem(R.string.tab_timetable, Icons.Rounded.DateRange))
    add(TabItem(R.string.tab_grades,    Icons.Rounded.Star))
    if (mealsEnabled) {
        add(TabItem(R.string.tab_meals,     Icons.Rounded.Restaurant))
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onLogout: () -> Unit, onSwitchAccount: () -> Unit = {}) {
    val haptics       = rememberAppHaptics()
    val scope         = rememberCoroutineScope()
    // Only the preferences the shell actually draws with are read here. The settings ViewModel
    // has a large dependency graph and is built when settings is opened, not on the way to the
    // first frame.
    val shellVm: ShellViewModel = hiltViewModel()
    StartupTrace.mark("shell vm")
    val mealsEnabled by shellVm.mealsEnabled.collectAsState()
    val aiStudyEnabled by shellVm.aiQuizEnabled.collectAsState()
    val defaultTabPref by shellVm.defaultTab.collectAsState()
    val experimentalUi by shellVm.experimentalUi.collectAsState()
    val bottomBarBlurEnabled by shellVm.bottomBarBlurEnabled.collectAsState()
    val bottomBlurAvailable = com.wiffles.edupage.ui.modifiers.rememberProgressiveBlurAvailable()
    val prepareEnabled by shellVm.prepareEnabled.collectAsState()
    val tabs = tabList(mealsEnabled)
    val pagerState = rememberPagerState(initialPage = defaultTabPref.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))) { tabs.size }
    // The bar highlights the tapped destination on the same frame as the tap. Waiting for
    // pagerState.currentPage would only update after the target page has been composed, which
    // is what made switching tabs feel like it lagged behind the finger.
    var selectedTab by remember { mutableIntStateOf(pagerState.currentPage) }
    val activity = LocalContext.current as? android.app.Activity
    // Pre-composing the neighbouring page makes the next tab tap instant, but doing it on the
    // very first frame would put that cost on the startup path. Enable it once the shell is up.
    var preloadNeighborTabs by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        StartupTrace.mark("first frame")
        // The shell with cached content is on screen now. Marking it tells both the system and
        // `adb shell am start -W` where the app actually finished, instead of stopping at the
        // first frame (which is just the theme window).
        activity?.reportFullyDrawn()
        StartupTrace.mark("reported fully drawn")
        preloadNeighborTabs = true
    }
    StartupTrace.mark("main screen compose")
    // Grades are loaded by their own view model the first time the tab is opened.
    // Creating it here made it fetch grades during startup while the overview was
    // already fetching the same data, doubling the work on the critical path.
    val overviewVm: OverviewViewModel = hiltViewModel()
    StartupTrace.mark("overview vm")
    val messagesVm: com.wiffles.edupage.ui.messages.MessagesViewModel = hiltViewModel()
    StartupTrace.mark("messages vm")
    val unreadMessages by messagesVm.unreadCount.collectAsState()
    val eventsState by overviewVm.eventsState.collectAsState()
    val isOnline by ConnectivityObserver.isOnline.collectAsState()

    LaunchedEffect(pagerState) {
        // Coming back to Overview used to force a full network reload every single
        // time, which made tab switches feel heavy and flashed the progress bar. The
        // view model already refreshes on its own interval, so only nudge it when the
        // data is genuinely old.
        var lastNudge = System.currentTimeMillis()
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                selectedTab = page
                // Real visibility, not pre-composition: only fetch the timeline once the
                // Messages tab is actually the current page.
                if (page == 1) messagesVm.onScreenVisible()
                val now = System.currentTimeMillis()
                if (page == 0 && now - lastNudge > 90_000L) {
                    lastNudge = now
                    overviewVm.refresh()
                }
            }
    }

    LaunchedEffect(mealsEnabled, pagerState) {
        if (pagerState.currentPage >= tabs.size) {
            pagerState.requestScrollToPage((tabs.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(Unit) {
        AccountEvents.parentSwitched.collect {
            overviewVm.refresh()
            messagesVm.refresh()
        }
    }

    var deepLinkDetail by remember { mutableStateOf<DeepLinkHelper.DeepLinkInfo?>(null) }

    var showAbout    by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showDeveloperOptions by remember { mutableStateOf(false) }
    var showHomework by remember { mutableStateOf(false) }
    var showAssignments by remember { mutableStateOf(false) }
    var showAbsences by remember { mutableStateOf(false) }
    var showCurriculum by remember { mutableStateOf(false) }
    var showCloud by remember { mutableStateOf(false) }
    var showAiQuiz by remember { mutableStateOf(false) }
    var showAiFlashcards by remember { mutableStateOf(false) }
    var showAiChat by remember { mutableStateOf(false) }
    var showEvents by remember { mutableStateOf(false) }
    var showDms by remember { mutableStateOf(false) }
    var showNews by remember { mutableStateOf(false) }
    var showPhotos by remember { mutableStateOf(false) }
    var showWidgetEditor by remember { mutableStateOf(false) }
    var pendingEvent by remember { mutableStateOf<EduEvent?>(null) }
    var pendingQuizId by remember { mutableStateOf<String?>(null) }
    var timetableWeekMode by remember { mutableStateOf(false) }

    suspend fun consumePendingDeepLink() {
        val deepLinkInfo = MainActivity.pendingDeepLinkInfo ?: return
        MainActivity.pendingDeepLinkInfo = null
        val targetPage = when (deepLinkInfo.target) {
            DeepLinkHelper.TARGET_OVERVIEW -> 0
            DeepLinkHelper.TARGET_MESSAGES -> 1
            DeepLinkHelper.TARGET_TIMETABLE -> 2
            DeepLinkHelper.TARGET_GRADES -> 3
            DeepLinkHelper.TARGET_MEALS -> tabs.indexOfFirst {
                it.labelRes == R.string.tab_meals
            }.takeIf { it >= 0 }
            else -> null
        }

        if (targetPage != null) {
            selectedTab = targetPage
            pagerState.requestScrollToPage(targetPage)
        }
        if (deepLinkInfo.target == DeepLinkHelper.TARGET_HOMEWORK) {
            showHomework = true
        }

        if (deepLinkInfo.timelineId > 0) {
            // MessagesScreen resolves the group and decides how to mark it read. Doing it
            // here would bypass the consent sheet for important messages before the
            // timeline is even loaded.
            messagesVm.requestOpenMessage(deepLinkInfo.timelineId)
        } else if (deepLinkInfo.target == DeepLinkHelper.TARGET_MESSAGES) {
            // Summary notifications carry no timeline id. The Messages tab is already selected,
            // so land on the real inbox instead of a dead-end preview sheet.
        } else if (!deepLinkInfo.detailTitle.isNullOrBlank()) {
            deepLinkDetail = deepLinkInfo
        }
    }

    LaunchedEffect(Unit) {
        consumePendingDeepLink()
    }

    val bootUpdate = UpdateCenter.pending.collectAsState().value
    if (bootUpdate != null) {
        BootUpdateSheet(bootUpdate)
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                scope.launch { consumePendingDeepLink() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val goToSettings: () -> Unit = { showSettings = true }
    val onOpenAssignments: () -> Unit = {
        showSettings = false
        showAssignments = true
    }
    val onOpenAbsences: () -> Unit = {
        showSettings = false
        showAbsences = true
    }
    val onOpenCurriculum: () -> Unit = {
        showSettings = false
        showCurriculum = true
    }
    val onOpenCloud: () -> Unit = {
        showSettings = false
        showCloud = true
    }

    var showAccountSwitcher by remember { mutableStateOf(false) }

    fun closeAllOverlays() {
        showAbout = false
        showSettings = false
        showDeveloperOptions = false
        showHomework = false
        showAssignments = false
        showAbsences = false
        showCurriculum = false
        showCloud = false
        showEvents = false
        showDms = false
        showNews = false
        showPhotos = false
        showWidgetEditor = false
        pendingEvent = null
    }

    fun goToTab(index: Int) {
        if (index == selectedTab && pagerState.currentPage == index) return
        selectedTab = index
        haptics.tick()
        closeAllOverlays()
        // Bottom navigation switches destinations instantly, like Material's own bars. Animating
        // the pager would compose every tab in between, and each of those builds a whole screen
        // and its view models, which shows up as a long stutter before the target tab appears.
        // requestScrollToPage is non-suspending, so the jump is requested inside the tap itself
        // instead of waiting for the next dispatched coroutine.
        pagerState.requestScrollToPage(index)
    }

    val anyOverlayOpen = showAbout || showSettings || showDeveloperOptions || showHomework ||
        showAssignments || showAbsences || showCurriculum || showCloud || showAiQuiz || showAiFlashcards || showAiChat ||
        showEvents || showWidgetEditor || showDms || showNews || showPhotos || pendingEvent != null
    val backEnabled = anyOverlayOpen || pagerState.currentPage != 0

    // Admin announcements are a modal sheet too, so only present one when no
    // other sheet/dialog owns the screen. Fetching still happens in the host.
    AnnouncementSheetHost(
        enabled = bootUpdate == null &&
            !anyOverlayOpen &&
            deepLinkDetail == null &&
            !showAccountSwitcher,
    )

    deepLinkDetail?.let { detail ->
        DeepLinkSheet(
            detail = detail,
            onDismiss = { deepLinkDetail = null },
        )
    }

    if (showAccountSwitcher) {
        AccountSwitcherSheet(
            onDismiss = { showAccountSwitcher = false },
            onAddAccount = {
                showAccountSwitcher = false
                onLogout()
            },
        )
    }

    // One system back gesture drives the topmost page's back-to-home transition. The shared state
    // is seeked by every visible page; only the one on top receives the commit.
    val back = rememberBackToHomeState(
        enabled = backEnabled,
        onBack = {
            when {
                showAiQuiz   -> showAiQuiz = false
                showAiFlashcards -> showAiFlashcards = false
                showAiChat   -> showAiChat = false
                showAbout    -> showAbout = false
                showDeveloperOptions -> showDeveloperOptions = false
                showHomework -> showHomework = false
                showAssignments -> showAssignments = false
                showAbsences -> showAbsences = false
                showCurriculum -> showCurriculum = false
                showCloud -> showCloud = false
                showEvents -> { showEvents = false; pendingEvent = null }
                showDms -> showDms = false
                showNews -> showNews = false
                showPhotos -> showPhotos = false
                showWidgetEditor -> showWidgetEditor = false
                showSettings -> showSettings = false
                else         -> goToTab(0)
            }
        },
    )


    val overlayPadding = remember { mutableStateOf(PaddingValues(0.dp)) }

    // Let the bottom bar finish hiding before Settings takes over the screen. Without this the
    // page appears instantly on top of the still-collapsing bar, which reads as a snap.
    var settingsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        if (showSettings) {
            delay(200)
            settingsVisible = true
        } else {
            settingsVisible = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                AnimatedVisibility(
                    visible = !anyOverlayOpen && !experimentalUi,
                    enter = expandVertically(
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Bottom,
                    ) + fadeIn(tween(durationMillis = 200)),
                    exit = shrinkVertically(
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom,
                    ) + fadeOut(tween(durationMillis = 160)),
                ) {
                    val navItems = remember(tabs, unreadMessages) {
                        tabs.mapIndexed { index, item ->
                            ExpressiveNavItem(
                                labelRes = item.labelRes,
                                icon = item.icon,
                                badgeCount = if (index == 1) unreadMessages else 0,
                            )
                        }
                    }
                    ExpressiveNavigationBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { goToTab(it) },
                    )
                }
            }
        ) { innerPadding ->
            SideEffect { overlayPadding.value = innerPadding }

        // With the floating bar the content runs edge-to-edge behind it, so screens need extra
        // bottom padding to keep their last row reachable instead of hidden under the bar.
        val screenPadding = if (experimentalUi) {
            PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 88.dp,
            )
        } else {
            innerPadding
        }

        Box(Modifier.fillMaxSize()) {
            if (!isOnline) {
                OfflineBanner(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = innerPadding.calculateTopPadding()),
                    onRetry = { overviewVm.refresh(); messagesVm.refresh() }
                )
            }
            ScreenSurface {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (experimentalUi && bottomBarBlurEnabled && bottomBlurAvailable) {
                                Modifier.progressiveBottomBlur()
                            } else {
                                Modifier
                            }
                        ),
                    userScrollEnabled = !showAbout &&
                        !(tabs.getOrNull(pagerState.currentPage)?.labelRes == R.string.tab_timetable && timetableWeekMode),
                    beyondViewportPageCount = if (preloadNeighborTabs) 1 else 0,
                    key = { it },
                ) { page ->
                    when (tabs[page].labelRes) {
                        R.string.tab_overview -> {
                            OverviewScreen(
                                screenPadding,
                                viewModel       = overviewVm,
                                onSettings      = goToSettings,
                                onGoToMessages  = { goToTab(1) },
                                onOpenMessage   = { event ->
                                    if (event.type?.lowercase() == "chat") {
                                        // A chat digest is a direct message. MessagesScreen cannot
                                        // resolve it to a timeline group, so open the DM inbox.
                                        showDms = true
                                    } else {
                                        messagesVm.requestOpenMessage(event.timelineId)
                                        goToTab(1)
                                    }
                                },
                                onGoToTimetable = { goToTab(2) },
                                onGoToGrades    = { goToTab(3) },
                                onGoToMeals     = if (mealsEnabled) { { goToTab(4) } } else { null },
                                onHomework      = { showHomework = true },
                                aiStudyEnabled  = aiStudyEnabled,
                                onAiQuiz        = { showAiQuiz = true },
                                onAiFlashcards  = { showAiFlashcards = true },
                                onAiChat        = { showAiChat = true },
                                onDms           = { showDms = true },
                                onCurriculum    = { showCurriculum = true },
                                onOpenEvents    = { showEvents = true },
                                onOpenNews      = { showNews = true },
                                onOpenPhotos    = { showPhotos = true },
                                onOpenEvent     = { event -> pendingEvent = event },
                                mealsEnabled    = mealsEnabled,
                                prepareEnabled  = prepareEnabled,
                            )
                            StartupTrace.mark("overview composed")
                        }
                        R.string.tab_messages -> MessagesScreen(screenPadding)
                        R.string.tab_timetable -> TimetableScreen(
                            screenPadding,
                            onWeekModeChanged = { timetableWeekMode = it },
                        )
                        R.string.tab_grades -> GradesScreen(screenPadding)
                        R.string.tab_meals -> MealsScreen(screenPadding)
                    }
                }
            }

            val floatingItems = remember(tabs, unreadMessages) {
                tabs.mapIndexed { index, item ->
                    FloatingNavItem(
                        labelRes = item.labelRes,
                        icon = item.icon,
                        badgeCount = if (index == 1) unreadMessages else 0,
                    )
                }
            }
            AnimatedVisibility(
                visible = experimentalUi && !anyOverlayOpen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(2f),
                // Essentials' toolbar springs in from below and retreats the same way while the
                // incoming panel slides over the top, so the bar never blinks out mid-transition.
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    initialOffsetY = { it },
                ) + fadeIn(tween(durationMillis = 200)),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                    targetOffsetY = { it },
                ) + fadeOut(tween(durationMillis = 180)),
            ) {
                FloatingNavigationBar(
                    items = floatingItems,
                    selectedIndex = selectedTab,
                    onSelect = { goToTab(it) },
                )
            }

        }
    }

        // Every full-screen page is wrapped in the same back-to-home transition.
        Box(modifier = Modifier.fillMaxSize()) {
            OverlayTransition(
                back = back,
                visible = settingsVisible,
                animateAppear = true,
            ) {
                SettingsScreen(
                    bottomPadding = overlayPadding.value,
                    onLogout = onLogout,
                    onAbout = { showAbout = true },
                    onDeveloperOptions = { showDeveloperOptions = true },
                    onHomework = { showSettings = false; showHomework = true },
                    onAssignments = onOpenAssignments,
                    onAbsences = onOpenAbsences,
                    onCloud = onOpenCloud,
                    onOpenAiQuiz = { showAiQuiz = true },
                    onSwitchAccount = onSwitchAccount,
                    onEditWidgets = { showWidgetEditor = true },
                )
            }

            OverlayTransition(
                back = back,
                visible = showDeveloperOptions,
            ) {
                DeveloperOptionsScreen(
                    onBack = { showDeveloperOptions = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showAbout,
            ) {
                AboutScreen(
                    onBack = { showAbout = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showHomework,
            ) {
                LocalHomeworkScreen(
                    onBack = { showHomework = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showAssignments,
            ) {
                com.wiffles.edupage.ui.assignments.AssignmentsScreen(
                    onBack = { showAssignments = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showAbsences,
            ) {
                com.wiffles.edupage.ui.absences.AbsencesScreen(
                    onBack = { showAbsences = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showCurriculum,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.curriculum.CurriculumScreen(
                    onBack = { showCurriculum = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showCloud,
            ) {
                com.wiffles.edupage.ui.cloud.CloudFilesScreen(
                    onBack = { showCloud = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showEvents,
                animateAppear = true,
            ) {
                EventsScreen(
                    state = eventsState,
                    onBack = { showEvents = false },
                    onRetry = { overviewVm.refresh() },
                    initialEvent = pendingEvent,
                    onInitialEventConsumed = { pendingEvent = null },
                )
            }

            OverlayTransition(
                back = back,
                visible = showNews,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.news.NewsScreen(
                    onBack = { showNews = false },
                )
            }

            OverlayTransition(
                back = back,
                visible = showPhotos,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.photos.PhotoAlbumsScreen(
                    onBack = { showPhotos = false },
                )
            }

            OverlayTransition(
                back = back,
                visible = showWidgetEditor,
            ) {
                OverviewWidgetEditorScreen(
                    onBack = { showWidgetEditor = false },
                    viewModel = overviewVm,
                )
            }

            OverlayTransition(
                back = back,
                visible = showDms,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.dms.DmsScreen(
                    onBack = { showDms = false },
                )
            }

            OverlayTransition(
                back = back,
                visible = showAiQuiz,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.quiz.AiQuizScreen(
                    onBack = { showAiQuiz = false; pendingQuizId = null },
                    initialQuizId = pendingQuizId,
                )
            }

            OverlayTransition(
                back = back,
                visible = showAiFlashcards,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.flashcards.AiFlashcardsScreen(
                    onBack = { showAiFlashcards = false }
                )
            }

            OverlayTransition(
                back = back,
                visible = showAiChat,
                animateAppear = true,
            ) {
                com.wiffles.edupage.ui.chat.AiChatScreen(
                    onBack = { showAiChat = false },
                    onOpenQuiz = { quizId ->
                        pendingQuizId = quizId
                        showAiChat = false
                        showAiQuiz = true
                    },
                )
            }

            // Tapping an event on the Overview card opens its details right there instead of
            // pushing the full Events screen first.
            pendingEvent?.let { event ->
                EventDetailSheet(event = event, onDismiss = { pendingEvent = null })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeepLinkSheet(
    detail: DeepLinkHelper.DeepLinkInfo,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = detail.detailTitle.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
            detail.notificationType?.let { type ->
                val label = when (type) {
                    DeepLinkHelper.NOTIFICATION_TYPE_GRADE -> "Grade"
                    DeepLinkHelper.NOTIFICATION_TYPE_MESSAGE -> "Message"
                    DeepLinkHelper.NOTIFICATION_TYPE_TIMETABLE -> "Timetable Change"
                    else -> ""
                }
                if (label.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            detail.detailText?.let { body ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                ) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            Button(
                onClick = {
                    haptics.virtualKey()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .height(56.dp),
            ) {
                Text(
                    text = stringResource(R.string.messages_detail_close),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountSwitcherSheet(    onDismiss: () -> Unit,
    onAddAccount: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val profiles by viewModel.profiles.collectAsState()
    val activeProfile by viewModel.activeProfile.collectAsState()
    val haptics = rememberAppHaptics()

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_section_accounts),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            RoundedCardContainer {
                if (profiles.isEmpty()) {
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_accounts_empty),
                        icon = Icons.Rounded.Person,
                        onClick = onAddAccount,
                    )
                } else {
                    profiles.forEach { profile ->
                        val isActive = profile.id == activeProfile?.id
                        SettingsNavigationRow(
                            title = "${profile.username}@${profile.subdomain}.edupage.org",
                            description = if (isActive) {
                                stringResource(R.string.settings_accounts_active)
                            } else {
                                stringResource(R.string.settings_accounts_switch)
                            },
                            icon = if (isActive) Icons.Rounded.Check else Icons.Rounded.Person,
                            onClick = {
                                haptics.virtualKey()
                                if (!isActive) viewModel.switchToAccount(profile.id)
                                onDismiss()
                            },
                            titleColor = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_accounts_add),
                        icon = Icons.Rounded.Person,
                        onClick = onAddAccount,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfflineBanner(modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceBright,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.offline_banner),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(stringResource(R.string.overview_retry))
            }
        }
    }
}

@Preview(name = "BottomNav – Light", showBackground = true, widthDp = 360)
@Preview(name = "BottomNav – Dark", showBackground = true, widthDp = 360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BottomNavPreview() {
    Edupage2Theme {
        ExpressiveNavigationBar(
            items = tabList(mealsEnabled = true).map { item ->
                ExpressiveNavItem(labelRes = item.labelRes, icon = item.icon)
            },
            selectedIndex = 0,
            onSelect = {},
        )
    }
}

@Composable
private fun BootUpdateSheet(info: com.wiffles.edupage.network.AppUpdateInfo) {
    // Built only while the update sheet is actually on screen, never on the startup path.
    val viewModel: SettingsViewModel = hiltViewModel()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    UpdateAvailableSheet(
        info = info,
        downloadProgress = downloadProgress,
        onDownload = { viewModel.downloadUpdate(info) },
        onSkip = { viewModel.skipUpdate(info.versionName) },
        onDismiss = { UpdateCenter.dismiss() },
    )
}
