package com.example.camera.hardware

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import com.example.camera.model.CapturedPhotoSummary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CameraPhotoStorage(private val context: Context) {

    fun buildJpegOutputOptions(): Pair<ImageCapture.OutputFileOptions, String> {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "FRAMELOCK_$timestamp.jpg"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FrameLock")
            }
            val options = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()
            options to displayName
        } else {
            val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: context.filesDir
            val folder = File(picturesDir, "FrameLock").apply { mkdirs() }
            val file = File(folder, displayName)
            val options = ImageCapture.OutputFileOptions.Builder(file).build()
            options to displayName
        }
    }

    fun buildPhotoSummary(
        savedUri: Uri,
        fallbackName: String,
        appliedZoomRatio: Float,
        wasCompositionLocked: Boolean
    ): CapturedPhotoSummary {
        return CapturedPhotoSummary(
            uri = savedUri,
            displayName = fallbackName,
            appliedZoomRatio = appliedZoomRatio,
            wasCompositionLocked = wasCompositionLocked,
            timestampMillis = System.currentTimeMillis()
        )
    }

    fun createShareIntent(uri: Uri): Intent {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(share, null)
    }

    fun deletePhoto(uri: Uri): Boolean {
        return try {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() } ?: false
            } else {
                context.contentResolver.delete(uri, null, null) > 0
            }
        } catch (_: RecoverableSecurityException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
