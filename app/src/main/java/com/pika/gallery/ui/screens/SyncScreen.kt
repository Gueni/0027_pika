package com.pika.gallery.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.pika.gallery.data.Fmt
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.runtime.LaunchedEffect
import com.pika.gallery.sync.DriveAuth
import com.pika.gallery.sync.SyncWorker
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.components.BackTopBar
import com.pika.gallery.ui.components.MediaThumb
import com.pika.gallery.ui.theme.PikaGradient
import kotlinx.coroutines.launch

@Composable
fun SyncScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val folders by vm.syncFolders.collectAsStateWithLifecycle()
    val counts by vm.uploadCounts.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<String?>(null) }
    var connecting by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var choosingFolder by remember { mutableStateOf(false) }
    var driveAlbums by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(s.driveConnected, s.driveRootId) {
        driveAlbums = null
        if (s.driveConnected && s.driveRootId != null) {
            driveAlbums = try {
                vm.driveAlbumFolders()
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
    var needsReconsent by remember { mutableStateOf(false) }
    var authTick by remember { mutableStateOf(0) }
    LaunchedEffect(s.driveConnected, authTick) {
        needsReconsent = s.driveConnected && DriveAuth.silentToken(ctx) == null
    }

    val wm = remember { WorkManager.getInstance(ctx) }
    val nowWork by remember { wm.getWorkInfosForUniqueWorkFlow(SyncWorker.NOW) }.collectAsStateWithLifecycle(emptyList())
    val periodicWork by remember { wm.getWorkInfosForUniqueWorkFlow(SyncWorker.PERIODIC) }.collectAsStateWithLifecycle(emptyList())
    val running = (nowWork + periodicWork).firstOrNull { it.state == WorkInfo.State.RUNNING }
    val queued = (nowWork).any { it.state == WorkInfo.State.ENQUEUED }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        connecting = false
        if (res.resultCode == Activity.RESULT_OK) {
            try {
                vm.onDriveAuthorized(DriveAuth.resultFromIntent(ctx, res.data).accessToken)
                authTick++
            } catch (e: Exception) {
                error = DriveAuth.explain(e)
            }
        } else {
            // Google often reports configuration problems as a "cancel"; dig out the real status.
            error = try {
                DriveAuth.resultFromIntent(ctx, res.data)
                "Sign-in was cancelled."
            } catch (e: Exception) {
                android.util.Log.w("PikaAuth", "Authorization failed", e)
                DriveAuth.explain(e)
            }
            showHelp = true
        }
    }

    fun connect() {
        error = null
        connecting = true
        scope.launch {
            try {
                val r = DriveAuth.authorize(ctx)
                val pi = r.pendingIntent
                if (r.hasResolution() && pi != null) {
                    authLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                } else {
                    connecting = false
                    vm.onDriveAuthorized(r.accessToken)
                }
            } catch (e: Exception) {
                connecting = false
                error = DriveAuth.explain(e)
                showHelp = true
            }
        }
    }

    Scaffold(topBar = { BackTopBar("Cloud backup", "Google Drive", onBack) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 4.dp, 16.dp, 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero card
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(PikaGradient)) {
                    Column(Modifier.padding(22.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(52.dp).background(Color(0x33FFFFFF), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (s.driveConnected) Icons.Rounded.CloudDone else Icons.Rounded.Cloud, null,
                                    tint = Color.White, modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    if (s.driveConnected) (if (s.downloadFromDrive) "Two-way sync is on" else "Backup is on") else "Back up to Google Drive",
                                    style = MaterialTheme.typography.titleLarge, color = Color.White,
                                )
                                Text(
                                    if (s.driveConnected) (s.driveEmail ?: "Connected") + " · last sync " + Fmt.relative(s.lastSync)
                                    else "Keep chosen folders synced, just like Drive on your PC",
                                    style = MaterialTheme.typography.bodySmall, color = Color(0xDDFFFFFF),
                                )
                            }
                        }
                        if (running != null) {
                            val done = running.progress.getInt(SyncWorker.KEY_DONE, 0)
                            val total = running.progress.getInt(SyncWorker.KEY_TOTAL, 0)
                            val name = running.progress.getString(SyncWorker.KEY_NAME).orEmpty()
                            Spacer(Modifier.height(16.dp))
                            Text(
                                if (total == 0) "Comparing phone and Drive…"
                                else {
                                    val p = running.progress
                                    "↑ ${p.getInt(SyncWorker.KEY_UP_DONE, 0)}/${p.getInt(SyncWorker.KEY_UP_TOTAL, 0)}   " +
                                        "↓ ${p.getInt(SyncWorker.KEY_DOWN_DONE, 0)}/${p.getInt(SyncWorker.KEY_DOWN_TOTAL, 0)}"
                                },
                                color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                            )
                            if (total > 0 && name.isNotBlank()) {
                                Text(name, color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (total > 0) {
                                LinearProgressIndicator(
                                    progress = { done.toFloat() / total },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = Color.White, trackColor = Color(0x44FFFFFF),
                                )
                            } else {
                                LinearProgressIndicator(
                                    Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = Color.White, trackColor = Color(0x44FFFFFF),
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!s.driveConnected) {
                                Button(
                                    onClick = { connect() },
                                    enabled = !connecting,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF3B2BCF)),
                                ) {
                                    if (connecting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    else Text("Connect Google account")
                                }
                            } else {
                                Button(
                                    onClick = { vm.syncNow() },
                                    enabled = running == null,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF3B2BCF)),
                                ) {
                                    Icon(Icons.Rounded.Sync, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (queued && running == null) "Waiting for network…" else "Sync now")
                                }
                                OutlinedButton(
                                    onClick = { vm.disconnectDrive() },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                ) { Text("Disconnect") }
                            }
                        }
                    }
                }
            }

            if (s.pendingUpdate.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "${s.pendingUpdate.size} photos were updated in Google Drive",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "For example dates fixed on your PC. Allow Pika to update the copies on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { vm.allowUpdates() }) { Text("Update") }
                        }
                    }
                }
            }

            if (s.pendingReplaced.isNotEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "${s.pendingReplaced.size} old HEIC/MOV copies can be removed",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                "They were converted to JPG/MP4 in Google Drive and the new versions are already on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { vm.removeReplaced() }) { Text("Remove old copies") }
                        }
                    }
                }
            }

            if (s.driveConnected && needsReconsent) {
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "Allow Pika to see your existing Drive files",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                "Needed to skip photos that are already in your Drive folders and to pick an existing folder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { connect() }) { Text("Grant access") }
                        }
                    }
                }
            }

            error?.let { msg ->
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Row(Modifier.padding(16.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(12.dp))
                            Text(msg, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Options
            item {
                Card2 {
                    ToggleRow(Icons.Rounded.Wifi, "Wi-Fi only", "Don't use mobile data for uploads", s.wifiOnly) {
                        vm.updateSync(wifiOnly = it)
                    }
                    ToggleRow(Icons.Rounded.BatteryChargingFull, "Only while charging", "Automatic backups wait for the charger", s.chargingOnly) {
                        vm.updateSync(charging = it)
                    }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null)
                            Spacer(Modifier.width(16.dp))
                            Text("Automatic sync every", style = MaterialTheme.typography.bodyLarge)
                        }
                        val options = listOf(1, 6, 12, 24)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            options.forEachIndexed { i, h ->
                                SegmentedButton(
                                    selected = s.intervalHours == h,
                                    onClick = { vm.updateSync(interval = h) },
                                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                                ) { Text("${h}h") }
                            }
                        }
                    }
                    ListItem(
                        headlineContent = { Text("Drive folder") },
                        supportingContent = {
                            Text(if (s.flatUpload) "${s.rootFolderName} / (all photos together)" else "${s.rootFolderName} / <album name>")
                        },
                        leadingContent = { Icon(Icons.Rounded.CreateNewFolder, null) },
                        trailingContent = {
                            Row {
                                TextButton(enabled = s.driveConnected, onClick = { choosingFolder = true }) { Text("Choose") }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    ToggleRow(
                        Icons.Rounded.FolderOff, "No album sub-folders",
                        "Upload everything straight into the Drive folder above", s.flatUpload,
                    ) { vm.setFlat(it) }
                    ToggleRow(
                        Icons.Rounded.CloudDownload, "Also download from Drive",
                        "Photos & videos that are only in the Drive folder get downloaded to the phone", s.downloadFromDrive,
                    ) { vm.setDownloadFromDrive(it) }
                    ListItem(
                        headlineContent = { Text("Skips duplicates") },
                        supportingContent = { Text("Files already in the Drive folder (same name & size) are never uploaded again") },
                        leadingContent = { Icon(Icons.Rounded.CloudDone, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                Text(
                    "Folders to back up", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                )
                Text(
                    "New photos and videos are uploaded, and everything in the Drive folders is kept on this device. To remove a photo everywhere, delete it in Drive (e.g. on your PC).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                )
            }

            items(albums, key = { it.bucketId }) { album ->
                val enabled = folders.firstOrNull { it.bucketId == album.bucketId }?.enabled == true
                val done = (counts[album.bucketId] ?: 0).coerceAtMost(album.count)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setFolderSync(album, !enabled) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MediaThumb(album.cover, Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(album.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (enabled) "$done of ${album.count} backed up" else "${album.count} items · ${album.relativePath.ifBlank { "/" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (enabled && album.count > 0) {
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { done.toFloat() / album.count },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = enabled, onCheckedChange = { vm.setFolderSync(album, it) })
                    }
                }
            }

            // Drive folders that don't exist on this device yet (e.g. a new tablet)
            if (s.driveConnected && s.driveRootId != null && !s.flatUpload) {
                val localNames = albums.map { it.name.lowercase() }.toSet()
                val cloudOnly = driveAlbums?.filter { it.second.lowercase() !in localNames }.orEmpty()
                item {
                    Text(
                        "Folders in Drive", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 6.dp, top = 10.dp),
                    )
                    Text(
                        when {
                            driveAlbums == null -> "Loading folders from ${s.rootFolderName}…"
                            cloudOnly.isEmpty() -> "Every folder in ${s.rootFolderName} is already on this device."
                            else -> "Not on this device yet — switch on to download them here (into DCIM)."
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                    )
                }
                items(cloudOnly, key = { "drive_" + it.first }) { (driveId, name) ->
                    val on = folders.any { it.name == name && it.enabled && it.driveFolderId == driveId } ||
                        vm.isDriveOnlyFolderEnabled(name)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (on) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setDriveOnlyFolderSync(driveId, name, !on) }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CloudDownload, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (on) "Downloading to DCIM/$name" else "Only in Drive",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = on, onCheckedChange = { vm.setDriveOnlyFolderSync(driveId, name, it) })
                        }
                    }
                }
            }

            // Setup help
            item {
                Card2 {
                    ListItem(
                        headlineContent = { Text("Setup (one time, for developers)") },
                        supportingContent = { Text("Needed so Google lets this app use your Drive") },
                        leadingContent = { Icon(Icons.Rounded.HelpOutline, null) },
                        trailingContent = { Icon(if (showHelp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { showHelp = !showHelp },
                    )
                    AnimatedVisibility(showHelp) {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                            val sha = remember { DriveAuth.signingSha1(ctx) }
                            Step("1", "Open console.cloud.google.com, create a project and enable the \"Google Drive API\".")
                            Step("2", "OAuth consent screen → External → add your Gmail as a Test user.")
                            Step("3", "Credentials → Create credentials → OAuth client ID → Android, with:")
                            CopyField("Package name", ctx.packageName)
                            CopyField("SHA-1 certificate", sha)
                            Step("4", "Come back here and tap \"Connect Google account\".")
                        }
                    }
                }
            }
        }
    }

    if (choosingFolder) {
        DriveFolderPicker(vm, onDismiss = { choosingFolder = false }) { id, name ->
            choosingFolder = false
            vm.setDriveRoot(id, name)
        }
    }

    if (renaming) {
        var text by remember { mutableStateOf(s.rootFolderName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Drive folder name") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) vm.updateSync(rootName = text.trim())
                    renaming = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

/** Browse "My Drive" folders and pick one as the backup destination. */
@Composable
private fun DriveFolderPicker(vm: MainViewModel, onDismiss: () -> Unit, onPick: (String, String) -> Unit) {
    // Breadcrumb stack of (id, name); "root" is My Drive.
    var stack by remember { mutableStateOf(listOf("root" to "My Drive")) }
    var folders by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val current = stack.last()
    var search by remember { mutableStateOf("") }
    LaunchedEffect(current.first, search) {
        folders = null
        err = null
        try {
            if (search.isNotBlank()) kotlinx.coroutines.delay(350)
            folders = if (search.isBlank()) vm.driveFolders(current.first) else vm.driveSearchFolders(search.trim())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            err = e.message ?: "Couldn't load folders"
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Choose Drive folder")
                Text(
                    stack.joinToString(" / ") { it.second },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
          Column {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                placeholder = { Text("Search all folders (incl. Computers)") },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            Box(Modifier.heightIn(min = 120.dp, max = 340.dp)) {
                val list = folders
                when {
                    err != null -> Text(err!!, color = MaterialTheme.colorScheme.error)
                    list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    list.isEmpty() -> Text(if (search.isBlank()) "No sub-folders here." else "No folders match.")
                    else -> LazyColumn {
                        if (stack.size > 1) item {
                            ListItem(
                                headlineContent = { Text("..  Back") },
                                leadingContent = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { stack = stack.dropLast(1) },
                            )
                        }
                        items(list) { (id, name) ->
                            ListItem(
                                headlineContent = { Text(name) },
                                leadingContent = { Icon(Icons.Rounded.Folder, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { search = ""; stack = stack + (id to name) },
                            )
                        }
                    }
                }
            }
          }
        },
        confirmButton = {
            TextButton(
                enabled = current.first != "root",
                onClick = { onPick(current.first, current.second) },
            ) { Text("Use \"${current.second}\"") }
        },
        dismissButton = {
            Row {
                if (stack.size > 1) TextButton(onClick = { stack = stack.dropLast(1) }) { Text("Up") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun Card2(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(vertical = 6.dp)) { content() }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun Step(n: String, text: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Box(
            Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(n, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium) }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CopyField(label: String, value: String) {
    val ctx = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().padding(start = 36.dp, top = 4.dp, bottom = 4.dp),
        onClick = {
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, value))
            Toast.makeText(ctx, "$label copied", Toast.LENGTH_SHORT).show()
        },
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
            Icon(Icons.Rounded.ContentCopy, "Copy", Modifier.size(18.dp))
        }
    }
}
