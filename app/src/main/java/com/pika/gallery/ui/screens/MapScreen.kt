package com.pika.gallery.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pika.gallery.data.GeoMedia
import com.pika.gallery.data.Media
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.MediaThumb
import com.pika.gallery.ui.map.MapStyle
import com.pika.gallery.ui.map.PhotoClusterer
import com.pika.gallery.ui.map.Tiles
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Satellite
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.saveable.rememberSaveable
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

@Composable
fun MapScreen(vm: MainViewModel, onOpenViewer: (List<Media>, Int) -> Unit) {
    val ctx = LocalContext.current
    val geo by vm.geo.collectAsStateWithLifecycle()
    val index by vm.indexState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val open by rememberUpdatedState(onOpenViewer)
    var visible by remember { mutableStateOf<List<GeoMedia>>(emptyList()) }
    var hasLocPerm by remember { mutableStateOf(vm.indexer.hasLocationPermission()) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasLocPerm = ok
        if (ok) vm.refresh()
    }

    val mapView = remember {
        MapView(ctx).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 2.5
            maxZoomLevel = 19.5
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(
                MapView.getTileSystem().maxLatitude, MapView.getTileSystem().minLatitude, 0
            )
            controller.setZoom(3.0)
        }
    }
    val clusterer = remember(mapView) {
        PhotoClusterer(
            map = mapView,
            scope = scope,
            accent = accent,
            onOpen = { list -> open(list.map { it.media }, 0) },
            onVisibleChanged = { visible = it },
        )
    }
    var fitted by remember { mutableStateOf(false) }
    var style by rememberSaveable { mutableStateOf(if (dark) MapStyle.DARK else MapStyle.STANDARD) }
    var layersMenu by remember { mutableStateOf(false) }

    LaunchedEffect(style) { mapView.setTileSource(Tiles.source(style)) }
    LaunchedEffect(geo) {
        clusterer.setItems(geo)
        if (!fitted && geo.isNotEmpty()) {
            fitted = true
            clusterer.fitAll()
        }
    }
    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // Header
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp,
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Map, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Photo map", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${geo.size} with location",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                FilledTonalIconButton(onClick = { layersMenu = true }) {
                    Icon(Icons.Rounded.Layers, "Map style")
                }
                DropdownMenu(expanded = layersMenu, onDismissRequest = { layersMenu = false }) {
                    MapStyle.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label) },
                            leadingIcon = {
                                Icon(
                                    when (s) {
                                        MapStyle.STANDARD -> Icons.Rounded.Map
                                        MapStyle.SATELLITE -> Icons.Rounded.Satellite
                                        MapStyle.DARK -> Icons.Rounded.DarkMode
                                    }, null,
                                )
                            },
                            trailingIcon = { if (s == style) Icon(Icons.Rounded.Check, null) },
                            onClick = { style = s; layersMenu = false },
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { clusterer.fitAll(animated = true) }) {
                Icon(Icons.Rounded.CenterFocusStrong, "Show all")
            }
        }

        if (index.running) {
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 78.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 4.dp,
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Scanning locations ${index.done}/${index.total}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        if (!hasLocPerm) {
            InfoCard(
                icon = Icons.Rounded.TravelExplore,
                title = "Allow photo locations",
                text = "Android hides GPS data in photos unless you allow Pika to read media locations.",
                action = "Allow",
                onAction = { permLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION) },
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (geo.isEmpty() && !index.running) {
            InfoCard(
                icon = Icons.Rounded.TravelExplore,
                title = "No places yet",
                text = "Photos taken with location turned on in your camera will show up here.",
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Bottom carousel with what's visible in the viewport
        AnimatedVisibility(
            visible = visible.isNotEmpty(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column {
                Surface(
                    Modifier.padding(start = 16.dp, bottom = 8.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 4.dp,
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Photo, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("${visible.size} in this area", style = MaterialTheme.typography.labelLarge)
                    }
                }
                val shown = remember(visible) { visible.take(300) }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(shown, key = { _, g -> g.media.id }) { i, g ->
                        MediaThumb(
                            g.media,
                            Modifier.size(84.dp).clip(RoundedCornerShape(16.dp))
                                .clickable { open(visible.map { it.media }, i) },
                        )
                    }
                }
            }
        }

        Text(
            Tiles.attribution(style),
            fontSize = 9.sp,
            color = if (style == MapStyle.STANDARD) Color(0xAA000000) else Color(0xCCFFFFFF),
            modifier = Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 10.dp, bottom = 76.dp),
        )
    }
}

@Composable
private fun InfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        modifier.padding(32.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onAction) { Text(action) }
            }
        }
    }
}
