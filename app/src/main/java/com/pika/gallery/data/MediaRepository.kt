package com.pika.gallery.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), true, observer
        )
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    suspend fun loadAll(): List<Media> = withContext(Dispatchers.IO) { query(trashed = false) }

    suspend fun loadTrash(): List<Media> = withContext(Dispatchers.IO) { query(trashed = true) }

    private fun query(trashed: Boolean): List<Media> {
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            if (android.os.Build.VERSION.SDK_INT >= 30) MediaStore.MediaColumns.IS_FAVORITE else MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_EXPIRES,
        )
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
                )
            )
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )
            if (trashed) {
                if (android.os.Build.VERSION.SDK_INT < 30) return emptyList()
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            }
        }
        val out = ArrayList<Media>()
        try {
            resolver.query(collection, projection, args, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(projection[0])
                val iName = c.getColumnIndexOrThrow(projection[1])
                val iMime = c.getColumnIndexOrThrow(projection[2])
                val iType = c.getColumnIndexOrThrow(projection[3])
                val iTaken = c.getColumnIndexOrThrow(projection[4])
                val iAdded = c.getColumnIndexOrThrow(projection[5])
                val iMod = c.getColumnIndexOrThrow(projection[6])
                val iSize = c.getColumnIndexOrThrow(projection[7])
                val iW = c.getColumnIndexOrThrow(projection[8])
                val iH = c.getColumnIndexOrThrow(projection[9])
                val iDur = c.getColumnIndexOrThrow(projection[10])
                val iBucket = c.getColumnIndexOrThrow(projection[11])
                val iBucketName = c.getColumnIndexOrThrow(projection[12])
                val iPath = c.getColumnIndexOrThrow(projection[13])
                val iFav = c.getColumnIndexOrThrow(projection[14])
                val iExp = c.getColumnIndexOrThrow(projection[15])
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val isVideo = c.getInt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val modified = c.getLong(iMod)
                    var taken = if (c.isNull(iTaken)) 0L else c.getLong(iTaken)
                    if (taken <= 0L) {
                        val added = c.getLong(iAdded)
                        taken = (if (modified > 0) modified else added) * 1000L
                    }
                    val mime = c.getString(iMime) ?: if (isVideo) "video/*" else "image/*"
                    out += Media(
                        id = id,
                        uri = ContentUris.withAppendedId(base, id),
                        name = c.getString(iName) ?: "Untitled",
                        mimeType = mime,
                        isVideo = isVideo,
                        dateTaken = taken,
                        dateModified = modified,
                        size = c.getLong(iSize),
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        durationMs = if (c.isNull(iDur)) 0L else c.getLong(iDur),
                        bucketId = c.getLong(iBucket),
                        bucketName = c.getString(iBucketName) ?: "Internal storage",
                        relativePath = c.getString(iPath) ?: "",
                        isFavorite = android.os.Build.VERSION.SDK_INT >= 30 && c.getInt(iFav) == 1,
                        expiresAt = if (c.isNull(iExp)) 0L else c.getLong(iExp),
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        out.sortByDescending { it.dateTaken }
        return out
    }
}
