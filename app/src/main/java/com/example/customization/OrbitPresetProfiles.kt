package com.example.customization

import com.example.atelier.AestheticFrameStyle
import com.example.atelier.AestheticOrnamentStyle
import com.example.atelier.AestheticPackage
import com.example.atelier.BackgroundPattern
import com.example.atelier.HomeLayoutStyle
import com.example.atelier.MotionStyle
import com.example.atelier.NavChromeStyle
import com.example.atelier.OrbitFontChoice
import com.example.atelier.SurfaceTextureOverlay
import com.example.atelier.SurfaceTreatment

object OrbitPresetProfiles {

    val cosmicGlass = OrbitThemeProfile(
        id = "orbit_cosmic_glass",
        name = "ORBIT Cosmic Glass",
        description = "Punto de partida nativo de ORBIT: cristal cósmico azul profundo, barra lateral translúcida y mosaico modular.",
        isBuiltIn = true
    )

    val minimalistWhite = OrbitThemeProfile(
        id = "minimalist_white",
        name = "Minimalista Blanco",
        description = "Estética luminosa pura sobre blanco galería, tipografía editorial limpia, densidad aireada y navegación superior.",
        isBuiltIn = true,
        global = GlobalVisualConfig(
            primaryHex = "#111827",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#2563EB",
            tertiaryHex = "#059669",
            backgroundHex = "#FAFAFA",
            backgroundSecondaryHex = "#F1F5F9",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#F8FAFC",
            textPrimaryHex = "#0F172A",
            textSecondaryHex = "#64748B",
            borderHex = "#CBD5E1",
            glowHex = "#2563EB",
            isDark = false,
            backgroundGradient = GradientSpec(true, "#FFFFFF", "#F1F5F9", 180f, 0.7f, 1f),
            cardGradient = GradientSpec(false, "#FFFFFF", "#F8FAFC", 180f, 0.3f, 1f),
            displayFont = OrbitFontChoice.DM_SERIF_DISPLAY,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            fontScale = 1.04f,
            displayScaleMultiplier = 1.24f,
            letterSpacingSp = -0.2f,
            cardCornerDp = 12,
            buttonCornerDp = 10,
            chipCornerDp = 8,
            borderWidthDp = 1f,
            borderAlpha = 0.85f,
            materialType = VisualMaterialType.SOLID_MATTE,
            frameStyle = AestheticFrameStyle.CLEAN,
            surfaceAlpha = 1.0f,
            shadowElevationDp = 2,
            glowIntensity = 0f,
            iconStyle = OrbitIconStyle.OUTLINED,
            motionStyle = MotionStyle.FLUID_GLIDE,
            wallpaperPattern = WallpaperPatternType.PAPER_GRAIN,
            wallpaperImageResKey = "",
            wallpaperOpacity = 0f,
            patternIntensity = 0.72f,
            surfaceTexture = SurfaceTextureOverlay.PAPER_LINES,
            textureIntensity = 0.45f,
            densityMultiplier = 1.15f,
            screenPaddingDp = 20,
            itemGapDp = 14
        ),
        nav = NavConfig(
            position = NavPosition.TOP,
            visible = true,
            widthDp = 58,
            showLabels = true,
            alpha = 0.96f
        ),
        search = SearchBarConfig(
            style = SearchBarStyle.OUTLINED_BOX,
            heightDp = 46,
            cornerDp = 12,
            placeholderText = "Buscar en ORBIT..."
        ),
        home = HomeDesktopConfig(
            logoPosition = LogoPosition.LEFT,
            layoutMode = HomeLayoutMode.SINGLE_COLUMN,
            pillarColumns = 2,
            pillarCards = listOf(
                PillarCardConfig("intelligence", "Intelligence", "Modelos IA y Tavily", true, "#0F172A", "#334155", "auto_awesome"),
                PillarCardConfig("atelier", "Atelier", "Curaduría estética", true, "#3730A3", "#4F46E5", "palette"),
                PillarCardConfig("music", "Music", "Spotify Player", true, "#0369A1", "#0284C7", "music_note"),
                PillarCardConfig("singulus", "Singulus", "Identidades IA", true, "#047857", "#059669", "face")
            )
        ),
        intelligence = IntelligencePillarSettings(chatLayout = "EDITORIAL"),
        music = MusicPlayerPillarSettings(playerLayout = "MINIMAL_BAR", coverCornerDp = 6)
    )

    val neonCyberDark = OrbitThemeProfile(
        id = "neon_cyber_dark",
        name = "Oscuro Neón",
        description = "Negro absoluto con filamentos magenta-cian, retícula Synth en movimiento y cápsula flotante inferior.",
        isBuiltIn = true,
        global = GlobalVisualConfig(
            primaryHex = "#FF2E93",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#00F5D4",
            tertiaryHex = "#A855F7",
            backgroundHex = "#05030A",
            backgroundSecondaryHex = "#140728",
            surfaceHex = "#120822",
            surfaceElevatedHex = "#1E0E38",
            textPrimaryHex = "#FAF5FF",
            textSecondaryHex = "#C4B5FD",
            borderHex = "#FF2E93",
            glowHex = "#00F5D4",
            isDark = true,
            backgroundGradient = GradientSpec(true, "#05030A", "#1C0836", 150f, 1f, 1f),
            cardGradient = GradientSpec(true, "#200C3E", "#0C0618", 135f, 0.9f, 0.80f),
            displayFont = OrbitFontChoice.ORBITRON,
            bodyFont = OrbitFontChoice.SPACE_GROTESK,
            uppercaseHeaders = true,
            letterSpacingSp = 1.4f,
            displayScaleMultiplier = 1.18f,
            cardCornerDp = 16,
            buttonCornerDp = 12,
            borderWidthDp = 1.6f,
            borderAlpha = 0.85f,
            materialType = VisualMaterialType.NEON_WIRE,
            frameStyle = AestheticFrameStyle.CLEAN,
            surfaceAlpha = 0.78f,
            glowIntensity = 0.95f,
            iconStyle = OrbitIconStyle.SHARP,
            wallpaperPattern = WallpaperPatternType.SYNTH_GRID,
            wallpaperImageResKey = "img_atelier_lumen_synth",
            wallpaperOpacity = 0.78f,
            surfaceTexture = SurfaceTextureOverlay.SCANLINES,
            textureIntensity = 0.45f,
            patternIntensity = 0.98f
        ),
        nav = NavConfig(position = NavPosition.BOTTOM, visible = true, showLabels = true, alpha = 0.90f),
        search = SearchBarConfig(style = SearchBarStyle.OUTLINED_BOX, cornerDp = 14),
        music = MusicPlayerPillarSettings(playerLayout = "VINYL_ORBIT", showVisualizer = true, coverCornerDp = 50)
    )

    val frutigerMetro = OrbitThemeProfile(
        id = "frutiger_metro_2008",
        name = "Frutiger Metro",
        description = "Vector maximalismo 2007: base blanca luminosa, florituras arcoíris, globos gloss, estrellas pop y energía musical.",
        isBuiltIn = true,
        global = GlobalVisualConfig(
            primaryHex = "#0088EE",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#FF1E7A",
            tertiaryHex = "#7ED900",
            backgroundHex = "#FAFDFF",
            backgroundSecondaryHex = "#E5F4FF",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#FFFBE8",
            textPrimaryHex = "#0B1E36",
            textSecondaryHex = "#345270",
            borderHex = "#0B1E36",
            glowHex = "#FFC700",
            isDark = false,
            backgroundGradient = GradientSpec(true, "#FAFDFF", "#E5F4FF", 135f, 0.90f, 1f),
            cardGradient = GradientSpec(true, "#FFFFFF", "#F2FAFF", 160f, 0.7f, 0.92f),
            displayFont = OrbitFontChoice.OUTFIT,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            displayScaleMultiplier = 1.18f,
            cardCornerDp = 22,
            buttonCornerDp = 22,
            borderWidthDp = 1.9f,
            borderAlpha = 0.92f,
            hardShadowOffsetDp = 3,
            materialType = VisualMaterialType.ACRYLIC_GLOSS,
            frameStyle = AestheticFrameStyle.METRO_VECTOR_POP,
            surfaceAlpha = 0.90f,
            iconStyle = OrbitIconStyle.FILLED,
            ornamentStyle = AestheticOrnamentStyle.METRO_ARCS,
            wallpaperPattern = WallpaperPatternType.METRO_SWOOSH,
            wallpaperImageResKey = "img_atelier_frutiger_metro_pop",
            wallpaperOpacity = 0.80f,
            surfaceTexture = SurfaceTextureOverlay.HALFTONE,
            textureIntensity = 0.42f,
            patternIntensity = 1.0f
        ),
        nav = NavConfig(position = NavPosition.LEFT, visible = true, widthDp = 62),
        home = HomeDesktopConfig(
            pillarCards = listOf(
                PillarCardConfig("intelligence", "Intelligence", "Modelos IA y Tavily", true, "#0088EE", "#00B4FF", "auto_awesome"),
                PillarCardConfig("atelier", "Atelier", "Curaduría estética", true, "#FF1E7A", "#FF66B2", "palette"),
                PillarCardConfig("music", "Music", "Spotify Player", true, "#FF6B00", "#FFC700", "music_note"),
                PillarCardConfig("singulus", "Singulus", "Identidades IA", true, "#7ED900", "#00C2D1", "face")
            )
        )
    )

    val experimentalBrutal = OrbitThemeProfile(
        id = "experimental_brutal",
        name = "Experimental Terminal",
        description = "Diseño suizo neo-brutalista: papel hueso, esquinas 0dp, sombras duras, monoespaciado y barra inferior de comandos.",
        isBuiltIn = true,
        global = GlobalVisualConfig(
            primaryHex = "#FF3B00",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#0047FF",
            tertiaryHex = "#111111",
            backgroundHex = "#F3EFE6",
            backgroundSecondaryHex = "#E6DEC8",
            surfaceHex = "#FAF8F2",
            surfaceElevatedHex = "#FFFFFF",
            textPrimaryHex = "#111111",
            textSecondaryHex = "#4A4842",
            borderHex = "#111111",
            glowHex = "#FF3B00",
            isDark = false,
            backgroundGradient = GradientSpec(false, "#F3EFE6", "#E6DEC8", 180f, 0.3f, 1f),
            cardGradient = GradientSpec(false, "#FAF8F2", "#FAF8F2", 180f, 0f, 1f),
            displayFont = OrbitFontChoice.JETBRAINS_MONO,
            bodyFont = OrbitFontChoice.SPACE_GROTESK,
            uppercaseHeaders = true,
            letterSpacingSp = 1.5f,
            displayScaleMultiplier = 1.16f,
            cardCornerDp = 0,
            buttonCornerDp = 0,
            chipCornerDp = 0,
            borderWidthDp = 2.5f,
            borderAlpha = 1.0f,
            materialType = VisualMaterialType.BRUTALIST_INK,
            frameStyle = AestheticFrameStyle.BRUTALIST_INK_BLOCK,
            surfaceAlpha = 1.0f,
            shadowElevationDp = 0,
            hardShadowOffsetDp = 5,
            iconStyle = OrbitIconStyle.SHARP,
            motionStyle = MotionStyle.STEPPED_CRISP,
            animationSpeedMultiplier = 0.5f,
            pressBounceScale = 0.99f,
            wallpaperPattern = WallpaperPatternType.DOT_MATRIX,
            wallpaperImageResKey = "",
            wallpaperOpacity = 0f,
            surfaceTexture = SurfaceTextureOverlay.DOT_MATRIX,
            textureIntensity = 0.48f,
            patternIntensity = 0.85f,
            densityMultiplier = 0.88f,
            screenPaddingDp = 12,
            itemGapDp = 10
        ),
        nav = NavConfig(position = NavPosition.BOTTOM, visible = true, showLabels = true, alpha = 1f),
        search = SearchBarConfig(style = SearchBarStyle.SOLID_CARD, cornerDp = 0, placeholderText = "> BUSCAR_EN_ORBIT"),
        home = HomeDesktopConfig(
            logoPosition = LogoPosition.LEFT,
            layoutMode = HomeLayoutMode.TWO_COLUMNS,
            pillarColumns = 2,
            pillarCards = listOf(
                PillarCardConfig("intelligence", "INTEL", "OPENROUTER / TAVILY", true, "#0047FF", "#0035C5", "auto_awesome"),
                PillarCardConfig("atelier", "ATELIER", "SISTEMA VISUAL", true, "#FF3B00", "#CC2E00", "palette"),
                PillarCardConfig("music", "MUSIC", "SPOTIFY WEB API", true, "#009E60", "#007A4A", "music_note"),
                PillarCardConfig("singulus", "SINGULUS", "IDENTIDADES IA", true, "#111111", "#2D2D2D", "face")
            )
        ),
        intelligence = IntelligencePillarSettings(chatLayout = "TERMINAL"),
        music = MusicPlayerPillarSettings(playerLayout = "STUDIO_DECK", coverCornerDp = 0, controlButtonStyle = "OUTLINE_SHARP")
    )

    val builtInProfiles: List<OrbitThemeProfile> = listOf(
        cosmicGlass,
        minimalistWhite,
        neonCyberDark,
        frutigerMetro,
        experimentalBrutal
    )

    fun findBuiltIn(id: String): OrbitThemeProfile? = builtInProfiles.firstOrNull { it.id == id }

    fun fromAestheticPackage(pkg: AestheticPackage, base: OrbitThemeProfile = cosmicGlass): OrbitThemeProfile {
        val mat = when (pkg.surfaceTreatment) {
            SurfaceTreatment.FROSTED_TRANSLUCENT -> VisualMaterialType.FROSTED_GLASS
            SurfaceTreatment.GLOSSY_ACRYLIC_2000S -> VisualMaterialType.ACRYLIC_GLOSS
            SurfaceTreatment.CHROME_METAL -> VisualMaterialType.CHROME_METAL
            SurfaceTreatment.NEON_WIREFRAME -> VisualMaterialType.NEON_WIRE
            SurfaceTreatment.BRUTALIST_GRID -> VisualMaterialType.BRUTALIST_INK
            SurfaceTreatment.FLAT_EDITORIAL -> VisualMaterialType.SOLID_MATTE
            SurfaceTreatment.LIQUID_OBSIDIAN -> VisualMaterialType.TRANSLUCENT_AIR
        }
        val pat = when (pkg.backgroundPattern) {
            BackgroundPattern.STARFIELD_ORBIT -> WallpaperPatternType.COSMIC_ORBIT
            BackgroundPattern.METRO_VECTOR_SWOOSH -> WallpaperPatternType.METRO_SWOOSH
            BackgroundPattern.SYNTH_GRID_HORIZON -> WallpaperPatternType.SYNTH_GRID
            BackgroundPattern.DOT_MATRIX -> WallpaperPatternType.DOT_MATRIX
            BackgroundPattern.EDITORIAL_PAPER_GRAIN -> WallpaperPatternType.PAPER_GRAIN
            BackgroundPattern.FRUTIGER_AERO_BUBBLES -> WallpaperPatternType.FRUTIGER_AERO_BUBBLES
            BackgroundPattern.ATOMIC_STARBURST -> WallpaperPatternType.ATOMIC_STARBURST
            BackgroundPattern.GLITTER_SPARKLES -> WallpaperPatternType.GLITTER_SPARKLES
            BackgroundPattern.LOMO_LIGHT_LEAKS -> WallpaperPatternType.LOMO_LIGHT_LEAKS
            BackgroundPattern.FOUR_COLORS_QUADRANTS -> WallpaperPatternType.FOUR_COLORS_BLOCKS
        }
        val navPos = NavPosition.fromString(pkg.layout.navPositionName)
        val layoutMode = when (pkg.homeLayout) {
            HomeLayoutStyle.EDITORIAL_MAGAZINE -> HomeLayoutMode.SINGLE_COLUMN
            HomeLayoutStyle.TERMINAL_DECK -> HomeLayoutMode.TWO_COLUMNS
            HomeLayoutStyle.SYNTH_HORIZON -> HomeLayoutMode.FREE_CANVAS
            HomeLayoutStyle.METRO_TILES -> HomeLayoutMode.TWO_COLUMNS
            HomeLayoutStyle.ORBITAL_HUB -> HomeLayoutMode.MASONRY_GRID
        }
        val searchStyle = SearchBarStyle.fromString(pkg.layout.searchBarStyleName)
        val logoPos = LogoPosition.fromString(pkg.layout.logoPositionName)
        val iconStyle = OrbitIconStyle.fromString(pkg.iconography.iconStyleName)

        val updatedPillars = base.home.pillarCards.map { card ->
            when (card.route) {
                "intelligence" -> card.copy(
                    bgStartHex = pkg.departmentAccents.intelligenceHex,
                    bgEndHex = pkg.colors.surfaceElevatedHex
                )
                "atelier" -> card.copy(
                    bgStartHex = pkg.departmentAccents.atelierHex,
                    bgEndHex = pkg.colors.secondaryHex
                )
                "music" -> card.copy(
                    bgStartHex = pkg.departmentAccents.musicHex,
                    bgEndHex = pkg.colors.tertiaryHex
                )
                "singulus" -> card.copy(
                    bgStartHex = pkg.departmentAccents.singulusHex,
                    bgEndHex = pkg.colors.primaryHex
                )
                else -> card
            }
        }

        val styledWidgets = buildWidgetsForLayout(pkg.homeLayout)

        return base.copy(
            id = pkg.id,
            name = pkg.name,
            description = pkg.subtitle,
            isBuiltIn = pkg.isBuiltIn,
            workflowSaver = pkg.workflowSaver,
            global = base.global.copy(
                primaryHex = pkg.colors.primaryHex,
                onPrimaryHex = pkg.colors.onPrimaryHex,
                secondaryHex = pkg.colors.secondaryHex,
                tertiaryHex = pkg.colors.tertiaryHex,
                backgroundHex = pkg.colors.backgroundHex,
                backgroundSecondaryHex = pkg.colors.backgroundSecondaryHex,
                surfaceHex = pkg.colors.surfaceHex,
                surfaceElevatedHex = pkg.colors.surfaceElevatedHex,
                textPrimaryHex = pkg.colors.textPrimaryHex,
                textSecondaryHex = pkg.colors.textSecondaryHex,
                borderHex = pkg.colors.borderHex,
                glowHex = pkg.colors.glowHex,
                isDark = pkg.colors.isDark,
                backgroundGradient = GradientSpec(
                    enabled = true,
                    startHex = pkg.colors.backgroundHex,
                    endHex = pkg.colors.backgroundSecondaryHex,
                    angleDegrees = pkg.lighting.gradientAngleDeg,
                    intensity = pkg.lighting.gradientIntensity,
                    alpha = 1f
                ),
                cardGradient = GradientSpec(
                    enabled = mat != VisualMaterialType.SOLID_MATTE && mat != VisualMaterialType.BRUTALIST_INK,
                    startHex = pkg.colors.surfaceElevatedHex,
                    endHex = pkg.colors.surfaceHex,
                    angleDegrees = (pkg.lighting.gradientAngleDeg + 20f) % 360f,
                    intensity = pkg.lighting.gradientIntensity,
                    alpha = pkg.colors.surfaceAlpha
                ),
                displayFont = pkg.typography.displayFont,
                bodyFont = pkg.typography.bodyFont,
                monoFont = pkg.typography.monoFont,
                fontScale = pkg.typography.fontScale,
                displayScaleMultiplier = pkg.typography.displayScaleMultiplier,
                displayWeight = pkg.typography.displayWeight,
                bodyWeight = pkg.typography.bodyWeight,
                letterSpacingSp = pkg.typography.displayLetterSpacingSp,
                uppercaseHeaders = pkg.typography.uppercaseHeaders,
                cardCornerDp = pkg.shapes.cardCornerDp,
                buttonCornerDp = pkg.shapes.buttonCornerDp,
                chipCornerDp = pkg.shapes.chipCornerDp,
                borderWidthDp = pkg.shapes.borderWidthDp,
                borderAlpha = pkg.shapes.borderAlpha,
                cutCorners = pkg.shapes.cutCorners,
                hardShadowOffsetDp = pkg.shapes.hardShadowOffsetDp,
                surfaceAlpha = pkg.colors.surfaceAlpha,
                materialType = mat,
                frameStyle = pkg.frameStyle,
                shadowElevationDp = pkg.lighting.shadowElevationDp,
                glowIntensity = pkg.lighting.glowIntensity,
                specularStrength = pkg.lighting.specularHighlightStrength,
                vignetteStrength = pkg.lighting.vignetteStrength,
                blurTintStrength = pkg.lighting.blurTintStrength,
                iconStyle = iconStyle,
                iconSizeDp = pkg.iconography.iconSizeDp,
                ornamentStyle = pkg.iconography.ornamentStyle,
                motionStyle = pkg.motionStyle,
                animationSpeedMultiplier = pkg.motion.speedMultiplier,
                pressBounceScale = pkg.motion.pressBounceScale,
                enableDecorAnimations = pkg.motion.enableAmbientAnimation,
                wallpaperPattern = pat,
                wallpaperImageResKey = pkg.heroDrawableKey,
                wallpaperCustomUri = pkg.customWallpaperUri,
                wallpaperOpacity = if (pkg.customWallpaperUri.isNotBlank() || pkg.heroDrawableKey.isNotBlank()) 0.84f else 0f,
                patternIntensity = pkg.layout.patternIntensity,
                textureOverlay = pkg.layout.surfaceTexture != SurfaceTextureOverlay.NONE,
                surfaceTexture = pkg.layout.surfaceTexture,
                textureIntensity = pkg.layout.textureIntensity,
                densityMultiplier = pkg.layout.densityMultiplier,
                screenPaddingDp = pkg.layout.screenPaddingDp,
                itemGapDp = pkg.layout.itemGapDp
            ),
            nav = base.nav.copy(
                position = navPos,
                chromeStyle = pkg.navChrome,
                widthDp = pkg.layout.navWidthDp,
                showLabels = pkg.layout.navShowLabels,
                alpha = pkg.colors.surfaceAlpha.coerceIn(0.68f, 0.98f)
            ),
            search = base.search.copy(
                style = searchStyle,
                cornerDp = pkg.shapes.chipCornerDp.coerceIn(0, 50)
            ),
            home = base.home.copy(
                logoPosition = logoPos,
                layoutMode = layoutMode,
                pillarColumns = pkg.layout.pillarColumns.coerceIn(1, 4),
                widgets = styledWidgets,
                pillarCards = updatedPillars
            ),
            intelligence = base.intelligence.copy(
                chatLayout = pkg.layout.intelligenceChatLayout
            ),
            atelier = base.atelier.copy(
                catalogLayout = pkg.layout.atelierCatalogLayout
            ),
            music = base.music.copy(
                playerLayout = pkg.layout.musicPlayerLayout,
                controlButtonStyle = pkg.layout.musicControlStyle,
                coverCornerDp = pkg.shapes.chipCornerDp.coerceIn(0, 50)
            ),
            singulus = base.singulus.copy(
                galleryLayout = pkg.layout.singulusGalleryLayout,
                portraitCornerDp = pkg.shapes.cardCornerDp.coerceIn(0, 40)
            )
        )
    }

    private fun buildWidgetsForLayout(layout: HomeLayoutStyle): List<HomeWidgetConfig> = when (layout) {
        HomeLayoutStyle.EDITORIAL_MAGAZINE -> listOf(
            HomeWidgetConfig("w_hero", HomeWidgetType.HERO_BANNER, "Portada Editorial", visible = true, sizeSpan = 2, heightDp = 240),
            HomeWidgetConfig("w_atelier", HomeWidgetType.ATELIER_SHOWCASE, "Vitrina Atelier", visible = true, sizeSpan = 2, heightDp = 180),
            HomeWidgetConfig("w_intel", HomeWidgetType.INTELLIGENCE_WIDGET, "Intelligence", visible = true, sizeSpan = 2, heightDp = 148),
            HomeWidgetConfig("w_player", HomeWidgetType.PLAYER_WIDGET, "Music Player", visible = true, sizeSpan = 2, heightDp = 186),
            HomeWidgetConfig("w_pillars", HomeWidgetType.PILLARS_GRID, "Cuatro Pilares", visible = true, sizeSpan = 2, heightDp = 132),
            HomeWidgetConfig("w_singulus", HomeWidgetType.SINGULUS_WIDGET, "Singulus", visible = true, sizeSpan = 2, heightDp = 148),
            HomeWidgetConfig("w_collections", HomeWidgetType.COLLECTIONS_WIDGET, "Colecciones", visible = true, sizeSpan = 2, heightDp = 120),
            HomeWidgetConfig("w_strip", HomeWidgetType.AESTHETIC_STRIP, "Estilos rápidos", visible = true, sizeSpan = 2, heightDp = 96),
            HomeWidgetConfig("w_clock", HomeWidgetType.CLOCK_TELEMETRY, "Telemetría 35mm", visible = true, sizeSpan = 2, heightDp = 96)
        )
        HomeLayoutStyle.TERMINAL_DECK -> listOf(
            HomeWidgetConfig("w_clock", HomeWidgetType.CLOCK_TELEMETRY, "Reloj Sistema", visible = true, sizeSpan = 2, heightDp = 94),
            HomeWidgetConfig("w_hero", HomeWidgetType.HERO_BANNER, "Ventana ORBIT.SYS", visible = true, sizeSpan = 2, heightDp = 216),
            HomeWidgetConfig("w_pillars", HomeWidgetType.PILLARS_GRID, "Módulos", visible = true, sizeSpan = 2, heightDp = 128),
            HomeWidgetConfig("w_intel", HomeWidgetType.INTELLIGENCE_WIDGET, "Intelligence", visible = true, sizeSpan = 1, heightDp = 152),
            HomeWidgetConfig("w_singulus", HomeWidgetType.SINGULUS_WIDGET, "Singulus", visible = true, sizeSpan = 1, heightDp = 152),
            HomeWidgetConfig("w_player", HomeWidgetType.PLAYER_WIDGET, "Audio Deck", visible = true, sizeSpan = 2, heightDp = 188),
            HomeWidgetConfig("w_atelier", HomeWidgetType.ATELIER_SHOWCASE, "Atelier", visible = true, sizeSpan = 1, heightDp = 182),
            HomeWidgetConfig("w_collections", HomeWidgetType.COLLECTIONS_WIDGET, "Archivo", visible = true, sizeSpan = 1, heightDp = 182),
            HomeWidgetConfig("w_strip", HomeWidgetType.AESTHETIC_STRIP, "Estilos", visible = true, sizeSpan = 2, heightDp = 96)
        )
        HomeLayoutStyle.METRO_TILES -> listOf(
            HomeWidgetConfig("w_hero", HomeWidgetType.HERO_BANNER, "Encabezado Pop", visible = true, sizeSpan = 2, heightDp = 230),
            HomeWidgetConfig("w_player", HomeWidgetType.PLAYER_WIDGET, "Jukebox / Player", visible = true, sizeSpan = 1, heightDp = 204),
            HomeWidgetConfig("w_atelier", HomeWidgetType.ATELIER_SHOWCASE, "Vitrina Atelier", visible = true, sizeSpan = 1, heightDp = 204),
            HomeWidgetConfig("w_pillars", HomeWidgetType.PILLARS_GRID, "Pilares Metro", visible = true, sizeSpan = 2, heightDp = 128),
            HomeWidgetConfig("w_intel", HomeWidgetType.INTELLIGENCE_WIDGET, "Intelligence", visible = true, sizeSpan = 1, heightDp = 148),
            HomeWidgetConfig("w_singulus", HomeWidgetType.SINGULUS_WIDGET, "Singulus", visible = true, sizeSpan = 1, heightDp = 148),
            HomeWidgetConfig("w_strip", HomeWidgetType.AESTHETIC_STRIP, "Perfiles rápidos", visible = true, sizeSpan = 2, heightDp = 96),
            HomeWidgetConfig("w_collections", HomeWidgetType.COLLECTIONS_WIDGET, "Colecciones", visible = true, sizeSpan = 2, heightDp = 120),
            HomeWidgetConfig("w_clock", HomeWidgetType.CLOCK_TELEMETRY, "Reloj", visible = false, sizeSpan = 2, heightDp = 96)
        )
        HomeLayoutStyle.SYNTH_HORIZON -> listOf(
            HomeWidgetConfig("w_strip", HomeWidgetType.AESTHETIC_STRIP, "Estilos rápidos", visible = true, sizeSpan = 2, heightDp = 96),
            HomeWidgetConfig("w_hero", HomeWidgetType.HERO_BANNER, "Portal ORBIT", visible = true, sizeSpan = 2, heightDp = 246),
            HomeWidgetConfig("w_pillars", HomeWidgetType.PILLARS_GRID, "Cuatro Pilares", visible = true, sizeSpan = 2, heightDp = 132),
            HomeWidgetConfig("w_singulus", HomeWidgetType.SINGULUS_WIDGET, "Singulus", visible = true, sizeSpan = 1, heightDp = 150),
            HomeWidgetConfig("w_intel", HomeWidgetType.INTELLIGENCE_WIDGET, "Intelligence", visible = true, sizeSpan = 1, heightDp = 150),
            HomeWidgetConfig("w_atelier", HomeWidgetType.ATELIER_SHOWCASE, "Atelier", visible = true, sizeSpan = 1, heightDp = 198),
            HomeWidgetConfig("w_player", HomeWidgetType.PLAYER_WIDGET, "Player", visible = true, sizeSpan = 1, heightDp = 198),
            HomeWidgetConfig("w_collections", HomeWidgetType.COLLECTIONS_WIDGET, "Colecciones", visible = true, sizeSpan = 2, heightDp = 120),
            HomeWidgetConfig("w_clock", HomeWidgetType.CLOCK_TELEMETRY, "Telemetría", visible = true, sizeSpan = 2, heightDp = 96)
        )
        HomeLayoutStyle.ORBITAL_HUB -> HomeDesktopConfig.defaultHomeWidgets()
    }
}
