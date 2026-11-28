package com.pika.gallery.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dayThisYear = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val dayOtherYear = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    private val month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val monthShort = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    private val full = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val short = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun localDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun dayLabel(ms: Long): String {
        val d = localDate(ms)
        val today = LocalDate.now()
        return when {
            d == today -> "Today"
            d == today.minusDays(1) -> "Yesterday"
            d.year == today.year -> d.format(dayThisYear)
            else -> d.format(dayOtherYear)
        }
    }

    fun monthLabel(ms: Long): String = localDate(ms).format(month)
    fun monthShort(ms: Long): String = localDate(ms).format(monthShort)
    fun fullDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(full)
    fun time(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(time)
    fun shortDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(short)
    fun monthName(ms: Long): String =
        localDate(ms).month.getDisplayName(TextStyle.FULL, Locale.getDefault())

    fun size(bytes: Long): String {
        if (bytes <= 0) return "—"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var u = 0
        while (v >= 1024 && u < units.lastIndex) {
            v /= 1024; u++
        }
        return if (u == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", v, units[u])
    }

    fun duration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun exposure(seconds: Double): String =
        if (seconds >= 1.0) String.format(Locale.US, "%.1fs", seconds)
        else "1/${(1.0 / seconds).roundToInt()}s"

    fun megapixels(w: Int, h: Int): String =
        if (w <= 0 || h <= 0) "" else String.format(Locale.US, "%.1f MP", w * h / 1_000_000.0)

    fun relative(ms: Long): String {
        if (ms <= 0) return "Never"
        val diff = (System.currentTimeMillis() - ms) / 1000
        return when {
            diff < 60 -> "Just now"
            diff < 3600 -> "${diff / 60} min ago"
            diff < 86400 -> "${diff / 3600} h ago"
            else -> shortDate(ms)
        }
    }
}
