package com.kadri.universaldownloader.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer

object TsMediaMuxer {

    private const val TAG = "TsMediaMuxer"

    /**
     * Concatenates multiple .ts segment files into a single combined .ts file.
     * MPEG Transport Stream packets are self-contained (188 bytes) and can be sequentially concatenated.
     */
    fun concatenateSegments(segmentFiles: List<File>, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            val buffer = ByteArray(64 * 1024)
            for (segment in segmentFiles) {
                if (!segment.exists() || segment.length() == 0L) continue
                FileInputStream(segment).use { fis ->
                    var bytesRead: Int
                    while (fis.read(buffer).also { bytesRead = it } != -1) {
                        fos.write(buffer, 0, bytesRead)
                    }
                }
            }
        }
    }

    /**
     * Remuxes the combined MPEG-TS file into a standard MP4 container using
     * Android's native MediaExtractor and MediaMuxer without re-encoding.
     */
    fun remuxTsToMp4(tsFile: File, mp4OutputFile: File): Boolean {
        if (!tsFile.exists() || tsFile.length() == 0L) {
            Log.e(TAG, "Source TS file is empty or does not exist")
            return false
        }

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            extractor.setDataSource(tsFile.absolutePath)
            val trackCount = extractor.trackCount
            if (trackCount == 0) {
                Log.w(TAG, "No tracks found in TS file via MediaExtractor, fallback to TS direct copy")
                return false
            }

            mp4OutputFile.parentFile?.mkdirs()
            muxer = MediaMuxer(mp4OutputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackMap = HashMap<Int, Int>()
            var maxBufferSize = 1024 * 1024 // 1 MB default

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""

                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val muxerTrackIndex = muxer.addTrack(format)
                    trackMap[i] = muxerTrackIndex

                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val inputSize = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (inputSize > maxBufferSize) {
                            maxBufferSize = inputSize
                        }
                    }
                }
            }

            if (trackMap.isEmpty()) {
                Log.w(TAG, "No video or audio tracks could be added to MediaMuxer")
                return false
            }

            muxer.start()

            val buffer = ByteBuffer.allocateDirect(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            val trackLastPts = HashMap<Int, Long>()
            val trackPtsOffset = HashMap<Int, Long>()

            while (true) {
                val trackIndex = extractor.sampleTrackIndex
                if (trackIndex < 0) {
                    break // End of stream
                }

                val muxerTrackIndex = trackMap[trackIndex]
                if (muxerTrackIndex == null) {
                    extractor.advance()
                    continue
                }

                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) {
                    break
                }

                val rawTimeUs = extractor.sampleTime
                val offset = trackPtsOffset[muxerTrackIndex] ?: 0L
                val lastPts = trackLastPts[muxerTrackIndex] ?: -1L
                var adjustedPts = rawTimeUs + offset

                if (lastPts >= 0 && adjustedPts <= lastPts) {
                    // Prevent non-monotonic timestamps across concatenated segments
                    val delta = (lastPts - adjustedPts) + 1000L // Ensure at least 1ms progression
                    trackPtsOffset[muxerTrackIndex] = offset + delta
                    adjustedPts = rawTimeUs + offset + delta
                }

                trackLastPts[muxerTrackIndex] = adjustedPts

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = adjustedPts
                bufferInfo.flags = extractor.sampleFlags

                muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            Log.d(TAG, "Successfully remuxed TS to MP4: ${mp4OutputFile.absolutePath}")
            return true

        } catch (e: Exception) {
            Log.e(TAG, "Failed to remux TS to MP4 with native MediaMuxer: ${e.message}", e)
            mp4OutputFile.delete()
            return false
        } finally {
            try {
                muxer?.release()
            } catch (_: Exception) {}
            try {
                extractor.release()
            } catch (_: Exception) {}
        }
    }
}
