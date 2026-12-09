package com.example.wallpapers

import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage
import com.example.atelier.BackgroundPattern
import com.example.atelier.SurfaceTreatment

data class AtelierStyleProfile(
    val aestheticId: String,
    val aestheticName: String,
    val paletteHexes: List<String>,
    val characteristicShapes: List<WallpaperElementType>,
    val typographyTreatment: String,
    val texturePreference: WallpaperTextureType,
    val materialFinish: String,
    val lightingType: String,
    val compositionRules: String,
    val recurringMotifs: List<String>,
    val combinationRules: String
)

object AtelierStyleRegistry {

    private val builtInProfiles: Map<String, AtelierStyleProfile> = mapOf(
        "frutiger_aero" to AtelierStyleProfile(
            aestheticId = "frutiger_aero",
            aestheticName = "Frutiger Aero",
            paletteHexes = listOf("#E4F6FF", "#7AD7FF", "#0088E8", "#34B233", "#00C2D1", "#FFFFFF"),
            characteristicShapes = listOf(
                WallpaperElementType.CIRCLE,
                WallpaperElementType.WAVE_BAND,
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.ORGANIC_BLOB,
                WallpaperElementType.CONCENTRIC_RINGS
            ),
            typographyTreatment = "Humanista sans-serif limpia (Frutiger / Segoe UI), abierta y optimista.",
            texturePreference = WallpaperTextureType.NONE,
            materialFinish = "Vidrio Aero translúcido, reflejos especulares de agua y hierba verde orgánica.",
            lightingType = "Luz solar diurna clara con bokeh suave blanco-cian.",
            compositionRules = "Cielo azul luminoso con horizonte ondulado en verde hierba (WAVE_BAND), burbujas translúcidas brillantes con borde blanco y destellos bokeh.",
            recurringMotifs = listOf("Burbujas de agua cristalina", "Colina verde brillante", "Cielo azul cielo", "Auroras y reflejos gloss"),
            combinationRules = "Combinar azul cielo (#0088E8), aqua (#00C2D1) y verde hierba (#34B233) con blanco puro y transparencias vítreas."
        ),
        "frutiger_metro" to AtelierStyleProfile(
            aestheticId = "frutiger_metro",
            aestheticName = "Frutiger Metro",
            paletteHexes = listOf("#FAFDFF", "#0088EE", "#FF1E7A", "#FFC700", "#7ED900", "#FF6B00"),
            characteristicShapes = listOf(
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.CIRCLE,
                WallpaperElementType.STAR,
                WallpaperElementType.CONCENTRIC_RINGS,
                WallpaperElementType.WAVE_BAND
            ),
            typographyTreatment = "Tipografía humanista sans-serif limpia, acentos frescos y contraste brillante.",
            texturePreference = WallpaperTextureType.HALFTONE,
            materialFinish = "Vectorheart maximalista 2007: fondo blanco luminoso con esferas gloss, florituras arcoíris y contornos definidos.",
            lightingType = "Luz blanca brillante con destellos estelares de 4 puntas y reflejos vítreos.",
            compositionRules = "Base blanca luminosa con gran esfera azul gloss, florituras curvas arcoíris (amarillo, fucsia, cian, lima), anillos concéntricos multicolor y estrellas con borde oscuro.",
            recurringMotifs = listOf("Florituras arcoíris curvilíneas", "Esfera azul brillante", "Anillos concéntricos pop", "Estrellas y destellos blancos"),
            combinationRules = "Combinar azul eléctrico, fucsia (#FF1E7A), amarillo sol (#FFC700) y verde lima (#7ED900) con bordes oscuros nítidos sobre blanco puro."
        ),
        "american_kitsch" to AtelierStyleProfile(
            aestheticId = "american_kitsch",
            aestheticName = "American Kitsch",
            paletteHexes = listOf("#FFF7E6", "#D8F3EE", "#E63946", "#00A896", "#F77F00", "#241914"),
            characteristicShapes = listOf(
                WallpaperElementType.RADIAL_BURST,
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.CIRCLE,
                WallpaperElementType.ROUNDED_RECT,
                WallpaperElementType.STAR
            ),
            typographyTreatment = "Display redondeada juguetona estilo diner 1950s con rótulos nostálgicos.",
            texturePreference = WallpaperTextureType.DOT_MATRIX,
            materialFinish = "Formica pastel moteada, vinilo rojo cereza, cromo pulido y neón de carretera.",
            lightingType = "Luz cálida de tarde Technicolor sin viñetas sombrías.",
            compositionRules = "Base crema mantequilla y menta pastel con búmerans en turquesa, círculos tipo plato/vinilo y estrellas atómicas (RADIAL_BURST / STAR) en rojo cereza y mandarina.",
            recurringMotifs = listOf("Estrellas atómicas Sputnik", "Curvas búmeran Googie", "Pasteles menta y crema", "Acentos rojo cereza y turquesa"),
            combinationRules = "Mantener contraste alegre entre crema (#FFF7E6), menta (#D8F3EE), rojo cereza (#E63946) y turquesa (#00A896) con bordes oscuros definidos."
        ),
        "glitter_graphics" to AtelierStyleProfile(
            aestheticId = "glitter_graphics",
            aestheticName = "Glitter Graphics",
            paletteHexes = listOf("#12031D", "#2A063D", "#FF2A9D", "#00F5D4", "#B8FF2C", "#FFFFFF"),
            characteristicShapes = listOf(
                WallpaperElementType.STAR,
                WallpaperElementType.RADIAL_BURST,
                WallpaperElementType.CONCENTRIC_RINGS,
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.TEXT_LABEL
            ),
            typographyTreatment = "Titulares llamativos en mayúsculas estilo banner 2000s / blinkie Web 1.0-2.0.",
            texturePreference = WallpaperTextureType.SCANLINES,
            materialFinish = "Terciopelo oscuro con foil iridiscente, destellos de diamantina digital y cromo brillante.",
            lightingType = "Resplandor eléctrico alto en rosa fucsia y cian holográfico.",
            compositionRules = "Lluvia maximalista de estrellas de 4 y 6 puntas (STAR) en múltiples escalas, destellos radiales y reflejos neón sobre fondo púrpura profundo.",
            recurringMotifs = listOf("Estrellas diamante 4 puntas", "Brillantina fucsia y cian", "Etiquetas tipo blinkie", "Foil holográfico 2005"),
            combinationRules = "Fondo nocturno muy oscuro (#12031D) con rosa eléctrico (#FF2A9D), cian (#00F5D4) y blanco chispeante con alto glowRadiusFraction."
        ),
        "lomo" to AtelierStyleProfile(
            aestheticId = "lomo",
            aestheticName = "Lomo",
            paletteHexes = listOf("#081716", "#12302E", "#FF5E1A", "#FFD166", "#00D4AA", "#E0218A"),
            characteristicShapes = listOf(
                WallpaperElementType.CIRCLE,
                WallpaperElementType.ORGANIC_BLOB,
                WallpaperElementType.RECT,
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.TEXT_LABEL
            ),
            typographyTreatment = "Sellos técnicos monoespaciados estilo fecha impresa en película 35mm.",
            texturePreference = WallpaperTextureType.GRAIN,
            materialFinish = "Película fotográfica 35mm de proceso cruzado E-6/C-41 con lente plástica Holga.",
            lightingType = "Fugas de luz analógicas quemadas en naranja-rojo y viñeteado periférico intenso.",
            compositionRules = "Sombras viradas a esmeralda oscuro con grandes halos orgánicos de fuga de luz ámbar/coral en bordes laterales y grano de película marcado.",
            recurringMotifs = listOf("Fugas de luz ámbar y coral", "Proceso cruzado esmeralda", "Viñeta oscura periférica", "Grano 35mm"),
            combinationRules = "Saturación intensa en naranjas (#FF5E1A) y dorados (#FFD166) contra sombras verde petróleo (#081716) y grano visible."
        ),
        "vaporwave" to AtelierStyleProfile(
            aestheticId = "vaporwave",
            aestheticName = "Vaporwave",
            paletteHexes = listOf("#1A0633", "#3B0D6B", "#FF71CE", "#01CDFE", "#B967FF", "#FFFB96"),
            characteristicShapes = listOf(
                WallpaperElementType.CIRCLE,
                WallpaperElementType.GRID_LINES,
                WallpaperElementType.WAVE_BAND,
                WallpaperElementType.POLYGON,
                WallpaperElementType.TEXT_LABEL
            ),
            typographyTreatment = "Display espaciada retro-futurista en mayúsculas o etiquetas de telemetría nostálgica.",
            texturePreference = WallpaperTextureType.SCANLINES,
            materialFinish = "Neón crepuscular VHS con franjas horizontales, brillo cromado y planos geométricos en perspectiva.",
            lightingType = "Iluminación crepuscular rosa-magenta con resplandor cian sobre horizonte oscuro.",
            compositionRules = "Sol circular central o elevado con bandas horizontales recortadas (WAVE_BAND), retícula en perspectiva (GRID_LINES) ocupando el tercio inferior y pirámides flotantes.",
            recurringMotifs = listOf("Sol segmentado atardecer", "Retícula infinita 1989", "Triángulos flotantes", "Barras cromáticas magenta-turquesa"),
            combinationRules = "Gradiente lineal de púrpura oscuro a rosa neón y cian pastel; aplicar scanlines moderadas y glow medio-alto."
        ),
        "four_colours" to AtelierStyleProfile(
            aestheticId = "four_colours",
            aestheticName = "4 Colours",
            paletteHexes = listOf("#FFB81C", "#00A8E8", "#EC3B8F", "#8CD61C", "#0B0B0F", "#FFFFFF"),
            characteristicShapes = listOf(
                WallpaperElementType.RECT,
                WallpaperElementType.CIRCLE,
                WallpaperElementType.CONCENTRIC_RINGS,
                WallpaperElementType.ARC_SWOOSH,
                WallpaperElementType.ORGANIC_BLOB
            ),
            typographyTreatment = "Sans geométrica en negrita (Outfit) con contraste pop directo.",
            texturePreference = WallpaperTextureType.HALFTONE,
            materialFinish = "Cuadrantes pop planos 2006 estilo iPod Silhouette con siluetas negras y aros blancos.",
            lightingType = "Luz de estudio pop plana, limpia y sin viñetas oscuras.",
            compositionRules = "Cuadrícula 2x2 de bloques amarillo oro, azul cielo, fucsia y verde lima dividida por líneas finas negras y aros acústicos blancos en el centro.",
            recurringMotifs = listOf("Bloques 2x2 de cuatro colores", "Siluetas negras en movimiento", "Ondas y auriculares blancos", "Trama halftone fina"),
            combinationRules = "Equilibrar los 4 cuadrantes vibrantes (#FFB81C, #00A8E8, #EC3B8F, #8CD61C) con negro azabache (#0B0B0F) y blanco puro (#FFFFFF)."
        )
    )

    fun profileFor(pkg: AestheticPackage): AtelierStyleProfile {
        builtInProfiles[pkg.id]?.let { return it }
        val shapes = when (pkg.surfaceTreatment) {
            SurfaceTreatment.GLOSSY_ACRYLIC_2000S -> listOf(
                WallpaperElementType.ARC_SWOOSH, WallpaperElementType.CIRCLE, WallpaperElementType.STAR, WallpaperElementType.WAVE_BAND
            )
            SurfaceTreatment.CHROME_METAL -> listOf(
                WallpaperElementType.RADIAL_BURST, WallpaperElementType.ARC_SWOOSH, WallpaperElementType.ROUNDED_RECT, WallpaperElementType.CIRCLE
            )
            SurfaceTreatment.NEON_WIREFRAME -> listOf(
                WallpaperElementType.GRID_LINES, WallpaperElementType.CONCENTRIC_RINGS, WallpaperElementType.STAR, WallpaperElementType.RADIAL_BURST
            )
            SurfaceTreatment.BRUTALIST_GRID -> listOf(
                WallpaperElementType.RECT, WallpaperElementType.GRID_LINES, WallpaperElementType.POLYGON, WallpaperElementType.TEXT_LABEL
            )
            SurfaceTreatment.FLAT_EDITORIAL -> listOf(
                WallpaperElementType.RADIAL_BURST, WallpaperElementType.CIRCLE, WallpaperElementType.ARC_SWOOSH, WallpaperElementType.TEXT_LABEL
            )
            else -> listOf(
                WallpaperElementType.ORGANIC_BLOB, WallpaperElementType.CIRCLE, WallpaperElementType.ARC_SWOOSH, WallpaperElementType.TEXT_LABEL
            )
        }
        val texture = when (pkg.backgroundPattern) {
            BackgroundPattern.SYNTH_GRID_HORIZON, BackgroundPattern.GLITTER_SPARKLES -> WallpaperTextureType.SCANLINES
            BackgroundPattern.DOT_MATRIX, BackgroundPattern.ATOMIC_STARBURST -> WallpaperTextureType.DOT_MATRIX
            BackgroundPattern.EDITORIAL_PAPER_GRAIN -> WallpaperTextureType.PAPER_LINES
            BackgroundPattern.METRO_VECTOR_SWOOSH, BackgroundPattern.FOUR_COLORS_QUADRANTS -> WallpaperTextureType.HALFTONE
            BackgroundPattern.FRUTIGER_AERO_BUBBLES -> WallpaperTextureType.NONE
            BackgroundPattern.LOMO_LIGHT_LEAKS, BackgroundPattern.STARFIELD_ORBIT -> WallpaperTextureType.GRAIN
        }
        return AtelierStyleProfile(
            aestheticId = pkg.id,
            aestheticName = pkg.name,
            paletteHexes = listOf(
                pkg.colors.backgroundHex,
                pkg.colors.backgroundSecondaryHex,
                pkg.colors.primaryHex,
                pkg.colors.secondaryHex,
                pkg.colors.tertiaryHex,
                pkg.colors.textPrimaryHex
            ),
            characteristicShapes = shapes,
            typographyTreatment = "Fuente ${pkg.typography.displayFont.name} (${if (pkg.typography.uppercaseHeaders) "mayúsculas" else "mixta"})",
            texturePreference = texture,
            materialFinish = pkg.materials.joinToString(", ").ifBlank { pkg.surfaceTreatment.name },
            lightingType = if (pkg.colors.isDark) "Luz ambiental ${pkg.colors.glowHex}" else "Luz difusa clara",
            compositionRules = pkg.visualPhilosophy.ifBlank { pkg.subtitle },
            recurringMotifs = pkg.principles.ifEmpty { listOf("Capas ${pkg.surfaceTreatment.name}") },
            combinationRules = "Armonizar ${pkg.colors.backgroundHex} con acentos ${pkg.colors.primaryHex} y ${pkg.colors.secondaryHex}."
        )
    }

    fun profileById(id: String, extraPackages: List<AestheticPackage> = emptyList()): AtelierStyleProfile {
        val pkg = AestheticCatalog.findBuiltIn(id)
            ?: extraPackages.firstOrNull { it.id == id }
            ?: AestheticCatalog.frutigerAero
        return profileFor(pkg)
    }

    /**
     * Deterministic, faithful instant composition for any Atelier aesthetic so the studio
     * previews rich generative vector art out of the box without needing a network roundtrip.
     */
    fun buildStarterDesign(
        pkg: AestheticPackage,
        aspectPreset: WallpaperAspectPreset = WallpaperAspectPreset.MOBILE_9_16
    ): WallpaperDesignSchema {
        val style = profileFor(pkg)
        val c = pkg.colors
        return when (pkg.id) {
            "frutiger_aero" -> WallpaperDesignSchema(
                id = "starter_frutiger_aero",
                title = "Frutiger Aero · Cielo, Agua & Vidrio",
                prompt = "Composición Frutiger Aero luminosa con cielo azul claro, colina verde hierba, burbujas translúcidas y reflejos bokeh",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.BALANCED,
                designNotes = "Gradiente de cielo azul agua, horizonte verde brillante y burbujas vítreas con reflejo especular blanco.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#75D5FF", "#BEEBFF", "#E8F9FF"),
                    angleDeg = 175f,
                    gradientIntensity = 0.95f,
                    lightingHex = "#FFFFFF",
                    lightingX = 0.72f,
                    lightingY = 0.18f,
                    lightingIntensity = 0.72f,
                    texture = WallpaperTextureType.NONE,
                    textureIntensity = 0f
                ),
                elements = listOf(
                    WallpaperElement("fa_1", "Aurora azul aqua", WallpaperElementType.ARC_SWOOSH, true, 0.45f, 0.28f, 1.35f, 0.45f, -14f, 0.6f, "#00B4D8", "#90E0EF", true, "#FFFFFF", 0.002f, 0.48f, 0.06f, 5, 0.7f),
                    WallpaperElement("fa_2", "Colina verde hierba", WallpaperElementType.WAVE_BAND, true, 0.50f, 0.84f, 1.40f, 0.42f, -4f, 0.3f, "#52B788", "#2D9B32", true, "#B7E4C7", 0.003f, 0.85f, 0.04f, 6, 0.65f),
                    WallpaperElement("fa_3", "Burbuja mayor cristalina", WallpaperElementType.CIRCLE, true, 0.70f, 0.30f, 0.42f, 0.42f, 0f, 1f, "#FFFFFF", "#38BDF8", true, "#FFFFFF", 0.006f, 0.46f, 0.08f),
                    WallpaperElement("fa_4", "Burbuja aqua inferior", WallpaperElementType.CIRCLE, true, 0.28f, 0.58f, 0.28f, 0.28f, 0f, 1f, "#E0F7FF", "#0088E8", true, "#FFFFFF", 0.005f, 0.54f, 0.06f),
                    WallpaperElement("fa_5", "Gota bokeh solar", WallpaperElementType.CIRCLE, true, 0.20f, 0.22f, 0.18f, 0.18f, 0f, 1f, "#FFFFFF", "#A7F3D0", true, "#FFFFFF", 0.003f, 0.62f, 0.09f),
                    WallpaperElement("fa_6", "Anillo refracción", WallpaperElementType.CONCENTRIC_RINGS, true, 0.70f, 0.30f, 0.56f, 0.56f, 0f, 1f, "#FFFFFF", "#7DD3FC", false, "#FFFFFF", 0.003f, 0.44f, 0.03f, 3)
                )
            )
            "frutiger_metro" -> WallpaperDesignSchema(
                id = "starter_frutiger_metro",
                title = "Frutiger Metro · Collage Vector Pop 2007",
                prompt = "Composición Frutiger Metro maximalista sobre blanco brillante con esfera azul gloss, curvas arcoíris, anillos concéntricos y estrellas pop",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.MAXIMALIST,
                designNotes = "Base blanca luminosa con esfera azul brillante, florituras en amarillo, fucsia y lima, anillos concéntricos y estrellas pop.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#FFFFFF", "#F0F8FF", "#FFFCEB"),
                    angleDeg = 140f,
                    gradientIntensity = 0.85f,
                    lightingHex = "#FFC700",
                    lightingX = 0.55f,
                    lightingY = 0.25f,
                    lightingIntensity = 0.30f,
                    texture = WallpaperTextureType.HALFTONE,
                    textureIntensity = 0.22f
                ),
                elements = listOf(
                    WallpaperElement("fm_1", "Floritura solar amarilla", WallpaperElementType.ARC_SWOOSH, true, 0.54f, 0.30f, 1.30f, 0.52f, -20f, 0.6f, "#FFC700", "#FF6B00", true, "#0B1E36", 0.005f, 0.90f, 0f, 5, 0.78f),
                    WallpaperElement("fm_2", "Floritura fucsia pop", WallpaperElementType.ARC_SWOOSH, true, 0.52f, 0.44f, 1.25f, 0.44f, 16f, 0.5f, "#FF1E7A", "#FF70B8", true, "#0B1E36", 0.005f, 0.86f, 0f, 5, 0.72f),
                    WallpaperElement("fm_3", "Anillos concéntricos pop", WallpaperElementType.CONCENTRIC_RINGS, true, 0.78f, 0.28f, 0.52f, 0.52f, 0f, 1f, "#FF1E7A", "#FFC700", true, "#0B1E36", 0.014f, 0.92f, 0f, 5),
                    WallpaperElement("fm_4", "Esfera azul gloss", WallpaperElementType.CIRCLE, true, 0.38f, 0.54f, 0.58f, 0.58f, 0f, 1f, "#38BDF8", "#003B8E", true, "#0B1E36", 0.010f, 0.96f, 0.03f),
                    WallpaperElement("fm_5", "Anillos lima inferiores", WallpaperElementType.CONCENTRIC_RINGS, true, 0.22f, 0.78f, 0.36f, 0.36f, 0f, 1f, "#7ED900", "#00B4FF", true, "#0B1E36", 0.012f, 0.90f, 0f, 4),
                    WallpaperElement("fm_6", "Estrella fucsia pop", WallpaperElementType.STAR, true, 0.74f, 0.60f, 0.22f, 0.22f, 14f, 0.1f, "#FF1E7A", "#FFC700", true, "#0B1E36", 0.008f, 0.96f, 0f, 5, 0.45f),
                    WallpaperElement("fm_7", "Estrella lima superior", WallpaperElementType.STAR, true, 0.22f, 0.22f, 0.16f, 0.16f, -12f, 0.1f, "#7ED900", "#FFC700", true, "#0B1E36", 0.007f, 0.95f, 0f, 5, 0.45f),
                    WallpaperElement("fm_8", "Onda inferior cian-lima", WallpaperElementType.WAVE_BAND, true, 0.50f, 0.88f, 1.30f, 0.28f, -6f, 0.3f, "#0099FF", "#7ED900", true, "#0B1E36", 0.005f, 0.80f, 0f, 5, 0.65f)
                )
            )
            "american_kitsch" -> WallpaperDesignSchema(
                id = "starter_american_kitsch",
                title = "American Kitsch · Diner Atómico 1957",
                prompt = "Estética American Kitsch años 50 con pasteles crema y menta, estrellas atómicas, búmeran turquesa y rojo cereza",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.GEOMETRIC,
                designNotes = "Contrastes optimistas mid-century entre crema mantequilla, menta Formica, rojo cereza y turquesa con destellos Sputnik.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#FFF7E6", "#E5F6F2", "#FFE6DF"),
                    angleDeg = 160f,
                    gradientIntensity = 0.92f,
                    lightingHex = "#F77F00",
                    lightingX = 0.25f,
                    lightingY = 0.20f,
                    lightingIntensity = 0.16f,
                    texture = WallpaperTextureType.DOT_MATRIX,
                    textureIntensity = 0.35f
                ),
                elements = listOf(
                    WallpaperElement("ak_1", "Búmeran turquesa Formica", WallpaperElementType.ARC_SWOOSH, true, 0.48f, 0.32f, 1.15f, 0.46f, -18f, 0.5f, "#00A896", "#48CAE4", true, "#241914", 0.006f, 0.82f, 0f, 5, 0.72f),
                    WallpaperElement("ak_2", "Disco vinilo rojo cereza", WallpaperElementType.CIRCLE, true, 0.30f, 0.62f, 0.36f, 0.36f, 0f, 1f, "#E63946", "#FF5C6A", true, "#241914", 0.008f, 0.94f, 0f),
                    WallpaperElement("ak_3", "Estrella atómica principal", WallpaperElementType.RADIAL_BURST, true, 0.74f, 0.24f, 0.34f, 0.34f, 12f, 0f, "#E63946", "#F77F00", false, "#E63946", 0.008f, 0.90f, 0f, 10),
                    WallpaperElement("ak_4", "Centro dorado atómico", WallpaperElementType.CIRCLE, true, 0.74f, 0.24f, 0.09f, 0.09f, 0f, 1f, "#FFB703", "#F77F00", false, "#241914", 0.006f, 1f, 0f),
                    WallpaperElement("ak_5", "Tarjeta diner redondeada", WallpaperElementType.ROUNDED_RECT, true, 0.64f, 0.70f, 0.46f, 0.20f, -6f, 0.3f, "#FFFFFF", "#FFF7E6", false, "#241914", 0.008f, 0.96f, 0f),
                    WallpaperElement("ak_6", "Estrella satélite menta", WallpaperElementType.STAR, true, 0.22f, 0.24f, 0.16f, 0.16f, 15f, 0.1f, "#F77F00", "#FFB703", true, "#241914", 0.005f, 0.95f, 0f, 4, 0.38f),
                    WallpaperElement("ak_7", "Rótulo vintage", WallpaperElementType.TEXT_LABEL, true, 0.64f, 0.70f, 0.42f, 0.08f, -6f, 0f, "#E63946", "#241914", false, "#241914", 0f, 1f, 0f, 5, 0.5f, "STARLITE DINER")
                )
            )
            "glitter_graphics" -> WallpaperDesignSchema(
                id = "starter_glitter_graphics",
                title = "Glitter Graphics · Blingee Sparkle",
                prompt = "Estética Glitter Graphics 2000s maximalista con terciopelo púrpura oscuro, rosa eléctrico, cian holográfico y destellos diamante",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.MAXIMALIST,
                designNotes = "Racimos de estrellas diamante 2000s, resplandor rosa fucsia y cian holográfico sobre fondo púrpura profundo.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#0D0216", "#2B0642", "#4C0A5C"),
                    angleDeg = 145f,
                    gradientIntensity = 0.96f,
                    lightingHex = "#FF2A9D",
                    lightingX = 0.50f,
                    lightingY = 0.38f,
                    lightingIntensity = 0.72f,
                    texture = WallpaperTextureType.SCANLINES,
                    textureIntensity = 0.32f
                ),
                elements = listOf(
                    WallpaperElement("gg_1", "Halo holográfico", WallpaperElementType.CONCENTRIC_RINGS, true, 0.50f, 0.42f, 0.78f, 0.78f, 0f, 1f, "#FF2A9D", "#00F5D4", false, "#FF2A9D", 0.005f, 0.68f, 0.08f, 5),
                    WallpaperElement("gg_2", "Destello diamante central", WallpaperElementType.STAR, true, 0.52f, 0.36f, 0.36f, 0.36f, 0f, 0f, "#FFFFFF", "#FF2A9D", true, "#FFFFFF", 0.004f, 0.96f, 0.12f, 4, 0.28f),
                    WallpaperElement("gg_3", "Chispa cian izquierda", WallpaperElementType.STAR, true, 0.20f, 0.22f, 0.22f, 0.22f, 14f, 0f, "#00F5D4", "#FFFFFF", true, "#00F5D4", 0.003f, 0.92f, 0.10f, 4, 0.30f),
                    WallpaperElement("gg_4", "Chispa lima derecha", WallpaperElementType.STAR, true, 0.80f, 0.62f, 0.20f, 0.20f, -10f, 0f, "#B8FF2C", "#00F5D4", true, "#FFFFFF", 0.003f, 0.90f, 0.09f, 4, 0.30f),
                    WallpaperElement("gg_5", "Destello radial joya", WallpaperElementType.RADIAL_BURST, true, 0.52f, 0.36f, 0.58f, 0.58f, 22f, 0f, "#FF66C4", "#00F5D4", false, "#FFFFFF", 0.004f, 0.62f, 0.08f, 14),
                    WallpaperElement("gg_6", "Blinkie 2005", WallpaperElementType.TEXT_LABEL, true, 0.50f, 0.82f, 0.74f, 0.08f, 0f, 0f, "#FFFFFF", "#FF2A9D", false, "#FF2A9D", 0f, 0.95f, 0.06f, 5, 0.5f, "★ GLITTER GRAPHICS ★")
                )
            )
            "lomo" -> WallpaperDesignSchema(
                id = "starter_lomo",
                title = "Lomo · Proceso Cruzado & Fugas",
                prompt = "Estética Lomografía analógica 35mm con sombras esmeralda cruzadas, fugas de luz ámbar/coral y viñeteado oscuro",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.MINIMALIST,
                designNotes = "Fugas de luz quemadas en naranja-coral y dorado sobre emulsión de proceso cruzado verde-cian y grano analógico.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.RADIAL,
                    colorsHex = listOf("#15403B", "#0B2422", "#040D0C"),
                    angleDeg = 135f,
                    gradientIntensity = 0.98f,
                    lightingHex = "#FF5E1A",
                    lightingX = 0.92f,
                    lightingY = 0.18f,
                    lightingIntensity = 0.74f,
                    texture = WallpaperTextureType.GRAIN,
                    textureIntensity = 0.62f
                ),
                elements = listOf(
                    WallpaperElement("lm_1", "Fuga de luz coral derecha", WallpaperElementType.ORGANIC_BLOB, true, 0.90f, 0.24f, 0.58f, 0.82f, -12f, 0.5f, "#FF5E1A", "#E0218A", true, "#FF5E1A", 0f, 0.70f, 0.14f, 6, 0.8f),
                    WallpaperElement("lm_2", "Quemado dorado superior", WallpaperElementType.CIRCLE, true, 0.76f, 0.16f, 0.42f, 0.42f, 0f, 1f, "#FFD166", "#FF5E1A", true, "#FFD166", 0f, 0.48f, 0.14f),
                    WallpaperElement("lm_3", "Dominante cian cruzada", WallpaperElementType.ORGANIC_BLOB, true, 0.16f, 0.76f, 0.64f, 0.56f, 18f, 0.4f, "#00D4AA", "#0B3A35", true, "#00D4AA", 0f, 0.34f, 0.10f, 5, 0.7f),
                    WallpaperElement("lm_4", "Halos de lente Holga", WallpaperElementType.CONCENTRIC_RINGS, true, 0.50f, 0.48f, 0.76f, 0.76f, 0f, 1f, "#FBF5EA", "#00D4AA", false, "#FBF5EA", 0.002f, 0.20f, 0.02f, 3),
                    WallpaperElement("lm_5", "Sello fecha 35mm", WallpaperElementType.TEXT_LABEL, true, 0.74f, 0.90f, 0.42f, 0.06f, 0f, 0f, "#FF5E1A", "#FFD166", false, "#FF5E1A", 0f, 0.92f, 0.03f, 5, 0.5f, "35MM · X-PRO 400")
                )
            )
            "vaporwave" -> WallpaperDesignSchema(
                id = "starter_vaporwave",
                title = "Vaporwave · Horizonte Crepuscular",
                prompt = "Atardecer Vaporwave con sol retro dividido, retícula en perspectiva magenta-turquesa y polígonos flotantes",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.GEOMETRIC,
                designNotes = "Sol degradado sobre horizonte en perspectiva reticular, contraste neón rosa-turquesa y scanlines nostálgicas.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#120329", "#3B0A64", "#8D1C7B"),
                    angleDeg = 180f,
                    gradientIntensity = 0.95f,
                    lightingHex = "#FF71CE",
                    lightingX = 0.5f,
                    lightingY = 0.38f,
                    lightingIntensity = 0.68f,
                    texture = WallpaperTextureType.SCANLINES,
                    textureIntensity = 0.45f
                ),
                elements = listOf(
                    WallpaperElement("vw_1", "Sol crepuscular", WallpaperElementType.CIRCLE, true, 0.5f, 0.36f, 0.52f, 0.52f, 0f, 1f, "#FFFB96", "#FF71CE", true, "#FF71CE", 0.003f, 0.95f, 0.10f),
                    WallpaperElement("vw_2", "Corte horizonte 1", WallpaperElementType.RECT, true, 0.5f, 0.46f, 0.60f, 0.024f, 0f, 0f, "#2A084D", "#2A084D", false, "#2A084D", 0f, 0.92f, 0f),
                    WallpaperElement("vw_3", "Corte horizonte 2", WallpaperElementType.RECT, true, 0.5f, 0.51f, 0.60f, 0.032f, 0f, 0f, "#2A084D", "#2A084D", false, "#2A084D", 0f, 0.95f, 0f),
                    WallpaperElement("vw_4", "Retícula infinita", WallpaperElementType.GRID_LINES, true, 0.5f, 0.78f, 1.15f, 0.46f, 0f, 0f, "#01CDFE", "#FF71CE", false, "#01CDFE", 0.005f, 0.85f, 0.04f, 8),
                    WallpaperElement("vw_5", "Prisma izquierdo", WallpaperElementType.POLYGON, true, 0.22f, 0.30f, 0.20f, 0.20f, 12f, 0f, "#01CDFE", "#B967FF", true, "#FFFFFF", 0.004f, 0.78f, 0.05f, 3),
                    WallpaperElement("vw_6", "Onda sintética", WallpaperElementType.WAVE_BAND, true, 0.5f, 0.56f, 1.1f, 0.10f, 0f, 0.2f, "#05FFA1", "#01CDFE", true, "#05FFA1", 0.003f, 0.42f, 0.04f, 5, 0.6f),
                    WallpaperElement("vw_7", "Sello retro", WallpaperElementType.TEXT_LABEL, true, 0.5f, 0.14f, 0.6f, 0.08f, 0f, 0f, "#01CDFE", "#FF71CE", false, "#FF71CE", 0f, 0.9f, 0.04f, 5, 0.5f, "ＯＲＢＩＴ // １９８９")
                )
            )
            "four_colours" -> WallpaperDesignSchema(
                id = "starter_four_colours",
                title = "4 Colours · Pop Superflat 2006",
                prompt = "Composición 4 Colours estilo iPod Silhouette con cuatro cuadrantes amarillo, azul cielo, fucsia y verde lima, aros blancos y siluetas negras",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.GEOMETRIC,
                designNotes = "Grilla pop 2x2 en amarillo oro, azul cielo, fucsia y verde lima con acentos en negro puro y blanco.",
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf("#FFB81C", "#00A8E8", "#EC3B8F"),
                    angleDeg = 135f,
                    gradientIntensity = 0.92f,
                    lightingHex = "#FFFFFF",
                    lightingX = 0.50f,
                    lightingY = 0.50f,
                    lightingIntensity = 0.22f,
                    texture = WallpaperTextureType.HALFTONE,
                    textureIntensity = 0.25f
                ),
                elements = listOf(
                    WallpaperElement("fc_1", "Cuadrante amarillo oro", WallpaperElementType.RECT, true, 0.25f, 0.25f, 0.50f, 0.50f, 0f, 0f, "#FFB81C", "#FFCE45", false, "#0B0B0F", 0.004f, 1f, 0f),
                    WallpaperElement("fc_2", "Cuadrante azul cielo", WallpaperElementType.RECT, true, 0.75f, 0.25f, 0.50f, 0.50f, 0f, 0f, "#00A8E8", "#38BDF8", false, "#0B0B0F", 0.004f, 1f, 0f),
                    WallpaperElement("fc_3", "Cuadrante fucsia pop", WallpaperElementType.RECT, true, 0.25f, 0.75f, 0.50f, 0.50f, 0f, 0f, "#EC3B8F", "#FF5CA8", false, "#0B0B0F", 0.004f, 1f, 0f),
                    WallpaperElement("fc_4", "Cuadrante verde lima", WallpaperElementType.RECT, true, 0.75f, 0.75f, 0.50f, 0.50f, 0f, 0f, "#8CD61C", "#A3E635", false, "#0B0B0F", 0.004f, 1f, 0f),
                    WallpaperElement("fc_5", "Silueta disco superior", WallpaperElementType.CIRCLE, true, 0.26f, 0.26f, 0.22f, 0.22f, 0f, 1f, "#0B0B0F", "#0B0B0F", false, "#FFFFFF", 0.006f, 0.96f, 0f),
                    WallpaperElement("fc_6", "Onda blanca ritmo", WallpaperElementType.ARC_SWOOSH, true, 0.50f, 0.50f, 1.05f, 0.28f, -14f, 0.5f, "#FFFFFF", "#FFFFFF", false, "#0B0B0F", 0.004f, 0.94f, 0f, 5, 0.7f),
                    WallpaperElement("fc_7", "Aros blancos centrales", WallpaperElementType.CONCENTRIC_RINGS, true, 0.50f, 0.50f, 0.44f, 0.44f, 0f, 1f, "#FFFFFF", "#0B0B0F", false, "#FFFFFF", 0.008f, 0.92f, 0f, 4)
                )
            )
            else -> WallpaperDesignSchema(
                id = "starter_${pkg.id}",
                title = "${pkg.name} · Composición Base",
                prompt = "Fondo generativo curado en estética ${pkg.name}: ${style.compositionRules}",
                aestheticId = pkg.id,
                aestheticName = pkg.name,
                compositionStyle = CompositionStylePreset.BALANCED,
                designNotes = style.compositionRules.take(260),
                aspectPreset = aspectPreset,
                background = WallpaperBackgroundSpec(
                    gradientType = WallpaperGradientType.LINEAR,
                    colorsHex = listOf(c.backgroundHex, c.backgroundSecondaryHex, c.surfaceElevatedHex),
                    angleDeg = 148f,
                    gradientIntensity = 0.92f,
                    lightingHex = c.glowHex,
                    lightingX = 0.65f,
                    lightingY = 0.28f,
                    lightingIntensity = 0.52f,
                    texture = style.texturePreference,
                    textureIntensity = 0.28f
                ),
                elements = listOf(
                    WallpaperElement("st_1", "Forma atmosférica", style.characteristicShapes.getOrElse(0) { WallpaperElementType.ORGANIC_BLOB }, true, 0.32f, 0.34f, 0.68f, 0.58f, -15f, 0.4f, c.primaryHex, c.secondaryHex, true, c.borderHex, 0.003f, 0.42f, 0.07f, 6, 0.65f),
                    WallpaperElement("st_2", "Anillo orbital", WallpaperElementType.CONCENTRIC_RINGS, true, 0.56f, 0.38f, 0.72f, 0.72f, 0f, 1f, c.primaryHex, c.tertiaryHex, false, c.primaryHex, 0.004f, 0.48f, 0.03f, 4),
                    WallpaperElement("st_3", "Núcleo luminoso", style.characteristicShapes.getOrElse(1) { WallpaperElementType.CIRCLE }, true, 0.66f, 0.28f, 0.34f, 0.34f, 12f, 0.5f, c.secondaryHex, c.primaryHex, true, c.borderHex, 0.003f, 0.72f, 0.08f, 5),
                    WallpaperElement("st_4", "Onda inferior", WallpaperElementType.WAVE_BAND, true, 0.5f, 0.78f, 1.3f, 0.32f, -6f, 0.2f, c.tertiaryHex, c.primaryHex, true, c.borderHex, 0.002f, 0.36f, 0.03f, 5, 0.6f),
                    WallpaperElement("st_5", "Acento geométrico", style.characteristicShapes.getOrElse(2) { WallpaperElementType.STAR }, true, 0.24f, 0.66f, 0.18f, 0.18f, 22f, 0.2f, c.primaryHex, c.tertiaryHex, true, c.textPrimaryHex, 0.002f, 0.85f, 0.05f, 5, 0.45f)
                )
            )
        }
    }
}
