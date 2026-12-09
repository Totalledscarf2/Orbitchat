package com.example.atelier

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.customization.GlobalVisualConfig
import com.example.customization.VisualMaterialType
import com.example.customization.angledLinearBrush
import kotlin.math.cos
import kotlin.math.sin

fun AestheticFrameStyle.extraTopPaddingDp(compact: Boolean = false): Dp = when (this) {
    AestheticFrameStyle.RETRO_OS_BEVEL -> if (compact) 22.dp else 28.dp
    AestheticFrameStyle.LOMO_FILM_STRIP -> if (compact) 11.dp else 15.dp
    AestheticFrameStyle.GLITTER_Y2K_BLING -> if (compact) 4.dp else 6.dp
    AestheticFrameStyle.KITSCH_DINER_CHROME -> if (compact) 3.dp else 5.dp
    else -> 0.dp
}

fun AestheticFrameStyle.extraBottomPaddingDp(compact: Boolean = false): Dp = when (this) {
    AestheticFrameStyle.KITSCH_DINER_CHROME -> if (compact) 8.dp else 11.dp
    AestheticFrameStyle.LOMO_FILM_STRIP -> if (compact) 11.dp else 15.dp
    AestheticFrameStyle.GLITTER_Y2K_BLING -> if (compact) 3.dp else 4.dp
    else -> 0.dp
}

fun AestheticFrameStyle.effectiveHardShadowDp(baseShadowDp: Int): Int = when (this) {
    AestheticFrameStyle.BRUTALIST_INK_BLOCK -> maxOf(baseShadowDp, 5)
    AestheticFrameStyle.METRO_VECTOR_POP -> maxOf(baseShadowDp, 4)
    AestheticFrameStyle.KITSCH_DINER_CHROME -> maxOf(baseShadowDp, 3)
    AestheticFrameStyle.RETRO_OS_BEVEL -> maxOf(baseShadowDp, 3)
    else -> baseShadowDp
}

fun DrawScope.drawAestheticFrameSurface(
    frameStyle: AestheticFrameStyle,
    colors: AestheticColorTokens,
    global: GlobalVisualConfig,
    accent: Color,
    compact: Boolean = false
) {
    val w = size.width
    val h = size.height

    // 1. Base material fill
    when {
        frameStyle == AestheticFrameStyle.BRUTALIST_INK_BLOCK -> {
            drawRect(colors.surfaceOpaque)
        }
        frameStyle == AestheticFrameStyle.KITSCH_DINER_CHROME || global.materialType == VisualMaterialType.CHROME_METAL -> {
            val sheen = (0.28f + 0.48f * global.specularStrength).coerceIn(0.24f, 0.85f)
            drawRect(
                Brush.linearGradient(
                    colors = listOf(
                        colors.surfaceElevated,
                        Color.White.copy(alpha = sheen * if (colors.isDark) 0.24f else 0.90f),
                        colors.surfaceOpaque,
                        colors.surfaceElevated.copy(alpha = 0.96f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
        }
        frameStyle == AestheticFrameStyle.AERO_AQUA_GLASS || global.materialType == VisualMaterialType.ACRYLIC_GLOSS -> {
            drawRect(
                Brush.verticalGradient(
                    listOf(
                        colors.surfaceElevated.copy(alpha = (global.surfaceAlpha + 0.08f).coerceAtMost(0.98f)),
                        colors.surface
                    )
                )
            )
        }
        global.cardGradient.enabled && global.materialType != VisualMaterialType.SOLID_MATTE -> {
            drawRect(angledLinearBrush(global.cardGradient, w, h, colors.surface, colors.surfaceElevated))
        }
        global.materialType == VisualMaterialType.FROSTED_GLASS -> {
            val tint = if (colors.isDark) Color.White.copy(alpha = 0.16f * global.blurTintStrength) else Color.White.copy(alpha = 0.90f)
            drawRect(Brush.verticalGradient(listOf(tint, colors.surface)))
        }
        else -> drawRect(colors.surface)
    }

    // 2. Ambient accent glow when applicable
    if (global.glowIntensity > 0.08f && (global.materialType == VisualMaterialType.NEON_WIRE || frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL || frameStyle == AestheticFrameStyle.GLITTER_Y2K_BLING)) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.20f * global.glowIntensity), Color.Transparent),
                center = Offset(w * 0.15f, h * 0.22f),
                radius = maxOf(w, h) * 0.85f
            )
        )
    }

    // 3. Structural Physical Frame Chrome
    when (frameStyle) {
        AestheticFrameStyle.CLEAN -> {
            if (global.specularStrength > 0.2f && global.materialType != VisualMaterialType.SOLID_MATTE) {
                drawLine(
                    color = Color.White.copy(alpha = 0.35f * global.specularStrength),
                    start = Offset(0f, 1.dp.toPx()),
                    end = Offset(w, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        AestheticFrameStyle.AERO_AQUA_GLASS -> {
            // Iconic 2000s Aqua / Vista glass specular top dome + glowing rim + water orbs
            val dome = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.36f)
                quadraticTo(w * 0.5f, h * 0.52f, 0f, h * 0.32f)
                close()
            }
            drawPath(
                dome,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.56f), Color.White.copy(alpha = 0.08f))
                )
            )
            // Top luminous glass meniscus highlight
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.92f), accent.copy(alpha = 0.65f), Color.White.copy(alpha = 0.35f))
                ),
                start = Offset(0f, 2.dp.toPx()),
                end = Offset(w, 2.dp.toPx()),
                strokeWidth = 2.2.dp.toPx()
            )
            // Inner aqua caustic rim aligned to dynamic shape
            if (!global.cutCorners && global.cardCornerDp >= 6) {
                val r = (global.cardCornerDp - 3).coerceAtLeast(3).dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), (h - 6.dp.toPx()).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            // Floating crystal droplet orb in corner
            val r1 = (minOf(w, h) * 0.14f).coerceIn(10f, 34f)
            val c1 = Offset(w - r1 * 1.2f, r1 * 1.1f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.78f), accent.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(c1.x - r1 * 0.32f, c1.y - r1 * 0.32f),
                    radius = r1 * 1.3f
                ),
                radius = r1,
                center = c1
            )
            drawCircle(Color.White.copy(alpha = 0.70f), r1, c1, style = Stroke(1.3f))
            drawCircle(Color.White.copy(alpha = 0.55f), r1 * 0.38f, Offset(c1.x - r1 * 1.35f, c1.y + r1 * 0.65f), style = Stroke(1f))
        }

        AestheticFrameStyle.METRO_VECTOR_POP -> {
            // Bold Frutiger Metro rainbow vector swooshes + concentric pop target rings + corner halftone
            val ribbon = Path().apply {
                moveTo(w * 0.44f, 0f)
                quadraticTo(w * 0.72f, h * 0.26f, w, h * 0.14f)
                lineTo(w, h * 0.28f)
                quadraticTo(w * 0.68f, h * 0.38f, w * 0.30f, 0f)
                close()
            }
            drawPath(
                ribbon,
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFFC700).copy(alpha = 0.42f),
                        colors.secondary.copy(alpha = 0.38f),
                        accent.copy(alpha = 0.34f)
                    )
                )
            )
            val cx = w - 22.dp.toPx()
            val cy = 20.dp.toPx()
            drawCircle(colors.secondary.copy(alpha = 0.55f), 12.dp.toPx(), Offset(cx, cy), style = Stroke(2.4.dp.toPx()))
            drawCircle(Color(0xFFFFC700).copy(alpha = 0.65f), 7.dp.toPx(), Offset(cx, cy), style = Stroke(2.dp.toPx()))
            drawCircle(accent.copy(alpha = 0.75f), 3.dp.toPx(), Offset(cx, cy))
            drawFourPointStar(Offset(w - 44.dp.toPx(), 15.dp.toPx()), 6.5.dp.toPx(), Color.White.copy(alpha = 0.92f))
        }

        AestheticFrameStyle.KITSCH_DINER_CHROME -> {
            // Metallic brushed inner bezel aligned to dynamic shape
            if (!global.cutCorners && global.cardCornerDp >= 6) {
                val inset = 3.5.dp.toPx()
                val r = (global.cardCornerDp - 3).coerceAtLeast(3).dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.9f), colors.border.copy(alpha = 0.55f), Color.White.copy(alpha = 0.8f))
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size((w - inset * 2).coerceAtLeast(1f), (h - inset * 2).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            // Bottom 2-row classic 1950s diner checkerboard strip
            val checkH = if (compact) 7.dp.toPx() else 10.dp.toPx()
            val rowH = checkH / 2f
            val cellW = 10.dp.toPx()
            var cx = 0f
            var col = 0
            while (cx < w) {
                drawRect(
                    color = if (col % 2 == 0) colors.border else Color.White,
                    topLeft = Offset(cx, h - checkH),
                    size = Size(cellW, rowH)
                )
                drawRect(
                    color = if (col % 2 == 1) colors.border else Color.White,
                    topLeft = Offset(cx, h - rowH),
                    size = Size(cellW, rowH)
                )
                cx += cellW
                col++
            }
            // Atomic Sputnik Starburst pin
            val sx = w - 20.dp.toPx()
            val sy = 20.dp.toPx()
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val len = if (i % 2 == 0) 11.dp.toPx() else 6.dp.toPx()
                drawLine(
                    accent.copy(alpha = 0.78f),
                    Offset(sx, sy),
                    Offset(sx + (cos(a) * len).toFloat(), sy + (sin(a) * len).toFloat()),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawCircle(colors.tertiary.copy(alpha = 0.90f), 3.4.dp.toPx(), Offset(sx, sy))
        }

        AestheticFrameStyle.GLITTER_Y2K_BLING -> {
            // Holographic confetti edge flecks + 4-point diamond stars without nested rectangular frame clutter
            val palette = listOf(colors.primary, colors.secondary, Color.White, colors.tertiary)
            for (i in 0..18) {
                val gx = ((i * 71 + 19) % 97) / 97f * w
                val gy = if (i % 2 == 0) 7.dp.toPx() + (i % 3) * 2.5.dp.toPx() else h - 7.dp.toPx() - (i % 3) * 2.5.dp.toPx()
                drawCircle(
                    color = palette[i % palette.size].copy(alpha = 0.78f),
                    radius = if (i % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                    center = Offset(gx, gy)
                )
            }
            drawFourPointStar(Offset(w - 18.dp.toPx(), 16.dp.toPx()), 10.dp.toPx(), Color.White.copy(alpha = 0.92f))
            drawFourPointStar(Offset(w - 34.dp.toPx(), 26.dp.toPx()), 5.5.dp.toPx(), colors.secondary.copy(alpha = 0.90f))
            drawFourPointStar(Offset(16.dp.toPx(), h - 14.dp.toPx()), 7.dp.toPx(), colors.primary.copy(alpha = 0.85f))
        }

        AestheticFrameStyle.LOMO_FILM_STRIP -> {
            // Warm analog light leak wash + authentic top & bottom 35mm darkroom sprocket strips
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.28f), colors.secondary.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(w * 0.96f, h * 0.16f),
                    radius = maxOf(w, h) * 0.45f
                ),
                radius = maxOf(w, h) * 0.45f,
                center = Offset(w * 0.96f, h * 0.16f)
            )
            val barH = if (compact) 11.dp.toPx() else 15.dp.toPx()
            val filmBlack = Color(0xFF0A0908).copy(alpha = 0.92f)
            val holeColor = Color(0xFFF3E7D4).copy(alpha = 0.78f)
            drawRect(filmBlack, Offset(0f, 0f), Size(w, barH))
            drawRect(filmBlack, Offset(0f, h - barH), Size(w, barH))

            val holeW = if (compact) 6.5.dp.toPx() else 8.dp.toPx()
            val holeH = if (compact) 5.dp.toPx() else 6.5.dp.toPx()
            val step = if (compact) 15.dp.toPx() else 18.dp.toPx()
            var fx = 8.dp.toPx()
            while (fx < w - holeW) {
                drawRoundRect(
                    color = holeColor,
                    topLeft = Offset(fx, (barH - holeH) / 2f),
                    size = Size(holeW, holeH),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
                drawRoundRect(
                    color = holeColor,
                    topLeft = Offset(fx, h - barH + (barH - holeH) / 2f),
                    size = Size(holeW, holeH),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
                fx += step
            }
            // Thin film gate orange hairline
            drawLine(colors.primary.copy(alpha = 0.45f), Offset(0f, barH), Offset(w, barH), 1.dp.toPx())
            drawLine(colors.primary.copy(alpha = 0.45f), Offset(0f, h - barH), Offset(w, h - barH), 1.dp.toPx())
        }

        AestheticFrameStyle.RETRO_OS_BEVEL -> {
            // Classic Win95 / Vaporwave 3D raised bevel window + full title bar + [ _ ][ □ ][ × ] controls
            val titleH = if (compact) 21.dp.toPx() else 26.dp.toPx()
            val pad = 2.dp.toPx()
            // Top gradient title bar
            drawRect(
                brush = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.92f), colors.secondary.copy(alpha = 0.86f))),
                topLeft = Offset(pad, pad),
                size = Size((w - pad * 2).coerceAtLeast(1f), titleH - pad)
            )
            drawLine(
                color = colors.border,
                start = Offset(0f, titleH),
                end = Offset(w, titleH),
                strokeWidth = 1.5.dp.toPx()
            )
            // 3D raised [ _ ] [ □ ] [ × ] window control buttons
            val btnSize = if (compact) 13.dp.toPx() else 15.dp.toPx()
            val btnY = pad + ((titleH - pad - btnSize) / 2f)
            val gap = 3.dp.toPx()
            val btnFace = if (colors.isDark) Color(0xFF282046) else Color(0xFFD9D6CE)
            val glyphCol = if (colors.isDark) Color.White else Color(0xFF141414)
            listOf(0, 1, 2).forEach { idx ->
                val bx = w - pad - 4.dp.toPx() - (3 - idx) * (btnSize + gap)
                drawRect(btnFace, Offset(bx, btnY), Size(btnSize, btnSize))
                // Raised light top/left, dark bottom/right
                drawLine(Color.White.copy(alpha = 0.85f), Offset(bx, btnY), Offset(bx + btnSize, btnY), 1.2.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.85f), Offset(bx, btnY), Offset(bx, btnY + btnSize), 1.2.dp.toPx())
                drawLine(Color.Black.copy(alpha = 0.65f), Offset(bx, btnY + btnSize), Offset(bx + btnSize, btnY + btnSize), 1.2.dp.toPx())
                drawLine(Color.Black.copy(alpha = 0.65f), Offset(bx + btnSize, btnY), Offset(bx + btnSize, btnY + btnSize), 1.2.dp.toPx())
                when (idx) {
                    0 -> drawLine(
                        glyphCol,
                        Offset(bx + btnSize * 0.26f, btnY + btnSize * 0.72f),
                        Offset(bx + btnSize * 0.74f, btnY + btnSize * 0.72f),
                        1.4.dp.toPx()
                    )
                    1 -> drawRect(
                        glyphCol,
                        Offset(bx + btnSize * 0.25f, btnY + btnSize * 0.26f),
                        Size(btnSize * 0.50f, btnSize * 0.48f),
                        style = Stroke(1.3.dp.toPx())
                    )
                    else -> {
                        drawLine(
                            glyphCol,
                            Offset(bx + btnSize * 0.28f, btnY + btnSize * 0.28f),
                            Offset(bx + btnSize * 0.72f, btnY + btnSize * 0.72f),
                            1.4.dp.toPx()
                        )
                        drawLine(
                            glyphCol,
                            Offset(bx + btnSize * 0.72f, btnY + btnSize * 0.28f),
                            Offset(bx + btnSize * 0.28f, btnY + btnSize * 0.72f),
                            1.4.dp.toPx()
                        )
                    }
                }
            }
            // Outer 3D raised bevel highlight (top/left) & shadow (bottom/right)
            val bevelW = 1.6.dp.toPx()
            drawLine(Color.White.copy(alpha = if (colors.isDark) 0.42f else 0.88f), Offset(0f, 0f), Offset(w, 0f), bevelW)
            drawLine(Color.White.copy(alpha = if (colors.isDark) 0.42f else 0.88f), Offset(0f, 0f), Offset(0f, h), bevelW)
            drawLine(Color.Black.copy(alpha = 0.55f), Offset(0f, h - 1f), Offset(w, h - 1f), bevelW)
            drawLine(Color.Black.copy(alpha = 0.55f), Offset(w - 1f, 0f), Offset(w - 1f, h), bevelW)
            // Subtle CRT scanlines inside window body
            var sy = titleH + 5.dp.toPx()
            while (sy < h) {
                drawLine(Color.White.copy(alpha = 0.035f), Offset(0f, sy), Offset(w, sy), 1f)
                sy += 5.dp.toPx()
            }
        }

        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> {
            // Sharp architectural corner index ticks
            val tick = 9.dp.toPx()
            drawLine(accent, Offset(0f, tick), Offset(tick, 0f), 2.dp.toPx())
            drawRect(accent, Offset(w - 7.dp.toPx(), h - 7.dp.toPx()), Size(7.dp.toPx(), 7.dp.toPx()))
        }
    }
}

fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.24f, center.y - radius * 0.24f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * 0.24f, center.y + radius * 0.24f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.24f, center.y + radius * 0.24f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * 0.24f, center.y - radius * 0.24f)
        close()
    }
    drawPath(path, color = color)
}

fun Modifier.aestheticBorderStroke(
    frameStyle: AestheticFrameStyle,
    colors: AestheticColorTokens,
    global: GlobalVisualConfig,
    accent: Color,
    shape: Shape
): Modifier {
    val stroke = when (frameStyle) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> BorderStroke(2.4.dp, colors.border)
        AestheticFrameStyle.RETRO_OS_BEVEL -> BorderStroke(1.8.dp, colors.border)
        AestheticFrameStyle.METRO_VECTOR_POP -> BorderStroke(2.dp, colors.border)
        AestheticFrameStyle.KITSCH_DINER_CHROME -> BorderStroke(2.dp, accent.copy(alpha = 0.72f))
        AestheticFrameStyle.GLITTER_Y2K_BLING -> BorderStroke(
            1.8.dp,
            Brush.linearGradient(listOf(colors.primary, colors.secondary, colors.tertiary))
        )
        AestheticFrameStyle.AERO_AQUA_GLASS -> BorderStroke(
            1.4.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), accent.copy(alpha = 0.55f)))
        )
        AestheticFrameStyle.LOMO_FILM_STRIP -> BorderStroke(1.4.dp, colors.border.copy(alpha = 0.85f))
        AestheticFrameStyle.CLEAN -> {
            val w = global.borderWidthDp
            if (w <= 0f || global.borderAlpha <= 0f) null
            else {
                val col = when {
                    global.materialType == VisualMaterialType.FROSTED_GLASS && colors.isDark ->
                        Color.White.copy(alpha = global.borderAlpha.coerceIn(0.10f, 0.9f))
                    else -> colors.border.copy(alpha = global.borderAlpha)
                }
                BorderStroke(w.dp, col)
            }
        }
    }
    return if (stroke != null) border(stroke, shape) else this
}

@Composable
fun AestheticFrameBarLabel(
    frameStyle: AestheticFrameStyle,
    label: String?,
    colors: AestheticColorTokens,
    compact: Boolean = false
) {
    if (frameStyle != AestheticFrameStyle.RETRO_OS_BEVEL || label.isNullOrBlank()) return
    val barHeight = if (compact) 21.dp else 26.dp
    val rightInset = if (compact) 54.dp else 64.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeight)
            .padding(start = 8.dp, end = rightInset),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 9.sp else 10.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
