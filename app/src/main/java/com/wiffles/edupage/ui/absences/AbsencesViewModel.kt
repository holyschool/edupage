package com.wiffles.edupage.ui.absences

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.Absence
import com.edupage.api.model.AbsenceNote
import com.wiffles.edupage.R
import com.wiffles.edupage.data.SessionRepository
import com.wiffles.edupage.ui.util.isNetworkError
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

sealed interface AbsencesUiState {
    data object Loading : AbsencesUiState
    data class Error(val message: String) : AbsencesUiState
    data class Success(
        val absences: List<Absence>,
        val notes: List<AbsenceNote> = emptyList(),
        val isRefreshing: Boolean = false,
    ) : AbsencesUiState
}

@HiltViewModel
class AbsencesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    companion object { private const val TAG = "AbsencesViewModel" }

    private val _absences = MutableStateFlow<AbsencesUiState>(AbsencesUiState.Loading)
    val absences: StateFlow<AbsencesUiState> = _absences.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val current = _absences.value
            _absences.value = when (current) {
                is AbsencesUiState.Success -> current.copy(isRefreshing = true)
                else -> AbsencesUiState.Loading
            }
            try {
                val dateFrom = LocalDate.now().minusMonths(24)
                val absences = try {
                    edupage.getAbsences(dateFrom)
                } catch (e: NotLoggedInException) {
                    Log.w(TAG, "session expired, re-authenticating and retrying once")
                    sessionRepository.ensureValidSession()
                    edupage.getAbsences(dateFrom)
                }
                // Notes come from the same timeline but a separate read; a note failure must
                // not hide the attendance summary, so it degrades to an empty list.
                val notes = runCatching {
                    try {
                        edupage.getAbsenceNotes(dateFrom)
                    } catch (e: NotLoggedInException) {
                        sessionRepository.ensureValidSession()
                        edupage.getAbsenceNotes(dateFrom)
                    }
                }.onFailure {
                    Log.w(TAG, "failed to load absence notes: ${it.message}")
                }.getOrDefault(emptyList())
                _absences.value = AbsencesUiState.Success(
                    absences = absences,
                    notes = notes,
                    isRefreshing = false,
                )
                Log.i(TAG, "loaded ${absences.size} absences and ${notes.size} notes")
            } catch (e: Exception) {
                Log.e(TAG, "failed to load absences: ${e.message}", e)
                val prev = _absences.value
                _absences.value = if (prev is AbsencesUiState.Success) {
                    prev.copy(isRefreshing = false)
                } else {
                    AbsencesUiState.Error(
                        if (e.isNetworkError()) context.getString(R.string.network_error)
                        else e.message ?: context.getString(R.string.absences_error_loading),
                    )
                }
            }
        }
    }
}