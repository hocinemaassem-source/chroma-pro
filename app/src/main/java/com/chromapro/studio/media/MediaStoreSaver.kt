package com.chromapro.studio.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedVideoResult(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long
)

/**
 * Saves exported MP4 videos into MediaStore (Movies/ChromaPro) with a unique timestamped filename
 * so the user's original source video is NEVER overwritten.
 */
class MediaStoreSaver(private val context: Context) {

    suspend fun saveExportedVideo(
        tempMp4File: File,
        presetSlug: String
    ): SavedVideoResult = withContext(Dispatchers.IO) {
        if (!tempMp4File.exists() || tempMp4File.length() <= 0L) {
            throw IOException("Rendered video file is missing or empty")
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeSlug = presetSlug.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        val fileName = "CHROMA_PRO_${safeSlug}_$timestamp.mp4"
        val fileSize = tempMp4File.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/ChromaPro"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Failed to create MediaStore entry")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    tempMp4File.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IOException("Unable to open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)

                SavedVideoResult(uri = uri, displayName = fileName, sizeBytes = fileSize)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            // API 26–28: save to app-specific Movies/ChromaPro (no runtime permission required)
            // and index via MediaScanner so it stays accessible without ever touching originals
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: context.filesDir
            val chromaDir = File(baseDir, "ChromaPro").apply { mkdirs() }
            val destFile = File(chromaDir, fileName)
            tempMp4File.copyTo(destFile, overwrite = true)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf("video/mp4"),
                null
            )

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )
            SavedVideoResult(uri = contentUri, displayName = fileName, sizeBytes = fileSize)
        }
    }
}
