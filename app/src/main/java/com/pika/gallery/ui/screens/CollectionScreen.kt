package com.pika.gallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pika.gallery.data.Media
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.BackTopBar
import com.pika.gallery.ui.components.EmptyState
import com.pika.gallery.ui.components.Grouping
import com.pika.gallery.ui.components.MediaGrid
import com.pika.gallery.ui.components.SortMenuButton
import com.pika.gallery.ui.components.SortBy
import com.pika.gallery.ui.components.GroupBy
import com.pika.gallery.ui.components.sortMedia
import com.pika.gallery.ui.components.gridGrouping
import com.pika.gallery.ui.components.dateOfFor
import com.pika.gallery.ui.components.SelectionTopBar
import com.pika.gallery.ui.components.StandardSelectionActions

@Composable
fun CollectionScreen(
    vm: MainViewModel,
    title: String,
    items: List<Media>,
    onBack: () -> Unit,
    onOpenViewer: (List<Media>, Int) -> Unit,
    grouping: Grouping = Grouping.DAY,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    BackHandler(selection.isNotEmpty()) { selection = emptySet() }
    val videos = items.count { it.isVideo }
    // "Recently added" passes Grouping.NONE and keeps its own order; everything else follows the user's sort.
    val sortable = grouping != Grouping.NONE
    val sortBy = SortBy.entries.getOrElse(settings.sortBy) { SortBy.TAKEN }
    val groupBy = GroupBy.entries.getOrElse(settings.groupBy) { GroupBy.AUTO }
    val shown = remember(items, sortable, sortBy, settings.sortDesc, groupBy) {
        if (sortable) sortMedia(items, sortBy, settings.sortDesc, groupBy) else items
    }
    Scaffold(topBar = {
        if (selection.isNotEmpty()) {
            SelectionTopBar(selection.size, onClose = { selection = emptySet() }) {
                StandardSelectionActions(vm, items, selection) { selection = it }
            }
        } else {
            BackTopBar(
                title,
                listOfNotNull(
                    "${items.size - videos} photos",
                    if (videos > 0) "$videos videos" else null,
                ).joinToString(" · "),
                onBack,
            ) { if (sortable) SortMenuButton(vm) }
        }
    }) { padding ->
        if (items.isEmpty()) {
            EmptyState(Icons.Rounded.PhotoLibrary, "Nothing here", "No items in $title yet.", Modifier.padding(padding))
        } else {
            MediaGrid(
                items = shown,
                columns = settings.gridColumns,
                onColumnsChange = { vm.setGridColumns(it) },
                grouping = if (sortable) gridGrouping(sortBy, groupBy, settings.gridColumns) else Grouping.NONE,
                dateOf = dateOfFor(sortBy),
                selection = selection,
                onSelectionChange = { selection = it },
                onOpen = { onOpenViewer(shown, it) },
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp),
            )
        }
    }
}

@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit) {
    val trash by vm.trash.collectAsStateWithLifecycle()
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    LaunchedEffect(Unit) { vm.loadTrash() }
    BackHandler(selection.isNotEmpty()) { selection = emptySet() }
    val selected = trash.filter { it.id in selection }

    Scaffold(topBar = {
        if (selection.isNotEmpty()) {
            SelectionTopBar(selection.size, onClose = { selection = emptySet() }) {
                IconButton(onClick = { selection = trash.map { it.id }.toSet() }) { Icon(Icons.Rounded.SelectAll, "Select all") }
                IconButton(onClick = { vm.restore(selected); selection = emptySet() }) {
                    Icon(Icons.Rounded.RestoreFromTrash, "Restore")
                }
                IconButton(onClick = { vm.deleteForever(selected); selection = emptySet() }) {
                    Icon(Icons.Rounded.DeleteForever, "Delete forever")
                }
            }
        } else {
            BackTopBar("Trash", "${trash.size} items", onBack) {
                if (trash.isNotEmpty()) {
                    TextButton(onClick = { vm.deleteForever(trash) }) { Text("Empty") }
                }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Items in the trash are deleted automatically after 30 days. Tap to select, then restore or delete.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (trash.isEmpty()) {
                EmptyState(Icons.Rounded.DeleteOutline, "Trash is empty", "Items you delete will stay here for 30 days.")
            } else {
                MediaGrid(
                    items = trash,
                    columns = 4,
                    grouping = Grouping.NONE,
                    selection = selection,
                    onSelectionChange = { selection = it },
                    selectOnTap = true,
                    onOpen = {},
                    contentPadding = PaddingValues(bottom = 32.dp),
                )
            }
        }
    }
}
