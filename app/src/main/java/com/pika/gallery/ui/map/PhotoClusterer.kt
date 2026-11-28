package com.pika.gallery.ui.map

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import com.pika.gallery.data.GeoMedia
import com.pika.gallery.data.Media
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import kotlin.math.max

/** Esri ArcGIS tiles use z/y/x ordering. */
private class EsriTileSource(name: String, service: String, maxZoom: Int, copyright: String) :
    OnlineTileSourceBase(
        name, 1, maxZoom, 256, "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/$service/MapServer/tile/"),
        copyright,
    ) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" +
            MapTileIndex.getY(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex)
}

enum class MapStyle(val label: String) { STANDARD("Map"), SATELLITE("Satellite"), DARK("Dark") }

object Tiles {
    private val standard: ITileSource = TileSourceFactory.MAPNIK
    private val satellite: ITileSource =
        EsriTileSource("EsriImagery", "World_Imagery", 19, "Imagery © Esri, Maxar, Earthstar Geographics")
    private val dark: ITileSource =
        EsriTileSource("EsriDarkGray", "Canvas/World_Dark_Gray_Base", 16, "© Esri, HERE, Garmin, © OpenStreetMap contributors")

    fun source(style: MapStyle): ITileSource = when (style) {
        MapStyle.STANDARD -> standard
        MapStyle.SATELLITE -> satellite
        MapStyle.DARK -> dark
    }

    fun attribution(style: MapStyle): String = when (style) {
        MapStyle.STANDARD -> "© OpenStreetMap contributors"
        MapStyle.SATELLITE -> "Imagery © Esri, Maxar, Earthstar Geographics"
        MapStyle.DARK -> "© Esri, HERE, Garmin, © OpenStreetMap contributors"
    }
}

/**
 * Groups geotagged media into screen-space clusters and renders each cluster as a
 * rounded photo thumbnail with a count badge (Google-Photos-style map).
 */
class PhotoClusterer(
    private val map: MapView,
    private val scope: CoroutineScope,
    private val accent: Int,
    private val onOpen: (List<GeoMedia>) -> Unit,
    private val onVisibleChanged: (List<GeoMedia>) -> Unit,
) {
    private val ctx = map.context
    private val density = ctx.resources.displayMetrics.density
    private val cellPx = (76 * density).toInt()
    private val iconPx = (56 * density).toInt()
    private val padPx = (8 * density)
    private var items: List<GeoMedia> = emptyList()
    private val markers = ArrayList<Marker>()
    private val thumbs = LruCache<Long, Bitmap>(500)
    private var loadJob: Job? = null

    init {
        map.addMapListener(DelayedMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                recluster(); return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                recluster(); return false
            }
        }, 120))
    }

    fun setItems(list: List<GeoMedia>) {
        items = list
        recluster()
    }

    fun fitAll(animated: Boolean = false) {
        if (items.isEmpty()) return
        whenLaidOut {
            val pts = items.map { GeoPoint(it.lat, it.lng) }
            val bb = BoundingBox.fromGeoPointsSafe(pts)
            if (bb.latitudeSpan < 0.01 && bb.longitudeSpanWithDateLine < 0.01) {
                map.controller.setZoom(14.0)
                map.controller.setCenter(bb.centerWithDateLine)
            } else {
                map.zoomToBoundingBox(bb.increaseByScale(1.35f), animated, (40 * density).toInt())
            }
        }
    }

    private fun whenLaidOut(block: () -> Unit) {
        if (map.width > 0 && map.height > 0) block()
        else map.addOnFirstLayoutListener { _, _, _, _, _ -> block() }
    }

    fun recluster() {
        if (map.width == 0 || map.height == 0) {
            whenLaidOut { recluster() }
            return
        }
        val proj = map.projection
        val bb = map.boundingBox
        val pt = Point()
        val buckets = LinkedHashMap<Long, MutableList<GeoMedia>>()
        val visible = ArrayList<GeoMedia>()
        for (g in items) {
            if (!bb.contains(g.lat, g.lng)) continue
            visible += g
            proj.toPixels(GeoPoint(g.lat, g.lng), pt)
            val key = (Math.floorDiv(pt.x, cellPx).toLong() shl 32) or (Math.floorDiv(pt.y, cellPx).toLong() and 0xffffffffL)
            buckets.getOrPut(key) { ArrayList() }.add(g)
        }

        map.overlays.removeAll(markers.toSet())
        markers.clear()
        loadJob?.cancel()

        val toLoad = ArrayList<Pair<Marker, List<GeoMedia>>>()
        for (cluster in buckets.values) {
            val rep = cluster.maxBy { it.media.dateTaken }
            val m = Marker(map)
            m.position = GeoPoint(rep.lat, rep.lng)
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            m.setPanToView(false)
            val cached = thumbs.get(rep.media.id)
            m.icon = BitmapDrawable(ctx.resources, buildIcon(cached, cluster.size))
            m.setOnMarkerClickListener { _, _ -> onTap(cluster); true }
            markers += m
            if (cached == null) toLoad += m to cluster
        }
        map.overlays.addAll(markers)
        map.invalidate()
        onVisibleChanged(visible.sortedByDescending { it.media.dateTaken })

        if (toLoad.isNotEmpty()) {
            loadJob = scope.launch {
                for ((marker, cluster) in toLoad) {
                    val rep = cluster.maxBy { it.media.dateTaken }
                    val bmp = withContext(Dispatchers.IO) { loadThumb(rep.media) } ?: continue
                    thumbs.put(rep.media.id, bmp)
                    marker.icon = BitmapDrawable(ctx.resources, buildIcon(bmp, cluster.size))
                    map.invalidate()
                }
            }
        }
    }

    private fun onTap(cluster: List<GeoMedia>) {
        val sorted = cluster.sortedByDescending { it.media.dateTaken }
        if (cluster.size > 1 && map.zoomLevelDouble < map.maxZoomLevel - 1.5) {
            val bb = BoundingBox.fromGeoPointsSafe(cluster.map { GeoPoint(it.lat, it.lng) })
            val span = max(bb.latitudeSpan, bb.longitudeSpanWithDateLine)
            if (span > 0.0008) {
                map.zoomToBoundingBox(bb.increaseByScale(1.8f), true, (48 * density).toInt())
                return
            }
        }
        onOpen(sorted)
    }

    private fun loadThumb(m: Media): Bitmap? = try {
        ctx.contentResolver.loadThumbnail(m.uri, android.util.Size(256, 256), null)
    } catch (_: Exception) {
        null
    }

    private fun buildIcon(thumb: Bitmap?, count: Int): Bitmap {
        val size = iconPx.toFloat()
        val total = (size + padPx * 2).toInt()
        val bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = 14 * density
        val rect = RectF(padPx, padPx, padPx + size, padPx + size)

        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(5 * density, 0f, 2 * density, 0x66000000)
        }
        c.drawRoundRect(rect, r, r, frame)

        val inset = 2.5f * density
        val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        val ir = r - inset
        if (thumb != null) {
            val shader = BitmapShader(thumb, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = max(inner.width() / thumb.width, inner.height() / thumb.height)
            val dx = inner.left + (inner.width() - thumb.width * scale) / 2f
            val dy = inner.top + (inner.height() - thumb.height * scale) / 2f
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(dx, dy) })
            c.drawRoundRect(inner, ir, ir, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
        } else {
            c.drawRoundRect(inner, ir, ir, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9D6E3.toInt() })
        }

        if (count > 1) {
            val label = if (count > 999) "999+" else count.toString()
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 11 * density
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val tw = text.measureText(label)
            val h = 20 * density
            val w = max(h, tw + 12 * density)
            val cx = rect.right - 2 * density
            val cy = rect.top + 2 * density
            val badge = RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
            c.drawRoundRect(badge, h / 2, h / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val innerBadge = RectF(badge.left + 1.8f * density, badge.top + 1.8f * density, badge.right - 1.8f * density, badge.bottom - 1.8f * density)
            c.drawRoundRect(innerBadge, h / 2, h / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            c.drawText(label, cx, cy - (text.descent() + text.ascent()) / 2, text)
        }
        return bmp
    }
}
