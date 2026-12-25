package com.wiffles.edupage.ui.announcements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.network.BackendRegistrationManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Fetches admin announcements from the notify backend and keeps the ones this
 * device has not dismissed yet. The server only stores the text; rendering is
 * plain Compose text, so admin input cannot introduce markup or actions.
 */
@HiltViewModel
class AnnouncementsViewModel @Inject constructor(
    private val backendRegistrationManager: BackendRegistrationManager,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    companion object {
        private const val CHECK_INTERVAL_MS = 5 * 60 * 1000L
        private val LEVEL_ORDER = mapOf("critical" to 0, "warning" to 1, "info" to 2)
    }

    private val _queue = MutableStateFlow<List<BackendRegistrationManager.AppAnnouncement>>(emptyList())
    val queue: StateFlow<List<BackendRegistrationManager.AppAnnouncement>> = _queue.asStateFlow()

    private var inFlight = false

    /** App key for the banner image request; banners use the same auth as the feed. */
    fun bannerAuthKey(): String = appPreferences.backendEffectiveKey.trim()

    /** Refreshes the queue; [force] ignores the foreground cooldown. */
    fun check(force: Boolean = false) {
        if (inFlight) return
        val now = System.currentTimeMillis()
        if (!force && now - appPreferences.lastAnnouncementCheckAt < CHECK_INTERVAL_MS) return
        inFlight = true
        viewModelScope.launch {
            try {
                val seen = appPreferences.getSeenAnnouncementIds()
                val fresh = backendRegistrationManager.fetchAnnouncements()
                    .filter { item ->
                        item.id !in seen &&
                            (item.expiresAt == null || item.expiresAt > now)
                    }
                    .sortedWith(
                        compareBy(
                            { LEVEL_ORDER[it.level] ?: LEVEL_ORDER.getValue("info") },
                            { it.createdAt },
                        )
                    )
                if (fresh.isNotEmpty()) {
                    _queue.value = (_queue.value + fresh).distinctBy { it.id }
                }
                appPreferences.lastAnnouncementCheckAt = System.currentTimeMillis()
            } finally {
                inFlight = false
            }
        }
    }

    /**
     * Called when the user taps "Got it" or swipes the sheet away. Dismissing is
     * consent to stop showing this announcement on this device.
     */
    fun dismiss(announcement: BackendRegistrationManager.AppAnnouncement) {
        appPreferences.markAnnouncementSeen(announcement.id)
        _queue.value = _queue.value.filterNot { it.id == announcement.id }
        viewModelScope.launch {
            runCatching { backendRegistrationManager.ackAnnouncement(announcement.id) }
        }
    }
}