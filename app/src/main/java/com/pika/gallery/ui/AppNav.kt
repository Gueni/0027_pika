package com.pika.gallery.ui

import com.pika.gallery.security.AppLock
import com.pika.gallery.security.SetPinScreen
import com.pika.gallery.security.UnlockScreen
import androidx.compose.ui.input.pointer.pointerInput
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pika.gallery.data.Media
import com.pika.gallery.ui.screens.AlbumsScreen
import com.pika.gallery.ui.screens.CollectionScreen
import com.pika.gallery.ui.screens.MapScreen
import com.pika.gallery.ui.screens.PhotosScreen
import com.pika.gallery.ui.screens.PlacesScreen
import com.pika.gallery.ui.screens.SearchScreen
import com.pika.gallery.ui.screens.SettingsScreen
import com.pika.gallery.ui.screens.SyncScreen
import com.pika.gallery.ui.screens.TrashScreen
import com.pika.gallery.ui.screens.ViewerScreen
import com.pika.gallery.ui.theme.PikaTheme

object Routes {
    const val PHOTOS = "photos"
    const val ALBUMS = "albums"
    const val MAP = "map"
    const val SEARCH = "search"
    const val VIEWER = "viewer"
    const val SETTINGS = "settings"
    const val SYNC = "sync"
    const val ALBUM = "album/{id}"
    const val COLLECTION = "collection/{type}"
    const val PLACES = "places"
    const val PLACE = "place/{name}"
    const val TRASH = "trash"
    const val EDITOR = "editor"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.PHOTOS, "Photos", Icons.Rounded.Photo),
    Tab(Routes.ALBUMS, "Library", Icons.Rounded.PhotoLibrary),
    Tab(Routes.MAP, "Map", Icons.Rounded.Map),
    Tab(Routes.SEARCH, "Search", Icons.Rounded.Search),
)

@Composable
fun PikaRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasMediaPermission(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = hasMediaPermission(ctx)
        if (now && granted) vm.refresh()
        granted = now
    }
    PikaTheme(settings) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val unlocked = AppLock.unlocked
            // Once unlocked, the app stays composed underneath so re-locking keeps your place.
            var opened by remember { mutableStateOf(false) }
            if (unlocked) opened = true
            // Load the library while the PIN is being typed, so it opens instantly.
            if (granted) LaunchedEffect(Unit) { vm.onPermissionGranted() }
            if (opened) {
                if (!granted) PermissionScreen(onGranted = { granted = true })
                else AppNav(vm)
            }
            if (!unlocked) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                    if (AppLock.hasPin(ctx)) UnlockScreen()
                    else SetPinScreen(onDone = { if (AppLock.biometricAvailable(ctx)) AppLock.setBiometricEnabled(ctx, true) })
                }
            }
        }
    }
}

@Composable
private fun AppNav(vm: MainViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route in tabs.map { it.route } && !vm.selectionMode

    LaunchedEffect(vm.pendingViewerNav) {
        if (vm.pendingViewerNav) {
            vm.pendingViewerNav = false
            nav.navigate(Routes.VIEWER)
        }
    }
    val openViewer: (List<Media>, Int) -> Unit = { items, index ->
        vm.openViewer(items, index)
        nav.navigate(Routes.VIEWER)
    }
    val back: () -> Unit = { nav.popBackStack() }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = nav,
            startDestination = Routes.PHOTOS,
            enterTransition = { fadeIn(tween(220)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(260)) { it / 12 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(260)) { it / 12 } },
        ) {
            composable(Routes.PHOTOS, enterTransition = { fadeIn(tween(200)) }) {
                PhotosScreen(
                    vm, openViewer,
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onOpenSync = { nav.navigate(Routes.SYNC) },
                )
            }
            composable(Routes.ALBUMS, enterTransition = { fadeIn(tween(200)) }) {
                AlbumsScreen(
                    vm,
                    onAlbum = { nav.navigate("album/${it.bucketId}") },
                    onCollection = { nav.navigate("collection/$it") },
                    onPlaces = { nav.navigate(Routes.PLACES) },
                    onTrash = { nav.navigate(Routes.TRASH) },
                )
            }
            composable(Routes.MAP, enterTransition = { fadeIn(tween(200)) }) { MapScreen(vm, openViewer) }
            composable(Routes.SEARCH, enterTransition = { fadeIn(tween(200)) }) { SearchScreen(vm, openViewer) }
            composable(
                Routes.VIEWER,
                enterTransition = { fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.92f) },
                exitTransition = { fadeOut(tween(150)) },
                popExitTransition = { fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.92f) },
            ) {
                ViewerScreen(vm, onBack = back, onEdit = { m ->
                    vm.editorTarget = m
                    nav.navigate(Routes.EDITOR)
                })
            }
            composable(
                Routes.EDITOR,
                enterTransition = { fadeIn(tween(200)) },
                exitTransition = { fadeOut(tween(150)) },
            ) { com.pika.gallery.ui.screens.EditorScreen(vm, onBack = back) }
            composable(Routes.SETTINGS) { SettingsScreen(vm, back, onOpenSync = { nav.navigate(Routes.SYNC) }) }
            composable(Routes.SYNC) { SyncScreen(vm, back) }
            composable(Routes.TRASH) { TrashScreen(vm, back) }
            composable(Routes.PLACES) {
                PlacesScreen(vm, back, onPlace = { nav.navigate("place/${Uri.encode(it.name)}") })
            }
            composable(Routes.ALBUM) { e ->
                val id = e.arguments?.getString("id")?.toLongOrNull() ?: 0L
                val media by vm.media.collectAsStateWithLifecycle()
                val items = remember(media, id) { media.filter { it.bucketId == id } }
                val name = items.firstOrNull()?.bucketName ?: "Album"
                CollectionScreen(vm, name, items, back, openViewer)
            }
            composable(Routes.COLLECTION) { e ->
                val type = e.arguments?.getString("type") ?: "favorites"
                val favorites by vm.favorites.collectAsStateWithLifecycle()
                val videos by vm.videos.collectAsStateWithLifecycle()
                val media by vm.media.collectAsStateWithLifecycle()
                when (type) {
                    "videos" -> CollectionScreen(vm, "Videos", videos, back, openViewer)
                    "recent" -> {
                        val cutoff = remember { System.currentTimeMillis() / 1000 - 30L * 86400 }
                        val recent = remember(media) { media.filter { it.dateModified >= cutoff }.sortedByDescending { it.dateModified } }
                        CollectionScreen(vm, "Recently added", recent, back, openViewer, com.pika.gallery.ui.components.Grouping.NONE)
                    }
                    else -> CollectionScreen(vm, "Favorites", favorites, back, openViewer)
                }
            }
            composable(Routes.PLACE) { e ->
                val name = Uri.decode(e.arguments?.getString("name") ?: "")
                val groups by vm.placeGroups.collectAsStateWithLifecycle()
                val items = remember(groups, name) { groups.firstOrNull { it.name == name }?.items ?: emptyList() }
                CollectionScreen(vm, name, items, back, openViewer)
            }
        }

        vm.confirmDeleteLegacy?.let { items ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { vm.confirmDeleteLegacy = null },
                title = { Text("Delete permanently?") },
                text = { Text("Android 10 has no trash bin. ${items.size} item${if (items.size == 1) "" else "s"} will be deleted for good.") },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.deleteLegacy(items) }) { Text("Delete") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.confirmDeleteLegacy = null }) { Text("Cancel") }
                },
            )
        }

        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FloatingNavBar(route, nav)
        }
    }
}

@Composable
private fun FloatingNavBar(route: String?, nav: NavHostController) {
    Surface(
        modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        shadowElevation = 12.dp,
        tonalElevation = 3.dp,
    ) {
        Row(
            Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = route == tab.route
                val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                val h by animateDpAsState(48.dp, label = "h")
                Row(
                    Modifier
                        .height(h)
                        .background(bg, CircleShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (!selected) {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                        .animateContentSize()
                        .padding(horizontal = if (selected) 18.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(tab.icon, tab.label, tint = fg)
                    if (selected) {
                        Spacer(Modifier.width(8.dp))
                        Text(tab.label, color = fg, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
