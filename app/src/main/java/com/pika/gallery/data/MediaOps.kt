package com.pika.gallery.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** File operations on MediaStore items: move, copy, rename, save edited images. */
object MediaOps {

    private fun collection(isVideo: Boolean): Uri =
        if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    /** Android only lets photos live under DCIM/ or Pictures/, and videos under DCIM/ or Movies/. */
    fun allowed(path: String, isVideo: Boolean): Boolean =
        path.startsWith("DCIM/") || if (isVideo) path.startsWith("Movies/") else path.startsWith("Pictures/")

    fun normalize(path: String): String = path.trim('/').let { "$it/" }

    data class Result(val ok: Int, val failed: Int, val reason: String? = null) {
        fun message(verb: String): String = buildString {
            append("$verb $ok item${if (ok == 1) "" else "s"}")
            if (failed > 0) append(" · $failed failed" + (reason?.let { ": $it" } ?: ""))
        }
    }

    suspend fun move(context: Context, items: List<Media>, relPath: String): Result = withContext(Dispatchers.IO) {
        val path = normalize(relPath)
        var ok = 0
        var failed = 0
        var lastError: String? = null
        for (m in items) {
            try {
                val cv = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, path) }
                val n = context.contentResolver.update(m.uri, cv, null, null)
                android.util.Log.i("PikaOps", "move ${m.uri} (${m.relativePath}) -> $path rows=$n")
                if (n > 0) ok++ else failed++
            } catch (e: Exception) {
                // Files inside another app's folder (e.g. Android/media/com.whatsapp/...) can't change
                // owner, so Android refuses a direct move. Fall back to copy + delete original.
                android.util.Log.w("PikaOps", "direct move refused for ${m.uri}, trying copy+delete: ${e.message}")
                try {
                    copyOne(context, m, path)
                    try {
                        context.contentResolver.delete(m.uri, null, null)
                    } catch (de: Exception) {
                        android.util.Log.w("PikaOps", "copied but couldn't delete original ${m.uri}", de)
                        lastError = "copied, but the original couldn't be removed"
                    }
                    ok++
                } catch (ce: Exception) {
                    android.util.Log.w("PikaOps", "move failed ${m.uri} -> $path", ce)
                    failed++; lastError = ce.message ?: e.message ?: ce.javaClass.simpleName
                }
            }
        }
        Result(ok, failed, lastError)
    }

    /** Copies one item into [path] (already normalized); returns the new uri. */
    private fun copyOne(context: Context, m: Media, path: String): Uri {
        val resolver = context.contentResolver
        var newUri: Uri? = null
        try {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, m.name)
                put(MediaStore.MediaColumns.MIME_TYPE, m.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, path)
                put(MediaStore.MediaColumns.DATE_TAKEN, m.dateTaken)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            newUri = resolver.insert(collection(m.isVideo), cv) ?: throw IllegalStateException("Couldn't create file in $path")
            resolver.openInputStream(m.uri)!!.use { input ->
                resolver.openOutputStream(newUri)!!.use { output -> input.copyTo(output, 256 * 1024) }
            }
            resolver.update(newUri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return newUri
        } catch (e: Exception) {
            newUri?.let { runCatching { resolver.delete(it, null, null) } }
            throw e
        }
    }

    suspend fun copy(context: Context, items: List<Media>, relPath: String): Result = withContext(Dispatchers.IO) {
        val path = normalize(relPath)
        var ok = 0
        var failed = 0
        var lastError: String? = null
        for (m in items) {
            try {
                copyOne(context, m, path)
                ok++
            } catch (e: Exception) {
                android.util.Log.w("PikaOps", "copy failed ${m.uri}", e)
                failed++; lastError = e.message ?: e.javaClass.simpleName
            }
        }
        Result(ok, failed, lastError)
    }

    suspend fun rename(context: Context, m: Media, newBaseName: String): Boolean = withContext(Dispatchers.IO) {
        val ext = m.name.substringAfterLast('.', "")
        val base = newBaseName.trim().removeSuffix(".$ext")
        if (base.isBlank()) return@withContext false
        val name = if (ext.isNotEmpty()) "$base.$ext" else base
        try {
            val cv = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name) }
            context.contentResolver.update(m.uri, cv, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }

    private val EXIF_TAGS = listOf(
        ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
    )

    private fun readExif(context: Context, m: Media): Map<String, String> = try {
        val original = runCatching { MediaStore.setRequireOriginal(m.uri) }.getOrDefault(m.uri)
        context.contentResolver.openFileDescriptor(original, "r")?.use { pfd ->
            val e = ExifInterface(pfd.fileDescriptor)
            EXIF_TAGS.mapNotNull { t -> e.getAttribute(t)?.let { t to it } }.toMap()
        } ?: emptyMap()
    } catch (_: Exception) {
        emptyMap()
    }

    private fun writeExif(context: Context, uri: Uri, tags: Map<String, String>) {
        try {
            context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val e = ExifInterface(pfd.fileDescriptor)
                tags.forEach { (k, v) -> e.setAttribute(k, v) }
                e.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                e.setAttribute(ExifInterface.TAG_SOFTWARE, "Pika")
                e.saveAttributes()
            }
        } catch (_: Exception) {
        }
    }

    /** Saves an edited bitmap either as a new copy next to the original, or over the original. */
    suspend fun saveEdited(context: Context, source: Media, bitmap: Bitmap, overwrite: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val png = source.mimeType == "image/png"
            val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val exif = if (png) emptyMap() else readExif(context, source)
            try {
                if (overwrite) {
                    resolver.openOutputStream(source.uri, "wt")!!.use { bitmap.compress(format, 95, it) }
                    if (!png) writeExif(context, source.uri, exif)
                    // Ask MediaStore to refresh size/dimensions.
                    resolver.update(source.uri, ContentValues().apply {
                        put(MediaStore.MediaColumns.WIDTH, bitmap.width)
                        put(MediaStore.MediaColumns.HEIGHT, bitmap.height)
                    }, null, null)
                } else {
                    val base = source.name.substringBeforeLast('.')
                    val ext = if (png) "png" else "jpg"
                    val path = if (allowed(source.relativePath, false)) source.relativePath else "Pictures/Pika/"
                    val cv = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, "${base}_edited.$ext")
                        put(MediaStore.MediaColumns.MIME_TYPE, if (png) "image/png" else "image/jpeg")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, path)
                        put(MediaStore.MediaColumns.DATE_TAKEN, source.dateTaken)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(collection(false), cv) ?: return@withContext false
                    resolver.openOutputStream(uri)!!.use { bitmap.compress(format, 95, it) }
                    if (!png) writeExif(context, uri, exif)
                    resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
}
