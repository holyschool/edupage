package com.wiffles.edupage.ui.news

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.NewsArticle
import com.edupage.api.model.NewsItem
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

sealed interface NewsUiState {
    data object Loading : NewsUiState
    data class Error(val message: String) : NewsUiState
    data class Success(
        val items: List<NewsItem>,
        val isRefreshing: Boolean = false,
    ) : NewsUiState
}

sealed interface NewsArticleState {
    data object Idle : NewsArticleState
    data object Loading : NewsArticleState
    data class Loaded(val article: NewsArticle) : NewsArticleState
    data class Error(val message: String) : NewsArticleState
}

/**
 * Backs the school news screen: the list comes from the RSS feed and each item opens the
 * full article, which is scraped from the authenticated news page.
 */
@HiltViewModel
class NewsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    companion object {
        private const val TAG = "NewsViewModel"
    }

    private val _uiState = MutableStateFlow<NewsUiState>(NewsUiState.Loading)
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    private val _article = MutableStateFlow<NewsArticleState>(NewsArticleState.Idle)
    val article: StateFlow<NewsArticleState> = _article.asStateFlow()

    private var loadJob: Job? = null
    private var articleJob: Job? = null

    init {
        load()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _uiState.value
            if (current is NewsUiState.Success) {
                _uiState.value = current.copy(isRefreshing = true)
            } else {
                _uiState.value = NewsUiState.Loading
            }
            fetch()
        }
    }

    fun openArticle(item: NewsItem) {
        val newsId = item.newsId ?: return
        articleJob?.cancel()
        articleJob = viewModelScope.launch {
            _article.value = NewsArticleState.Loading
            try {
                val article = try {
                    edupage.getNewsArticle(newsId)
                } catch (e: NotLoggedInException) {
                    Log.w(TAG, "session expired, re-authenticating and retrying once")
                    sessionRepository.ensureValidSession()
                    edupage.getNewsArticle(newsId)
                }
                _article.value = if (article != null) {
                    NewsArticleState.Loaded(article)
                } else {
                    NewsArticleState.Error(context.getString(R.string.news_article_empty))
                }
            } catch (e: Exception) {
                Log.e(TAG, "article $newsId failed: ${e.message}", e)
                _article.value = NewsArticleState.Error(
                    loadErrorMessage(context, e, R.string.news_article_error)
                )
            }
        }
    }

    fun dismissArticle() {
        articleJob?.cancel()
        _article.value = NewsArticleState.Idle
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = NewsUiState.Loading
            fetch()
        }
    }

    private suspend fun fetch() {
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) {
            val current = _uiState.value
            _uiState.value = if (current is NewsUiState.Success) {
                current.copy(isRefreshing = false)
            } else {
                NewsUiState.Error(context.getString(R.string.offline_no_cache))
            }
            return
        }
        try {
            val items = try {
                edupage.getNews()
            } catch (e: NotLoggedInException) {
                Log.w(TAG, "session expired, re-authenticating and retrying once")
                sessionRepository.ensureValidSession()
                edupage.getNews()
            }
            Log.i(TAG, "fetched ${items.size} news items")
            _uiState.value = NewsUiState.Success(items = items, isRefreshing = false)
        } catch (e: Exception) {
            Log.e(TAG, "news fetch failed: ${e.message}", e)
            val current = _uiState.value
            _uiState.value = if (current is NewsUiState.Success) {
                current.copy(isRefreshing = false)
            } else {
                NewsUiState.Error(loadErrorMessage(context, e, R.string.news_error))
            }
        }
    }
}