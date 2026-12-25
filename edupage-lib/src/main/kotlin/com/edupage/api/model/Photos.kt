package com.edupage.api.model

import java.time.LocalDate

/** One photo of a gallery album. URLs are absolute. */
data class Photo(
    val url: String,
    val photoId: String? = null,
    val thumbnailUrl: String? = null,
    val title: String? = null,
)

/** A photo album (one gallery "folder" of the school). */
data class PhotoAlbum(
    val url: String,
    val albumId: String? = null,
    /** Gallery id used by the gallery-viewer endpoint (`gallery` parameter). */
    val galleryId: String? = null,
    /** Viewer name used by the gallery-viewer endpoint (`photo` parameter). */
    val viewerPhoto: String? = null,
    val title: String? = null,
    val date: LocalDate? = null,
    val coverUrl: String? = null,
    val photoCount: Int? = null,
    val photos: List<Photo> = emptyList(),
)