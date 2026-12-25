package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.exceptions.MissingDataException
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.Photo
import com.edupage.api.model.PhotoAlbum
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import java.time.LocalDate
import java.util.LinkedHashMap

/**
 * Read-only access to the EduPage photo gallery (`/photos/`).
 *
 * EduPage renders the album list as HTML, but the photos inside an album are
 * loaded dynamically from its gallery-viewer endpoint. This module parses the
 * album list and asks the viewer for an album's photos, falling back to
 * server-rendered photo markup only when the viewer is unavailable. Image
 * downloads use the session cookies, exactly like the browser.
 */
internal class Photos(private val session: EdupageSession) {

    private companion object {
        val ALBUM_HASH = Regex("#photos:", RegexOption.IGNORE_CASE)
        val ALBUM_HASH_PARTS = Regex("#photos:([^:]+):([^:?#/]+)", RegexOption.IGNORE_CASE)
        val ALBUM_ID = Regex(":(\\d+)\\s*$")
        val DATE_PATTERN = Regex("(\\d{4})-(\\d{2})-(\\d{2})")
        const val VIEWER_MARKER = "edupageAlbum("
        val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif",
        )
    }

    suspend fun getAlbums(): List<PhotoAlbum> = withContext(Dispatchers.IO) {
        val (document, url) = fetchPage("/photos/")
        parseAlbums(document, url)
    }

    suspend fun getAlbumPhotos(album: PhotoAlbum): PhotoAlbum = withContext(Dispatchers.IO) {
        var viewerPhoto = album.viewerPhoto
        var galleryId = album.galleryId

        if (viewerPhoto == null || galleryId == null) {
            val hash = viewerParams(album.url)
            viewerPhoto = viewerPhoto ?: hash.viewerPhoto
            galleryId = galleryId ?: hash.galleryId
        }
        if (viewerPhoto == null || galleryId == null) {
            val lookedUp = lookupViewerParams(album.albumId ?: galleryId)
            viewerPhoto = viewerPhoto ?: lookedUp?.viewerPhoto
            galleryId = galleryId ?: lookedUp?.galleryId
        }

        // Prefer the gallery viewer; EduPage ships album photos as JSON there.
        // `null` means "viewer unusable, fall back"; an empty list is a real
        // empty album and must not trigger a (wrong) scraped fallback.
        var photos: List<Photo>? = null
        if (viewerPhoto != null && galleryId != null) {
            photos = fetchViewerPhotos(viewerPhoto, galleryId)
        }

        if (photos == null) {
            if (album.url.isBlank()) {
                throw MissingDataException("The album has no URL or identifier")
            }
            val (document, finalUrl) = fetchPage(album.url)
            val scope = findAlbumScope(document, album.albumId)
            photos = parsePhotos(scope ?: document, finalUrl)
        }

        album.copy(
            albumId = album.albumId ?: galleryId,
            galleryId = galleryId,
            viewerPhoto = viewerPhoto,
            photos = photos,
        )
    }

    suspend fun downloadPhoto(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val absolute = toAbsolute(url) ?: return@withContext null
        val request = Request.Builder().url(absolute).get().build()
        session.httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            response.body?.bytes()
        }
    }

    internal fun parseAlbums(document: Document, baseUrl: String): List<PhotoAlbum> {
        val output = LinkedHashMap<String, PhotoAlbum>()

        fun add(album: PhotoAlbum) {
            if (album.url.isBlank() || output.containsKey(album.url)) return
            output[album.url] = album
        }

        // Current gallery grid: <a class="edupage-gallery-link" href="#photos:album:97">.
        // Some schools put the ids on the anchor attributes instead of the hash.
        document.select("a.edupage-gallery-link, a[data-albumid], a[data-album], a[data-dirid]")
            .forEach { link ->
                val href = link.attr("href")
                if (href.isBlank()) return@forEach
                val hash = viewerParams(href)
                val attributeAlbumId = link.attr("data-albumid").takeIf { it.isNotBlank() }
                    ?: link.attr("data-album").takeIf { it.isNotBlank() }
                val attributeGalleryId = link.attr("data-dirid").takeIf { it.isNotBlank() }
                    ?: link.attr("data-gallery").takeIf { it.isNotBlank() }
                val image = link.selectFirst("img")
                val title = link.attr("title").takeIf { it.isNotBlank() }
                    ?: image?.attr("alt")?.takeIf { it.isNotBlank() }
                    ?: link.text().trim().takeIf { it.isNotBlank() }

                add(
                    PhotoAlbum(
                        url = toAbsolute(href, baseUrl) ?: href,
                        albumId = attributeAlbumId ?: hash.galleryId ?: albumIdFromUrl(href),
                        galleryId = attributeGalleryId ?: hash.galleryId,
                        viewerPhoto = hash.viewerPhoto ?: attributeAlbumId,
                        title = title,
                        coverUrl = image?.let { imageUrl(it) }?.let { toAbsolute(it, baseUrl) },
                    )
                )
            }

        // Older/alternate list markup: <li class="noticeboardItem" data-date=...>.
        document.select("li").forEach { item ->
            if (!(item.hasClass("noticeboardItem") || item.hasAttr("data-date"))) return@forEach
            val link = item.selectFirst("a[href]") ?: return@forEach
            val href = link.attr("href")
            if (href.isBlank()) return@forEach
            val image = item.selectFirst("img")
            val title = (item.selectFirst(".textContent")
                ?: item.selectFirst(".text")
                ?: item.selectFirst(".descContent"))
                ?.text()?.trim()?.takeIf { it.isNotBlank() }
            val hash = viewerParams(href)

            add(
                PhotoAlbum(
                    url = toAbsolute(href, baseUrl) ?: href,
                    albumId = hash.galleryId ?: albumIdFromUrl(href),
                    galleryId = hash.galleryId,
                    viewerPhoto = hash.viewerPhoto,
                    title = title,
                    date = parseDate(item.attr("data-date")),
                    coverUrl = image?.let { imageUrl(it) }?.let { toAbsolute(it, baseUrl) },
                )
            )
        }

        // Any remaining album hash link not covered above.
        document.select("a[href]").forEach { link ->
            val href = link.attr("href")
            if (href.isBlank() || !ALBUM_HASH.containsMatchIn(href)) return@forEach
            val image = link.selectFirst("img")
            val hash = viewerParams(href)
            add(
                PhotoAlbum(
                    url = toAbsolute(href, baseUrl) ?: href,
                    albumId = hash.galleryId ?: albumIdFromUrl(href),
                    galleryId = hash.galleryId,
                    viewerPhoto = hash.viewerPhoto,
                    title = link.attr("title").takeIf { it.isNotBlank() }
                        ?: link.text().trim().takeIf { it.isNotBlank() },
                    coverUrl = image?.let { imageUrl(it) }?.let { toAbsolute(it, baseUrl) },
                )
            )
        }

        return output.values.toList()
    }

    internal fun parsePhotos(scope: Element, baseUrl: String): List<Photo> {
        val output = LinkedHashMap<String, Photo>()

        fun add(photo: Photo) {
            if (photo.url.isBlank() || output.containsKey(photo.url)) return
            output[photo.url] = photo
        }

        scope.select(".photos-photoThumb").forEach { thumb ->
            val image = thumb.selectFirst("img")
            val link = thumb.selectFirst("a[href]")
            val rawUrl = image?.let { imageUrl(it) }
                ?: link?.attr("href")?.takeIf { it.isNotBlank() }
                ?: return@forEach
            val thumbnail = image?.let { imageUrl(it) }
            val title = image?.attr("title")?.takeIf { it.isNotBlank() }
                ?: image?.attr("alt")?.takeIf { it.isNotBlank() }
                ?: thumb.attr("data-title").takeIf { it.isNotBlank() }
                ?: thumb.attr("title").takeIf { it.isNotBlank() }

            add(
                Photo(
                    url = toAbsolute(rawUrl, baseUrl) ?: rawUrl,
                    photoId = thumb.attr("data-id").takeIf { it.isNotBlank() }
                        ?: thumb.attr("data-photo-id").takeIf { it.isNotBlank() },
                    thumbnailUrl = thumbnail?.let { toAbsolute(it, baseUrl) },
                    title = title,
                )
            )
        }

        if (output.isNotEmpty()) return output.values.toList()

        // Server-rendered album fallback used by older schools: only
        // photo-specific markup is read, so gallery UI icons are never
        // returned as photos.
        scope.select(".edupage-image-link").forEach { link ->
            val href = link.attr("href").takeIf { it.isNotBlank() } ?: return@forEach
            val image = link.selectFirst("img")
            add(
                Photo(
                    url = toAbsolute(href, baseUrl) ?: href,
                    thumbnailUrl = image?.let { imageUrl(it) }?.let { toAbsolute(it, baseUrl) },
                    title = link.attr("title").takeIf { it.isNotBlank() }
                        ?: image?.attr("alt")?.takeIf { it.isNotBlank() },
                )
            )
        }

        return output.values.toList()
    }

    /** Parse the JSON config passed to `edupageAlbum({...})` in a viewer response. */
    internal fun parseAlbumViewer(document: String, baseUrl: String): List<Photo> {
        val config = extractAlbumConfig(document) ?: return emptyList()
        return parseAlbumViewerConfig(config, baseUrl)
    }

    internal fun parseAlbumViewerConfig(config: JsonObject, baseUrl: String): List<Photo> {
        val output = LinkedHashMap<String, Photo>()
        val photos = config.getAsJsonArray("photos") ?: return emptyList()

        for (element in photos) {
            val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val rawUrl = item.stringOrNull("src")
                ?: item.stringOrNull("hdsrc")
                ?: item.stringOrNull("thumb")
                ?: continue
            val thumbnail = item.stringOrNull("thumb")
            val photoId = item.stringOrNull("id") ?: item.stringOrNull("fileid")
            val title = item.stringOrNull("title") ?: item.stringOrNull("caption")
            val absolute = toAbsolute(rawUrl, baseUrl) ?: rawUrl
            if (absolute.isBlank() || output.containsKey(absolute)) continue

            output[absolute] = Photo(
                url = absolute,
                photoId = photoId,
                thumbnailUrl = thumbnail?.let { toAbsolute(it, baseUrl) } ?: absolute,
                title = title,
            )
        }

        return output.values.toList()
    }

    /**
     * Fetch an album through the gallery-viewer endpoint.
     *
     * Returns `null` when the endpoint is not usable, so the caller can fall
     * back to server-rendered markup. An empty list means the viewer answered
     * successfully and the album really has no photos.
     */
    private fun fetchViewerPhotos(viewerPhoto: String, galleryId: String): List<Photo>? {
        val query = buildString {
            append("jwgc=EdupageGalleryViewer")
            append("&photo=").append(urlEncode(viewerPhoto))
            append("&gallery=").append(urlEncode(galleryId))
            append("&fileid=")
        }
        val url = toAbsolute("/photos/?$query") ?: return null
        val request = Request.Builder()
            .url(url)
            .post(FormBody.Builder().build())
            .build()

        val response = try {
            session.httpClient.newCall(request).execute()
        } catch (e: IOException) {
            return null
        }

        response.use { result ->
            if (!result.isSuccessful) return null
            if (result.request.url.toString().contains("/login/")) {
                throw MissingDataException("EduPage redirected the gallery viewer to the login page")
            }
            val document = result.body?.string().orEmpty()
            // No config means the endpoint answered something unexpected:
            // fall back instead of reporting a genuinely empty album.
            val config = extractAlbumConfig(document) ?: return null
            return parseAlbumViewerConfig(config, url)
        }
    }

    private fun lookupViewerParams(albumId: String?): ViewerParams? {
        if (albumId == null) return null
        val (document, url) = runCatching { fetchPageInternal("/photos/") }.getOrNull()
            ?: return null
        return parseAlbums(document, url)
            .firstOrNull {
                it.albumId == albumId || it.galleryId == albumId
            }
            ?.takeIf { it.viewerPhoto != null && it.galleryId != null }
            ?.let { ViewerParams(it.viewerPhoto!!, it.galleryId!!) }
    }

    private fun findAlbumScope(document: Document, albumId: String?): Element? {
        if (albumId == null) return null
        val attributes = listOf("data-album", "data-albumid", "data-id", "id")
        document.getAllElements().forEach { element ->
            if (attributes.any { element.attr(it) == albumId }) return element
        }
        document.getAllElements().forEach { element ->
            if (element.classNames().any { it.contains(albumId) }) return element
        }
        return null
    }

    private suspend fun fetchPage(url: String): Pair<Document, String> = fetchPageInternal(url)

    private fun fetchPageInternal(url: String): Pair<Document, String> {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val absolute = if (url.startsWith("http")) url else toAbsolute(url)
            ?: throw MissingDataException("Invalid gallery URL")

        val request = Request.Builder().url(absolute).get().build()
        val response = session.httpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            throw MissingDataException("Could not load the gallery (HTTP ${response.code})")
        }
        val finalUrl = response.request.url.toString()
        if (finalUrl.contains("/login/")) {
            throw MissingDataException("EduPage redirected the gallery request to the login page")
        }
        val html = response.body?.string().orEmpty()
        if (html.isBlank()) throw MissingDataException("Empty gallery response")

        return Jsoup.parse(html, finalUrl) to finalUrl
    }

    private fun extractAlbumConfig(document: String): JsonObject? {
        if (document.isBlank()) return null
        val marker = document.indexOf(VIEWER_MARKER)
        if (marker < 0) return null
        val start = document.indexOf('{', marker)
        if (start < 0) return null
        return runCatching {
            val reader = JsonReader(StringReader(document.substring(start)))
            JsonParser.parseReader(reader).asJsonObject
        }.getOrNull()
    }

    private fun viewerParams(url: String?): ViewerParams {
        val match = ALBUM_HASH_PARTS.find(url.orEmpty()) ?: return ViewerParams(null, null)
        return ViewerParams(
            viewerPhoto = match.groupValues[1].takeIf { it.isNotBlank() },
            galleryId = match.groupValues[2].takeIf { it.isNotBlank() },
        )
    }

    private fun toAbsolute(url: String?, baseUrl: String? = null): String? {
        if (url.isNullOrBlank()) return null
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        val base = baseUrl ?: "https://${session.subdomain}.edupage.org/"
        return runCatching { URI(base).resolve(url).toString() }.getOrNull() ?: url
    }

    private fun imageUrl(element: Element): String? {
        for (attribute in listOf("data-src", "data-original", "data-lazy-src", "src")) {
            val value = element.attr(attribute)
            if (value.isNotBlank() && !value.startsWith("data:")) return value
        }
        return null
    }

    private fun albumIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return ALBUM_ID.find(url)?.groupValues?.getOrNull(1)
    }

    private fun parseDate(value: String?): LocalDate? {
        val match = DATE_PATTERN.find(value.orEmpty()) ?: return null
        return runCatching {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
        }.getOrNull()
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun JsonObject.stringOrNull(key: String): String? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonPrimitive) return null
        return value.asString.takeIf { it.isNotBlank() }
    }

    private data class ViewerParams(
        val viewerPhoto: String?,
        val galleryId: String?,
    )
}