package com.example.wallpapers

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.atelier.parseHexColor
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun WallpaperLiveCanvas(
    design: WallpaperDesignSchema,
    selectedElementId: String? = null,
    onSelectElement: ((String?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tapModifier = if (onSelectElement != null) {
        modifier.pointerInput(design.elements, design.densityScale) {
            detectTapGestures { tapOffset ->
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                val nx = tapOffset.x / w
                val ny = tapOffset.y / h
                val hit = design.elements.lastOrNull { el ->
                    el.visible &&
                        abs(nx - el.x) <= (el.width * design.densityScale * 0.55f).coerceAtLeast(0.08f) &&
                        abs(ny - el.y) <= (el.height * design.densityScale * 0.55f).coerceAtLeast(0.08f)
                }
                onSelectElement(hit?.id)
            }
        }
    } else modifier

    Canvas(modifier = tapModifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // 1. Base Background Gradient
        drawBackgroundCompose(design.background, w, h)

        // 2. Ambient Lighting Halo
        val bg = design.background
        if (bg.lightingIntensity > 0.01f) {
            val lightColor = parseHexColor(bg.lightingHex, Color.Cyan)
            val lx = bg.lightingX * w
            val ly = bg.lightingY * h
            val lr = maxOf(w, h) * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(lightColor.copy(alpha = (bg.lightingIntensity * 0.65f).coerceIn(0f, 0.85f)), Color.Transparent),
                    center = Offset(lx, ly),
                    radius = lr
                ),
                radius = lr,
                center = Offset(lx, ly)
            )
        }

        // 3. Generative Elements (with symmetry replication)
        val symmetryTransforms = buildSymmetryTransforms(design.symmetry)
        design.elements.filter { it.visible }.forEach { el ->
            symmetryTransforms.forEach { sym ->
                drawElementCompose(el, sym, design.densityScale, w, h)
            }
        }

        // 4. Procedural Texture Overlay & Atmospheric Shader
        drawTextureCompose(bg.texture, bg.textureIntensity, w, h)
        drawShaderEffectCompose(bg.shaderEffect, bg.shaderIntensity, bg.lightingHex, w, h)

        // 5. Optional Interactive Selection Box
        if (selectedElementId != null) {
            design.elements.firstOrNull { it.id == selectedElementId && it.visible }?.let { sel ->
                val cx = sel.x * w
                val cy = sel.y * h
                val ew = (sel.width * design.densityScale * w).coerceAtLeast(24f)
                val eh = (sel.height * design.densityScale * h).coerceAtLeast(24f)
                rotate(sel.rotationDeg, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = Offset(cx - ew / 2f, cy - eh / 2f),
                        size = Size(ew, eh),
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )
                    drawCircle(color = Color.Cyan, radius = 7f, center = Offset(cx, cy))
                }
            }
        }
    }
}

private data class SymmetryTransform(
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val extraRotationDeg: Float = 0f,
    val radialOffsetAngleRad: Float? = null
)

private fun buildSymmetryTransforms(mode: WallpaperSymmetryMode): List<SymmetryTransform> = when (mode) {
    WallpaperSymmetryMode.NONE -> listOf(SymmetryTransform())
    WallpaperSymmetryMode.HORIZONTAL -> listOf(SymmetryTransform(), SymmetryTransform(flipX = true))
    WallpaperSymmetryMode.VERTICAL -> listOf(SymmetryTransform(), SymmetryTransform(flipY = true))
    WallpaperSymmetryMode.QUAD -> listOf(
        SymmetryTransform(false, false),
        SymmetryTransform(true, false),
        SymmetryTransform(false, true),
        SymmetryTransform(true, true)
    )
    WallpaperSymmetryMode.RADIAL_6 -> (0 until 6).map { i ->
        SymmetryTransform(
            extraRotationDeg = i * 60f,
            radialOffsetAngleRad = (i * 60.0 * PI / 180.0).toFloat()
        )
    }
}

private fun resolveSymmetricCenter(
    el: WallpaperElement,
    sym: SymmetryTransform,
    w: Float,
    h: Float
): Pair<Float, Float> {
    if (sym.radialOffsetAngleRad != null) {
        val dx = el.x - 0.5f
        val dy = el.y - 0.5f
        val cosA = cos(sym.radialOffsetAngleRad)
        val sinA = sin(sym.radialOffsetAngleRad)
        val rx = 0.5f + dx * cosA - dy * sinA
        val ry = 0.5f + dx * sinA + dy * cosA
        return (rx * w) to (ry * h)
    }
    val nx = if (sym.flipX) 1f - el.x else el.x
    val ny = if (sym.flipY) 1f - el.y else el.y
    return (nx * w) to (ny * h)
}

private fun DrawScope.drawBackgroundCompose(bg: WallpaperBackgroundSpec, w: Float, h: Float) {
    val cols = bg.colorsHex.map { parseHexColor(it, Color(0xFF080E24)) }.let { list ->
        if (list.size >= 2) list else listOf(Color(0xFF080E24), Color(0xFF0F214D))
    }
    val intensity = bg.gradientIntensity.coerceIn(0f, 1f)
    val adjusted = cols.mapIndexed { idx, col ->
        if (idx == 0) col else Color(
            red = cols.first().red + (col.red - cols.first().red) * intensity,
            green = cols.first().green + (col.green - cols.first().green) * intensity,
            blue = cols.first().blue + (col.blue - cols.first().blue) * intensity,
            alpha = 1f
        )
    }
    val brush = when (bg.gradientType) {
        WallpaperGradientType.LINEAR -> {
            val rad = Math.toRadians(bg.angleDeg.toDouble())
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            val r = (w + h) * 0.45f
            Brush.linearGradient(
                colors = adjusted,
                start = Offset(w / 2f - dx * r, h / 2f - dy * r),
                end = Offset(w / 2f + dx * r, h / 2f + dy * r)
            )
        }
        WallpaperGradientType.RADIAL -> Brush.radialGradient(
            colors = adjusted,
            center = Offset(w * bg.lightingX, h * bg.lightingY),
            radius = maxOf(w, h) * 0.9f
        )
        WallpaperGradientType.SWEEP -> Brush.sweepGradient(
            colors = adjusted + adjusted.first(),
            center = Offset(w * 0.5f, h * 0.5f)
        )
    }
    drawRect(brush = brush)
}

private fun DrawScope.drawElementCompose(
    el: WallpaperElement,
    sym: SymmetryTransform,
    densityScale: Float,
    w: Float,
    h: Float
) {
    val (cx, cy) = resolveSymmetricCenter(el, sym, w, h)
    val ew = el.width * densityScale * w
    val eh = el.height * densityScale * h
    val minDim = min(w, h)
    val fillA = parseHexColor(el.fillHex, Color.Cyan).copy(alpha = el.alpha)
    val fillB = parseHexColor(el.fillEndHex, fillA).copy(alpha = el.alpha)
    val strokeCol = parseHexColor(el.strokeHex, Color.White).copy(alpha = (el.alpha + 0.1f).coerceAtMost(1f))
    val strokePx = el.strokeWidthFraction * minDim
    val rot = el.rotationDeg + sym.extraRotationDeg + (if (sym.flipX xor sym.flipY) -2f * el.rotationDeg else 0f)

    val fillBrush = if (el.useGradientFill) {
        Brush.linearGradient(
            colors = listOf(fillA, fillB),
            start = Offset(cx - ew / 2f, cy - eh / 2f),
            end = Offset(cx + ew / 2f, cy + eh / 2f)
        )
    } else null

    rotate(degrees = rot, pivot = Offset(cx, cy)) {
        if (el.glowRadiusFraction > 0.005f) {
            val glowR = (maxOf(ew, eh) * 0.65f) + el.glowRadiusFraction * minDim
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fillA.copy(alpha = (el.alpha * 0.42f).coerceIn(0f, 0.6f)), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = glowR.coerceAtLeast(1f)
                ),
                radius = glowR.coerceAtLeast(1f),
                center = Offset(cx, cy)
            )
        }

        when (el.type) {
            WallpaperElementType.CIRCLE -> {
                val r = min(ew, eh) / 2f
                if (fillBrush != null) drawCircle(brush = fillBrush, radius = r, center = Offset(cx, cy))
                else drawCircle(color = fillA, radius = r, center = Offset(cx, cy))
                if (strokePx > 0.5f) drawCircle(color = strokeCol, radius = r, center = Offset(cx, cy), style = Stroke(strokePx))
            }
            WallpaperElementType.ELLIPSE -> {
                val tl = Offset(cx - ew / 2f, cy - eh / 2f)
                if (fillBrush != null) drawOval(brush = fillBrush, topLeft = tl, size = Size(ew, eh))
                else drawOval(color = fillA, topLeft = tl, size = Size(ew, eh))
                if (strokePx > 0.5f) drawOval(color = strokeCol, topLeft = tl, size = Size(ew, eh), style = Stroke(strokePx))
            }
            WallpaperElementType.RECT, WallpaperElementType.ROUNDED_RECT -> {
                val tl = Offset(cx - ew / 2f, cy - eh / 2f)
                val cr = if (el.type == WallpaperElementType.RECT) 0f else min(ew, eh) * 0.45f * el.cornerRadius
                if (fillBrush != null) drawRoundRect(brush = fillBrush, topLeft = tl, size = Size(ew, eh), cornerRadius = CornerRadius(cr, cr))
                else drawRoundRect(color = fillA, topLeft = tl, size = Size(ew, eh), cornerRadius = CornerRadius(cr, cr))
                if (strokePx > 0.5f) drawRoundRect(color = strokeCol, topLeft = tl, size = Size(ew, eh), cornerRadius = CornerRadius(cr, cr), style = Stroke(strokePx))
            }
            WallpaperElementType.POLYGON -> {
                val path = buildPolygonPathCompose(cx, cy, ew / 2f, eh / 2f, el.pointsCount.coerceIn(3, 16))
                if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
                if (strokePx > 0.5f) drawPath(path, color = strokeCol, style = Stroke(strokePx))
            }
            WallpaperElementType.STAR -> {
                val path = buildStarPathCompose(cx, cy, min(ew, eh) / 2f, el.pointsCount.coerceIn(4, 14), el.curveTension)
                if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
                if (strokePx > 0.5f) drawPath(path, color = strokeCol, style = Stroke(strokePx))
            }
            WallpaperElementType.ARC_SWOOSH -> {
                val path = buildSwooshPathCompose(cx, cy, ew, eh, el.curveTension)
                if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
                if (strokePx > 0.5f) drawPath(path, color = strokeCol, style = Stroke(strokePx))
            }
            WallpaperElementType.WAVE_BAND -> {
                val path = buildWaveBandPathCompose(cx, cy, ew, eh, el.curveTension)
                if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
                if (strokePx > 0.5f) drawPath(path, color = strokeCol, style = Stroke(strokePx))
            }
            WallpaperElementType.CONCENTRIC_RINGS -> {
                val rings = el.pointsCount.coerceIn(2, 10)
                val maxR = min(ew, eh) / 2f
                val lineW = strokePx.coerceAtLeast(minDim * 0.003f)
                for (i in 1..rings) {
                    val frac = i / rings.toFloat()
                    drawCircle(
                        color = if (i % 2 == 0 && el.useGradientFill) fillB else fillA,
                        radius = maxR * frac,
                        center = Offset(cx, cy),
                        style = Stroke(width = lineW)
                    )
                }
            }
            WallpaperElementType.GRID_LINES -> {
                val divs = el.pointsCount.coerceIn(3, 18)
                val left = cx - ew / 2f
                val top = cy - eh / 2f
                val lineW = strokePx.coerceAtLeast(minDim * 0.0025f)
                for (i in 0..divs) {
                    val t = i / divs.toFloat()
                    val y = top + eh * (t * t * 0.65f + t * 0.35f)
                    drawLine(fillA, Offset(left, y), Offset(left + ew, y), strokeWidth = lineW)
                }
                for (i in 0..divs) {
                    val t = i / divs.toFloat()
                    val topX = cx + (t - 0.5f) * ew * 0.35f
                    val botX = left + ew * t
                    drawLine(
                        if (el.useGradientFill) fillB else fillA,
                        Offset(topX, top),
                        Offset(botX, top + eh),
                        strokeWidth = lineW
                    )
                }
            }
            WallpaperElementType.RADIAL_BURST -> {
                val rays = el.pointsCount.coerceIn(6, 24)
                val rOuter = min(ew, eh) / 2f
                val rInner = rOuter * 0.16f
                val lineW = strokePx.coerceAtLeast(minDim * 0.004f)
                for (i in 0 until rays) {
                    val a = (2.0 * PI * i / rays)
                    drawLine(
                        color = if (i % 2 == 0 && el.useGradientFill) fillB else fillA,
                        start = Offset(cx + (cos(a) * rInner).toFloat(), cy + (sin(a) * rInner).toFloat()),
                        end = Offset(cx + (cos(a) * rOuter).toFloat(), cy + (sin(a) * rOuter).toFloat()),
                        strokeWidth = lineW,
                        cap = StrokeCap.Round
                    )
                }
            }
            WallpaperElementType.ORGANIC_BLOB -> {
                val path = buildBlobPathCompose(cx, cy, ew / 2f, eh / 2f, el.pointsCount.coerceIn(5, 12), el.curveTension)
                if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
                if (strokePx > 0.5f) drawPath(path, color = strokeCol, style = Stroke(strokePx))
            }
            WallpaperElementType.TEXT_LABEL -> {
                val txt = el.labelText.ifBlank { el.name }
                drawIntoCanvas { canvas ->
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fillA.toArgb()
                        textAlign = Paint.Align.CENTER
                        textSize = (eh * 0.65f).coerceIn(14f, minDim * 0.16f)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        letterSpacing = 0.14f
                    }
                    canvas.nativeCanvas.drawText(txt, cx, cy + paint.textSize * 0.35f, paint)
                }
            }
            WallpaperElementType.GLASS_ORB_SPECULAR,
            WallpaperElementType.ZIGZAG_RIBBON,
            WallpaperElementType.ARCH_PORTAL,
            WallpaperElementType.BOTANICAL_LEAF,
            WallpaperElementType.CHECKER_CLUSTER -> {
                drawExtendedPrimitiveCompose(el, cx, cy, ew, eh, minDim, fillA, fillB, fillBrush, strokeCol, strokePx)
            }
        }
    }
}

private fun DrawScope.drawTextureCompose(type: WallpaperTextureType, intensity: Float, w: Float, h: Float) {
    val alpha = (intensity * 0.35f).coerceIn(0f, 0.45f)
    if (type == WallpaperTextureType.NONE || alpha <= 0.01f) return
    when (type) {
        WallpaperTextureType.SCANLINES -> {
            var y = 0f
            val step = 6f
            while (y < h) {
                drawLine(Color.Black.copy(alpha = alpha * 0.6f), Offset(0f, y), Offset(w, y), 1.5f)
                y += step
            }
        }
        WallpaperTextureType.DOT_MATRIX, WallpaperTextureType.HALFTONE -> {
            val step = if (type == WallpaperTextureType.HALFTONE) 26f else 22f
            val r = if (type == WallpaperTextureType.HALFTONE) 2.6f else 1.5f
            var x = step / 2f
            while (x < w) {
                var y = step / 2f
                while (y < h) {
                    drawCircle(Color.White.copy(alpha = alpha * 0.45f), r, Offset(x, y))
                    y += step
                }
                x += step
            }
        }
        WallpaperTextureType.PAPER_LINES -> {
            var y = 24f
            while (y < h) {
                drawLine(Color(0xFF4A3D31).copy(alpha = alpha * 0.3f), Offset(0f, y), Offset(w, y), 1f)
                y += 38f
            }
        }
        WallpaperTextureType.GRAIN -> {
            var idx = 0
            val count = ((w * h) / 2600f).toInt().coerceIn(80, 700)
            while (idx < count) {
                val px = ((idx * 7919) % 997) / 997f * w
                val py = ((idx * 6271) % 991) / 991f * h
                drawCircle(
                    color = (if (idx % 2 == 0) Color.White else Color.Black).copy(alpha = alpha * 0.35f),
                    radius = 1.2f,
                    center = Offset(px, py)
                )
                idx++
            }
        }
        WallpaperTextureType.NONE -> Unit
    }
}

private fun buildPolygonPathCompose(cx: Float, cy: Float, rx: Float, ry: Float, sides: Int): Path = Path().apply {
    for (i in 0 until sides) {
        val a = -PI / 2.0 + (2.0 * PI * i / sides)
        val px = cx + (cos(a) * rx).toFloat()
        val py = cy + (sin(a) * ry).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun buildStarPathCompose(cx: Float, cy: Float, outerR: Float, points: Int, tension: Float): Path = Path().apply {
    val innerR = outerR * (0.20f + 0.38f * (1f - tension))
    val total = points * 2
    for (i in 0 until total) {
        val r = if (i % 2 == 0) outerR else innerR
        val a = -PI / 2.0 + (PI * i / points)
        val px = cx + (cos(a) * r).toFloat()
        val py = cy + (sin(a) * r).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun buildSwooshPathCompose(cx: Float, cy: Float, ew: Float, eh: Float, tension: Float): Path = Path().apply {
    val left = cx - ew / 2f
    val right = cx + ew / 2f
    val top = cy - eh / 2f
    val bottom = cy + eh / 2f
    val band = eh * (0.14f + 0.22f * tension)
    moveTo(left, bottom * 0.7f + top * 0.3f)
    quadraticTo(cx, top - eh * 0.2f * tension, right, top + eh * 0.28f)
    lineTo(right, top + eh * 0.28f + band)
    quadraticTo(cx, top + band - eh * 0.08f * tension, left, bottom * 0.7f + top * 0.3f + band)
    close()
}

private fun buildWaveBandPathCompose(cx: Float, cy: Float, ew: Float, eh: Float, tension: Float): Path = Path().apply {
    val left = cx - ew / 2f
    val right = cx + ew / 2f
    val top = cy - eh / 2f
    val bottom = cy + eh / 2f
    val amp = eh * 0.35f * tension
    moveTo(left, cy)
    cubicTo(left + ew * 0.33f, top - amp, left + ew * 0.66f, bottom + amp, right, cy)
    lineTo(right, bottom)
    cubicTo(left + ew * 0.66f, bottom + amp + eh * 0.25f, left + ew * 0.33f, top + eh * 0.25f, left, bottom)
    close()
}

private fun buildBlobPathCompose(cx: Float, cy: Float, rx: Float, ry: Float, lobes: Int, tension: Float): Path = Path().apply {
    val steps = lobes * 2
    val pts = (0 until steps).map { i ->
        val a = 2.0 * PI * i / steps
        val mod = if (i % 2 == 0) 1.0f else (0.68f + 0.28f * (1f - tension))
        Offset(cx + (cos(a) * rx * mod).toFloat(), cy + (sin(a) * ry * mod).toFloat())
    }
    if (pts.isNotEmpty()) {
        val last = pts.last()
        val first = pts.first()
        moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
        for (i in pts.indices) {
            val curr = pts[i]
            val next = pts[(i + 1) % pts.size]
            quadraticTo(curr.x, curr.y, (curr.x + next.x) / 2f, (curr.y + next.y) / 2f)
        }
        close()
    }
}

/**
 * High-resolution deterministic offscreen Bitmap renderer using android.graphics.Canvas.
 */
fun renderWallpaperToBitmap(
    design: WallpaperDesignSchema,
    widthPx: Int = design.aspectPreset.exportWidth,
    heightPx: Int = design.aspectPreset.exportHeight
): Bitmap {
    val safeW = widthPx.coerceIn(256, 3840)
    val safeH = heightPx.coerceIn(256, 3840)
    val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val w = safeW.toFloat()
    val h = safeH.toFloat()
    val minDim = min(w, h)

    // 1. Background
    val bg = design.background
    val cols = bg.colorsHex.map { parseHexColor(it, Color(0xFF080E24)).toArgb() }.let { list ->
        if (list.size >= 2) list.toIntArray() else intArrayOf(0xFF080E24.toInt(), 0xFF0F214D.toInt())
    }
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    bgPaint.shader = when (bg.gradientType) {
        WallpaperGradientType.LINEAR -> {
            val rad = Math.toRadians(bg.angleDeg.toDouble())
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            val r = (w + h) * 0.45f
            LinearGradient(w / 2f - dx * r, h / 2f - dy * r, w / 2f + dx * r, h / 2f + dy * r, cols, null, Shader.TileMode.CLAMP)
        }
        WallpaperGradientType.RADIAL -> RadialGradient(
            w * bg.lightingX, h * bg.lightingY, maxOf(w, h) * 0.9f, cols, null, Shader.TileMode.CLAMP
        )
        WallpaperGradientType.SWEEP -> SweepGradient(w * 0.5f, h * 0.5f, cols + cols.first(), null)
    }
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    // 2. Ambient Light
    if (bg.lightingIntensity > 0.01f) {
        val lc = parseHexColor(bg.lightingHex, Color.Cyan)
        val alphaInt = (bg.lightingIntensity * 0.65f * 255).toInt().coerceIn(0, 220)
        val argb = (alphaInt shl 24) or (lc.toArgb() and 0xFFFFFF)
        val lx = bg.lightingX * w
        val ly = bg.lightingY * h
        val lr = maxOf(w, h) * 0.72f
        val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(lx, ly, lr, intArrayOf(argb, 0x00000000), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(lx, ly, lr, lightPaint)
    }

    // 3. Elements
    val symmetryTransforms = buildSymmetryTransforms(design.symmetry)
    design.elements.filter { it.visible }.forEach { el ->
        symmetryTransforms.forEach { sym ->
            drawElementNative(canvas, el, sym, design.densityScale, w, h, minDim)
        }
    }

    // 4. Texture & Shader
    drawTextureNative(canvas, bg.texture, bg.textureIntensity, w, h)
    drawShaderEffectNative(canvas, bg.shaderEffect, bg.shaderIntensity, bg.lightingHex, w, h)

    return bitmap
}

private fun drawElementNative(
    canvas: android.graphics.Canvas,
    el: WallpaperElement,
    sym: SymmetryTransform,
    densityScale: Float,
    w: Float,
    h: Float,
    minDim: Float
) {
    val (cx, cy) = resolveSymmetricCenter(el, sym, w, h)
    val ew = el.width * densityScale * w
    val eh = el.height * densityScale * h
    val rot = el.rotationDeg + sym.extraRotationDeg + (if (sym.flipX xor sym.flipY) -2f * el.rotationDeg else 0f)
    val fillColA = parseHexColor(el.fillHex, Color.Cyan).copy(alpha = el.alpha).toArgb()
    val fillColB = parseHexColor(el.fillEndHex, Color.Magenta).copy(alpha = el.alpha).toArgb()
    val strokeCol = parseHexColor(el.strokeHex, Color.White).copy(alpha = (el.alpha + 0.1f).coerceAtMost(1f)).toArgb()
    val strokePx = el.strokeWidthFraction * minDim

    canvas.save()
    canvas.rotate(rot, cx, cy)

    if (el.glowRadiusFraction > 0.005f) {
        val glowR = ((maxOf(ew, eh) * 0.65f) + el.glowRadiusFraction * minDim).coerceAtLeast(1f)
        val glowAlpha = ((el.alpha * 0.42f).coerceIn(0f, 0.6f) * 255).toInt()
        val glowCol = (glowAlpha shl 24) or (fillColA and 0xFFFFFF)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, glowR, intArrayOf(glowCol, 0x00000000), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, glowR, glowPaint)
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        if (el.useGradientFill) {
            shader = LinearGradient(cx - ew / 2f, cy - eh / 2f, cx + ew / 2f, cy + eh / 2f, fillColA, fillColB, Shader.TileMode.CLAMP)
        } else {
            color = fillColA
        }
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = strokeCol
        strokeWidth = strokePx
    }

    val rect = RectF(cx - ew / 2f, cy - eh / 2f, cx + ew / 2f, cy + eh / 2f)
    when (el.type) {
        WallpaperElementType.CIRCLE -> {
            val r = min(ew, eh) / 2f
            canvas.drawCircle(cx, cy, r, fillPaint)
            if (strokePx > 0.5f) canvas.drawCircle(cx, cy, r, strokePaint)
        }
        WallpaperElementType.ELLIPSE -> {
            canvas.drawOval(rect, fillPaint)
            if (strokePx > 0.5f) canvas.drawOval(rect, strokePaint)
        }
        WallpaperElementType.RECT, WallpaperElementType.ROUNDED_RECT -> {
            val cr = if (el.type == WallpaperElementType.RECT) 0f else min(ew, eh) * 0.45f * el.cornerRadius
            canvas.drawRoundRect(rect, cr, cr, fillPaint)
            if (strokePx > 0.5f) canvas.drawRoundRect(rect, cr, cr, strokePaint)
        }
        WallpaperElementType.POLYGON -> {
            val path = android.graphics.Path()
            val sides = el.pointsCount.coerceIn(3, 16)
            for (i in 0 until sides) {
                val a = -PI / 2.0 + (2.0 * PI * i / sides)
                val px = cx + (cos(a) * ew / 2f).toFloat()
                val py = cy + (sin(a) * eh / 2f).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }
        WallpaperElementType.STAR -> {
            val path = android.graphics.Path()
            val outerR = min(ew, eh) / 2f
            val innerR = outerR * (0.20f + 0.38f * (1f - el.curveTension))
            val pts = el.pointsCount.coerceIn(4, 14)
            for (i in 0 until pts * 2) {
                val r = if (i % 2 == 0) outerR else innerR
                val a = -PI / 2.0 + (PI * i / pts)
                val px = cx + (cos(a) * r).toFloat()
                val py = cy + (sin(a) * r).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }
        WallpaperElementType.ARC_SWOOSH -> {
            val left = cx - ew / 2f
            val right = cx + ew / 2f
            val top = cy - eh / 2f
            val bottom = cy + eh / 2f
            val band = eh * (0.14f + 0.22f * el.curveTension)
            val path = android.graphics.Path().apply {
                moveTo(left, bottom * 0.7f + top * 0.3f)
                quadTo(cx, top - eh * 0.2f * el.curveTension, right, top + eh * 0.28f)
                lineTo(right, top + eh * 0.28f + band)
                quadTo(cx, top + band - eh * 0.08f * el.curveTension, left, bottom * 0.7f + top * 0.3f + band)
                close()
            }
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }
        WallpaperElementType.WAVE_BAND -> {
            val left = cx - ew / 2f
            val right = cx + ew / 2f
            val top = cy - eh / 2f
            val bottom = cy + eh / 2f
            val amp = eh * 0.35f * el.curveTension
            val path = android.graphics.Path().apply {
                moveTo(left, cy)
                cubicTo(left + ew * 0.33f, top - amp, left + ew * 0.66f, bottom + amp, right, cy)
                lineTo(right, bottom)
                cubicTo(left + ew * 0.66f, bottom + amp + eh * 0.25f, left + ew * 0.33f, top + eh * 0.25f, left, bottom)
                close()
            }
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }
        WallpaperElementType.CONCENTRIC_RINGS -> {
            val rings = el.pointsCount.coerceIn(2, 10)
            val maxR = min(ew, eh) / 2f
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokePx.coerceAtLeast(minDim * 0.003f)
            }
            for (i in 1..rings) {
                ringPaint.color = if (i % 2 == 0 && el.useGradientFill) fillColB else fillColA
                canvas.drawCircle(cx, cy, maxR * (i / rings.toFloat()), ringPaint)
            }
        }
        WallpaperElementType.GRID_LINES -> {
            val divs = el.pointsCount.coerceIn(3, 18)
            val left = cx - ew / 2f
            val top = cy - eh / 2f
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokePx.coerceAtLeast(minDim * 0.0025f)
            }
            for (i in 0..divs) {
                val t = i / divs.toFloat()
                val y = top + eh * (t * t * 0.65f + t * 0.35f)
                gp.color = fillColA
                canvas.drawLine(left, y, left + ew, y, gp)
            }
            for (i in 0..divs) {
                val t = i / divs.toFloat()
                gp.color = if (el.useGradientFill) fillColB else fillColA
                canvas.drawLine(cx + (t - 0.5f) * ew * 0.35f, top, left + ew * t, top + eh, gp)
            }
        }
        WallpaperElementType.RADIAL_BURST -> {
            val rays = el.pointsCount.coerceIn(6, 24)
            val rOuter = min(ew, eh) / 2f
            val rInner = rOuter * 0.16f
            val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = strokePx.coerceAtLeast(minDim * 0.004f)
            }
            for (i in 0 until rays) {
                val a = 2.0 * PI * i / rays
                rp.color = if (i % 2 == 0 && el.useGradientFill) fillColB else fillColA
                canvas.drawLine(
                    cx + (cos(a) * rInner).toFloat(),
                    cy + (sin(a) * rInner).toFloat(),
                    cx + (cos(a) * rOuter).toFloat(),
                    cy + (sin(a) * rOuter).toFloat(),
                    rp
                )
            }
        }
        WallpaperElementType.ORGANIC_BLOB -> {
            val lobes = el.pointsCount.coerceIn(5, 12)
            val steps = lobes * 2
            val rx = ew / 2f
            val ry = eh / 2f
            val pts = (0 until steps).map { i ->
                val a = 2.0 * PI * i / steps
                val mod = if (i % 2 == 0) 1.0f else (0.68f + 0.28f * (1f - el.curveTension))
                Pair(cx + (cos(a) * rx * mod).toFloat(), cy + (sin(a) * ry * mod).toFloat())
            }
            val path = android.graphics.Path()
            val last = pts.last()
            val first = pts.first()
            path.moveTo((last.first + first.first) / 2f, (last.second + first.second) / 2f)
            for (i in pts.indices) {
                val curr = pts[i]
                val next = pts[(i + 1) % pts.size]
                path.quadTo(curr.first, curr.second, (curr.first + next.first) / 2f, (curr.second + next.second) / 2f)
            }
            path.close()
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }
        WallpaperElementType.TEXT_LABEL -> {
            val txt = el.labelText.ifBlank { el.name }
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fillColA
                textAlign = Paint.Align.CENTER
                textSize = (eh * 0.65f).coerceIn(18f, minDim * 0.16f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.14f
            }
            canvas.drawText(txt, cx, cy + tp.textSize * 0.35f, tp)
        }
        WallpaperElementType.GLASS_ORB_SPECULAR,
        WallpaperElementType.ZIGZAG_RIBBON,
        WallpaperElementType.ARCH_PORTAL,
        WallpaperElementType.BOTANICAL_LEAF,
        WallpaperElementType.CHECKER_CLUSTER -> {
            drawExtendedPrimitiveNative(canvas, el, cx, cy, ew, eh, minDim, fillColA, fillColB, strokeCol, strokePx, fillPaint, strokePaint)
        }
    }
    canvas.restore()
}

private fun drawTextureNative(
    canvas: android.graphics.Canvas,
    type: WallpaperTextureType,
    intensity: Float,
    w: Float,
    h: Float
) {
    val alpha = (intensity * 0.35f).coerceIn(0f, 0.45f)
    if (type == WallpaperTextureType.NONE || alpha <= 0.01f) return
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    when (type) {
        WallpaperTextureType.SCANLINES -> {
            p.color = android.graphics.Color.argb((alpha * 0.6f * 255).toInt(), 0, 0, 0)
            p.strokeWidth = (h / 450f).coerceAtLeast(1.5f)
            var y = 0f
            val step = (h / 160f).coerceAtLeast(6f)
            while (y < h) {
                canvas.drawLine(0f, y, w, y, p)
                y += step
            }
        }
        WallpaperTextureType.DOT_MATRIX, WallpaperTextureType.HALFTONE -> {
            p.color = android.graphics.Color.argb((alpha * 0.45f * 255).toInt(), 255, 255, 255)
            val step = min(w, h) / 28f
            val r = if (type == WallpaperTextureType.HALFTONE) step * 0.14f else step * 0.08f
            var x = step / 2f
            while (x < w) {
                var y = step / 2f
                while (y < h) {
                    canvas.drawCircle(x, y, r, p)
                    y += step
                }
                x += step
            }
        }
        WallpaperTextureType.PAPER_LINES -> {
            p.color = android.graphics.Color.argb((alpha * 0.3f * 255).toInt(), 74, 61, 49)
            p.strokeWidth = 1.5f
            val step = h / 26f
            var y = step
            while (y < h) {
                canvas.drawLine(0f, y, w, y, p)
                y += step
            }
        }
        WallpaperTextureType.GRAIN -> {
            val count = 1200
            for (idx in 0 until count) {
                val px = ((idx * 7919) % 997) / 997f * w
                val py = ((idx * 6271) % 991) / 991f * h
                val v = if (idx % 2 == 0) 255 else 0
                p.color = android.graphics.Color.argb((alpha * 0.35f * 255).toInt(), v, v, v)
                canvas.drawCircle(px, py, (min(w, h) / 650f).coerceAtLeast(1.2f), p)
            }
        }
        WallpaperTextureType.NONE -> Unit
    }
}

/**
 * Generates clean, valid standalone SVG code representing the current WallpaperDesignSchema.
 */
fun toSvgString(design: WallpaperDesignSchema): String {
    val w = design.aspectPreset.exportWidth
    val h = design.aspectPreset.exportHeight
    val minDim = min(w, h).toFloat()
    val bg = design.background
    val cols = bg.colorsHex.ifEmpty { listOf("#080E24", "#0F214D") }

    fun f(v: Float): String = String.format(Locale.US, "%.2f", v)

    val sb = StringBuilder()
    sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $w $h" width="$w" height="$h">""")
    sb.appendLine("  <defs>")
    when (bg.gradientType) {
        WallpaperGradientType.RADIAL -> {
            sb.appendLine("""    <radialGradient id="orbit_bg" cx="${f(bg.lightingX)}" cy="${f(bg.lightingY)}" r="0.85">""")
        }
        else -> {
            val rad = Math.toRadians(bg.angleDeg.toDouble())
            val x1 = 0.5 - 0.5 * cos(rad)
            val y1 = 0.5 - 0.5 * sin(rad)
            val x2 = 0.5 + 0.5 * cos(rad)
            val y2 = 0.5 + 0.5 * sin(rad)
            sb.appendLine("""    <linearGradient id="orbit_bg" x1="${f(x1.toFloat())}" y1="${f(y1.toFloat())}" x2="${f(x2.toFloat())}" y2="${f(y2.toFloat())}">""")
        }
    }
    cols.forEachIndexed { idx, hex ->
        val offset = if (cols.size == 1) 0f else idx / (cols.size - 1f)
        sb.appendLine("""      <stop offset="${(offset * 100).toInt()}%" stop-color="$hex" />""")
    }
    sb.appendLine(if (bg.gradientType == WallpaperGradientType.RADIAL) "    </radialGradient>" else "    </linearGradient>")

    if (bg.lightingIntensity > 0.01f) {
        sb.appendLine("""    <radialGradient id="orbit_light" cx="0.5" cy="0.5" r="0.5">""")
        sb.appendLine("""      <stop offset="0%" stop-color="${bg.lightingHex}" stop-opacity="${f(bg.lightingIntensity * 0.65f)}" />""")
        sb.appendLine("""      <stop offset="100%" stop-color="${bg.lightingHex}" stop-opacity="0" />""")
        sb.appendLine("    </radialGradient>")
    }

    design.elements.filter { it.visible && it.useGradientFill }.forEachIndexed { i, el ->
        sb.appendLine("""    <linearGradient id="el_grad_$i" x1="0" y1="0" x2="1" y2="1">""")
        sb.appendLine("""      <stop offset="0%" stop-color="${el.fillHex}" />""")
        sb.appendLine("""      <stop offset="100%" stop-color="${el.fillEndHex}" />""")
        sb.appendLine("    </linearGradient>")
    }
    sb.appendLine("  </defs>")
    sb.appendLine("""  <rect width="$w" height="$h" fill="url(#orbit_bg)" />""")

    if (bg.lightingIntensity > 0.01f) {
        val lr = maxOf(w, h) * 0.72f
        sb.appendLine("""  <circle cx="${f(bg.lightingX * w)}" cy="${f(bg.lightingY * h)}" r="${f(lr)}" fill="url(#orbit_light)" />""")
    }

    val symList = buildSymmetryTransforms(design.symmetry)
    design.elements.filter { it.visible }.forEachIndexed { idx, el ->
        val gradIndex = design.elements.filter { it.visible && it.useGradientFill }.indexOf(el)
        val fillAttr = if (el.useGradientFill && gradIndex >= 0) "url(#el_grad_$gradIndex)" else el.fillHex
        val strokeAttr = if (el.strokeWidthFraction > 0f) """ stroke="${el.strokeHex}" stroke-width="${f(el.strokeWidthFraction * minDim)}"""" else ""
        symList.forEach { sym ->
            val (cx, cy) = resolveSymmetricCenter(el, sym, w.toFloat(), h.toFloat())
            val ew = el.width * design.densityScale * w
            val eh = el.height * design.densityScale * h
            val rot = el.rotationDeg + sym.extraRotationDeg
            val tx = """transform="rotate(${f(rot)} ${f(cx)} ${f(cy)})" opacity="${f(el.alpha)}""""
            when (el.type) {
                WallpaperElementType.CIRCLE -> {
                    val r = min(ew, eh) / 2f
                    sb.appendLine("""  <circle cx="${f(cx)}" cy="${f(cy)}" r="${f(r)}" fill="$fillAttr"$strokeAttr $tx />""")
                }
                WallpaperElementType.ELLIPSE -> {
                    sb.appendLine("""  <ellipse cx="${f(cx)}" cy="${f(cy)}" rx="${f(ew / 2f)}" ry="${f(eh / 2f)}" fill="$fillAttr"$strokeAttr $tx />""")
                }
                WallpaperElementType.RECT, WallpaperElementType.ROUNDED_RECT -> {
                    val rx = if (el.type == WallpaperElementType.RECT) 0f else min(ew, eh) * 0.45f * el.cornerRadius
                    sb.appendLine("""  <rect x="${f(cx - ew / 2f)}" y="${f(cy - eh / 2f)}" width="${f(ew)}" height="${f(eh)}" rx="${f(rx)}" fill="$fillAttr"$strokeAttr $tx />""")
                }
                WallpaperElementType.POLYGON -> {
                    val sides = el.pointsCount.coerceIn(3, 16)
                    val pts = (0 until sides).joinToString(" ") { s ->
                        val a = -PI / 2.0 + 2.0 * PI * s / sides
                        "${f(cx + (cos(a) * ew / 2f).toFloat())},${f(cy + (sin(a) * eh / 2f).toFloat())}"
                    }
                    sb.appendLine("""  <polygon points="$pts" fill="$fillAttr"$strokeAttr $tx />""")
                }
                WallpaperElementType.STAR -> {
                    val outerR = min(ew, eh) / 2f
                    val innerR = outerR * (0.20f + 0.38f * (1f - el.curveTension))
                    val pts = el.pointsCount.coerceIn(4, 14)
                    val coords = (0 until pts * 2).joinToString(" ") { i ->
                        val r = if (i % 2 == 0) outerR else innerR
                        val a = -PI / 2.0 + PI * i / pts
                        "${f(cx + (cos(a) * r).toFloat())},${f(cy + (sin(a) * r).toFloat())}"
                    }
                    sb.appendLine("""  <polygon points="$coords" fill="$fillAttr"$strokeAttr $tx />""")
                }
                WallpaperElementType.CONCENTRIC_RINGS -> {
                    val rings = el.pointsCount.coerceIn(2, 10)
                    val maxR = min(ew, eh) / 2f
                    val sw = (el.strokeWidthFraction * minDim).coerceAtLeast(minDim * 0.003f)
                    for (rIdx in 1..rings) {
                        sb.appendLine("""  <circle cx="${f(cx)}" cy="${f(cy)}" r="${f(maxR * rIdx / rings)}" fill="none" stroke="${el.fillHex}" stroke-width="${f(sw)}" $tx />""")
                    }
                }
                WallpaperElementType.TEXT_LABEL -> {
                    val escaped = TextUtils.htmlEncode(el.labelText.ifBlank { el.name })
                    val fontSize = (eh * 0.65f).coerceIn(18f, minDim * 0.16f)
                    sb.appendLine("""  <text x="${f(cx)}" y="${f(cy + fontSize * 0.35f)}" text-anchor="middle" font-family="monospace" font-weight="bold" font-size="${f(fontSize)}" fill="${el.fillHex}" $tx>$escaped</text>""")
                }
                WallpaperElementType.GLASS_ORB_SPECULAR,
                WallpaperElementType.ZIGZAG_RIBBON,
                WallpaperElementType.ARCH_PORTAL,
                WallpaperElementType.BOTANICAL_LEAF,
                WallpaperElementType.CHECKER_CLUSTER -> {
                    appendExtendedPrimitiveSvg(sb, el, cx, cy, ew, eh, minDim, fillAttr, strokeAttr, tx)
                }
                else -> {
                    // Geometric path export for swooshes, waves, blobs, grids, bursts
                    val pathD = buildSvgPathD(el, cx, cy, ew, eh, minDim)
                    val isStrokeOnly = el.type == WallpaperElementType.GRID_LINES || el.type == WallpaperElementType.RADIAL_BURST
                    val finalFill = if (isStrokeOnly) "none" else fillAttr
                    val finalStroke = if (isStrokeOnly) """ stroke="${el.fillHex}" stroke-width="${f((el.strokeWidthFraction * minDim).coerceAtLeast(minDim * 0.003f))}"""" else strokeAttr
                    sb.appendLine("""  <path d="$pathD" fill="$finalFill"$finalStroke $tx />""")
                }
            }
        }
    }
    sb.appendLine("</svg>")
    return sb.toString()
}

private fun buildSvgPathD(
    el: WallpaperElement,
    cx: Float,
    cy: Float,
    ew: Float,
    eh: Float,
    minDim: Float
): String {
    fun f(v: Float): String = String.format(Locale.US, "%.1f", v)
    return when (el.type) {
        WallpaperElementType.ARC_SWOOSH -> {
            val left = cx - ew / 2f
            val right = cx + ew / 2f
            val top = cy - eh / 2f
            val bottom = cy + eh / 2f
            val band = eh * (0.14f + 0.22f * el.curveTension)
            "M ${f(left)} ${f(bottom * 0.7f + top * 0.3f)} Q ${f(cx)} ${f(top - eh * 0.2f * el.curveTension)} ${f(right)} ${f(top + eh * 0.28f)} L ${f(right)} ${f(top + eh * 0.28f + band)} Q ${f(cx)} ${f(top + band - eh * 0.08f * el.curveTension)} ${f(left)} ${f(bottom * 0.7f + top * 0.3f + band)} Z"
        }
        WallpaperElementType.WAVE_BAND -> {
            val left = cx - ew / 2f
            val right = cx + ew / 2f
            val top = cy - eh / 2f
            val bottom = cy + eh / 2f
            val amp = eh * 0.35f * el.curveTension
            "M ${f(left)} ${f(cy)} C ${f(left + ew * 0.33f)} ${f(top - amp)}, ${f(left + ew * 0.66f)} ${f(bottom + amp)}, ${f(right)} ${f(cy)} L ${f(right)} ${f(bottom)} C ${f(left + ew * 0.66f)} ${f(bottom + amp + eh * 0.25f)}, ${f(left + ew * 0.33f)} ${f(top + eh * 0.25f)}, ${f(left)} ${f(bottom)} Z"
        }
        WallpaperElementType.GRID_LINES -> {
            val divs = el.pointsCount.coerceIn(3, 18)
            val left = cx - ew / 2f
            val top = cy - eh / 2f
            val sb = StringBuilder()
            for (i in 0..divs) {
                val t = i / divs.toFloat()
                val y = top + eh * (t * t * 0.65f + t * 0.35f)
                sb.append("M ${f(left)} ${f(y)} L ${f(left + ew)} ${f(y)} ")
                sb.append("M ${f(cx + (t - 0.5f) * ew * 0.35f)} ${f(top)} L ${f(left + ew * t)} ${f(top + eh)} ")
            }
            sb.toString().trim()
        }
        WallpaperElementType.RADIAL_BURST -> {
            val rays = el.pointsCount.coerceIn(6, 24)
            val rOuter = min(ew, eh) / 2f
            val rInner = rOuter * 0.16f
            (0 until rays).joinToString(" ") { i ->
                val a = 2.0 * PI * i / rays
                "M ${f(cx + (cos(a) * rInner).toFloat())} ${f(cy + (sin(a) * rInner).toFloat())} L ${f(cx + (cos(a) * rOuter).toFloat())} ${f(cy + (sin(a) * rOuter).toFloat())}"
            }
        }
        else -> {
            // ORGANIC_BLOB
            val lobes = el.pointsCount.coerceIn(5, 12)
            val steps = lobes * 2
            val rx = ew / 2f
            val ry = eh / 2f
            val pts = (0 until steps).map { i ->
                val a = 2.0 * PI * i / steps
                val mod = if (i % 2 == 0) 1.0f else (0.68f + 0.28f * (1f - el.curveTension))
                Pair(cx + (cos(a) * rx * mod).toFloat(), cy + (sin(a) * ry * mod).toFloat())
            }
            val sb = StringBuilder()
            val last = pts.last()
            val first = pts.first()
            sb.append("M ${f((last.first + first.first) / 2f)} ${f((last.second + first.second) / 2f)} ")
            for (i in pts.indices) {
                val curr = pts[i]
                val next = pts[(i + 1) % pts.size]
                sb.append("Q ${f(curr.first)} ${f(curr.second)} ${f((curr.first + next.first) / 2f)} ${f((curr.second + next.second) / 2f)} ")
            }
            sb.append("Z")
            sb.toString()
        }
    }
}
