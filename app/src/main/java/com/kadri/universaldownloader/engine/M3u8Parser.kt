package com.kadri.universaldownloader.engine

import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI

class M3u8Parser(private val client: OkHttpClient) {

    data class M3u8Playlist(
        val isMaster: Boolean,
        val mediaPlaylistUrl: String,
        val segments: List<String>,
        val targetDuration: Float
    )

    fun parse(initialUrl: String): M3u8Playlist {
        val content = fetchContent(initialUrl)
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        if (lines.none { it.startsWith("#EXTM3U") }) {
            throw IllegalArgumentException("الرابط لا يحتوي على قائمة تشغيل M3U8 صالحة")
        }

        // Check if master playlist
        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") }

        if (isMaster) {
            val mediaUrl = extractBestStreamUrl(lines, initialUrl)
            val mediaContent = fetchContent(mediaUrl)
            val mediaLines = mediaContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val (segments, targetDuration) = extractSegments(mediaLines, mediaUrl)
            return M3u8Playlist(
                isMaster = true,
                mediaPlaylistUrl = mediaUrl,
                segments = segments,
                targetDuration = targetDuration
            )
        } else {
            val (segments, targetDuration) = extractSegments(lines, initialUrl)
            return M3u8Playlist(
                isMaster = false,
                mediaPlaylistUrl = initialUrl,
                segments = segments,
                targetDuration = targetDuration
            )
        }
    }

    private fun extractBestStreamUrl(lines: List<String>, baseUrl: String): String {
        var highestBandwidth = -1L
        var selectedUri: String? = null

        for (i in lines.indices) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bandwidthMatch = Regex("BANDWIDTH=(\\d+)").find(line)
                val bandwidth = bandwidthMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L

                // Next non-comment line is the URI
                var j = i + 1
                while (j < lines.size && lines[j].startsWith("#")) {
                    j++
                }
                if (j < lines.size) {
                    val streamUri = lines[j]
                    if (bandwidth > highestBandwidth || selectedUri == null) {
                        highestBandwidth = bandwidth
                        selectedUri = streamUri
                    }
                }
            }
        }

        val resolved = selectedUri ?: throw IllegalStateException("لم يتم العثور على تدفق فيديو داخل قائمة Master")
        return resolveUrl(baseUrl, resolved)
    }

    private fun extractSegments(lines: List<String>, baseUrl: String): Pair<List<String>, Float> {
        val segments = mutableListOf<String>()
        var targetDuration = 10f

        for (i in lines.indices) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-TARGETDURATION:")) {
                targetDuration = line.substringAfter(":").toFloatOrNull() ?: 10f
            } else if (line.startsWith("#EXTINF:")) {
                var j = i + 1
                while (j < lines.size && lines[j].startsWith("#")) {
                    j++
                }
                if (j < lines.size) {
                    val segmentUri = lines[j]
                    segments.add(resolveUrl(baseUrl, segmentUri))
                }
            }
        }

        if (segments.isEmpty()) {
            throw IllegalStateException("قائمة M3U8 لا تحتوي على مقاطع صالحة للتحميل")
        }

        return Pair(segments, targetDuration)
    }

    private fun fetchContent(url: String): String {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("فشل جلب قائمة M3U8: كود ${response.code}")
            }
            return response.body?.string() ?: throw IllegalStateException("استجابة قائمة M3U8 فارغة")
        }
    }

    private fun resolveUrl(baseUrl: String, relativeOrAbsolute: String): String {
        return try {
            val base = URI(baseUrl)
            base.resolve(relativeOrAbsolute).toString()
        } catch (_: Exception) {
            if (relativeOrAbsolute.startsWith("http://") || relativeOrAbsolute.startsWith("https://")) {
                relativeOrAbsolute
            } else {
                val lastSlash = baseUrl.lastIndexOf('/')
                if (lastSlash != -1) {
                    baseUrl.substring(0, lastSlash + 1) + relativeOrAbsolute
                } else {
                    relativeOrAbsolute
                }
            }
        }
    }
}
