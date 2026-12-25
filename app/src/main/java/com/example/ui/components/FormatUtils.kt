package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor

object FormatUtils {
    fun formatCount(count: Int): String {
        return when {
            count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0).replace(".0", "")
            count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0).replace(".0", "")
            else -> count.toString()
        }
    }

    fun formatViewsBn(views: Int): String {
        return "${formatCount(views)} ভিউ"
    }

    fun formatRelativeTimeBn(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "নতুন"
        val diff = System.currentTimeMillis() - timestampMillis
        val seconds = diff / 1000L
        val minutes = seconds / 60L
        val hours = minutes / 60L
        val days = hours / 24L
        val weeks = days / 7L
        val months = days / 30L
        val years = days / 365L

        return when {
            seconds < 60 -> "এইমাত্র"
            minutes < 60 -> "$minutes মিনিট আগে"
            hours < 24 -> "$hours ঘণ্টা আগে"
            days < 7 -> "$days দিন আগে"
            weeks < 4 -> "$weeks সপ্তাহ আগে"
            months < 12 -> "$months মাস আগে"
            else -> "$years বছর আগে"
        }
    }

    fun formatClock(secondsFloat: Float): String {
        val total = secondsFloat.coerceAtLeast(0f).toInt()
        val hrs = total / 3600
        val mins = (total % 3600) / 60
        val secs = total % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatDateTime(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "কখনোই না"
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(Date(timestampMillis))
    }

    fun sanitizeSeconds(value: Double): Float {
        if (value.isNaN() || value.isInfinite() || value < 0.0) return 0f
        return floor(value).toFloat()
    }
}
