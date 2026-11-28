package com.pika.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pika.gallery.data.Album
import com.pika.gallery.data.Media
import com.pika.gallery.data.PlaceGroup
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.BackTopBar
import com.pika.gallery.ui.components.EmptyState
import com.pika.gallery.ui.components.MediaThumb

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    vm: MainViewModel,
    onAlbum: (Album) -> Unit,
    onCollection: (String) -> Unit,
    onPlaces: () -> Unit,
    onTrash: () -> Unit,
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val places by vm.placeGroups.collectAsStateWithLifecycle()
    val syncFolders by vm.syncFolders.collectAsStateWithLifecycle()
    val synced = syncFolders.filter { it.enabled }.map { it.bucketId }.toSet()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { LargeTopAppBar(title = { Text("Library") }, scrollBehavior = scroll) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(156.dp),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 120.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        CollectionTile(Icons.Rounded.Favorite, "Favorites", favorites.size, MaterialTheme.colorScheme.secondaryContainer) {
                            onCollection("favorites")
                        }
                    }
                    item {
                        CollectionTile(Icons.Rounded.PlayCircle, "Videos", videos.size, MaterialTheme.colorScheme.primaryContainer) {
                            onCollection("videos")
                        }
                    }
                    item {
                        CollectionTile(Icons.Rounded.Place, "Places", places.size, MaterialTheme.colorScheme.tertiaryContainer) {
                            onPlaces()
                        }
                    }
                    item {
                        CollectionTile(Icons.Rounded.History, "Recent", null, MaterialTheme.colorScheme.surfaceContainerHighest) {
                            onCollection("recent")
                        }
                    }
                    item {
                        CollectionTile(Icons.Rounded.DeleteOutline, "Trash", null, MaterialTheme.colorScheme.surfaceContainerHighest) {
                            onTrash()
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Albums · ${albums.size}", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(albums, key = { it.bucketId }) { album ->
                CoverCard(
                    media = album.cover,
                    title = album.name,
                    subtitle = "${album.count} item${if (album.count == 1) "" else "s"}",
                    badge = if (album.bucketId in synced) Icons.Rounded.CloudDone else null,
                    onClick = { onAlbum(album) },
                )
            }
        }
    }
}

@Composable
private fun CollectionTile(icon: ImageVector, label: String, count: Int?, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = color,
        modifier = Modifier.size(width = 112.dp, height = 96.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, Modifier.size(26.dp))
            Spacer(Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (count != null) Text("$count", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun CoverCard(media: Media, title: String, subtitle: String, badge: ImageVector? = null, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp))) {
            MediaThumb(media, Modifier.fillMaxSize())
            if (badge != null) {
                Icon(
                    badge, null,
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp)
                        .background(Color(0x66000000), CircleShape).padding(5.dp),
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            subtitle, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun PlacesScreen(vm: MainViewModel, onBack: () -> Unit, onPlace: (PlaceGroup) -> Unit) {
    val places by vm.placeGroups.collectAsStateWithLifecycle()
    val index by vm.indexState.collectAsStateWithLifecycle()
    Scaffold(topBar = {
        BackTopBar(
            "Places",
            if (index.running) "Scanning locations ${index.done}/${index.total}…" else "${places.size} places",
            onBack,
        )
    }) { padding ->
        if (places.isEmpty()) {
            EmptyState(
                Icons.Rounded.Place, "No places yet",
                "Geotagged photos are grouped by city here once their locations are scanned.",
                Modifier.padding(padding),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(156.dp),
                contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(places, key = { it.name }) { p ->
                    Box {
                        CoverCard(p.cover, p.name, "${p.items.size} · ${p.subtitle ?: ""}".trimEnd(' ', '·'), onClick = { onPlace(p) })
                        Box(
                            Modifier.padding(10.dp).align(Alignment.TopStart)
                                .background(Brush.linearGradient(listOf(Color(0xCC5B4BFF), Color(0xCCFF6FA8))), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Place, null, Modifier.size(12.dp), tint = Color.White)
                                Spacer(Modifier.width(3.dp))
                                Text("${p.items.size}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
