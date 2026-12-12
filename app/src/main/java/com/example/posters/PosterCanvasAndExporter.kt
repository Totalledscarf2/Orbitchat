package com.example.posters

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.atelier.OrbitFontChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class PosterExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val availableNow: Boolean
) {
    PNG("PNG (Sin pérdida)", "png", "image/png", true),
    JPG("JPG (Optimizado)", "jpg", "image/jpeg", true),
    PDF("PDF (Vectorial futuro)", "pdf", "application/pdf", false),
    SVG("SVG (Capas futuras)", "svg", "image/svg+xml", false)
}

enum class PosterExportResolution(val label: String, val scaleMultiplier: Float) {
    STD_1K("Estándar 1K", 0.78f),
    HIGH_2K("Alta 2K", 1.15f),
    PRINT_4K("Impresión 4K", 1.75f)
}

/**
 * Abstraction designed so future PDF (PdfDocument) and SVG exporters plug into the exact
 * same PosterRevision + PosterCompositionSpec without changing studio projects.
 */
interface PosterDocumentExporter {
    val format: PosterExportFormat
    suspend fun exportBytes(
        context: Context,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        resolution: PosterExportResolution,
        jpegQuality: Int
    ): ByteArray
}

object PosterRasterExporter : PosterDocumentExporter {
    override val format: PosterExportFormat = PosterExportFormat.PNG

    override suspend fun exportBytes(
        context: Context,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        resolution: PosterExportResolution,
        jpegQuality: Int
    ): ByteArray = exportBytesForFormat(
        context = context,
        revision = revision,
        baseBitmap = baseBitmap,
        format = PosterExportFormat.PNG,
        resolution = resolution,
        jpegQuality = jpegQuality
    )

    suspend fun exportBytesForFormat(
        context: Context,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        format: PosterExportFormat,
        resolution: PosterExportResolution,
        jpegQuality: Int
    ): ByteArray = withContext(Dispatchers.Default) {
        val (w, h) = revision.brief.format.resolveExportDimensions(
            customW = revision.brief.customWidthRatio,
            customH = revision.brief.customHeightRatio,
            resolutionScale = resolution.scaleMultiplier
        )
        val composed = composeRevisionBitmap(
            context = context,
            revision = revision,
            baseBitmap = baseBitmap,
            targetWidth = w,
            targetHeight = h
        )
        try {
            val out = ByteArrayOutputStream()
            val compressFormat = if (format == PosterExportFormat.JPG) {
                Bitmap.CompressFormat.JPEG
            } else {
                Bitmap.CompressFormat.PNG
            }
            composed.compress(compressFormat, jpegQuality.coerceIn(60, 100), out)
            out.toByteArray()
        } finally {
            composed.recycle()
        }
    }

    fun composeRevisionBitmap(
        context: Context,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap {
        val outBmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val filter = revision.backgroundFilter

        // 1. Background fallback gradient from palette
        val palette = revision.artDirection.suggestedPaletteHex
            .ifEmpty { revision.brief.customPaletteHex }
        val bgTop = parseAndroidColor(palette.getOrNull(0), android.graphics.Color.rgb(18, 22, 34))
        val bgBot = parseAndroidColor(palette.getOrNull(1), android.graphics.Color.rgb(34, 48, 76))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f,
                targetWidth.toFloat(), targetHeight.toFloat(),
                bgTop, bgBot, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), bgPaint)

        // 2. Draw AI artwork cropped cleanly with color matrix filters
        if (baseBitmap != null) {
            val matrix = ColorMatrix().apply {
                setSaturation(filter.saturation)
                val c = filter.contrast
                val t = ((1f - c) * 128f) + (filter.brightness * 255f)
                val contrastMatrix = ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                postConcat(contrastMatrix)
            }
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(matrix)
            }
            val srcRect = centerCropSrcRect(
                srcW = baseBitmap.width,
                srcH = baseBitmap.height,
                dstW = targetWidth,
                dstH = targetHeight
            )
            val dstRect = RectF(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat())
            canvas.drawBitmap(baseBitmap, srcRect, dstRect, bmpPaint)
        }

        // 3. Atmospheric tint overlay
        if (filter.tintHex.isNotBlank() && filter.tintStrength > 0.01f) {
            val tintColor = parseAndroidColor(filter.tintHex, android.graphics.Color.BLACK)
            val tintPaint = Paint().apply {
                color = tintColor
                alpha = (filter.tintStrength * 255f).roundToInt().coerceIn(0, 210)
            }
            canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), tintPaint)
        }

        // 4. Vignette
        if (filter.vignetteStrength > 0.01f) {
            val vAlpha = (filter.vignetteStrength * 220f).roundToInt().coerceIn(0, 220)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    targetWidth / 2f,
                    targetHeight / 2f,
                    max(targetWidth, targetHeight) * 0.72f,
                    intArrayOf(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.argb(vAlpha, 4, 6, 12)
                    ),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), vigPaint)
        }

        // 5. Subtle analog grain
        if (filter.grainStrength > 0.01f) {
            val rng = Random(revision.id.hashCode())
            val grainPaint = Paint()
            val step = max(6, targetWidth / 150)
            val maxAlpha = (filter.grainStrength * 52f).roundToInt().coerceIn(4, 48)
            var y = 0
            while (y < targetHeight) {
                var x = 0
                while (x < targetWidth) {
                    val bright = rng.nextBoolean()
                    grainPaint.color = if (bright) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                    grainPaint.alpha = rng.nextInt(1, maxAlpha + 1)
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + step / 2f), (y + step / 2f), grainPaint)
                    x += step
                }
                y += step
            }
        }

        // 6. Optional Hybrid Typography & Frame Layers
        if (revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY) {
            val refScale = targetWidth / 400f
            if (filter.overlayDensity >= 0.45f) {
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f * refScale
                    color = android.graphics.Color.argb((filter.overlayDensity * 140f).roundToInt(), 255, 255, 255)
                }
                val inset = 16f * refScale
                canvas.drawRect(inset, inset, targetWidth - inset, targetHeight - inset, framePaint)
            }

            revision.overlayLayers.filter { it.visible && it.text.isNotBlank() }.forEach { layer ->
                drawOverlayLayerOnCanvas(
                    context = context,
                    canvas = canvas,
                    layer = layer,
                    targetWidth = targetWidth,
                    targetHeight = targetHeight,
                    refScale = refScale
                )
            }
        }

        return outBmp
    }

    private fun drawOverlayLayerOnCanvas(
        context: Context,
        canvas: Canvas,
        layer: PosterOverlayLayer,
        targetWidth: Int,
        targetHeight: Int,
        refScale: Float
    ) {
        if (layer.role == PosterOverlayRole.FRAME_BORDER || layer.role == PosterOverlayRole.DIVIDER_LINE) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parseAndroidColor(layer.colorHex, android.graphics.Color.WHITE)
                alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
                strokeWidth = 3f * refScale
                style = Paint.Style.STROKE
            }
            val x = layer.xFraction * targetWidth
            val y = layer.yFraction * targetHeight
            val w = layer.widthFraction * targetWidth
            if (layer.role == PosterOverlayRole.DIVIDER_LINE) {
                canvas.drawLine(x, y, x + w, y, strokePaint)
            } else {
                canvas.drawRect(x, y, x + w, y + (targetHeight * 0.18f), strokePaint)
            }
            return
        }

        val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text
        val typeface = resolveAndroidTypeface(context, layer.fontChoice, layer.bold)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = layer.fontSizeSpBase * refScale
            color = parseAndroidColor(layer.colorHex, android.graphics.Color.WHITE)
            alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
            letterSpacing = layer.letterSpacingSp / 16f
            if (layer.shadowStrength > 0.02f) {
                setShadowLayer(
                    8f * refScale * layer.shadowStrength,
                    0f,
                    3f * refScale,
                    android.graphics.Color.argb((layer.shadowStrength * 200f).roundToInt(), 0, 0, 0)
                )
            }
        }

        val maxW = (layer.widthFraction * targetWidth).roundToInt().coerceAtLeast(60)
        val layoutAlign = when (layer.alignment) {
            PosterTextAlignment.START -> Layout.Alignment.ALIGN_NORMAL
            PosterTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            PosterTextAlignment.END -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val staticLayout = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, textPaint, maxW)
            .setAlignment(layoutAlign)
            .setLineSpacing(0f, 1.05f)
            .build()

        val x = layer.xFraction * targetWidth
        val y = layer.yFraction * targetHeight

        canvas.save()
        canvas.translate(x, y)
        if (layer.rotationDeg != 0f) {
            canvas.rotate(layer.rotationDeg, maxW / 2f, staticLayout.height / 2f)
        }
        if (layer.pillBackgroundHex.isNotBlank()) {
            val padH = 12f * refScale
            val padV = 7f * refScale
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parseAndroidColor(layer.pillBackgroundHex, android.graphics.Color.BLACK)
                alpha = (layer.opacity * 235f).roundToInt().coerceIn(0, 255)
            }
            val pillRect = RectF(-padH, -padV, maxW + padH, staticLayout.height + padV)
            canvas.drawRoundRect(pillRect, 10f * refScale, 10f * refScale, pillPaint)
        }
        staticLayout.draw(canvas)
        canvas.restore()
    }

    private fun centerCropSrcRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
        val srcRatio = srcW.toFloat() / srcH.coerceAtLeast(1)
        val dstRatio = dstW.toFloat() / dstH.coerceAtLeast(1)
        return if (srcRatio > dstRatio) {
            val croppedW = (srcH * dstRatio).roundToInt().coerceIn(1, srcW)
            val left = ((srcW - croppedW) / 2).coerceAtLeast(0)
            Rect(left, 0, left + croppedW, srcH)
        } else {
            val croppedH = (srcW / dstRatio).roundToInt().coerceIn(1, srcH)
            val top = ((srcH - croppedH) / 2).coerceAtLeast(0)
            Rect(0, top, srcW, top + croppedH)
        }
    }

    private fun resolveAndroidTypeface(context: Context, choice: OrbitFontChoice, bold: Boolean): Typeface {
        val resId = when (choice) {
            OrbitFontChoice.SPACE_GROTESK -> R.font.space_grotesk
            OrbitFontChoice.PLUS_JAKARTA_SANS -> R.font.plus_jakarta_sans
            OrbitFontChoice.JETBRAINS_MONO -> R.font.jetbrains_mono
            OrbitFontChoice.PLAYFAIR_DISPLAY -> R.font.playfair_display
            OrbitFontChoice.SYNE -> R.font.syne
            OrbitFontChoice.OUTFIT -> R.font.outfit
            OrbitFontChoice.FREDOKA -> R.font.fredoka
            OrbitFontChoice.COURIER_PRIME -> R.font.courier_prime
            OrbitFontChoice.SILKSCREEN -> R.font.silkscreen
            OrbitFontChoice.RIGHTEOUS -> R.font.righteous
            OrbitFontChoice.CHAKRA_PETCH -> R.font.chakra_petch
            OrbitFontChoice.DM_SERIF_DISPLAY -> R.font.dm_serif_display
            OrbitFontChoice.BUNGEE -> R.font.bungee
            OrbitFontChoice.ORBITRON -> R.font.orbitron
        }
        val base = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    fun parseAndroidColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return runCatching { android.graphics.Color.parseColor(hex.trim()) }.getOrDefault(fallback)
    }
}

object PosterExportManager {

    suspend fun saveRevisionBitmapToLocalFile(
        context: Context,
        projectId: String,
        revisionId: String,
        bitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "posters").apply { mkdirs() }
        val cleanPid = projectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val cleanRid = revisionId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val fileName = "${cleanPid}_${cleanRid}.png"
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        fileName
    }

    suspend fun loadRevisionBitmap(context: Context, fileName: String): Bitmap? = withContext(Dispatchers.IO) {
        if (fileName.isBlank()) return@withContext null
        val file = File(File(context.filesDir, "posters"), fileName)
        if (!file.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    suspend fun exportToGallery(
        context: Context,
        project: PosterProject,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        format: PosterExportFormat,
        resolution: PosterExportResolution,
        jpegQuality: Int = 94
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(format.availableNow) {
                "${format.label} estará disponible en una próxima versión; usa PNG o JPG."
            }
            val bytes = PosterRasterExporter.exportBytesForFormat(
                context = context,
                revision = revision,
                baseBitmap = baseBitmap,
                format = format,
                resolution = resolution,
                jpegQuality = jpegQuality
            )
            val (w, h) = revision.brief.format.resolveExportDimensions(
                revision.brief.customWidthRatio,
                revision.brief.customHeightRatio,
                resolution.scaleMultiplier
            )
            val cleanTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "orbit_poster" }
            val fileName = "${cleanTitle}_v${revision.versionNumber}_${System.currentTimeMillis() % 100000}.${format.extension}"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ORBIT Posters")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("No se pudo crear archivo en Galería.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("No se pudo escribir el póster.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Exportado en Galería: Pictures/ORBIT Posters/$fileName (${w}×${h}px)"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "ORBIT Posters").apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { out -> out.write(bytes) }
                "Exportado en ${file.absolutePath} (${w}×${h}px)"
            }
        }
    }

    suspend fun sharePoster(
        context: Context,
        project: PosterProject,
        revision: PosterRevision,
        baseBitmap: Bitmap?,
        format: PosterExportFormat,
        resolution: PosterExportResolution,
        jpegQuality: Int = 94
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(format.availableNow) {
                "${format.label} estará disponible próximamente; exporta en PNG o JPG."
            }
            val bytes = PosterRasterExporter.exportBytesForFormat(
                context = context,
                revision = revision,
                baseBitmap = baseBitmap,
                format = format,
                resolution = resolution,
                jpegQuality = jpegQuality
            )
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cleanTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "orbit_poster" }
            val file = File(exportDir, "${cleanTitle}_v${revision.versionNumber}.${format.extension}")
            FileOutputStream(file).use { out -> out.write(bytes) }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "ORBIT Poster · ${project.title}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Compartir póster (${format.extension.uppercase()})")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }
}
