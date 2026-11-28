package com.pika.gallery.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.request.ImageRequest
import com.pika.gallery.data.Fmt
import com.pika.gallery.data.Media
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.FolderPickerDialog
import com.pika.gallery.ui.components.Intents
import com.pika.gallery.ui.components.RenameDialog
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileCopy
import com.pika.gallery.ui.components.MediaThumb
import kotlinx.coroutines.delay
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage

@Composable
fun ViewerScreen(vm: MainViewModel, onBack: () -> Unit, onEdit: (Media) -> Unit) {
    val items = vm.viewerItems
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val ctx = LocalContext.current
    val pager = rememberPagerState(initialPage = vm.viewerStart.coerceIn(0, items.lastIndex)) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var showInfo by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var folderPicker by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf(false) }
    val meta by vm.meta.collectAsStateWithLifecycle()
    val places by vm.places.collectAsStateWithLifecycle()
    val current = items.getOrNull(pager.currentPage.coerceIn(0, items.lastIndex)) ?: return
    val placeName = meta[current.id]?.placeKey?.let { places[it]?.name }?.ifBlank { null }

    // Immersive, light-icon system bars while in the viewer.
    val view = LocalView.current
    val window = (view.context as Activity).window
    val controller = remember { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(Unit) {
        val prevStatus = controller.isAppearanceLightStatusBars
        val prevNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = prevStatus
            controller.isAppearanceLightNavigationBars = prevNav
        }
    }
    LaunchedEffect(chrome) {
        if (chrome) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
    }
    LaunchedEffect(slideshow, pager.currentPage) {
        if (!slideshow) return@LaunchedEffect
        chrome = false
        delay(3500)
        if (pager.currentPage < items.lastIndex) pager.animateScrollToPage(pager.currentPage + 1)
        else slideshow = false
    }
    BackHandler(slideshow) { slideshow = false; chrome = true }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager,
            key = { items.getOrNull(it)?.id ?: it.toLong() },
            beyondViewportPageCount = 1,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val m = items.getOrNull(page) ?: return@HorizontalPager
            if (m.isVideo) {
                VideoPage(
                    media = m,
                    active = pager.settledPage == page,
                    chrome = chrome,
                    onTap = { chrome = !chrome; slideshow = false },
                )
            } else {
                ImagePage(m, onTap = { chrome = !chrome; slideshow = false })
            }
        }

        AnimatedVisibility(
            chrome,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        Fmt.dayLabel(current.dateTaken), color = Color.White,
                        style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    )
                    Text(
                        listOfNotNull(Fmt.time(current.dateTaken), placeName).joinToString(" · "),
                        color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { slideshow = true }) { Icon(Icons.Rounded.Slideshow, "Slideshow", tint = Color.White) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Move to folder…") },
                            leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null) },
                            onClick = { menu = false; folderPicker = "move" },
                        )
                        DropdownMenuItem(
                            text = { Text("Copy to folder…") },
                            leadingIcon = { Icon(Icons.Rounded.FileCopy, null) },
                            onClick = { menu = false; folderPicker = "copy" },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                            onClick = { menu = false; renaming = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Edit in another app") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = { menu = false; Intents.edit(ctx, current) },
                        )
                        DropdownMenuItem(
                            text = { Text("Set as wallpaper / contact") },
                            leadingIcon = { Icon(Icons.Rounded.Wallpaper, null) },
                            onClick = { menu = false; Intents.setAs(ctx, current) },
                        )
                        DropdownMenuItem(
                            text = { Text("Open with…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                            onClick = { menu = false; Intents.openWith(ctx, current) },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete permanently") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteForever, null) },
                            onClick = { menu = false; vm.deleteForever(listOf(current)) },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            chrome,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerAction(Icons.Rounded.Share, "Share") { Intents.share(ctx, listOf(current)) }
                ViewerAction(Icons.Rounded.Edit, "Edit") {
                    if (current.isVideo || current.id < 0) Intents.edit(ctx, current) else onEdit(current)
                }
                val fav = current.isFavorite
                val heart by animateFloatAsState(if (fav) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "heart")
                IconButton(onClick = { vm.setFavorite(listOf(current), !fav) }) {
                    Icon(
                        if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite",
                        tint = if (fav) Color(0xFFFF5C8A) else Color.White,
                        modifier = Modifier.graphicsLayer { scaleX = heart; scaleY = heart },
                    )
                }
                ViewerAction(Icons.Rounded.Info, "Info") { showInfo = true }
                ViewerAction(Icons.Rounded.DeleteOutline, "Trash") { vm.trash(listOf(current)) }
            }
        }
    }

    folderPicker?.let { mode ->
        FolderPickerDialog(
            title = if (mode == "move") "Move to…" else "Copy to…",
            targets = remember { vm.folderTargets() },
            onDismiss = { folderPicker = null },
            onPick = { path ->
                folderPicker = null
                if (mode == "move") vm.moveTo(listOf(current), path) else vm.copyTo(listOf(current), path)
            },
        )
    }
    if (renaming) {
        RenameDialog(current, onDismiss = { renaming = false }) { name ->
            renaming = false
            vm.rename(current, name)
        }
    }

    if (showInfo) {
        InfoSheet(media = current, placeName = placeName, onDismiss = { showInfo = false })
    }
}

@Composable
private fun ViewerAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, label, tint = Color.White) }
}

@Composable
private fun ImagePage(m: Media, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val request = remember(m.id, m.dateModified) {
        ImageRequest.Builder(ctx).data(m.uri).crossfade(false).build()
    }
    ZoomableAsyncImage(
        model = request,
        contentDescription = m.name,
        modifier = Modifier.fillMaxSize(),
        onClick = { onTap() },
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(media: Media, active: Boolean, chrome: Boolean, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val noRipple = remember { MutableInteractionSource() }
    if (!active) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MediaThumb(media, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Icon(
                Icons.Rounded.PlayArrow, null,
                Modifier.size(72.dp).background(Color(0x66000000), CircleShape).padding(12.dp),
                tint = Color.White,
            )
        }
        return
    }
    val player = remember(media.id) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(media.uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(media.durationMs) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrub by remember { mutableFloatStateOf(0f) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            if (player.duration > 0) duration = player.duration
            delay(200)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().clickable(interactionSource = noRipple, indication = null) { onTap() })

        AnimatedVisibility(chrome, modifier = Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
            IconButton(
                onClick = { if (player.isPlaying) player.pause() else player.play() },
                modifier = Modifier.size(76.dp).background(Color(0x66000000), CircleShape),
            ) {
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "Pause" else "Play",
                    Modifier.size(44.dp), tint = Color.White,
                )
            }
        }
        AnimatedVisibility(
            chrome,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp),
            enter = fadeIn(), exit = fadeOut(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val frac = if (scrubbing) scrub else if (duration > 0) position.toFloat() / duration else 0f
                Text(Fmt.duration(if (scrubbing) (scrub * duration).toLong() else position), color = Color.White, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(10.dp))
                Slider(
                    value = frac.coerceIn(0f, 1f),
                    onValueChange = { scrubbing = true; scrub = it },
                    onValueChangeFinished = {
                        player.seekTo((scrub * duration).toLong())
                        scrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0x55FFFFFF),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(Fmt.duration(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
