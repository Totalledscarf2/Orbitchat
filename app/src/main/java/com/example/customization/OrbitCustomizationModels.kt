package com.example.customization

import androidx.compose.ui.graphics.Color
import com.example.atelier.AestheticFrameStyle
import com.example.atelier.AestheticOrnamentStyle
import com.example.atelier.MotionStyle
import com.example.atelier.NavChromeStyle
import com.example.atelier.OrbitFontChoice
import com.example.atelier.SurfaceTextureOverlay
import com.example.atelier.SurfaceTreatment
import com.example.atelier.parseHexColor
import com.example.atelier.WorkflowSaverStyle
import org.json.JSONArray
import org.json.JSONObject

enum class VisualMaterialType(val label: String) {
    FROSTED_GLASS("Cristal esmerilado"),
    ACRYLIC_GLOSS("Acrílico brillante"),
    CHROME_METAL("Metal / Cromo"),
    SOLID_MATTE("Sólido mate"),
    TRANSLUCENT_AIR("Aire translúcido"),
    NEON_WIRE("Neón wireframe"),
    BRUTALIST_INK("Tinta brutalista");

    companion object {
        fun fromString(raw: String?): VisualMaterialType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FROSTED_GLASS
    }
}

enum class OrbitIconStyle(val label: String) {
    OUTLINED("Contorno"),
    FILLED("Relleno"),
    ROUNDED("Redondeado"),
    SHARP("Geométrico");

    companion object {
        fun fromString(raw: String?): OrbitIconStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OUTLINED
    }
}

enum class NavPosition(val label: String) {
    LEFT("Izquierda"),
    RIGHT("Derecha"),
    TOP("Superior"),
    BOTTOM("Inferior");

    companion object {
        fun fromString(raw: String?): NavPosition =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LEFT
    }
}

enum class HomeLayoutMode(val label: String) {
    MASONRY_GRID("Mosaico adaptativo"),
    TWO_COLUMNS("2 Columnas"),
    SINGLE_COLUMN("Lista vertical"),
    FREE_CANVAS("Distribución libre");

    companion object {
        fun fromString(raw: String?): HomeLayoutMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MASONRY_GRID
    }
}

enum class LogoPosition(val label: String) {
    CENTER("Centro"),
    LEFT("Izquierda"),
    RIGHT("Derecha"),
    HIDDEN("Oculto");

    companion object {
        fun fromString(raw: String?): LogoPosition =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CENTER
    }
}

enum class SearchBarStyle(val label: String) {
    FROSTED_PILL("Cápsula cristal"),
    OUTLINED_BOX("Caja delineada"),
    MINIMAL_LINE("Línea mínima"),
    SOLID_CARD("Tarjeta sólida"),
    HIDDEN("Oculta");

    companion object {
        fun fromString(raw: String?): SearchBarStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FROSTED_PILL
    }
}

enum class WallpaperPatternType(val label: String) {
    NONE("Sin patrón"),
    COSMIC_ORBIT("Órbitas cósmicas"),
    METRO_SWOOSH("Vector Metro"),
    SYNTH_GRID("Rejilla Synth"),
    DOT_MATRIX("Matriz de puntos"),
    PAPER_GRAIN("Editorial papel"),
    AURORA_WAVES("Ondas aurora"),
    RADIAL_HALO("Halo radial"),
    FRUTIGER_AERO_BUBBLES("Burbujas Aero"),
    ATOMIC_STARBURST("Estrellas Atómicas"),
    GLITTER_SPARKLES("Destellos Glitter"),
    LOMO_LIGHT_LEAKS("Fugas de Luz Lomo"),
    FOUR_COLORS_BLOCKS("Bloques 4 Colours");

    companion object {
        fun fromString(raw: String?): WallpaperPatternType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COSMIC_ORBIT
    }
}

enum class HomeWidgetType(val defaultTitle: String) {
    HERO_BANNER("Encabezado ORBIT"),
    SEARCH_BAR("Barra de búsqueda"),
    PILLARS_GRID("Tarjetas de los 4 pilares"),
    INTELLIGENCE_WIDGET("Widget Intelligence"),
    SINGULUS_WIDGET("Widget Singulus"),
    ATELIER_SHOWCASE("Vitrina Atelier"),
    PLAYER_WIDGET("Reproductor Music"),
    AESTHETIC_STRIP("Selector rápido de estilos"),
    COLLECTIONS_WIDGET("Colecciones ORBIT"),
    CLOCK_TELEMETRY("Reloj y telemetría");

    companion object {
        fun fromString(raw: String?): HomeWidgetType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PILLARS_GRID
    }
}

data class GradientSpec(
    val enabled: Boolean = true,
    val startHex: String = "#080E24",
    val endHex: String = "#11285C",
    val angleDegrees: Float = 135f,
    val intensity: Float = 0.85f,
    val alpha: Float = 0.95f
) {
    val startColor: Color get() = parseHexColor(startHex, Color(0xFF080E24)).copy(alpha = alpha.coerceIn(0f, 1f))
    val endColor: Color get() = parseHexColor(endHex, Color(0xFF11285C)).copy(alpha = (alpha * intensity).coerceIn(0f, 1f))

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("startHex", startHex)
        put("endHex", endHex)
        put("angleDegrees", angleDegrees.toDouble())
        put("intensity", intensity.toDouble())
        put("alpha", alpha.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject?, fallback: GradientSpec = GradientSpec()): GradientSpec {
            if (o == null) return fallback
            return GradientSpec(
                enabled = o.optBoolean("enabled", fallback.enabled),
                startHex = o.optString("startHex", fallback.startHex),
                endHex = o.optString("endHex", fallback.endHex),
                angleDegrees = o.optDouble("angleDegrees", fallback.angleDegrees.toDouble()).toFloat().coerceIn(0f, 360f),
                intensity = o.optDouble("intensity", fallback.intensity.toDouble()).toFloat().coerceIn(0f, 1f),
                alpha = o.optDouble("alpha", fallback.alpha.toDouble()).toFloat().coerceIn(0f, 1f)
            )
        }
    }
}

data class GlobalVisualConfig(
    val primaryHex: String = "#5CC8FF",
    val onPrimaryHex: String = "#041424",
    val secondaryHex: String = "#A78BFA",
    val tertiaryHex: String = "#34D399",
    val backgroundHex: String = "#080E24",
    val backgroundSecondaryHex: String = "#0F214D",
    val surfaceHex: String = "#1A2C58",
    val surfaceElevatedHex: String = "#243A6E",
    val textPrimaryHex: String = "#F8FAFC",
    val textSecondaryHex: String = "#CBD5E1",
    val borderHex: String = "#6A8FD4",
    val glowHex: String = "#5CC8FF",
    val isDark: Boolean = true,
    val backgroundGradient: GradientSpec = GradientSpec(true, "#080E24", "#102456", 160f, 0.9f, 1f),
    val cardGradient: GradientSpec = GradientSpec(true, "#263D78", "#152347", 145f, 0.75f, 0.62f),
    val displayFont: OrbitFontChoice = OrbitFontChoice.OUTFIT,
    val bodyFont: OrbitFontChoice = OrbitFontChoice.PLUS_JAKARTA_SANS,
    val monoFont: OrbitFontChoice = OrbitFontChoice.JETBRAINS_MONO,
    val fontScale: Float = 1.0f,
    val displayScaleMultiplier: Float = 1.08f,
    val displayWeight: Int = 700,
    val bodyWeight: Int = 400,
    val letterSpacingSp: Float = -0.2f,
    val uppercaseHeaders: Boolean = false,
    val cardCornerDp: Int = 22,
    val buttonCornerDp: Int = 20,
    val chipCornerDp: Int = 16,
    val borderWidthDp: Float = 1f,
    val borderAlpha: Float = 0.28f,
    val cutCorners: Boolean = false,
    val materialType: VisualMaterialType = VisualMaterialType.FROSTED_GLASS,
    val frameStyle: AestheticFrameStyle = AestheticFrameStyle.CLEAN,
    val surfaceAlpha: Float = 0.62f,
    val shadowElevationDp: Int = 6,
    val hardShadowOffsetDp: Int = 0,
    val glowIntensity: Float = 0.45f,
    val specularStrength: Float = 0.50f,
    val vignetteStrength: Float = 0f,
    val blurTintStrength: Float = 0.55f,
    val iconStyle: OrbitIconStyle = OrbitIconStyle.OUTLINED,
    val iconSizeDp: Int = 22,
    val iconTintHex: String = "",
    val ornamentStyle: AestheticOrnamentStyle = AestheticOrnamentStyle.NONE,
    val motionStyle: MotionStyle = MotionStyle.SPRING_SNAPPY,
    val animationSpeedMultiplier: Float = 1.0f,
    val pressBounceScale: Float = 0.97f,
    val enableDecorAnimations: Boolean = true,
    val wallpaperPattern: WallpaperPatternType = WallpaperPatternType.COSMIC_ORBIT,
    val wallpaperImageResKey: String = "img_atelier_frutiger_metro",
    val wallpaperCustomUri: String = "",
    val wallpaperOpacity: Float = 0.52f,
    val wallpaperBlurDp: Float = 0f,
    val patternIntensity: Float = 0.75f,
    val textureOverlay: Boolean = false,
    val surfaceTexture: SurfaceTextureOverlay = SurfaceTextureOverlay.NONE,
    val textureIntensity: Float = 0.35f,
    val densityMultiplier: Float = 1.0f,
    val screenPaddingDp: Int = 16,
    val itemGapDp: Int = 12
) {
    val primary: Color get() = parseHexColor(primaryHex, Color(0xFF5CC8FF))
    val onPrimary: Color get() = parseHexColor(onPrimaryHex, Color(0xFF041424))
    val secondary: Color get() = parseHexColor(secondaryHex, Color(0xFFA78BFA))
    val tertiary: Color get() = parseHexColor(tertiaryHex, Color(0xFF34D399))
    val background: Color get() = parseHexColor(backgroundHex, Color(0xFF080E24))
    val backgroundSecondary: Color get() = parseHexColor(backgroundSecondaryHex, Color(0xFF0F214D))
    val surfaceOpaque: Color get() = parseHexColor(surfaceHex, Color(0xFF1A2C58))
    val surface: Color get() = surfaceOpaque.copy(alpha = surfaceAlpha.coerceIn(0.15f, 1f))
    val surfaceElevated: Color get() = parseHexColor(surfaceElevatedHex, Color(0xFF243A6E))
    val textPrimary: Color get() = parseHexColor(textPrimaryHex, Color(0xFFF8FAFC))
    val textSecondary: Color get() = parseHexColor(textSecondaryHex, Color(0xFFCBD5E1))
    val border: Color get() = parseHexColor(borderHex, Color(0xFF6A8FD4)).copy(alpha = borderAlpha.coerceIn(0f, 1f))
    val glow: Color get() = parseHexColor(glowHex, primary)
    val customIconTint: Color? get() = if (iconTintHex.isBlank()) null else parseHexColor(iconTintHex, primary)

    fun toJson(): JSONObject = JSONObject().apply {
        put("primaryHex", primaryHex)
        put("onPrimaryHex", onPrimaryHex)
        put("secondaryHex", secondaryHex)
        put("tertiaryHex", tertiaryHex)
        put("backgroundHex", backgroundHex)
        put("backgroundSecondaryHex", backgroundSecondaryHex)
        put("surfaceHex", surfaceHex)
        put("surfaceElevatedHex", surfaceElevatedHex)
        put("textPrimaryHex", textPrimaryHex)
        put("textSecondaryHex", textSecondaryHex)
        put("borderHex", borderHex)
        put("glowHex", glowHex)
        put("isDark", isDark)
        put("backgroundGradient", backgroundGradient.toJson())
        put("cardGradient", cardGradient.toJson())
        put("displayFont", displayFont.name)
        put("bodyFont", bodyFont.name)
        put("monoFont", monoFont.name)
        put("fontScale", fontScale.toDouble())
        put("displayScaleMultiplier", displayScaleMultiplier.toDouble())
        put("displayWeight", displayWeight)
        put("bodyWeight", bodyWeight)
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("uppercaseHeaders", uppercaseHeaders)
        put("cardCornerDp", cardCornerDp)
        put("buttonCornerDp", buttonCornerDp)
        put("chipCornerDp", chipCornerDp)
        put("borderWidthDp", borderWidthDp.toDouble())
        put("borderAlpha", borderAlpha.toDouble())
        put("cutCorners", cutCorners)
        put("materialType", materialType.name)
        put("frameStyle", frameStyle.name)
        put("surfaceAlpha", surfaceAlpha.toDouble())
        put("shadowElevationDp", shadowElevationDp)
        put("hardShadowOffsetDp", hardShadowOffsetDp)
        put("glowIntensity", glowIntensity.toDouble())
        put("specularStrength", specularStrength.toDouble())
        put("vignetteStrength", vignetteStrength.toDouble())
        put("blurTintStrength", blurTintStrength.toDouble())
        put("iconStyle", iconStyle.name)
        put("iconSizeDp", iconSizeDp)
        put("iconTintHex", iconTintHex)
        put("ornamentStyle", ornamentStyle.name)
        put("motionStyle", motionStyle.name)
        put("animationSpeedMultiplier", animationSpeedMultiplier.toDouble())
        put("pressBounceScale", pressBounceScale.toDouble())
        put("enableDecorAnimations", enableDecorAnimations)
        put("wallpaperPattern", wallpaperPattern.name)
        put("wallpaperImageResKey", wallpaperImageResKey)
        put("wallpaperCustomUri", wallpaperCustomUri)
        put("wallpaperOpacity", wallpaperOpacity.toDouble())
        put("wallpaperBlurDp", wallpaperBlurDp.toDouble())
        put("patternIntensity", patternIntensity.toDouble())
        put("textureOverlay", textureOverlay)
        put("surfaceTexture", surfaceTexture.name)
        put("textureIntensity", textureIntensity.toDouble())
        put("densityMultiplier", densityMultiplier.toDouble())
        put("screenPaddingDp", screenPaddingDp)
        put("itemGapDp", itemGapDp)
    }

    companion object {
        fun fromJson(o: JSONObject?, fb: GlobalVisualConfig = GlobalVisualConfig()): GlobalVisualConfig {
            if (o == null) return fb
            val mat = VisualMaterialType.fromString(o.optString("materialType", fb.materialType.name))
            val orn = AestheticOrnamentStyle.fromString(o.optString("ornamentStyle", fb.ornamentStyle.name))
            val hardShadow = o.optInt("hardShadowOffsetDp", fb.hardShadowOffsetDp).coerceIn(0, 8)
            val corner = o.optInt("cardCornerDp", fb.cardCornerDp).coerceIn(0, 36)
            val st = when (mat) {
                VisualMaterialType.FROSTED_GLASS -> SurfaceTreatment.FROSTED_TRANSLUCENT
                VisualMaterialType.ACRYLIC_GLOSS -> SurfaceTreatment.GLOSSY_ACRYLIC_2000S
                VisualMaterialType.CHROME_METAL -> SurfaceTreatment.CHROME_METAL
                VisualMaterialType.SOLID_MATTE -> SurfaceTreatment.FLAT_EDITORIAL
                VisualMaterialType.TRANSLUCENT_AIR -> SurfaceTreatment.LIQUID_OBSIDIAN
                VisualMaterialType.NEON_WIRE -> SurfaceTreatment.NEON_WIREFRAME
                VisualMaterialType.BRUTALIST_INK -> SurfaceTreatment.BRUTALIST_GRID
            }
            val resolvedFrame = AestheticFrameStyle.fromString(o.optString("frameStyle"))
                ?: if (fb.frameStyle != AestheticFrameStyle.CLEAN) fb.frameStyle
                else AestheticFrameStyle.inferFrom(orn, st, hardShadow, corner)
            return GlobalVisualConfig(
                primaryHex = o.optString("primaryHex", fb.primaryHex),
                onPrimaryHex = o.optString("onPrimaryHex", fb.onPrimaryHex),
                secondaryHex = o.optString("secondaryHex", fb.secondaryHex),
                tertiaryHex = o.optString("tertiaryHex", fb.tertiaryHex),
                backgroundHex = o.optString("backgroundHex", fb.backgroundHex),
                backgroundSecondaryHex = o.optString("backgroundSecondaryHex", fb.backgroundSecondaryHex),
                surfaceHex = o.optString("surfaceHex", fb.surfaceHex),
                surfaceElevatedHex = o.optString("surfaceElevatedHex", fb.surfaceElevatedHex),
                textPrimaryHex = o.optString("textPrimaryHex", fb.textPrimaryHex),
                textSecondaryHex = o.optString("textSecondaryHex", fb.textSecondaryHex),
                borderHex = o.optString("borderHex", fb.borderHex),
                glowHex = o.optString("glowHex", fb.glowHex),
                isDark = o.optBoolean("isDark", fb.isDark),
                backgroundGradient = GradientSpec.fromJson(o.optJSONObject("backgroundGradient"), fb.backgroundGradient),
                cardGradient = GradientSpec.fromJson(o.optJSONObject("cardGradient"), fb.cardGradient),
                displayFont = OrbitFontChoice.fromString(o.optString("displayFont", fb.displayFont.name)),
                bodyFont = OrbitFontChoice.fromString(o.optString("bodyFont", fb.bodyFont.name)),
                monoFont = OrbitFontChoice.fromString(o.optString("monoFont", fb.monoFont.name)),
                fontScale = o.optDouble("fontScale", fb.fontScale.toDouble()).toFloat().coerceIn(0.8f, 1.35f),
                displayScaleMultiplier = o.optDouble("displayScaleMultiplier", fb.displayScaleMultiplier.toDouble()).toFloat().coerceIn(0.9f, 1.45f),
                displayWeight = o.optInt("displayWeight", fb.displayWeight).coerceIn(300, 900),
                bodyWeight = o.optInt("bodyWeight", fb.bodyWeight).coerceIn(300, 800),
                letterSpacingSp = o.optDouble("letterSpacingSp", fb.letterSpacingSp.toDouble()).toFloat().coerceIn(-1.5f, 4f),
                uppercaseHeaders = o.optBoolean("uppercaseHeaders", fb.uppercaseHeaders),
                cardCornerDp = corner,
                buttonCornerDp = o.optInt("buttonCornerDp", fb.buttonCornerDp).coerceIn(0, 32),
                chipCornerDp = o.optInt("chipCornerDp", fb.chipCornerDp).coerceIn(0, 28),
                borderWidthDp = o.optDouble("borderWidthDp", fb.borderWidthDp.toDouble()).toFloat().coerceIn(0f, 4f),
                borderAlpha = o.optDouble("borderAlpha", fb.borderAlpha.toDouble()).toFloat().coerceIn(0f, 1f),
                cutCorners = o.optBoolean("cutCorners", fb.cutCorners),
                materialType = mat,
                frameStyle = resolvedFrame,
                surfaceAlpha = o.optDouble("surfaceAlpha", fb.surfaceAlpha.toDouble()).toFloat().coerceIn(0.15f, 1f),
                shadowElevationDp = o.optInt("shadowElevationDp", fb.shadowElevationDp).coerceIn(0, 24),
                hardShadowOffsetDp = hardShadow,
                glowIntensity = o.optDouble("glowIntensity", fb.glowIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                specularStrength = o.optDouble("specularStrength", fb.specularStrength.toDouble()).toFloat().coerceIn(0f, 1f),
                vignetteStrength = o.optDouble("vignetteStrength", fb.vignetteStrength.toDouble()).toFloat().coerceIn(0f, 1f),
                blurTintStrength = o.optDouble("blurTintStrength", fb.blurTintStrength.toDouble()).toFloat().coerceIn(0f, 1f),
                iconStyle = OrbitIconStyle.fromString(o.optString("iconStyle", fb.iconStyle.name)),
                iconSizeDp = o.optInt("iconSizeDp", fb.iconSizeDp).coerceIn(16, 30),
                iconTintHex = o.optString("iconTintHex", fb.iconTintHex),
                ornamentStyle = orn,
                motionStyle = MotionStyle.fromString(o.optString("motionStyle", fb.motionStyle.name)),
                animationSpeedMultiplier = o.optDouble("animationSpeedMultiplier", fb.animationSpeedMultiplier.toDouble()).toFloat().coerceIn(0.3f, 2f),
                pressBounceScale = o.optDouble("pressBounceScale", fb.pressBounceScale.toDouble()).toFloat().coerceIn(0.88f, 1f),
                enableDecorAnimations = o.optBoolean("enableDecorAnimations", fb.enableDecorAnimations),
                wallpaperPattern = WallpaperPatternType.fromString(o.optString("wallpaperPattern", fb.wallpaperPattern.name)),
                wallpaperImageResKey = o.optString("wallpaperImageResKey", fb.wallpaperImageResKey),
                wallpaperCustomUri = o.optString("wallpaperCustomUri", fb.wallpaperCustomUri),
                wallpaperOpacity = o.optDouble("wallpaperOpacity", fb.wallpaperOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
                wallpaperBlurDp = o.optDouble("wallpaperBlurDp", fb.wallpaperBlurDp.toDouble()).toFloat().coerceIn(0f, 24f),
                patternIntensity = o.optDouble("patternIntensity", fb.patternIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                textureOverlay = o.optBoolean("textureOverlay", fb.textureOverlay),
                surfaceTexture = SurfaceTextureOverlay.fromString(o.optString("surfaceTexture", fb.surfaceTexture.name)),
                textureIntensity = o.optDouble("textureIntensity", fb.textureIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                densityMultiplier = o.optDouble("densityMultiplier", fb.densityMultiplier.toDouble()).toFloat().coerceIn(0.65f, 1.5f),
                screenPaddingDp = o.optInt("screenPaddingDp", fb.screenPaddingDp).coerceIn(6, 28),
                itemGapDp = o.optInt("itemGapDp", fb.itemGapDp).coerceIn(4, 24)
            )
        }
    }
}

data class NavConfig(
    val position: NavPosition = NavPosition.LEFT,
    val chromeStyle: NavChromeStyle = NavChromeStyle.FLOATING_CAPSULE,
    val visible: Boolean = true,
    val widthDp: Int = 60,
    val showLabels: Boolean = false,
    val alpha: Float = 0.78f,
    val itemOrder: List<String> = listOf("home", "intelligence", "atelier", "wallpapers", "music", "radio", "singulus", "llaves", "customization", "account"),
    val hiddenItems: List<String> = emptyList(),
    val iconOverrides: Map<String, String> = emptyMap()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("position", position.name)
        put("chromeStyle", chromeStyle.name)
        put("visible", visible)
        put("widthDp", widthDp)
        put("showLabels", showLabels)
        put("alpha", alpha.toDouble())
        put("itemOrder", JSONArray(itemOrder))
        put("hiddenItems", JSONArray(hiddenItems))
        put("iconOverrides", JSONObject(iconOverrides))
    }

    companion object {
        fun fromJson(o: JSONObject?, fb: NavConfig = NavConfig()): NavConfig {
            if (o == null) return fb
            val orderArr = o.optJSONArray("itemOrder")
            val order = if (orderArr != null && orderArr.length() > 0) {
                (0 until orderArr.length()).mapNotNull { orderArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else fb.itemOrder
            val hiddenArr = o.optJSONArray("hiddenItems")
            val hidden = if (hiddenArr != null) {
                (0 until hiddenArr.length()).mapNotNull { hiddenArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else fb.hiddenItems
            val iconObj = o.optJSONObject("iconOverrides")
            val icons = mutableMapOf<String, String>()
            iconObj?.keys()?.forEach { k -> icons[k] = iconObj.optString(k) }

            return NavConfig(
                position = NavPosition.fromString(o.optString("position", fb.position.name)),
                chromeStyle = NavChromeStyle.fromString(o.optString("chromeStyle", fb.chromeStyle.name)),
                visible = o.optBoolean("visible", fb.visible),
                widthDp = o.optInt("widthDp", fb.widthDp).coerceIn(50, 92),
                showLabels = o.optBoolean("showLabels", fb.showLabels),
                alpha = o.optDouble("alpha", fb.alpha.toDouble()).toFloat().coerceIn(0.3f, 1f),
                itemOrder = order,
                hiddenItems = hidden,
                iconOverrides = icons
            )
        }
    }
}

data class SearchBarConfig(
    val style: SearchBarStyle = SearchBarStyle.FROSTED_PILL,
    val heightDp: Int = 48,
    val cornerDp: Int = 50,
    val placeholderText: String = "Buscar en ORBIT...",
    val behavior: String = "SMART_ROUTE" // SMART_ROUTE, INTELLIGENCE, TAVILY_BUSCA
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("style", style.name)
        put("heightDp", heightDp)
        put("cornerDp", cornerDp)
        put("placeholderText", placeholderText)
        put("behavior", behavior)
    }

    companion object {
        fun fromJson(o: JSONObject?, fb: SearchBarConfig = SearchBarConfig()): SearchBarConfig {
            if (o == null) return fb
            return SearchBarConfig(
                style = SearchBarStyle.fromString(o.optString("style", fb.style.name)),
                heightDp = o.optInt("heightDp", fb.heightDp).coerceIn(40, 64),
                cornerDp = o.optInt("cornerDp", fb.cornerDp).coerceIn(0, 50),
                placeholderText = o.optString("placeholderText", fb.placeholderText),
                behavior = o.optString("behavior", fb.behavior)
            )
        }
    }
}

data class HomeWidgetConfig(
    val id: String,
    val type: HomeWidgetType,
    val title: String,
    val visible: Boolean = true,
    val sizeSpan: Int = 2, // 1=compact/half, 2=full width
    val heightDp: Int = 150,
    val offsetXdp: Int = 0,
    val offsetYdp: Int = 0,
    val customBgHex: String = "",
    val customAccentHex: String = "",
    val showSubtitle: Boolean = true,
    val showBadge: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("title", title)
        put("visible", visible)
        put("sizeSpan", sizeSpan)
        put("heightDp", heightDp)
        put("offsetXdp", offsetXdp)
        put("offsetYdp", offsetYdp)
        put("customBgHex", customBgHex)
        put("customAccentHex", customAccentHex)
        put("showSubtitle", showSubtitle)
        put("showBadge", showBadge)
    }

    companion object {
        fun fromJson(o: JSONObject): HomeWidgetConfig = HomeWidgetConfig(
            id = o.optString("id", "w_${System.currentTimeMillis()}"),
            type = HomeWidgetType.fromString(o.optString("type")),
            title = o.optString("title", "Widget"),
            visible = o.optBoolean("visible", true),
            sizeSpan = o.optInt("sizeSpan", 2).coerceIn(1, 2),
            heightDp = o.optInt("heightDp", 150).coerceIn(80, 340),
            offsetXdp = o.optInt("offsetXdp", 0).coerceIn(-48, 48),
            offsetYdp = o.optInt("offsetYdp", 0).coerceIn(-24, 24),
            customBgHex = o.optString("customBgHex", ""),
            customAccentHex = o.optString("customAccentHex", ""),
            showSubtitle = o.optBoolean("showSubtitle", true),
            showBadge = o.optBoolean("showBadge", true)
        )
    }
}

data class PillarCardConfig(
    val route: String,
    val title: String,
    val subtitle: String,
    val visible: Boolean = true,
    val bgStartHex: String,
    val bgEndHex: String,
    val iconKey: String,
    val showSubtitle: Boolean = true,
    val showIcon: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("route", route)
        put("title", title)
        put("subtitle", subtitle)
        put("visible", visible)
        put("bgStartHex", bgStartHex)
        put("bgEndHex", bgEndHex)
        put("iconKey", iconKey)
        put("showSubtitle", showSubtitle)
        put("showIcon", showIcon)
    }

    companion object {
        fun fromJson(o: JSONObject): PillarCardConfig = PillarCardConfig(
            route = o.optString("route", "intelligence"),
            title = o.optString("title", "Pilar"),
            subtitle = o.optString("subtitle", ""),
            visible = o.optBoolean("visible", true),
            bgStartHex = o.optString("bgStartHex", "#5B6EFF"),
            bgEndHex = o.optString("bgEndHex", "#3847B8"),
            iconKey = o.optString("iconKey", "auto_awesome"),
            showSubtitle = o.optBoolean("showSubtitle", true),
            showIcon = o.optBoolean("showIcon", true)
        )
    }
}

data class HomeDesktopConfig(
    val logoPosition: LogoPosition = LogoPosition.CENTER,
    val logoText: String = "ORBIT",
    val showTagline: Boolean = true,
    val taglineText: String = "Inteligencia, estética, música e identidades en un solo lugar.",
    val layoutMode: HomeLayoutMode = HomeLayoutMode.MASONRY_GRID,
    val pillarColumns: Int = 4,
    val horizontalAlignment: String = "CENTER", // START, CENTER, END
    val widgets: List<HomeWidgetConfig> = defaultHomeWidgets(),
    val pillarCards: List<PillarCardConfig> = defaultPillarCards()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("logoPosition", logoPosition.name)
        put("logoText", logoText)
        put("showTagline", showTagline)
        put("taglineText", taglineText)
        put("layoutMode", layoutMode.name)
        put("pillarColumns", pillarColumns)
        put("horizontalAlignment", horizontalAlignment)
        put("widgets", JSONArray(widgets.map { it.toJson() }))
        put("pillarCards", JSONArray(pillarCards.map { it.toJson() }))
    }

    companion object {
        fun defaultHomeWidgets(): List<HomeWidgetConfig> = listOf(
            HomeWidgetConfig("w_hero", HomeWidgetType.HERO_BANNER, "Encabezado ORBIT", visible = true, sizeSpan = 2, heightDp = 250),
            HomeWidgetConfig("w_pillars", HomeWidgetType.PILLARS_GRID, "Cuatro Pilares", visible = true, sizeSpan = 2, heightDp = 128),
            HomeWidgetConfig("w_intel", HomeWidgetType.INTELLIGENCE_WIDGET, "Intelligence", visible = true, sizeSpan = 1, heightDp = 140),
            HomeWidgetConfig("w_singulus", HomeWidgetType.SINGULUS_WIDGET, "Singulus", visible = true, sizeSpan = 1, heightDp = 140),
            HomeWidgetConfig("w_atelier", HomeWidgetType.ATELIER_SHOWCASE, "Atelier", visible = true, sizeSpan = 1, heightDp = 198),
            HomeWidgetConfig("w_player", HomeWidgetType.PLAYER_WIDGET, "Music Player", visible = true, sizeSpan = 1, heightDp = 198),
            HomeWidgetConfig("w_strip", HomeWidgetType.AESTHETIC_STRIP, "Perfiles rápidos", visible = true, sizeSpan = 2, heightDp = 96),
            HomeWidgetConfig("w_collections", HomeWidgetType.COLLECTIONS_WIDGET, "Colecciones", visible = true, sizeSpan = 2, heightDp = 120),
            HomeWidgetConfig("w_clock", HomeWidgetType.CLOCK_TELEMETRY, "Reloj y telemetría", visible = false, sizeSpan = 2, heightDp = 100)
        )

        fun defaultPillarCards(): List<PillarCardConfig> = listOf(
            PillarCardConfig("intelligence", "Intelligence", "Modelos IA y búsqueda web", true, "#6B7CFF", "#3E4BC8", "auto_awesome"),
            PillarCardConfig("atelier", "Atelier", "Curaduría estética y estilos", true, "#D95BFF", "#7B33C8", "palette"),
            PillarCardConfig("music", "Music", "Tu música, con Spotify", true, "#3BD3E8", "#1A749A", "music_note"),
            PillarCardConfig("radio", "Radio", "Emisoras de todo el mundo", true, "#FF7A45", "#D93A7C", "radio"),
            PillarCardConfig("singulus", "Singulus", "Identidades IA y memoria", true, "#3FD09A", "#186F66", "face")
        )

        fun fromJson(o: JSONObject?, fb: HomeDesktopConfig = HomeDesktopConfig()): HomeDesktopConfig {
            if (o == null) return fb
            val wArr = o.optJSONArray("widgets")
            val widgets = if (wArr != null && wArr.length() > 0) {
                (0 until wArr.length()).mapNotNull { i -> wArr.optJSONObject(i)?.let { HomeWidgetConfig.fromJson(it) } }
            } else fb.widgets
            val pArr = o.optJSONArray("pillarCards")
            val pillars = if (pArr != null && pArr.length() > 0) {
                (0 until pArr.length()).mapNotNull { i -> pArr.optJSONObject(i)?.let { PillarCardConfig.fromJson(it) } }
            } else fb.pillarCards
            return HomeDesktopConfig(
                logoPosition = LogoPosition.fromString(o.optString("logoPosition", fb.logoPosition.name)),
                logoText = o.optString("logoText", fb.logoText),
                showTagline = o.optBoolean("showTagline", fb.showTagline),
                taglineText = o.optString("taglineText", fb.taglineText),
                layoutMode = HomeLayoutMode.fromString(o.optString("layoutMode", fb.layoutMode.name)),
                pillarColumns = o.optInt("pillarColumns", fb.pillarColumns).coerceIn(1, 4),
                horizontalAlignment = o.optString("horizontalAlignment", fb.horizontalAlignment),
                widgets = widgets,
                pillarCards = pillars
            )
        }
    }
}

data class PillarOverrideConfig(
    val useIndependentTheme: Boolean = false,
    val customPrimaryHex: String = "#5CC8FF",
    val customBgHex: String = "#080E24",
    val customSurfaceHex: String = "#1A2C58",
    val customTextHex: String = "#F8FAFC",
    val materialOverride: VisualMaterialType? = null,
    val cornerDpOverride: Int? = null,
    val densityOverride: Float? = null,
    val appliedProfileId: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("useIndependentTheme", useIndependentTheme)
        put("customPrimaryHex", customPrimaryHex)
        put("customBgHex", customBgHex)
        put("customSurfaceHex", customSurfaceHex)
        put("customTextHex", customTextHex)
        put("materialOverride", materialOverride?.name ?: "")
        put("cornerDpOverride", cornerDpOverride ?: -1)
        put("densityOverride", densityOverride?.toDouble() ?: -1.0)
        put("appliedProfileId", appliedProfileId ?: "")
    }

    companion object {
        fun fromJson(o: JSONObject?, fb: PillarOverrideConfig = PillarOverrideConfig()): PillarOverrideConfig {
            if (o == null) return fb
            val corner = o.optInt("cornerDpOverride", -1)
            val density = o.optDouble("densityOverride", -1.0)
            val mat = o.optString("materialOverride", "")
            val prof = o.optString("appliedProfileId", "")
            return PillarOverrideConfig(
                useIndependentTheme = o.optBoolean("useIndependentTheme", fb.useIndependentTheme),
                customPrimaryHex = o.optString("customPrimaryHex", fb.customPrimaryHex),
                customBgHex = o.optString("customBgHex", fb.customBgHex),
                customSurfaceHex = o.optString("customSurfaceHex", fb.customSurfaceHex),
                customTextHex = o.optString("customTextHex", fb.customTextHex),
                materialOverride = mat.takeIf { it.isNotBlank() }?.let { VisualMaterialType.fromString(it) },
                cornerDpOverride = if (corner >= 0) corner.coerceIn(0, 36) else null,
                densityOverride = if (density > 0.0) density.toFloat().coerceIn(0.65f, 1.5f) else null,
                appliedProfileId = prof.takeIf { it.isNotBlank() }
            )
        }
    }
}

data class IntelligencePillarSettings(
    val override: PillarOverrideConfig = PillarOverrideConfig(customPrimaryHex = "#5CC8FF"),
    val chatLayout: String = "BUBBLES", // BUBBLES, TERMINAL, EDITORIAL
    val showTokenBadge: Boolean = true,
    val showCostMetrics: Boolean = true,
    val showModelCapabilities: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("override", override.toJson())
        put("chatLayout", chatLayout)
        put("showTokenBadge", showTokenBadge)
        put("showCostMetrics", showCostMetrics)
        put("showModelCapabilities", showModelCapabilities)
    }

    companion object {
        fun fromJson(o: JSONObject?): IntelligencePillarSettings {
            if (o == null) return IntelligencePillarSettings()
            return IntelligencePillarSettings(
                override = PillarOverrideConfig.fromJson(o.optJSONObject("override")),
                chatLayout = o.optString("chatLayout", "BUBBLES"),
                showTokenBadge = o.optBoolean("showTokenBadge", true),
                showCostMetrics = o.optBoolean("showCostMetrics", true),
                showModelCapabilities = o.optBoolean("showModelCapabilities", true)
            )
        }
    }
}

data class AtelierPillarSettings(
    val override: PillarOverrideConfig = PillarOverrideConfig(customPrimaryHex = "#D95BFF"),
    val catalogLayout: String = "CARDS", // CARDS, COMPACT_GRID, MAGAZINE
    val showHistorySources: Boolean = true,
    val showQuickTools: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("override", override.toJson())
        put("catalogLayout", catalogLayout)
        put("showHistorySources", showHistorySources)
        put("showQuickTools", showQuickTools)
    }

    companion object {
        fun fromJson(o: JSONObject?): AtelierPillarSettings {
            if (o == null) return AtelierPillarSettings()
            return AtelierPillarSettings(
                override = PillarOverrideConfig.fromJson(o.optJSONObject("override")),
                catalogLayout = o.optString("catalogLayout", "CARDS"),
                showHistorySources = o.optBoolean("showHistorySources", true),
                showQuickTools = o.optBoolean("showQuickTools", true)
            )
        }
    }
}

data class MusicPlayerPillarSettings(
    val override: PillarOverrideConfig = PillarOverrideConfig(customPrimaryHex = "#3BD3E8"),
    val playerLayout: String = "COSMIC_CARD", // COSMIC_CARD, VINYL_ORBIT, STUDIO_DECK, MINIMAL_BAR
    val coverCornerDp: Int = 14,
    val coverSizeDp: Int = 58,
    val showVisualizer: Boolean = true,
    val showProgressBar: Boolean = true,
    val showShuffleRepeat: Boolean = true,
    val showDeviceBadge: Boolean = true,
    val controlButtonStyle: String = "FILLED_CIRCLE" // FILLED_CIRCLE, GLASS_PILL, OUTLINE_SHARP
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("override", override.toJson())
        put("playerLayout", playerLayout)
        put("coverCornerDp", coverCornerDp)
        put("coverSizeDp", coverSizeDp)
        put("showVisualizer", showVisualizer)
        put("showProgressBar", showProgressBar)
        put("showShuffleRepeat", showShuffleRepeat)
        put("showDeviceBadge", showDeviceBadge)
        put("controlButtonStyle", controlButtonStyle)
    }

    companion object {
        fun fromJson(o: JSONObject?): MusicPlayerPillarSettings {
            if (o == null) return MusicPlayerPillarSettings()
            return MusicPlayerPillarSettings(
                override = PillarOverrideConfig.fromJson(o.optJSONObject("override")),
                playerLayout = o.optString("playerLayout", "COSMIC_CARD"),
                coverCornerDp = o.optInt("coverCornerDp", 14).coerceIn(0, 64),
                coverSizeDp = o.optInt("coverSizeDp", 58).coerceIn(40, 120),
                showVisualizer = o.optBoolean("showVisualizer", true),
                showProgressBar = o.optBoolean("showProgressBar", true),
                showShuffleRepeat = o.optBoolean("showShuffleRepeat", true),
                showDeviceBadge = o.optBoolean("showDeviceBadge", true),
                controlButtonStyle = o.optString("controlButtonStyle", "FILLED_CIRCLE")
            )
        }
    }
}

data class SingulusPillarSettings(
    val override: PillarOverrideConfig = PillarOverrideConfig(customPrimaryHex = "#3FD09A"),
    val galleryLayout: String = "LIST", // LIST, GRID, SPOTLIGHT
    val portraitCornerDp: Int = 16,
    val showPersonalityTags: Boolean = true,
    val showMemoryCount: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("override", override.toJson())
        put("galleryLayout", galleryLayout)
        put("portraitCornerDp", portraitCornerDp)
        put("showPersonalityTags", showPersonalityTags)
        put("showMemoryCount", showMemoryCount)
    }

    companion object {
        fun fromJson(o: JSONObject?): SingulusPillarSettings {
            if (o == null) return SingulusPillarSettings()
            return SingulusPillarSettings(
                override = PillarOverrideConfig.fromJson(o.optJSONObject("override")),
                galleryLayout = o.optString("galleryLayout", "LIST"),
                portraitCornerDp = o.optInt("portraitCornerDp", 16).coerceIn(0, 64),
                showPersonalityTags = o.optBoolean("showPersonalityTags", true),
                showMemoryCount = o.optBoolean("showMemoryCount", true)
            )
        }
    }
}

data class OrbitThemeProfile(
    val id: String = "orbit_cosmic_glass",
    val name: String = "ORBIT Cosmic Glass",
    val description: String = "Identidad visual base de ORBIT: cristal cósmico, barra lateral translúcida y acentos vivos.",
    val isBuiltIn: Boolean = false,
    val global: GlobalVisualConfig = GlobalVisualConfig(),
    val nav: NavConfig = NavConfig(),
    val search: SearchBarConfig = SearchBarConfig(),
    val home: HomeDesktopConfig = HomeDesktopConfig(),
    val intelligence: IntelligencePillarSettings = IntelligencePillarSettings(),
    val atelier: AtelierPillarSettings = AtelierPillarSettings(),
    val music: MusicPlayerPillarSettings = MusicPlayerPillarSettings(),
    val singulus: SingulusPillarSettings = SingulusPillarSettings(),
    val workflowSaver: WorkflowSaverStyle? = null
) {
    fun toJsonString(): String = JSONObject().apply {
        put("schemaVersion", 3)
        workflowSaver?.let { put("workflowSaver", it.toJson()) }
        put("id", id)
        put("name", name)
        put("description", description)
        put("global", global.toJson())
        put("nav", nav.toJson())
        put("search", search.toJson())
        put("home", home.toJson())
        put("intelligence", intelligence.toJson())
        put("atelier", atelier.toJson())
        put("music", music.toJson())
        put("singulus", singulus.toJson())
    }.toString(2)

    companion object {
        fun fromJsonString(raw: String, fallbackId: String = "imported_${System.currentTimeMillis()}"): OrbitThemeProfile? {
            return runCatching {
                val o = JSONObject(raw)
                OrbitThemeProfile(
                    id = o.optString("id", fallbackId).ifBlank { fallbackId },
                    name = o.optString("name", "Perfil Personalizado").take(64),
                    description = o.optString("description", "Perfil visual importado en ORBIT").take(240),
                    isBuiltIn = false,
                    global = GlobalVisualConfig.fromJson(o.optJSONObject("global")),
                    nav = NavConfig.fromJson(o.optJSONObject("nav")),
                    search = SearchBarConfig.fromJson(o.optJSONObject("search")),
                    home = HomeDesktopConfig.fromJson(o.optJSONObject("home")),
                    intelligence = IntelligencePillarSettings.fromJson(o.optJSONObject("intelligence")),
                    atelier = AtelierPillarSettings.fromJson(o.optJSONObject("atelier")),
                    music = MusicPlayerPillarSettings.fromJson(o.optJSONObject("music")),
                    singulus = SingulusPillarSettings.fromJson(o.optJSONObject("singulus")),
                    workflowSaver = WorkflowSaverStyle.read(o.optJSONObject("workflowSaver"))
                )
            }.getOrNull()
        }
    }
}
