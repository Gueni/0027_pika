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
    IconButton(onClick = { onSelection(all.map { it.id }.toSet()) }) { Icon(Icons.Rounded.SelectAll, "Select all") }
    IconButton(onClick = { vm.trash(selected); onSelection(emptySet()) }) {
        Icon(Icons.Rounded.DeleteOutline, "Move to trash")
    }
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
