package com.wiffles.edupage.ui.overview

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.Meal
import com.edupage.api.model.EduEvent
import com.edupage.api.model.EduEventKind
import com.edupage.api.model.TimelineEvent
import com.edupage.api.model.grades.EduGrade
import com.edupage.api.model.grades.Term
import com.edupage.api.model.timetable.Lesson
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.MessagesViewMode
import com.wiffles.edupage.data.OverviewWidget
import com.wiffles.edupage.data.OverviewWidgetConfig
import com.wiffles.edupage.data.OverviewWidgetLayout
import com.wiffles.edupage.data.OverviewQuickAction
import com.wiffles.edupage.data.SessionRepository
import com.wiffles.edupage.ui.widgets.WidgetUpdater
import com.wiffles.edupage.data.GradesCache
import com.wiffles.edupage.data.HomeworkItem
import com.wiffles.edupage.data.LocalHomeworkStore
import com.wiffles.edupage.data.TimetableCache
import com.wiffles.edupage.data.TimelineCache
import com.wiffles.edupage.ui.messages.isGradeType
import com.wiffles.edupage.ui.util.ConnectivityObserver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

sealed interface TimetableOverviewState {
    object Loading : TimetableOverviewState
    object Error : TimetableOverviewState

    /** Offline and this day was never downloaded — tell the user instead of showing an error. */
    object OfflineNoCache : TimetableOverviewState
    data class Success(
        val date: LocalDate,
        val lessons: List<Lesson>,

        val isNextDay: Boolean,
    ) : TimetableOverviewState
}

sealed interface GradesOverviewState {
    object Loading : GradesOverviewState
    object Unavailable : GradesOverviewState
    object OfflineNoCache : GradesOverviewState
    data class Success(val recentGrades: List<EduGrade>) : GradesOverviewState
}

sealed interface MessagesOverviewState {
    object Loading : MessagesOverviewState
    object Unavailable : MessagesOverviewState
    object OfflineNoCache : MessagesOverviewState
    data class Success(
        val recentMessages: List<TimelineEvent>,
        val unreadCount: Int,
    ) : MessagesOverviewState
}

sealed interface MealsOverviewState {
    object Loading : MealsOverviewState
    object Unavailable : MealsOverviewState
    object OfflineNoCache : MealsOverviewState
    data class Success(val meals: List<Meal>) : MealsOverviewState
}

sealed interface EventsOverviewState {
    object Loading : EventsOverviewState
    object Unavailable : EventsOverviewState
    object OfflineNoCache : EventsOverviewState

    data class Success(
        /** Not-yet-over events, soonest first; tests/exams stay out of this list. */
        val upcoming: List<EduEvent>,
        /** Every known non-exam event, used to badge the day the timetable card is showing. */
        val all: List<EduEvent>,
        /** Upcoming tests/exams, which the calendar widget shows beside school events. */
        val exams: List<EduEvent> = emptyList(),
    ) : EventsOverviewState {
        /** Events covering [date], including multi-day ones already under way. */
        fun on(date: LocalDate): List<EduEvent> = all.filter { it.covers(date) }

        /** Everything the calendar widget lists, exams included, soonest first. */
        val calendarItems: List<EduEvent>
            get() = (upcoming + exams)
                .distinctBy { it.id }
                .sortedWith(compareBy({ it.date }, { it.startTime ?: "" }, { it.name }))
    }
}

private val HIDDEN_TYPES = setOf(
    "h_timetable", "h_dailyplan", "h_clearplany", "h_pripravy",
    "h_clearcache", "h_cleardbi", "h_clearisicdata",
)

@HiltViewModel
class OverviewViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val gradesCache: GradesCache,
    private val timetableCache: TimetableCache,
    private val timelineCache: TimelineCache,
    private val prefs: AppPreferences,
    private val homeworkStore: LocalHomeworkStore,
    private val sessionRepository: SessionRepository,
    private val mealsCache: com.wiffles.edupage.data.MealsCache,
    private val eventsCache: com.wiffles.edupage.data.EventsCache,
) : ViewModel() {

    companion object {
        private const val TAG = "OverviewViewModel"
        private var hasRefreshedThisSession = false

        private const val EVENTS_BACK_DAYS = 30L
        private const val EVENTS_FORWARD_DAYS = 120L
    }

    private val _timetableState = MutableStateFlow<TimetableOverviewState>(TimetableOverviewState.Loading)
    val timetableState: StateFlow<TimetableOverviewState> = _timetableState.asStateFlow()

    private val _gradesState = MutableStateFlow<GradesOverviewState>(GradesOverviewState.Loading)
    val gradesState: StateFlow<GradesOverviewState> = _gradesState.asStateFlow()

    private val _messagesState = MutableStateFlow<MessagesOverviewState>(MessagesOverviewState.Loading)
    val messagesState: StateFlow<MessagesOverviewState> = _messagesState.asStateFlow()

    private val _mealsState = MutableStateFlow<MealsOverviewState>(MealsOverviewState.Loading)
    val mealsState: StateFlow<MealsOverviewState> = _mealsState.asStateFlow()

    private val _eventsState = MutableStateFlow<EventsOverviewState>(EventsOverviewState.Loading)
    val eventsState: StateFlow<EventsOverviewState> = _eventsState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _currentTime = MutableStateFlow(LocalTime.now())
    val currentTime: StateFlow<LocalTime> = _currentTime.asStateFlow()

    private val _showSeconds = MutableStateFlow(prefs.showSeconds)
    val showSeconds: StateFlow<Boolean> = _showSeconds.asStateFlow()

    /** Live experimental setting: compact horizontal period grid for the overview timetable. */
    val overviewTimetableRedesign: StateFlow<Boolean> = prefs.overviewTimetableRedesignFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.overviewTimetableRedesign)

    /** Live Overview widget order/presence/scale, edited by the full widget editor. */
    val widgetLayout: StateFlow<List<OverviewWidgetConfig>> = prefs.overviewWidgetLayoutFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.overviewWidgetLayout)

    /** Actions enabled in the Overview quick actions card. */
    val quickActions: StateFlow<Set<OverviewQuickAction>> = prefs.overviewQuickActionsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.overviewQuickActions)

    /** Moves the widget at [from] to [to]; used by hold-to-drag reordering in the editor. */
    fun reorderWidgets(from: Int, to: Int) {
        val layout = widgetLayout.value.toMutableList()
        if (from !in layout.indices || to !in layout.indices || from == to) return
        val item = layout.removeAt(from)
        layout.add(to, item)
        prefs.overviewWidgetLayout = layout
    }

    fun setWidgetScale(widget: OverviewWidget, scale: Float) {
        val layout = widgetLayout.value.map {
            if (it.widget == widget) it.copy(scale = scale) else it
        }
        prefs.overviewWidgetLayout = layout
    }

    /** Stores a per-widget option (e.g. the Upcoming widget's strip vs two-week grid). */
    fun setWidgetVariant(widget: OverviewWidget, variant: String?) {
        val layout = widgetLayout.value.map {
            if (it.widget == widget) it.copy(variant = variant) else it
        }
        prefs.overviewWidgetLayout = layout
    }

    fun setWidgetEnabled(widget: OverviewWidget, enabled: Boolean) {
        val layout = widgetLayout.value
        val present = layout.any { it.widget == widget }
        val next = when {
            enabled && !present -> layout + OverviewWidgetConfig(widget)
            !enabled && present -> layout.filterNot { it.widget == widget }
            else -> return
        }
        prefs.overviewWidgetLayout = next
    }

    fun resetWidgetLayout() {
        prefs.overviewWidgetLayout = OverviewWidgetLayout.DEFAULT
    }

    private val _homeworkItems = MutableStateFlow<List<HomeworkItem>>(emptyList())
    val homeworkItems: StateFlow<List<HomeworkItem>> = _homeworkItems.asStateFlow()

    fun refreshHomework() {
        _homeworkItems.value = homeworkStore.getAll()
    }

    /** Guards [seedHomeworkFromCache] so a manual refresh never re-adds deleted homework. */
    private var homeworkSeededFromCache = false

    /**
     * Seeds the homework store from the cached timeline once per process. The overview renders
     * cached messages straight away, so derived homework should be available at the same moment
     * instead of only after the messages fetch returns.
     */
    private fun seedHomeworkFromCache() {
        if (!homeworkSeededFromCache) {
            homeworkSeededFromCache = true
            if (homeworkStore.getAll().isEmpty()) {
                val cachedEvents = timelineCache.load()?.first.orEmpty()
                if (cachedEvents.isNotEmpty()) homeworkStore.importFromMessages(cachedEvents)
            }
        }
        refreshHomework()
    }

    init {
        // The homework file is parsed off the main thread; the overview simply renders the
        // cached list as soon as it is ready.
        viewModelScope.launch(Dispatchers.IO) {
            _homeworkItems.value = homeworkStore.getAll()
        }

        val shouldRefresh = !hasRefreshedThisSession
        load(forceRefresh = shouldRefresh)
        hasRefreshedThisSession = true

        viewModelScope.launch {
            sessionRepository.sessionRestored.collect {
                Log.i(TAG, "session restored in background, refreshing overview")
                refresh()
            }
        }

        var lastAutoRefresh = System.currentTimeMillis()

        viewModelScope.launch {
            while (true) {
                delay(if (_showSeconds.value) 1_000L else 30_000L)
                _currentTime.value = LocalTime.now()
                _showSeconds.value = prefs.showSeconds

                val intervalMinutes = prefs.autoRefreshIntervalMinutes
                if (intervalMinutes > 0 &&
                    System.currentTimeMillis() - lastAutoRefresh >= intervalMinutes * 60_000L
                ) {
                    lastAutoRefresh = System.currentTimeMillis()
                    load(forceRefresh = false, silent = true)
                }
            }
        }
    }

    fun refresh() {
        _isRefreshing.value = true
        load(forceRefresh = true)
        viewModelScope.launch { WidgetUpdater.refreshAll(context) }
    }

    private fun load(forceRefresh: Boolean, silent: Boolean = false) {
        // Cache reads/writes below are blocking file I/O, so run the whole load off the
        // main thread. All published state is StateFlow (thread-safe).
        viewModelScope.launch(Dispatchers.IO) {
            // Homework comes from the timeline, so seed it from the cached timeline before the
            // network work below: the messages card already renders its cache, and the homework
            // card next to it should not sit empty just because the fetch has not returned yet.
            seedHomeworkFromCache()
            val timetableDeferred = async { loadTimetable(forceRefresh, silent) }
            val gradesDeferred    = async { loadGrades(forceRefresh, silent) }
            val messagesDeferred  = async { loadMessages(forceRefresh, silent) }
            val eventsDeferred    = async { loadEvents(forceRefresh, silent) }
            val mealsDeferred     = if (prefs.mealsEnabled) async { loadMeals(forceRefresh, silent) } else null
            timetableDeferred.await()
            gradesDeferred.await()
            messagesDeferred.await()
            eventsDeferred.await()
            if (mealsDeferred != null) {
                mealsDeferred.await()
            } else {
                _mealsState.value = MealsOverviewState.Unavailable
            }
            _isRefreshing.value = false
        }
    }

    private fun isOnline(): Boolean = ConnectivityObserver.isOnline.value

    private suspend fun loadTimetable(forceRefresh: Boolean, silent: Boolean = false) {
        val today = LocalDate.now()

        val cached = timetableCache.loadWithStale(today)
        val cachedLessons = cached?.first.orEmpty()
        val cachedLastEnd = cachedLessons.mapNotNull { it.endTime }.maxOrNull()
        val cachedTodayDone = cachedLastEnd != null && LocalTime.now() > cachedLastEnd

        if (cachedLessons.isNotEmpty() && !cachedTodayDone) {
            _timetableState.value = TimetableOverviewState.Success(
                date = today,
                lessons = cachedLessons,
                isNextDay = false,
            )
            if (!forceRefresh && cached?.second == false) return
        } else if (!silent && _timetableState.value !is TimetableOverviewState.Success) {
            _timetableState.value = TimetableOverviewState.Loading
        }

        if (!isOnline()) {
            if (!emitCachedTimetable(today)) {
                _timetableState.value = TimetableOverviewState.OfflineNoCache
            }
            return
        }

        if (!forceRefresh && _timetableState.value is TimetableOverviewState.Success) {
            return
        }

        // On a fast start the session is restored in the background after the app is already on
        // screen. Keep the skeleton rather than flashing an error; the splash screen pings us to
        // reload as soon as the session is ready.
        if (!edupage.isLoggedIn) {
            Log.i(TAG, "timetable load deferred: session not ready yet")
            emitCachedTimetable(today)
            return
        }

        try {
            val timetable = edupage.getMyTimetable(today)
            val lessons = timetable?.lessons ?: emptyList()
            if (lessons.isNotEmpty()) {
                timetableCache.save(today, lessons)
            }

            val lastEnd = lessons.mapNotNull { it.endTime }.maxOrNull()
            val todayDone = lastEnd != null && LocalTime.now() > lastEnd
            val showEmpty = lessons.isEmpty()

            if (todayDone || showEmpty) {
                val nextDay = nextSchoolDay(today)
                val nextTimetable = edupage.getMyTimetable(nextDay)
                val nextLessons = nextTimetable?.lessons ?: emptyList()
                if (nextLessons.isNotEmpty()) timetableCache.save(nextDay, nextLessons)
                _timetableState.value = TimetableOverviewState.Success(
                    date = nextDay,
                    lessons = nextLessons,
                    isNextDay = true,
                )
            } else {
                _timetableState.value = TimetableOverviewState.Success(
                    date = today,
                    lessons = lessons,
                    isNextDay = false,
                )
            }
            Log.i(TAG, "timetable loaded: ${(_timetableState.value as? TimetableOverviewState.Success)?.lessons?.size} lessons")
        } catch (e: NotLoggedInException) {
            // Session dropped mid-load; wait for the background restore instead of an error.
            Log.i(TAG, "timetable load deferred: ${e.message}")
            emitCachedTimetable(today)
        } catch (e: Exception) {
            Log.e(TAG, "timetable load failed: ${e.message}", e)
            if (!emitCachedTimetable(today)) {
                _timetableState.value = if (isOnline()) {
                    TimetableOverviewState.Error
                } else {
                    TimetableOverviewState.OfflineNoCache
                }
            }
        }
    }

    /**
     * Shows whatever timetable we still have cached (today, then the next school day) so a network
     * or session failure never blanks the card. Returns true when something was shown.
     */
    private fun emitCachedTimetable(today: LocalDate): Boolean {
        if (_timetableState.value is TimetableOverviewState.Success) return true

        val todayCached = timetableCache.loadWithStale(today)?.first.orEmpty()
        if (todayCached.isNotEmpty()) {
            _timetableState.value = TimetableOverviewState.Success(
                date = today,
                lessons = todayCached,
                isNextDay = false,
            )
            return true
        }

        val nextDay = nextSchoolDay(today)
        val nextCached = timetableCache.loadWithStale(nextDay)?.first.orEmpty()
        if (nextCached.isNotEmpty()) {
            _timetableState.value = TimetableOverviewState.Success(
                date = nextDay,
                lessons = nextCached,
                isNextDay = true,
            )
            return true
        }

        return false
    }

    private suspend fun loadGrades(forceRefresh: Boolean, silent: Boolean = false) {
        // Cache first, without any network round-trip: the school year is stored in the cache
        // files, so cached grades can be on screen immediately while a refresh is running.
        // Both terms are read and the one holding grades wins, because the grades screen also
        // writes an empty file for the inactive term.
        val cached = gradesCache.cachedYear()?.let { loadCachedGrades(it) }
        val hasCached = !cached.isNullOrEmpty()

        if (hasCached) {
            _gradesState.value = GradesOverviewState.Success(recentGrades(cached!!))
            if (!forceRefresh) return
        } else if (!silent && _gradesState.value !is GradesOverviewState.Success) {
            _gradesState.value = GradesOverviewState.Loading
        }

        if (!isOnline()) {
            if (_gradesState.value !is GradesOverviewState.Success) {
                _gradesState.value = GradesOverviewState.OfflineNoCache
            }
            return
        }

        // Wait for the background session restore on a fast start instead of surfacing a flash
        // of "unavailable"; the splash screen refreshes us once the session is ready.
        if (!edupage.isLoggedIn) {
            Log.i(TAG, "grades load deferred: session not ready yet")
            return
        }

        try {
            val year = edupage.getSchoolYear() ?: gradesCache.cachedYear() ?: run {
                if (_gradesState.value !is GradesOverviewState.Success) {
                    _gradesState.value = GradesOverviewState.Unavailable
                }
                return
            }

            // The school year can roll over between the cache read and the fetch, so re-read the
            // cache for the resolved year when it holds no grades yet.
            val fallback = cached?.takeIf { it.isNotEmpty() } ?: loadCachedGrades(year)

            val t2 = edupage.getGradesForTerm(year, Term.SECOND)
            val grades = t2.ifEmpty { edupage.getGradesForTerm(year, Term.FIRST) }
            val finalGrades = grades.ifEmpty { fallback.orEmpty() }
            if (finalGrades.isEmpty()) {
                // Never downgrade a card that is already showing grades: an empty or partial
                // response during a refresh must not blank the overview.
                if (_gradesState.value !is GradesOverviewState.Success) {
                    _gradesState.value = GradesOverviewState.Unavailable
                }
            } else {
                _gradesState.value = GradesOverviewState.Success(recentGrades(finalGrades))
                if (grades.isNotEmpty()) {
                    gradesCache.save(if (t2.isNotEmpty()) Term.SECOND else Term.FIRST, year, grades)
                }
            }
            Log.i(TAG, "grades loaded: ${grades.size}")
        } catch (e: Exception) {
            Log.e(TAG, "grades load failed: ${e.message}", e)
            if (_gradesState.value !is GradesOverviewState.Success) {
                _gradesState.value = if (isOnline()) {
                    GradesOverviewState.Unavailable
                } else {
                    GradesOverviewState.OfflineNoCache
                }
            }
        }
    }

    /**
     * Cached grades for [year], preferring the term that actually holds grades. The grades
     * screen saves both terms, including an empty file for the inactive one, so simply reading
     * `Term.SECOND` first would blank the overview card while a refresh is in flight.
     */
    private fun loadCachedGrades(year: Int): List<EduGrade>? {
        val second = gradesCache.load(Term.SECOND, year)
        val first = gradesCache.load(Term.FIRST, year)
        return when {
            !second.isNullOrEmpty() -> second
            first != null           -> first
            else                    -> null
        }
    }

    /** Newest ten grades, the same window the overview card shows expanded. */
    private fun recentGrades(grades: List<EduGrade>): List<EduGrade> =
        grades.sortedByDescending { it.date }.take(10)

    private suspend fun loadMessages(forceRefresh: Boolean, silent: Boolean = false) {

        emitMessagesCache()
        if (_messagesState.value !is MessagesOverviewState.Success && !silent) {
            _messagesState.value = MessagesOverviewState.Loading
        }

        if (!isOnline()) {
            if (_messagesState.value !is MessagesOverviewState.Success) {
                _messagesState.value = MessagesOverviewState.OfflineNoCache
            }
            return
        }

        // Same as the timetable: keep the skeleton until the fast-start session restore lands.
        if (!edupage.isLoggedIn) {
            Log.i(TAG, "messages load deferred: session not ready yet")
            return
        }

        try {
            if (forceRefresh) {
                val events = edupage.getNotifications()
                val hadCache = timelineCache.load()?.first?.isNotEmpty() == true
                if (events.isNotEmpty() || !hadCache) {
                    timelineCache.save(events)
                } else {
                    Log.w(TAG, "ignoring empty timeline result to preserve cache (stale session?)")
                }
                homeworkStore.importFromMessages(events)
                refreshHomework()
                emitMessagesCache()
                return
            }
            if (_messagesState.value !is MessagesOverviewState.Success) {
                _messagesState.value = MessagesOverviewState.Unavailable
            }
        } catch (e: Exception) {
            Log.e(TAG, "messages load failed: ${e.message}", e)
            if (_messagesState.value !is MessagesOverviewState.Success) {
                _messagesState.value = if (isOnline()) {
                    MessagesOverviewState.Unavailable
                } else {
                    MessagesOverviewState.OfflineNoCache
                }
            }
        }
    }

    private fun emitMessagesCache(): Boolean {
        val cached = timelineCache.load() ?: return false
        val (events, _) = cached
        val filtered = events
            .filter { it.type?.lowercase() !in HIDDEN_TYPES }

        val mains = filtered.filter { it.reactionTo == null || it.reactionTo == 0 }
        val replies = filtered.filter {
            it.reactionTo != null && it.reactionTo != 0 &&
                (!it.text.isNullOrBlank() || !it.title.isNullOrBlank() ||
                    it.attachments.isNotEmpty() || !it.pollAnswers.isNullOrEmpty())
        }

        val groups = mains.map { main ->
            main to replies.filter { it.reactionTo == main.timelineId }
        }.sortedByDescending { it.first.timestamp ?: it.second.maxOfOrNull { r -> r.timestamp ?: java.time.LocalDateTime.MIN } ?: java.time.LocalDateTime.MIN }

        val hideGrades = prefs.messagesViewMode == MessagesViewMode.MESSAGES
        val unread = groups.count { (main, replies) ->
            !(hideGrades && isGradeType(main.type)) && (
                !prefs.isTimelineSeen(main.timelineId) ||
                    replies.any { !prefs.isTimelineSeen(it.timelineId) }
                )
        }
        _messagesState.value = MessagesOverviewState.Success(
            recentMessages = groups.map { it.first }.take(3),
            unreadCount    = unread,
        )
        return true
    }

    private suspend fun loadMeals(forceRefresh: Boolean, silent: Boolean = false) {

        val cachedMeals = mealsCache.loadLenient()
        if (cachedMeals != null && cachedMeals.meals.isNotEmpty()) {
            _mealsState.value = MealsOverviewState.Success(meals = cachedMeals.meals)
            if (!forceRefresh) return
        } else if (!silent && _mealsState.value !is MealsOverviewState.Success) {
            _mealsState.value = MealsOverviewState.Loading
        }

        if (!isOnline()) {
            if (_mealsState.value !is MealsOverviewState.Success) {
                _mealsState.value = MealsOverviewState.OfflineNoCache
            }
            return
        }

        // Same fast-start race as the other cards: keep the skeleton until the session restore lands.
        if (!edupage.isLoggedIn) {
            Log.i(TAG, "meals load deferred: session not ready yet")
            return
        }

        try {
            val today = LocalDate.now()
            val meals = edupage.getMeals(today)
            if (meals != null && meals.meals.isNotEmpty()) {
                mealsCache.save(meals)
                _mealsState.value = MealsOverviewState.Success(meals = meals.meals)
            } else if (_mealsState.value !is MealsOverviewState.Success) {
                _mealsState.value = MealsOverviewState.Unavailable
            }
            Log.i(TAG, "meals loaded: ${meals?.meals?.size ?: 0}")
        } catch (e: Exception) {
            Log.e(TAG, "meals load failed: ${e.message}", e)
            if (_mealsState.value !is MealsOverviewState.Success) {
                _mealsState.value = if (isOnline()) {
                    MealsOverviewState.Unavailable
                } else {
                    MealsOverviewState.OfflineNoCache
                }
            }
        }
    }

    /**
     * School events ("akcie"). Loaded from [eventsCache] first so trips show instantly and
     * offline, then refreshed from the network. The window reaches far ahead because trips are
     * usually announced months in advance.
     */
    private suspend fun loadEvents(forceRefresh: Boolean, silent: Boolean = false) {
        val today = LocalDate.now()
        val cached = eventsCache.load()
        val cachedEvents = cached?.first.orEmpty()

        if (cachedEvents.isNotEmpty()) {
            _eventsState.value = eventsStateOf(cachedEvents, today)
            if (!forceRefresh && cached?.second == false) return
        } else if (!silent && _eventsState.value !is EventsOverviewState.Success) {
            _eventsState.value = EventsOverviewState.Loading
        }

        if (!isOnline()) {
            if (_eventsState.value !is EventsOverviewState.Success) {
                _eventsState.value = EventsOverviewState.OfflineNoCache
            }
            return
        }

        // Same fast-start race as the other cards: keep the skeleton until the session restore lands.
        if (!edupage.isLoggedIn) {
            Log.i(TAG, "events load deferred: session not ready yet")
            return
        }

        try {
            val events = edupage.getEvents(
                today.minusDays(EVENTS_BACK_DAYS),
                today.plusDays(EVENTS_FORWARD_DAYS),
            )
            if (events.isNotEmpty() || cached == null) {
                eventsCache.save(events)
            }
            val usable = events.ifEmpty { cachedEvents }
            if (usable.isNotEmpty()) {
                _eventsState.value = eventsStateOf(usable, today)
            } else if (_eventsState.value !is EventsOverviewState.Success) {
                _eventsState.value = EventsOverviewState.Unavailable
            }
            Log.i(TAG, "events loaded: ${events.size}")
        } catch (e: Exception) {
            Log.e(TAG, "events load failed: ${e.message}", e)
            if (_eventsState.value !is EventsOverviewState.Success) {
                _eventsState.value = if (isOnline()) {
                    EventsOverviewState.Unavailable
                } else {
                    EventsOverviewState.OfflineNoCache
                }
            }
        }
    }

    private fun eventsStateOf(events: List<EduEvent>, today: LocalDate): EventsOverviewState.Success {
        val relevant = events.filter(::showOnBoards)
        val upcoming = relevant
            .filter { !(it.endDate ?: it.date).isBefore(today) }
            .sortedWith(compareBy({ it.date }, { it.startTime ?: "" }, { it.name }))
        // Exams are filtered out of the events board (they live in assignments), but the
        // calendar widget deliberately brings them back alongside trips and holidays.
        val examUpcoming = events
            .filter { it.kind == EduEventKind.EXAM && !it.cancelled }
            .filter { !(it.endDate ?: it.date).isBefore(today) }
            .sortedWith(compareBy({ it.date }, { it.startTime ?: "" }, { it.name }))
        return EventsOverviewState.Success(
            upcoming = upcoming,
            all = relevant,
            exams = examUpcoming,
        )
    }

    private fun nextSchoolDay(from: LocalDate): LocalDate {
        var day = from.plusDays(1)
        while (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) {
            day = day.plusDays(1)
        }
        return day
    }
}

