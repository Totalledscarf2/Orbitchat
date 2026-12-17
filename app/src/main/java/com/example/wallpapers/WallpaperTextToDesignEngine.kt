package com.example.wallpapers

import com.example.core.ai.GeminiAiService
import com.google.firebase.ai.type.Schema
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure Text-to-Design Generative Wallpaper Engine.
 * Strictly uses structured text LLM output (NO image generation models) to compose
 * editable layered vector/shader design schemas rendered deterministically by ORBIT.
 */
class WallpaperTextToDesignEngine(
    private val geminiAi: GeminiAiService,
    private val openRouter: com.example.core.network.OpenRouterClient? = null
) {

    private val elementSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(),
            "type" to Schema.enumeration(WallpaperElementType.entries.map { it.name }),
            "x" to Schema.double(),
            "y" to Schema.double(),
            "width" to Schema.double(),
            "height" to Schema.double(),
            "rotationDeg" to Schema.double(),
            "cornerRadius" to Schema.double(),
            "fillHex" to Schema.string(),
            "fillEndHex" to Schema.string(),
            "useGradientFill" to Schema.boolean(),
            "strokeHex" to Schema.string(),
            "strokeWidthFraction" to Schema.double(),
            "alpha" to Schema.double(),
            "glowRadiusFraction" to Schema.double(),
            "pointsCount" to Schema.integer(),
            "curveTension" to Schema.double(),
            "labelText" to Schema.string()
        )
    )

    private val wallpaperSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "designNotes" to Schema.string(),
            "symmetry" to Schema.enumeration(WallpaperSymmetryMode.entries.map { it.name }),
            "gradientType" to Schema.enumeration(WallpaperGradientType.entries.map { it.name }),
            "colorsHex" to Schema.array(Schema.string()),
            "angleDeg" to Schema.double(),
            "gradientIntensity" to Schema.double(),
            "lightingHex" to Schema.string(),
            "lightingX" to Schema.double(),
            "lightingY" to Schema.double(),
            "lightingIntensity" to Schema.double(),
            "texture" to Schema.enumeration(WallpaperTextureType.entries.map { it.name }),
            "textureIntensity" to Schema.double(),
            "shaderEffect" to Schema.enumeration(WallpaperShaderEffect.entries.map { it.name }),
            "shaderIntensity" to Schema.double(),
            "elements" to Schema.array(elementSchema)
        )
    )

    private val artDirectorSystemPrompt = """
        Eres el Director Artístico y Motor Text-to-Design de ORBIT Wallpapers.
        Tu función NO es generar imágenes rasterizadas ni JavaScript arbitrario: traduces descripciones visuales
        y reglas estéticas de Atelier en un grafo de escena vectorial JSON estructurado y editable por capas.
        Reglas de coordenadas normalizadas:
        - x e y van de 0.0 a 1.0 (0.5, 0.5 es el centro del lienzo).
        - width y height son fracciones del tamaño del lienzo (ej. 0.08 para micro-acentos, 0.45 para formas medias, 1.1 para ondas/arcos panorámicos).
        - Todos los colores deben ser cadenas HEX válidas "#RRGGBB".
        - Ordena "elements" desde las capas traseras (primero en la lista) hasta los detalles frontales (últimos).
        - Genera composiciones visualmente ricas, equilibradas, modernas y fieles a las reglas del estilo Atelier indicado.
    """.trimIndent()

    private suspend fun generateJson(prompt: String, modelId: String): String {
        if (modelId.isBlank()) return geminiAi.generateStructuredJson(prompt = prompt, schema = wallpaperSchema, systemPrompt = artDirectorSystemPrompt, maxTokens = 8192)
        val schemaHint = "JSON fields: title, designNotes, symmetry, gradientType, colorsHex (array), angleDeg, gradientIntensity, lightingHex, lightingX, lightingY, lightingIntensity, texture, textureIntensity, shaderEffect, shaderIntensity, elements (array with name, type, x, y, width, height, rotationDeg, cornerRadius, fillHex, fillEndHex, useGradientFill, strokeHex, strokeWidthFraction, alpha, glowRadiusFraction, pointsCount, curveTension, labelText)."
        val allowed = "Element types: ${WallpaperElementType.entries.joinToString { it.name }}. Gradients: ${WallpaperGradientType.entries.joinToString { it.name }}."
        return requireNotNull(openRouter).generateDesignJson(modelId, prompt + "\n" + schemaHint + "\n" + allowed, artDirectorSystemPrompt)
    }

    suspend fun generateDesign(
        userDescription: String,
        style: AtelierStyleProfile,
        compositionStyle: CompositionStylePreset,
        aspectPreset: WallpaperAspectPreset,
        customPaletteHexes: List<String> = emptyList(),
        modelId: String = ""
    ): WallpaperDesignSchema {
        val activePalette = if (customPaletteHexes.size >= 2) customPaletteHexes else style.paletteHexes
        val targetCount = when (compositionStyle) {
            CompositionStylePreset.MINIMALIST -> "entre 5 y 8 elementos"
            CompositionStylePreset.MAXIMALIST -> "entre 14 y 22 elementos"
            else -> "entre 8 y 14 elementos"
        }
        val prompt = buildString {
            appendLine("Crea un fondo de pantalla generativo nuevo para ORBIT Wallpapers.")
            appendLine("Descripción del usuario: \"${userDescription.trim().ifBlank { "Composición artística emblemática en estética ${style.aestheticName}" }}\"")
            appendLine("Relación de aspecto: ${aspectPreset.label} (${aspectPreset.exportWidth}x${aspectPreset.exportHeight}).")
            appendLine("Enfoque compositivo (${compositionStyle.label}): ${compositionStyle.aiDirective}")
            appendLine("Cantidad recomendada: $targetCount.")
            appendLine()
            appendLine("=== PERFIL VISUAL DE ATELIER: ${style.aestheticName} ===")
            appendLine("- Paleta base sugerida: ${activePalette.joinToString(", ")}")
            appendLine("- Formas características prioritarias: ${style.characteristicShapes.joinToString(", ") { it.name }}")
            appendLine("- Acabado y material: ${style.materialFinish}")
            appendLine("- Iluminación: ${style.lightingType}")
            appendLine("- Textura recomendada: ${style.texturePreference.name}")
            appendLine("- Reglas compositivas: ${style.compositionRules}")
            appendLine("- Motivos recurrentes: ${style.recurringMotifs.joinToString(", ")}")
            appendLine("- Reglas de combinación: ${style.combinationRules}")
            appendLine()
            appendLine("Nota: usa strokeWidthFraction entre 0.0 y 0.015; glowRadiusFraction entre 0.0 y 0.12; alpha entre 0.18 y 0.96.")
        }

        val rawJson = generateJson(prompt, modelId)
        return parseAiResponseToSchema(
            rawJson = rawJson,
            id = "wp_${System.currentTimeMillis()}",
            promptText = userDescription,
            style = style,
            compositionStyle = compositionStyle,
            aspectPreset = aspectPreset
        )
    }

    suspend fun modifyDesign(
        current: WallpaperDesignSchema,
        style: AtelierStyleProfile,
        instruction: String,
        modelId: String = ""
    ): WallpaperDesignSchema {
        val compactCurrent = current.toJsonObject().apply {
            remove("schemaVersion")
            remove("id")
        }.toString()

        val prompt = buildString {
            appendLine("El usuario quiere MODIFICAR conversacionalmente un diseño de fondo existente.")
            appendLine("Instrucción de modificación: \"$instruction\"")
            appendLine("Estética base de referencia: ${style.aestheticName} (${style.compositionRules}).")
            appendLine("Estado JSON actual de la composición:")
            appendLine(compactCurrent)
            appendLine()
            appendLine("Instrucciones estrictas:")
            appendLine("1. Conserva la coherencia y los elementos del diseño actual que NO contradigan la petición del usuario.")
            appendLine("2. Si pide eliminar cierto tipo de forma (ej. 'elimina los círculos'), remueve esos elementos.")
            appendLine("3. Si pide cambiar paleta o colores (ej. 'usa tonos verdes y naranjas'), actualiza tanto el fondo como los elementos.")
            appendLine("4. Si pide más o menos elementos, agrega o simplifica capas manteniendo orden trasero -> frontal.")
        }

        val rawJson = generateJson(prompt, modelId)
        return parseAiResponseToSchema(
            rawJson = rawJson,
            id = current.id,
            promptText = "${current.prompt} · Edit: $instruction".take(550),
            style = style,
            compositionStyle = current.compositionStyle,
            aspectPreset = current.aspectPreset,
            densityScale = current.densityScale
        )
    }

    suspend fun generateVariation(
        current: WallpaperDesignSchema,
        style: AtelierStyleProfile,
        modelId: String = ""
    ): WallpaperDesignSchema {
        return modifyDesign(
            current = current,
            style = style,
            instruction = "Genera una variación creativa fresca de esta composición: cambia ángulos, posiciones, proporciones y distribución manteniendo el mismo espíritu visual, tema y estética ${style.aestheticName}.",
            modelId = modelId
        ).copy(id = "wp_var_${System.currentTimeMillis()}")
    }

    private fun parseAiResponseToSchema(
        rawJson: String,
        id: String,
        promptText: String,
        style: AtelierStyleProfile,
        compositionStyle: CompositionStylePreset,
        aspectPreset: WallpaperAspectPreset,
        densityScale: Float = 1.0f
    ): WallpaperDesignSchema {
        val o = JSONObject(rawJson)
        val colorsArr = o.optJSONArray("colorsHex")
        val parsedBgColors = if (colorsArr != null) {
            (0 until colorsArr.length()).mapNotNull { i ->
                WallpaperElement.sanitizeHex(colorsArr.optString(i), "").takeIf { it.isNotBlank() }
            }.take(5)
        } else emptyList()
        val bgColors = if (parsedBgColors.size >= 2) parsedBgColors else style.paletteHexes.take(3)

        val elArr = o.optJSONArray("elements") ?: JSONArray()
        val elements = (0 until elArr.length()).mapNotNull { idx ->
            elArr.optJSONObject(idx)?.let { obj ->
                WallpaperElement.fromJson(obj, idx).copy(
                    id = "el_${idx}_${System.currentTimeMillis() % 10000}"
                )
            }
        }

        return WallpaperDesignSchema(
            id = id,
            title = o.optString("title", "${style.aestheticName} Generativo").take(64).ifBlank { "${style.aestheticName} Generativo" },
            prompt = promptText.take(550),
            aestheticId = style.aestheticId,
            aestheticName = style.aestheticName,
            compositionStyle = compositionStyle,
            designNotes = o.optString("designNotes", style.compositionRules).take(320),
            aspectPreset = aspectPreset,
            symmetry = WallpaperSymmetryMode.fromString(o.optString("symmetry")),
            densityScale = densityScale,
            background = WallpaperBackgroundSpec(
                gradientType = WallpaperGradientType.fromString(o.optString("gradientType")),
                colorsHex = bgColors,
                angleDeg = o.optDouble("angleDeg", 140.0).toFloat() % 360f,
                gradientIntensity = o.optDouble("gradientIntensity", 0.9).toFloat().coerceIn(0f, 1f),
                lightingHex = WallpaperElement.sanitizeHex(o.optString("lightingHex"), style.paletteHexes.getOrElse(2) { "#5CC8FF" }),
                lightingX = o.optDouble("lightingX", 0.65).toFloat().coerceIn(0f, 1f),
                lightingY = o.optDouble("lightingY", 0.3).toFloat().coerceIn(0f, 1f),
                lightingIntensity = o.optDouble("lightingIntensity", 0.45).toFloat().coerceIn(0f, 1f),
                texture = WallpaperTextureType.fromString(o.optString("texture")),
                textureIntensity = o.optDouble("textureIntensity", 0.3).toFloat().coerceIn(0f, 1f),
                shaderEffect = WallpaperShaderEffect.fromString(o.optString("shaderEffect")),
                shaderIntensity = o.optDouble("shaderIntensity", 0.42).toFloat().coerceIn(0f, 1f)
            ),
            elements = elements
        )
    }
}
