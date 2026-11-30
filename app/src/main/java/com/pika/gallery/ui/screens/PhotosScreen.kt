package com.pika.gallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pika.gallery.data.Fmt
import com.pika.gallery.data.Media
import com.pika.gallery.data.Memory
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.EmptyState
import com.pika.gallery.ui.components.MediaGrid
import com.pika.gallery.ui.components.SortMenuButton
import com.pika.gallery.ui.components.SortBy
import com.pika.gallery.ui.components.GroupBy
import com.pika.gallery.ui.components.sortMedia
import com.pika.gallery.ui.components.gridGrouping
import com.pika.gallery.ui.components.dateOfFor
import com.pika.gallery.ui.components.MediaThumb
import com.pika.gallery.ui.components.SelectionTopBar
import com.pika.gallery.ui.components.StandardSelectionActions
import com.pika.gallery.ui.theme.PikaGradient

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    vm: MainViewModel,
    onOpenViewer: (List<Media>, Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSync: () -> Unit,
) {
    val media by vm.media.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val sortBy = SortBy.entries.getOrElse(settings.sortBy) { SortBy.TAKEN }
    val groupBy = GroupBy.entries.getOrElse(settings.groupBy) { GroupBy.AUTO }
    val sorted = remember(media, sortBy, settings.sortDesc, groupBy) { sortMedia(media, sortBy, settings.sortDesc, groupBy) }
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    LaunchedEffect(selection.isNotEmpty()) { vm.selectionMode = selection.isNotEmpty() }
    BackHandler(selection.isNotEmpty()) { selection = emptySet() }
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionTopBar(selection.size, onClose = { selection = emptySet() }) {
                    StandardSelectionActions(vm, media, selection) { selection = it }
                }
            } else {
                TopAppBar(
                    title = {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(brush = PikaGradient, fontWeight = FontWeight.Black)) { append("Pika") }
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) {
                                    append("  ${media.size} items")
                                }
                            },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    actions = {
                        IconButton(onClick = onOpenSync) {
                            Icon(
                                if (settings.driveConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                "Cloud backup",
                                tint = if (settings.driveConnected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SortMenuButton(vm)
                        IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "Settings") }
                    },
                    scrollBehavior = scroll,
                )
            }
        },
    ) { padding ->
        when {
            !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            media.isEmpty() -> EmptyState(
                Icons.Rounded.PhotoLibrary, "No photos yet",
                "Photos and videos on your phone will appear here.",
                Modifier.padding(padding),
            )
            else -> MediaGrid(
                items = sorted,
                grouping = gridGrouping(sortBy, groupBy, settings.gridColumns),
                dateOf = dateOfFor(sortBy),
                columns = settings.gridColumns,
                onColumnsChange = { vm.setGridColumns(it) },
                selection = selection,
                onSelectionChange = { selection = it },
                onOpen = { i -> onOpenViewer(sorted, i) },
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 120.dp),
                topContent = if (memories.isNotEmpty()) {
                    {
                        item(key = "memories", span = { GridItemSpan(maxLineSpan) }) {
                            MemoriesRow(memories) { m -> onOpenViewer(m.items, 0) }
                        }
                    }
                } else null,
            )
        }
    }
}

@Composable
private fun MemoriesRow(memories: List<Memory>, onOpen: (Memory) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            "On this day",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(memories, key = { it.yearsAgo }) { mem ->
                Box(
                    Modifier.size(width = 136.dp, height = 186.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onOpen(mem) }
                ) {
                    MediaThumb(mem.items.first(), Modifier.fillMaxSize())
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xCC000000))
                        )
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Text(
                            if (mem.yearsAgo == 1) "1 year ago" else "${mem.yearsAgo} years ago",
                            color = Color.White, style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "${Fmt.shortDate(mem.items.first().dateTaken)} · ${mem.items.size}",
                            color = Color(0xDDFFFFFF), style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
