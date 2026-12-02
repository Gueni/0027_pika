package com.pika.gallery.data

import android.net.Uri

data class Media(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    /** Effective capture time, epoch millis. */
    val dateTaken: Long,
    /** Epoch seconds. */
    val dateModified: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val isFavorite: Boolean,
    /** Trash expiry, epoch seconds (0 when not trashed). */
    val expiresAt: Long = 0L,
    /** False when Android had no date taken for this file (dateTaken is then a fallback). */
    val takenKnown: Boolean = true,
)

data class Album(
    val bucketId: Long,
    val name: String,
    val relativePath: String,
    val cover: Media,
    val count: Int,
    val videoCount: Int,
)

data class GeoMedia(val media: Media, val lat: Double, val lng: Double)

data class Memory(val yearsAgo: Int, val items: List<Media>)

data class PlaceGroup(val name: String, val subtitle: String?, val cover: Media, val items: List<Media>)

data class Suggestion(val label: String, val count: Int)
