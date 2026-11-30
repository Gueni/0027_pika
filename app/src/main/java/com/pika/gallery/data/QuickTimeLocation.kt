package com.pika.gallery.data

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Reads the GPS location from MOV/MP4 files. iPhone videos store it in QuickTime "mdta" metadata
 * (key com.apple.quicktime.location.ISO6709), which Android's MediaMetadataRetriever ignores.
 * We walk the top-level boxes (skipping the huge mdat) and scan only the 'moov' box.
 */
object QuickTimeLocation {

    private val ISO6709 = Regex("""([+-]\d{1,2}\.\d{3,})([+-]\d{1,3}\.\d{3,})""")
    private const val MAX_MOOV = 32 * 1024 * 1024

    fun read(context: Context, uri: Uri): DoubleArray? = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).channel.use { ch -> findInMoov(ch) }
        }
    } catch (_: Throwable) {
        null
    }

    private fun readFully(ch: FileChannel, buf: ByteBuffer, position: Long): Int {
        var pos = position
        var total = 0
        while (buf.hasRemaining()) {
            val n = ch.read(buf, pos)
            if (n <= 0) break
            pos += n
            total += n
        }
        return total
    }

    private fun findInMoov(ch: FileChannel): DoubleArray? {
        val size = ch.size()
        var pos = 0L
        val hdr = ByteBuffer.allocate(16)
        var guard = 0
        while (pos + 8 <= size && guard++ < 10_000) {
            hdr.clear(); hdr.limit(8)
            if (readFully(ch, hdr, pos) < 8) return null
            hdr.flip()
            var boxSize = hdr.int.toLong() and 0xffffffffL
            val type = ByteArray(4).also { hdr.get(it) }.toString(Charsets.US_ASCII)
            var headerLen = 8
            if (boxSize == 1L) {
                hdr.clear(); hdr.limit(8)
                if (readFully(ch, hdr, pos + 8) < 8) return null
                hdr.flip()
                boxSize = hdr.long
                headerLen = 16
            } else if (boxSize == 0L) {
                boxSize = size - pos
            }
            if (boxSize < headerLen) return null
            if (type == "moov") {
                val len = minOf(boxSize, MAX_MOOV.toLong()).toInt()
                val buf = ByteBuffer.allocate(len)
                val read = readFully(ch, buf, pos)
                val text = String(buf.array(), 0, read, Charsets.ISO_8859_1)
                val m = ISO6709.find(text) ?: return null
                val lat = m.groupValues[1].toDoubleOrNull() ?: return null
                val lng = m.groupValues[2].toDoubleOrNull() ?: return null
                if (lat !in -90.0..90.0 || lng !in -180.0..180.0 || (lat == 0.0 && lng == 0.0)) return null
                return doubleArrayOf(lat, lng)
            }
            pos += boxSize
        }
        return null
    }
}
