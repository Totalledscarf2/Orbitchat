package com.example.posters

import com.example.atelier.AestheticCatalog
import com.example.atelier.OrbitFontChoice
import com.google.firebase.ai.type.AspectRatio
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PosterCreativeMode(
    val label: String,
    val tagline: String,
    val aiGuidance: String
) {
    ARTISTIC(
        label = "Artístico",
        tagline = "Expresión visual, trazo ilustrativo y atmósfera poética",
        aiGuidance = "Prioriza composición expresiva, textura rica, iluminación emotiva y foco artístico protagónico."
    ),
    EDITORIAL(
        label = "Editorial",
        tagline = "Retícula suiza, contraste serif/sans y ritmo de revista",
        aiGuidance = "Aplica retícula editorial estructurada, márgenes generosos, jerarquía tipográfica clara y equilibrio asimétrico."
    ),
    COMMERCIAL(
        label = "Comercial",
        tagline = "Alto impacto publicitario, foco en producto/mensaje y CTA",
        aiGuidance = "Crea punto focal contundente de alta legibilidad, contraste comercial limpio y espacio estratégico para llamada a la acción."
    ),
    CULTURAL(
        label = "Cultural",
        tagline = "Conciertos, festivales, teatro, exposiciones y agenda urbana",
        aiGuidance = "Construye atmósfera icónica de cartel cultural con jerarquía clara para título de evento, fecha, sede e información clave."
    ),
    EXPERIMENTAL(
        label = "Experimental",
        tagline = "Ruptura radical, collage vanguardista y tensión gráfica",
        aiGuidance = "Explora asimetría extrema, superposiciones inesperadas, tipografía disruptiva y densidad gráfica maximalista o deconstructiva."
    ),
    MINIMAL(
        label = "Minimal",
        tagline = "Silencio visual, precisión geométrica y fuerza tipográfica",
        aiGuidance = "Maximiza el espacio negativo limpio, reduce elementos superfluos y da absoluto protagonismo a forma y tipografía."
    );

    companion object {
        fun fromString(raw: String?): PosterCreativeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CULTURAL
    }
}

enum class PosterTextStrategy(
    val label: String,
    val description: String
) {
    AI_INTEGRATED(
        label = "IA Integrada",
        description = "La IA genera el póster completo con tipografía artística integrada en la composición."
    ),
    HYBRID_OVERLAY(
        label = "Híbrido (Arte IA + Texto Nítido)",
        description = "La IA genera el arte visual limpio y ORBIT renderiza los textos editables con precisión."
    ),
    ART_ONLY(
        label = "Solo Arte Visual",
        description = "Composición visual pura sin bloques de texto superpuestos."
    );

    companion object {
        fun fromString(raw: String?): PosterTextStrategy =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AI_INTEGRATED
    }
}

enum class PosterAspectPreset(
    val label: String,
    val shortBadge: String,
    val defaultWidth: Int,
    val defaultHeight: Int,
    val ratio: Float
) {
    VERTICAL_2_3("Vertical 2:3", "2:3", 1200, 1800, 2f / 3f),
    VERTICAL_3_4("Vertical 3:4", "3:4", 1200, 1600, 3f / 4f),
    A4("A4 Impresión", "A4", 1400, 1980, 210f / 297f),
    A3("A3 Gran Formato", "A3", 1754, 2480, 297f / 420f),
    SQUARE_1_1("Cuadrado 1:1", "1:1", 1440, 1440, 1f),
    LANDSCAPE_16_9("Horizontal 16:9", "16:9", 1920, 1080, 16f / 9f),
    CUSTOM("Formato Personalizado", "Custom", 1400, 1750, 4f / 5f);

    fun resolveAspectRatio(customW: Int, customH: Int): Float {
        if (this != CUSTOM) return ratio
        val w = customW.coerceAtLeast(1)
        val h = customH.coerceAtLeast(1)
        return (w.toFloat() / h.toFloat()).coerceIn(0.35f, 2.8f)
    }

    fun resolveExportDimensions(customW: Int, customH: Int, resolutionScale: Float = 1f): Pair<Int, Int> {
        val baseRatio = resolveAspectRatio(customW, customH)
        return if (this == CUSTOM) {
            val baseLong = (1800f * resolutionScale).toInt().coerceIn(720, 4096)
            if (baseRatio >= 1f) {
                baseLong to (baseLong / baseRatio).toInt().coerceAtLeast(360)
            } else {
                (baseLong * baseRatio).toInt().coerceAtLeast(360) to baseLong
            }
        } else {
            val w = (defaultWidth * resolutionScale).toInt().coerceIn(600, 4096)
            val h = (defaultHeight * resolutionScale).toInt().coerceIn(600, 4096)
            w to h
        }
    }

    fun toNearestAiAspectRatio(customW: Int, customH: Int): AspectRatio {
        val r = resolveAspectRatio(customW, customH)
        return when {
            r < 0.62f -> AspectRatio.PORTRAIT_9x16
            r < 0.71f -> AspectRatio.PORTRAIT_2x3
            r < 0.78f -> AspectRatio.PORTRAIT_3x4
            r < 0.90f -> AspectRatio.PORTRAIT_4x5
            r <= 1.12f -> AspectRatio.SQUARE_1x1
            r <= 1.30f -> AspectRatio.LANDSCAPE_5x4
            r <= 1.42f -> AspectRatio.LANDSCAPE_4x3
            r <= 1.62f -> AspectRatio.LANDSCAPE_3x2
            r <= 2.05f -> AspectRatio.LANDSCAPE_16x9
            else -> AspectRatio.LANDSCAPE_21x9
        }
    }

    companion object {
        fun fromString(raw: String?): PosterAspectPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VERTICAL_2_3
    }
}

enum class PosterComplexity(val label: String, val aiDirective: String, val defaultDensity: Float) {
    LOW("Limpia", "Composición despejada con pocos focos y respiro generoso.", 0.25f),
    BALANCED("Equilibrada", "Jerarquía armónica entre elemento central, atmósfera y acentos.", 0.55f),
    RICH("Rica en Detalle", "Capas superpuestas, ornamentos sutiles y textura profunda.", 0.78f),
    MAXIMALIST("Maximalista", "Alta densidad gráfica, múltiples planos, brillos y dinamismo vibrante.", 0.95f);

    companion object {
        fun fromString(raw: String?): PosterComplexity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class PosterOverlayRole(val label: String) {
    MAIN_TITLE("Título Principal"),
    SUBTITLE("Subtítulo"),
    SECONDARY("Texto Secundario"),
    METADATA("Fecha / Sede / Info"),
    BADGE("Sello / CTA"),
    FRAME_BORDER("Marco Gráfico"),
    DIVIDER_LINE("Línea / Separador");

    companion object {
        fun fromString(raw: String?): PosterOverlayRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MAIN_TITLE
    }
}

enum class PosterTextAlignment(val label: String) {
    START("Izquierda"),
    CENTER("Centrado"),
    END("Derecha");

    companion object {
        fun fromString(raw: String?): PosterTextAlignment =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: START
    }
}

enum class PosterImageQualityMode(val label: String, val subtitle: String) {
    FAST_NANO_2_1("Rápido (Nano Banana 2.1)", "Síntesis ágil ideal para exploración y fondos"),
    PRO_TEXT_FIDELITY("Pro Tipográfico (Nano Banana Pro)", "Máxima fidelidad para texto integrado y detalle");

    companion object {
        fun fromString(raw: String?): PosterImageQualityMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FAST_NANO_2_1
    }
}

data class AestheticBlendWeight(
    val aestheticId: String,
    val aestheticName: String,
    val weight: Float = 1f
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("aestheticId", aestheticId)
        put("aestheticName", aestheticName)
        put("weight", weight.toDouble())
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): AestheticBlendWeight? {
            if (obj == null) return null
            val id = obj.optString("aestheticId", "")
            if (id.isBlank()) return null
            return AestheticBlendWeight(
                aestheticId = id,
                aestheticName = obj.optString("aestheticName", id),
                weight = obj.optDouble("weight", 1.0).toFloat().coerceIn(0.1f, 1f)
            )
        }
    }
}

data class PosterBrief(
    val mainTitle: String = "",
    val subtitle: String = "",
    val secondaryText: String = "",
    val additionalInfo: String = "",
    val theme: String = "",
    val compositionDescription: String = "",
    val freeformIdea: String = "",
    val format: PosterAspectPreset = PosterAspectPreset.VERTICAL_2_3,
    val customWidthRatio: Int = 4,
    val customHeightRatio: Int = 5,
    val creativeMode: PosterCreativeMode = PosterCreativeMode.CULTURAL,
    val textStrategy: PosterTextStrategy = PosterTextStrategy.AI_INTEGRATED,
    val qualityMode: PosterImageQualityMode = PosterImageQualityMode.FAST_NANO_2_1,
    val complexity: PosterComplexity = PosterComplexity.BALANCED,
    val aestheticBindings: List<AestheticBlendWeight> = listOf(
        AestheticBlendWeight(
            aestheticId = AestheticCatalog.frutigerMetro.id,
            aestheticName = AestheticCatalog.frutigerMetro.name,
            weight = 1f
        )
    ),
    val customPaletteHex: List<String> = emptyList(),
    val openRouterModelId: String = ""
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("mainTitle", mainTitle)
        put("subtitle", subtitle)
        put("secondaryText", secondaryText)
        put("additionalInfo", additionalInfo)
        put("theme", theme)
        put("compositionDescription", compositionDescription)
        put("freeformIdea", freeformIdea)
        put("format", format.name)
        put("customWidthRatio", customWidthRatio)
        put("customHeightRatio", customHeightRatio)
        put("creativeMode", creativeMode.name)
        put("textStrategy", textStrategy.name)
        put("qualityMode", qualityMode.name)
        put("complexity", complexity.name)
        put("aestheticBindings", JSONArray(aestheticBindings.map { it.toJsonObject() }))
        put("customPaletteHex", JSONArray(customPaletteHex))
        put("openRouterModelId", openRouterModelId)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterBrief {
            if (obj == null) return PosterBrief()
            val bindingsArr = obj.optJSONArray("aestheticBindings")
            val bindings = if (bindingsArr != null) {
                (0 until bindingsArr.length()).mapNotNull { i ->
                    AestheticBlendWeight.fromJsonObject(bindingsArr.optJSONObject(i))
                }
            } else emptyList()
            val paletteArr = obj.optJSONArray("customPaletteHex")
            val palette = if (paletteArr != null) {
                (0 until paletteArr.length()).mapNotNull { i ->
                    paletteArr.optString(i, "").takeIf { it.isNotBlank() }
                }
            } else emptyList()
            return PosterBrief(
                mainTitle = obj.optString("mainTitle", ""),
                subtitle = obj.optString("subtitle", ""),
                secondaryText = obj.optString("secondaryText", ""),
                additionalInfo = obj.optString("additionalInfo", ""),
                theme = obj.optString("theme", ""),
                compositionDescription = obj.optString("compositionDescription", ""),
                freeformIdea = obj.optString("freeformIdea", ""),
                format = PosterAspectPreset.fromString(obj.optString("format")),
                customWidthRatio = obj.optInt("customWidthRatio", 4).coerceIn(1, 32),
                customHeightRatio = obj.optInt("customHeightRatio", 5).coerceIn(1, 32),
                creativeMode = PosterCreativeMode.fromString(obj.optString("creativeMode")),
                textStrategy = PosterTextStrategy.fromString(obj.optString("textStrategy")),
                qualityMode = PosterImageQualityMode.fromString(obj.optString("qualityMode")),
                complexity = PosterComplexity.fromString(obj.optString("complexity")),
                aestheticBindings = bindings.ifEmpty { PosterBrief().aestheticBindings },
                customPaletteHex = palette,
                openRouterModelId = obj.optString("openRouterModelId", "")
            )
        }
    }
}

data class PosterArtDirection(
    val conceptSummary: String = "",
    val compositionPlan: String = "",
    val visualHierarchyNotes: String = "",
    val typographyDirection: String = "",
    val colorStrategy: String = "",
    val legibilityNotes: String = "",
    val imageGenerationPrompt: String = "",
    val negativeGuidance: String = "",
    val suggestedPaletteHex: List<String> = emptyList()
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("conceptSummary", conceptSummary)
        put("compositionPlan", compositionPlan)
        put("visualHierarchyNotes", visualHierarchyNotes)
        put("typographyDirection", typographyDirection)
        put("colorStrategy", colorStrategy)
        put("legibilityNotes", legibilityNotes)
        put("imageGenerationPrompt", imageGenerationPrompt)
        put("negativeGuidance", negativeGuidance)
        put("suggestedPaletteHex", JSONArray(suggestedPaletteHex))
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterArtDirection {
            if (obj == null) return PosterArtDirection()
            val paletteArr = obj.optJSONArray("suggestedPaletteHex")
            val palette = if (paletteArr != null) {
                (0 until paletteArr.length()).mapNotNull { i ->
                    paletteArr.optString(i, "").takeIf { it.isNotBlank() }
                }
            } else emptyList()
            return PosterArtDirection(
                conceptSummary = obj.optString("conceptSummary", ""),
                compositionPlan = obj.optString("compositionPlan", ""),
                visualHierarchyNotes = obj.optString("visualHierarchyNotes", ""),
                typographyDirection = obj.optString("typographyDirection", ""),
                colorStrategy = obj.optString("colorStrategy", ""),
                legibilityNotes = obj.optString("legibilityNotes", ""),
                imageGenerationPrompt = obj.optString("imageGenerationPrompt", ""),
                negativeGuidance = obj.optString("negativeGuidance", ""),
                suggestedPaletteHex = palette
            )
        }
    }
}

data class PosterOverlayLayer(
    val id: String = "layer_${UUID.randomUUID().toString().take(8)}",
    val role: PosterOverlayRole = PosterOverlayRole.MAIN_TITLE,
    val text: String = "",
    val visible: Boolean = true,
    val xFraction: Float = 0.08f,
    val yFraction: Float = 0.08f,
    val widthFraction: Float = 0.84f,
    val fontChoice: OrbitFontChoice = OrbitFontChoice.SYNE,
    val fontSizeSpBase: Float = 38f,
    val bold: Boolean = true,
    val uppercase: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val colorHex: String = "#FFFFFF",
    val pillBackgroundHex: String = "",
    val alignment: PosterTextAlignment = PosterTextAlignment.START,
    val rotationDeg: Float = 0f,
    val shadowStrength: Float = 0.45f,
    val opacity: Float = 1f
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role.name)
        put("text", text)
        put("visible", visible)
        put("xFraction", xFraction.toDouble())
        put("yFraction", yFraction.toDouble())
        put("widthFraction", widthFraction.toDouble())
        put("fontChoice", fontChoice.name)
        put("fontSizeSpBase", fontSizeSpBase.toDouble())
        put("bold", bold)
        put("uppercase", uppercase)
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("colorHex", colorHex)
        put("pillBackgroundHex", pillBackgroundHex)
        put("alignment", alignment.name)
        put("rotationDeg", rotationDeg.toDouble())
        put("shadowStrength", shadowStrength.toDouble())
        put("opacity", opacity.toDouble())
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterOverlayLayer? {
            if (obj == null) return null
            return PosterOverlayLayer(
                id = obj.optString("id", "layer_${UUID.randomUUID().toString().take(6)}"),
                role = PosterOverlayRole.fromString(obj.optString("role")),
                text = obj.optString("text", ""),
                visible = obj.optBoolean("visible", true),
                xFraction = obj.optDouble("xFraction", 0.08).toFloat().coerceIn(0f, 0.95f),
                yFraction = obj.optDouble("yFraction", 0.08).toFloat().coerceIn(0f, 0.95f),
                widthFraction = obj.optDouble("widthFraction", 0.84).toFloat().coerceIn(0.15f, 0.98f),
                fontChoice = OrbitFontChoice.fromString(obj.optString("fontChoice")),
                fontSizeSpBase = obj.optDouble("fontSizeSpBase", 32.0).toFloat().coerceIn(10f, 110f),
                bold = obj.optBoolean("bold", true),
                uppercase = obj.optBoolean("uppercase", false),
                letterSpacingSp = obj.optDouble("letterSpacingSp", 0.0).toFloat().coerceIn(-2f, 12f),
                colorHex = obj.optString("colorHex", "#FFFFFF"),
                pillBackgroundHex = obj.optString("pillBackgroundHex", ""),
                alignment = PosterTextAlignment.fromString(obj.optString("alignment")),
                rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-45f, 45f),
                shadowStrength = obj.optDouble("shadowStrength", 0.45).toFloat().coerceIn(0f, 1f),
                opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0.05f, 1f)
            )
        }
    }
}

data class PosterBackgroundFilter(
    val brightness: Float = 0f,       // -0.35f .. 0.35f
    val contrast: Float = 1f,         // 0.7f .. 1.45f
    val saturation: Float = 1f,       // 0f .. 1.6f
    val tintHex: String = "",
    val tintStrength: Float = 0f,     // 0f .. 0.65f
    val vignetteStrength: Float = 0.12f,
    val grainStrength: Float = 0.06f,
    val overlayDensity: Float = 0.5f  // 0f .. 1f controls decorative accents / legibility scrim
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("tintHex", tintHex)
        put("tintStrength", tintStrength.toDouble())
        put("vignetteStrength", vignetteStrength.toDouble())
        put("grainStrength", grainStrength.toDouble())
        put("overlayDensity", overlayDensity.toDouble())
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterBackgroundFilter {
            if (obj == null) return PosterBackgroundFilter()
            return PosterBackgroundFilter(
                brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.4f, 0.4f),
                contrast = obj.optDouble("contrast", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                saturation = obj.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 1.8f),
                tintHex = obj.optString("tintHex", ""),
                tintStrength = obj.optDouble("tintStrength", 0.0).toFloat().coerceIn(0f, 0.75f),
                vignetteStrength = obj.optDouble("vignetteStrength", 0.12).toFloat().coerceIn(0f, 0.85f),
                grainStrength = obj.optDouble("grainStrength", 0.06).toFloat().coerceIn(0f, 0.6f),
                overlayDensity = obj.optDouble("overlayDensity", 0.5).toFloat().coerceIn(0f, 1f)
            )
        }
    }
}

data class PosterRevision(
    val id: String = "rev_${UUID.randomUUID().toString().take(8)}",
    val versionNumber: Int = 1,
    val changeNote: String = "Versión inicial",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val brief: PosterBrief = PosterBrief(),
    val artDirection: PosterArtDirection = PosterArtDirection(),
    val artworkFileName: String = "",
    val overlayLayers: List<PosterOverlayLayer> = emptyList(),
    val backgroundFilter: PosterBackgroundFilter = PosterBackgroundFilter()
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("versionNumber", versionNumber)
        put("changeNote", changeNote)
        put("createdAtMillis", createdAtMillis)
        put("brief", brief.toJsonObject())
        put("artDirection", artDirection.toJsonObject())
        put("artworkFileName", artworkFileName)
        put("overlayLayers", JSONArray(overlayLayers.map { it.toJsonObject() }))
        put("backgroundFilter", backgroundFilter.toJsonObject())
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterRevision? {
            if (obj == null) return null
            val layersArr = obj.optJSONArray("overlayLayers")
            val layers = if (layersArr != null) {
                (0 until layersArr.length()).mapNotNull { i ->
                    PosterOverlayLayer.fromJsonObject(layersArr.optJSONObject(i))
                }
            } else emptyList()
            return PosterRevision(
                id = obj.optString("id", "rev_1"),
                versionNumber = obj.optInt("versionNumber", 1).coerceAtLeast(1),
                changeNote = obj.optString("changeNote", "Versión"),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                brief = PosterBrief.fromJsonObject(obj.optJSONObject("brief")),
                artDirection = PosterArtDirection.fromJsonObject(obj.optJSONObject("artDirection")),
                artworkFileName = obj.optString("artworkFileName", ""),
                overlayLayers = layers,
                backgroundFilter = PosterBackgroundFilter.fromJsonObject(obj.optJSONObject("backgroundFilter"))
            )
        }
    }
}

data class PosterProject(
    val id: String = "poster_${UUID.randomUUID().toString().take(8)}",
    val title: String = "Nuevo Póster",
    val collectionId: String = "",
    val favorite: Boolean = false,
    val activeRevisionId: String = "",
    val revisions: List<PosterRevision> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val activeRevision: PosterRevision?
        get() = revisions.firstOrNull { it.id == activeRevisionId } ?: revisions.lastOrNull()

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("collectionId", collectionId)
        put("favorite", favorite)
        put("activeRevisionId", activeRevisionId)
        put("revisions", JSONArray(revisions.map { it.toJsonObject() }))
        put("createdAtMillis", createdAtMillis)
        put("updatedAtMillis", updatedAtMillis)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterProject? {
            if (obj == null) return null
            val revArr = obj.optJSONArray("revisions")
            val revs = if (revArr != null) {
                (0 until revArr.length()).mapNotNull { i ->
                    PosterRevision.fromJsonObject(revArr.optJSONObject(i))
                }
            } else emptyList()
            val activeId = obj.optString("activeRevisionId", revs.lastOrNull()?.id.orEmpty())
            return PosterProject(
                id = obj.optString("id", "poster_${UUID.randomUUID().toString().take(8)}"),
                title = obj.optString("title", "Sin título"),
                collectionId = obj.optString("collectionId", ""),
                favorite = obj.optBoolean("favorite", false),
                activeRevisionId = activeId,
                revisions = revs,
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }
    }
}

data class PosterCollection(
    val id: String = "pcol_${UUID.randomUUID().toString().take(8)}",
    val name: String = "",
    val description: String = "",
    val accentHex: String = "#0084E8",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("accentHex", accentHex)
        put("createdAtMillis", createdAtMillis)
        put("updatedAtMillis", updatedAtMillis)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?): PosterCollection? {
            if (obj == null) return null
            val name = obj.optString("name", "")
            if (name.isBlank()) return null
            return PosterCollection(
                id = obj.optString("id", "pcol_${UUID.randomUUID().toString().take(6)}"),
                name = name,
                description = obj.optString("description", ""),
                accentHex = obj.optString("accentHex", "#0084E8"),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }
    }
}

data class PosterTemplate(
    val id: String,
    val name: String,
    val categoryTag: String,
    val previewSummary: String,
    val brief: PosterBrief
)

object PosterTemplatesCatalog {
    val templates: List<PosterTemplate> = listOf(
        PosterTemplate(
            id = "tpl_cultural_metro",
            name = "Festival Metro Urbano",
            categoryTag = "Cultural · Frutiger Metro",
            previewSummary = "Arcos vectoriales dinámicos, siluetas urbanas y tipografía expresiva de concierto.",
            brief = PosterBrief(
                mainTitle = "PULSO METRO",
                subtitle = "Noche de Electrónica & Arte Vectorial",
                secondaryText = "MÚSICA EN VIVO · INSTALACIONES · DJ SETS",
                additionalInfo = "14 NOV · 21:00H · FORO CENTRAL",
                theme = "Festival musical nocturno urbano 2000s",
                compositionDescription = "Arcos diagonales en movimiento, silueta musical central, destellos vectoriales y bloque inferior para fecha y sede.",
                format = PosterAspectPreset.VERTICAL_2_3,
                creativeMode = PosterCreativeMode.CULTURAL,
                textStrategy = PosterTextStrategy.AI_INTEGRATED,
                qualityMode = PosterImageQualityMode.PRO_TEXT_FIDELITY,
                complexity = PosterComplexity.RICH,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.frutigerMetro.id, AestheticCatalog.frutigerMetro.name, 1f)
                )
            )
        ),
        PosterTemplate(
            id = "tpl_editorial_4colours",
            name = "Monografía Bauhaus 4C",
            categoryTag = "Editorial · 4 Colours",
            previewSummary = "Cuadrantes primarios con retícula estricta y gran titular editorial.",
            brief = PosterBrief(
                mainTitle = "FORMA Y RITMO",
                subtitle = "Cuatro colores primarios en tensión arquitectónica",
                secondaryText = "EXPOSICIÓN DE DISEÑO GRÁFICO CONTEMPORÁNEO",
                additionalInfo = "PABELLÓN NORTE · SALA 04 · ENTRADA LIBRE",
                theme = "Exhibición de arquitectura y diseño suizo",
                compositionDescription = "División geométrica limpia en cuadrantes cromáticos con gran esfera focal, líneas de retícula negra y tipografía de museo.",
                format = PosterAspectPreset.A3,
                creativeMode = PosterCreativeMode.EDITORIAL,
                textStrategy = PosterTextStrategy.HYBRID_OVERLAY,
                complexity = PosterComplexity.BALANCED,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.fourColours.id, AestheticCatalog.fourColours.name, 1f)
                )
            )
        ),
        PosterTemplate(
            id = "tpl_artistic_lomo",
            name = "Cine de Autor 35mm",
            categoryTag = "Artístico · Lomo",
            previewSummary = "Fugas de luz ámbar, grano analógico y encuadre cinematográfico nostálgico.",
            brief = PosterBrief(
                mainTitle = "HORA DORADA",
                subtitle = "Un retrato sobre la memoria y la luz analógica",
                secondaryText = "SELECCIÓN OFICIAL · CINE EXPERIMENTAL",
                additionalInfo = "PROYECCIÓN ESPECIAL · CARRETE 35MM",
                theme = "Cartel cinematográfico indie analógico",
                compositionDescription = "Retrato o paisaje urbano envuelto en fugas de luz naranja y magenta, grano 35mm y créditos minimalistas abajo.",
                format = PosterAspectPreset.VERTICAL_2_3,
                creativeMode = PosterCreativeMode.ARTISTIC,
                textStrategy = PosterTextStrategy.HYBRID_OVERLAY,
                complexity = PosterComplexity.BALANCED,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.lomo.id, AestheticCatalog.lomo.name, 1f)
                )
            )
        ),
        PosterTemplate(
            id = "tpl_commercial_aero",
            name = "Lanzamiento Eco-Tech",
            categoryTag = "Comercial · Frutiger Aero",
            previewSummary = "Vidrio translúcido, gotas luminosas, cielo azul cristalino y reflejo especular.",
            brief = PosterBrief(
                mainTitle = "ORBIT AIR",
                subtitle = "Claridad líquida para tu espacio digital",
                secondaryText = "NUEVA GENERACIÓN DE DISEÑO AMBIENTAL",
                additionalInfo = "DISPONIBLE AHORA · EDICIÓN CRISTAL",
                theme = "Campaña publicitaria tecnológica luminosa",
                compositionDescription = "Esfera de cristal flotante sobre cielo turquesa y pasto vívido con burbujas bokeh y reflejos glossy limpios.",
                format = PosterAspectPreset.VERTICAL_3_4,
                creativeMode = PosterCreativeMode.COMMERCIAL,
                textStrategy = PosterTextStrategy.AI_INTEGRATED,
                qualityMode = PosterImageQualityMode.PRO_TEXT_FIDELITY,
                complexity = PosterComplexity.BALANCED,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.frutigerAero.id, AestheticCatalog.frutigerAero.name, 1f)
                )
            )
        ),
        PosterTemplate(
            id = "tpl_experimental_fusion",
            name = "Fusión Glitter + Vaporwave",
            categoryTag = "Experimental · Fusión Dual",
            previewSummary = "Bustos escultóricos neón, destellos holográficos y retícula cromo retro-digital.",
            brief = PosterBrief(
                mainTitle = "HYPER DREAM 99",
                subtitle = "Edición Limitada Escultura & Destello Digital",
                secondaryText = "COLECCIÓN CAPSULA AUDIOVISUAL",
                additionalInfo = "SESIÓN 08 · SINTETIZADORES Y ARTE 3D",
                theme = "Póster experimental retro-futurista maximalista",
                compositionDescription = "Escultura clásica cromada rodeada de retícula perspectiva neón, destellos diamante y stickers luminosos.",
                format = PosterAspectPreset.SQUARE_1_1,
                creativeMode = PosterCreativeMode.EXPERIMENTAL,
                textStrategy = PosterTextStrategy.AI_INTEGRATED,
                qualityMode = PosterImageQualityMode.PRO_TEXT_FIDELITY,
                complexity = PosterComplexity.MAXIMALIST,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.vaporwave.id, AestheticCatalog.vaporwave.name, 0.6f),
                    AestheticBlendWeight(AestheticCatalog.glitterGraphics.id, AestheticCatalog.glitterGraphics.name, 0.4f)
                )
            )
        ),
        PosterTemplate(
            id = "tpl_minimal_kitsch",
            name = "Cafetería Atómica Minimal",
            categoryTag = "Minimal · American Kitsch",
            previewSummary = "Silueta atómica limpia en pastel turquesa y coral con gran aire tipográfico.",
            brief = PosterBrief(
                mainTitle = "STARLIGHT",
                subtitle = "Café de especialidad & vinilos",
                secondaryText = "ABIERTO HASTA MEDIANOCHE",
                additionalInfo = "AV. DEL SOL 42 · BARRA DE ESPRESSO",
                theme = "Cartel minimalista mid-century retro",
                compositionDescription = "Amplio fondo crema o menta pastel con estrella atómica estilizada en coral y cromo sutil, dejando aire limpio alrededor.",
                format = PosterAspectPreset.A4,
                creativeMode = PosterCreativeMode.MINIMAL,
                textStrategy = PosterTextStrategy.HYBRID_OVERLAY,
                complexity = PosterComplexity.LOW,
                aestheticBindings = listOf(
                    AestheticBlendWeight(AestheticCatalog.americanKitsch.id, AestheticCatalog.americanKitsch.name, 1f)
                )
            )
        )
    )
}
