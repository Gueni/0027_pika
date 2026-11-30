package com.pika.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pika.gallery.data.Fmt
import com.pika.gallery.data.Media
import com.pika.gallery.ui.theme.CaptionOnImage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class Grouping { DAY, MONTH, YEAR, ALBUM, NONE }

/** User-selectable sort keys (stored as ordinal in settings). */
enum class SortBy(val label: String) { TAKEN("Date taken"), ADDED("Date added"), NAME("Name"), SIZE("File size") }

/** User-selectable grouping (stored as ordinal in settings). AUTO = day or month depending on zoom. */
enum class GroupBy(val label: String) { AUTO("Auto"), DAY("Day"), MONTH("Month"), YEAR("Year"), ALBUM("Album"), NONE("None") }

fun sortMedia(items: List<Media>, sortBy: SortBy, desc: Boolean, groupBy: GroupBy): List<Media> {
    val cmp: Comparator<Media> = when (sortBy) {
        SortBy.TAKEN -> compareBy { it.dateTaken }
        SortBy.ADDED -> compareBy { it.dateModified }
        SortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortBy.SIZE -> compareBy { it.size }
    }
    var sorted = items.sortedWith(if (desc) cmp.reversed() else cmp)
    if (groupBy == GroupBy.ALBUM) sorted = sorted.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.bucketName }) // stable
    return sorted
}

/** Which grid grouping to use: date groupings only make sense when sorting by a date. */
fun gridGrouping(sortBy: SortBy, groupBy: GroupBy, columns: Int): Grouping = when {
    groupBy == GroupBy.ALBUM -> Grouping.ALBUM
    groupBy == GroupBy.NONE || sortBy == SortBy.NAME || sortBy == SortBy.SIZE -> Grouping.NONE
    groupBy == GroupBy.DAY -> Grouping.DAY
    groupBy == GroupBy.MONTH -> Grouping.MONTH
    groupBy == GroupBy.YEAR -> Grouping.YEAR
    else -> if (columns >= 5) Grouping.MONTH else Grouping.DAY
}

private val BY_TAKEN: (Media) -> Long = { it.dateTaken }
private val BY_ADDED: (Media) -> Long = { it.dateModified * 1000 }

fun dateOfFor(sortBy: SortBy): (Media) -> Long = if (sortBy == SortBy.ADDED) BY_ADDED else BY_TAKEN

private sealed interface Entry {
    val key: Any

    data class Header(override val key: String, val title: String, val ids: List<Long>) : Entry
    data class Cell(val media: Media, val index: Int) : Entry {
        override val key: Any get() = media.id
    }
}

private fun buildEntries(items: List<Media>, grouping: Grouping, dateOf: (Media) -> Long): List<Entry> {
    if (grouping == Grouping.NONE) return items.mapIndexed { i, m -> Entry.Cell(m, i) }
    val out = ArrayList<Entry>(items.size + items.size / 8)
    var currentKey: String? = null
    var headerIdx = -1
    var ids = ArrayList<Long>()
    items.forEachIndexed { i, m ->
        val t = dateOf(m)
        val d = Fmt.localDate(t)
        val key = when (grouping) {
            Grouping.DAY -> d.toString()
            Grouping.MONTH -> "${d.year}-${d.monthValue}"
            Grouping.YEAR -> "${d.year}"
            else -> "a_${m.bucketName}"
        }
        if (key != currentKey) {
            if (headerIdx >= 0) out[headerIdx] = (out[headerIdx] as Entry.Header).copy(ids = ids)
            ids = ArrayList()
            currentKey = key
            val title = when (grouping) {
                Grouping.DAY -> Fmt.dayLabel(t)
                Grouping.MONTH -> Fmt.monthLabel(t)
                Grouping.YEAR -> d.year.toString()
                else -> m.bucketName
            }
            out += Entry.Header("h_${key}_${out.size}", title, emptyList())
            headerIdx = out.lastIndex
        }
        ids += m.id
        out += Entry.Cell(m, i)
    }
    if (headerIdx >= 0) out[headerIdx] = (out[headerIdx] as Entry.Header).copy(ids = ids)
    return out
}

/** Two-finger pinch on the grid changes the column count (one step per gesture). */
@Composable
private fun rememberPinch(columns: Int, onChange: (Int) -> Unit): Modifier {
    val cols by rememberUpdatedState(columns)
    val change by rememberUpdatedState(onChange)
    return Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            var fired = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                if (pressed >= 2) {
                    zoom *= event.calculateZoom()
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                    if (!fired) {
                        if (zoom > 1.25f && cols > 2) {
                            change(cols - 1); fired = true
                        } else if (zoom < 0.8f && cols < 7) {
                            change(cols + 1); fired = true
                        }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<Media>,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 4,
    onColumnsChange: ((Int) -> Unit)? = null,
    grouping: Grouping = if (columns >= 5) Grouping.MONTH else Grouping.DAY,
    selection: Set<Long> = emptySet(),
    onSelectionChange: (Set<Long>) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyGridState = rememberLazyGridState(),
    selectOnTap: Boolean = false,
    dateOf: (Media) -> Long = { it.dateTaken },
    topContent: (LazyGridScope.() -> Unit)? = null,
) {
    val entries = remember(items, grouping, dateOf) { buildEntries(items, grouping, dateOf) }
    val selecting = selection.isNotEmpty()
    val pinch = if (onColumnsChange != null) rememberPinch(columns, onColumnsChange) else Modifier
    val headerOffset = if (topContent != null) 1 else 0

    Box(modifier) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().then(pinch),
        ) {
            topContent?.invoke(this)
            items(
                count = entries.size,
                key = { entries[it].key },
                span = { i -> if (entries[i] is Entry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                contentType = { if (entries[it] is Entry.Header) 0 else 1 },
            ) { i ->
                when (val e = entries[i]) {
                    is Entry.Header -> {
                        val allSelected = selecting && e.ids.all { it in selection }
                        GroupHeader(
                            title = e.title,
                            count = e.ids.size,
                            selecting = selecting,
                            allSelected = allSelected,
                            onToggle = {
                                onSelectionChange(if (allSelected) selection - e.ids.toSet() else selection + e.ids)
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    is Entry.Cell -> {
                        val id = e.media.id
                        MediaCell(
                            media = e.media,
                            selected = id in selection,
                            selecting = selecting,
                            onClick = {
                                if (selecting || selectOnTap) {
                                    onSelectionChange(if (id in selection) selection - id else selection + id)
                                } else onOpen(e.index)
                            },
                            onLongClick = { onSelectionChange(if (id in selection) selection - id else selection + id) },
                            modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                        )
                    }
                }
            }
        }
        if (entries.size > 60) {
            FastScroller(
                state = state,
                label = { idx ->
                    val e = entries.getOrNull(idx - headerOffset)
                    when (e) {
                        is Entry.Cell -> Fmt.monthShort(dateOf(e.media))
                        is Entry.Header -> entries.getOrNull(idx - headerOffset + 1)
                            ?.let { (it as? Entry.Cell)?.media }?.let { Fmt.monthShort(dateOf(it)) }
                        null -> null
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(contentPadding),
            )
        }
    }
}

@Composable
private fun GroupHeader(
    title: String,
    count: Int,
    selecting: Boolean,
    allSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                "$count item${if (count == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(selecting, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            IconButton(onClick = onToggle) {
                Icon(
                    if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    "Select day",
                    tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaCell(
    media: Media,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(if (selected) 0.84f else 1f, label = "scale")
    val corner by animateDpAsState(if (selected) 14.dp else 2.dp, label = "corner")
    Box(
        modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(corner))
        ) {
            MediaThumb(media, Modifier.fillMaxSize())
            if (media.isVideo || media.isFavorite) {
                Box(
                    Modifier.fillMaxWidth().height(28.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000))))
                )
            }
            if (media.isVideo) {
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Fmt.duration(media.durationMs), style = CaptionOnImage)
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(14.dp), tint = Color.White)
                }
            }
            if (media.isFavorite) {
                Icon(
                    Icons.Rounded.Favorite, null,
                    Modifier.align(Alignment.BottomStart).padding(5.dp).size(13.dp),
                    tint = Color.White,
                )
            }
        }
        if (selecting) {
            Box(Modifier.align(Alignment.TopStart).padding(6.dp)) {
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle, "Selected",
                        Modifier.size(24.dp).background(Color.White, CircleShape),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Box(
                        Modifier.size(22.dp).border(2.dp, Color.White, CircleShape)
                            .background(Color(0x33000000), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun FastScroller(
    state: LazyGridState,
    label: (Int) -> String?,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val fraction by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo.size
            if (total == 0 || total <= visible) -1f
            else state.firstVisibleItemIndex.toFloat() / (total - visible).coerceAtLeast(1)
        }
    }
    val show = dragging || state.isScrollInProgress
    val alpha by animateFloatAsState(
        if (show) 1f else 0f,
        animationSpec = tween(if (show) 120 else 600, delayMillis = if (show) 0 else 900),
        label = "scrollerAlpha",
    )
    if (fraction < 0f) return

    BoxWithConstraints(modifier.fillMaxHeight().width(200.dp)) {
        val density = LocalDensity.current
        val trackPx = constraints.maxHeight.toFloat()
        val thumbH = with(density) { 52.dp.toPx() }
        val f = (if (dragging) dragFraction else fraction).coerceIn(0f, 1f)
        val y = ((trackPx - thumbH) * f).roundToInt()

        fun jump(pos: Float) {
            dragFraction = (pos / trackPx).coerceIn(0f, 1f)
            val total = state.layoutInfo.totalItemsCount
            if (total > 0) {
                val target = (dragFraction * (total - 1)).roundToInt()
                scope.launch { state.scrollToItem(target) }
            }
        }

        val input = if (alpha > 0.05f || dragging) Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragStart = { o -> dragging = true; jump(o.y) },
                onDragEnd = { dragging = false },
                onDragCancel = { dragging = false },
                onVerticalDrag = { change, _ -> change.consume(); jump(change.position.y) },
            )
        } else Modifier

        Box(Modifier.fillMaxHeight().width(44.dp).align(Alignment.TopEnd).then(input))
        Box(
            Modifier.offset { IntOffset(0, y) }.align(Alignment.TopEnd).padding(end = 4.dp)
                .graphicsLayer { this.alpha = alpha }
                .size(width = if (dragging) 8.dp else 6.dp, height = 52.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        if (dragging) {
            val idx = state.firstVisibleItemIndex
            val text = label(idx)
            if (text != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 28.dp).offset { IntOffset(0, y) },
                ) {
                    Text(
                        text,
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
