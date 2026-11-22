package com.kadri.universaldownloader.data.model

import java.util.Locale

enum class MediaType {
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    APK,
    OTHER;

    companion object {
        fun fromMimeOrUrl(mimeType: String?, url: String?): MediaType {
            val mime = mimeType?.lowercase(Locale.ROOT) ?: ""
            val cleanUrl = (url ?: "").substringBefore("?").lowercase(Locale.ROOT)

            return when {
                mime.startsWith("video/") ||
                        cleanUrl.endsWith(".mp4") || cleanUrl.endsWith(".mkv") ||
                        cleanUrl.endsWith(".webm") || cleanUrl.endsWith(".avi") ||
                        cleanUrl.endsWith(".mov") || cleanUrl.endsWith(".flv") ||
                        cleanUrl.endsWith(".m3u8") || cleanUrl.endsWith(".ts") -> VIDEO

                mime.startsWith("audio/") ||
                        cleanUrl.endsWith(".mp3") || cleanUrl.endsWith(".m4a") ||
                        cleanUrl.endsWith(".wav") || cleanUrl.endsWith(".aac") ||
                        cleanUrl.endsWith(".ogg") || cleanUrl.endsWith(".flac") -> AUDIO

                mime == "application/pdf" || cleanUrl.endsWith(".pdf") ||
                        cleanUrl.endsWith(".doc") || cleanUrl.endsWith(".docx") ||
                        cleanUrl.endsWith(".xls") || cleanUrl.endsWith(".xlsx") ||
                        cleanUrl.endsWith(".ppt") || cleanUrl.endsWith(".pptx") ||
                        cleanUrl.endsWith(".txt") -> DOCUMENT

                cleanUrl.endsWith(".apk") || mime == "application/vnd.android.package-archive" -> APK

                cleanUrl.endsWith(".zip") || cleanUrl.endsWith(".rar") ||
                        cleanUrl.endsWith(".7z") || cleanUrl.endsWith(".tar") ||
                        cleanUrl.endsWith(".gz") || cleanUrl.endsWith(".iso") ||
                        mime.contains("zip") || mime.contains("compressed") -> ARCHIVE

                else -> OTHER
            }
        }
    }
}
