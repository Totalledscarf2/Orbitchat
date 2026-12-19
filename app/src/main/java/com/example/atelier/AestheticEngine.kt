package com.example.atelier

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.drawWithContent
import kotlin.math.cos
import kotlin.math.sin
import com.example.R
import com.example.customization.LocalOrbitProfile
import com.example.customization.VisualMaterialType
import com.example.customization.angledLinearBrush

val LocalOrbitAesthetic = staticCompositionLocalOf { AestheticCatalog.frutigerAero }

fun OrbitFontChoice.toFontFamily(): FontFamily = when (this) {
    OrbitFontChoice.SPACE_GROTESK -> FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
    OrbitFontChoice.PLUS_JAKARTA_SANS -> FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
    OrbitFontChoice.JETBRAINS_MONO -> FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
    OrbitFontChoice.PLAYFAIR_DISPLAY -> FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
    OrbitFontChoice.SYNE -> FontFamily(Font(R.font.syne, FontWeight.Normal))
    OrbitFontChoice.OUTFIT -> FontFamily(Font(R.font.outfit, FontWeight.Normal))
    OrbitFontChoice.FREDOKA -> FontFamily(Font(R.font.fredoka, FontWeight.Normal))
    OrbitFontChoice.COURIER_PRIME -> FontFamily(Font(R.font.courier_prime, FontWeight.Normal))
    OrbitFontChoice.SILKSCREEN -> FontFamily(Font(R.font.silkscreen, FontWeight.Normal))
    OrbitFontChoice.RIGHTEOUS -> FontFamily(Font(R.font.righteous, FontWeight.Normal))
    OrbitFontChoice.CHAKRA_PETCH -> FontFamily(Font(R.font.chakra_petch, FontWeight.Normal))
    OrbitFontChoice.DM_SERIF_DISPLAY -> FontFamily(Font(R.font.dm_serif_display, FontWeight.Normal))
    OrbitFontChoice.BUNGEE -> FontFamily(Font(R.font.bungee, FontWeight.Normal))
    OrbitFontChoice.ORBITRON -> FontFamily(Font(R.font.orbitron, FontWeight.Normal))
}

fun resolveAestheticDrawableRes(key: String): Int = when (key) {
    "img_atelier_frutiger_aero", "img_atelier_frutiger_aero_1796672918019" -> R.drawable.img_atelier_frutiger_aero_1796672918019
    "img_atelier_frutiger_metro", "img_atelier_frutiger_metro_pop", "img_atelier_frutiger_metro_pop_1796673404008" -> R.drawable.img_atelier_frutiger_metro_pop_1796673404008
    "img_atelier_american_kitsch", "img_atelier_american_kitsch_1796672919400" -> R.drawable.img_atelier_american_kitsch_1796672919400
    "img_atelier_glitter_graphics", "img_atelier_glitter_graphics_1796672919426" -> R.drawable.img_atelier_glitter_graphics_1796672919426
    "img_atelier_lomo", "img_atelier_lomo_1796672920734" -> R.drawable.img_atelier_lomo_1796672920734
    "img_atelier_vaporwave", "img_atelier_vaporwave_1796672919807" -> R.drawable.img_atelier_vaporwave_1796672919807
    "img_atelier_four_colors", "img_atelier_four_colors_1796836696822" -> R.drawable.img_atelier_four_colors_1796836696822
    "img_atelier_lumen_synth" -> R.drawable.img_atelier_lumen_synth
    "img_orbit_hero" -> R.drawable.img_orbit_hero
    else -> 0
}

fun AestheticPackage.cardShape(): CornerBasedShape =
    if (shapes.cutCorners) CutCornerShape(shapes.cardCornerDp.dp)
    else RoundedCornerShape(shapes.cardCornerDp.dp)

fun AestheticPackage.buttonShape(): CornerBasedShape =
    if (shapes.cutCorners) CutCornerShape(shapes.buttonCornerDp.dp)
    else RoundedCornerShape(shapes.buttonCornerDp.dp)

fun AestheticPackage.chipShape(): CornerBasedShape =
    if (shapes.cutCorners) CutCornerShape(shapes.chipCornerDp.dp)
    else RoundedCornerShape(shapes.chipCornerDp.dp)

@Composable
fun OrbitThemeRoot(
    aesthetic: AestheticPackage,
    content: @Composable () -> Unit
) {
    val profile = LocalOrbitProfile.current
    val g = profile.global
    val c = aesthetic.colors
    val speedMs = if (g.enableDecorAnimations) (320 / g.animationSpeedMultiplier.coerceIn(0.3f, 2f)).toInt().coerceIn(80, 900) else 0
    val animBg by animateColorAsState(c.background, tween(speedMs), label = "bg")
    val animSurface by animateColorAsState(c.surfaceOpaque, tween(speedMs), label = "surface")
    val animPrimary by animateColorAsState(c.primary, tween(speedMs), label = "primary")
    val animSecondary by animateColorAsState(c.secondary, tween(speedMs), label = "secondary")
    val animTertiary by animateColorAsState(c.tertiary, tween(speedMs), label = "tertiary")
    val animElevated by animateColorAsState(c.surfaceElevated, tween(speedMs), label = "elevated")
    val animOutline by animateColorAsState(c.border, tween(speedMs), label = "outline")

    val colorScheme = if (c.isDark) {
        darkColorScheme(
            primary = animPrimary,
            onPrimary = c.onPrimary,
            secondary = animSecondary,
            onSecondary = c.onPrimary,
            tertiary = animTertiary,
            background = animBg,
            onBackground = c.textPrimary,
            surface = animSurface,
            onSurface = c.textPrimary,
            surfaceVariant = animElevated,
            onSurfaceVariant = c.textSecondary,
            outline = animOutline,
            error = Color(0xFFFB7185),
            onError = Color(0xFF28050E)
        )
    } else {
        lightColorScheme(
            primary = animPrimary,
            onPrimary = c.onPrimary,
            secondary = animSecondary,
            onSecondary = c.onPrimary,
            tertiary = animTertiary,
            background = animBg,
            onBackground = c.textPrimary,
            surface = animSurface,
            onSurface = c.textPrimary,
            surfaceVariant = animElevated,
            onSurfaceVariant = c.textSecondary,
            outline = animOutline,
            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }

    val displayFamily = aesthetic.typography.displayFont.toFontFamily()
    val bodyFamily = aesthetic.typography.bodyFont.toFontFamily()
    val monoFamily = aesthetic.typography.monoFont.toFontFamily()
    val ls = aesthetic.typography.displayLetterSpacingSp.sp
    val fs = g.fontScale.coerceIn(0.8f, 1.35f)
    val dm = g.displayScaleMultiplier.coerceIn(0.90f, 1.45f)
    val dispW = FontWeight(g.displayWeight.coerceIn(300, 900))
    val bodyW = FontWeight(g.bodyWeight.coerceIn(300, 800))

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = dispW,
            fontSize = (30f * fs * dm).sp,
            lineHeight = (36f * fs * dm).sp,
            letterSpacing = ls
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = dispW,
            fontSize = (24f * fs * dm).sp,
            lineHeight = (30f * fs * dm).sp,
            letterSpacing = ls
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = dispW,
            fontSize = (20f * fs * dm).sp,
            lineHeight = (26f * fs * dm).sp,
            letterSpacing = ls
        ),
        titleMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = dispW,
            fontSize = (16f * fs * dm.coerceAtMost(1.22f)).sp,
            lineHeight = (22f * fs * dm.coerceAtMost(1.22f)).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = bodyW,
            fontSize = (15f * fs).sp,
            lineHeight = (22f * fs).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = bodyW,
            fontSize = (13f * fs).sp,
            lineHeight = (19f * fs).sp
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * fs).sp,
            lineHeight = (14f * fs).sp,
            letterSpacing = 0.6.sp
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (10f * fs).sp,
            lineHeight = (12f * fs).sp,
            letterSpacing = 0.5.sp
        )
    )

    val shapes = Shapes(
        small = aesthetic.chipShape(),
        medium = aesthetic.buttonShape(),
        large = aesthetic.cardShape()
    )

    CompositionLocalProvider(LocalOrbitAesthetic provides aesthetic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun OrbitAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(c.background, c.backgroundSecondary, c.background)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            when (aes.backgroundPattern) {
                BackgroundPattern.STARFIELD_ORBIT -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.primary.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(w * 0.82f, h * 0.14f),
                            radius = w * 0.7f
                        ),
                        radius = w * 0.7f,
                        center = Offset(w * 0.82f, h * 0.14f)
                    )
                    drawCircle(
                        color = c.border.copy(alpha = 0.35f),
                        radius = w * 0.56f,
                        center = Offset(w * 0.5f, h * 0.22f),
                        style = Stroke(width = 1.5f)
                    )
                    drawCircle(
                        color = c.secondary.copy(alpha = 0.18f),
                        radius = w * 0.42f,
                        center = Offset(w * 0.5f, h * 0.22f),
                        style = Stroke(width = 1f)
                    )
                }

                BackgroundPattern.METRO_VECTOR_SWOOSH -> {
                    val rainbowGold = Path().apply {
                        moveTo(0f, h * 0.24f)
                        quadraticTo(w * 0.45f, h * 0.02f, w, h * 0.18f)
                        lineTo(w, h * 0.30f)
                        quadraticTo(w * 0.45f, h * 0.14f, 0f, h * 0.36f)
                        close()
                    }
                    drawPath(
                        path = rainbowGold,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFFC700).copy(alpha = 0.28f), c.secondary.copy(alpha = 0.26f), c.primary.copy(alpha = 0.24f))
                        )
                    )
                    val lowerSwoosh = Path().apply {
                        moveTo(w * 0.15f, h * 0.85f)
                        quadraticTo(w * 0.60f, h * 0.62f, w, h * 0.72f)
                        lineTo(w, h * 0.84f)
                        quadraticTo(w * 0.60f, h * 0.76f, w * 0.22f, h)
                        close()
                    }
                    drawPath(
                        path = lowerSwoosh,
                        brush = Brush.horizontalGradient(
                            colors = listOf(c.tertiary.copy(alpha = 0.25f), c.primary.copy(alpha = 0.24f))
                        )
                    )
                    listOf(c.secondary, Color(0xFFFFC700), c.primary, c.tertiary).forEachIndexed { idx, col ->
                        drawCircle(
                            color = col.copy(alpha = 0.24f),
                            radius = w * (0.24f - idx * 0.045f),
                            center = Offset(w * 0.86f, h * 0.18f),
                            style = Stroke(width = 4f)
                        )
                    }
                }

                BackgroundPattern.SYNTH_GRID_HORIZON -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.primary.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(w * 0.5f, h * 0.24f),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(w * 0.5f, h * 0.24f)
                    )
                    val horizonY = h * 0.62f
                    for (i in 0..8) {
                        val t = i / 8f
                        val y = horizonY + (h - horizonY) * (t * t)
                        drawLine(
                            color = c.primary.copy(alpha = 0.18f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.2f
                        )
                    }
                    for (i in -4..4) {
                        drawLine(
                            color = c.secondary.copy(alpha = 0.14f),
                            start = Offset(w * 0.5f + i * 28f, horizonY),
                            end = Offset(w * 0.5f + i * 190f, h),
                            strokeWidth = 1f
                        )
                    }
                }

                BackgroundPattern.DOT_MATRIX -> {
                    val step = 36f
                    var x = 18f
                    while (x < w) {
                        var y = 18f
                        while (y < h) {
                            drawCircle(
                                color = c.border.copy(alpha = 0.22f),
                                radius = 1.8f,
                                center = Offset(x, y)
                            )
                            y += step
                        }
                        x += step
                    }
                }

                BackgroundPattern.EDITORIAL_PAPER_GRAIN -> {
                    drawLine(
                        color = c.border.copy(alpha = 0.4f),
                        start = Offset(32f, 0f),
                        end = Offset(32f, h),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = c.border.copy(alpha = 0.25f),
                        start = Offset(0f, h * 0.16f),
                        end = Offset(w, h * 0.16f),
                        strokeWidth = 1f
                    )
                }

                BackgroundPattern.FRUTIGER_AERO_BUBBLES -> {
                    // Sunlit sky bokeh + green meadow horizon wave + translucent water bubbles
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(w * 0.78f, h * 0.14f),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * 0.78f, h * 0.14f)
                    )
                    val hill = Path().apply {
                        moveTo(0f, h * 0.78f)
                        quadraticTo(w * 0.35f, h * 0.66f, w, h * 0.80f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        hill,
                        brush = Brush.verticalGradient(
                            listOf(c.secondary.copy(alpha = 0.28f), c.secondary.copy(alpha = 0.08f))
                        )
                    )
                    listOf(
                        Triple(w * 0.18f, h * 0.22f, w * 0.08f),
                        Triple(w * 0.82f, h * 0.32f, w * 0.11f),
                        Triple(w * 0.66f, h * 0.72f, w * 0.07f),
                        Triple(w * 0.30f, h * 0.84f, w * 0.055f)
                    ).forEach { (bx, by, br) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.35f), c.primary.copy(alpha = 0.12f)),
                                center = Offset(bx - br * 0.3f, by - br * 0.3f),
                                radius = br * 1.4f
                            ),
                            radius = br,
                            center = Offset(bx, by)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = br,
                            center = Offset(bx, by),
                            style = Stroke(width = 1.4f)
                        )
                    }
                }

                BackgroundPattern.ATOMIC_STARBURST -> {
                    // Mid-century 1950s atomic starbursts & boomerang sweep
                    val boomerang = Path().apply {
                        moveTo(w * 0.05f, h * 0.16f)
                        quadraticTo(w * 0.34f, h * 0.06f, w * 0.88f, h * 0.26f)
                        quadraticTo(w * 0.36f, h * 0.16f, w * 0.05f, h * 0.16f)
                        close()
                    }
                    drawPath(boomerang, color = c.secondary.copy(alpha = 0.22f))
                    listOf(Triple(w * 0.82f, h * 0.18f, w * 0.09f), Triple(w * 0.16f, h * 0.78f, w * 0.07f)).forEach { (sx, sy, sr) ->
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0)
                            val len = if (i % 2 == 0) sr else sr * 0.55f
                            drawLine(
                                color = c.primary.copy(alpha = 0.28f),
                                start = Offset(sx, sy),
                                end = Offset(sx + (kotlin.math.cos(angle) * len).toFloat(), sy + (kotlin.math.sin(angle) * len).toFloat()),
                                strokeWidth = 2.2f,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(c.tertiary.copy(alpha = 0.45f), 4f, Offset(sx, sy))
                    }
                }

                BackgroundPattern.GLITTER_SPARKLES -> {
                    // 2000s Blingee / Glitter Graphics 4-point diamond stars & holographic confetti
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.primary.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(w * 0.20f, h * 0.18f),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * 0.20f, h * 0.18f)
                    )
                    listOf(
                        Triple(w * 0.16f, h * 0.16f, 22f),
                        Triple(w * 0.84f, h * 0.22f, 28f),
                        Triple(w * 0.72f, h * 0.68f, 18f),
                        Triple(w * 0.24f, h * 0.82f, 24f),
                        Triple(w * 0.52f, h * 0.44f, 14f)
                    ).forEachIndexed { idx, (sx, sy, r) ->
                        val col = if (idx % 2 == 0) c.primary else c.secondary
                        val star = Path().apply {
                            moveTo(sx, sy - r)
                            lineTo(sx + r * 0.22f, sy - r * 0.22f)
                            lineTo(sx + r, sy)
                            lineTo(sx + r * 0.22f, sy + r * 0.22f)
                            lineTo(sx, sy + r)
                            lineTo(sx - r * 0.22f, sy + r * 0.22f)
                            lineTo(sx - r, sy)
                            lineTo(sx - r * 0.22f, sy - r * 0.22f)
                            close()
                        }
                        drawPath(star, color = col.copy(alpha = 0.55f))
                    }
                }

                BackgroundPattern.LOMO_LIGHT_LEAKS -> {
                    // Analog cross-processed light leaks (burnt amber/coral) & deep peripheral vignette
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.primary.copy(alpha = 0.34f), c.secondary.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(w * 0.96f, h * 0.16f),
                            radius = w * 0.68f
                        ),
                        radius = w * 0.68f,
                        center = Offset(w * 0.96f, h * 0.16f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.tertiary.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(w * 0.08f, h * 0.84f),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * 0.08f, h * 0.84f)
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                            center = Offset(w * 0.5f, h * 0.5f),
                            radius = maxOf(w, h) * 0.72f
                        )
                    )
                }

                BackgroundPattern.FOUR_COLORS_QUADRANTS -> {
                    val splitX = w * 0.5f
                    val splitY = h * 0.48f
                    drawRect(Color(0xFFFFB81C).copy(alpha = 0.18f), Offset(0f, 0f), androidx.compose.ui.geometry.Size(splitX, splitY))
                    drawRect(Color(0xFF00A8E8).copy(alpha = 0.18f), Offset(splitX, 0f), androidx.compose.ui.geometry.Size(w - splitX, splitY))
                    drawRect(Color(0xFFEC3B8F).copy(alpha = 0.18f), Offset(0f, splitY), androidx.compose.ui.geometry.Size(splitX, h - splitY))
                    drawRect(Color(0xFF8CD61C).copy(alpha = 0.18f), Offset(splitX, splitY), androidx.compose.ui.geometry.Size(w - splitX, h - splitY))
                    drawCircle(Color.White.copy(alpha = 0.42f), w * 0.18f, Offset(splitX, splitY), style = Stroke(2.2f))
                    drawLine(c.border.copy(alpha = 0.14f), Offset(splitX, 0f), Offset(splitX, h), 1.4f)
                    drawLine(c.border.copy(alpha = 0.14f), Offset(0f, splitY), Offset(w, splitY), 1.4f)
                }
            }
        }
        content()
    }
}

@Composable
fun OrbitPanel(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    frameLabel: String? = null,
    compactFrame: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val profile = LocalOrbitProfile.current
    val g = profile.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val shape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        else -> aes.cardShape()
    }
    val resolvedAccent = accentColor ?: c.primary
    val shadowOffset = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)
    val interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val speedMs = (140 / g.animationSpeedMultiplier.coerceIn(0.3f, 2f)).toInt().coerceIn(45, 420)
    val pressSpec = when (g.motionStyle) {
        MotionStyle.SPRING_SNAPPY -> spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        MotionStyle.FLUID_GLIDE -> tween<Float>(durationMillis = speedMs)
        MotionStyle.STEPPED_CRISP -> tween<Float>(durationMillis = 45)
    }
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) g.pressBounceScale else 1f,
        animationSpec = pressSpec,
        label = "panel_press"
    )

    Box(modifier = modifier.graphicsLayer { scaleX = pressScale; scaleY = pressScale }) {
        if (shadowOffset > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset.dp, y = shadowOffset.dp)
                    .background(c.border, shape)
            )
        }

        val surfaceMod = Modifier
            .fillMaxWidth()
            .then(if (g.shadowElevationDp > 0 && shadowOffset == 0) Modifier.shadow(g.shadowElevationDp.dp, shape, clip = false) else Modifier)
            .clip(shape)
            .drawBehind {
                drawAestheticFrameSurface(
                    frameStyle = effectiveFrame,
                    colors = c,
                    global = g,
                    accent = resolvedAccent,
                    compact = compactFrame
                )
            }
            .aestheticBorderStroke(
                frameStyle = effectiveFrame,
                colors = c,
                global = g,
                accent = resolvedAccent,
                shape = shape
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            )

        val hasWindowHeaderBar = effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL && !frameLabel.isNullOrBlank()
        val extraTop = if (hasWindowHeaderBar) 0.dp else effectiveFrame.extraTopPaddingDp(compactFrame)
        val extraBottom = effectiveFrame.extraBottomPaddingDp(compactFrame)

        Column(modifier = surfaceMod) {
            if (hasWindowHeaderBar) {
                AestheticFrameBarLabel(
                    frameStyle = effectiveFrame,
                    label = frameLabel,
                    colors = c,
                    compact = compactFrame
                )
            }
            val basePad = if (contentPadding == PaddingValues(16.dp)) {
                PaddingValues(
                    horizontal = (16f * g.densityMultiplier).coerceIn(8f, 28f).dp,
                    vertical = (14f * g.densityMultiplier).coerceIn(8f, 24f).dp
                )
            } else {
                contentPadding
            }
            Column(
                modifier = Modifier
                    .padding(basePad)
                    .padding(top = extraTop, bottom = extraBottom),
                content = content
            )
        }
    }
}

@Composable
fun OrbitDepartmentHeader(
    title: String,
    subtitle: String,
    accent: Color,
    badge: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val displayTitle = when {
        effectiveFrame == AestheticFrameStyle.GLITTER_Y2K_BLING -> "✦ ${title.uppercase()} ✦"
        aes.typography.uppercaseHeaders -> title.uppercase()
        else -> title
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(accent, c.secondary)))
                    .border(1.2.dp, c.border)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "C:\\ORBIT\\${(badge ?: title).uppercase().replace(" ", "_")}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "[ _ ][ □ ][ × ]",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!badge.isNullOrBlank() && effectiveFrame != AestheticFrameStyle.RETRO_OS_BEVEL) {
                    val chipShape = when (effectiveFrame) {
                        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
                        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
                        else -> aes.chipShape()
                    }
                    when (effectiveFrame) {
                        AestheticFrameStyle.LOMO_FILM_STRIP -> {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF100E0C), chipShape)
                                    .border(1.dp, accent.copy(alpha = 0.75f), chipShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "35MM · ${badge.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> {
                            Box(
                                modifier = Modifier
                                    .background(accent, chipShape)
                                    .border(1.5.dp, c.border, chipShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.onPrimary
                                )
                            }
                        }
                        AestheticFrameStyle.GLITTER_Y2K_BLING,
                        AestheticFrameStyle.AERO_AQUA_GLASS,
                        AestheticFrameStyle.KITSCH_DINER_CHROME -> {
                            Box(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.2.dp, accent.copy(alpha = 0.65f), chipShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = badge.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        when (effectiveFrame) {
            AestheticFrameStyle.KITSCH_DINER_CHROME -> {
                Row(modifier = Modifier.fillMaxWidth().height(5.dp)) {
                    repeat(18) { i ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(if (i % 2 == 0) c.border else Color.White)
                        )
                    }
                }
            }
            AestheticFrameStyle.BRUTALIST_INK_BLOCK,
            AestheticFrameStyle.RETRO_OS_BEVEL -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(c.border)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (g.materialType == VisualMaterialType.CHROME_METAL) 2.5.dp else 1.4.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.92f), c.secondary.copy(alpha = 0.50f), c.border.copy(alpha = 0.18f))
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun OrbitActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accent: Color? = null
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val btnColor = accent ?: c.primary
    val btnShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        AestheticFrameStyle.AERO_AQUA_GLASS,
        AestheticFrameStyle.GLITTER_Y2K_BLING -> RoundedCornerShape(999.dp)
        else -> aes.buttonShape()
    }
    val interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val speedMs = (120 / g.animationSpeedMultiplier.coerceIn(0.3f, 2f)).toInt().coerceIn(40, 380)
    val pressScale by animateFloatAsState(
        targetValue = if (enabled && pressed) g.pressBounceScale else 1f,
        animationSpec = when (g.motionStyle) {
            MotionStyle.SPRING_SNAPPY -> spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            MotionStyle.FLUID_GLIDE -> tween(speedMs)
            MotionStyle.STEPPED_CRISP -> tween(40)
        },
        label = "btn_press"
    )
    val shadowOff = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)
    val isGloss = effectiveFrame == AestheticFrameStyle.AERO_AQUA_GLASS ||
        effectiveFrame == AestheticFrameStyle.KITSCH_DINER_CHROME ||
        effectiveFrame == AestheticFrameStyle.GLITTER_Y2K_BLING ||
        g.materialType == VisualMaterialType.ACRYLIC_GLOSS ||
        g.materialType == VisualMaterialType.CHROME_METAL

    Box(
        modifier = modifier.graphicsLayer { scaleX = pressScale; scaleY = pressScale },
        propagateMinConstraints = true
    ) {
        if (shadowOff > 0 && enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOff.dp, y = shadowOff.dp)
                    .background(c.border, btnShape)
            )
        }
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = btnShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = btnColor,
                contentColor = c.onPrimary,
                disabledContainerColor = c.border.copy(alpha = 0.4f),
                disabledContentColor = c.textSecondary
            ),
            border = when {
                effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK -> BorderStroke(2.2.dp, c.border)
                effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL -> BorderStroke(1.8.dp, Color.White.copy(alpha = 0.72f))
                effectiveFrame == AestheticFrameStyle.GLITTER_Y2K_BLING -> BorderStroke(1.6.dp, Brush.horizontalGradient(listOf(Color.White, c.secondary)))
                shadowOff > 0 -> BorderStroke(2.dp, c.border)
                g.materialType == VisualMaterialType.NEON_WIRE -> BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f))
                isGloss -> BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f))
                else -> null
            },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .drawWithContent {
                    drawContent()
                    if (isGloss && enabled) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.42f * g.specularStrength.coerceAtLeast(0.45f)),
                                0.50f to Color.Transparent
                            ),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.54f)
                        )
                    }
                    if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL && enabled) {
                        drawLine(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 2f)
                        drawLine(Color.Black.copy(alpha = 0.55f), Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), 2f)
                    }
                }
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (aes.typography.uppercaseHeaders) text.uppercase() else text,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrbitFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color? = null
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val activeAccent = accent ?: c.primary
    val chipShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        AestheticFrameStyle.AERO_AQUA_GLASS,
        AestheticFrameStyle.GLITTER_Y2K_BLING -> RoundedCornerShape(999.dp)
        else -> aes.chipShape()
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = if (aes.typography.uppercaseHeaders) label.uppercase() else label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        },
        shape = chipShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.surfaceOpaque.copy(alpha = 0.78f),
            labelColor = c.textSecondary,
            selectedContainerColor = if (effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK) activeAccent else activeAccent.copy(alpha = if (c.isDark) 0.28f else 0.20f),
            selectedLabelColor = if (effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK) c.onPrimary else if (c.isDark) Color.White else activeAccent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = c.border.copy(alpha = g.borderAlpha.coerceAtLeast(0.45f)),
            selectedBorderColor = if (effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK) c.border else activeAccent,
            borderWidth = if (effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK || effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) 1.5.dp else g.borderWidthDp.coerceAtLeast(0.8f).dp,
            selectedBorderWidth = if (effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK) 2.2.dp else (g.borderWidthDp + 0.6f).coerceAtLeast(1.4f).dp
        ),
        modifier = modifier
    )
}

@Composable
fun OrbitAdaptiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else 5
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val fieldShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        AestheticFrameStyle.AERO_AQUA_GLASS,
        AestheticFrameStyle.GLITTER_Y2K_BLING -> RoundedCornerShape(20.dp)
        else -> aes.chipShape()
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, color = c.textSecondary.copy(alpha = 0.72f)) }) else null,
        label = if (!label.isNullOrBlank()) ({ Text(label) }) else null,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = fieldShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.primary,
            unfocusedBorderColor = c.border,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            focusedContainerColor = c.surfaceOpaque.copy(alpha = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) 0.92f else 0.68f),
            unfocusedContainerColor = c.surfaceOpaque.copy(alpha = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) 0.85f else 0.48f),
            cursorColor = c.primary
        ),
        modifier = modifier
    )
}

data class OrbitNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val accent: Color
)

@Composable
fun OrbitNavigationChrome(
    destinations: List<OrbitNavDestination>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    val containerModifier = when (aes.navChrome) {
        NavChromeStyle.FLOATING_CAPSULE -> modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
        NavChromeStyle.DOCK_BAR, NavChromeStyle.BRUTAL_STRIP -> modifier
            .fillMaxWidth()
            .background(c.surfaceOpaque)
            .border(
                BorderStroke(
                    if (aes.navChrome == NavChromeStyle.BRUTAL_STRIP) 2.dp else 1.dp,
                    c.border
                )
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 8.dp, vertical = 6.dp)
        NavChromeStyle.ORB_RAIL -> modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    }

    val surfaceShape: Shape = when (aes.navChrome) {
        NavChromeStyle.FLOATING_CAPSULE -> if (aes.shapes.cutCorners) CutCornerShape(18.dp) else RoundedCornerShape(28.dp)
        NavChromeStyle.ORB_RAIL -> RoundedCornerShape(32.dp)
        NavChromeStyle.DOCK_BAR, NavChromeStyle.BRUTAL_STRIP -> RoundedCornerShape(0.dp)
    }

    Box(modifier = containerModifier, contentAlignment = Alignment.Center) {
        Surface(
            shape = surfaceShape,
            color = if (aes.navChrome == NavChromeStyle.DOCK_BAR || aes.navChrome == NavChromeStyle.BRUTAL_STRIP) {
                Color.Transparent
            } else {
                c.surfaceElevated.copy(alpha = 0.94f)
            },
            border = if (aes.navChrome == NavChromeStyle.FLOATING_CAPSULE || aes.navChrome == NavChromeStyle.ORB_RAIL) {
                BorderStroke(1.dp, c.border)
            } else null,
            modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = dest.route == currentRoute
                    val itemShape = if (aes.navChrome == NavChromeStyle.BRUTAL_STRIP) {
                        RoundedCornerShape(0.dp)
                    } else if (aes.navChrome == NavChromeStyle.ORB_RAIL) {
                        CircleShape
                    } else {
                        aes.chipShape()
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(itemShape)
                            .background(
                                if (selected) dest.accent.copy(alpha = if (c.isDark) 0.18f else 0.14f)
                                else Color.Transparent
                            )
                            .then(
                                if (selected && aes.navChrome == NavChromeStyle.BRUTAL_STRIP) {
                                    Modifier.border(1.5.dp, dest.accent)
                                } else Modifier
                            )
                            .clickable(role = Role.Tab) { onSelect(dest.route) }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) dest.accent else c.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (aes.typography.uppercaseHeaders) dest.label.uppercase() else dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) dest.accent else c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OrbitSwooshMark(
    tint: Color = Color.White,
    modifier: Modifier = Modifier.size(30.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeOuter = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        val strokeInner = Stroke(width = w * 0.065f, cap = StrokeCap.Round)

        // Inner planetary sphere
        drawCircle(
            color = tint,
            radius = w * 0.17f,
            center = Offset(w * 0.50f, h * 0.52f)
        )
        // Tilted orbital ring sweep
        val arcPath = Path().apply {
            moveTo(w * 0.10f, h * 0.66f)
            cubicTo(w * 0.18f, h * 0.24f, w * 0.82f, h * 0.22f, w * 0.92f, h * 0.44f)
        }
        drawPath(arcPath, color = tint, style = strokeOuter)

        val lowerArc = Path().apply {
            moveTo(w * 0.12f, h * 0.64f)
            cubicTo(w * 0.34f, h * 0.82f, w * 0.78f, h * 0.76f, w * 0.88f, h * 0.46f)
        }
        drawPath(lowerArc, color = tint.copy(alpha = 0.78f), style = strokeInner)
    }
}

@Composable
fun OrbitHeroWordmark(
    tint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val useItalic = effectiveFrame != AestheticFrameStyle.RETRO_OS_BEVEL &&
        effectiveFrame != AestheticFrameStyle.BRUTALIST_INK_BLOCK &&
        effectiveFrame != AestheticFrameStyle.LOMO_FILM_STRIP
    val wordmarkSize = (36f * g.displayScaleMultiplier.coerceIn(0.95f, 1.32f)).sp

    Box(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            when (effectiveFrame) {
                AestheticFrameStyle.RETRO_OS_BEVEL -> {
                    // Retro CRT terminal bracket frame
                    drawRect(tint.copy(alpha = 0.25f), Offset(4f, 6f), androidx.compose.ui.geometry.Size(w - 8f, h - 12f), style = Stroke(2.2f))
                    drawRect(tint, Offset(4f, 6f), androidx.compose.ui.geometry.Size(14f, 4f))
                    drawRect(tint, Offset(w - 18f, h - 10f), androidx.compose.ui.geometry.Size(14f, 4f))
                }
                AestheticFrameStyle.BRUTALIST_INK_BLOCK -> {
                    // Hard brutalist underline + corner square
                    drawLine(tint, Offset(10f, h - 6f), Offset(w - 10f, h - 6f), 4f)
                    drawRect(tint, Offset(w - 16f, 6f), androidx.compose.ui.geometry.Size(10f, 10f))
                }
                AestheticFrameStyle.LOMO_FILM_STRIP -> {
                    // Viewfinder crop corners
                    val tick = 14f
                    drawLine(tint.copy(alpha = 0.85f), Offset(4f, 6f), Offset(4f + tick, 6f), 2.2f)
                    drawLine(tint.copy(alpha = 0.85f), Offset(4f, 6f), Offset(4f, 6f + tick), 2.2f)
                    drawLine(tint.copy(alpha = 0.85f), Offset(w - 4f, h - 6f), Offset(w - 4f - tick, h - 6f), 2.2f)
                    drawLine(tint.copy(alpha = 0.85f), Offset(w - 4f, h - 6f), Offset(w - 4f, h - 6f - tick), 2.2f)
                }
                else -> {
                    val topArc = Path().apply {
                        moveTo(w * 0.22f, h * 0.20f)
                        cubicTo(w * 0.52f, -h * 0.06f, w * 0.94f, h * 0.08f, w * 0.94f, h * 0.56f)
                    }
                    drawPath(topArc, color = tint.copy(alpha = 0.92f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))

                    val bottomArc = Path().apply {
                        moveTo(w * 0.10f, h * 0.74f)
                        cubicTo(w * 0.32f, h * 1.02f, w * 0.72f, h * 0.96f, w * 0.88f, h * 0.68f)
                    }
                    drawPath(bottomArc, color = tint.copy(alpha = 0.88f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))

                    drawFourPointStar(Offset(w * 0.77f, h * 0.10f), h * 0.16f, tint)
                }
            }
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = "ORBIT",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = wordmarkSize,
                    fontStyle = if (useItalic) FontStyle.Italic else FontStyle.Normal,
                    letterSpacing = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) 3.sp else (aes.typography.displayLetterSpacingSp + 1.5f).sp
                ),
                color = tint
            )
            Text(
                text = if (effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL) ".EXE" else "TM",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = tint.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
        }
    }
}

data class OrbitRailItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val badgeDot: Boolean = false
)

@Composable
fun OrbitLeftNavRail(
    items: List<OrbitRailItem>,
    selectedId: String,
    bottomIcon: ImageVector,
    bottomLabel: String,
    onLogoClick: () -> Unit,
    onSelect: (String) -> Unit,
    onBottomClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    Column(
        modifier = modifier
            .width(60.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        c.surfaceOpaque.copy(alpha = 0.72f),
                        c.background.copy(alpha = 0.84f)
                    )
                )
            )
            .border(BorderStroke(0.8.dp, if (c.isDark) Color.White.copy(alpha = 0.14f) else c.border))
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onLogoClick),
            contentAlignment = Alignment.Center
        ) {
            OrbitSwooshMark(tint = c.textPrimary, modifier = Modifier.size(30.dp))
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            if (selected) {
                                if (c.isDark) Color.White.copy(alpha = 0.22f) else c.primary.copy(alpha = 0.18f)
                            } else Color.Transparent
                        )
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    if (c.isDark) Color.White.copy(alpha = 0.42f) else c.primary.copy(alpha = 0.6f),
                                    RoundedCornerShape(15.dp)
                                )
                            } else Modifier
                        )
                        .clickable(role = Role.Tab) { onSelect(item.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.icon,
                        contentDescription = item.label,
                        tint = if (selected) c.textPrimary else c.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    if (item.badgeDot) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.primary)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .clickable(role = Role.Button, onClick = onBottomClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = bottomIcon,
                contentDescription = bottomLabel,
                tint = c.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
