package com.kadri.universaldownloader.data.model

import java.util.UUID

data class SniffedMedia(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val mimeType: String,
    val contentLength: Long = 0L,
    val mediaType: MediaType = MediaType.fromMimeOrUrl(mimeType, url),
    val detectedAt: Long = System.currentTimeMillis()
)
