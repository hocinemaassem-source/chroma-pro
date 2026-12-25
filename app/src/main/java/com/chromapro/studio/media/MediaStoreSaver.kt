package com.chromapro.studio.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.chromapro.studio.model.ImageOutputFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedMediaResult(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String
)

// Backward-compatible alias for video export callers
typealias SavedVideoResult = SavedMediaResult

/**
 * Saves exported Videos (`Movies/HConverter`), Audio (`Music/HConverter`), and Images
 * (`Pictures/HConverter`) into MediaStore with unique timestamped names so originals are NEVER overwritten.
 */
class MediaStoreSaver(private val context: Context) {

    suspend fun saveExportedVideo(
        tempMp4File: File,
        presetSlug: String
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        validateTempFile(tempMp4File)
        val timestamp = timestampNow()
        val safeSlug = presetSlug.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        val fileName = "HCONVERTER_${safeSlug}_$timestamp.mp4"
        saveViaMediaStore(
            tempFile = tempMp4File,
            fileName = fileName,
            mimeType = "video/mp4",
            collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            relativeDirectory = "${Environment.DIRECTORY_MOVIES}/HConverter",
            legacyEnvDir = Environment.DIRECTORY_MOVIES
        )
    }

    suspend fun saveExportedAudio(
        tempM4aFile: File,
        sourceName: String = "audio"
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        validateTempFile(tempM4aFile)
        val timestamp = timestampNow()
        val cleanBase = sourceName.substringBeforeLast('.')
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .take(18)
            .ifEmpty { "audio" }
        val fileName = "HCONVERTER_${cleanBase}_$timestamp.m4a"
        saveViaMediaStore(
            tempFile = tempM4aFile,
            fileName = fileName,
            mimeType = "audio/mp4",
            collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            relativeDirectory = "${Environment.DIRECTORY_MUSIC}/HConverter",
            legacyEnvDir = Environment.DIRECTORY_MUSIC
        )
    }

    suspend fun saveExportedImage(
        tempImageFile: File,
        format: ImageOutputFormat,
        originalName: String = "photo"
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        validateTempFile(tempImageFile)
        val timestamp = timestampNow()
        val cleanBase = originalName.substringBeforeLast('.')
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .take(18)
            .ifEmpty { "photo" }
        val fileName = "HCONVERTER_${cleanBase}_$timestamp.${format.extension}"
        saveViaMediaStore(
            tempFile = tempImageFile,
            fileName = fileName,
            mimeType = format.mimeType,
            collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            relativeDirectory = "${Environment.DIRECTORY_PICTURES}/HConverter",
            legacyEnvDir = Environment.DIRECTORY_PICTURES
        )
    }

    private fun saveViaMediaStore(
        tempFile: File,
        fileName: String,
        mimeType: String,
        collectionUri: Uri,
        relativeDirectory: String,
        legacyEnvDir: String
    ): SavedMediaResult {
        val fileSize = tempFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDirectory)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(collectionUri, values)
                ?: throw IOException("Failed to create MediaStore entry in $relativeDirectory")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    tempFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IOException("Unable to open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)

                return SavedMediaResult(
                    uri = uri,
                    displayName = fileName,
                    sizeBytes = fileSize,
                    mimeType = mimeType
                )
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val baseDir = context.getExternalFilesDir(legacyEnvDir) ?: context.filesDir
            val outDir = File(baseDir, "HConverter").apply { mkdirs() }
            val destFile = File(outDir, fileName)
            tempFile.copyTo(destFile, overwrite = true)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null
            )

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )
            return SavedMediaResult(
                uri = contentUri,
                displayName = fileName,
                sizeBytes = fileSize,
                mimeType = mimeType
            )
        }
    }

    private fun validateTempFile(file: File) {
        if (!file.exists() || file.length() <= 0L) {
            throw IOException("Rendered output file is missing or empty")
        }
    }

    private fun timestampNow(): String = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
}
