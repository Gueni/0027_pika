package com.pika.gallery.ui

import android.app.Application
import android.app.PendingIntent
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pika.gallery.PikaApp
import com.pika.gallery.data.Album
import com.pika.gallery.data.Fmt
import com.pika.gallery.data.GeoMedia
import com.pika.gallery.data.Keys
import com.pika.gallery.data.Media
import com.pika.gallery.data.MediaOps
import com.pika.gallery.data.Memory
import com.pika.gallery.data.MetaEntity
import com.pika.gallery.data.PlaceEntity
import com.pika.gallery.data.PlaceGroup
import com.pika.gallery.data.Settings
import com.pika.gallery.data.Suggestion
import com.pika.gallery.data.SyncFolderEntity
import com.pika.gallery.sync.DriveApi
import com.pika.gallery.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs

enum class SearchFilter(val label: String) {
    ALL("All"), PHOTOS("Photos"), VIDEOS("Videos"), FAVORITES("Favorites"), LOCATION("With location")
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val pika = app as PikaApp
    private val repo = pika.mediaRepo
    private val prefs = pika.prefs
    private val db = pika.db
    val indexer = pika.indexer

    private val _media = MutableStateFlow<List<Media>>(emptyList())
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _trash = MutableStateFlow<List<Media>>(emptyList())
    val trash: StateFlow<List<Media>> = _trash.asStateFlow()

    val settings: StateFlow<Settings> =
        prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val indexState = indexer.state

    val meta: StateFlow<Map<Long, MetaEntity>> = db.meta().observeAll()
        .map { l -> l.associateBy { it.mediaId } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val places: StateFlow<Map<String, PlaceEntity>> = db.places().observeAll()
        .map { l -> l.associateBy { it.key } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** All media, with dates Android missed filled in from the file's own EXIF / video metadata. */
    val media: StateFlow<List<Media>> = combine(_media, meta) { list, mt ->
        if (list.none { !it.takenKnown }) list
        else list.map { m ->
            if (m.takenKnown) m else mt[m.id]?.taken?.let { m.copy(dateTaken = it) } ?: m
        }.sortedByDescending { it.dateTaken }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<Album>> = media.map(::buildAlbums)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<Media>> = media.map { l -> l.filter { it.isFavorite } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val videos: StateFlow<List<Media>> = media.map { l -> l.filter { it.isVideo } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val geo: StateFlow<List<GeoMedia>> = combine(media, meta) { ms, mt ->
        ms.mapNotNull { m ->
            val e = mt[m.id]
            val lat = e?.lat
            val lng = e?.lng
            if (lat != null && lng != null) GeoMedia(m, lat, lng) else null
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val placeGroups: StateFlow<List<PlaceGroup>> = combine(geo, meta, places) { g, mt, pl ->
        val groups = LinkedHashMap<String, MutableList<Media>>()
        val subs = HashMap<String, String?>()
        for (item in g) {
            val place = pl[mt[item.media.id]?.placeKey] ?: continue
            if (place.name.isBlank()) continue
            groups.getOrPut(place.name) { ArrayList() }.add(item.media)
            if (place.name !in subs) subs[place.name] = place.subtitle
        }
        groups.map { (name, items) -> PlaceGroup(name, subs[name], items.first(), items) }
            .sortedByDescending { it.items.size }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<Memory>> = media.map(::buildMemories)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Lower-cased text per item used by search. */
    private val searchIndex: StateFlow<Map<Long, String>> = combine(media, meta, places) { ms, mt, pl ->
        ms.associate { m ->
            val e = mt[m.id]
            val p = pl[e?.placeKey]
            val text = buildString {
                append(m.name).append(' ').append(m.bucketName).append(' ')
                append(Fmt.monthName(m.dateTaken)).append(' ').append(Fmt.localDate(m.dateTaken).year).append(' ')
                append(if (m.isVideo) "video videos " else "photo photos picture ")
                if (m.isFavorite) append("favorite favourite ")
                if (e?.make != null) append(e.make).append(' ')
                if (e?.model != null) append(e.model).append(' ')
                if (p != null) append(p.name).append(' ').append(p.subtitle ?: "")
            }
            m.id to text.lowercase()
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val suggestions: StateFlow<Triple<List<Suggestion>, List<Suggestion>, List<Suggestion>>> =
        combine(placeGroups, meta, media) { pg, mt, ms ->
            val placeS = pg.take(12).map { Suggestion(it.name, it.items.size) }
            val cams = mt.values.mapNotNull { it.model }.groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }.take(8).map { Suggestion(it.key, it.value) }
            val years = ms.groupingBy { Fmt.localDate(it.dateTaken).year }.eachCount()
                .entries.sortedByDescending { it.key }.map { Suggestion(it.key.toString(), it.value) }
            Triple(placeS, cams, years)
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, Triple(emptyList(), emptyList(), emptyList()))

    // Cloud sync
    val syncFolders: StateFlow<List<SyncFolderEntity>> = db.sync().observeFolders()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val uploadCounts: StateFlow<Map<Long, Int>> = db.sync().observeUploadCounts()
        .map { l -> l.associate { it.bucketId to it.count } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // UI-shared state
    var selectionMode by mutableStateOf(false)
    val viewerItems = mutableStateListOf<Media>()
    var viewerStart by mutableIntStateOf(0)
    var pendingViewerNav by mutableStateOf(false)

    val intentRequests = MutableSharedFlow<IntentSenderRequest>(extraBufferCapacity = 1)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    private var observing = false

    @OptIn(FlowPreview::class)
    fun onPermissionGranted() {
        refresh()
        if (observing) return
        observing = true
        viewModelScope.launch {
            repo.changes().debounce(700).collect { refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val list = repo.loadAll()
            _media.value = list
            _loaded.value = true
            if (viewerItems.isNotEmpty()) {
                val byId = list.associateBy { it.id }
                for (i in viewerItems.indices) {
                    val fresh = byId[viewerItems[i].id] ?: continue
                    if (fresh != viewerItems[i]) viewerItems[i] = fresh
                }
            }
            indexer.submit(list)
        }
    }

    fun loadTrash() {
        viewModelScope.launch { _trash.value = repo.loadTrash() }
    }

    fun rebuildIndex() = indexer.submit(_media.value, clear = true)

    fun search(query: String, filter: SearchFilter): List<Media> {
        val idx = searchIndex.value
        val mt = meta.value
        val tokens = query.lowercase().split(' ', ',').filter { it.isNotBlank() }
        return _media.value.filter { m ->
            val passFilter = when (filter) {
                SearchFilter.ALL -> true
                SearchFilter.PHOTOS -> !m.isVideo
                SearchFilter.VIDEOS -> m.isVideo
                SearchFilter.FAVORITES -> m.isFavorite
                SearchFilter.LOCATION -> mt[m.id]?.lat != null
            }
            if (!passFilter) return@filter false
            if (tokens.isEmpty()) return@filter true
            val hay = idx[m.id] ?: return@filter false
            tokens.all { hay.contains(it) }
        }
    }

    // ---------- Viewer ----------

    fun openViewer(items: List<Media>, index: Int) {
        viewerItems.clear()
        viewerItems.addAll(items)
        viewerStart = index.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    }

    fun openExternal(uri: Uri, mime: String?) {
        viewModelScope.launch {
            val list = if (_loaded.value) _media.value else repo.loadAll()
            val id = if (uri.authority == MediaStore.AUTHORITY) {
                try {
                    ContentUris.parseId(uri)
                } catch (_: Exception) {
                    -1L
                }
            } else -1L
            val idx = if (id >= 0) list.indexOfFirst { it.id == id } else -1
            if (idx >= 0) {
                openViewer(list, idx)
            } else {
                openViewer(listOf(adHoc(uri, mime)), 0)
            }
            pendingViewerNav = true
        }
    }

    private suspend fun adHoc(uri: Uri, mime: String?): Media = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        var name = uri.lastPathSegment ?: "File"
        var size = 0L
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { name = it }
                        size = c.getLong(1)
                    }
                }
        } catch (_: Exception) {
        }
        val type = mime ?: resolver.getType(uri) ?: "image/*"
        Media(
            id = -uri.hashCode().toLong().let { if (it == 0L) 1L else abs(it) }, uri = uri, name = name, mimeType = type,
            isVideo = type.startsWith("video"), dateTaken = System.currentTimeMillis(),
            dateModified = 0, size = size, width = 0, height = 0, durationMs = 0,
            bucketId = 0, bucketName = "", relativePath = "", isFavorite = false,
        )
    }

    // ---------- MediaStore write actions (system confirmation) ----------

    private sealed interface Pending {
        val ids: Set<Long>

        data class Trash(override val ids: Set<Long>) : Pending
        data class Restore(override val ids: Set<Long>) : Pending
        data class Delete(override val ids: Set<Long>) : Pending
        data class Favorite(override val ids: Set<Long>, val value: Boolean) : Pending
        class Write(override val ids: Set<Long>, val action: suspend () -> String) : Pending
    }

    private var pending: Pending? = null

    private fun request(p: Pending, build: () -> PendingIntent) {
        try {
            val pi = build()
            pending = p
            intentRequests.tryEmit(IntentSenderRequest.Builder(pi.intentSender).build())
        } catch (e: Exception) {
            android.util.Log.w("PikaOps", "request failed", e); messages.tryEmit("Not possible: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private val resolver get() = getApplication<Application>().contentResolver

    // ----- Android 10 (API 29) has no trash/favorite/bulk-write requests: per-file consent instead -----

    private val legacy get() = android.os.Build.VERSION.SDK_INT < 30

    /** Items waiting for the "delete permanently?" confirmation on Android 10. */
    var confirmDeleteLegacy by mutableStateOf<List<Media>?>(null)
    private var legacyConsent: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    /** Makes sure we may write [uri]; on Android 10 shows the system consent for files owned by other apps. */
    private suspend fun consentLegacy(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            resolver.openFileDescriptor(uri, "rw")?.close()
            true
        } catch (e: android.app.RecoverableSecurityException) {
            val d = kotlinx.coroutines.CompletableDeferred<Boolean>()
            legacyConsent = d
            intentRequests.emit(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
            d.await()
        } catch (_: Exception) {
            false
        }
    }

    private fun writeLegacy(items: List<Media>, action: suspend () -> String) {
        viewModelScope.launch {
            for (m in items) {
                if (!consentLegacy(m.uri)) {
                    messages.tryEmit("Permission denied")
                    return@launch
                }
            }
            messages.tryEmit(action())
            refresh()
        }
    }

    fun deleteLegacy(items: List<Media>) {
        confirmDeleteLegacy = null
        viewModelScope.launch {
            val deleted = HashSet<Long>()
            for (m in items) {
                if (!consentLegacy(m.uri)) continue
                val n = withContext(Dispatchers.IO) { runCatching { resolver.delete(m.uri, null, null) }.getOrDefault(0) }
                if (n > 0) deleted += m.id
            }
            viewerItems.removeAll { it.id in deleted }
            _media.update { l -> l.filterNot { it.id in deleted } }
            messages.tryEmit("Deleted ${deleted.size} permanently")
            refresh()
        }
    }

    fun trash(items: List<Media>) {
        if (items.isEmpty()) return
        if (legacy) { confirmDeleteLegacy = items; return }
        request(Pending.Trash(items.map { it.id }.toSet())) {
            MediaStore.createTrashRequest(resolver, items.map { it.uri }, true)
        }
    }

    fun restore(items: List<Media>) {
        if (items.isEmpty()) return
        if (legacy) { messages.tryEmit("Trash needs Android 11 or newer"); return }
        request(Pending.Restore(items.map { it.id }.toSet())) {
            MediaStore.createTrashRequest(resolver, items.map { it.uri }, false)
        }
    }

    fun deleteForever(items: List<Media>) {
        if (items.isEmpty()) return
        if (legacy) { confirmDeleteLegacy = items; return }
        request(Pending.Delete(items.map { it.id }.toSet())) {
            MediaStore.createDeleteRequest(resolver, items.map { it.uri })
        }
    }

    fun setFavorite(items: List<Media>, value: Boolean) {
        if (items.isEmpty()) return
        if (legacy) { messages.tryEmit("Favorites need Android 11 or newer"); return }
        request(Pending.Favorite(items.map { it.id }.toSet(), value)) {
            MediaStore.createFavoriteRequest(resolver, items.map { it.uri }, value)
        }
    }

    fun onIntentResult(ok: Boolean) {
        legacyConsent?.let { d ->
            legacyConsent = null
            d.complete(ok)
            return
        }
        val p = pending ?: return
        pending = null
        if (!ok) return
        when (p) {
            is Pending.Write -> {
                viewModelScope.launch {
                    messages.tryEmit(p.action())
                    refresh()
                }
                return
            }
            is Pending.Trash, is Pending.Delete -> {
                viewerItems.removeAll { it.id in p.ids }
                _media.update { l -> l.filterNot { it.id in p.ids } }
                _trash.update { l -> l.filterNot { it.id in p.ids } }
                messages.tryEmit(
                    if (p is Pending.Trash) "Moved ${p.ids.size} to trash" else "Deleted ${p.ids.size} permanently"
                )
            }
            is Pending.Restore -> {
                _trash.update { l -> l.filterNot { it.id in p.ids } }
                messages.tryEmit("Restored ${p.ids.size}")
            }
            is Pending.Favorite -> {
                for (i in viewerItems.indices) {
                    val m = viewerItems[i]
                    if (m.id in p.ids) viewerItems[i] = m.copy(isFavorite = p.value)
                }
                _media.update { l -> l.map { if (it.id in p.ids) it.copy(isFavorite = p.value) else it } }
            }
        }
        refresh()
    }

    // ---------- Move / copy / rename / edit ----------

    var editorTarget by mutableStateOf<Media?>(null)

    private val app get() = getApplication<Application>()

    fun moveTo(items: List<Media>, relPath: String) {
        val list = items.filter { it.id > 0 }
        if (list.isEmpty()) return
        if (legacy) { writeLegacy(list) { MediaOps.move(app, list, relPath).message("Moved") }; return }
        request(Pending.Write(list.map { it.id }.toSet()) {
            MediaOps.move(app, list, relPath).message("Moved")
        }) { MediaStore.createWriteRequest(resolver, list.map { it.uri }) }
    }

    fun copyTo(items: List<Media>, relPath: String) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            messages.tryEmit(MediaOps.copy(app, items, relPath).message("Copied"))
            refresh()
        }
    }

    fun rename(item: Media, newName: String) {
        if (legacy) {
            writeLegacy(listOf(item)) { if (MediaOps.rename(app, item, newName)) "Renamed" else "Couldn't rename" }
            return
        }
        request(Pending.Write(setOf(item.id)) {
            if (MediaOps.rename(app, item, newName)) "Renamed" else "Couldn't rename"
        }) { MediaStore.createWriteRequest(resolver, listOf(item.uri)) }
    }

    fun saveEdited(item: Media, bitmap: android.graphics.Bitmap, overwrite: Boolean) {
        if (overwrite && legacy) {
            writeLegacy(listOf(item)) { if (MediaOps.saveEdited(app, item, bitmap, true)) "Saved" else "Couldn't save" }
        } else if (overwrite) {
            request(Pending.Write(setOf(item.id)) {
                if (MediaOps.saveEdited(app, item, bitmap, true)) "Saved" else "Couldn't save"
            }) { MediaStore.createWriteRequest(resolver, listOf(item.uri)) }
        } else {
            viewModelScope.launch {
                messages.tryEmit(if (MediaOps.saveEdited(app, item, bitmap, false)) "Saved as a copy" else "Couldn't save")
                refresh()
            }
        }
    }

    /** Folders offered as move/copy targets (only paths Android accepts for media). */
    fun folderTargets(): List<Pair<String, String>> =
        albums.value.map { it.name to it.relativePath }
            .filter { (_, p) -> p.startsWith("DCIM/") || p.startsWith("Pictures/") || p.startsWith("Movies/") }
            .distinctBy { it.second }

    // ---------- Settings ----------

    fun setGridColumns(n: Int) = viewModelScope.launch { prefs.update { it[Keys.GRID] = n.coerceIn(2, 7) } }
    fun setSort(sortBy: Int? = null, desc: Boolean? = null, groupBy: Int? = null) = viewModelScope.launch {
        prefs.update {
            sortBy?.let { v -> it[Keys.SORT_BY] = v }
            desc?.let { v -> it[Keys.SORT_DESC] = v }
            groupBy?.let { v -> it[Keys.GROUP_BY] = v }
        }
    }
    fun setTheme(mode: Int) = viewModelScope.launch { prefs.update { it[Keys.THEME] = mode } }
    fun setDynamic(on: Boolean) = viewModelScope.launch { prefs.update { it[Keys.DYNAMIC] = on } }
    fun setAmoled(on: Boolean) = viewModelScope.launch { prefs.update { it[Keys.AMOLED] = on } }

    // ---------- Google Drive ----------

    fun onDriveAuthorized(token: String?) {
        viewModelScope.launch {
            if (token == null) {
                messages.tryEmit("Google didn't return an access token")
                return@launch
            }
            val email = withContext(Dispatchers.IO) {
                try {
                    DriveApi(token).aboutEmail()
                } catch (_: Exception) {
                    null
                }
            }
            val previous = settings.value.driveEmail
            if (email != null && previous != null && previous != email) {
                // Different account: forget what was uploaded to the old one.
                db.sync().clearUploads()
                db.sync().resetDriveFolders()
                prefs.update { it.remove(Keys.DRIVE_ROOT) }
            }
            prefs.update {
                it[Keys.DRIVE_CONNECTED] = true
                if (email != null) it[Keys.DRIVE_EMAIL] = email
            }
            messages.tryEmit("Connected to Google Drive")
            reschedule()
        }
    }

    fun disconnectDrive() {
        viewModelScope.launch {
            prefs.update { it[Keys.DRIVE_CONNECTED] = false }
            SyncWorker.cancelAll(getApplication())
        }
    }

    fun setFolderSync(album: Album, enabled: Boolean) {
        viewModelScope.launch {
            val existing = syncFolders.value.firstOrNull { it.bucketId == album.bucketId }
            db.sync().upsertFolder(
                existing?.copy(enabled = enabled, name = album.name)
                    ?: SyncFolderEntity(album.bucketId, album.name, enabled, null, 0L)
            )
            reschedule()
            if (enabled && settings.value.driveConnected) syncNow()
        }
    }

    fun updateSync(wifiOnly: Boolean? = null, charging: Boolean? = null, interval: Int? = null, rootName: String? = null) {
        viewModelScope.launch {
            prefs.update {
                wifiOnly?.let { v -> it[Keys.WIFI_ONLY] = v }
                charging?.let { v -> it[Keys.CHARGING_ONLY] = v }
                interval?.let { v -> it[Keys.INTERVAL] = v }
                rootName?.let { v ->
                    it[Keys.ROOT_NAME] = v
                    it.remove(Keys.DRIVE_ROOT)
                }
            }
            if (rootName != null) db.sync().resetDriveFolders()
            reschedule()
        }
    }

    fun syncNow() = SyncWorker.syncNow(getApplication(), settings.value)

    /** Lists sub-folders of a Drive folder ("root" = My Drive) for the destination picker. */
    suspend fun driveFolders(parentId: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val token = com.pika.gallery.sync.DriveAuth.silentToken(app) ?: throw IllegalStateException("Reconnect Google Drive first")
        DriveApi(token).listFolders(parentId)
    }

    suspend fun driveSearchFolders(query: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val token = com.pika.gallery.sync.DriveAuth.silentToken(app) ?: throw IllegalStateException("Reconnect Google Drive first")
        DriveApi(token).searchFolders(query)
    }

    fun setDriveRoot(id: String, name: String) {
        viewModelScope.launch {
            if (id == settings.value.driveRootId) return@launch
            prefs.update {
                it[Keys.DRIVE_ROOT] = id
                it[Keys.ROOT_NAME] = name
            }
            db.sync().resetDriveFolders()
            // Old links point at files in the previous Drive folder: re-match everything against the new one.
            db.sync().clearUploads()
            syncNow()
            messages.tryEmit("Backing up into \"$name\"")
        }
    }

    /** Android's bucket_id for a folder: hash of the lower-cased absolute directory path. */
    private fun bucketIdFor(relPath: String): Long =
        ("/storage/emulated/0/" + relPath.trim('/')).lowercase(java.util.Locale.ROOT).hashCode().toLong()

    /** Album folders inside the chosen Drive folder: (driveId, name). */
    suspend fun driveAlbumFolders(): List<Pair<String, String>> {
        val root = settings.value.driveRootId ?: return emptyList()
        return driveFolders(root)
    }

    /** Sync a Drive folder that doesn't exist on this device yet: it is downloaded into DCIM/<name>/. */
    fun setDriveOnlyFolderSync(driveId: String, name: String, enabled: Boolean) {
        viewModelScope.launch {
            db.sync().upsertFolder(SyncFolderEntity(bucketIdFor("DCIM/$name/"), name, enabled, driveId, 0L))
            reschedule()
            if (enabled && settings.value.driveConnected) syncNow()
        }
    }

    fun isDriveOnlyFolderEnabled(name: String): Boolean =
        syncFolders.value.any { it.bucketId == bucketIdFor("DCIM/$name/") && it.enabled }

    /** Lets the sync overwrite local copies of files that changed in Drive (one permission prompt for all). */
    fun allowUpdates() {
        val ids = settings.value.pendingUpdate.toHashSet()
        val items = _media.value.filter { it.id in ids }
        if (items.isEmpty()) {
            viewModelScope.launch { prefs.update { it.remove(Keys.PENDING_UPDATE) } }
            return
        }
        val after: suspend () -> String = {
            prefs.update { it.remove(Keys.PENDING_UPDATE) }
            syncNow()
            "Updating ${items.size} files from Drive…"
        }
        if (legacy) writeLegacy(items, after)
        else request(Pending.Write(ids, after)) { MediaStore.createWriteRequest(resolver, items.map { it.uri }) }
    }

    /** Removes old HEIC/MOV copies that were replaced by JPG/MP4 in Drive (asks once for permission). */
    fun removeReplaced() {
        val ids = settings.value.pendingReplaced.toHashSet()
        val items = _media.value.filter { it.id in ids }
        viewModelScope.launch { prefs.update { it.remove(Keys.PENDING_REPLACED) } }
        if (items.isEmpty()) { messages.tryEmit("Nothing left to remove"); return }
        trash(items)
    }

    fun setDownloadFromDrive(on: Boolean) {
        viewModelScope.launch {
            prefs.update { it[Keys.DOWNLOAD] = on }
            if (on) syncNow()
        }
    }

    fun setFlat(flat: Boolean) {
        viewModelScope.launch {
            prefs.update { it[Keys.FLAT] = flat }
            db.sync().resetDriveFolders()
        }
    }

    private suspend fun reschedule() {
        val s = prefs.settings.first()
        val has = db.sync().folders().any { it.enabled }
        SyncWorker.schedule(getApplication(), s, has)
    }

    // ---------- Builders ----------

    private fun buildAlbums(list: List<Media>): List<Album> {
        val groups = LinkedHashMap<Long, MutableList<Media>>()
        for (m in list) groups.getOrPut(m.bucketId) { ArrayList() }.add(m)
        return groups.map { (id, items) ->
            Album(
                bucketId = id,
                name = items.first().bucketName,
                relativePath = items.first().relativePath,
                cover = items.first(),
                count = items.size,
                videoCount = items.count { it.isVideo },
            )
        }.sortedWith(
            compareByDescending<Album> { it.relativePath.equals("DCIM/Camera/", true) }
                .thenByDescending { it.cover.dateTaken }
        )
    }

    private fun buildMemories(list: List<Media>): List<Memory> {
        val today = LocalDate.now()
        val byYear = HashMap<Int, MutableList<Media>>()
        for (m in list) {
            val d = Fmt.localDate(m.dateTaken)
            if (d.year >= today.year) continue
            val shifted = try {
                d.withYear(today.year)
            } catch (_: Exception) {
                continue
            }
            if (abs(shifted.toEpochDay() - today.toEpochDay()) <= 2) {
                byYear.getOrPut(today.year - d.year) { ArrayList() }.add(m)
            }
        }
        return byYear.entries.sortedBy { it.key }.map { Memory(it.key, it.value) }
    }
}
