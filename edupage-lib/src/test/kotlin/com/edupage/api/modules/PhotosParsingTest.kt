package com.edupage.api.modules

import com.edupage.api.EdupageSession
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline coverage for the photo-gallery fix. The live album markup below was captured from
 * a real school (`#photos:album:97`, `edupage-gallery-link`), and the viewer payload mirrors
 * the `edupageAlbum({...})` JSON the gallery returns.
 */
class PhotosParsingTest {

    private val baseUrl = "https://example.edupage.org/photos/"
    private val photos = Photos(EdupageSession())

    private val liveGallery = """
        <html><body>
          <ul class="skgdGalleryList">
            <li data-listItemId="97">
              <a class="skgd skgd-link edupage-gallery-link" href="#photos:album:97"
                 title="Dýňohrátky 2025">
                <img src="//cloud-b.edupage.org/cloud?z=cover" alt="Dýňohrátky 2025">
              </a>
            </li>
          </ul>
        </body></html>
    """.trimIndent()

    private val gridGallery = """
        <html><body>
          <a class="edupage-gallery-link" data-albumid="140" data-dirid="37"
             href="#photos:text/text37:140" title="Autumn trip">
            <img src="/photos/thumb/140.jpg" alt="Autumn trip">
          </a>
        </body></html>
    """.trimIndent()

    private val viewer = """
        <div class="photos-galleryViewer"></div>
        <script>${'$'}j('#x').edupageAlbum({"photos":[
          {"src":"//cloud/1.jpg","thumb":"//cloud/1t.jpg","title":"First"},
          {"src":"//cloud/2.jpg","thumb":"//cloud/2t.jpg"}
        ],"galleryid":97,"albumid":"album"});</script>
        <img src="/global/pics/skins/logo.png">
    """.trimIndent()

    @Test
    fun `live hash gallery link is parsed`() {
        val albums = photos.parseAlbums(Jsoup.parse(liveGallery, baseUrl), baseUrl)

        assertEquals(1, albums.size)
        val album = albums.single()
        assertEquals("97", album.albumId)
        assertEquals("97", album.galleryId)
        assertEquals("album", album.viewerPhoto)
        assertEquals("Dýňohrátky 2025", album.title)
        assertEquals("https://cloud-b.edupage.org/cloud?z=cover", album.coverUrl)
    }

    @Test
    fun `grid link with data attributes keeps viewer params`() {
        val album = photos.parseAlbums(Jsoup.parse(gridGallery, baseUrl), baseUrl).single()

        assertEquals("140", album.albumId)
        assertEquals("37", album.galleryId)
        assertEquals("text/text37", album.viewerPhoto)
    }

    @Test
    fun `viewer json is parsed and page icons are ignored`() {
        val result = photos.parseAlbumViewer(viewer, baseUrl)

        assertEquals(listOf("https://cloud/1.jpg", "https://cloud/2.jpg"), result.map { it.url })
        assertEquals(listOf("https://cloud/1t.jpg", "https://cloud/2t.jpg"), result.map { it.thumbnailUrl })
        assertEquals("First", result.first().title)
    }

    @Test
    fun `viewer without config yields no photos`() {
        assertTrue(photos.parseAlbumViewer("<html><body>oops</body></html>", baseUrl).isEmpty())
    }

    @Test
    fun `server fallback never treats page images as photos`() {
        val document = Jsoup.parse(
            "<html><body><img src='/global/pics/skins/logo.png'></body></html>",
            baseUrl,
        )

        assertTrue(photos.parsePhotos(document.body(), baseUrl).isEmpty())
    }

    @Test
    fun `server rendered photo markup is parsed`() {
        val document = Jsoup.parse(
            """
            <div class="photos-photoThumb" data-id="p1">
              <img src="/photos/full/1.jpg" title="First photo">
            </div>
            """.trimIndent(),
            baseUrl,
        )

        val result = photos.parsePhotos(document.body(), baseUrl)

        assertEquals(1, result.size)
        assertEquals("https://example.edupage.org/photos/full/1.jpg", result.single().url)
        assertEquals("p1", result.single().photoId)
    }
}