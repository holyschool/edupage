package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.exceptions.MissingDataException
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.NewsArticle
import com.edupage.api.model.NewsItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Read-only access to the school's news feed. The list comes from the public
 * `/rss/news` endpoint (available even without an account); the full article body is
 * read from the authenticated `/news/?newid=` page.
 */
internal class News(private val session: EdupageSession) {

    private val newsIdPatterns = listOf(
        Regex("[?&]newid=(\\d+)"),
        Regex("#news-(\\d+)"),
        Regex("/news/(\\d+)"),
    )

    suspend fun getNews(limit: Int? = null): List<NewsItem> = withContext(Dispatchers.IO) {
        val subdomain = session.subdomain
            ?: throw MissingDataException("Missing school subdomain")

        val request = Request.Builder()
            .url("https://$subdomain.edupage.org/rss/news")
            .get()
            .build()

        val response = session.httpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            throw MissingDataException("Could not load news (HTTP ${response.code})")
        }
        val body = response.body?.string().orEmpty()
        if (body.isBlank()) return@withContext emptyList()

        parseFeed(body, limit)
    }

    suspend fun getNewsArticle(newsId: Int): NewsArticle? = withContext(Dispatchers.IO) {
        val subdomain = session.subdomain
            ?: throw MissingDataException("Missing school subdomain")

        val url = "https://$subdomain.edupage.org/news/?newid=$newsId"
        val request = Request.Builder().url(url).get().build()
        val response = session.httpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            throw MissingDataException("Could not load the article (HTTP ${response.code})")
        }
        val finalUrl = response.request.url.toString()
        if (finalUrl.contains("/login/")) {
            throw MissingDataException("EduPage redirected the news request to the login page")
        }

        val html = response.body?.string().orEmpty()
        if (html.isBlank()) return@withContext null

        parseArticle(html, newsId, finalUrl)
    }

    internal fun parseFeed(content: String, limit: Int? = null): List<NewsItem> {
        val document = Jsoup.parse(content, "", Parser.xmlParser())
        val items = document.select("item").mapNotNull { item ->
            val title = item.selectFirst("title")?.text()?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null

            val link = item.selectFirst("link")?.text()?.trim()?.takeIf { it.isNotBlank() }
            val guid = item.selectFirst("guid")?.text()?.trim()
            val rawDescription = item.selectFirst("description")?.text()
            val description = rawDescription
                ?.let { Jsoup.parse(it).text() }
                ?.trim()
                ?.takeIf { it.isNotBlank() }

            NewsItem(
                newsId = extractNewsId(link, guid),
                title = title,
                description = description,
                link = link,
                published = parseDate(item.selectFirst("pubDate")?.text()),
                category = item.selectFirst("category")?.text()?.trim()?.takeIf { it.isNotBlank() },
            )
        }
        return if (limit != null) items.take(limit.coerceAtLeast(0)) else items
    }

    internal fun parseArticle(html: String, newsId: Int?, url: String): NewsArticle? {
        val document = Jsoup.parse(html)
        val scope = (newsId?.let { document.getElementById("news-$it") })
            ?: document.selectFirst(".newsItem")
            ?: document.selectFirst(".news-item")
            ?: document.selectFirst("article")
            ?: document.body()

        val title = (scope.selectFirst(".news-title") ?: scope.selectFirst(".newsTitle"))
            ?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: scope.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: scope.selectFirst("h2")?.text()?.trim()?.takeIf { it.isNotBlank() }

        val author = (scope.selectFirst(".news-author") ?: scope.selectFirst(".newsAuthor"))
            ?.text()?.trim()?.takeIf { it.isNotBlank() }

        val dateElement = scope.selectFirst(".news-date") ?: scope.selectFirst(".newsDate")
            ?: scope.selectFirst("time")
        val published = dateElement?.let {
            parseDate(it.attr("datetime").takeIf { value -> value.isNotBlank() } ?: it.text())
        }

        val body = (scope.selectFirst(".news-content") ?: scope.selectFirst(".newsContent")
            ?: scope.selectFirst(".news-body") ?: scope)
        val paragraphs = body.select("p")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        val text = if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n\n")
        } else {
            body.text().trim()
        }
        if (text.isBlank()) return null

        return NewsArticle(
            newsId = newsId,
            title = title,
            text = text,
            url = url,
            published = published,
            author = author,
        )
    }

    private fun extractNewsId(vararg values: String?): Int? {
        for (value in values) {
            if (value.isNullOrBlank()) continue
            for (pattern in newsIdPatterns) {
                val match = pattern.find(value) ?: continue
                match.groupValues.getOrNull(1)?.toIntOrNull()?.let { return it }
            }
        }
        return null
    }

    private fun parseDate(value: String?): LocalDateTime? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return null

        runCatching { OffsetDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME) }
            .getOrNull()
            ?.let { return it.toLocalDateTime() }
        runCatching { OffsetDateTime.parse(raw) }
            .getOrNull()
            ?.let { return it.toLocalDateTime() }
        for (format in listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.US),
            DateTimeFormatter.ofPattern("d.M.yyyy HH:mm", Locale.US),
        )) {
            runCatching { LocalDateTime.parse(raw, format) }
                .getOrNull()
                ?.let { return it }
        }
        runCatching { LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay() }
            .getOrNull()
            ?.let { return it }
        return null
    }
}