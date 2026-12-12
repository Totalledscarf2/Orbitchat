package com.example.wallpapers

import org.json.JSONArray
import org.json.JSONObject

enum class WallpaperAspectPreset(
    val label: String,
    val exportWidth: Int,
    val exportHeight: Int,
    val previewRatio: Float
) {
    MOBILE_9_16("Móvil 9:16", 1080, 1920, 9f / 16f),
    DESKTOP_16_9("Escritorio 16:9", 1920, 1080, 16f / 9f),
    PORTRAIT_3_4("Retrato 3:4", 1200, 1600, 3f / 4f),
    TABLET_4_3("Tablet 4:3", 1600, 1200, 4f / 3f),
    SQUARE_1_1("Cuadrado 1:1", 1440, 1440, 1f);

    companion object {
        fun fromString(raw: String?): WallpaperAspectPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MOBILE_9_16
    }
}

enum class WallpaperGradientType(val label: String) {
    LINEAR("Lineal"),
    RADIAL("Radial"),
    SWEEP("Cónico / Sweep");

    companion object {
        fun fromString(raw: String?): WallpaperGradientType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LINEAR
    }
}

enum class WallpaperElementType(val label: String) {
    CIRCLE("Círculo"),
    ELLIPSE("Elipse"),
    RECT("Rectángulo"),
    ROUNDED_RECT("Rectángulo redondeado"),
    POLYGON("Polígono"),
    STAR("Estrella / Destello"),
    ARC_SWOOSH("Arco / Trazo Metro"),
    WAVE_BAND("Banda ondulada"),
    CONCENTRIC_RINGS("Anillos concéntricos"),
    GRID_LINES("Cuadrícula / Perspectiva"),
    RADIAL_BURST("Rayos radiales"),
    ORGANIC_BLOB("Forma orgánica"),
    TEXT_LABEL("Tipografía / Sello"),
    GLASS_ORB_SPECULAR("Orbe cristal / cromo"),
    ZIGZAG_RIBBON("Cinta zigzag"),
    ARCH_PORTAL("Arco / vitral"),
    BOTANICAL_LEAF("Hoja botánica"),
    CHECKER_CLUSTER("Damero / terrazzo");

    companion object {
        fun fromString(raw: String?): WallpaperElementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CIRCLE
    }
}

enum class WallpaperSymmetryMode(val label: String) {
    NONE("Sin simetría"),
    HORIZONTAL("Espejo horizontal"),
    VERTICAL("Espejo vertical"),
    QUAD("Simetría 4x"),
    RADIAL_6("Mandala radial 6x");

    companion object {
        fun fromString(raw: String?): WallpaperSymmetryMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class WallpaperTextureType(val label: String) {
    NONE("Limpio"),
    GRAIN("Grano fílmico"),
    SCANLINES("Scanlines CRT / VHS"),
    DOT_MATRIX("Matriz de puntos"),
    PAPER_LINES("Líneas editoriales"),
    HALFTONE("Trama semitono");

    companion object {
        fun fromString(raw: String?): WallpaperTextureType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class WallpaperShaderEffect(val label: String) {
    NONE("Sin shader"),
    CAUSTICS_WATER("Cáusticas de agua"),
    LIQUID_CHROME("Cromo líquido"),
    HOLO_IRIDESCENT("Foil iridiscente"),
    SUNBEAM_RAYS("Haces de sol"),
    CRT_CHROMATIC("Fósforo CRT");

    companion object {
        fun fromString(raw: String?): WallpaperShaderEffect =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class CompositionStylePreset(val label: String, val aiDirective: String) {
    BALANCED("Equilibrado", "Composición armónica con jerarquía clara entre foco principal, capas medias y detalles ambientales."),
    MINIMALIST("Minimalista", "Pocas formas puras (4 a 8 elementos), amplio espacio negativo, contraste limpio y equilibrio sereno."),
    MAXIMALIST("Maximalista", "Alta densidad visual (16 a 26 elementos), múltiples capas superpuestas, micro-acentos, halos y ritmo complejo."),
    ABSTRACT("Abstracto", "Formas orgánicas fluidas, ondas, gradientes atmosféricos y superposiciones expresivas sin rigidez."),
    GEOMETRIC("Geométrico", "Formas precisas (polígonos, anillos, retículas, rectángulos angulados), ritmos matemáticos y alineación nítida."),
    EXPERIMENTAL("Experimental", "Asimetría audaz, tipografía gráfica, contrastes extremos, superposiciones inesperadas y simetría creativa.");

    companion object {
        fun fromString(raw: String?): CompositionStylePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

data class WallpaperElement(
    val id: String,
    val name: String,
    val type: WallpaperElementType,
    val visible: Boolean = true,
    val x: Float = 0.5f,          // Normalized center X (0..1)
    val y: Float = 0.5f,          // Normalized center Y (0..1)
    val width: Float = 0.35f,     // Normalized width (0.02..1.6)
    val height: Float = 0.35f,    // Normalized height (0.02..1.6)
    val rotationDeg: Float = 0f,
    val cornerRadius: Float = 0.25f, // 0..1 relative radius
    val fillHex: String = "#5CC8FF",
    val fillEndHex: String = "#A78BFA",
    val useGradientFill: Boolean = false,
    val strokeHex: String = "#FFFFFF",
    val strokeWidthFraction: Float = 0f, // 0..0.04 of min(canvasW, canvasH)
    val alpha: Float = 0.85f,
    val glowRadiusFraction: Float = 0.02f, // 0..0.18
    val pointsCount: Int = 5, // polygon sides, star points, ring count, grid subdivisions
    val curveTension: Float = 0.5f, // 0.1..1.0 for waves/swooshes/blobs
    val labelText: String = "" // used for TEXT_LABEL
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("type", type.name)
        put("visible", visible)
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("width", width.toDouble())
        put("height", height.toDouble())
        put("rotationDeg", rotationDeg.toDouble())
        put("cornerRadius", cornerRadius.toDouble())
        put("fillHex", fillHex)
        put("fillEndHex", fillEndHex)
        put("useGradientFill", useGradientFill)
        put("strokeHex", strokeHex)
        put("strokeWidthFraction", strokeWidthFraction.toDouble())
        put("alpha", alpha.toDouble())
        put("glowRadiusFraction", glowRadiusFraction.toDouble())
        put("pointsCount", pointsCount)
        put("curveTension", curveTension.toDouble())
        put("labelText", labelText)
    }

    companion object {
        fun sanitizeHex(raw: String?, fallback: String): String {
            val clean = raw?.trim().orEmpty()
            return if (Regex("^#[0-9A-Fa-f]{6}$").matches(clean)) clean.uppercase() else fallback
        }

        fun fromJson(o: JSONObject, index: Int = 0): WallpaperElement = WallpaperElement(
            id = o.optString("id", "el_${index}_${System.currentTimeMillis() % 10000}").ifBlank { "el_$index" },
            name = o.optString("name", "Elemento ${index + 1}").take(42).ifBlank { "Elemento ${index + 1}" },
            type = WallpaperElementType.fromString(o.optString("type")),
            visible = o.optBoolean("visible", true),
            x = o.optDouble("x", 0.5).toFloat().coerceIn(-0.3f, 1.3f),
            y = o.optDouble("y", 0.5).toFloat().coerceIn(-0.3f, 1.3f),
            width = o.optDouble("width", 0.32).toFloat().coerceIn(0.02f, 1.8f),
            height = o.optDouble("height", 0.32).toFloat().coerceIn(0.02f, 1.8f),
            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat() % 360f,
            cornerRadius = o.optDouble("cornerRadius", 0.25).toFloat().coerceIn(0f, 1f),
            fillHex = sanitizeHex(o.optString("fillHex"), "#5CC8FF"),
            fillEndHex = sanitizeHex(o.optString("fillEndHex"), "#A78BFA"),
            useGradientFill = o.optBoolean("useGradientFill", false),
            strokeHex = sanitizeHex(o.optString("strokeHex"), "#FFFFFF"),
            strokeWidthFraction = o.optDouble("strokeWidthFraction", 0.0).toFloat().coerceIn(0f, 0.05f),
            alpha = o.optDouble("alpha", 0.85).toFloat().coerceIn(0.03f, 1f),
            glowRadiusFraction = o.optDouble("glowRadiusFraction", 0.02).toFloat().coerceIn(0f, 0.20f),
            pointsCount = o.optInt("pointsCount", 5).coerceIn(3, 24),
            curveTension = o.optDouble("curveTension", 0.5).toFloat().coerceIn(0.1f, 1f),
            labelText = o.optString("labelText", "").take(28)
        )
    }
}

data class WallpaperBackgroundSpec(
    val gradientType: WallpaperGradientType = WallpaperGradientType.LINEAR,
    val colorsHex: List<String> = listOf("#071828", "#0B3A5C", "#00E5FF"),
    val angleDeg: Float = 140f,
    val gradientIntensity: Float = 0.9f,
    val lightingHex: String = "#A3FF12",
    val lightingX: Float = 0.72f,
    val lightingY: Float = 0.24f,
    val lightingIntensity: Float = 0.48f,
    val texture: WallpaperTextureType = WallpaperTextureType.NONE,
    val textureIntensity: Float = 0.35f,
    val shaderEffect: WallpaperShaderEffect = WallpaperShaderEffect.NONE,
    val shaderIntensity: Float = 0.45f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("gradientType", gradientType.name)
        put("colorsHex", JSONArray(colorsHex))
        put("angleDeg", angleDeg.toDouble())
        put("gradientIntensity", gradientIntensity.toDouble())
        put("lightingHex", lightingHex)
        put("lightingX", lightingX.toDouble())
        put("lightingY", lightingY.toDouble())
        put("lightingIntensity", lightingIntensity.toDouble())
        put("texture", texture.name)
        put("textureIntensity", textureIntensity.toDouble())
        put("shaderEffect", shaderEffect.name)
        put("shaderIntensity", shaderIntensity.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject?): WallpaperBackgroundSpec {
            if (o == null) return WallpaperBackgroundSpec()
            val arr = o.optJSONArray("colorsHex")
            val parsedColors = if (arr != null && arr.length() >= 2) {
                (0 until arr.length()).mapNotNull { i ->
                    WallpaperElement.sanitizeHex(arr.optString(i), "").takeIf { it.isNotBlank() }
                }
            } else emptyList()
            val safeColors = if (parsedColors.size >= 2) parsedColors.take(5) else listOf("#080E24", "#0F214D", "#1E40AF")
            return WallpaperBackgroundSpec(
                gradientType = WallpaperGradientType.fromString(o.optString("gradientType")),
                colorsHex = safeColors,
                angleDeg = o.optDouble("angleDeg", 140.0).toFloat() % 360f,
                gradientIntensity = o.optDouble("gradientIntensity", 0.9).toFloat().coerceIn(0f, 1f),
                lightingHex = WallpaperElement.sanitizeHex(o.optString("lightingHex"), "#5CC8FF"),
                lightingX = o.optDouble("lightingX", 0.72).toFloat().coerceIn(0f, 1f),
                lightingY = o.optDouble("lightingY", 0.25).toFloat().coerceIn(0f, 1f),
                lightingIntensity = o.optDouble("lightingIntensity", 0.45).toFloat().coerceIn(0f, 1f),
                texture = WallpaperTextureType.fromString(o.optString("texture")),
                textureIntensity = o.optDouble("textureIntensity", 0.35).toFloat().coerceIn(0f, 1f),
                shaderEffect = WallpaperShaderEffect.fromString(o.optString("shaderEffect")),
                shaderIntensity = o.optDouble("shaderIntensity", 0.45).toFloat().coerceIn(0f, 1f)
            )
        }
    }
}

data class WallpaperDesignSchema(
    val id: String = "wp_${System.currentTimeMillis()}",
    val title: String = "Composición ORBIT",
    val prompt: String = "",
    val aestheticId: String = "frutiger_aero",
    val aestheticName: String = "Frutiger Aero",
    val compositionStyle: CompositionStylePreset = CompositionStylePreset.BALANCED,
    val designNotes: String = "",
    val aspectPreset: WallpaperAspectPreset = WallpaperAspectPreset.MOBILE_9_16,
    val symmetry: WallpaperSymmetryMode = WallpaperSymmetryMode.NONE,
    val densityScale: Float = 1.0f, // 0.3f..1.8f scales element scale or visible density
    val background: WallpaperBackgroundSpec = WallpaperBackgroundSpec(),
    val elements: List<WallpaperElement> = emptyList()
) {
    fun toJsonString(): String = toJsonObject().toString(2)

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("schemaVersion", 1)
        put("id", id)
        put("title", title)
        put("prompt", prompt)
        put("aestheticId", aestheticId)
        put("aestheticName", aestheticName)
        put("compositionStyle", compositionStyle.name)
        put("designNotes", designNotes)
        put("aspectPreset", aspectPreset.name)
        put("symmetry", symmetry.name)
        put("densityScale", densityScale.toDouble())
        put("background", background.toJson())
        put("elements", JSONArray(elements.map { it.toJson() }))
    }

    companion object {
        fun fromJsonString(raw: String): WallpaperDesignSchema? = runCatching {
            fromJsonObject(JSONObject(raw))
        }.getOrNull()

        fun fromJsonObject(o: JSONObject): WallpaperDesignSchema {
            val elsArr = o.optJSONArray("elements")
            val els = if (elsArr != null) {
                (0 until elsArr.length()).mapNotNull { i ->
                    elsArr.optJSONObject(i)?.let { WallpaperElement.fromJson(it, i) }
                }
            } else emptyList()

            return WallpaperDesignSchema(
                id = o.optString("id", "wp_${System.currentTimeMillis()}").ifBlank { "wp_${System.currentTimeMillis()}" },
                title = o.optString("title", "Composición ORBIT").take(64).ifBlank { "Composición ORBIT" },
                prompt = o.optString("prompt", "").take(600),
                aestheticId = o.optString("aestheticId", "frutiger_aero"),
                aestheticName = o.optString("aestheticName", "Frutiger Aero"),
                compositionStyle = CompositionStylePreset.fromString(o.optString("compositionStyle")),
                designNotes = o.optString("designNotes", "").take(320),
                aspectPreset = WallpaperAspectPreset.fromString(o.optString("aspectPreset")),
                symmetry = WallpaperSymmetryMode.fromString(o.optString("symmetry")),
                densityScale = o.optDouble("densityScale", 1.0).toFloat().coerceIn(0.35f, 1.8f),
                background = WallpaperBackgroundSpec.fromJson(o.optJSONObject("background")),
                elements = els
            )
        }
    }
}

data class SavedWallpaperItem(
    val id: String,
    val design: WallpaperDesignSchema,
    val versionHistory: List<WallpaperDesignSchema> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("design", design.toJsonObject())
        put("versionHistory", JSONArray(versionHistory.take(8).map { it.toJsonObject() }))
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJsonObject(o: JSONObject): SavedWallpaperItem? = runCatching {
            val designObj = o.optJSONObject("design") ?: return null
            val design = WallpaperDesignSchema.fromJsonObject(designObj)
            val histArr = o.optJSONArray("versionHistory")
            val hist = if (histArr != null) {
                (0 until histArr.length()).mapNotNull { i ->
                    histArr.optJSONObject(i)?.let { WallpaperDesignSchema.fromJsonObject(it) }
                }
            } else emptyList()
            SavedWallpaperItem(
                id = o.optString("id", design.id),
                design = design,
                versionHistory = hist,
                createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
            )
        }.getOrNull()
    }
}
