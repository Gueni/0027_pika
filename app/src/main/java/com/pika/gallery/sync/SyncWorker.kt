package com.pika.gallery.sync

import android.content.Context
import android.content.pm.ServiceInfo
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
import com.pika.gallery.data.Settings
import com.pika.gallery.data.UploadEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val app = context.applicationContext as PikaApp

    override suspend fun getForegroundInfo(): ForegroundInfo = foreground(0, 0, "")

    private fun foreground(done: Int, total: Int, name: String) = ForegroundInfo(
        Notifications.SYNC_ID,
        Notifications.progress(applicationContext, done, total, name),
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
            runSync(token, settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DriveApi.AuthException) {
            DriveAuth.clearToken(applicationContext, token)
            Result.retry()
        } catch (e: DriveApi.DriveHttpException) {
            Log.w(TAG, "Drive error", e)
            if (e.code == 403 && e.message?.contains("storageQuotaExceeded") == true) {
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

    private suspend fun runSync(token: String, settings: Settings): Result {
        val api = DriveApi(token)
        val dao = app.db.sync()
        val folders = dao.folders().filter { it.enabled }.associateBy { it.bucketId }

        val rootId = settings.driveRootId?.takeIf { api.isFolderAlive(it) }
            ?: api.ensureFolder(settings.rootFolderName, null).also { id ->
                app.prefs.update { it[Keys.DRIVE_ROOT] = id }
                dao.resetDriveFolders()
            }

        val all = app.mediaRepo.loadAll()
        val uploaded = dao.uploadedIds().toHashSet()
        val todo = all.filter { it.bucketId in folders && it.id !in uploaded }.sortedBy { it.dateTaken }

        try {
            setForeground(foreground(0, todo.size, ""))
        } catch (_: Exception) {
            // Foreground start can be refused while the app is in the background; run anyway.
        }

        val folderIds = HashMap<Long, String>()
        for ((i, m) in todo.withIndex()) {
            if (isStopped) return Result.retry()
            val f = folders.getValue(m.bucketId)
            val folderId = folderIds[m.bucketId] ?: run {
                val alive = dao.folders().firstOrNull { it.bucketId == m.bucketId }?.driveFolderId
                    ?.takeIf { api.isFolderAlive(it) }
                val id = alive ?: api.ensureFolder(f.name, rootId)
                dao.setDriveFolder(m.bucketId, id)
                folderIds[m.bucketId] = id
                id
            }
            setProgress(workDataOf(KEY_DONE to i, KEY_TOTAL to todo.size, KEY_NAME to m.name))
            try {
                setForeground(foreground(i, todo.size, m.name))
            } catch (_: Exception) {
            }
            try {
                val fileId = api.upload(applicationContext, m, folderId)
                dao.insertUpload(UploadEntity(m.id, m.bucketId, fileId, m.size, System.currentTimeMillis()))
            } catch (_: FileNotFoundException) {
                // deleted while syncing — skip
            }
        }
        val now = System.currentTimeMillis()
        folders.keys.forEach { dao.setLastSync(it, now) }
        app.prefs.update { it[Keys.LAST_SYNC] = now }
        setProgress(workDataOf(KEY_DONE to todo.size, KEY_TOTAL to todo.size, KEY_NAME to ""))
        return Result.success()
    }

    companion object {
        private const val TAG = "PikaSync"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_NAME = "name"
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
