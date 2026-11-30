package com.pika.gallery.data

import android.content.Context
import android.location.Geocoder
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MediaDetails(
    val takenAt: Long,
    val offset: String?,
    val path: String,
    val size: Long,
    val width: Int,
    val height: Int,
    val mime: String,
    val make: String? = null,
    val model: String? = null,
    val lens: String? = null,
    val fNumber: Double? = null,
    val exposure: Double? = null,
    val iso: Int? = null,
    val focal: Double? = null,
    val focal35: Int? = null,
    val flashFired: Boolean? = null,
    val whiteBalance: String? = null,
    val software: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val altitude: Double? = null,
    val durationMs: Long = 0,
    val bitrate: Long? = null,
    val frameRate: Float? = null,
    val rotation: Int? = null,
)

object DetailsReader {

    private val exifDate = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US)

    suspend fun read(context: Context, m: Media): MediaDetails = withContext(Dispatchers.IO) {
        val path = "/storage/emulated/0/" + m.relativePath + m.name
        val base = MediaDetails(
            takenAt = m.dateTaken, offset = null, path = path, size = m.size,
            width = m.width, height = m.height, mime = m.mimeType, durationMs = m.durationMs,
        )
        val original = try {
            MediaStore.setRequireOriginal(m.uri)
        } catch (_: Exception) {
            m.uri
        }
        try {
            if (m.isVideo) readVideo(context, original, base) else readImage(context, original, base)
        } catch (_: Throwable) {
            base
        }
    }

    private fun readImage(context: Context, uri: android.net.Uri, base: MediaDetails): MediaDetails {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return base
        pfd.use {
            val e = ExifInterface(it.fileDescriptor)
            fun d(tag: String): Double? = e.getAttributeDouble(tag, -1.0).takeIf { v -> v > 0 }
            fun i(tag: String): Int? = e.getAttributeInt(tag, -1).takeIf { v -> v > 0 }
            fun s(tag: String): String? = e.getAttribute(tag)?.trim()?.ifBlank { null }

            val offset = s(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
            val taken = s(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { raw ->
                try {
                    LocalDateTime.parse(raw, exifDate).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    null
                }
            } ?: base.takenAt
            val ll = e.latLong?.takeIf { v -> !(v[0] == 0.0 && v[1] == 0.0) }
            val alt = e.getAltitude(Double.NaN).takeIf { v -> !v.isNaN() && ll != null }
            val flash = e.getAttributeInt(ExifInterface.TAG_FLASH, -1).takeIf { v -> v >= 0 }?.let { v -> (v and 1) == 1 }
            val wb = when (e.getAttributeInt(ExifInterface.TAG_WHITE_BALANCE, -1)) {
                0 -> "Auto"
                1 -> "Manual"
                else -> null
            }
            val w = i(ExifInterface.TAG_PIXEL_X_DIMENSION) ?: i(ExifInterface.TAG_IMAGE_WIDTH) ?: base.width
            val h = i(ExifInterface.TAG_PIXEL_Y_DIMENSION) ?: i(ExifInterface.TAG_IMAGE_LENGTH) ?: base.height
            return base.copy(
                takenAt = taken,
                offset = offset,
                width = if (base.width > 0) base.width else w,
                height = if (base.height > 0) base.height else h,
                make = s(ExifInterface.TAG_MAKE),
                model = s(ExifInterface.TAG_MODEL),
                lens = s(ExifInterface.TAG_LENS_MODEL),
                fNumber = d(ExifInterface.TAG_F_NUMBER),
                exposure = d(ExifInterface.TAG_EXPOSURE_TIME),
                iso = i(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY),
                focal = d(ExifInterface.TAG_FOCAL_LENGTH),
                focal35 = i(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM),
                flashFired = flash,
                whiteBalance = wb,
                software = s(ExifInterface.TAG_SOFTWARE),
                lat = ll?.get(0),
                lng = ll?.get(1),
                altitude = alt,
            )
        }
    }

    private fun readVideo(context: Context, uri: android.net.Uri, base: MediaDetails): MediaDetails {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            fun k(key: Int) = r.extractMetadata(key)
            val ll = MetaIndexer.parseIso6709(k(MediaMetadataRetriever.METADATA_KEY_LOCATION))
                ?: QuickTimeLocation.read(context, uri)
            return base.copy(
                width = k(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: base.width,
                height = k(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: base.height,
                durationMs = k(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: base.durationMs,
                bitrate = k(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull(),
                frameRate = k(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                    ?: frameRateFromCount(
                        k(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull(),
                        k(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    ),
                rotation = k(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull(),
                make = k(MediaMetadataRetriever.METADATA_KEY_AUTHOR),
                lat = ll?.get(0),
                lng = ll?.get(1),
            )
        } finally {
            r.release()
        }
    }

    private fun frameRateFromCount(frames: Long?, durationMs: Long?): Float? {
        if (frames == null || durationMs == null || durationMs <= 0) return null
        return frames * 1000f / durationMs
    }

    suspend fun address(context: Context, lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            @Suppress("DEPRECATION")
            val a = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
                ?: return@withContext null
            if (a.maxAddressLineIndex >= 0) a.getAddressLine(0)
            else listOfNotNull(a.thoroughfare, a.locality, a.adminArea, a.countryName).joinToString(", ")
        } catch (_: Exception) {
            null
        }
    }
}
