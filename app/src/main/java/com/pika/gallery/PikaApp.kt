package com.pika.gallery

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import com.pika.gallery.data.AppDatabase
import com.pika.gallery.data.MediaRepository
import com.pika.gallery.data.MetaIndexer
import com.pika.gallery.data.Prefs
import com.pika.gallery.data.ThumbFetcher
import com.pika.gallery.data.ThumbKeyer
import com.pika.gallery.sync.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import java.io.File

class PikaApp : Application(), ImageLoaderFactory {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val prefs: Prefs by lazy { Prefs(this) }
    val mediaRepo: MediaRepository by lazy { MediaRepository(this) }
    val indexer: MetaIndexer by lazy { MetaIndexer(this, db, appScope) }
    val syncMutex = Mutex()

    override fun onCreate() {
        super.onCreate()
        org.osmdroid.config.Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
        Notifications.createChannels(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(ThumbKeyer())
            add(ThumbFetcher.Factory())
            add(ImageDecoderDecoder.Factory())
            add(VideoFrameDecoder.Factory())
        }
        .crossfade(true)
        .build()
}
