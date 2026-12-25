package com.edupage.api.model

import java.time.LocalDateTime

/** One entry of the school's public news feed (`/rss/news`). */
data class NewsItem(
    val newsId: Int?,
    val title: String,
    val description: String? = null,
    val link: String? = null,
    val published: LocalDateTime? = null,
    val category: String? = null,
)

/** The full body of one news item, read from the authenticated news page. */
data class NewsArticle(
    val newsId: Int?,
    val title: String?,
    val text: String,
    val url: String,
    val published: LocalDateTime? = null,
    val author: String? = null,
)