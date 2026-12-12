package com.example.wallpapers

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import com.example.atelier.parseHexColor
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal fun DrawScope.drawExtendedPrimitiveCompose(
    el: WallpaperElement,
    cx: Float,
    cy: Float,
    ew: Float,
    eh: Float,
    minDim: Float,
    fillA: Color,
    fillB: Color,
    fillBrush: Brush?,
    strokeCol: Color,
    strokePx: Float
) {
    when (el.type) {
        WallpaperElementType.GLASS_ORB_SPECULAR -> {
            val r = (min(ew, eh) / 2f).coerceAtLeast(2f)
            val center = Offset(cx, cy)
            val bodyBrush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (el.alpha * 0.65f).coerceIn(0.1f, 0.9f)),
                    fillA,
                    if (el.useGradientFill) fillB else fillA.copy(alpha = (el.alpha * 0.92f).coerceIn(0.1f, 1f))
                ),
                center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                radius = r * 1.35f
            )
            drawCircle(brush = bodyBrush, radius = r, center = center)
            // Specular highlight oval top-left
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.78f * el.alpha).coerceIn(0.1f, 0.88f)),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(cx - r * 0.56f, cy - r * 0.78f),
                size = Size(r * 1.12f, r * 0.56f)
            )
            // Soft bottom caustic rim
            drawArc(
                color = Color.White.copy(alpha = (0.45f * el.alpha).coerceIn(0.08f, 0.55f)),
                startAngle = 25f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.82f, cy - r * 0.82f),
                size = Size(r * 1.64f, r * 1.64f),
                style = Stroke(width = (r * 0.09f).coerceAtLeast(2f), cap = StrokeCap.Round)
            )
            val finalStroke = strokePx.coerceAtLeast(minDim * 0.0025f)
            drawCircle(color = strokeCol, radius = r, center = center, style = Stroke(finalStroke))
        }

        WallpaperElementType.ZIGZAG_RIBBON -> {
            val path = buildZigzagPathCompose(cx, cy, ew, eh, el.pointsCount.coerceIn(3, 14))
            val wPx = strokePx.coerceAtLeast(minDim * (0.008f + 0.022f * el.curveTension))
            if (fillBrush != null) {
                drawPath(path, brush = fillBrush, style = Stroke(width = wPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            } else {
                drawPath(path, color = fillA, style = Stroke(width = wPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (strokePx > 0.5f && el.strokeHex != el.fillHex) {
                drawPath(path, color = strokeCol, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        WallpaperElementType.ARCH_PORTAL -> {
            val path = buildArchPortalPathCompose(cx, cy, ew, eh)
            if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
            if (strokePx > 0.5f) {
                drawPath(path, color = strokeCol, style = Stroke(width = strokePx, join = StrokeJoin.Round))
            }
            // Inner stained-glass arch framing if pointsCount >= 4
            if (el.pointsCount >= 4) {
                val inner = buildArchPortalPathCompose(cx, cy + eh * 0.04f, ew * 0.72f, eh * 0.80f)
                drawPath(
                    inner,
                    color = strokeCol.copy(alpha = (el.alpha * 0.65f).coerceIn(0.15f, 0.85f)),
                    style = Stroke(width = strokePx.coerceAtLeast(minDim * 0.003f))
                )
            }
        }

        WallpaperElementType.BOTANICAL_LEAF -> {
            val path = buildLeafPathCompose(cx, cy, ew, eh, el.curveTension)
            if (fillBrush != null) drawPath(path, brush = fillBrush) else drawPath(path, color = fillA)
            // Central vein
            drawLine(
                color = strokeCol.copy(alpha = (el.alpha * 0.65f).coerceIn(0.15f, 0.85f)),
                start = Offset(cx, cy + eh * 0.42f),
                end = Offset(cx, cy - eh * 0.40f),
                strokeWidth = strokePx.coerceAtLeast(minDim * 0.0025f),
                cap = StrokeCap.Round
            )
            if (strokePx > 0.5f) {
                drawPath(path, color = strokeCol, style = Stroke(width = strokePx, join = StrokeJoin.Round))
            }
        }

        WallpaperElementType.CHECKER_CLUSTER -> {
            val cols = el.pointsCount.coerceIn(2, 8)
            val rows = (cols * (eh / ew.coerceAtLeast(1f))).toInt().coerceIn(2, 8)
            val left = cx - ew / 2f
            val top = cy - eh / 2f
            val cw = ew / cols.toFloat()
            val ch = eh / rows.toFloat()
            val cr = min(cw, ch) * 0.25f * el.cornerRadius
            for (rIdx in 0 until rows) {
                for (cIdx in 0 until cols) {
                    val isEven = (rIdx + cIdx) % 2 == 0
                    val tileCol = if (isEven) fillA else if (el.useGradientFill) fillB else strokeCol.copy(alpha = el.alpha * 0.32f)
                    drawRoundRect(
                        color = tileCol,
                        topLeft = Offset(left + cIdx * cw + cw * 0.04f, top + rIdx * ch + ch * 0.04f),
                        size = Size((cw * 0.92f).coerceAtLeast(1f), (ch * 0.92f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(cr, cr)
                    )
                }
            }
            if (strokePx > 0.5f) {
                drawRect(color = strokeCol, topLeft = Offset(left, top), size = Size(ew, eh), style = Stroke(strokePx))
            }
        }

        else -> Unit
    }
}

internal fun drawExtendedPrimitiveNative(
    canvas: android.graphics.Canvas,
    el: WallpaperElement,
    cx: Float,
    cy: Float,
    ew: Float,
    eh: Float,
    minDim: Float,
    fillColA: Int,
    fillColB: Int,
    strokeCol: Int,
    strokePx: Float,
    fillPaint: Paint,
    strokePaint: Paint
) {
    when (el.type) {
        WallpaperElementType.GLASS_ORB_SPECULAR -> {
            val r = (min(ew, eh) / 2f).coerceAtLeast(2f)
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                val whiteTop = android.graphics.Color.argb((el.alpha * 0.65f * 255).toInt().coerceIn(25, 230), 255, 255, 255)
                val edgeCol = if (el.useGradientFill) fillColB else fillColA
                shader = android.graphics.RadialGradient(
                    cx - r * 0.28f,
                    cy - r * 0.28f,
                    r * 1.35f,
                    intArrayOf(whiteTop, fillColA, edgeCol),
                    floatArrayOf(0f, 0.45f, 1f),
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, r, bodyPaint)
            val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                val topAlpha = (0.78f * el.alpha * 255).toInt().coerceIn(20, 225)
                shader = android.graphics.LinearGradient(
                    cx, cy - r * 0.78f,
                    cx, cy - r * 0.22f,
                    android.graphics.Color.argb(topAlpha, 255, 255, 255),
                    0x00FFFFFF,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(RectF(cx - r * 0.56f, cy - r * 0.78f, cx + r * 0.56f, cy - r * 0.22f), specPaint)
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = (r * 0.09f).coerceAtLeast(2f)
                color = android.graphics.Color.argb((0.45f * el.alpha * 255).toInt().coerceIn(15, 145), 255, 255, 255)
            }
            canvas.drawArc(RectF(cx - r * 0.82f, cy - r * 0.82f, cx + r * 0.82f, cy + r * 0.82f), 25f, 130f, false, rimPaint)
            val finalStroke = strokePaint.apply { strokeWidth = strokePx.coerceAtLeast(minDim * 0.0025f) }
            canvas.drawCircle(cx, cy, r, finalStroke)
        }

        WallpaperElementType.ZIGZAG_RIBBON -> {
            val path = android.graphics.Path()
            val peaks = el.pointsCount.coerceIn(3, 14)
            val left = cx - ew / 2f
            val step = ew / peaks.toFloat()
            val amp = eh * 0.42f
            path.moveTo(left, cy)
            for (i in 1..peaks) {
                val px = left + i * step
                val py = if (i % 2 == 1) cy - amp else cy + amp
                path.lineTo(px, py)
            }
            val zp = Paint(fillPaint).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = strokePx.coerceAtLeast(minDim * (0.008f + 0.022f * el.curveTension))
            }
            canvas.drawPath(path, zp)
        }

        WallpaperElementType.ARCH_PORTAL -> {
            val path = buildArchPortalPathNative(cx, cy, ew, eh)
            canvas.drawPath(path, fillPaint)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
            if (el.pointsCount >= 4) {
                val inner = buildArchPortalPathNative(cx, cy + eh * 0.04f, ew * 0.72f, eh * 0.80f)
                val ip = Paint(strokePaint).apply {
                    strokeWidth = strokePx.coerceAtLeast(minDim * 0.003f)
                }
                canvas.drawPath(inner, ip)
            }
        }

        WallpaperElementType.BOTANICAL_LEAF -> {
            val path = buildLeafPathNative(cx, cy, ew, eh, el.curveTension)
            canvas.drawPath(path, fillPaint)
            val vp = Paint(strokePaint).apply {
                strokeCap = Paint.Cap.ROUND
                strokeWidth = strokePx.coerceAtLeast(minDim * 0.0025f)
            }
            canvas.drawLine(cx, cy + eh * 0.42f, cx, cy - eh * 0.40f, vp)
            if (strokePx > 0.5f) canvas.drawPath(path, strokePaint)
        }

        WallpaperElementType.CHECKER_CLUSTER -> {
            val cols = el.pointsCount.coerceIn(2, 8)
            val rows = (cols * (eh / ew.coerceAtLeast(1f))).toInt().coerceIn(2, 8)
            val left = cx - ew / 2f
            val top = cy - eh / 2f
            val cw = ew / cols.toFloat()
            val ch = eh / rows.toFloat()
            val cr = min(cw, ch) * 0.25f * el.cornerRadius
            val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val altCol = if (el.useGradientFill) fillColB else {
                val baseAlpha = ((el.alpha * 0.32f) * 255).toInt().coerceIn(20, 120)
                (baseAlpha shl 24) or (strokeCol and 0xFFFFFF)
            }
            for (rIdx in 0 until rows) {
                for (cIdx in 0 until cols) {
                    tilePaint.color = if ((rIdx + cIdx) % 2 == 0) fillColA else altCol
                    val tr = RectF(
                        left + cIdx * cw + cw * 0.04f,
                        top + rIdx * ch + ch * 0.04f,
                        left + cIdx * cw + cw * 0.96f,
                        top + rIdx * ch + ch * 0.96f
                    )
                    canvas.drawRoundRect(tr, cr, cr, tilePaint)
                }
            }
            if (strokePx > 0.5f) {
                canvas.drawRect(RectF(left, top, left + ew, top + eh), strokePaint)
            }
        }

        else -> Unit
    }
}

internal fun appendExtendedPrimitiveSvg(
    sb: StringBuilder,
    el: WallpaperElement,
    cx: Float,
    cy: Float,
    ew: Float,
    eh: Float,
    minDim: Float,
    fillAttr: String,
    strokeAttr: String,
    tx: String
) {
    fun f(v: Float): String = String.format(Locale.US, "%.2f", v)
    when (el.type) {
        WallpaperElementType.GLASS_ORB_SPECULAR -> {
            val r = (min(ew, eh) / 2f).coerceAtLeast(2f)
            sb.appendLine("""  <circle cx="${f(cx)}" cy="${f(cy)}" r="${f(r)}" fill="$fillAttr"$strokeAttr $tx />""")
            sb.appendLine("""  <ellipse cx="${f(cx)}" cy="${f(cy - r * 0.45f)}" rx="${f(r * 0.54f)}" ry="${f(r * 0.24f)}" fill="#FFFFFF" opacity="0.52" />""")
        }

        WallpaperElementType.ZIGZAG_RIBBON -> {
            val peaks = el.pointsCount.coerceIn(3, 14)
            val left = cx - ew / 2f
            val step = ew / peaks.toFloat()
            val amp = eh * 0.42f
            val pts = buildString {
                append("${f(left)},${f(cy)}")
                for (i in 1..peaks) {
                    val px = left + i * step
                    val py = if (i % 2 == 1) cy - amp else cy + amp
                    append(" ${f(px)},${f(py)}")
                }
            }
            val sw = (el.strokeWidthFraction * minDim).coerceAtLeast(minDim * (0.008f + 0.022f * el.curveTension))
            sb.appendLine("""  <polyline points="$pts" fill="none" stroke="${el.fillHex}" stroke-width="${f(sw)}" stroke-linecap="round" stroke-linejoin="round" $tx />""")
        }

        WallpaperElementType.ARCH_PORTAL -> {
            val left = cx - ew / 2f
            val right = cx + ew / 2f
            val bottom = cy + eh / 2f
            val top = cy - eh / 2f
            val archDrop = ew / 2f
            val springY = (top + archDrop).coerceAtMost(bottom - eh * 0.1f)
            val d = "M ${f(left)} ${f(bottom)} L ${f(left)} ${f(springY)} A ${f(ew / 2f)} ${f((springY - top).coerceAtLeast(1f))} 0 0 1 ${f(right)} ${f(springY)} L ${f(right)} ${f(bottom)} Z"
            sb.appendLine("""  <path d="$d" fill="$fillAttr"$strokeAttr $tx />""")
        }

        WallpaperElementType.BOTANICAL_LEAF -> {
            val topY = cy - eh / 2f
            val botY = cy + eh / 2f
            val ctrlX = ew * (0.45f + 0.35f * el.curveTension)
            val d = "M ${f(cx)} ${f(botY)} Q ${f(cx - ctrlX)} ${f(cy)} ${f(cx)} ${f(topY)} Q ${f(cx + ctrlX)} ${f(cy)} ${f(cx)} ${f(botY)} Z"
            sb.appendLine("""  <path d="$d" fill="$fillAttr"$strokeAttr $tx />""")
        }

        WallpaperElementType.CHECKER_CLUSTER -> {
            val cols = el.pointsCount.coerceIn(2, 8)
            val rows = (cols * (eh / ew.coerceAtLeast(1f))).toInt().coerceIn(2, 8)
            val left = cx - ew / 2f
            val top = cy - eh / 2f
            val cw = ew / cols.toFloat()
            val ch = eh / rows.toFloat()
            val cr = min(cw, ch) * 0.25f * el.cornerRadius
            val altFill = if (el.useGradientFill) el.fillEndHex else el.strokeHex
            for (rIdx in 0 until rows) {
                for (cIdx in 0 until cols) {
                    val col = if ((rIdx + cIdx) % 2 == 0) el.fillHex else altFill
                    val op = if ((rIdx + cIdx) % 2 == 0 || el.useGradientFill) el.alpha else el.alpha * 0.32f
                    sb.appendLine("""  <rect x="${f(left + cIdx * cw + cw * 0.04f)}" y="${f(top + rIdx * ch + ch * 0.04f)}" width="${f(cw * 0.92f)}" height="${f(ch * 0.92f)}" rx="${f(cr)}" fill="$col" opacity="${f(op)}" />""")
                }
            }
        }

        else -> Unit
    }
}

private fun buildZigzagPathCompose(cx: Float, cy: Float, ew: Float, eh: Float, peaks: Int): Path = Path().apply {
    val left = cx - ew / 2f
    val step = ew / peaks.toFloat()
    val amp = eh * 0.42f
    moveTo(left, cy)
    for (i in 1..peaks) {
        val px = left + i * step
        val py = if (i % 2 == 1) cy - amp else cy + amp
        lineTo(px, py)
    }
}

private fun buildArchPortalPathCompose(cx: Float, cy: Float, ew: Float, eh: Float): Path = Path().apply {
    val left = cx - ew / 2f
    val right = cx + ew / 2f
    val top = cy - eh / 2f
    val bottom = cy + eh / 2f
    val springY = (top + ew * 0.5f).coerceAtMost(bottom - eh * 0.1f)
    moveTo(left, bottom)
    lineTo(left, springY)
    cubicTo(left, top, right, top, right, springY)
    lineTo(right, bottom)
    close()
}

private fun buildArchPortalPathNative(cx: Float, cy: Float, ew: Float, eh: Float): android.graphics.Path = android.graphics.Path().apply {
    val left = cx - ew / 2f
    val right = cx + ew / 2f
    val top = cy - eh / 2f
    val bottom = cy + eh / 2f
    val springY = (top + ew * 0.5f).coerceAtMost(bottom - eh * 0.1f)
    moveTo(left, bottom)
    lineTo(left, springY)
    cubicTo(left, top, right, top, right, springY)
    lineTo(right, bottom)
    close()
}

private fun buildLeafPathCompose(cx: Float, cy: Float, ew: Float, eh: Float, tension: Float): Path = Path().apply {
    val topY = cy - eh / 2f
    val botY = cy + eh / 2f
    val ctrlX = ew * (0.45f + 0.35f * tension)
    moveTo(cx, botY)
    quadraticTo(cx - ctrlX, cy, cx, topY)
    quadraticTo(cx + ctrlX, cy, cx, botY)
    close()
}

private fun buildLeafPathNative(cx: Float, cy: Float, ew: Float, eh: Float, tension: Float): android.graphics.Path = android.graphics.Path().apply {
    val topY = cy - eh / 2f
    val botY = cy + eh / 2f
    val ctrlX = ew * (0.45f + 0.35f * tension)
    moveTo(cx, botY)
    quadTo(cx - ctrlX, cy, cx, topY)
    quadTo(cx + ctrlX, cy, cx, botY)
    close()
}

/**
 * Applies atmospheric shader pass in Compose using AGSL RuntimeShader on Android 13+ (API 33+)
 * with smooth procedural Compose fallback on API 24-32.
 */
internal fun DrawScope.drawShaderEffectCompose(
    effect: WallpaperShaderEffect,
    intensity: Float,
    accentHex: String,
    w: Float,
    h: Float
) {
    if (effect == WallpaperShaderEffect.NONE || intensity <= 0.01f) return
    val clamped = intensity.coerceIn(0f, 1f)
    val accentCol = parseHexColor(accentHex, Color.Cyan)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val drewAgsl = runCatching {
            val brush = buildAgslShaderBrush(effect, clamped, accentCol, w, h)
            drawRect(brush = brush, size = Size(w, h))
            true
        }.getOrElse { err ->
            Log.w("WallpaperShader", "AGSL shader fallback: ${err.message}")
            false
        }
        if (drewAgsl) return
    }

    drawShaderFallbackCompose(effect, clamped, accentCol, w, h)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildAgslShaderBrush(
    effect: WallpaperShaderEffect,
    intensity: Float,
    accent: Color,
    w: Float,
    h: Float
): ShaderBrush {
    val agslSource = when (effect) {
        WallpaperShaderEffect.CAUSTICS_WATER -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(iResolution, float2(1.0));
                float w1 = sin(uv.x * 16.0 + sin(uv.y * 12.0) * 1.4);
                float w2 = cos(uv.y * 14.0 - cos(uv.x * 11.0) * 1.3);
                float caustic = pow(clamp(0.5 + 0.5 * (w1 * w2), 0.0, 1.0), 4.0);
                float a = caustic * iIntensity * 0.28;
                float3 col = mix(iAccent, float3(1.0, 1.0, 1.0), 0.72);
                return half4(col * a, a);
            }
        """.trimIndent()
        WallpaperShaderEffect.LIQUID_CHROME -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(iResolution, float2(1.0));
                float band = sin((uv.x * 1.4 + uv.y * 0.9) * 10.0 + sin(uv.y * 6.0) * 1.5);
                float ridge = smoothstep(0.45, 0.98, abs(band));
                float a = ridge * iIntensity * 0.24;
                float3 col = mix(iAccent, float3(0.95, 0.98, 1.0), 0.78);
                return half4(col * a, a);
            }
        """.trimIndent()
        WallpaperShaderEffect.HOLO_IRIDESCENT -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(iResolution, float2(1.0));
                float t = uv.x * 5.0 + uv.y * 4.0;
                float3 rainbow = float3(
                    0.5 + 0.5 * sin(t),
                    0.5 + 0.5 * sin(t + 2.1),
                    0.5 + 0.5 * sin(t + 4.2)
                );
                float sheen = smoothstep(0.1, 0.95, 0.5 + 0.5 * sin((uv.x - uv.y) * 9.0));
                float a = sheen * iIntensity * 0.22;
                float3 col = mix(rainbow, iAccent, 0.25);
                return half4(col * a, a);
            }
        """.trimIndent()
        WallpaperShaderEffect.SUNBEAM_RAYS -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(iResolution, float2(1.0));
                float2 d = uv - float2(0.82, 0.08);
                float ang = atan(d.y, d.x);
                float rays = smoothstep(0.25, 0.95, 0.5 + 0.5 * sin(ang * 14.0));
                float fade = clamp(1.0 - length(d) * 0.75, 0.0, 1.0);
                float a = rays * fade * iIntensity * 0.30;
                float3 col = mix(iAccent, float3(1.0, 0.97, 0.85), 0.65);
                return half4(col * a, a);
            }
        """.trimIndent()
        WallpaperShaderEffect.CRT_CHROMATIC -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(iResolution, float2(1.0));
                float dist = length(uv - float2(0.5, 0.5));
                float vig = smoothstep(0.38, 0.85, dist);
                float scan = 0.5 + 0.5 * sin(fragCoord.y * 1.15);
                float3 tint = float3(uv.x, 0.25, 1.0 - uv.x);
                float a = (vig * 0.55 + scan * 0.25) * iIntensity * 0.28;
                return half4(mix(tint, iAccent, 0.35) * a, a);
            }
        """.trimIndent()
        WallpaperShaderEffect.NONE -> """
            uniform float2 iResolution;
            uniform float iIntensity;
            uniform float3 iAccent;
            half4 main(float2 fragCoord) { return half4(0.0); }
        """.trimIndent()
    }
    val runtimeShader = RuntimeShader(agslSource).apply {
        setFloatUniform("iResolution", w.coerceAtLeast(1f), h.coerceAtLeast(1f))
        setFloatUniform("iIntensity", intensity)
        setFloatUniform("iAccent", accent.red, accent.green, accent.blue)
    }
    return ShaderBrush(runtimeShader)
}

private fun DrawScope.drawShaderFallbackCompose(
    effect: WallpaperShaderEffect,
    intensity: Float,
    accent: Color,
    w: Float,
    h: Float
) {
    when (effect) {
        WallpaperShaderEffect.CAUSTICS_WATER -> {
            for (i in 0 until 6) {
                val r = maxOf(w, h) * (0.24f + i * 0.10f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f * intensity),
                    radius = r,
                    center = Offset(w * (0.25f + (i % 3) * 0.26f), h * (0.20f + (i / 3) * 0.45f)),
                    style = Stroke(width = min(w, h) * 0.008f)
                )
            }
        }
        WallpaperShaderEffect.LIQUID_CHROME -> {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.20f * intensity),
                        accent.copy(alpha = 0.14f * intensity),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.16f * intensity)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
        }
        WallpaperShaderEffect.HOLO_IRIDESCENT -> {
            drawRect(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFFFF2A9D).copy(alpha = 0.16f * intensity),
                        Color(0xFF00F5D4).copy(alpha = 0.16f * intensity),
                        Color(0xFFFFD426).copy(alpha = 0.16f * intensity),
                        Color(0xFF8C52FF).copy(alpha = 0.16f * intensity),
                        Color(0xFFFF2A9D).copy(alpha = 0.16f * intensity)
                    ),
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            )
        }
        WallpaperShaderEffect.SUNBEAM_RAYS -> {
            val origin = Offset(w * 0.85f, h * 0.08f)
            for (i in 0 until 7) {
                val p = Path().apply {
                    moveTo(origin.x, origin.y)
                    lineTo(w * (i * 0.16f - 0.1f), h)
                    lineTo(w * (i * 0.16f - 0.02f), h)
                    close()
                }
                drawPath(
                    p,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFF5D6).copy(alpha = 0.18f * intensity), Color.Transparent)
                    )
                )
            }
        }
        WallpaperShaderEffect.CRT_CHROMATIC -> {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, accent.copy(alpha = 0.16f * intensity), Color.Black.copy(alpha = 0.34f * intensity)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.78f
                )
            )
        }
        WallpaperShaderEffect.NONE -> Unit
    }
}

internal fun drawShaderEffectNative(
    canvas: android.graphics.Canvas,
    effect: WallpaperShaderEffect,
    intensity: Float,
    accentHex: String,
    w: Float,
    h: Float
) {
    if (effect == WallpaperShaderEffect.NONE || intensity <= 0.01f) return
    val clamped = intensity.coerceIn(0f, 1f)
    val accentArgb = parseHexColor(accentHex, Color.Cyan).toArgb()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    when (effect) {
        WallpaperShaderEffect.CAUSTICS_WATER -> {
            p.style = Paint.Style.STROKE
            p.strokeWidth = min(w, h) * 0.008f
            p.color = android.graphics.Color.argb((0.10f * clamped * 255).toInt().coerceIn(4, 90), 255, 255, 255)
            for (i in 0 until 6) {
                val r = maxOf(w, h) * (0.24f + i * 0.10f)
                canvas.drawCircle(w * (0.25f + (i % 3) * 0.26f), h * (0.20f + (i / 3) * 0.45f), r, p)
            }
        }
        WallpaperShaderEffect.LIQUID_CHROME -> {
            val a1 = (0.20f * clamped * 255).toInt().coerceIn(5, 110)
            val a2 = (0.14f * clamped * 255).toInt().coerceIn(5, 90)
            p.shader = android.graphics.LinearGradient(
                0f, 0f, w, h,
                intArrayOf(
                    0x00000000,
                    (a1 shl 24) or 0xFFFFFF,
                    (a2 shl 24) or (accentArgb and 0xFFFFFF),
                    0x00000000,
                    (a1 shl 24) or 0xFFFFFF
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, p)
        }
        WallpaperShaderEffect.HOLO_IRIDESCENT -> {
            val a = (0.16f * clamped * 255).toInt().coerceIn(5, 95)
            p.shader = android.graphics.SweepGradient(
                w * 0.5f, h * 0.5f,
                intArrayOf(
                    (a shl 24) or 0xFF2A9D,
                    (a shl 24) or 0x00F5D4,
                    (a shl 24) or 0xFFD426,
                    (a shl 24) or 0x8C52FF,
                    (a shl 24) or 0xFF2A9D
                ),
                null
            )
            canvas.drawRect(0f, 0f, w, h, p)
        }
        WallpaperShaderEffect.SUNBEAM_RAYS -> {
            val ox = w * 0.85f
            val oy = h * 0.08f
            val a = (0.18f * clamped * 255).toInt().coerceIn(5, 95)
            p.shader = android.graphics.LinearGradient(ox, oy, w * 0.3f, h, (a shl 24) or 0xFFF5D6, 0x00000000, android.graphics.Shader.TileMode.CLAMP)
            for (i in 0 until 7) {
                val path = android.graphics.Path().apply {
                    moveTo(ox, oy)
                    lineTo(w * (i * 0.16f - 0.1f), h)
                    lineTo(w * (i * 0.16f - 0.02f), h)
                    close()
                }
                canvas.drawPath(path, p)
            }
        }
        WallpaperShaderEffect.CRT_CHROMATIC -> {
            val aEdge = (0.34f * clamped * 255).toInt().coerceIn(10, 140)
            val aAccent = (0.16f * clamped * 255).toInt().coerceIn(5, 90)
            p.shader = android.graphics.RadialGradient(
                w * 0.5f, h * 0.5f, maxOf(w, h) * 0.78f,
                intArrayOf(0x00000000, (aAccent shl 24) or (accentArgb and 0xFFFFFF), (aEdge shl 24)),
                floatArrayOf(0.45f, 0.82f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, p)
        }
        WallpaperShaderEffect.NONE -> Unit
    }
}
