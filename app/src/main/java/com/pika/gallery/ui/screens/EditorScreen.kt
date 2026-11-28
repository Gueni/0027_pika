package com.pika.gallery.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pika.gallery.data.Media
import com.pika.gallery.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import android.graphics.ColorMatrix as AndroidColorMatrix

private enum class EditTab(val label: String) { CROP("Crop"), ADJUST("Adjust"), FILTERS("Filters") }

private enum class AdjustKind(val label: String) { BRIGHTNESS("Brightness"), CONTRAST("Contrast"), SATURATION("Saturation"), WARMTH("Warmth") }

private enum class Look(val label: String) { NONE("Original"), VIVID("Vivid"), WARM("Warm"), COOL("Cool"), MONO("Mono"), NOIR("Noir"), SEPIA("Sepia"), FADE("Fade") }

private data class Adjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
) {
    operator fun get(k: AdjustKind) = when (k) {
        AdjustKind.BRIGHTNESS -> brightness
        AdjustKind.CONTRAST -> contrast
        AdjustKind.SATURATION -> saturation
        AdjustKind.WARMTH -> warmth
    }

    fun with(k: AdjustKind, v: Float) = when (k) {
        AdjustKind.BRIGHTNESS -> copy(brightness = v)
        AdjustKind.CONTRAST -> copy(contrast = v)
        AdjustKind.SATURATION -> copy(saturation = v)
        AdjustKind.WARMTH -> copy(warmth = v)
    }

    val isIdentity get() = brightness == 0f && contrast == 0f && saturation == 0f && warmth == 0f
}

private fun contrastMatrix(c: Float): AndroidColorMatrix {
    val s = 1f + c
    val t = (-0.5f * s + 0.5f) * 255f
    return AndroidColorMatrix(floatArrayOf(s, 0f, 0f, 0f, t, 0f, s, 0f, 0f, t, 0f, 0f, s, 0f, t, 0f, 0f, 0f, 1f, 0f))
}

private fun offsetMatrix(r: Float, g: Float, b: Float) =
    AndroidColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, r, 0f, 1f, 0f, 0f, g, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f))

private fun satMatrix(s: Float) = AndroidColorMatrix().apply { setSaturation(s) }

private fun lookMatrix(look: Look): AndroidColorMatrix = AndroidColorMatrix().apply {
    when (look) {
        Look.NONE -> {}
        Look.VIVID -> { postConcat(satMatrix(1.45f)); postConcat(contrastMatrix(0.12f)) }
        Look.WARM -> { postConcat(offsetMatrix(18f, 4f, -18f)); postConcat(satMatrix(1.1f)) }
        Look.COOL -> { postConcat(offsetMatrix(-14f, 0f, 20f)) }
        Look.MONO -> postConcat(satMatrix(0f))
        Look.NOIR -> { postConcat(satMatrix(0f)); postConcat(contrastMatrix(0.45f)) }
        Look.SEPIA -> postConcat(
            AndroidColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
        Look.FADE -> { postConcat(satMatrix(0.75f)); postConcat(contrastMatrix(-0.22f)); postConcat(offsetMatrix(16f, 16f, 16f)) }
    }
}

private fun buildMatrix(look: Look, a: Adjustments): AndroidColorMatrix = lookMatrix(look).apply {
    if (a.saturation != 0f) postConcat(satMatrix(1f + a.saturation))
    if (a.contrast != 0f) postConcat(contrastMatrix(a.contrast * 0.8f))
    if (a.brightness != 0f) postConcat(offsetMatrix(a.brightness * 90f, a.brightness * 90f, a.brightness * 90f))
    if (a.warmth != 0f) postConcat(offsetMatrix(a.warmth * 30f, a.warmth * 6f, -a.warmth * 30f))
}

private fun AndroidColorMatrix.toCompose() = ColorFilter.colorMatrix(ComposeColorMatrix(array))

private fun decode(context: Context, uri: Uri, maxSide: Int): Bitmap {
    val src = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(src) { d, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val longest = max(w, h)
        if (longest > maxSide) {
            val f = maxSide.toFloat() / longest
            d.setTargetSize((w * f).toInt().coerceAtLeast(1), (h * f).toInt().coerceAtLeast(1))
        }
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

private fun transform(src: Bitmap, rotate: Float = 0f, flipH: Boolean = false): Bitmap {
    val m = Matrix().apply {
        if (rotate != 0f) postRotate(rotate)
        if (flipH) postScale(-1f, 1f)
    }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

private fun render(src: Bitmap, crop: Rect, matrix: AndroidColorMatrix?): Bitmap {
    val x = (crop.left * src.width).toInt().coerceIn(0, src.width - 1)
    val y = (crop.top * src.height).toInt().coerceIn(0, src.height - 1)
    val w = ((crop.right - crop.left) * src.width).toInt().coerceIn(1, src.width - x)
    val h = ((crop.bottom - crop.top) * src.height).toInt().coerceIn(1, src.height - y)
    val cropped = if (x == 0 && y == 0 && w == src.width && h == src.height) src else Bitmap.createBitmap(src, x, y, w, h)
    if (matrix == null) return cropped
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(cropped, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(matrix) })
    return out
}

/** Largest centered rect with the given pixel aspect ratio, in normalized coords. */
private fun fitAspect(ratio: Float?, bw: Int, bh: Int): Rect {
    if (ratio == null) return Rect(0f, 0f, 1f, 1f)
    val imgRatio = bw.toFloat() / bh
    return if (ratio > imgRatio) {
        val hn = imgRatio / ratio
        Rect(0f, (1 - hn) / 2, 1f, (1 + hn) / 2)
    } else {
        val wn = ratio / imgRatio
        Rect((1 - wn) / 2, 0f, (1 + wn) / 2, 1f)
    }
}

private const val MIN_CROP = 0.08f

private fun dragCrop(c: Rect, mode: Int, dx: Float, dy: Float, ratioN: Float?): Rect {
    if (mode == 5) {
        val w = c.width
        val h = c.height
        val l = (c.left + dx).coerceIn(0f, 1f - w)
        val t = (c.top + dy).coerceIn(0f, 1f - h)
        return Rect(l, t, l + w, t + h)
    }
    var l = c.left
    var t = c.top
    var r = c.right
    var b = c.bottom
    when (mode) {
        1 -> { l += dx; t += dy }
        2 -> { r += dx; t += dy }
        3 -> { l += dx; b += dy }
        4 -> { r += dx; b += dy }
    }
    l = l.coerceIn(0f, r - MIN_CROP)
    r = r.coerceIn(l + MIN_CROP, 1f)
    t = t.coerceIn(0f, b - MIN_CROP)
    b = b.coerceIn(t + MIN_CROP, 1f)
    if (ratioN != null) {
        var w = r - l
        var h = w / ratioN
        val maxH = if (mode == 1 || mode == 2) b else 1f - t
        if (h > maxH) { h = maxH; w = h * ratioN }
        if (mode == 1 || mode == 3) l = r - w else r = l + w
        if (mode == 1 || mode == 2) t = b - h else b = t + h
    }
    return Rect(l, t, r, b)
}

@Composable
fun EditorScreen(vm: MainViewModel, onBack: () -> Unit) {
    val media = vm.editorTarget
    if (media == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(EditTab.CROP) }
    var crop by remember { mutableStateOf(Rect(0f, 0f, 1f, 1f)) }
    var ratio by remember { mutableStateOf<Float?>(null) }
    var ratioLabel by remember { mutableStateOf("Free") }
    var adjust by remember { mutableStateOf(Adjustments()) }
    var adjustKind by remember { mutableStateOf(AdjustKind.BRIGHTNESS) }
    var look by remember { mutableStateOf(Look.NONE) }
    var showOriginal by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(media.id) {
        try {
            bitmap = withContext(Dispatchers.IO) { decode(ctx, media.uri, 3072) }
        } catch (e: Exception) {
            error = "Can't open this image for editing (${e.message})"
        }
    }
    val bmp = bitmap
    val image: ImageBitmap? = remember(bmp) { bmp?.asImageBitmap() }
    val preview: ImageBitmap? = remember(bmp) {
        bmp?.let { b ->
            val s = 160f / max(b.width, b.height)
            Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true).asImageBitmap()
        }
    }
    val matrix = remember(look, adjust) { buildMatrix(look, adjust) }
    val edited = look != Look.NONE || !adjust.isIdentity
    val cropped = crop != Rect(0f, 0f, 1f, 1f)

    fun rotate() {
        val b = bitmap ?: return
        bitmap = transform(b, rotate = 90f)
        crop = Rect(0f, 0f, 1f, 1f)
        ratio = null; ratioLabel = "Free"
    }

    fun flip() {
        val b = bitmap ?: return
        bitmap = transform(b, flipH = true)
        crop = Rect(1f - crop.right, crop.top, 1f - crop.left, crop.bottom)
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0E))) {
        Column(Modifier.fillMaxSize()) {
            // Top bar
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, "Cancel", tint = Color.White) }
                Text("Edit", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).pointerInput(Unit) {
                        detectTapGestures(onPress = { showOriginal = true; tryAwaitRelease(); showOriginal = false })
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Compare, "Hold to compare", tint = Color.White) }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = { askSave = true },
                    enabled = bmp != null && !saving,
                    modifier = Modifier.padding(end = 8.dp),
                ) { Text("Save") }
            }

            // Canvas
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                if (image == null || bmp == null) {
                    if (error != null) Text(error!!, color = Color.White)
                    else CircularProgressIndicator()
                } else {
                    val density = LocalDensity.current
                    val cw = constraints.maxWidth.toFloat()
                    val ch = constraints.maxHeight.toFloat()
                    val scale = min(cw / bmp.width, ch / bmp.height)
                    val dw = bmp.width * scale
                    val dh = bmp.height * scale
                    val ratioN = ratio?.let { it * bmp.height / bmp.width }
                    Box(Modifier.size(with(density) { dw.toDp() }, with(density) { dh.toDp() })) {
                        Image(
                            bitmap = image,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = if (showOriginal) null else matrix.toCompose(),
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (tab == EditTab.CROP) {
                            var mode by remember { mutableStateOf(0) }
                            val tol = with(density) { 36.dp.toPx() }
                            Canvas(
                                Modifier.fillMaxSize().pointerInput(dw, dh, ratioN) {
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            val l = crop.left * dw
                                            val t = crop.top * dh
                                            val r = crop.right * dw
                                            val b = crop.bottom * dh
                                            fun near(x: Float, y: Float) = abs(p.x - x) < tol && abs(p.y - y) < tol
                                            mode = when {
                                                near(l, t) -> 1
                                                near(r, t) -> 2
                                                near(l, b) -> 3
                                                near(r, b) -> 4
                                                p.x in l..r && p.y in t..b -> 5
                                                else -> 0
                                            }
                                        },
                                        onDrag = { change, d ->
                                            if (mode != 0) {
                                                change.consume()
                                                crop = dragCrop(crop, mode, d.x / dw, d.y / dh, ratioN)
                                            }
                                        },
                                        onDragEnd = { mode = 0 },
                                    )
                                }
                            ) {
                                val l = crop.left * size.width
                                val t = crop.top * size.height
                                val r = crop.right * size.width
                                val b = crop.bottom * size.height
                                val dim = Color(0xAA000000)
                                drawRect(dim, Offset(0f, 0f), Size(size.width, t))
                                drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(dim, Offset(0f, t), Size(l, b - t))
                                drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
                                val grid = Color(0x66FFFFFF)
                                for (i in 1..2) {
                                    val x = l + (r - l) * i / 3
                                    val y = t + (b - t) * i / 3
                                    drawLine(grid, Offset(x, t), Offset(x, b), 1.5f)
                                    drawLine(grid, Offset(l, y), Offset(r, y), 1.5f)
                                }
                                drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(2.5f))
                                val hl = 22.dp.toPx()
                                val hw = 4.dp.toPx()
                                listOf(Offset(l, t) to Offset(1f, 1f), Offset(r, t) to Offset(-1f, 1f), Offset(l, b) to Offset(1f, -1f), Offset(r, b) to Offset(-1f, -1f))
                                    .forEach { (o, dir) ->
                                        drawLine(Color.White, o, Offset(o.x + hl * dir.x, o.y), hw)
                                        drawLine(Color.White, o, Offset(o.x, o.y + hl * dir.y), hw)
                                    }
                            }
                        }
                    }
                }
            }

            // Tool panel
            Column(Modifier.fillMaxWidth().background(Color(0xFF15151A)).navigationBarsPadding().padding(top = 12.dp)) {
                when (tab) {
                    EditTab.CROP -> {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ToolButton(Icons.Rounded.Rotate90DegreesCw, "Rotate") { rotate() }
                            ToolButton(Icons.Rounded.Flip, "Flip") { flip() }
                            ToolButton(Icons.Rounded.RestartAlt, "Reset") { crop = Rect(0f, 0f, 1f, 1f); ratio = null; ratioLabel = "Free" }
                            val b = bmp
                            listOf<Pair<String, Float?>>(
                                "Free" to null,
                                "Original" to b?.let { it.width.toFloat() / it.height },
                                "1:1" to 1f, "4:3" to 4f / 3, "3:4" to 3f / 4, "16:9" to 16f / 9, "9:16" to 9f / 16,
                            ).forEach { (label, r) ->
                                EditorChip(label, ratioLabel == label) {
                                    ratioLabel = label
                                    ratio = r
                                    if (b != null) crop = fitAspect(r, b.width, b.height)
                                }
                            }
                        }
                    }
                    EditTab.ADJUST -> {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AdjustKind.entries.forEach { k ->
                                val v = adjust[k]
                                EditorChip(if (v != 0f) "${k.label} ${(v * 100).toInt()}" else k.label, adjustKind == k) { adjustKind = k }
                            }
                        }
                        Slider(
                            value = adjust[adjustKind],
                            onValueChange = { adjust = adjust.with(adjustKind, it) },
                            valueRange = -1f..1f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x44FFFFFF)),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        )
                        TextButton(onClick = { adjust = Adjustments() }, modifier = Modifier.align(Alignment.End).padding(end = 8.dp)) {
                            Text("Reset adjustments")
                        }
                    }
                    EditTab.FILTERS -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(Look.entries) { l ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { look = l }) {
                                    if (preview != null) {
                                        Image(
                                            preview, null,
                                            contentScale = ContentScale.Crop,
                                            colorFilter = lookMatrix(l).toCompose(),
                                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp))
                                                .then(if (look == l) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier),
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(l.label, color = if (look == l) MaterialTheme.colorScheme.primary else Color.White, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    EditTab.entries.forEach { t ->
                        val selected = tab == t
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { tab = t }.padding(horizontal = 18.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                when (t) {
                                    EditTab.CROP -> Icons.Rounded.Crop
                                    EditTab.ADJUST -> Icons.Rounded.Tune
                                    EditTab.FILTERS -> Icons.Rounded.PhotoFilter
                                },
                                t.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else Color(0xAAFFFFFF),
                            )
                            Text(t.label, color = if (selected) MaterialTheme.colorScheme.primary else Color(0xAAFFFFFF), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (saving) {
            Box(Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }

    if (askSave) {
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text("Save changes") },
            text = {
                Text(
                    if (!edited && !cropped) "No changes yet — save anyway?"
                    else "Save the edited photo as a new copy, or replace the original? Date, camera and location info are kept."
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        askSave = false
                        val b = bmp ?: return@TextButton
                        saving = true
                        scope.launch {
                            val out = withContext(Dispatchers.Default) { render(b, crop, if (edited) matrix else null) }
                            vm.saveEdited(media, out, overwrite = false)
                            saving = false
                            onBack()
                        }
                    }) { Text("Save as copy") }
                    TextButton(onClick = {
                        askSave = false
                        val b = bmp ?: return@TextButton
                        saving = true
                        scope.launch {
                            val out = withContext(Dispatchers.Default) { render(b, crop, if (edited) matrix else null) }
                            vm.saveEdited(media, out, overwrite = true)
                            saving = false
                            onBack()
                        }
                    }) { Text("Replace original") }
                }
            },
            dismissButton = { TextButton(onClick = { askSave = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(icon, label, tint = Color.White)
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EditorChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            labelColor = Color.White,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}
