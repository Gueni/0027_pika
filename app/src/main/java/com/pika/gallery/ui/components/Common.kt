package com.pika.gallery.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pika.gallery.data.Media
import com.pika.gallery.data.Thumb
import com.pika.gallery.ui.MainViewModel

@Composable
fun MediaThumb(media: Media, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val ctx = LocalContext.current
    val request = remember(media.id, media.dateModified) {
        ImageRequest.Builder(ctx)
            .data(Thumb(media.uri, media.dateModified))
            .crossfade(140)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = media.name,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    TopAppBar(
        title = { Text("$count selected") },
        navigationIcon = {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Clear selection") }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

/** Standard actions for a selection of items: share, favorite, select all, trash. */
@Composable
fun RowScope.StandardSelectionActions(
    vm: MainViewModel,
    all: List<Media>,
    selection: Set<Long>,
    onSelection: (Set<Long>) -> Unit,
) {
    val ctx = LocalContext.current
    val selected = remember(all, selection) { all.filter { it.id in selection } }
    val allFav = selected.isNotEmpty() && selected.all { it.isFavorite }
    IconButton(onClick = { Intents.share(ctx, selected) }) { Icon(Icons.Rounded.Share, "Share") }
    IconButton(onClick = { vm.setFavorite(selected, !allFav); onSelection(emptySet()) }) {
        Icon(if (allFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite")
    }
    IconButton(onClick = { vm.trash(selected); onSelection(emptySet()) }) {
        Icon(Icons.Rounded.DeleteOutline, "Move to trash")
    }
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<String?>(null) } // "move" | "copy"
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Select all") },
                leadingIcon = { Icon(Icons.Rounded.SelectAll, null) },
                onClick = { menu = false; onSelection(all.map { it.id }.toSet()) },
            )
            DropdownMenuItem(
                text = { Text("Move to folder…") },
                leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null) },
                onClick = { menu = false; picker = "move" },
            )
            DropdownMenuItem(
                text = { Text("Copy to folder…") },
                leadingIcon = { Icon(Icons.Rounded.FileCopy, null) },
                onClick = { menu = false; picker = "copy" },
            )
        }
    }
    picker?.let { mode ->
        FolderPickerDialog(
            title = if (mode == "move") "Move ${selected.size} to…" else "Copy ${selected.size} to…",
            targets = remember { vm.folderTargets() },
            onDismiss = { picker = null },
            onPick = { path ->
                picker = null
                if (mode == "move") vm.moveTo(selected, path) else vm.copyTo(selected, path)
                onSelection(emptySet())
            },
        )
    }
}

/** Top-bar button with Sort by / Order / Group by options (saved in settings). */
@Composable
fun SortMenuButton(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    val sortBy = SortBy.entries.getOrElse(s.sortBy) { SortBy.TAKEN }
    val groupBy = GroupBy.entries.getOrElse(s.groupBy) { GroupBy.AUTO }
    val dateSort = sortBy == SortBy.TAKEN || sortBy == SortBy.ADDED
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort & group") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuHeader("Sort by")
            SortBy.entries.forEach { o ->
                CheckItem(o.label, o == sortBy) { vm.setSort(sortBy = o.ordinal) }
            }
            HorizontalDivider()
            MenuHeader("Order")
            val (descLabel, ascLabel) = when (sortBy) {
                SortBy.NAME -> "Z → A" to "A → Z"
                SortBy.SIZE -> "Largest first" to "Smallest first"
                else -> "Newest first" to "Oldest first"
            }
            CheckItem(descLabel, s.sortDesc) { vm.setSort(desc = true) }
            CheckItem(ascLabel, !s.sortDesc) { vm.setSort(desc = false) }
            HorizontalDivider()
            MenuHeader("Group by")
            GroupBy.entries.forEach { o ->
                val enabled = dateSort || o == GroupBy.ALBUM || o == GroupBy.NONE
                CheckItem(o.label, o == groupBy, enabled) { vm.setSort(groupBy = o.ordinal) }
            }
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp),
    )
}

@Composable
private fun CheckItem(label: String, checked: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        onClick = onClick,
        trailingIcon = { if (checked) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) },
    )
}

@Composable
fun FolderPickerDialog(
    title: String,
    targets: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.replace("/", "") },
                        label = { Text("New folder") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        enabled = newName.isNotBlank(),
                        onClick = { onPick("DCIM/${newName.trim()}/") },
                    ) { Icon(Icons.Rounded.CreateNewFolder, "Create") }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(targets) { (name, path) ->
                        ListItem(
                            headlineContent = { Text(name) },
                            supportingContent = { Text(path, style = MaterialTheme.typography.labelSmall) },
                            leadingContent = { Icon(Icons.Rounded.Folder, null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPick(path) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun RenameDialog(media: Media, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var text by remember { mutableStateOf(media.name.substringBeforeLast('.')) }
    val ext = media.name.substringAfterLast('.', "")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.replace("/", "") },
                singleLine = true,
                suffix = { if (ext.isNotEmpty()) Text(".$ext") },
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onRename(text.trim()) }) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, subtitle: String? = null, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        },
        actions = actions,
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier.size(88.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(20.dp))
                FilledTonalButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

object Intents {
    fun share(context: Context, items: List<Media>) {
        if (items.isEmpty()) return
        val uris = ArrayList<Uri>(items.map { it.uri })
        val mime = when {
            items.all { it.isVideo } -> "video/*"
            items.none { it.isVideo } -> "image/*"
            else -> "*/*"
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.type = mime
        val clip = ClipData.newRawUri(null, uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share ${items.size} item${if (items.size > 1) "s" else ""}"))
    }

    fun edit(context: Context, m: Media) {
        val i = Intent(Intent.ACTION_EDIT).setDataAndType(m.uri, m.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        safeStart(context, Intent.createChooser(i, "Edit with"))
    }

    fun setAs(context: Context, m: Media) {
        val i = Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(m.uri, m.mimeType)
            .putExtra("mimeType", m.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        safeStart(context, Intent.createChooser(i, "Set as"))
    }

    fun openWith(context: Context, m: Media) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(m.uri, m.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        safeStart(context, Intent.createChooser(i, "Open with"))
    }

    fun openMap(context: Context, lat: Double, lng: Double, label: String) {
        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
        safeStart(context, Intent(Intent.ACTION_VIEW, uri))
    }

    private fun safeStart(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            android.widget.Toast.makeText(context, "No app can handle this", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}
