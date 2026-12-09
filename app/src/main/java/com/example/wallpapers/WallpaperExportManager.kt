package com.example.wallpapers

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WallpaperExportManager {

    /**
     * Renders and persists a crisp PNG inside app-internal filesDir/wallpapers/
     * so ORBIT Home & Global Dynamic Background can display it immediately via Coil.
     */
    suspend fun saveInternalWallpaperPng(
        context: Context,
        design: WallpaperDesignSchema
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
            val safeName = design.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
            val file = File(dir, "${safeName}_${System.currentTimeMillis() % 100000}.png")
            val bmp = renderWallpaperToBitmap(design)
            try {
                FileOutputStream(file).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } finally {
                bmp.recycle()
            }
            Uri.fromFile(file)
        }
    }

    /**
     * Exports high-resolution PNG or JPEG into device Gallery via Scoped MediaStore (API 29+)
     * with zero storage permissions, or falls back to app external Pictures directory on API < 29.
     */
    suspend fun exportToGallery(
        context: Context,
        design: WallpaperDesignSchema,
        asJpeg: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderWallpaperToBitmap(design)
            val mime = if (asJpeg) "image/jpeg" else "image/png"
            val ext = if (asJpeg) "jpg" else "png"
            val format = if (asJpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
            val cleanTitle = design.title.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "orbit_wallpaper" }
            val fileName = "${cleanTitle}_${System.currentTimeMillis() % 100000}.$ext"

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ORBIT Wallpapers")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("No se pudo crear archivo en MediaStore.")
                    resolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(format, 96, out)
                    } ?: throw IllegalStateException("No se pudo escribir la imagen.")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Guardado en Galería: Pictures/ORBIT Wallpapers/$fileName (${design.aspectPreset.exportWidth}×${design.aspectPreset.exportHeight})"
                } else {
                    val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "ORBIT Wallpapers").apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        bmp.compress(format, 96, out)
                    }
                    "Exportado en ${file.absolutePath}"
                }
            } finally {
                bmp.recycle()
            }
        }
    }

    /**
     * Creates a shareable PNG or SVG file via FileProvider and opens Android's system share sheet.
     */
    suspend fun shareWallpaperFile(
        context: Context,
        design: WallpaperDesignSchema,
        asSvg: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cleanTitle = design.title.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "orbit_wallpaper" }
            val file = if (asSvg) {
                File(exportDir, "${cleanTitle}.svg").apply {
                    writeText(toSvgString(design))
                }
            } else {
                val bmp = renderWallpaperToBitmap(design)
                try {
                    File(exportDir, "${cleanTitle}.png").also { pngFile ->
                        FileOutputStream(pngFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    }
                } finally {
                    bmp.recycle()
                }
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mime = if (asSvg) "image/svg+xml" else "image/png"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "ORBIT Wallpaper · ${design.title}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, if (asSvg) "Exportar SVG" else "Exportar PNG")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }
}
