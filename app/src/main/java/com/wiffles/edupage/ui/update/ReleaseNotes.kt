package com.wiffles.edupage.ui.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.JsonParser
import java.util.concurrent.TimeUnit

/**
 * Release notes ready to render: the markdown to show inline plus an optional
 * lead image that gets promoted to the banner at the top of the sheet.
 */
data class ReleaseNotes(
    val markdown: String,
    val bannerUrl: String? = null,
)

/**
 * Turns whatever GitHub hands us as release notes into displayable markdown.
 *
 * GitHub releases can carry either the markdown body directly or a link to a
 * release page/markdown file, so [load] resolves both before [parse] splits the
 * first real screenshot off as the banner image.
 */
object ReleaseNotesLoader {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val githubReleaseTag =
        Regex("""^https?://github\.com/([^/]+)/([^/]+)/releases/tag/([^?#]+)""")

    private val markdownImage =
        Regex("""!\[[^\]]*]\(\s*<?([^)\s>]+)>?(?:\s+"[^"]*")?\s*\)""")

    private val htmlImage = Regex("<img[^>]*>", RegexOption.IGNORE_CASE)
    private val htmlSrc = Regex("""src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val htmlComment = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)

    /** Badge/status images should stay inline (or vanish), never become the banner. */
    private val nonContentImageTokens = listOf(
        "shields.io",
        "badge",
        "travis-ci",
        "codecov",
        "coveralls",
        "github.com/.*/workflows",
        "actions/workflows",
        ".svg",
    )

    suspend fun load(rawNotes: String): ReleaseNotes = withContext(Dispatchers.IO) {
        parse(resolveNotes(rawNotes))
    }

    internal fun parse(rawContent: String): ReleaseNotes {
        val content = stripNonContentImages(
            rawContent
                .replace("\r\n", "\n")
                .replace(htmlComment, "")
                .trim(),
        )

        val lines = content.lines().toMutableList()
        for (index in lines.indices) {
            val line = lines[index]
            val images = findImages(line)
            val banner = images.firstOrNull { isContentImage(it.url) } ?: continue
            val stripped = line.removeRange(banner.start, banner.end)
            if (stripped.isBlank()) {
                lines.removeAt(index)
            } else {
                lines[index] = stripped
            }
            return ReleaseNotes(
                markdown = lines.joinToString("\n").trim(),
                bannerUrl = banner.url,
            )
        }

        return ReleaseNotes(markdown = content)
    }

    /** Badges and status images never belong in release note content; drop them. */
    private fun stripNonContentImages(content: String): String {
        return content.lines()
            .mapNotNull { line ->
                val refs = findImages(line).filterNot { isContentImage(it.url) }
                if (refs.isEmpty()) return@mapNotNull line
                var updated = line
                refs.sortedByDescending { it.start }.forEach { ref ->
                    updated = updated.removeRange(ref.start, ref.end)
                }
                updated.takeIf { it.isNotBlank() }
            }
            .joinToString("\n")
    }

    private fun resolveNotes(rawNotes: String): String {
        val trimmed = rawNotes.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return trimmed
        }
        val target = githubReleaseTag.find(trimmed)?.let { match ->
            val (owner, repo, tag) = match.destructured
            "https://api.github.com/repos/$owner/$repo/releases/tags/${tag.substringBefore("/")}"
        } ?: trimmed

        val body = fetch(target)
        if (body.isBlank()) return trimmed

        val jsonBody = runCatching {
            val json = JsonParser.parseString(body).asJsonObject
            if (json.has("body") && json.get("body").isJsonPrimitive) {
                json.get("body").asString
            } else {
                null
            }
        }.getOrNull()

        return jsonBody?.takeIf { it.isNotBlank() } ?: body
    }

    private fun fetch(url: String): String = try {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github.v3+json, text/plain, */*")
            .header("User-Agent", "Edupage2")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string().orEmpty() else ""
        }
    } catch (_: Exception) {
        ""
    }

    private data class ImageRef(
        val start: Int,
        val end: Int,
        val url: String,
    )

    private fun findImages(line: String): List<ImageRef> {
        val refs = mutableListOf<ImageRef>()
        markdownImage.findAll(line).forEach { match ->
            refs += ImageRef(
                start = match.range.first,
                end = match.range.last + 1,
                url = match.groupValues[1].trim('<', '>'),
            )
        }
        htmlImage.findAll(line).forEach { match ->
            val src = htmlSrc.find(match.value)?.groupValues?.get(1) ?: return@forEach
            refs += ImageRef(
                start = match.range.first,
                end = match.range.last + 1,
                url = src,
            )
        }
        return refs.sortedBy { it.start }
    }

    private fun isContentImage(url: String): Boolean {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        val lower = url.lowercase()
        return nonContentImageTokens.none { lower.contains(it) }
    }
}