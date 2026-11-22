package com.kadri.universaldownloader.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NumberFormatters {

    /**
     * Formats speed strictly using standard Latin digits (0-9).
     * Example: "1.25 MB/s", "450 KB/s", "0 B/s"
     */
    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0

        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB/s", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB/s", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB/s", kb)
            else -> String.format(Locale.US, "%d B/s", bytesPerSec)
        }
    }

    /**
     * Formats file size strictly using standard Latin digits (0-9).
     * Example: "15.40 MB", "1.20 GB", "350 KB"
     */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0

        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> String.format(Locale.US, "%d B", bytes)
        }
    }

    /**
     * Formats percentage strictly with standard Latin digits (0-9).
     */
    fun formatPercentage(percentage: Int): String {
        return String.format(Locale.US, "%d%%", percentage.coerceIn(0, 100))
    }

    /**
     * Formats Estimated Time Remaining (ETA) in HH:MM:SS format using Latin digits.
     */
    fun formatEta(downloaded: Long, total: Long, speed: Long): String {
        if (total <= 0L || speed <= 0L || downloaded >= total) return "--:--"
        val remainingBytes = total - downloaded
        val remainingSeconds = remainingBytes / speed

        val hours = remainingSeconds / 3600
        val minutes = (remainingSeconds % 3600) / 60
        val seconds = remainingSeconds % 60

        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Formats date with Latin digits.
     */
    fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        return sdf.format(Date(timestamp))
    }
}
