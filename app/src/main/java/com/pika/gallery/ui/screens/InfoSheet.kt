package com.pika.gallery.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pika.gallery.data.DetailsReader
import com.pika.gallery.data.Fmt
import com.pika.gallery.data.Media
import com.pika.gallery.data.MediaDetails
import com.pika.gallery.ui.components.Intents
import com.pika.gallery.ui.map.MapStyle
import com.pika.gallery.ui.map.Tiles
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InfoSheet(media: Media, placeName: String?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val details by produceState<MediaDetails?>(null, media.id) { value = DetailsReader.read(ctx, media) }
    val d = details
    val lat = d?.lat
    val lng = d?.lng
    val address by produceState<String?>(null, lat, lng) {
        if (lat != null && lng != null) value = DetailsReader.address(ctx, lat, lng)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)
        ) {
            Text(Fmt.fullDate(d?.takenAt ?: media.dateTaken), style = MaterialTheme.typography.headlineSmall)
            Text(
                listOfNotNull(Fmt.time(d?.takenAt ?: media.dateTaken), d?.offset?.let { "GMT$it" }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))

            Section("Details")
            Row2(if (media.isVideo) Icons.Rounded.Movie else Icons.Rounded.Image, media.name,
                listOf(
                    Fmt.size(d?.size ?: media.size),
                    d?.let { if (it.width > 0) "${it.width} × ${it.height}" else null },
                    d?.let { if (!media.isVideo) Fmt.megapixels(it.width, it.height).ifBlank { null } else null },
                ).filterNotNull().joinToString(" · ")
            )
            Row2(Icons.Rounded.Folder, media.bucketName, d?.path ?: media.relativePath) {
                copy(ctx, "Path", d?.path ?: media.relativePath)
            }
            Row2(Icons.Rounded.Event, "Modified", Fmt.fullDate(media.dateModified * 1000) + " · " + Fmt.time(media.dateModified * 1000))

            if (d != null && (d.model != null || d.make != null || d.fNumber != null)) {
                Spacer(Modifier.height(12.dp))
                Section("Camera")
                val cam = listOfNotNull(d.make?.takeIf { mk -> d.model?.startsWith(mk, true) != true }, d.model).joinToString(" ")
                Row2(Icons.Rounded.CameraAlt, cam.ifBlank { "Camera" }, d.lens ?: d.software ?: "")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 52.dp, bottom = 8.dp),
                ) {
                    d.fNumber?.let { Pill("ƒ/" + String.format(Locale.US, "%.1f", it)) }
                    d.exposure?.let { Pill(Fmt.exposure(it)) }
                    d.iso?.let { Pill("ISO $it") }
                    d.focal?.let { Pill(String.format(Locale.US, "%.1f mm", it)) }
                    d.focal35?.let { Pill("$it mm eq.") }
                    d.flashFired?.let { Pill(if (it) "Flash" else "No flash") }
                    d.whiteBalance?.let { Pill("WB $it") }
                }
            }

            if (media.isVideo && d != null) {
                Spacer(Modifier.height(12.dp))
                Section("Video")
                Row2(
                    Icons.Rounded.Memory, Fmt.duration(d.durationMs),
                    listOfNotNull(
                        d.bitrate?.let { String.format(Locale.US, "%.1f Mbps", it / 1_000_000.0) },
                        d.frameRate?.let { String.format(Locale.US, "%.0f fps", it) },
                        d.rotation?.takeIf { it != 0 }?.let { "Rotated $it°" },
                    ).joinToString(" · ")
                )
            }

            if (lat != null && lng != null) {
                Spacer(Modifier.height(12.dp))
                Section("Location")
                Row2(
                    Icons.Rounded.LocationOn,
                    placeName ?: address?.substringBefore(",") ?: "Location",
                    address ?: String.format(Locale.US, "%.5f, %.5f", lat, lng),
                )
                d.altitude?.let { Row2(Icons.Rounded.Landscape, "Altitude", String.format(Locale.US, "%.0f m", it)) }
                Row2(Icons.Rounded.Straighten, String.format(Locale.US, "%.6f, %.6f", lat, lng), "Tap to copy coordinates") {
                    copy(ctx, "Coordinates", String.format(Locale.US, "%.6f, %.6f", lat, lng))
                }
                Spacer(Modifier.height(8.dp))
                MiniMap(lat, lng, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(12.dp))
                AssistChip(
                    onClick = { Intents.openMap(ctx, lat, lng, placeName ?: media.name) },
                    label = { Text("Open in Maps") },
                    leadingIcon = { Icon(Icons.Rounded.Directions, null, Modifier.size(18.dp)) },
                )
            } else if (d != null) {
                Spacer(Modifier.height(12.dp))
                Section("Location")
                Row2(Icons.Rounded.LocationOn, "No location data", "This item wasn't geotagged when it was captured")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title.uppercase(), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 6.dp, top = 4.dp),
    )
}

@Composable
private fun Row2(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onClick != null) Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Pill(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            text, style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun MiniMap(lat: Double, lng: Double, modifier: Modifier) {
    val ctx = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val map = remember(lat, lng) {
        MapView(ctx).apply {
            setTileSource(Tiles.source(if (dark) MapStyle.DARK else MapStyle.STANDARD))
            isTilesScaledToDpi = true
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setMultiTouchControls(false)
            setOnTouchListener { _, _ -> true }
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(lat, lng))
            overlays.add(Marker(this).apply {
                position = GeoPoint(lat, lng)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ -> true }
            })
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    Box(modifier) {
        AndroidView({ map }, Modifier.fillMaxSize())
    }
}

private fun copy(ctx: Context, label: String, text: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, "$label copied", Toast.LENGTH_SHORT).show()
}
