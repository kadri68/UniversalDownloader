package com.kadri.universaldownloader.engine

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

object StorageHelper {

    private const val FOLDER_NAME = "UniversalDownloader"

    fun getMimeType(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (extension.isEmpty()) return "*/*"
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        return when {
            mime != null -> mime
            extension == "m3u8" -> "application/vnd.apple.mpegurl"
            extension == "ts" -> "video/mp2t"
            extension == "mkv" -> "video/x-matroska"
            extension == "apk" -> "application/vnd.android.package-archive"
            else -> "*/*"
        }
    }

    fun sanitizeFileName(rawName: String, fallbackExtension: String = "bin"): String {
        var clean = rawName.substringBefore('?').substringBefore('#')
        clean = clean.replace("[\\\\/:*?\"<>|]".toRegex(), "_").trim()
        if (clean.isBlank()) {
            clean = "download_${System.currentTimeMillis()}.$fallbackExtension"
        }
        if (!clean.contains('.')) {
            clean = "$clean.$fallbackExtension"
        }
        return clean
    }

    fun saveFileToPublicDownloads(
        context: Context,
        sourceFile: File,
        targetFileName: String,
        mimeType: String
    ): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, sourceFile, targetFileName, mimeType)
        } else {
            saveViaLegacyStorage(context, sourceFile, targetFileName, mimeType)
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        sourceFile: File,
        targetFileName: String,
        mimeType: String
    ): String {
        val resolver: ContentResolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, targetFileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        }

        val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IllegalStateException("Failed to create MediaStore entry in Downloads")

        try {
            resolver.openOutputStream(uri)?.use { outputStream: OutputStream ->
                FileInputStream(sourceFile).use { inputStream: InputStream ->
                    inputStream.copyTo(outputStream, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Could not open output stream for URI: $uri")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }

            return uri.toString()
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun saveViaLegacyStorage(
        context: Context,
        sourceFile: File,
        targetFileName: String,
        mimeType: String
    ): String {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val appFolder = File(downloadsDir, FOLDER_NAME)
        if (!appFolder.exists()) {
            appFolder.mkdirs()
        }

        var destination = File(appFolder, targetFileName)
        if (destination.exists()) {
            val nameWithoutExt = targetFileName.substringBeforeLast('.')
            val ext = targetFileName.substringAfterLast('.', "")
            val dotExt = if (ext.isNotEmpty()) ".$ext" else ""
            destination = File(appFolder, "${nameWithoutExt}_${System.currentTimeMillis()}$dotExt")
        }

        FileInputStream(sourceFile).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(destination.absolutePath),
            arrayOf(mimeType),
            null
        )

        return destination.absolutePath
    }

    fun openFile(context: Context, filePathOrUri: String, mimeType: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            val uri = getUriForFilePath(context, filePathOrUri)
            val effectiveMime = if (mimeType.isBlank() || mimeType == "*/*") {
                getMimeType(filePathOrUri)
            } else {
                mimeType
            }
            setDataAndType(uri, effectiveMime)
        }
        context.startActivity(Intent.createChooser(intent, "فتح الملف باستخدام").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }

    fun shareFile(context: Context, filePathOrUri: String, mimeType: String) {
        val uri = getUriForFilePath(context, filePathOrUri)
        val effectiveMime = if (mimeType.isBlank() || mimeType == "*/*") {
            getMimeType(filePathOrUri)
        } else {
            mimeType
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            type = effectiveMime
            putExtra(Intent.EXTRA_STREAM, uri)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الملف عبر").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        })
    }

    fun deletePhysicalFile(context: Context, filePathOrUri: String): Boolean {
        return try {
            if (filePathOrUri.startsWith("content://")) {
                val uri = Uri.parse(filePathOrUri)
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                val file = File(filePathOrUri)
                if (file.exists()) {
                    file.delete()
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun getUriForFilePath(context: Context, filePathOrUri: String): Uri {
        return if (filePathOrUri.startsWith("content://")) {
            Uri.parse(filePathOrUri)
        } else {
            val file = File(filePathOrUri)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }
}
