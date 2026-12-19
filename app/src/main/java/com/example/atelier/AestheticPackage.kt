package com.example.atelier

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

enum class OrbitFontChoice(val label: String) {
    SPACE_GROTESK("Space Grotesk"),
    PLUS_JAKARTA_SANS("Plus Jakarta Sans"),
    JETBRAINS_MONO("JetBrains Mono"),
    PLAYFAIR_DISPLAY("Playfair Display"),
    SYNE("Syne"),
    OUTFIT("Outfit"),
    FREDOKA("Fredoka"),
    COURIER_PRIME("Courier Prime"),
    SILKSCREEN("Silkscreen Pixel"),
    RIGHTEOUS("Righteous Retro"),
    CHAKRA_PETCH("Chakra Petch"),
    DM_SERIF_DISPLAY("DM Serif Display"),
    BUNGEE("Bungee Display"),
    ORBITRON("Orbitron Sci-Fi");

    companion object {
        fun fromString(raw: String?): OrbitFontChoice =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPACE_GROTESK
    }
}

enum class AestheticFrameStyle(val label: String) {
    CLEAN("Limpio / Estándar"),
    AERO_AQUA_GLASS("Cristal Gel 2000s"),
    METRO_VECTOR_POP("Vector Pop Metro"),
    KITSCH_DINER_CHROME("Cromo Diner 1950s"),
    GLITTER_Y2K_BLING("Marco Blingee Y2K"),
    LOMO_FILM_STRIP("Carrete 35mm Lomo"),
    RETRO_OS_BEVEL("Ventana Win95 / CRT"),
    BRUTALIST_INK_BLOCK("Bloque Tinta Brutalista");

    companion object {
        fun fromString(raw: String?): AestheticFrameStyle? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }

        fun inferFrom(
            ornamentStyle: AestheticOrnamentStyle,
            surfaceTreatment: SurfaceTreatment,
            hardShadowOffsetDp: Int,
            cardCornerDp: Int
        ): AestheticFrameStyle = when (ornamentStyle) {
            AestheticOrnamentStyle.AERO_ORBS -> AERO_AQUA_GLASS
            AestheticOrnamentStyle.METRO_ARCS -> METRO_VECTOR_POP
            AestheticOrnamentStyle.ATOMIC_STARBURST -> KITSCH_DINER_CHROME
            AestheticOrnamentStyle.GLITTER_SPARKLES -> GLITTER_Y2K_BLING
            AestheticOrnamentStyle.LOMO_FILM_FRAME -> LOMO_FILM_STRIP
            AestheticOrnamentStyle.VAPOR_CRT_BADGE -> RETRO_OS_BEVEL
            AestheticOrnamentStyle.NONE -> when {
                surfaceTreatment == SurfaceTreatment.BRUTALIST_GRID ||
                    (hardShadowOffsetDp >= 3 && cardCornerDp <= 2) -> BRUTALIST_INK_BLOCK
                surfaceTreatment == SurfaceTreatment.GLOSSY_ACRYLIC_2000S -> AERO_AQUA_GLASS
                surfaceTreatment == SurfaceTreatment.CHROME_METAL -> KITSCH_DINER_CHROME
                else -> CLEAN
            }
        }
    }
}

enum class SurfaceTreatment(val label: String) {
    FLAT_EDITORIAL("Mate Editorial"),
    FROSTED_TRANSLUCENT("Cristal Esmerilado"),
    GLOSSY_ACRYLIC_2000S("Acrílico Gel 2000s"),
    CHROME_METAL("Metal / Cromo"),
    NEON_WIREFRAME("Neón Wireframe"),
    BRUTALIST_GRID("Tinta Brutalista"),
    LIQUID_OBSIDIAN("Obsidiana / Film");

    companion object {
        fun fromString(raw: String?): SurfaceTreatment =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LIQUID_OBSIDIAN
    }
}

enum class HomeLayoutStyle(val label: String) {
    ORBITAL_HUB("Hub Orbital"),
    METRO_TILES("Mosaico Metro"),
    EDITORIAL_MAGAZINE("Editorial Columna"),
    TERMINAL_DECK("Deck 2 Columnas"),
    SYNTH_HORIZON("Horizonte Dinámico");

    companion object {
        fun fromString(raw: String?): HomeLayoutStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORBITAL_HUB
    }
}

enum class NavChromeStyle(val label: String) {
    FLOATING_CAPSULE("Cápsula Flotante"),
    DOCK_BAR("Barra Anclada"),
    BRUTAL_STRIP("Tira Brutalista"),
    ORB_RAIL("Riel Orbital");

    companion object {
        fun fromString(raw: String?): NavChromeStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FLOATING_CAPSULE
    }
}

enum class BackgroundPattern(val label: String) {
    STARFIELD_ORBIT("Órbitas Cósmicas"),
    METRO_VECTOR_SWOOSH("Vector Metro"),
    SYNTH_GRID_HORIZON("Rejilla Horizonte"),
    DOT_MATRIX("Matriz de Puntos"),
    EDITORIAL_PAPER_GRAIN("Papel Editorial"),
    FRUTIGER_AERO_BUBBLES("Burbujas Aero"),
    ATOMIC_STARBURST("Estrellas Atómicas"),
    GLITTER_SPARKLES("Destellos Glitter"),
    LOMO_LIGHT_LEAKS("Fugas de Luz Lomo"),
    FOUR_COLORS_QUADRANTS("Cuadrantes 4 Colours");

    companion object {
        fun fromString(raw: String?): BackgroundPattern =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FRUTIGER_AERO_BUBBLES
    }
}

enum class MotionStyle(val label: String) {
    SPRING_SNAPPY("Resorte Vivo"),
    FLUID_GLIDE("Fluido Suave"),
    STEPPED_CRISP("Paso Digital");

    companion object {
        fun fromString(raw: String?): MotionStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SPRING_SNAPPY
    }
}

enum class AestheticOrnamentStyle(val label: String) {
    NONE("Sin ornamentos"),
    AERO_ORBS("Orbes de Cristal"),
    METRO_ARCS("Arcos Vectoriales"),
    ATOMIC_STARBURST("Estrellas Atómicas"),
    GLITTER_SPARKLES("Destellos Diamante"),
    LOMO_FILM_FRAME("Marco 35mm Lomo"),
    VAPOR_CRT_BADGE("Sello CRT Retro");

    companion object {
        fun fromString(raw: String?): AestheticOrnamentStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class SurfaceTextureOverlay(val label: String) {
    NONE("Limpia"),
    SCANLINES("Scanlines CRT"),
    FILM_GRAIN("Grano 35mm"),
    HALFTONE("Trama Halftone"),
    PAPER_LINES("Líneas Papel"),
    DOT_MATRIX("Matriz de Puntos");

    companion object {
        fun fromString(raw: String?): SurfaceTextureOverlay =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class AestheticColorTokens(
    val backgroundHex: String,
    val backgroundSecondaryHex: String,
    val surfaceHex: String,
    val surfaceElevatedHex: String,
    val surfaceAlpha: Float,
    val primaryHex: String,
    val onPrimaryHex: String,
    val secondaryHex: String,
    val tertiaryHex: String,
    val textPrimaryHex: String,
    val textSecondaryHex: String,
    val borderHex: String,
    val glowHex: String,
    val isDark: Boolean
) {
    val background: Color get() = parseHexColor(backgroundHex, Color(0xFF070910))
    val backgroundSecondary: Color get() = parseHexColor(backgroundSecondaryHex, Color(0xFF0E1424))
    val surface: Color get() = parseHexColor(surfaceHex, Color(0xFF121826)).copy(alpha = surfaceAlpha.coerceIn(0.25f, 1f))
    val surfaceOpaque: Color get() = parseHexColor(surfaceHex, Color(0xFF121826))
    val surfaceElevated: Color get() = parseHexColor(surfaceElevatedHex, Color(0xFF1B2336))
    val primary: Color get() = parseHexColor(primaryHex, Color(0xFF38BDF8))
    val onPrimary: Color get() = parseHexColor(onPrimaryHex, Color(0xFF041018))
    val secondary: Color get() = parseHexColor(secondaryHex, Color(0xFFF59E0B))
    val tertiary: Color get() = parseHexColor(tertiaryHex, Color(0xFFA78BFA))
    val textPrimary: Color get() = parseHexColor(textPrimaryHex, Color(0xFFF8FAFC))
    val textSecondary: Color get() = parseHexColor(textSecondaryHex, Color(0xFF94A3B8))
    val border: Color get() = parseHexColor(borderHex, Color(0xFF28354D))
    val glow: Color get() = parseHexColor(glowHex, primary)
}

data class AestheticTypographyTokens(
    val displayFont: OrbitFontChoice = OrbitFontChoice.SPACE_GROTESK,
    val bodyFont: OrbitFontChoice = OrbitFontChoice.PLUS_JAKARTA_SANS,
    val monoFont: OrbitFontChoice = OrbitFontChoice.JETBRAINS_MONO,
    val uppercaseHeaders: Boolean = false,
    val displayLetterSpacingSp: Float = -0.3f,
    val displayWeight: Int = 700,
    val bodyWeight: Int = 400,
    val fontScale: Float = 1.0f,
    val displayScaleMultiplier: Float = 1.08f
)

data class AestheticShapeTokens(
    val cardCornerDp: Int = 20,
    val buttonCornerDp: Int = 14,
    val chipCornerDp: Int = 10,
    val borderWidthDp: Float = 1f,
    val borderAlpha: Float = 0.55f,
    val cutCorners: Boolean = false,
    val hardShadowOffsetDp: Int = 0
)

data class AestheticLightingTokens(
    val shadowElevationDp: Int = 6,
    val glowIntensity: Float = 0.45f,
    val gradientAngleDeg: Float = 155f,
    val gradientIntensity: Float = 0.85f,
    val specularHighlightStrength: Float = 0.5f,
    val vignetteStrength: Float = 0f,
    val blurTintStrength: Float = 0.55f
)

data class AestheticIconographyTokens(
    val iconStyleName: String = "OUTLINED", // OUTLINED, FILLED, ROUNDED, SHARP
    val iconSizeDp: Int = 22,
    val ornamentStyle: AestheticOrnamentStyle = AestheticOrnamentStyle.NONE
)

data class AestheticMotionTokens(
    val speedMultiplier: Float = 1.0f,
    val pressBounceScale: Float = 0.97f,
    val enableAmbientAnimation: Boolean = true
)

data class AestheticLayoutTokens(
    val densityMultiplier: Float = 1.0f,
    val screenPaddingDp: Int = 16,
    val itemGapDp: Int = 12,
    val navPositionName: String = "LEFT", // LEFT, RIGHT, TOP, BOTTOM
    val navWidthDp: Int = 60,
    val navShowLabels: Boolean = false,
    val searchBarStyleName: String = "FROSTED_PILL", // FROSTED_PILL, OUTLINED_BOX, MINIMAL_LINE, SOLID_CARD
    val logoPositionName: String = "CENTER", // CENTER, LEFT, RIGHT
    val pillarColumns: Int = 4,
    val intelligenceChatLayout: String = "BUBBLES", // BUBBLES, TERMINAL, EDITORIAL
    val musicPlayerLayout: String = "COSMIC_CARD", // COSMIC_CARD, VINYL_ORBIT, STUDIO_DECK, MINIMAL_BAR
    val musicControlStyle: String = "FILLED_CIRCLE", // FILLED_CIRCLE, GLASS_PILL, OUTLINE_SHARP
    val singulusGalleryLayout: String = "LIST", // LIST, GRID, SPOTLIGHT
    val atelierCatalogLayout: String = "CARDS", // CARDS, COMPACT_GRID, MAGAZINE
    val surfaceTexture: SurfaceTextureOverlay = SurfaceTextureOverlay.NONE,
    val textureIntensity: Float = 0.35f,
    val patternIntensity: Float = 0.78f
)

data class DepartmentAccents(
    val intelligenceHex: String = "#38BDF8",
    val atelierHex: String = "#F472B6",
    val musicHex: String = "#10B981",
    val singulusHex: String = "#F59E0B"
) {
    val intelligence: Color get() = parseHexColor(intelligenceHex, Color(0xFF38BDF8))
    val atelier: Color get() = parseHexColor(atelierHex, Color(0xFFF472B6))
    val music: Color get() = parseHexColor(musicHex, Color(0xFF10B981))
    val singulus: Color get() = parseHexColor(singulusHex, Color(0xFFF59E0B))
}

internal const val AESTHETIC_PACKAGE_SCHEMA_VERSION = 5

data class AestheticPackage(
    val id: String,
    val name: String,
    val subtitle: String,
    val era: String,
    val originSummary: String,
    val culturalAssociations: String,
    val visualPhilosophy: String,
    val materials: List<String>,
    val principles: List<String>,
    val relatedAesthetics: List<String>,
    val variations: List<String>,
    val sourceAttribution: String,
    val heroDrawableKey: String = "",
    val customWallpaperUri: String = "",
    val colors: AestheticColorTokens,
    val typography: AestheticTypographyTokens,
    val shapes: AestheticShapeTokens,
    val surfaceTreatment: SurfaceTreatment,
    val homeLayout: HomeLayoutStyle,
    val navChrome: NavChromeStyle,
    val backgroundPattern: BackgroundPattern,
    val motionStyle: MotionStyle,
    val lighting: AestheticLightingTokens = AestheticLightingTokens(),
    val iconography: AestheticIconographyTokens = AestheticIconographyTokens(),
    val motion: AestheticMotionTokens = AestheticMotionTokens(),
    val layout: AestheticLayoutTokens = AestheticLayoutTokens(),
    val departmentAccents: DepartmentAccents = DepartmentAccents(),
    val frameStyle: AestheticFrameStyle = AestheticFrameStyle.CLEAN,
    val isBuiltIn: Boolean = false,
    val workflowSaver: WorkflowSaverStyle? = null
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("schemaVersion", AESTHETIC_PACKAGE_SCHEMA_VERSION)
        root.put("id", id)
        root.put("name", name)
        root.put("subtitle", subtitle)
        root.put("era", era)
        root.put("originSummary", originSummary)
        root.put("culturalAssociations", culturalAssociations)
        root.put("visualPhilosophy", visualPhilosophy)
        root.put("materials", JSONArray(materials))
        root.put("principles", JSONArray(principles))
        root.put("relatedAesthetics", JSONArray(relatedAesthetics))
        root.put("variations", JSONArray(variations))
        root.put("sourceAttribution", sourceAttribution)
        root.put("heroDrawableKey", heroDrawableKey)
        root.put("customWallpaperUri", customWallpaperUri)

        root.put("colors", JSONObject().apply {
            put("backgroundHex", colors.backgroundHex)
            put("backgroundSecondaryHex", colors.backgroundSecondaryHex)
            put("surfaceHex", colors.surfaceHex)
            put("surfaceElevatedHex", colors.surfaceElevatedHex)
            put("surfaceAlpha", colors.surfaceAlpha.toDouble())
            put("primaryHex", colors.primaryHex)
            put("onPrimaryHex", colors.onPrimaryHex)
            put("secondaryHex", colors.secondaryHex)
            put("tertiaryHex", colors.tertiaryHex)
            put("textPrimaryHex", colors.textPrimaryHex)
            put("textSecondaryHex", colors.textSecondaryHex)
            put("borderHex", colors.borderHex)
            put("glowHex", colors.glowHex)
            put("isDark", colors.isDark)
        })

        root.put("typography", JSONObject().apply {
            put("displayFont", typography.displayFont.name)
            put("bodyFont", typography.bodyFont.name)
            put("monoFont", typography.monoFont.name)
            put("uppercaseHeaders", typography.uppercaseHeaders)
            put("displayLetterSpacingSp", typography.displayLetterSpacingSp.toDouble())
            put("displayWeight", typography.displayWeight)
            put("bodyWeight", typography.bodyWeight)
            put("fontScale", typography.fontScale.toDouble())
            put("displayScaleMultiplier", typography.displayScaleMultiplier.toDouble())
        })

        root.put("shapes", JSONObject().apply {
            put("cardCornerDp", shapes.cardCornerDp)
            put("buttonCornerDp", shapes.buttonCornerDp)
            put("chipCornerDp", shapes.chipCornerDp)
            put("borderWidthDp", shapes.borderWidthDp.toDouble())
            put("borderAlpha", shapes.borderAlpha.toDouble())
            put("cutCorners", shapes.cutCorners)
            put("hardShadowOffsetDp", shapes.hardShadowOffsetDp)
        })

        root.put("lighting", JSONObject().apply {
            put("shadowElevationDp", lighting.shadowElevationDp)
            put("glowIntensity", lighting.glowIntensity.toDouble())
            put("gradientAngleDeg", lighting.gradientAngleDeg.toDouble())
            put("gradientIntensity", lighting.gradientIntensity.toDouble())
            put("specularHighlightStrength", lighting.specularHighlightStrength.toDouble())
            put("vignetteStrength", lighting.vignetteStrength.toDouble())
            put("blurTintStrength", lighting.blurTintStrength.toDouble())
        })

        root.put("iconography", JSONObject().apply {
            put("iconStyleName", iconography.iconStyleName)
            put("iconSizeDp", iconography.iconSizeDp)
            put("ornamentStyle", iconography.ornamentStyle.name)
        })

        root.put("motion", JSONObject().apply {
            put("speedMultiplier", motion.speedMultiplier.toDouble())
            put("pressBounceScale", motion.pressBounceScale.toDouble())
            put("enableAmbientAnimation", motion.enableAmbientAnimation)
        })

        root.put("layout", JSONObject().apply {
            put("densityMultiplier", layout.densityMultiplier.toDouble())
            put("screenPaddingDp", layout.screenPaddingDp)
            put("itemGapDp", layout.itemGapDp)
            put("navPositionName", layout.navPositionName)
            put("navWidthDp", layout.navWidthDp)
            put("navShowLabels", layout.navShowLabels)
            put("searchBarStyleName", layout.searchBarStyleName)
            put("logoPositionName", layout.logoPositionName)
            put("pillarColumns", layout.pillarColumns)
            put("intelligenceChatLayout", layout.intelligenceChatLayout)
            put("musicPlayerLayout", layout.musicPlayerLayout)
            put("musicControlStyle", layout.musicControlStyle)
            put("singulusGalleryLayout", layout.singulusGalleryLayout)
            put("atelierCatalogLayout", layout.atelierCatalogLayout)
            put("surfaceTexture", layout.surfaceTexture.name)
            put("textureIntensity", layout.textureIntensity.toDouble())
            put("patternIntensity", layout.patternIntensity.toDouble())
        })

        root.put("surfaceTreatment", surfaceTreatment.name)
        root.put("homeLayout", homeLayout.name)
        root.put("navChrome", navChrome.name)
        root.put("backgroundPattern", backgroundPattern.name)
        root.put("motionStyle", motionStyle.name)
        root.put("frameStyle", frameStyle.name)
        workflowSaver?.let { root.put("workflowSaver", it.toJson()) }

        root.put("departmentAccents", JSONObject().apply {
            put("intelligenceHex", departmentAccents.intelligenceHex)
            put("atelierHex", departmentAccents.atelierHex)
            put("musicHex", departmentAccents.musicHex)
            put("singulusHex", departmentAccents.singulusHex)
        })
        return root.toString()
    }

    companion object {
        fun fromJsonString(jsonStr: String, fallbackId: String = "custom_aesthetic"): AestheticPackage? {
            return try {
                val root = JSONObject(jsonStr)
                val c = root.optJSONObject("colors") ?: return null
                val t = root.optJSONObject("typography") ?: JSONObject()
                val s = root.optJSONObject("shapes") ?: JSONObject()
                val l = root.optJSONObject("lighting") ?: JSONObject()
                val ic = root.optJSONObject("iconography") ?: JSONObject()
                val mo = root.optJSONObject("motion") ?: JSONObject()
                val la = root.optJSONObject("layout") ?: JSONObject()
                val d = root.optJSONObject("departmentAccents") ?: JSONObject()

                fun JSONArray?.toStrList(): List<String> {
                    if (this == null) return emptyList()
                    return (0 until length()).mapNotNull { optString(it).takeIf { v -> v.isNotBlank() } }
                }

                AestheticPackage(
                    id = root.optString("id", fallbackId).ifBlank { fallbackId },
                    name = root.optString("name", "Estética Personalizada").take(80),
                    subtitle = root.optString("subtitle", "").take(160),
                    era = root.optString("era", "Contemporáneo").take(80),
                    originSummary = root.optString("originSummary", "").take(2000),
                    culturalAssociations = root.optString("culturalAssociations", "").take(1000),
                    visualPhilosophy = root.optString("visualPhilosophy", "").take(2000),
                    materials = root.optJSONArray("materials").toStrList().take(12),
                    principles = root.optJSONArray("principles").toStrList().take(12),
                    relatedAesthetics = root.optJSONArray("relatedAesthetics").toStrList().take(12),
                    variations = root.optJSONArray("variations").toStrList().take(12),
                    sourceAttribution = root.optString("sourceAttribution", "Atelier AI Synthesis").take(500),
                    heroDrawableKey = root.optString("heroDrawableKey", ""),
                    customWallpaperUri = root.optString("customWallpaperUri", ""),
                    colors = AestheticColorTokens(
                        backgroundHex = c.optString("backgroundHex", "#070910"),
                        backgroundSecondaryHex = c.optString("backgroundSecondaryHex", "#0E1424"),
                        surfaceHex = c.optString("surfaceHex", "#121826"),
                        surfaceElevatedHex = c.optString("surfaceElevatedHex", "#1B2336"),
                        surfaceAlpha = c.optDouble("surfaceAlpha", 0.88).toFloat().coerceIn(0.25f, 1f),
                        primaryHex = c.optString("primaryHex", "#38BDF8"),
                        onPrimaryHex = c.optString("onPrimaryHex", "#041018"),
                        secondaryHex = c.optString("secondaryHex", "#F59E0B"),
                        tertiaryHex = c.optString("tertiaryHex", "#A78BFA"),
                        textPrimaryHex = c.optString("textPrimaryHex", "#F8FAFC"),
                        textSecondaryHex = c.optString("textSecondaryHex", "#94A3B8"),
                        borderHex = c.optString("borderHex", "#28354D"),
                        glowHex = c.optString("glowHex", "#38BDF8"),
                        isDark = c.optBoolean("isDark", true)
                    ),
                    typography = AestheticTypographyTokens(
                        displayFont = OrbitFontChoice.fromString(t.optString("displayFont")),
                        bodyFont = OrbitFontChoice.fromString(t.optString("bodyFont")),
                        monoFont = OrbitFontChoice.fromString(t.optString("monoFont")),
                        uppercaseHeaders = t.optBoolean("uppercaseHeaders", false),
                        displayLetterSpacingSp = t.optDouble("displayLetterSpacingSp", -0.3).toFloat().coerceIn(-2f, 4f),
                        displayWeight = t.optInt("displayWeight", 700).coerceIn(300, 900),
                        bodyWeight = t.optInt("bodyWeight", 400).coerceIn(300, 800),
                        fontScale = t.optDouble("fontScale", 1.0).toFloat().coerceIn(0.8f, 1.35f),
                        displayScaleMultiplier = t.optDouble("displayScaleMultiplier", 1.08).toFloat().coerceIn(0.9f, 1.45f)
                    ),
                    shapes = AestheticShapeTokens(
                        cardCornerDp = s.optInt("cardCornerDp", 20).coerceIn(0, 32),
                        buttonCornerDp = s.optInt("buttonCornerDp", 14).coerceIn(0, 28),
                        chipCornerDp = s.optInt("chipCornerDp", 10).coerceIn(0, 24),
                        borderWidthDp = s.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 4f),
                        borderAlpha = s.optDouble("borderAlpha", 0.55).toFloat().coerceIn(0f, 1f),
                        cutCorners = s.optBoolean("cutCorners", false),
                        hardShadowOffsetDp = s.optInt("hardShadowOffsetDp", 0).coerceIn(0, 8)
                    ),
                    lighting = AestheticLightingTokens(
                        shadowElevationDp = l.optInt("shadowElevationDp", 6).coerceIn(0, 24),
                        glowIntensity = l.optDouble("glowIntensity", 0.45).toFloat().coerceIn(0f, 1f),
                        gradientAngleDeg = l.optDouble("gradientAngleDeg", 155.0).toFloat().coerceIn(0f, 360f),
                        gradientIntensity = l.optDouble("gradientIntensity", 0.85).toFloat().coerceIn(0f, 1f),
                        specularHighlightStrength = l.optDouble("specularHighlightStrength", 0.5).toFloat().coerceIn(0f, 1f),
                        vignetteStrength = l.optDouble("vignetteStrength", 0.0).toFloat().coerceIn(0f, 1f),
                        blurTintStrength = l.optDouble("blurTintStrength", 0.55).toFloat().coerceIn(0f, 1f)
                    ),
                    iconography = AestheticIconographyTokens(
                        iconStyleName = ic.optString("iconStyleName", "OUTLINED"),
                        iconSizeDp = ic.optInt("iconSizeDp", 22).coerceIn(16, 30),
                        ornamentStyle = AestheticOrnamentStyle.fromString(ic.optString("ornamentStyle"))
                    ),
                    motion = AestheticMotionTokens(
                        speedMultiplier = mo.optDouble("speedMultiplier", 1.0).toFloat().coerceIn(0.3f, 2f),
                        pressBounceScale = mo.optDouble("pressBounceScale", 0.97).toFloat().coerceIn(0.88f, 1f),
                        enableAmbientAnimation = mo.optBoolean("enableAmbientAnimation", true)
                    ),
                    layout = AestheticLayoutTokens(
                        densityMultiplier = la.optDouble("densityMultiplier", 1.0).toFloat().coerceIn(0.7f, 1.4f),
                        screenPaddingDp = la.optInt("screenPaddingDp", 16).coerceIn(8, 28),
                        itemGapDp = la.optInt("itemGapDp", 12).coerceIn(4, 24),
                        navPositionName = la.optString("navPositionName", "LEFT"),
                        navWidthDp = la.optInt("navWidthDp", 60).coerceIn(50, 92),
                        navShowLabels = la.optBoolean("navShowLabels", false),
                        searchBarStyleName = la.optString("searchBarStyleName", "FROSTED_PILL"),
                        logoPositionName = la.optString("logoPositionName", "CENTER"),
                        pillarColumns = la.optInt("pillarColumns", 4).coerceIn(1, 4),
                        intelligenceChatLayout = la.optString("intelligenceChatLayout", "BUBBLES"),
                        musicPlayerLayout = la.optString("musicPlayerLayout", "COSMIC_CARD"),
                        musicControlStyle = la.optString("musicControlStyle", "FILLED_CIRCLE"),
                        singulusGalleryLayout = la.optString("singulusGalleryLayout", "LIST"),
                        atelierCatalogLayout = la.optString("atelierCatalogLayout", "CARDS"),
                        surfaceTexture = SurfaceTextureOverlay.fromString(la.optString("surfaceTexture")),
                        textureIntensity = la.optDouble("textureIntensity", 0.35).toFloat().coerceIn(0f, 1f),
                        patternIntensity = la.optDouble("patternIntensity", 0.78).toFloat().coerceIn(0f, 1f)
                    ),
                    surfaceTreatment = SurfaceTreatment.fromString(root.optString("surfaceTreatment")),
                    homeLayout = HomeLayoutStyle.fromString(root.optString("homeLayout")),
                    navChrome = NavChromeStyle.fromString(root.optString("navChrome")),
                    backgroundPattern = BackgroundPattern.fromString(root.optString("backgroundPattern")),
                    motionStyle = MotionStyle.fromString(root.optString("motionStyle")),
                    departmentAccents = DepartmentAccents(
                        intelligenceHex = d.optString("intelligenceHex", "#38BDF8"),
                        atelierHex = d.optString("atelierHex", "#F472B6"),
                        musicHex = d.optString("musicHex", "#10B981"),
                        singulusHex = d.optString("singulusHex", "#F59E0B")
                    ),
                    frameStyle = AestheticFrameStyle.fromString(root.optString("frameStyle"))
                        ?: AestheticFrameStyle.inferFrom(
                            ornamentStyle = AestheticOrnamentStyle.fromString(ic.optString("ornamentStyle")),
                            surfaceTreatment = SurfaceTreatment.fromString(root.optString("surfaceTreatment")),
                            hardShadowOffsetDp = s.optInt("hardShadowOffsetDp", 0),
                            cardCornerDp = s.optInt("cardCornerDp", 20)
                        ),
                    isBuiltIn = false,
                    workflowSaver = WorkflowSaverStyle.read(root.optJSONObject("workflowSaver"))
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class AestheticValidationResult(
    val valid: Boolean,
    val issues: List<String>
)

fun validateAestheticPackage(pkg: AestheticPackage): AestheticValidationResult {
    val issues = mutableListOf<String>()
    if (pkg.name.isBlank()) issues.add("El nombre del paquete no puede estar vacío.")
    val hexRegex = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
    listOf(
        "background" to pkg.colors.backgroundHex,
        "surface" to pkg.colors.surfaceHex,
        "primary" to pkg.colors.primaryHex,
        "textPrimary" to pkg.colors.textPrimaryHex
    ).forEach { (label, hex) ->
        if (!hexRegex.matches(hex)) issues.add("Color hexadecimal inválido en '$label': $hex")
    }
    if (pkg.shapes.cardCornerDp !in 0..32) issues.add("El radio de tarjeta debe estar entre 0 y 32 dp.")
    if (pkg.shapes.borderWidthDp !in 0f..4f) issues.add("El grosor de borde debe estar entre 0 y 4 dp.")
    return AestheticValidationResult(valid = issues.isEmpty(), issues = issues)
}

/**
 * Enforces authentic visual coherence and full WCAG readability across background, surfaces,
 * primary buttons (primary/onPrimary), secondary text, borders, and surface treatments.
 */
fun enforceAestheticCoherence(pkg: AestheticPackage): AestheticPackage {
    val bg = parseHexColor(pkg.colors.backgroundHex, Color(0xFF070910))
    val bgLum = relativeLuminance(bg)
    val autoDark = bgLum < 0.42f

    // Ensure surface contrasts slightly or stays in theme polarity
    val rawSurface = parseHexColor(pkg.colors.surfaceHex, if (autoDark) Color(0xFF141C2E) else Color(0xFFFFFFFF))
    val safeSurfaceHex = if (autoDark && relativeLuminance(rawSurface) > 0.55f) "#162036"
    else if (!autoDark && relativeLuminance(rawSurface) < 0.35f) "#FFFFFF"
    else pkg.colors.surfaceHex
    val surface = parseHexColor(safeSurfaceHex, rawSurface)

    val safeSurfaceAlpha = if (!autoDark) pkg.colors.surfaceAlpha.coerceAtLeast(0.78f)
    else pkg.colors.surfaceAlpha.coerceIn(0.45f, 0.96f)

    // Ensure textPrimary is >= 4.5:1 against BOTH background and surface
    val rawTextPrimary = parseHexColor(pkg.colors.textPrimaryHex, if (autoDark) Color(0xFFF8FAFC) else Color(0xFF0F172A))
    val safeTextPrimaryHex = if (
        contrastRatio(rawTextPrimary, bg) >= 4.5f &&
        contrastRatio(rawTextPrimary, surface) >= 4.5f
    ) {
        pkg.colors.textPrimaryHex
    } else {
        pickBestContrastHex(bg, surface, candidates = listOf("#F8FAFC", "#FFFFFF", "#0B1E36", "#111827"))
    }

    // Ensure textSecondary is >= 3.2:1 against BOTH background and surface
    val rawTextSecondary = parseHexColor(pkg.colors.textSecondaryHex, if (autoDark) Color(0xFF94A3B8) else Color(0xFF475569))
    val safeTextSecondaryHex = if (
        contrastRatio(rawTextSecondary, bg) >= 3.2f &&
        contrastRatio(rawTextSecondary, surface) >= 3.2f
    ) {
        pkg.colors.textSecondaryHex
    } else {
        if (autoDark) "#CBD5E1" else "#334155"
    }

    // Ensure onPrimary is >= 4.5:1 against primary button fill
    val primary = parseHexColor(pkg.colors.primaryHex, Color(0xFF38BDF8))
    val rawOnPrimary = parseHexColor(pkg.colors.onPrimaryHex, Color.White)
    val safeOnPrimaryHex = if (contrastRatio(rawOnPrimary, primary) >= 4.5f) {
        pkg.colors.onPrimaryHex
    } else {
        if (contrastRatio(Color(0xFFFFFFFF), primary) >= contrastRatio(Color(0xFF071320), primary)) {
            "#FFFFFF"
        } else {
            "#071320"
        }
    }

    val safeBorderHex = run {
        val b = parseHexColor(pkg.colors.borderHex, if (autoDark) Color(0xFF334155) else Color(0xFF94A3B8))
        if (contrastRatio(b, bg) < 1.25f) {
            if (autoDark) "#475569" else "#64748B"
        } else {
            pkg.colors.borderHex
        }
    }

    val coherentShapes = when {
        pkg.frameStyle == AestheticFrameStyle.BRUTALIST_INK_BLOCK || pkg.surfaceTreatment == SurfaceTreatment.BRUTALIST_GRID -> pkg.shapes.copy(
            cardCornerDp = 0,
            buttonCornerDp = 0,
            chipCornerDp = 0,
            borderWidthDp = pkg.shapes.borderWidthDp.coerceAtLeast(2.0f),
            borderAlpha = pkg.shapes.borderAlpha.coerceAtLeast(0.90f),
            hardShadowOffsetDp = pkg.shapes.hardShadowOffsetDp.coerceAtLeast(4)
        )
        pkg.frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL -> pkg.shapes.copy(
            cardCornerDp = pkg.shapes.cardCornerDp.coerceAtMost(4),
            buttonCornerDp = pkg.shapes.buttonCornerDp.coerceAtMost(3),
            chipCornerDp = pkg.shapes.chipCornerDp.coerceAtMost(3),
            borderWidthDp = pkg.shapes.borderWidthDp.coerceAtLeast(1.8f)
        )
        pkg.frameStyle == AestheticFrameStyle.LOMO_FILM_STRIP -> pkg.shapes.copy(
            cardCornerDp = pkg.shapes.cardCornerDp.coerceAtMost(4),
            buttonCornerDp = pkg.shapes.buttonCornerDp.coerceAtMost(4),
            chipCornerDp = pkg.shapes.chipCornerDp.coerceAtMost(4)
        )
        pkg.surfaceTreatment == SurfaceTreatment.GLOSSY_ACRYLIC_2000S -> pkg.shapes.copy(
            cardCornerDp = pkg.shapes.cardCornerDp.coerceAtLeast(16)
        )
        else -> pkg.shapes
    }

    val coherentLighting = when (pkg.surfaceTreatment) {
        SurfaceTreatment.GLOSSY_ACRYLIC_2000S, SurfaceTreatment.CHROME_METAL ->
            pkg.lighting.copy(specularHighlightStrength = pkg.lighting.specularHighlightStrength.coerceAtLeast(0.58f))
        SurfaceTreatment.NEON_WIREFRAME ->
            pkg.lighting.copy(glowIntensity = pkg.lighting.glowIntensity.coerceAtLeast(0.65f))
        SurfaceTreatment.BRUTALIST_GRID ->
            pkg.lighting.copy(shadowElevationDp = 0, glowIntensity = 0f)
        else -> pkg.lighting
    }

    return pkg.copy(
        colors = pkg.colors.copy(
            isDark = autoDark,
            surfaceHex = safeSurfaceHex,
            surfaceAlpha = safeSurfaceAlpha,
            onPrimaryHex = safeOnPrimaryHex,
            textPrimaryHex = safeTextPrimaryHex,
            textSecondaryHex = safeTextSecondaryHex,
            borderHex = safeBorderHex
        ),
        shapes = coherentShapes,
        lighting = coherentLighting
    )
}

fun relativeLuminance(color: Color): Float {
    fun linearize(channel: Float): Float =
        if (channel <= 0.03928f) channel / 12.92f
        else ((channel + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    val r = linearize(color.red)
    val g = linearize(color.green)
    val b = linearize(color.blue)
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

fun contrastRatio(a: Color, b: Color): Float {
    val l1 = relativeLuminance(a)
    val l2 = relativeLuminance(b)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun pickBestContrastHex(bg: Color, surface: Color, candidates: List<String>): String {
    return candidates.maxByOrNull { hex ->
        val c = parseHexColor(hex, Color.White)
        minOf(contrastRatio(c, bg), contrastRatio(c, surface))
    } ?: "#F8FAFC"
}

fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(value)
    } catch (_: Exception) {
        fallback
    }
}
