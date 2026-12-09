package com.example.atelier

object AestheticCatalog {

    val frutigerAero = AestheticPackage(
        id = "frutiger_aero",
        name = "Frutiger Aero",
        subtitle = "Vidrio translúcido, azul cielo, verde hierba vívido, burbujas de agua y optimismo eco-tech",
        era = "2004–2013",
        originSummary = "Estética documentada de la era Web 2.0 Gloss y sistemas operativos de mediados de los 2000 (Windows Vista/7 Aero y Mac OS X Aqua), bautizada por combinar la tipografía humanista de Adrian Frutiger con vidrio traslúcido, reflejos especulares y naturaleza macro.",
        culturalAssociations = "Windows Aero Glass, primeros iOS skeumórficos, consolas Wii/DS, burbujas flotantes, peces tropicales, cielos despejados con nubes y lentes bokeh.",
        visualPhilosophy = "Armonía utópica donde la tecnología se siente limpia, humana y luminosa: paneles vítreos brillantes, gradientes azul agua y verde orgánico con destellos solares.",
        materials = listOf("Vidrio Aero translúcido", "Plástico gloss Web 2.0", "Gotas de agua y burbujas", "Reflejo especular"),
        principles = listOf(
            "Paleta saturada y luminosa de azul cielo, aqua cian y verde hoja.",
            "Superficies redondeadas con brillo superior tipo cristal líquido.",
            "Tipografía orgánica amable y navegación en cápsula translúcida."
        ),
        relatedAesthetics = listOf("Frutiger Metro", "Frutiger Eco", "Aqua", "Web 2.0 Gloss"),
        variations = listOf("Frutiger Eco", "Helvetica Aqua Aero", "Dark Aero"),
        sourceAttribution = "Referencia histórica documentada (Aesthetics Wiki: Frutiger Aero / Windows Aero & Aqua).",
        heroDrawableKey = "img_atelier_frutiger_aero",
        colors = AestheticColorTokens(
            backgroundHex = "#D8F3FF",
            backgroundSecondaryHex = "#9BE2FF",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#EBFAFF",
            surfaceAlpha = 0.74f,
            primaryHex = "#0084E8",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#2EB82E",
            tertiaryHex = "#00B8D4",
            textPrimaryHex = "#082942",
            textSecondaryHex = "#245A7A",
            borderHex = "#FFFFFF",
            glowHex = "#4CC9F0",
            isDark = false
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            monoFont = OrbitFontChoice.JETBRAINS_MONO,
            uppercaseHeaders = false,
            displayLetterSpacingSp = -0.35f,
            displayWeight = 700,
            bodyWeight = 400,
            fontScale = 1.02f,
            displayScaleMultiplier = 1.14f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 28,
            buttonCornerDp = 28,
            chipCornerDp = 22,
            borderWidthDp = 1.6f,
            borderAlpha = 0.85f,
            cutCorners = false,
            hardShadowOffsetDp = 0
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 12,
            glowIntensity = 0.55f,
            gradientAngleDeg = 145f,
            gradientIntensity = 0.96f,
            specularHighlightStrength = 0.92f,
            vignetteStrength = 0f,
            blurTintStrength = 0.82f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "ROUNDED",
            iconSizeDp = 23,
            ornamentStyle = AestheticOrnamentStyle.AERO_ORBS
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 0.92f,
            pressBounceScale = 0.94f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 1.08f,
            screenPaddingDp = 18,
            itemGapDp = 14,
            navPositionName = "LEFT",
            navWidthDp = 66,
            navShowLabels = false,
            searchBarStyleName = "FROSTED_PILL",
            logoPositionName = "CENTER",
            pillarColumns = 4,
            intelligenceChatLayout = "BUBBLES",
            musicPlayerLayout = "COSMIC_CARD",
            musicControlStyle = "GLASS_PILL",
            singulusGalleryLayout = "LIST",
            atelierCatalogLayout = "CARDS",
            surfaceTexture = SurfaceTextureOverlay.NONE,
            textureIntensity = 0f,
            patternIntensity = 0.95f
        ),
        surfaceTreatment = SurfaceTreatment.GLOSSY_ACRYLIC_2000S,
        homeLayout = HomeLayoutStyle.ORBITAL_HUB,
        navChrome = NavChromeStyle.FLOATING_CAPSULE,
        backgroundPattern = BackgroundPattern.FRUTIGER_AERO_BUBBLES,
        motionStyle = MotionStyle.FLUID_GLIDE,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#0088E8",
            atelierHex = "#00B4D8",
            musicHex = "#34B233",
            singulusHex = "#FF8C42"
        ),
        frameStyle = AestheticFrameStyle.AERO_AQUA_GLASS,
        isBuiltIn = true
    )

    val frutigerMetro = AestheticPackage(
        id = "frutiger_metro",
        name = "Frutiger Metro",
        subtitle = "Vector maximalismo 2000s: base blanca luminosa, florituras arcoíris, globos gloss, estrellas pop y música",
        era = "2006–2011",
        originSummary = "Evolución gráfica vectorial y pop-maximalista de finales de los 2000 (documentada en Aesthetics Wiki). Caracterizada por fondos blancos brillantes cargados de florituras curvilíneas multicolor, anillos concéntricos, estrellas con contorno oscuro, globos terráqueos gloss, altavoces, guitarras y siluetas urbanas.",
        culturalAssociations = "Cultura iPod/Zune, portadas pop/electrónicas de 2007–2009, gráficos Vectorheart, collage musical maximalista con estrellas pop, altavoces y palmeras.",
        visualPhilosophy = "Energía optimista maximalista: fondo limpio luminoso con explosiones de curvas arcoíris (cian, fucsia, amarillo sol, lima y naranja), contornos de tinta nítidos, anillos concéntricos y brillos especulares.",
        materials = listOf("Gráficos Vectorheart gloss", "Plástico acrílico multicolor", "Contornos ink pop", "Reflejos especulares blancos"),
        principles = listOf(
            "Base luminosa blanca con acentos multicolor saturados (azul globo, fucsia, amarillo, lima y naranja).",
            "Florituras en espiral, anillos concéntricos y estrellas de cinco puntas con borde nítido.",
            "Tarjetas acrílicas brillantes con contorno definido y micro-sombra pop."
        ),
        relatedAesthetics = listOf("Vectorheart", "Frutiger Aero", "Y2K Futurism", "Pop Collage"),
        variations = listOf("Vectorflourish", "Pop Metro", "Funky Metro"),
        sourceAttribution = "Referencia histórica documentada en Aesthetics Wiki (Frutiger Metro / Vectorflourish 2007).",
        heroDrawableKey = "img_atelier_frutiger_metro_pop",
        colors = AestheticColorTokens(
            backgroundHex = "#FAFDFF",
            backgroundSecondaryHex = "#E5F4FF",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#FFFBE8",
            surfaceAlpha = 0.90f,
            primaryHex = "#0088EE",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#FF1E7A",
            tertiaryHex = "#7ED900",
            textPrimaryHex = "#0B1E36",
            textSecondaryHex = "#345270",
            borderHex = "#0B1E36",
            glowHex = "#FFC700",
            isDark = false
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.OUTFIT,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            monoFont = OrbitFontChoice.JETBRAINS_MONO,
            uppercaseHeaders = false,
            displayLetterSpacingSp = -0.35f,
            displayWeight = 800,
            bodyWeight = 400,
            fontScale = 1.0f,
            displayScaleMultiplier = 1.18f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 22,
            buttonCornerDp = 22,
            chipCornerDp = 18,
            borderWidthDp = 1.9f,
            borderAlpha = 0.92f,
            cutCorners = false,
            hardShadowOffsetDp = 3
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 6,
            glowIntensity = 0.45f,
            gradientAngleDeg = 135f,
            gradientIntensity = 0.95f,
            specularHighlightStrength = 0.88f,
            vignetteStrength = 0f,
            blurTintStrength = 0.50f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "FILLED",
            iconSizeDp = 22,
            ornamentStyle = AestheticOrnamentStyle.METRO_ARCS
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 1.18f,
            pressBounceScale = 0.94f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 0.96f,
            screenPaddingDp = 14,
            itemGapDp = 11,
            navPositionName = "LEFT",
            navWidthDp = 66,
            navShowLabels = true,
            searchBarStyleName = "FROSTED_PILL",
            logoPositionName = "LEFT",
            pillarColumns = 2,
            intelligenceChatLayout = "BUBBLES",
            musicPlayerLayout = "COSMIC_CARD",
            musicControlStyle = "FILLED_CIRCLE",
            singulusGalleryLayout = "GRID",
            atelierCatalogLayout = "COMPACT_GRID",
            surfaceTexture = SurfaceTextureOverlay.HALFTONE,
            textureIntensity = 0.42f,
            patternIntensity = 1.0f
        ),
        surfaceTreatment = SurfaceTreatment.GLOSSY_ACRYLIC_2000S,
        homeLayout = HomeLayoutStyle.METRO_TILES,
        navChrome = NavChromeStyle.DOCK_BAR,
        backgroundPattern = BackgroundPattern.METRO_VECTOR_SWOOSH,
        motionStyle = MotionStyle.SPRING_SNAPPY,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#0088EE",
            atelierHex = "#FF1E7A",
            musicHex = "#FF6B00",
            singulusHex = "#7ED900"
        ),
        frameStyle = AestheticFrameStyle.METRO_VECTOR_POP,
        isBuiltIn = true
    )

    val americanKitsch = AestheticPackage(
        id = "american_kitsch",
        name = "American Kitsch",
        subtitle = "Diner mid-century 50s-60s: crema mantequilla, menta Formica, rojo cereza y cromo pulido",
        era = "1950s–1960s",
        originSummary = "Estética estadounidense de posguerra nacida con el auge de los diners de carretera, la arquitectura Googie, el diseño Space Age y la cultura pop doméstica de los años 50 y 60. Combina pasteles alegres con rojo cereza, turquesa y motivos atómicos.",
        culturalAssociations = "Diners de cromo y vinilo, mesas Formica búmeran, letreros de neón retro, flamencos rosas, relojes starburst (sputniks) y tipografía publicitaria juguetona.",
        visualPhilosophy = "Exuberancia optimista y teatralidad camp: tarjetas con borde definido, sombra sólida retro, pasteles menta-crema contrastados con rojo cereza y cromo de jukebox.",
        materials = listOf("Formica pastel", "Vinilo rojo cereza", "Cromo pulido", "Neón de diner"),
        principles = listOf(
            "Juxtaposición de crema cálida y menta con rojo cereza y turquesa.",
            "Motivos de estrellas atómicas, búmerans curvos y lunares.",
            "Bordes gruesos y sombra sólida desplazada estilo rótulo de diner 1958."
        ),
        relatedAesthetics = listOf("Googie", "Atomic Age", "Mid-Century Modern", "Retro Diner"),
        variations = listOf("1950s Suburbia", "Atomic Space Age", "Tiki Lounge"),
        sourceAttribution = "Referencia histórica documentada (Mid-Century American Kitsch / Googie & Atomic Age).",
        heroDrawableKey = "img_atelier_american_kitsch",
        colors = AestheticColorTokens(
            backgroundHex = "#FFF4D4",
            backgroundSecondaryHex = "#CBEFE6",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#FFEFEA",
            surfaceAlpha = 0.98f,
            primaryHex = "#E63946",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#00A896",
            tertiaryHex = "#F77F00",
            textPrimaryHex = "#241914",
            textSecondaryHex = "#6B4E42",
            borderHex = "#241914",
            glowHex = "#F77F00",
            isDark = false
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.RIGHTEOUS,
            bodyFont = OrbitFontChoice.FREDOKA,
            monoFont = OrbitFontChoice.COURIER_PRIME,
            uppercaseHeaders = false,
            displayLetterSpacingSp = 0.6f,
            displayWeight = 700,
            bodyWeight = 400,
            fontScale = 1.04f,
            displayScaleMultiplier = 1.24f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 20,
            buttonCornerDp = 26,
            chipCornerDp = 16,
            borderWidthDp = 2.4f,
            borderAlpha = 1.0f,
            cutCorners = false,
            hardShadowOffsetDp = 5
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 0,
            glowIntensity = 0.15f,
            gradientAngleDeg = 170f,
            gradientIntensity = 0.72f,
            specularHighlightStrength = 0.78f,
            vignetteStrength = 0f,
            blurTintStrength = 0.25f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "ROUNDED",
            iconSizeDp = 23,
            ornamentStyle = AestheticOrnamentStyle.ATOMIC_STARBURST
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 1.18f,
            pressBounceScale = 0.93f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 1.05f,
            screenPaddingDp = 16,
            itemGapDp = 14,
            navPositionName = "TOP",
            navWidthDp = 64,
            navShowLabels = true,
            searchBarStyleName = "SOLID_CARD",
            logoPositionName = "CENTER",
            pillarColumns = 2,
            intelligenceChatLayout = "EDITORIAL",
            musicPlayerLayout = "VINYL_ORBIT",
            musicControlStyle = "FILLED_CIRCLE",
            singulusGalleryLayout = "SPOTLIGHT",
            atelierCatalogLayout = "MAGAZINE",
            surfaceTexture = SurfaceTextureOverlay.DOT_MATRIX,
            textureIntensity = 0.45f,
            patternIntensity = 0.95f
        ),
        surfaceTreatment = SurfaceTreatment.CHROME_METAL,
        homeLayout = HomeLayoutStyle.METRO_TILES,
        navChrome = NavChromeStyle.DOCK_BAR,
        backgroundPattern = BackgroundPattern.ATOMIC_STARBURST,
        motionStyle = MotionStyle.SPRING_SNAPPY,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#00A896",
            atelierHex = "#E63946",
            musicHex = "#F77F00",
            singulusHex = "#D946EF"
        ),
        frameStyle = AestheticFrameStyle.KITSCH_DINER_CHROME,
        isBuiltIn = true
    )

    val glitterGraphics = AestheticPackage(
        id = "glitter_graphics",
        name = "Glitter Graphics",
        subtitle = "Cultura web 2000s estilo Blingee y MySpace: rosa fucsia, destellos diamante y pixel blinkies",
        era = "2001–2009",
        originSummary = "Subcultura visual de la web temprana (MySpace, Blingee, Neopets, Hi5 y foros) definida por la autoexpresión DIY maximalista: textos con brillantina, blinkies parpadeantes, sellos pixel art y destellos de estrella sobre fondos oscuros aterciopelados.",
        culturalAssociations = "Blingee, perfiles HTML de MySpace, texto glitter animado, blinkies 150x20px, estética Scene/McBling y destellos iridiscentes.",
        visualPhilosophy = "Antiminimalismo deslumbrante: máximo contraste entre fondo noche púrpura, rosa eléctrico (#FF2A9D), cian holográfico, tipografía pixelada y racimos de destellos luminosos.",
        materials = listOf("Brillantina digital", "Foil iridiscente", "Terciopelo negro-púrpura", "Cromo 2000s"),
        principles = listOf(
            "Contraste eléctrico de fucsia, cian y lima neón sobre fondo nocturno.",
            "Destellos de diamante en cuatro puntas y marcos tipo blinkie.",
            "Tipografía pixel/Y2K en mayúsculas con brillo de neón activo."
        ),
        relatedAesthetics = listOf("McBling", "Scene", "Old Web", "Webcore"),
        variations = listOf("Princess Glitter", "Scene Sparkle", "Rainbow Holo"),
        sourceAttribution = "Referencia histórica documentada (Aesthetics Wiki: Glitter Graphics / Blingee & 2000s Web).",
        heroDrawableKey = "img_atelier_glitter_graphics",
        colors = AestheticColorTokens(
            backgroundHex = "#12021C",
            backgroundSecondaryHex = "#2E0648",
            surfaceHex = "#1F0733",
            surfaceElevatedHex = "#3B0D5C",
            surfaceAlpha = 0.88f,
            primaryHex = "#FF2A9D",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#00F5D4",
            tertiaryHex = "#FFD6FF",
            textPrimaryHex = "#FFF5FC",
            textSecondaryHex = "#F7B8E8",
            borderHex = "#FF70D0",
            glowHex = "#FF2A9D",
            isDark = true
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.SILKSCREEN,
            bodyFont = OrbitFontChoice.SPACE_GROTESK,
            monoFont = OrbitFontChoice.SILKSCREEN,
            uppercaseHeaders = true,
            displayLetterSpacingSp = 1.1f,
            displayWeight = 700,
            bodyWeight = 400,
            fontScale = 0.96f,
            displayScaleMultiplier = 1.12f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 14,
            buttonCornerDp = 24,
            chipCornerDp = 8,
            borderWidthDp = 2.2f,
            borderAlpha = 1.0f,
            cutCorners = false,
            hardShadowOffsetDp = 0
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 14,
            glowIntensity = 0.98f,
            gradientAngleDeg = 135f,
            gradientIntensity = 1.0f,
            specularHighlightStrength = 0.95f,
            vignetteStrength = 0.20f,
            blurTintStrength = 0.55f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "FILLED",
            iconSizeDp = 22,
            ornamentStyle = AestheticOrnamentStyle.GLITTER_SPARKLES
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 1.35f,
            pressBounceScale = 0.92f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 0.92f,
            screenPaddingDp = 12,
            itemGapDp = 10,
            navPositionName = "BOTTOM",
            navWidthDp = 64,
            navShowLabels = true,
            searchBarStyleName = "OUTLINED_BOX",
            logoPositionName = "CENTER",
            pillarColumns = 2,
            intelligenceChatLayout = "BUBBLES",
            musicPlayerLayout = "VINYL_ORBIT",
            musicControlStyle = "GLASS_PILL",
            singulusGalleryLayout = "GRID",
            atelierCatalogLayout = "COMPACT_GRID",
            surfaceTexture = SurfaceTextureOverlay.SCANLINES,
            textureIntensity = 0.52f,
            patternIntensity = 1.0f
        ),
        surfaceTreatment = SurfaceTreatment.NEON_WIREFRAME,
        homeLayout = HomeLayoutStyle.SYNTH_HORIZON,
        navChrome = NavChromeStyle.ORB_RAIL,
        backgroundPattern = BackgroundPattern.GLITTER_SPARKLES,
        motionStyle = MotionStyle.SPRING_SNAPPY,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#00F5D4",
            atelierHex = "#FF2A9D",
            musicHex = "#B8FF2C",
            singulusHex = "#FFD166"
        ),
        frameStyle = AestheticFrameStyle.GLITTER_Y2K_BLING,
        isBuiltIn = true
    )

    val lomo = AestheticPackage(
        id = "lomo",
        name = "Lomo",
        subtitle = "Lomografía analógica 35mm: proceso cruzado esmeralda-ámbar, fugas de luz y viñeta oscura",
        era = "1991–Presente",
        originSummary = "Estética fotográfica surgida con las cámaras analógicas Lomo LC-A, Holga y Diana. Celebra la imperfección óptica como expresión artística: saturación intensa, proceso cruzado E-6/C-41 (sombras verde-cian y luces cálidas), grano fílmico, viñeteado oscuro y fugas de luz rojas o naranjas.",
        culturalAssociations = "Cámaras Lomo LC-A y Holga, película de 35mm cruzada, fotografía callejera espontánea, fugas de luz quemadas en ámbar y sellos de fecha analógicos.",
        visualPhilosophy = "Intimidad analógica sin pulido estéril: sombras profundas en petróleo/esmeralda, quemados de luz ámbar y coral en los bordes, grano táctil y viñeteado envolvente.",
        materials = listOf("Película 35mm E-6/C-41", "Óptica Holga / LC-A", "Fugas de luz ámbar", "Grano analógico"),
        principles = listOf(
            "Viñeta oscura periférica y marco con perforaciones de carrete 35mm.",
            "Desplazamiento cromático cruzado entre esmeralda oscuro y ámbar cálido.",
            "Tipografía de sello técnico Courier Prime en columna editorial pausada."
        ),
        relatedAesthetics = listOf("Analog Photography", "Cross-Processing", "Lo-Fi Film"),
        variations = listOf("X-Pro Green", "Redscale", "LomoChrome Purple"),
        sourceAttribution = "Referencia histórica documentada (Lomography / Lomo LC-A & Cross-Processed Film).",
        heroDrawableKey = "img_atelier_lomo",
        colors = AestheticColorTokens(
            backgroundHex = "#071413",
            backgroundSecondaryHex = "#112D2B",
            surfaceHex = "#0F2120",
            surfaceElevatedHex = "#1A3533",
            surfaceAlpha = 0.90f,
            primaryHex = "#FF5E1A",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#FFD166",
            tertiaryHex = "#00D4AA",
            textPrimaryHex = "#FBF5EA",
            textSecondaryHex = "#BACCC7",
            borderHex = "#48746D",
            glowHex = "#FF5E1A",
            isDark = true
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.DM_SERIF_DISPLAY,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            monoFont = OrbitFontChoice.COURIER_PRIME,
            uppercaseHeaders = false,
            displayLetterSpacingSp = 0.25f,
            displayWeight = 700,
            bodyWeight = 400,
            fontScale = 1.02f,
            displayScaleMultiplier = 1.28f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 2,
            buttonCornerDp = 2,
            chipCornerDp = 2,
            borderWidthDp = 1.6f,
            borderAlpha = 0.85f,
            cutCorners = false,
            hardShadowOffsetDp = 0
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 6,
            glowIntensity = 0.42f,
            gradientAngleDeg = 165f,
            gradientIntensity = 0.92f,
            specularHighlightStrength = 0.06f,
            vignetteStrength = 0.72f,
            blurTintStrength = 0.35f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "OUTLINED",
            iconSizeDp = 20,
            ornamentStyle = AestheticOrnamentStyle.LOMO_FILM_FRAME
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 0.72f,
            pressBounceScale = 0.98f,
            enableAmbientAnimation = false
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 1.12f,
            screenPaddingDp = 20,
            itemGapDp = 16,
            navPositionName = "RIGHT",
            navWidthDp = 58,
            navShowLabels = false,
            searchBarStyleName = "MINIMAL_LINE",
            logoPositionName = "LEFT",
            pillarColumns = 1,
            intelligenceChatLayout = "EDITORIAL",
            musicPlayerLayout = "STUDIO_DECK",
            musicControlStyle = "OUTLINE_SHARP",
            singulusGalleryLayout = "SPOTLIGHT",
            atelierCatalogLayout = "MAGAZINE",
            surfaceTexture = SurfaceTextureOverlay.FILM_GRAIN,
            textureIntensity = 0.74f,
            patternIntensity = 0.98f
        ),
        surfaceTreatment = SurfaceTreatment.LIQUID_OBSIDIAN,
        homeLayout = HomeLayoutStyle.EDITORIAL_MAGAZINE,
        navChrome = NavChromeStyle.DOCK_BAR,
        backgroundPattern = BackgroundPattern.LOMO_LIGHT_LEAKS,
        motionStyle = MotionStyle.FLUID_GLIDE,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#00D4AA",
            atelierHex = "#FF5E1A",
            musicHex = "#FFD166",
            singulusHex = "#E0218A"
        ),
        frameStyle = AestheticFrameStyle.LOMO_FILM_STRIP,
        isBuiltIn = true
    )

    val vaporwave = AestheticPackage(
        id = "vaporwave",
        name = "Vaporwave",
        subtitle = "Atardeceres neón magenta-turquesa, rejillas retro 1989 y geometría nostálgica",
        era = "1989 / Web 2011–2016",
        originSummary = "Movimiento artístico y musical nacido a inicios de los 2010 (documentado en Aesthetics Wiki): nostalgia de centros comerciales de los 80-90, gráficos CGI tempranos, soles divididos sobre el horizonte y tipografía retrofuturista.",
        culturalAssociations = "VHS, audio chillwave, centros comerciales retro, gráficos SGI, estatuaria clásica contrastada con neón cian y rosa.",
        visualPhilosophy = "Contrastes cromáticos crepusculares entre rosa eléctrico (#FF71CE), cian pastel (#01CDFE) y púrpura (#B967FF) sobre cuadrículas en perspectiva con scanlines CRT.",
        materials = listOf("Neón crepuscular", "Cromo retro", "Scanlines VHS", "Gradientes solares"),
        principles = listOf(
            "Horizonte dividido con sol segmentado y retícula infinita.",
            "Paleta icónica magenta, cian eléctrico, lavanda y amarillo sol.",
            "Superficies recortadas con scanlines VHS y terminales de comando."
        ),
        relatedAesthetics = listOf("Synthwave", "Outrun", "Seapunk", "Mallsoft"),
        variations = listOf("Mallsoft", "Simpsonwave", "Late Night Lo-Fi"),
        sourceAttribution = "Referencia histórica documentada en Aesthetics Wiki (Vaporwave).",
        heroDrawableKey = "img_atelier_vaporwave",
        colors = AestheticColorTokens(
            backgroundHex = "#180530",
            backgroundSecondaryHex = "#350C60",
            surfaceHex = "#240B47",
            surfaceElevatedHex = "#39136E",
            surfaceAlpha = 0.86f,
            primaryHex = "#FF71CE",
            onPrimaryHex = "#180530",
            secondaryHex = "#01CDFE",
            tertiaryHex = "#FFFB96",
            textPrimaryHex = "#FFF6FF",
            textSecondaryHex = "#D8B4FE",
            borderHex = "#01CDFE",
            glowHex = "#FF71CE",
            isDark = true
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.CHAKRA_PETCH,
            bodyFont = OrbitFontChoice.SPACE_GROTESK,
            monoFont = OrbitFontChoice.JETBRAINS_MONO,
            uppercaseHeaders = true,
            displayLetterSpacingSp = 2.0f,
            displayWeight = 800,
            bodyWeight = 400,
            fontScale = 1.0f,
            displayScaleMultiplier = 1.22f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 2,
            buttonCornerDp = 2,
            chipCornerDp = 2,
            borderWidthDp = 2.0f,
            borderAlpha = 0.95f,
            cutCorners = false,
            hardShadowOffsetDp = 3
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 10,
            glowIntensity = 0.92f,
            gradientAngleDeg = 180f,
            gradientIntensity = 0.98f,
            specularHighlightStrength = 0.42f,
            vignetteStrength = 0.24f,
            blurTintStrength = 0.45f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "SHARP",
            iconSizeDp = 22,
            ornamentStyle = AestheticOrnamentStyle.VAPOR_CRT_BADGE
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 0.85f,
            pressBounceScale = 0.96f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 0.95f,
            screenPaddingDp = 14,
            itemGapDp = 12,
            navPositionName = "BOTTOM",
            navWidthDp = 60,
            navShowLabels = true,
            searchBarStyleName = "OUTLINED_BOX",
            logoPositionName = "RIGHT",
            pillarColumns = 2,
            intelligenceChatLayout = "TERMINAL",
            musicPlayerLayout = "STUDIO_DECK",
            musicControlStyle = "OUTLINE_SHARP",
            singulusGalleryLayout = "GRID",
            atelierCatalogLayout = "CARDS",
            surfaceTexture = SurfaceTextureOverlay.SCANLINES,
            textureIntensity = 0.65f,
            patternIntensity = 1.0f
        ),
        surfaceTreatment = SurfaceTreatment.NEON_WIREFRAME,
        homeLayout = HomeLayoutStyle.TERMINAL_DECK,
        navChrome = NavChromeStyle.DOCK_BAR,
        backgroundPattern = BackgroundPattern.SYNTH_GRID_HORIZON,
        motionStyle = MotionStyle.STEPPED_CRISP,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#01CDFE",
            atelierHex = "#FF71CE",
            musicHex = "#B967FF",
            singulusHex = "#FFFB96"
        ),
        frameStyle = AestheticFrameStyle.RETRO_OS_BEVEL,
        isBuiltIn = true
    )

    val fourColours = AestheticPackage(
        id = "four_colours",
        name = "4 Colours",
        subtitle = "Pop Superflat 2003–2010: bloques amarillo, azul cielo, fucsia y verde lima con siluetas negras",
        era = "2003–2010",
        originSummary = "Estética gráfica de mediados de los 2000 (documentada en Aesthetics Wiki y CARI, también conocida como Funky Seasons). Popularizada mundialmente por la campaña iPod Silhouette de Apple (2003–2008) y el diseño pop japonés de electrónica de consumo: cuatro cuadrantes cromáticos saturados, siluetas danzantes en negro puro y cables o reproductores en blanco nítido.",
        culturalAssociations = "Campaña iPod Silhouette (2003–2008), Funky Seasons, Superflat Pop, diseño gráfico de música portátil y cultura pop de mediados de los 2000.",
        visualPhilosophy = "Energía musical directa sin sombras sucias: cuatro colores primarios/pop hiper-vibrantes (amarillo oro, azul cielo, rosa fucsia y verde lima) equilibrados por blanco puro y siluetas negro azabache.",
        materials = listOf("Bloques Pop 2x2", "Siluetas Negro Puro", "Acentos Blanco Mate", "Trama Halftone Fina"),
        principles = listOf(
            "Cuadrantes cromáticos vibrantes: amarillo oro, azul cielo, fucsia pop y verde lima.",
            "Alto contraste gráfico entre fondo luminoso, bordes negros definidos y acentos blancos.",
            "Mosaico modular 2 columnas inspirado en portadas musicales y campañas pop de 2006."
        ),
        relatedAesthetics = listOf("Funky Seasons", "Frutiger Metro", "Superflat Pop", "Vectorbloom"),
        variations = listOf("iPod Silhouette", "Funky Seasons", "Quad Pop 2006"),
        sourceAttribution = "Referencia histórica documentada en Aesthetics Wiki (Four Colors / Funky Seasons).",
        heroDrawableKey = "img_atelier_four_colors",
        colors = AestheticColorTokens(
            backgroundHex = "#FFF9EC",
            backgroundSecondaryHex = "#EAF7FF",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#FFF3D1",
            surfaceAlpha = 0.94f,
            primaryHex = "#D91B72",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#0088DD",
            tertiaryHex = "#65A30D",
            textPrimaryHex = "#0B0B0F",
            textSecondaryHex = "#374151",
            borderHex = "#0B0B0F",
            glowHex = "#FFB81C",
            isDark = false
        ),
        typography = AestheticTypographyTokens(
            displayFont = OrbitFontChoice.OUTFIT,
            bodyFont = OrbitFontChoice.PLUS_JAKARTA_SANS,
            monoFont = OrbitFontChoice.JETBRAINS_MONO,
            uppercaseHeaders = true,
            displayLetterSpacingSp = 0.8f,
            displayWeight = 800,
            bodyWeight = 500,
            fontScale = 1.0f,
            displayScaleMultiplier = 1.24f
        ),
        shapes = AestheticShapeTokens(
            cardCornerDp = 10,
            buttonCornerDp = 999,
            chipCornerDp = 12,
            borderWidthDp = 2.0f,
            borderAlpha = 1.0f,
            cutCorners = false,
            hardShadowOffsetDp = 4
        ),
        lighting = AestheticLightingTokens(
            shadowElevationDp = 4,
            glowIntensity = 0.20f,
            gradientAngleDeg = 135f,
            gradientIntensity = 0.85f,
            specularHighlightStrength = 0.12f,
            vignetteStrength = 0.0f,
            blurTintStrength = 0.12f
        ),
        iconography = AestheticIconographyTokens(
            iconStyleName = "ROUNDED",
            iconSizeDp = 22,
            ornamentStyle = AestheticOrnamentStyle.METRO_ARCS
        ),
        motion = AestheticMotionTokens(
            speedMultiplier = 1.20f,
            pressBounceScale = 0.94f,
            enableAmbientAnimation = true
        ),
        layout = AestheticLayoutTokens(
            densityMultiplier = 0.96f,
            screenPaddingDp = 14,
            itemGapDp = 12,
            navPositionName = "BOTTOM",
            navWidthDp = 64,
            navShowLabels = true,
            searchBarStyleName = "SOLID_CARD",
            logoPositionName = "LEFT",
            pillarColumns = 2,
            intelligenceChatLayout = "BUBBLES",
            musicPlayerLayout = "VINYL_ORBIT",
            musicControlStyle = "FILLED_CIRCLE",
            singulusGalleryLayout = "GRID",
            atelierCatalogLayout = "CARDS",
            surfaceTexture = SurfaceTextureOverlay.HALFTONE,
            textureIntensity = 0.28f,
            patternIntensity = 0.95f
        ),
        surfaceTreatment = SurfaceTreatment.FLAT_EDITORIAL,
        homeLayout = HomeLayoutStyle.METRO_TILES,
        navChrome = NavChromeStyle.BRUTAL_STRIP,
        backgroundPattern = BackgroundPattern.FOUR_COLORS_QUADRANTS,
        motionStyle = MotionStyle.SPRING_SNAPPY,
        departmentAccents = DepartmentAccents(
            intelligenceHex = "#0088DD",
            atelierHex = "#D91B72",
            musicHex = "#D98200",
            singulusHex = "#5B9A08"
        ),
        frameStyle = AestheticFrameStyle.METRO_VECTOR_POP,
        isBuiltIn = true
    )

    val builtInPackages: List<AestheticPackage> = listOf(
        frutigerAero,
        frutigerMetro,
        americanKitsch,
        glitterGraphics,
        lomo,
        vaporwave,
        fourColours
    )

    fun findBuiltIn(id: String): AestheticPackage? = builtInPackages.firstOrNull { it.id == id }
}
