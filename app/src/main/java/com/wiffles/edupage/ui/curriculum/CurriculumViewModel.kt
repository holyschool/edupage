package com.wiffles.edupage.ui.curriculum

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanMaterialFile
import com.edupage.api.model.SchoolPlan
import com.wiffles.edupage.R
import com.wiffles.edupage.data.CurriculumCache
import com.wiffles.edupage.data.SessionRepository
import com.wiffles.edupage.ui.util.isNetworkError
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface PlansUiState {
    data object Loading : PlansUiState
    data class Error(val message: String) : PlansUiState
    data class Success(
        val plans: List<SchoolPlan>,
        val isRefreshing: Boolean = false,
        val fromCache: Boolean = false,
    ) : PlansUiState
}

sealed interface PlanDetailUiState {
    data object Idle : PlanDetailUiState
    data object Loading : PlanDetailUiState
    data class Error(val message: String) : PlanDetailUiState
    data class Success(
        val plan: CurriculumPlan,
        val fromCache: Boolean = false,
        val isRefreshing: Boolean = false,
    ) : PlanDetailUiState
}

@HiltViewModel
class CurriculumViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val sessionRepository: SessionRepository,
    private val cache: CurriculumCache,
) : ViewModel() {

    companion object { private const val TAG = "CurriculumViewModel" }

    private val _plans = MutableStateFlow<PlansUiState>(PlansUiState.Loading)
    val plans: StateFlow<PlansUiState> = _plans.asStateFlow()

    private val _planDetail = MutableStateFlow<PlanDetailUiState>(PlanDetailUiState.Idle)
    val planDetail: StateFlow<PlanDetailUiState> = _planDetail.asStateFlow()

    private val _materialFiles = MutableStateFlow<Map<String, List<PlanMaterialFile>>>(emptyMap())
    val materialFiles: StateFlow<Map<String, List<PlanMaterialFile>>> = _materialFiles.asStateFlow()

    private val _materialFilesLoading = MutableStateFlow<Set<String>>(emptySet())
    val materialFilesLoading: StateFlow<Set<String>> = _materialFilesLoading.asStateFlow()

    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()

    init {
        // Show the last cached list immediately so the quick action never opens empty.
        cache.loadPlans()?.let { (cached, _) ->
            _plans.value = PlansUiState.Success(cached, fromCache = true)
        }
        refreshPlans()
    }

    fun refreshPlans() {
        viewModelScope.launch {
            val current = _plans.value
            _plans.value = when (current) {
                is PlansUiState.Success -> current.copy(isRefreshing = true)
                else -> PlansUiState.Loading
            }
            try {
                val plans = try {
                    edupage.getPlans()
                } catch (e: NotLoggedInException) {
                    Log.w(TAG, "session expired, re-authenticating and retrying once")
                    sessionRepository.ensureValidSession()
                    edupage.getPlans()
                }
                cache.savePlans(plans)
                _plans.value = PlansUiState.Success(plans, isRefreshing = false)
                Log.i(TAG, "loaded ${plans.size} curriculum plans")
            } catch (e: Exception) {
                Log.e(TAG, "failed to load plans: ${e.message}", e)
                val prev = _plans.value
                _plans.value = if (prev is PlansUiState.Success) {
                    prev.copy(isRefreshing = false)
                } else {
                    PlansUiState.Error(
                        if (e.isNetworkError()) context.getString(R.string.network_error)
                        else e.message ?: context.getString(R.string.curriculum_error_loading),
                    )
                }
            }
        }
    }

    /**
     * Opens a plan: the cached topic tree (if any) appears at once, then a network refresh
     * replaces it and updates the cache.
     */
    fun openPlan(plan: SchoolPlan) {
        val cached = cache.loadPlan(plan.planId)
        _materialFiles.value = emptyMap()
        _materialFilesLoading.value = emptySet()
        _planDetail.value = if (cached != null) {
            PlanDetailUiState.Success(cached, fromCache = true, isRefreshing = true)
        } else {
            PlanDetailUiState.Loading
        }

        viewModelScope.launch {
            try {
                val detail = try {
                    edupage.getPlan(plan.planId, includeMaterials = true)
                } catch (e: NotLoggedInException) {
                    Log.w(TAG, "session expired, re-authenticating and retrying once")
                    sessionRepository.ensureValidSession()
                    edupage.getPlan(plan.planId, includeMaterials = true)
                }
                if (detail == null) {
                    if (cached == null) {
                        _planDetail.value = PlanDetailUiState.Error(
                            context.getString(R.string.curriculum_error_loading),
                        )
                    } else {
                        _planDetail.value = PlanDetailUiState.Success(cached, fromCache = true)
                    }
                } else {
                    cache.savePlan(detail)
                    _planDetail.value = PlanDetailUiState.Success(detail)
                }
                Log.i(TAG, "loaded plan ${plan.planId} with ${detail?.topics?.size ?: 0} topics")
            } catch (e: Exception) {
                Log.e(TAG, "failed to load plan ${plan.planId}: ${e.message}", e)
                if (cached == null) {
                    _planDetail.value = PlanDetailUiState.Error(
                        if (e.isNetworkError()) context.getString(R.string.network_error)
                        else e.message ?: context.getString(R.string.curriculum_error_loading),
                    )
                } else {
                    _planDetail.value = PlanDetailUiState.Success(cached, fromCache = true)
                }
            }
        }
    }

    /** Lazily resolves the `.pptx`/`.pdf` files inside a material or presentation. */
    fun loadMaterialFiles(material: PlanMaterial) {
        val objectId = material.objectId ?: return
        if (_materialFiles.value.containsKey(objectId) || objectId in _materialFilesLoading.value) return
        viewModelScope.launch {
            _materialFilesLoading.value = _materialFilesLoading.value + objectId
            try {
                val files = try {
                    edupage.getMaterialFiles(objectId)
                } catch (e: NotLoggedInException) {
                    sessionRepository.ensureValidSession()
                    edupage.getMaterialFiles(objectId)
                }
                _materialFiles.value = _materialFiles.value + (objectId to files.orEmpty())
            } catch (e: Exception) {
                Log.e(TAG, "failed to load material files for $objectId: ${e.message}", e)
                _materialFiles.value = _materialFiles.value + (objectId to emptyList())
            } finally {
                _materialFilesLoading.value = _materialFilesLoading.value - objectId
            }
        }
    }

    /** Downloads one attached file into the cache and hands it to an external viewer. */
    fun downloadAndOpenMaterial(file: PlanMaterialFile) {
        viewModelScope.launch {
            _downloading.value = _downloading.value + file.src
            try {
                val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
                val safeName = sanitize(file.name.ifBlank { "material" })
                val destination = File(dir, "${file.src.hashCode().toUInt().toString(16)}-$safeName")

                val downloaded = if (destination.length() > 0L) {
                    destination
                } else {
                    try {
                        edupage.downloadMaterialFile(file.src, destination)
                    } catch (e: NotLoggedInException) {
                        sessionRepository.ensureValidSession()
                        edupage.downloadMaterialFile(file.src, destination)
                    }
                }
                if (downloaded.length() == 0L) throw IllegalStateException("empty file")

                openFile(downloaded, file.name)
            } catch (e: Exception) {
                Log.e(TAG, "material download failed for ${file.src}: ${e.message}", e)
                Toast.makeText(context, R.string.curriculum_download_failed, Toast.LENGTH_SHORT).show()
            } finally {
                _downloading.value = _downloading.value - file.src
            }
        }
    }

    fun resetPlan() {
        _planDetail.value = PlanDetailUiState.Idle
        _materialFiles.value = emptyMap()
        _materialFilesLoading.value = emptySet()
        _downloading.value = emptySet()
    }

    private fun openFile(file: File, displayName: String) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeOf(displayName, file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "no activity can open $displayName", e)
            Toast.makeText(context, R.string.curriculum_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "material" }

    private fun mimeOf(name: String, file: File): String {
        val ext = name.substringAfterLast('.', "").ifBlank { file.extension }.lowercase()
        val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!fromMap.isNullOrBlank()) return fromMap
        return when (ext) {
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            else -> "*/*"
        }
    }
}