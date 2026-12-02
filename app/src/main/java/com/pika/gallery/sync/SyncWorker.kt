package com.pika.gallery.sync

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.ServiceInfo
import android.provider.MediaStore
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.pika.gallery.PikaApp
import com.pika.gallery.data.Keys
import com.pika.gallery.data.Media
import com.pika.gallery.data.MediaOps
import com.pika.gallery.data.Settings
import com.pika.gallery.data.UploadEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Two-way Drive sync, optimized:
 *  - all Drive folders are listed up-front in parallel,
 *  - duplicates are resolved before any transfer,
 *  - uploads and downloads run at the same time, [PARALLEL] files each way,
 *  - the Google token is refreshed transparently when it expires mid-run,
 *  - a failing file doesn't stop the rest (leftovers are retried next run).
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val app = context.applicationContext as PikaApp
    private val authLock = Mutex()

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground(0, 0, "")

    private fun foreground(done: Int, total: Int, name: String, downloading: Boolean = false) = ForegroundInfo(
        Notifications.SYNC_ID,
        Notifications.progress(applicationContext, done, total, name, downloading),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    override suspend fun doWork(): Result = app.syncMutex.withLock {
        val settings = app.prefs.settings.first()
        if (!settings.driveConnected) return@withLock Result.success()
        val folders = app.db.sync().folders().filter { it.enabled }
        if (folders.isEmpty()) return@withLock Result.success()

        val token = DriveAuth.silentToken(applicationContext)
        if (token == null) {
            Notifications.alert(
                applicationContext, "Google Drive needs attention",
                "Open Pika → Cloud backup and reconnect your Google account to keep backing up."
            )
            return@withLock Result.failure()
        }
        try {
            runSync(DriveApi(token), settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DriveApi.AuthException) {
            Result.retry()
        } catch (e: DriveApi.DriveHttpException) {
            Log.w(TAG, "Drive error", e)
            if (e.isQuota()) {
                Notifications.alert(applicationContext, "Google Drive is full", "Free up space to continue backing up.")
                Result.failure()
            } else Result.retry()
        } catch (e: IOException) {
            Log.w(TAG, "Network error", e)
            Result.retry()
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed", e)
            Result.retry()
        }
    }

    private fun DriveApi.DriveHttpException.isQuota() =
        code == 403 && message?.contains("storageQuotaExceeded") == true

    /** Runs [block]; if the token expired, refreshes it once (shared across workers) and retries. */
    private suspend fun <T> withAuth(api: DriveApi, block: () -> T): T {
        val used = api.token
        return try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: DriveApi.AuthException) {
            authLock.withLock {
                if (api.token == used) {
                    DriveAuth.clearToken(applicationContext, used)
                    api.token = DriveAuth.silentToken(applicationContext) ?: throw e
                    Log.i(TAG, "Refreshed Drive token")
                }
            }
            withContext(Dispatchers.IO) { block() }
        }
    }

    private class Download(val file: DriveApi.DriveFile, val bucketId: Long, val path: String, val replace: Media? = null)

    private suspend fun runSync(api: DriveApi, settings: Settings): Result = coroutineScope {
        val dao = app.db.sync()
        val folders = dao.folders().filter { it.enabled }.associateBy { it.bucketId }

        // ---------- Resolve Drive folders ----------
        val rootId = settings.driveRootId?.takeIf { withAuth(api) { api.isFolderAlive(it) } }
            ?: withAuth(api) { api.ensureFolder(settings.rootFolderName, null) }.also { id ->
                app.prefs.update { it[Keys.DRIVE_ROOT] = id }
                dao.resetDriveFolders()
            }
        val folderOf = HashMap<Long, String>()
        for ((bucketId, f) in folders) {
            folderOf[bucketId] = if (settings.flatUpload) rootId else {
                val known = f.driveFolderId?.takeIf { withAuth(api) { api.isFolderAlive(it) } }
                (known ?: withAuth(api) { api.ensureFolder(f.name, rootId) }).also {
                    if (it != f.driveFolderId) dao.setDriveFolder(bucketId, it)
                }
            }
        }

        // ---------- List every Drive folder once, in parallel ----------
        val listings: Map<String, List<DriveApi.DriveFile>> = folderOf.values.distinct()
            .map { id -> async { id to withAuth(api) { api.listChildren(id) } } }
            .awaitAll().toMap()

        // ---------- Plan uploads (dedupe against Drive) ----------
        val local = app.mediaRepo.loadAll()
        // Forget links to files that are no longer on this device: the Drive copy is then downloaded again,
        // so the device always mirrors Drive (delete in Drive / on the PC to remove a photo everywhere).
        run {
            val localIds = local.mapTo(HashSet()) { it.id }
            val stale = dao.allUploads().map { it.mediaId }.filter { it !in localIds }
            stale.chunked(500).forEach { dao.deleteUploads(it) }
            if (stale.isNotEmpty()) Log.i(TAG, "Forgot ${stale.size} links to files no longer on this device")
        }
        val linkedMedia = dao.uploadedIds().toHashSet()
        val upQueue = ArrayList<Media>()
        var linkedNow = 0
        for (m in local) {
            if (m.bucketId !in folders || m.id in linkedMedia) continue
            val match = listings[folderOf.getValue(m.bucketId)].orEmpty().firstOrNull {
                it.name.equals(m.name, ignoreCase = true) && (m.size <= 0 || it.size <= 0 || it.size == m.size)
            }
            if (match != null) {
                dao.insertUpload(UploadEntity(m.id, m.bucketId, match.id, m.size, System.currentTimeMillis()))
                linkedNow++
            } else upQueue += m
        }
        upQueue.sortByDescending { it.dateTaken } // newest first: most valuable

        // ---------- Plan downloads (files that only exist in Drive) ----------
        val downQueue = ArrayList<Download>()
        if (settings.downloadFromDrive) {
            val linkedDrive = dao.linkedDriveIds().toHashSet()
            val namesByFolder = HashMap<String, HashSet<String>>()
            val targetByFolder = LinkedHashMap<String, Pair<Long, String>>()
            for ((bucketId, f) in folders) {
                val folderId = folderOf.getValue(bucketId)
                val inBucket = local.filter { it.bucketId == bucketId }
                namesByFolder.getOrPut(folderId) { HashSet() }.addAll(inBucket.map { it.name.lowercase() })
                if (folderId !in targetByFolder) {
                    targetByFolder[folderId] = bucketId to (inBucket.firstOrNull()?.relativePath ?: "DCIM/${f.name}/")
                }
            }
            for ((folderId, target) in targetByFolder) {
                val names = namesByFolder[folderId].orEmpty()
                for (df in listings[folderId].orEmpty()) {
                    if (df.id in linkedDrive) continue
                    if (!(df.mimeType.startsWith("image/") || df.mimeType.startsWith("video/"))) continue
                    if (df.name.lowercase() in names) continue
                    downQueue += Download(df, target.first, target.second)
                }
            }
            downQueue.sortByDescending { it.file.takenMs }

            // Files that changed in Drive (e.g. dates fixed on the PC): same linked file, new size,
            // and not edited on this device since we linked it -> refresh the local copy.
            val links = dao.allUploads().associateBy { it.mediaId }
            val driveById = HashMap<String, DriveApi.DriveFile>()
            listings.values.forEach { l -> l.forEach { driveById[it.id] = it } }
            for (m in local) {
                if (m.bucketId !in folders) continue
                val link = links[m.id] ?: continue
                val df = driveById[link.driveFileId] ?: continue
                if (df.size <= 0 || m.size <= 0 || df.size == m.size) continue
                if (m.dateModified * 1000 > link.uploadedAt + 120_000) continue // edited here: keep local version
                downQueue += Download(df, m.bucketId, m.relativePath, replace = m)
            }
        }
        Log.i(TAG, "Plan: upload=${upQueue.size} download=${downQueue.size} linkedExisting=$linkedNow")

        // ---------- Transfer: both directions at once ----------
        val upDone = AtomicInteger(0)
        val downDone = AtomicInteger(0)
        val failures = AtomicInteger(0)
        val stopAll = AtomicBoolean(false)
        val updated = AtomicInteger(0)
        val needsPermission = ArrayList<Long>()
        val lastNameRef = java.util.concurrent.atomic.AtomicReference("")

        val reporter = launch {
            while (isActive) {
                val u = upDone.get()
                val d = downDone.get()
                setProgress(
                    workDataOf(
                        KEY_DONE to u + d, KEY_TOTAL to upQueue.size + downQueue.size, KEY_NAME to lastNameRef.get(),
                        KEY_UP_DONE to u, KEY_UP_TOTAL to upQueue.size,
                        KEY_DOWN_DONE to d, KEY_DOWN_TOTAL to downQueue.size,
                    )
                )
                try {
                    setForeground(foreground(u + d, upQueue.size + downQueue.size, lastNameRef.get()))
                } catch (_: Exception) {
                }
                delay(800)
            }
        }

        val uploads = launch {
            pool(upQueue) { m ->
                lastNameRef.set(m.name)
                try {
                    val fileId = withAuth(api) { api.upload(applicationContext, m, folderOf.getValue(m.bucketId)) }
                    dao.insertUpload(UploadEntity(m.id, m.bucketId, fileId, m.size, System.currentTimeMillis()))
                } catch (_: FileNotFoundException) {
                    // deleted meanwhile
                } catch (e: DriveApi.DriveHttpException) {
                    if (e.isQuota()) {
                        stopAll.set(true)
                        Notifications.alert(applicationContext, "Google Drive is full", "Free up space to continue backing up.")
                    }
                    failures.incrementAndGet(); Log.w(TAG, "Upload failed ${m.name}: ${e.message}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failures.incrementAndGet(); Log.w(TAG, "Upload failed ${m.name}", e)
                }
                upDone.incrementAndGet()
                !stopAll.get()
            }
        }

        val downloads = launch {
            pool(downQueue) { d ->
                if (!hasRoomFor(d.file.size)) {
                    Notifications.alert(applicationContext, "Phone storage is full", "Stopped downloading from Google Drive.")
                    return@pool false
                }
                lastNameRef.set(d.file.name)
                try {
                    val target = d.replace
                    if (target != null) {
                        withAuth(api) {
                            applicationContext.contentResolver.openOutputStream(target.uri, "wt")!!.use { api.download(d.file.id, it) }
                        }
                        dao.insertUpload(UploadEntity(target.id, d.bucketId, d.file.id, d.file.size, System.currentTimeMillis()))
                        updated.incrementAndGet()
                    } else {
                        val newId = withAuth(api) { downloadInto(api, d.file, d.path) }
                        dao.insertUpload(UploadEntity(newId, d.bucketId, d.file.id, d.file.size, System.currentTimeMillis()))
                    }
                } catch (e: SecurityException) {
                    d.replace?.let { synchronized(needsPermission) { needsPermission += it.id } }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failures.incrementAndGet(); Log.w(TAG, "Download failed ${d.file.name}", e)
                }
                downDone.incrementAndGet()
                true
            }
        }

        uploads.join()
        downloads.join()
        reporter.cancelAndJoin()

        // ---------- Replacements: HEIC/MOV converted to JPG/MP4 in Drive (e.g. by Pika for Windows) ----------
        cleanupReplaced(folders.keys, folderOf, listings)
        if (needsPermission.isNotEmpty()) {
            app.prefs.update { it[Keys.PENDING_UPDATE] = needsPermission.joinToString(",") }
            Notifications.alert(
                applicationContext, "${needsPermission.size} photos were updated in Google Drive",
                "Open Pika → Cloud backup and tap Update to get the new versions (e.g. corrected dates).",
            )
        } else {
            app.prefs.update { it.remove(Keys.PENDING_UPDATE) }
        }
        Log.i(TAG, "Updated ${updated.get()} changed files from Drive; ${needsPermission.size} need permission")
        Log.i(TAG, "Sync done: uploaded=${upDone.get()} downloaded=${downDone.get()} failures=${failures.get()}")

        val now = System.currentTimeMillis()
        folders.keys.forEach { dao.setLastSync(it, now) }
        app.prefs.update { it[Keys.LAST_SYNC] = now }
        setProgress(workDataOf(KEY_DONE to 0, KEY_TOTAL to 0, KEY_NAME to ""))
        if (failures.get() > 0 && !stopAll.get()) Result.retry() else Result.success()
    }

    /**
     * If Drive now has "X.jpg"/"X.mp4" but no longer "X.heic"/"X.mov", and this device has both, the old local
     * HEIC/MOV is a leftover duplicate: delete it. Files we may not delete silently are queued for one-tap removal.
     */
    private suspend fun cleanupReplaced(
        buckets: Set<Long>,
        folderOf: Map<Long, String>,
        listings: Map<String, List<DriveApi.DriveFile>>,
    ) {
        val local = app.mediaRepo.loadAll().filter { it.bucketId in buckets }
        val pending = ArrayList<Long>()
        var removed = 0
        val byBucket = local.groupBy { it.bucketId }
        for ((bucketId, items) in byBucket) {
            val driveNames = listings[folderOf[bucketId]]?.map { it.name.lowercase() }?.toHashSet() ?: continue
            val localNames = items.map { it.name.lowercase() }.toHashSet()
            for (m in items) {
                val ext = m.name.substringAfterLast('.', "").lowercase()
                val newExts = when (ext) {
                    "heic", "heif" -> listOf("jpg", "jpeg")
                    "mov" -> listOf("mp4")
                    else -> continue
                }
                if (m.name.lowercase() in driveNames) continue // original still in Drive: not converted
                val base = m.name.substringBeforeLast('.').lowercase()
                val converted = newExts.any { e -> "$base.$e" in driveNames && "$base.$e" in localNames }
                if (!converted) continue
                try {
                    if (applicationContext.contentResolver.delete(m.uri, null, null) > 0) removed++ else pending += m.id
                } catch (_: SecurityException) {
                    pending += m.id
                } catch (_: Exception) {
                }
            }
        }
        if (removed > 0) Log.i(TAG, "Removed $removed old HEIC/MOV copies replaced by JPG/MP4")
        if (pending.isNotEmpty()) {
            app.prefs.update { it[Keys.PENDING_REPLACED] = pending.joinToString(",") }
            Notifications.alert(
                applicationContext, "Remove ${pending.size} old copies?",
                "These HEIC/MOV files were converted to JPG/MP4 in Google Drive. Open Pika → Cloud backup to remove the old copies.",
            )
        } else {
            app.prefs.update { it.remove(Keys.PENDING_REPLACED) }
        }
    }

    /** Runs [block] over [items] with [PARALLEL] concurrent workers; a worker stops when block returns false. */
    private suspend fun <T> pool(items: List<T>, block: suspend (T) -> Boolean) = coroutineScope {
        if (items.isEmpty()) return@coroutineScope
        val channel = Channel<T>(Channel.UNLIMITED)
        items.forEach { channel.trySend(it) }
        channel.close()
        repeat(minOf(PARALLEL, items.size)) {
            launch(Dispatchers.IO) {
                for (item in channel) {
                    if (isStopped || !block(item)) break
                }
            }
        }
    }

    private fun hasRoomFor(bytes: Long): Boolean = try {
        val stat = android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path)
        stat.availableBytes > bytes.coerceAtLeast(0) + 500L * 1024 * 1024
    } catch (_: Exception) {
        true
    }

    /** Downloads a Drive file into the phone folder [relPath]; returns the new MediaStore id. */
    private fun downloadInto(api: DriveApi, df: DriveApi.DriveFile, relPath: String): Long {
        val isVideo = df.mimeType.startsWith("video/")
        val path = if (MediaOps.allowed(relPath, isVideo) || (isVideo && relPath.startsWith("Pictures/"))) relPath
        else "DCIM/" + relPath.trimEnd('/').substringAfterLast('/') + "/"
        val collection = if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val resolver = applicationContext.contentResolver
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, df.name)
            put(MediaStore.MediaColumns.MIME_TYPE, df.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            if (df.takenMs > 0) put(MediaStore.MediaColumns.DATE_TAKEN, df.takenMs)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, cv) ?: throw IOException("Couldn't create ${df.name}")
        try {
            resolver.openOutputStream(uri)!!.use { api.download(df.id, it) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return ContentUris.parseId(uri)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    companion object {
        private const val TAG = "PikaSync"
        /** Concurrent transfers per direction. */
        private const val PARALLEL = 4
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_NAME = "name"
        const val KEY_PHASE = "phase"
        const val KEY_UP_DONE = "up_done"
        const val KEY_UP_TOTAL = "up_total"
        const val KEY_DOWN_DONE = "down_done"
        const val KEY_DOWN_TOTAL = "down_total"
        const val PERIODIC = "pika_sync_periodic"
        const val NOW = "pika_sync_now"

        private fun constraints(s: Settings, manual: Boolean) = Constraints.Builder()
            .setRequiredNetworkType(if (s.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresCharging(!manual && s.chargingOnly)
            .setRequiresBatteryNotLow(!manual)
            .build()

        fun schedule(context: Context, s: Settings, hasFolders: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!s.driveConnected || !hasFolders) {
                wm.cancelUniqueWork(PERIODIC)
                return
            }
            val req = PeriodicWorkRequestBuilder<SyncWorker>(s.intervalHours.toLong().coerceAtLeast(1), TimeUnit.HOURS)
                .setConstraints(constraints(s, manual = false))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun syncNow(context: Context, s: Settings) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints(s, manual = true))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, req)
        }

        fun cancelAll(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(PERIODIC)
            wm.cancelUniqueWork(NOW)
        }
    }
}
