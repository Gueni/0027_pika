package com.pika.gallery.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

data class IndexState(val running: Boolean = false, val done: Int = 0, val total: Int = 0)

/**
 * Reads GPS + camera info out of every photo/video once and caches it in Room,
 * then reverse-geocodes ~1 km cells into place names.
 */
class MetaIndexer(
    private val context: Context,
    private val db: AppDatabase,
    scope: CoroutineScope,
) {
    private class Request(val items: List<Media>, val clear: Boolean, val n: Long)

    private val _state = MutableStateFlow(IndexState())
    val state = _state.asStateFlow()
    private val requests = MutableStateFlow<Request?>(null)
    private var counter = 0L

    init {
        scope.launch(Dispatchers.IO) {
            requests.filterNotNull().collect { req ->
                try {
                    if (req.clear) db.meta().clear()
                    run(req.items)
                } catch (e: Exception) {
                    _state.value = IndexState()
                }
            }
        }
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun submit(items: List<Media>, clear: Boolean = false) {
        requests.value = Request(items, clear, ++counter)
    }

    private suspend fun run(items: List<Media>) {
        if (!hasLocationPermission()) return
        val dao = db.meta()
        val stamps = dao.stamps().associate { it.mediaId to it.dateModified }
        val ids = items.mapTo(HashSet()) { it.id }
        stamps.keys.filter { it !in ids }.chunked(500).forEach { dao.delete(it) }

        // One-time re-scan when the reader improves (v2: iPhone .MOV locations).
        val prefs = context.getSharedPreferences("indexer", Context.MODE_PRIVATE)
        val recheck: Set<Long> = if (prefs.getInt("version", 1) < INDEX_VERSION) {
            dao.idsWithoutTaken().toHashSet()
        } else emptySet()
        val todo = items.filter { stamps[it.id] != it.dateModified || it.id in recheck }
        if (todo.isNotEmpty()) {
            _state.value = IndexState(true, 0, todo.size)
            val buf = ArrayList<MetaEntity>(64)
            todo.forEachIndexed { i, m ->
                buf += read(m)
                if (buf.size >= 64 || i == todo.lastIndex) {
                    dao.upsert(buf.toList())
                    buf.clear()
                    _state.value = IndexState(true, i + 1, todo.size)
                }
            }
        }
        // Only mark the re-scan done once it finished (the app may be killed half-way).
        prefs.edit().putInt("version", INDEX_VERSION).apply()
        _state.value = IndexState(false, todo.size, todo.size)
        geocode()
    }

    private fun read(m: Media): MetaEntity {
        var latLng: DoubleArray? = null
        var make: String? = null
        var model: String? = null
        var taken: Long? = null
        val original = try {
            MediaStore.setRequireOriginal(m.uri)
        } catch (_: Exception) {
            m.uri
        }
        try {
            if (m.isVideo) {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(context, original)
                    latLng = parseIso6709(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
                    make = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)?.ifBlank { null }
                    taken = parseVideoDate(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE))
                } finally {
                    r.release()
                }
                // iPhone .MOV: location lives in QuickTime metadata Android doesn't parse.
                if (latLng == null) latLng = QuickTimeLocation.read(context, original)
            } else {
                val pfd = context.contentResolver.openFileDescriptor(original, "r")
                if (pfd != null) {
                    pfd.use {
                        val exif = ExifInterface(it.fileDescriptor)
                        val ll = exif.latLong
                        if (ll != null && !(ll[0] == 0.0 && ll[1] == 0.0)) latLng = ll
                        make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.ifBlank { null }
                        model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.ifBlank { null }
                        taken = parseExifDate(exif)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        val ll = latLng
        return MetaEntity(
            mediaId = m.id,
            dateModified = m.dateModified,
            lat = ll?.get(0),
            lng = ll?.get(1),
            make = make,
            model = model,
            placeKey = ll?.let { placeKey(it[0], it[1]) },
            taken = taken,
        )
    }

    private suspend fun geocode() {
        if (!Geocoder.isPresent()) return
        val keys = db.meta().unresolvedPlaceKeys().take(400)
        if (keys.isEmpty()) return
        val geocoder = Geocoder(context, Locale.getDefault())
        for (k in keys) {
            val parts = k.split(",")
            val lat = parts.getOrNull(0)?.toDoubleOrNull() ?: continue
            val lng = parts.getOrNull(1)?.toDoubleOrNull() ?: continue
            val address = try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            } catch (_: IOException) {
                return // offline: try again next time
            } catch (_: Exception) {
                null
            }
            val name = address?.locality ?: address?.subAdminArea ?: address?.adminArea
                ?: address?.countryName ?: ""
            val subtitle = listOfNotNull(
                address?.adminArea?.takeIf { it != name },
                address?.countryName?.takeIf { it != name },
            ).joinToString(", ").ifBlank { null }
            db.places().upsert(PlaceEntity(k, name, subtitle))
        }
    }

    companion object {
        private const val INDEX_VERSION = 4

        private val EXIF_FMT = java.time.format.DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

        /** EXIF date taken (local time of the camera, or with its stored offset). */
        fun parseExifDate(exif: ExifInterface): Long? {
            for ((tag, offTag) in listOf(
                ExifInterface.TAG_DATETIME_ORIGINAL to ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
                ExifInterface.TAG_DATETIME_DIGITIZED to ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
                ExifInterface.TAG_DATETIME to ExifInterface.TAG_OFFSET_TIME,
            )) {
                val raw = exif.getAttribute(tag)?.trim() ?: continue
                try {
                    val ldt = java.time.LocalDateTime.parse(raw.take(19), EXIF_FMT)
                    if (ldt.year < 1990) continue
                    val off = exif.getAttribute(offTag)?.trim()
                    val zone = if (off != null) java.time.ZoneOffset.of(off) else java.time.ZoneId.systemDefault()
                    return ldt.atZone(zone).toInstant().toEpochMilli()
                } catch (_: Exception) {
                }
            }
            return null
        }

        private val VIDEO_DATE = Regex("""(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})""")

        /** MediaMetadataRetriever date, e.g. 20230205T124630.000Z (UTC). */
        fun parseVideoDate(s: String?): Long? {
            val m = VIDEO_DATE.find(s ?: return null) ?: return null
            val g = m.groupValues.drop(1).map { it.toInt() }
            if (g[0] < 1990) return null
            return try {
                java.time.ZonedDateTime.of(g[0], g[1], g[2], g[3], g[4], g[5], 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { null }
        }

        fun placeKey(lat: Double, lng: Double): String =
            String.format(Locale.US, "%.2f,%.2f", lat, lng)

        private val ISO6709 = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")

        fun parseIso6709(s: String?): DoubleArray? {
            if (s.isNullOrBlank()) return null
            val m = ISO6709.find(s) ?: return null
            val lat = m.groupValues[1].toDoubleOrNull() ?: return null
            val lng = m.groupValues[2].toDoubleOrNull() ?: return null
            if (lat == 0.0 && lng == 0.0) return null
            return doubleArrayOf(lat, lng)
        }
    }
}
