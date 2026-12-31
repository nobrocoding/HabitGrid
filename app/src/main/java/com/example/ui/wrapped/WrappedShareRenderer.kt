package com.example.ui.wrapped

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WrappedShareRenderer {

    private const val EXPORT_WIDTH = 1080
    private const val EXPORT_HEIGHT = 1920
    private const val WRAPPED_CACHE_DIR = "wrapped"

    /**
     * Captures a Compose [GraphicsLayer] into a crisp 1080×1920 9:16 PNG, stores it under
     * `cacheDir/wrapped/` (served via FileProvider with zero storage permissions), and opens
     * the native Android Share Sheet.
     */
    suspend fun captureAndShare(
        context: Context,
        layer: GraphicsLayer,
        fileBaseName: String,
        chooserTitle: String = "Share HabitGrid Card",
        shareText: String = "My habit journey on HabitGrid"
    ): Result<Unit> = runCatching {
        val rawBitmap = layer.toImageBitmap().asAndroidBitmap()
        val exportBitmap = withContext(Dispatchers.Default) {
            scaleToStoryResolution(rawBitmap)
        }
        val shareFile = withContext(Dispatchers.IO) {
            writePngToCache(context, exportBitmap, fileBaseName)
        }
        if (exportBitmap !== rawBitmap) {
            exportBitmap.recycle()
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun scaleToStoryResolution(source: Bitmap): Bitmap {
        val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        if (safeSource.width == EXPORT_WIDTH && safeSource.height == EXPORT_HEIGHT) {
            return safeSource
        }
        val scale = maxOf(
            EXPORT_WIDTH.toFloat() / safeSource.width.coerceAtLeast(1),
            EXPORT_HEIGHT.toFloat() / safeSource.height.coerceAtLeast(1)
        )
        val scaledW = (safeSource.width * scale).toInt().coerceAtLeast(1)
        val scaledH = (safeSource.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(safeSource, scaledW, scaledH, true)
        if (scaledW == EXPORT_WIDTH && scaledH == EXPORT_HEIGHT) {
            if (safeSource !== source) safeSource.recycle()
            return scaled
        }
        val cropX = ((scaledW - EXPORT_WIDTH) / 2).coerceAtLeast(0)
        val cropY = ((scaledH - EXPORT_HEIGHT) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(
            scaled,
            cropX,
            cropY,
            EXPORT_WIDTH.coerceAtMost(scaledW - cropX),
            EXPORT_HEIGHT.coerceAtMost(scaledH - cropY)
        )
        if (cropped !== scaled) scaled.recycle()
        if (safeSource !== source) safeSource.recycle()
        return cropped
    }

    private fun writePngToCache(context: Context, bitmap: Bitmap, fileBaseName: String): File {
        val dir = File(context.cacheDir, WRAPPED_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
        // Keep cache tidy by removing exports older than 24h.
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
        val sanitized = fileBaseName
            .lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .ifBlank { "habitgrid_wrapped" }
        val outputFile = File(dir, "${sanitized}_${System.currentTimeMillis()}.png")
        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        return outputFile
    }
}
