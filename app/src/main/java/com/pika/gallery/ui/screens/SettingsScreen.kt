package com.pika.gallery.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.security.AppLock
import com.pika.gallery.security.SetPinScreen
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pika.gallery.ui.components.BackTopBar
import com.pika.gallery.ui.hasFullMediaAccess
import com.pika.gallery.ui.mediaPermissions

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenSync: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val media by vm.media.collectAsStateWithLifecycle()
    val geo by vm.geo.collectAsStateWithLifecycle()
    val index by vm.indexState.collectAsStateWithLifecycle()
    var canManage by remember { mutableStateOf((Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(ctx))) }
    var fullAccess by remember { mutableStateOf(hasFullMediaAccess(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canManage = (Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(ctx))
        fullAccess = hasFullMediaAccess(ctx)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        fullAccess = hasFullMediaAccess(ctx)
        vm.refresh()
    }

    var changingPin by remember { mutableStateOf(false) }
    var bio by remember { mutableStateOf(AppLock.biometricEnabled(ctx)) }
    if (changingPin) {
        Dialog(onDismissRequest = { changingPin = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            SetPinScreen(title = "Choose a new PIN", onCancel = { changingPin = false }, onDone = { changingPin = false; vm.messages.tryEmit("PIN changed") })
        }
    }

    Scaffold(topBar = { BackTopBar("Settings", null, onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = 32.dp)
        ) {
            Group("Appearance") {
                Column(Modifier.padding(16.dp)) {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        listOf("System", "Light", "Dark").forEachIndexed { i, label ->
                            SegmentedButton(
                                selected = s.themeMode == i,
                                onClick = { vm.setTheme(i) },
                                shape = SegmentedButtonDefaults.itemShape(i, 3),
                            ) { Text(label) }
                        }
                    }
                }
                SwitchRow(Icons.Rounded.Palette, "Dynamic color", "Match your wallpaper colors (Material You)", s.dynamicColor) { vm.setDynamic(it) }
                SwitchRow(Icons.Rounded.Contrast, "Pure black", "AMOLED black in dark theme", s.amoled) { vm.setAmoled(it) }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ListItem(
                        headlineContent = { Text("Grid size: ${s.gridColumns} columns") },
                        supportingContent = { Text("Tip: pinch the grid to zoom in and out") },
                        leadingContent = { Icon(Icons.Rounded.GridView, null) },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    )
                    Slider(
                        value = s.gridColumns.toFloat(),
                        onValueChange = { vm.setGridColumns(it.toInt()) },
                        valueRange = 2f..7f, steps = 4,
                    )
                }
            }

            Group("Library") {
                SettingRow(Icons.Rounded.PhotoLibrary, "Library", "${media.size} items · ${geo.size} with location")
                if (!fullAccess) {
                    SettingRow(Icons.Rounded.VerifiedUser, "Limited photo access", "Pika can only see photos you picked. Tap to allow all.") {
                        permLauncher.launch(mediaPermissions())
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow(
                        Icons.Rounded.VerifiedUser, "Manage media without asking",
                        "Delete, trash and favorite without a confirmation popup every time", canManage,
                    ) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.parse("package:${ctx.packageName}"))
                        )
                    }
                }
                SettingRow(
                    Icons.Rounded.TravelExplore, "Location & camera index",
                    if (index.running) "Scanning ${index.done}/${index.total}…" else "Up to date — tap to rebuild",
                ) { vm.rebuildIndex() }
                if (!vm.indexer.hasLocationPermission()) {
                    SettingRow(Icons.Rounded.Refresh, "Allow media location", "Needed to read GPS from photos") {
                        permLauncher.launch(arrayOf(Manifest.permission.ACCESS_MEDIA_LOCATION))
                    }
                }
            }

            Group("Privacy & lock") {
                SettingRow(Icons.Rounded.Pin, "Change PIN", "Pika asks for your 4-digit PIN every time it opens") { changingPin = true }
                if (AppLock.biometricAvailable(ctx)) {
                    SwitchRow(Icons.Rounded.Fingerprint, "Unlock with fingerprint or face", "You can still use the PIN anytime", bio) {
                        AppLock.setBiometricEnabled(ctx, it); bio = it
                    }
                }
            }

            Group("Cloud") {
                SettingRow(
                    Icons.Rounded.CloudUpload, "Google Drive backup",
                    if (s.driveConnected) "Connected${s.driveEmail?.let { " · $it" } ?: ""}" else "Not connected",
                    onClick = onOpenSync,
                )
            }

            Group("About") {
                SettingRow(Icons.Rounded.DarkMode, "Pika Gallery", "Version 1.0 · Maps © OpenStreetMap contributors, © CARTO")
                SettingRow(Icons.Rounded.Info, "Privacy", "Everything stays on your phone. Only folders you choose are uploaded to your own Google Drive.")
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, top = 20.dp, bottom = 8.dp),
    )
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) { Column { content() } }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = if (onClick != null) Modifier.clickableRow(onClick) else Modifier,
    )
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickableRow { onChange(!checked) },
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
