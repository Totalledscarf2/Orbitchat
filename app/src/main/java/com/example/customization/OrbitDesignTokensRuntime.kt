package com.example.customization

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.sharp.AccountCircle
import androidx.compose.material.icons.sharp.AutoAwesome
import androidx.compose.material.icons.sharp.Brush
import androidx.compose.material.icons.sharp.Explore
import androidx.compose.material.icons.sharp.Face
import androidx.compose.material.icons.sharp.Favorite
import androidx.compose.material.icons.sharp.Home
import androidx.compose.material.icons.sharp.LibraryMusic
import androidx.compose.material.icons.sharp.MusicNote
import androidx.compose.material.icons.sharp.Palette
import androidx.compose.material.icons.sharp.Radio
import androidx.compose.material.icons.sharp.Person
import androidx.compose.material.icons.sharp.Psychology
import androidx.compose.material.icons.sharp.Settings
import androidx.compose.material.icons.sharp.Star
import androidx.compose.material.icons.sharp.Tune
import androidx.compose.material.icons.sharp.VpnKey
import androidx.compose.material.icons.sharp.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import com.example.atelier.AestheticIconographyTokens
import com.example.atelier.AestheticLayoutTokens
import com.example.atelier.AestheticLightingTokens
import com.example.atelier.AestheticMotionTokens
import com.example.atelier.AestheticOrnamentStyle
import com.example.atelier.SurfaceTextureOverlay
import com.example.atelier.AestheticColorTokens
import com.example.atelier.AestheticPackage
import com.example.atelier.AestheticShapeTokens
import com.example.atelier.AestheticTypographyTokens
import com.example.atelier.BackgroundPattern
import com.example.atelier.DepartmentAccents
import com.example.atelier.HomeLayoutStyle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.NavChromeStyle
import com.example.atelier.OrbitSwooshMark
import com.example.atelier.OrbitThemeRoot
import com.example.atelier.SurfaceTreatment
import com.example.atelier.chipShape
import kotlin.math.cos
import kotlin.math.sin

val LocalOrbitProfile = staticCompositionLocalOf { OrbitPresetProfiles.cosmicGlass }
val LocalPillarOverride = staticCompositionLocalOf<PillarOverrideConfig?> { null }

fun OrbitThemeProfile.resolveEffectiveGlobal(override: PillarOverrideConfig?): GlobalVisualConfig {
    if (override == null || !override.useIndependentTheme) return global
    return global.copy(
        primaryHex = override.customPrimaryHex.ifBlank { global.primaryHex },
        backgroundHex = override.customBgHex.ifBlank { global.backgroundHex },
        backgroundSecondaryHex = override.customBgHex.ifBlank { global.backgroundSecondaryHex },
        surfaceHex = override.customSurfaceHex.ifBlank { global.surfaceHex },
        textPrimaryHex = override.customTextHex.ifBlank { global.textPrimaryHex },
        materialType = override.materialOverride ?: global.materialType,
        cardCornerDp = override.cornerDpOverride ?: global.cardCornerDp,
        densityMultiplier = override.densityOverride ?: global.densityMultiplier,
        backgroundGradient = global.backgroundGradient.copy(
            startHex = override.customBgHex.ifBlank { global.backgroundHex },
            endHex = override.customSurfaceHex.ifBlank { global.backgroundSecondaryHex }
        )
    )
}

fun OrbitThemeProfile.toAestheticPackage(override: PillarOverrideConfig? = null): AestheticPackage {
    val g = resolveEffectiveGlobal(override)
    val surfaceTreatment = when (g.materialType) {
        VisualMaterialType.FROSTED_GLASS -> SurfaceTreatment.FROSTED_TRANSLUCENT
        VisualMaterialType.ACRYLIC_GLOSS -> SurfaceTreatment.GLOSSY_ACRYLIC_2000S
        VisualMaterialType.CHROME_METAL -> SurfaceTreatment.CHROME_METAL
        VisualMaterialType.SOLID_MATTE -> SurfaceTreatment.FLAT_EDITORIAL
        VisualMaterialType.TRANSLUCENT_AIR -> SurfaceTreatment.LIQUID_OBSIDIAN
        VisualMaterialType.NEON_WIRE -> SurfaceTreatment.NEON_WIREFRAME
        VisualMaterialType.BRUTALIST_INK -> SurfaceTreatment.BRUTALIST_GRID
    }
    val pattern = when (g.wallpaperPattern) {
        WallpaperPatternType.METRO_SWOOSH -> BackgroundPattern.METRO_VECTOR_SWOOSH
        WallpaperPatternType.SYNTH_GRID -> BackgroundPattern.SYNTH_GRID_HORIZON
        WallpaperPatternType.DOT_MATRIX -> BackgroundPattern.DOT_MATRIX
        WallpaperPatternType.PAPER_GRAIN -> BackgroundPattern.EDITORIAL_PAPER_GRAIN
        WallpaperPatternType.FRUTIGER_AERO_BUBBLES -> BackgroundPattern.FRUTIGER_AERO_BUBBLES
        WallpaperPatternType.ATOMIC_STARBURST -> BackgroundPattern.ATOMIC_STARBURST
        WallpaperPatternType.GLITTER_SPARKLES -> BackgroundPattern.GLITTER_SPARKLES
        WallpaperPatternType.LOMO_LIGHT_LEAKS -> BackgroundPattern.LOMO_LIGHT_LEAKS
        WallpaperPatternType.FOUR_COLORS_BLOCKS -> BackgroundPattern.FOUR_COLORS_QUADRANTS
        else -> BackgroundPattern.STARFIELD_ORBIT
    }
    val homeLayout = when (home.layoutMode) {
        HomeLayoutMode.SINGLE_COLUMN -> HomeLayoutStyle.EDITORIAL_MAGAZINE
        HomeLayoutMode.TWO_COLUMNS -> HomeLayoutStyle.TERMINAL_DECK
        HomeLayoutMode.FREE_CANVAS -> HomeLayoutStyle.SYNTH_HORIZON
        HomeLayoutMode.MASONRY_GRID -> HomeLayoutStyle.ORBITAL_HUB
    }
    val navChrome = nav.chromeStyle
    val intelCard = home.pillarCards.firstOrNull { it.route == "intelligence" }
    val atelierCard = home.pillarCards.firstOrNull { it.route == "atelier" }
    val musicCard = home.pillarCards.firstOrNull { it.route == "music" }
    val singulusCard = home.pillarCards.firstOrNull { it.route == "singulus" }

    return AestheticPackage(
        id = id,
        name = name,
        subtitle = description,
        era = "Personalizado",
        originSummary = description,
        culturalAssociations = "",
        visualPhilosophy = "",
        materials = listOf(g.materialType.label),
        principles = emptyList(),
        relatedAesthetics = emptyList(),
        variations = emptyList(),
        sourceAttribution = "ORBIT Customization",
        heroDrawableKey = g.wallpaperImageResKey,
        colors = AestheticColorTokens(
            backgroundHex = g.backgroundHex,
            backgroundSecondaryHex = g.backgroundSecondaryHex,
            surfaceHex = g.surfaceHex,
            surfaceElevatedHex = g.surfaceElevatedHex,
            surfaceAlpha = g.surfaceAlpha,
            primaryHex = g.primaryHex,
            onPrimaryHex = g.onPrimaryHex,
            secondaryHex = g.secondaryHex,
            tertiaryHex = g.tertiaryHex,
            textPrimaryHex = g.textPrimaryHex,
            textSecondaryHex = g.textSecondaryHex,
            borderHex = g.borderHex,
            glowHex = g.glowHex,
            isDark = g.isDark
        ),
        typography = AestheticTypographyTokens(
            displayFont = g.displayFont,
            bodyFont = g.bodyFont,
            monoFont = g.monoFont,
            uppercaseHeaders = g.uppercaseHeaders,
            displayLetterSpacingSp = g.letterSpacingSp,
            displayWeight = g.displayWeight,
            bodyWeight = g.bodyWeight,
            fontScale = g.fontScale,
            displayScaleMultiplier = g.displayScaleMultiplier
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = g.cardCornerDp,
            buttonCornerDp = g.buttonCornerDp,
            chipCornerDp = g.chipCornerDp,
            borderWidthDp = g.borderWidthDp,
            borderAlpha = g.borderAlpha,
            cutCorners = g.cutCorners,
            hardShadowOffsetDp = g.hardShadowOffsetDp
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = g.shadowElevationDp,
            glowIntensity = g.glowIntensity,
            gradientAngleDeg = g.backgroundGradient.angleDegrees,
            gradientIntensity = g.backgroundGradient.intensity,
            specularHighlightStrength = g.specularStrength,
            vignetteStrength = g.vignetteStrength,
            blurTintStrength = g.blurTintStrength
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = g.iconStyle.name,
            iconSizeDp = g.iconSizeDp,
            ornamentStyle = g.ornamentStyle
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = g.animationSpeedMultiplier,
            pressBounceScale = g.pressBounceScale,
            enableAmbientAnimation = g.enableDecorAnimations
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = g.densityMultiplier,
            screenPaddingDp = g.screenPaddingDp,
            itemGapDp = g.itemGapDp,
            navPositionName = nav.position.name,
            navWidthDp = nav.widthDp,
            navShowLabels = nav.showLabels,
            searchBarStyleName = search.style.name,
            logoPositionName = home.logoPosition.name,
            pillarColumns = home.pillarColumns,
            intelligenceChatLayout = intelligence.chatLayout,
            musicPlayerLayout = music.playerLayout,
            musicControlStyle = music.controlButtonStyle,
            singulusGalleryLayout = singulus.galleryLayout,
            atelierCatalogLayout = atelier.catalogLayout,
            surfaceTexture = if (g.surfaceTexture != SurfaceTextureOverlay.NONE) g.surfaceTexture else if (g.textureOverlay) SurfaceTextureOverlay.SCANLINES else SurfaceTextureOverlay.NONE,
            textureIntensity = g.textureIntensity,
            patternIntensity = g.patternIntensity
        ),
        surfaceTreatment = surfaceTreatment,
        homeLayout = homeLayout,
        navChrome = navChrome,
        backgroundPattern = pattern,
        motionStyle = g.motionStyle,
        departmentAccents = DepartmentAccents(
            intelligenceHex = intelCard?.bgStartHex ?: g.primaryHex,
            atelierHex = atelierCard?.bgStartHex ?: g.secondaryHex,
            musicHex = musicCard?.bgStartHex ?: g.tertiaryHex,
            singulusHex = singulusCard?.bgStartHex ?: "#3FD09A"
        ),
        frameStyle = g.frameStyle,
        isBuiltIn = isBuiltIn,
        workflowSaver = workflowSaver
    )
}

@Composable
fun OrbitProfileThemeRoot(
    profile: OrbitThemeProfile,
    override: PillarOverrideConfig? = null,
    content: @Composable () -> Unit
) {
    val pkg = profile.toAestheticPackage(override)
    val effectiveProfile = if (override != null && override.useIndependentTheme) {
        profile.copy(global = profile.resolveEffectiveGlobal(override))
    } else profile

    CompositionLocalProvider(
        LocalOrbitProfile provides effectiveProfile,
        LocalPillarOverride provides override
    ) {
        OrbitThemeRoot(aesthetic = pkg, content = content)
    }
}

@Composable
fun OrbitPillarScope(
    override: PillarOverrideConfig,
    content: @Composable () -> Unit
) {
    val parentProfile = LocalOrbitProfile.current
    if (!override.useIndependentTheme) {
        content()
    } else {
        OrbitProfileThemeRoot(profile = parentProfile, override = override) {
            OrbitDynamicBackground(content = content)
        }
    }
}

fun angledLinearBrush(spec: GradientSpec, width: Float, height: Float, fallbackA: Color, fallbackB: Color, startColor: Color = spec.startColor, endColor: Color = spec.endColor): Brush {
    if (!spec.enabled) return Brush.verticalGradient(listOf(fallbackA, fallbackA))
    val rad = Math.toRadians(spec.angleDegrees.toDouble())
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val cx = width / 2f
    val cy = height / 2f
    val r = (width + height) * 0.45f
    return Brush.linearGradient(
        colors = listOf(startColor, endColor),
        start = Offset(cx - dx * r, cy - dy * r),
        end = Offset(cx + dx * r, cy + dy * r)
    )
}

@Composable
fun OrbitDynamicBackground(
    modifier: Modifier = Modifier.fillMaxSize(),
    content: @Composable () -> Unit
) {
    val profile = LocalOrbitProfile.current
    val g = profile.global
    val c = LocalOrbitAesthetic.current.colors
    val inf = rememberInfiniteTransition(label = "orbit_bg_ambient")
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((6800 / g.animationSpeedMultiplier.coerceIn(0.4f, 2f)).toInt().coerceIn(2400, 14000), easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_drift"
    )
    val duration = if (g.enableDecorAnimations) (260 / g.animationSpeedMultiplier.coerceIn(0.4f, 2f)).toInt().coerceIn(100, 650) else 0
    val background by animateColorAsState(c.background, tween(duration), label = "background")
    val backgroundSecondary by animateColorAsState(c.backgroundSecondary, tween(duration), label = "backgroundSecondary")
    val gradientStart by animateColorAsState(g.backgroundGradient.startColor, tween(duration), label = "gradientStart")
    val gradientEnd by animateColorAsState(g.backgroundGradient.endColor, tween(duration), label = "gradientEnd")
    val wallpaperModifier = if (android.os.Build.VERSION.SDK_INT >= 31 && g.wallpaperBlurDp > 0f) Modifier.blur(g.wallpaperBlurDp.dp) else Modifier

    Box(modifier = modifier) {
        // 1. Base Gradient / Color Canvas
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = angledLinearBrush(g.backgroundGradient, w, h, background, backgroundSecondary, gradientStart, gradientEnd)
            )
        }

        // 2. Optional Custom Gallery URI Wallpaper or Bundled Drawable Wallpaper
        if (g.wallpaperOpacity > 0.01f) {
            if (g.wallpaperCustomUri.isNotBlank()) {
                AsyncImage(
                    model = Uri.parse(g.wallpaperCustomUri),
                    contentDescription = "Fondo personalizado",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().then(wallpaperModifier).alpha(g.wallpaperOpacity)
                )
            } else if (g.wallpaperImageResKey.isNotBlank()) {
                val resId = com.example.atelier.resolveAestheticDrawableRes(g.wallpaperImageResKey)
                if (resId != 0) {
                    Image(
                        painter = painterResource(resId),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().then(wallpaperModifier).alpha(g.wallpaperOpacity)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(c.background.copy(alpha = if (c.isDark) 0.12f else 0.14f))
                    )
                }
            }
        }

        // 3. Procedural Animated Pattern, Surface Texture & Vignette Overlay
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val pi = g.patternIntensity.coerceIn(0f, 1.35f)
            // Read animated state in the drawing phase, not in composition.
            val d = if (g.enableDecorAnimations) drift else 0.5f
            val dy = (d - 0.5f) * 26f
            val dx = (d - 0.5f) * 18f

            when (g.wallpaperPattern) {
                WallpaperPatternType.NONE -> Unit
                WallpaperPatternType.COSMIC_ORBIT -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(g.glow.copy(alpha = 0.20f * pi), Color.Transparent),
                            center = Offset(w * 0.12f + dx, h * 0.45f + dy),
                            radius = w * 0.85f
                        ),
                        radius = w * 0.85f,
                        center = Offset(w * 0.12f + dx, h * 0.45f + dy)
                    )
                    drawCircle(
                        color = g.primary.copy(alpha = 0.25f * pi),
                        radius = w * 0.56f,
                        center = Offset(w * 0.55f, h * 0.20f + dy * 0.5f),
                        style = Stroke(width = 1.6f)
                    )
                    drawCircle(
                        color = g.secondary.copy(alpha = 0.18f * pi),
                        radius = w * 0.38f,
                        center = Offset(w * 0.55f, h * 0.20f + dy * 0.5f),
                        style = Stroke(width = 1f)
                    )
                }
                WallpaperPatternType.METRO_SWOOSH -> {
                    val rainbowTop = Path().apply {
                        moveTo(0f, h * 0.22f + dy * 0.6f)
                        quadraticTo(w * 0.46f, h * 0.02f - dy * 0.5f, w, h * 0.18f + dy * 0.4f)
                        lineTo(w, h * 0.30f + dy * 0.4f)
                        quadraticTo(w * 0.46f, h * 0.14f - dy * 0.5f, 0f, h * 0.34f + dy * 0.6f)
                        close()
                    }
                    drawPath(
                        rainbowTop,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFFFC700).copy(alpha = 0.30f * pi),
                                g.secondary.copy(alpha = 0.26f * pi),
                                g.primary.copy(alpha = 0.26f * pi)
                            )
                        )
                    )
                    val lowerSwoosh = Path().apply {
                        moveTo(w * 0.18f, h * 0.88f)
                        quadraticTo(w * 0.58f, h * 0.68f - dy * 0.4f, w, h * 0.76f)
                        lineTo(w, h * 0.88f)
                        quadraticTo(w * 0.58f, h * 0.80f - dy * 0.4f, w * 0.28f, h)
                        close()
                    }
                    drawPath(
                        lowerSwoosh,
                        brush = Brush.horizontalGradient(
                            listOf(g.tertiary.copy(alpha = 0.26f * pi), g.primary.copy(alpha = 0.24f * pi))
                        )
                    )
                    listOf(g.secondary, Color(0xFFFFC700), g.primary, g.tertiary).forEachIndexed { idx, col ->
                        drawCircle(
                            color = col.copy(alpha = 0.26f * pi),
                            radius = w * (0.20f - idx * 0.036f),
                            center = Offset(w * 0.84f - dx * 0.4f, h * 0.16f + dy * 0.3f),
                            style = Stroke(width = 4.5f)
                        )
                    }
                }
                WallpaperPatternType.SYNTH_GRID -> {
                    val hy = h * 0.58f
                    for (i in 0..9) {
                        val t = ((i / 9f) + (if (g.enableDecorAnimations) d * 0.08f else 0f)) % 1f
                        val y = hy + (h - hy) * (t * t)
                        drawLine(g.primary.copy(alpha = 0.24f * pi), Offset(0f, y), Offset(w, y), 1.4f)
                    }
                    for (i in -5..5) {
                        drawLine(g.secondary.copy(alpha = 0.18f * pi), Offset(w * 0.5f + i * 24f, hy), Offset(w * 0.5f + i * 210f, h), 1.1f)
                    }
                }
                WallpaperPatternType.DOT_MATRIX -> {
                    val step = 34f
                    var x = 16f
                    while (x < w) {
                        var y = 16f
                        while (y < h) {
                            drawCircle(g.border.copy(alpha = 0.32f * pi), 1.8f, Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
                WallpaperPatternType.PAPER_GRAIN -> {
                    drawLine(g.border.copy(alpha = 0.45f * pi), Offset(28f, 0f), Offset(28f, h), 1f)
                    drawLine(g.border.copy(alpha = 0.30f * pi), Offset(0f, h * 0.14f), Offset(w, h * 0.14f), 1f)
                }
                WallpaperPatternType.AURORA_WAVES -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(g.secondary.copy(alpha = 0.28f * pi), Color.Transparent),
                            Offset(w * 0.78f - dx, h * 0.22f + dy),
                            w * 0.7f
                        ),
                        w * 0.7f,
                        Offset(w * 0.78f - dx, h * 0.22f + dy)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(g.tertiary.copy(alpha = 0.22f * pi), Color.Transparent),
                            Offset(w * 0.22f + dx, h * 0.74f - dy),
                            w * 0.75f
                        ),
                        w * 0.75f,
                        Offset(w * 0.22f + dx, h * 0.74f - dy)
                    )
                }
                WallpaperPatternType.RADIAL_HALO -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(g.glow.copy(alpha = 0.30f * pi), Color.Transparent),
                            Offset(w * 0.5f, h * 0.35f + dy * 0.5f),
                            w * 0.8f
                        ),
                        w * 0.8f,
                        Offset(w * 0.5f, h * 0.35f + dy * 0.5f)
                    )
                }
                WallpaperPatternType.FRUTIGER_AERO_BUBBLES -> {
                    val hill = Path().apply {
                        moveTo(0f, h * 0.78f)
                        quadraticTo(w * 0.35f, h * 0.66f + dy * 0.3f, w, h * 0.80f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        hill,
                        brush = Brush.verticalGradient(listOf(g.secondary.copy(alpha = 0.28f * pi), g.secondary.copy(alpha = 0.06f)))
                    )
                    listOf(
                        Triple(w * 0.2f + dx * 0.4f, h * 0.22f - dy * 0.7f, w * 0.08f),
                        Triple(w * 0.82f - dx * 0.3f, h * 0.30f + dy * 0.5f, w * 0.10f),
                        Triple(w * 0.64f + dx * 0.2f, h * 0.72f - dy * 0.6f, w * 0.06f)
                    ).forEach { (bx, by, br) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.44f * pi), g.primary.copy(alpha = 0.15f * pi)),
                                Offset(bx - br * 0.3f, by - br * 0.3f),
                                br * 1.4f
                            ),
                            radius = br,
                            center = Offset(bx, by)
                        )
                        drawCircle(Color.White.copy(alpha = 0.55f * pi), br, Offset(bx, by), style = Stroke(1.4f))
                    }
                }
                WallpaperPatternType.ATOMIC_STARBURST -> {
                    val boomerang = Path().apply {
                        moveTo(w * 0.06f, h * 0.16f)
                        quadraticTo(w * 0.36f, h * 0.06f, w * 0.88f, h * 0.26f)
                        quadraticTo(w * 0.36f, h * 0.16f, w * 0.06f, h * 0.16f)
                        close()
                    }
                    drawPath(boomerang, color = g.secondary.copy(alpha = 0.24f * pi))
                    listOf(Triple(w * 0.82f, h * 0.18f, w * 0.09f), Triple(w * 0.18f, h * 0.78f, w * 0.07f)).forEach { (sx, sy, sr) ->
                        for (i in 0 until 8) {
                            val ang = Math.toRadians(i * 45.0 + (if (g.enableDecorAnimations) d * 12.0 else 0.0))
                            val len = if (i % 2 == 0) sr else sr * 0.55f
                            drawLine(
                                color = g.primary.copy(alpha = 0.30f * pi),
                                start = Offset(sx, sy),
                                end = Offset(sx + (cos(ang) * len).toFloat(), sy + (sin(ang) * len).toFloat()),
                                strokeWidth = 2f
                            )
                        }
                        drawCircle(g.tertiary.copy(alpha = 0.45f * pi), 4f, Offset(sx, sy))
                    }
                }
                WallpaperPatternType.GLITTER_SPARKLES -> {
                    listOf(
                        Triple(w * 0.16f, h * 0.16f, 22f * (0.85f + d * 0.3f)),
                        Triple(w * 0.84f, h * 0.22f, 28f * (1.15f - d * 0.3f)),
                        Triple(w * 0.72f, h * 0.68f, 18f * (0.85f + d * 0.3f)),
                        Triple(w * 0.24f, h * 0.82f, 24f * (1.15f - d * 0.3f))
                    ).forEachIndexed { idx, (sx, sy, r) ->
                        val col = if (idx % 2 == 0) g.primary else g.secondary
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
                        drawPath(star, color = col.copy(alpha = 0.55f * pi))
                    }
                }
                WallpaperPatternType.LOMO_LIGHT_LEAKS -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(g.primary.copy(alpha = 0.34f * pi), g.secondary.copy(alpha = 0.14f * pi), Color.Transparent),
                            Offset(w * 0.96f, h * 0.16f),
                            w * 0.68f
                        ),
                        w * 0.68f,
                        Offset(w * 0.96f, h * 0.16f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(g.tertiary.copy(alpha = 0.18f * pi), Color.Transparent),
                            Offset(w * 0.08f, h * 0.84f),
                            w * 0.65f
                        ),
                        w * 0.65f,
                        Offset(w * 0.08f, h * 0.84f)
                    )
                }
                WallpaperPatternType.FOUR_COLORS_BLOCKS -> {
                    val splitX = w * 0.5f + dx * 0.35f
                    val splitY = h * 0.48f + dy * 0.35f
                    val blockAlpha = (0.19f * pi).coerceIn(0f, 0.28f)
                    // Classic Four Colours 2x2 pop quadrants: Golden Yellow, Sky Blue, Hot Pink, Electric Lime
                    drawRect(Color(0xFFFFB81C).copy(alpha = blockAlpha), Offset(0f, 0f), androidx.compose.ui.geometry.Size(splitX, splitY))
                    drawRect(Color(0xFF00A8E8).copy(alpha = blockAlpha), Offset(splitX, 0f), androidx.compose.ui.geometry.Size((w - splitX).coerceAtLeast(1f), splitY))
                    drawRect(Color(0xFFEC3B8F).copy(alpha = blockAlpha), Offset(0f, splitY), androidx.compose.ui.geometry.Size(splitX, (h - splitY).coerceAtLeast(1f)))
                    drawRect(Color(0xFF8CD61C).copy(alpha = blockAlpha), Offset(splitX, splitY), androidx.compose.ui.geometry.Size((w - splitX).coerceAtLeast(1f), (h - splitY).coerceAtLeast(1f)))
                    // Graphic crisp white acoustic arcs & subtle quadrant grid hairline
                    drawCircle(Color.White.copy(alpha = 0.45f * pi), w * 0.18f, Offset(splitX, splitY), style = Stroke(2.2f))
                    drawCircle(Color(0xFF0B0B0F).copy(alpha = 0.10f * pi), w * 0.27f, Offset(splitX, splitY), style = Stroke(1.4f))
                    drawLine(Color(0xFF0B0B0F).copy(alpha = 0.12f * pi), Offset(splitX, 0f), Offset(splitX, h), 1.4f)
                    drawLine(Color(0xFF0B0B0F).copy(alpha = 0.12f * pi), Offset(0f, splitY), Offset(w, splitY), 1.4f)
                }
            }

            // Surface Texture Overlay
            val activeTexture = if (g.surfaceTexture != SurfaceTextureOverlay.NONE) {
                g.surfaceTexture
            } else if (g.textureOverlay) {
                SurfaceTextureOverlay.SCANLINES
            } else SurfaceTextureOverlay.NONE
            val ti = g.textureIntensity.coerceIn(0f, 1.35f)

            when (activeTexture) {
                SurfaceTextureOverlay.NONE -> Unit
                SurfaceTextureOverlay.SCANLINES -> {
                    var y = 0f
                    while (y < h) {
                        drawLine(Color.Black.copy(alpha = (0.14f * ti).coerceAtMost(0.32f)), Offset(0f, y), Offset(w, y), 1.4f)
                        drawLine(Color.White.copy(alpha = (0.09f * ti).coerceAtMost(0.24f)), Offset(0f, y + 2f), Offset(w, y + 2f), 1f)
                        y += 5.5f
                    }
                }
                SurfaceTextureOverlay.PAPER_LINES -> {
                    // Crisp notebook horizontal rules + editorial vertical margin line
                    drawLine(g.secondary.copy(alpha = (0.34f * ti).coerceAtMost(0.65f)), Offset(44f, 0f), Offset(44f, h), 1.6f)
                    var y = 34f
                    while (y < h) {
                        drawLine(g.border.copy(alpha = (0.28f * ti).coerceAtMost(0.55f)), Offset(0f, y), Offset(w, y), 1.1f)
                        y += 36f
                    }
                }
                SurfaceTextureOverlay.HALFTONE -> {
                    val step = 24f
                    var x = 12f
                    while (x < w) {
                        var y = 12f
                        while (y < h) {
                            drawCircle(g.primary.copy(alpha = (0.16f * ti).coerceAtMost(0.36f)), 2.5f, Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
                SurfaceTextureOverlay.FILM_GRAIN -> {
                    var idx = 0
                    var y = 10f
                    while (y < h) {
                        val xOff = ((idx * 73 + 17) % 97) / 97f * w
                        drawCircle(Color.White.copy(alpha = (0.16f * ti).coerceAtMost(0.35f)), 1.4f, Offset(xOff, y))
                        drawCircle(Color.Black.copy(alpha = (0.18f * ti).coerceAtMost(0.38f)), 1.4f, Offset((xOff + w * 0.43f) % w, y + 6f))
                        y += 14f
                        idx++
                    }
                    // Subtle vertical 35mm film scratch hairlines
                    drawLine(Color.White.copy(alpha = (0.12f * ti).coerceAtMost(0.26f)), Offset(w * 0.14f, 0f), Offset(w * 0.142f, h), 1f)
                    drawLine(g.primary.copy(alpha = (0.10f * ti).coerceAtMost(0.22f)), Offset(w * 0.87f, 0f), Offset(w * 0.868f, h), 1f)
                }
                SurfaceTextureOverlay.DOT_MATRIX -> {
                    val step = 20f
                    var x = 10f
                    while (x < w) {
                        var y = 10f
                        while (y < h) {
                            drawCircle(g.border.copy(alpha = (0.28f * ti).coerceAtMost(0.55f)), 1.8f, Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }

            // Peripheral Vignette (Lomo, Vaporwave, etc.)
            if (g.vignetteStrength > 0.02f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f * g.vignetteStrength)),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = maxOf(w, h) * 0.72f
                    )
                )
            }
        }

        content()
    }
}

val ALL_ICON_CHOICES = listOf(
    "home" to "Inicio",
    "auto_awesome" to "Estrella IA",
    "palette" to "Atelier",
    "wallpaper" to "Wallpapers",
    "music_note" to "Música",
    "library_music" to "Biblioteca",
    "radio" to "Radio",
    "face" to "Singulus",
    "vpn_key" to "Llaves",
    "tune" to "Personalización",
    "person" to "Cuenta",
    "explore" to "Explorar",
    "psychology" to "Mente IA",
    "star" to "Favorito",
    "favorite" to "Corazón",
    "settings" to "Ajustes"
)

fun resolveOrbitIcon(key: String, style: OrbitIconStyle): ImageVector {
    return when (key) {
        "home" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Home
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Home
            OrbitIconStyle.SHARP -> Icons.Sharp.Home
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Home
        }
        "auto_awesome" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.AutoAwesome
            OrbitIconStyle.ROUNDED -> Icons.Rounded.AutoAwesome
            OrbitIconStyle.SHARP -> Icons.Sharp.AutoAwesome
            OrbitIconStyle.OUTLINED -> Icons.Outlined.AutoAwesome
        }
        "palette" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Palette
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Palette
            OrbitIconStyle.SHARP -> Icons.Sharp.Palette
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Palette
        }
        "wallpaper" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Wallpaper
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Wallpaper
            OrbitIconStyle.SHARP -> Icons.Sharp.Wallpaper
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Wallpaper
        }
        "posters" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Brush
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Brush
            OrbitIconStyle.SHARP -> Icons.Sharp.Brush
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Brush
        }
        "music_note" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.MusicNote
            OrbitIconStyle.ROUNDED -> Icons.Rounded.MusicNote
            OrbitIconStyle.SHARP -> Icons.Sharp.MusicNote
            OrbitIconStyle.OUTLINED -> Icons.Outlined.MusicNote
        }
        "library_music" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.LibraryMusic
            OrbitIconStyle.ROUNDED -> Icons.Rounded.LibraryMusic
            OrbitIconStyle.SHARP -> Icons.Sharp.LibraryMusic
            OrbitIconStyle.OUTLINED -> Icons.Outlined.LibraryMusic
        }
        "radio" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Radio
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Radio
            OrbitIconStyle.SHARP -> Icons.Sharp.Radio
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Radio
        }
        "face" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Face
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Face
            OrbitIconStyle.SHARP -> Icons.Sharp.Face
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Face
        }
        "tune" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Tune
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Tune
            OrbitIconStyle.SHARP -> Icons.Sharp.Tune
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Tune
        }
        "person" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Person
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Person
            OrbitIconStyle.SHARP -> Icons.Sharp.Person
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Person
        }
        "explore" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Explore
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Explore
            OrbitIconStyle.SHARP -> Icons.Sharp.Explore
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Explore
        }
        "psychology" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Psychology
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Psychology
            OrbitIconStyle.SHARP -> Icons.Sharp.Psychology
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Psychology
        }
        "star" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Star
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Star
            OrbitIconStyle.SHARP -> Icons.Sharp.Star
            OrbitIconStyle.OUTLINED -> Icons.Outlined.StarOutline
        }
        "favorite" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Favorite
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Favorite
            OrbitIconStyle.SHARP -> Icons.Sharp.Favorite
            OrbitIconStyle.OUTLINED -> Icons.Outlined.FavoriteBorder
        }
        "account_circle" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.AccountCircle
            OrbitIconStyle.ROUNDED -> Icons.Rounded.AccountCircle
            OrbitIconStyle.SHARP -> Icons.Sharp.AccountCircle
            OrbitIconStyle.OUTLINED -> Icons.Outlined.AccountCircle
        }
        "vpn_key" -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.VpnKey
            OrbitIconStyle.ROUNDED -> Icons.Rounded.VpnKey
            OrbitIconStyle.SHARP -> Icons.Sharp.VpnKey
            OrbitIconStyle.OUTLINED -> Icons.Outlined.VpnKey
        }
        else -> when (style) {
            OrbitIconStyle.FILLED -> Icons.Filled.Settings
            OrbitIconStyle.ROUNDED -> Icons.Rounded.Settings
            OrbitIconStyle.SHARP -> Icons.Sharp.Settings
            OrbitIconStyle.OUTLINED -> Icons.Outlined.Settings
        }
    }
}

data class OrbitConfigurableNavEntry(
    val route: String,
    val label: String,
    val defaultIconKey: String,
    val badgeDot: Boolean = false
)

@Composable
fun OrbitConfigurableNavBar(
    navConfig: NavConfig,
    entries: List<OrbitConfigurableNavEntry>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    onOpenCustomization: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!navConfig.visible) return
    val profile = LocalOrbitProfile.current
    val g = profile.global
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val iconStyle = g.iconStyle
    val iconSize = g.iconSizeDp.dp
    val chrome = navConfig.chromeStyle

    val orderedEntries = navConfig.itemOrder.mapNotNull { id ->
        entries.firstOrNull { it.route == id && id !in navConfig.hiddenItems }
    } + entries.filter { it.route !in navConfig.itemOrder && it.route !in navConfig.hiddenItems }

    val isVertical = navConfig.position == NavPosition.LEFT || navConfig.position == NavPosition.RIGHT
    val effectiveFrame = if (g.frameStyle != com.example.atelier.AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val isFloating = chrome == NavChromeStyle.FLOATING_CAPSULE || chrome == NavChromeStyle.ORB_RAIL
    val isBrutal = chrome == NavChromeStyle.BRUTAL_STRIP ||
        g.materialType == VisualMaterialType.BRUTALIST_INK ||
        effectiveFrame == com.example.atelier.AestheticFrameStyle.BRUTALIST_INK_BLOCK
    val isRetroOs = effectiveFrame == com.example.atelier.AestheticFrameStyle.RETRO_OS_BEVEL
    val isLomo = effectiveFrame == com.example.atelier.AestheticFrameStyle.LOMO_FILM_STRIP
    val isDiner = effectiveFrame == com.example.atelier.AestheticFrameStyle.KITSCH_DINER_CHROME
    val isBling = effectiveFrame == com.example.atelier.AestheticFrameStyle.GLITTER_Y2K_BLING
    val isAero = effectiveFrame == com.example.atelier.AestheticFrameStyle.AERO_AQUA_GLASS

    val bgBrush = when {
        isDiner || g.materialType == VisualMaterialType.CHROME_METAL -> Brush.verticalGradient(
            listOf(c.surfaceElevated, Color.White.copy(alpha = if (c.isDark) 0.18f else 0.72f), c.surfaceOpaque)
        )
        isLomo -> Brush.verticalGradient(
            listOf(Color(0xFF100E0C).copy(alpha = navConfig.alpha.coerceAtLeast(0.9f)), c.background)
        )
        else -> Brush.verticalGradient(
            listOf(
                c.surfaceOpaque.copy(alpha = navConfig.alpha),
                c.background.copy(alpha = (navConfig.alpha + 0.1f).coerceAtMost(1f))
            )
        )
    }
    val borderStroke = when {
        isBling -> BorderStroke(1.8.dp, Brush.linearGradient(listOf(c.primary, c.secondary, c.tertiary)))
        isBrutal || isRetroOs -> BorderStroke(2.dp, c.border)
        isAero -> BorderStroke(1.2.dp, Color.White.copy(alpha = 0.72f))
        else -> BorderStroke(g.borderWidthDp.coerceAtLeast(0.8f).dp, if (g.isDark) Color.White.copy(alpha = g.borderAlpha * 0.6f) else c.border)
    }

    val itemShape = when {
        isBrutal || isRetroOs || isLomo -> RoundedCornerShape(0.dp)
        chrome == NavChromeStyle.ORB_RAIL || isAero || isBling -> CircleShape
        chrome == NavChromeStyle.FLOATING_CAPSULE -> RoundedCornerShape(18.dp)
        else -> aes.chipShape()
    }

    if (isVertical) {
        val railShape = when {
            isBrutal || isRetroOs || isLomo -> RoundedCornerShape(0.dp)
            isFloating -> RoundedCornerShape(24.dp)
            else -> RoundedCornerShape(0.dp)
        }
        val outerPad = if (isFloating) Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 6.dp, vertical = 10.dp) else Modifier
        val innerInsets = if (isFloating) Modifier else Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.navigationBars)

        Box(modifier = modifier.then(outerPad)) {
            Column(
                modifier = Modifier
                    .width(navConfig.widthDp.dp)
                    .fillMaxHeight()
                    .clip(railShape)
                    .background(bgBrush)
                    .border(borderStroke, railShape)
                    .then(innerInsets)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(itemShape)
                        .clickable(role = Role.Button) { onSelect("home") },
                    contentAlignment = Alignment.Center
                ) {
                    OrbitSwooshMark(tint = g.customIconTint ?: c.textPrimary, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    orderedEntries.forEach { entry ->
                        val selected = entry.route == currentRoute
                        val iconKey = navConfig.iconOverrides[entry.route] ?: entry.defaultIconKey
                        val activeStyle = if (selected && iconStyle == OrbitIconStyle.OUTLINED) OrbitIconStyle.FILLED else iconStyle
                        val tint = when {
                            selected && isBrutal -> c.onPrimary
                            selected -> g.customIconTint ?: c.primary
                            g.customIconTint != null -> g.customIconTint!!.copy(alpha = 0.72f)
                            else -> c.textSecondary
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .width((navConfig.widthDp - 10).coerceAtLeast(48).dp)
                                .clip(itemShape)
                                .background(
                                    when {
                                        selected && isBrutal -> c.primary
                                        selected -> if (g.isDark) c.primary.copy(alpha = 0.24f) else c.primary.copy(alpha = 0.18f)
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    if (selected) Modifier.border(if (isBrutal || isRetroOs) 1.6.dp else 1.dp, if (isRetroOs) Color.White.copy(alpha = 0.75f) else tint.copy(alpha = 0.7f), itemShape) else Modifier
                                )
                                .clickable(role = Role.Tab) { onSelect(entry.route) }
                                .padding(vertical = 10.dp, horizontal = 2.dp)
                        ) {
                            Box {
                                Icon(
                                    imageVector = resolveOrbitIcon(iconKey, activeStyle),
                                    contentDescription = entry.label,
                                    tint = tint,
                                    modifier = Modifier.size(iconSize)
                                )
                                if (entry.badgeDot) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(c.primary)
                                    )
                                }
                            }
                            if (navConfig.showLabels) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (g.uppercaseHeaders || isBrutal || isRetroOs) entry.label.uppercase() else entry.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(itemShape)
                        .clickable(role = Role.Button, onClick = onOpenCustomization),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = resolveOrbitIcon("tune", iconStyle),
                        contentDescription = "Personalización",
                        tint = g.customIconTint ?: c.textSecondary,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    } else {
        val barShape = when {
            isBrutal || isRetroOs || isLomo -> RoundedCornerShape(0.dp)
            chrome == NavChromeStyle.ORB_RAIL -> RoundedCornerShape(32.dp)
            chrome == NavChromeStyle.FLOATING_CAPSULE -> RoundedCornerShape(24.dp)
            else -> RoundedCornerShape(0.dp)
        }
        val wrapperMod = modifier
            .fillMaxWidth()
            .then(if (navConfig.position == NavPosition.TOP) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding())
            .then(if (isFloating && !isRetroOs && !isLomo) Modifier.padding(horizontal = 12.dp, vertical = 6.dp) else Modifier)

        Box(modifier = wrapperMod) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(barShape)
                    .background(bgBrush)
                    .border(borderStroke, barShape)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                orderedEntries.forEach { entry ->
                    val selected = entry.route == currentRoute
                    val iconKey = navConfig.iconOverrides[entry.route] ?: entry.defaultIconKey
                    val activeStyle = if (selected && iconStyle == OrbitIconStyle.OUTLINED) OrbitIconStyle.FILLED else iconStyle
                    val tint = when {
                        selected && isBrutal -> c.onPrimary
                        selected -> g.customIconTint ?: c.primary
                        else -> c.textSecondary
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(itemShape)
                            .background(
                                when {
                                    selected && isBrutal -> c.primary
                                    selected -> (g.customIconTint ?: c.primary).copy(alpha = 0.20f)
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                if (selected && (isBrutal || isRetroOs || chrome == NavChromeStyle.ORB_RAIL)) {
                                    Modifier.border(1.4.dp, if (isRetroOs) Color.White.copy(alpha = 0.78f) else tint.copy(alpha = 0.75f), itemShape)
                                } else Modifier
                            )
                            .clickable(role = Role.Tab) { onSelect(entry.route) }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = resolveOrbitIcon(iconKey, activeStyle),
                            contentDescription = entry.label,
                            tint = tint,
                            modifier = Modifier.size(iconSize)
                        )
                        if (navConfig.showLabels || selected) {
                            Text(
                                text = if (g.uppercaseHeaders || isBrutal || isRetroOs) entry.label.uppercase() else entry.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
