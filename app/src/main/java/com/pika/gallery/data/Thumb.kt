package com.pika.gallery.data

import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.Dimension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Thumbnail request served by MediaStore's own thumbnail cache (fast, works for videos too). */
data class Thumb(val uri: Uri, val version: Long = 0L)

class ThumbFetcher(private val data: Thumb, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val w = (options.size.width as? Dimension.Pixels)?.px ?: 384
        val h = (options.size.height as? Dimension.Pixels)?.px ?: 384
        val side = max(w, h).coerceIn(96, 720)
        val bmp = options.context.contentResolver.loadThumbnail(
            data.uri, android.util.Size(side, side), null
        )
        DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bmp),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<Thumb> {
        override fun create(data: Thumb, options: Options, imageLoader: ImageLoader): Fetcher =
            ThumbFetcher(data, options)
    }
}

class ThumbKeyer : Keyer<Thumb> {
    override fun key(data: Thumb, options: Options): String = "thumb:${data.uri}:${data.version}"
}
