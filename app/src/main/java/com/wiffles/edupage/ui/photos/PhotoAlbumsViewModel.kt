package com.wiffles.edupage.ui.photos

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.PhotoAlbum
import com.wiffles.edupage.R
import com.wiffles.edupage.data.SessionRepository
import com.wiffles.edupage.ui.util.loadErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PhotoAlbumsUiState {
    data object Loading : PhotoAlbumsUiState
    data class Error(val message: String) : PhotoAlbumsUiState
    data class Success(
        val albums: List<PhotoAlbum>,
        val isRefreshing: Boolean = false,
    ) : PhotoAlbumsUiState
}

sealed interface AlbumPhotosUiState {
    data object Closed : AlbumPhotosUiState
    data class Loading(val album: PhotoAlbum) : AlbumPhotosUiState
    data class Error(val album: PhotoAlbum, val message: String) : AlbumPhotosUiState
    data class Success(val album: PhotoAlbum) : AlbumPhotosUiState
}

/**
 * Backs the photo gallery: the album list from `/photos/` and the photos of whichever album
 * the user opened. Photos are downloaded lazily by the shared thumbnail loader.
 */
@HiltViewModel
class PhotoAlbumsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    companion object {
        private const val TAG = "PhotoAlbumsViewModel"
    }

    private val _uiState = MutableStateFlow<PhotoAlbumsUiState>(PhotoAlbumsUiState.Loading)
    val uiState: StateFlow<PhotoAlbumsUiState> = _uiState.asStateFlow()

    private val _albumState = MutableStateFlow<AlbumPhotosUiState>(AlbumPhotosUiState.Closed)
    val albumState: StateFlow<AlbumPhotosUiState> = _albumState.asStateFlow()

    private var loadJob: Job? = null
    private var albumJob: Job? = null

    init {
        load()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _uiState.value
            if (current is PhotoAlbumsUiState.Success) {
                _uiState.value = current.copy(isRefreshing = true)
            } else {
                _uiState.value = PhotoAlbumsUiState.Loading
            }
            fetchAlbums()
        }
    }

    fun openAlbum(album: PhotoAlbum) {
        albumJob?.cancel()
        albumJob = viewModelScope.launch {
            _albumState.value = AlbumPhotosUiState.Loading(album)
            try {
                val full = try {
                    edupage.getAlbumPhotos(album)
                } catch (e: NotLoggedInException) {
                    Log.w(TAG, "session expired, re-authenticating and retrying once")
                    sessionRepository.ensureValidSession()
                    edupage.getAlbumPhotos(album)
                }
                _albumState.value = AlbumPhotosUiState.Success(full)
            } catch (e: Exception) {
                Log.e(TAG, "album ${album.url} failed: ${e.message}", e)
                _albumState.value = AlbumPhotosUiState.Error(
                    album = album,
                    message = loadErrorMessage(context, e, R.string.photos_error),
                )
            }
        }
    }

    fun closeAlbum() {
        albumJob?.cancel()
        _albumState.value = AlbumPhotosUiState.Closed
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = PhotoAlbumsUiState.Loading
            fetchAlbums()
        }
    }

    private suspend fun fetchAlbums() {
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) {
            val current = _uiState.value
            _uiState.value = if (current is PhotoAlbumsUiState.Success) {
                current.copy(isRefreshing = false)
            } else {
                PhotoAlbumsUiState.Error(context.getString(R.string.offline_no_cache))
            }
            return
        }
        try {
            val albums = try {
                edupage.getPhotoAlbums()
            } catch (e: NotLoggedInException) {
                Log.w(TAG, "session expired, re-authenticating and retrying once")
                sessionRepository.ensureValidSession()
                edupage.getPhotoAlbums()
            }
            Log.i(TAG, "fetched ${albums.size} albums")
            _uiState.value = PhotoAlbumsUiState.Success(albums = albums, isRefreshing = false)
        } catch (e: Exception) {
            Log.e(TAG, "album list failed: ${e.message}", e)
            val current = _uiState.value
            _uiState.value = if (current is PhotoAlbumsUiState.Success) {
                current.copy(isRefreshing = false)
            } else {
                PhotoAlbumsUiState.Error(loadErrorMessage(context, e, R.string.photos_error))
            }
        }
    }
}