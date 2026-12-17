package com.example.posters

import android.graphics.Bitmap
import com.example.atelier.AestheticPackage
import com.example.atelier.OrbitFontChoice
import com.example.core.ai.GeminiAiService
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.Schema
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PosterArtDirectionBundle(
    val artDirection: PosterArtDirection,
    val suggestedOverlayLayers: List<PosterOverlayLayer>,
    val suggestedFilter: PosterBackgroundFilter
)

data class PosterNaturalEditPlan(
    val requiresVisualRegeneration: Boolean,
    val keepReferenceBitmap: Boolean,
    val imageEditPrompt: String,
    val changeNote: String,
    val updatedArtDirection: PosterArtDirection,
    val overlayAdjustmentsNote: String,
    val fontChoiceOverride: OrbitFontChoice? = null,
    val primaryColorHexOverride: String? = null,
    val backgroundTintHex: String? = null,
    val backgroundTintStrength: Float? = null,
    val contrastMultiplier: Float? = null,
    val overlayDensityTarget: Float? = null,
    val switchToStrategy: PosterTextStrategy? = null
)

class PosterAiEngine(
    private val geminiAi: GeminiAiService,
    private val openRouter: com.example.core.network.OpenRouterClient? = null
) {
    suspend fun loadPosterModels(): List<com.example.core.network.AiModelDescriptor> =
        requireNotNull(openRouter).fetchLiveModels().filter {
            val output = it.modalityLabel.substringAfter("->", "")
            output.contains("text", ignoreCase = true) || output.contains("image", ignoreCase = true)
        }.sortedBy { it.name.lowercase() }

    private suspend fun selectedModel(brief: PosterBrief): com.example.core.network.AiModelDescriptor? {
        val id = brief.openRouterModelId.trim()
        if (id.isEmpty()) return null
        return requireNotNull(openRouter).fetchLiveModels().firstOrNull { it.id == id }
            ?: error("Modelo de OpenRouter no encontrado: $id")
    }

    private fun imageOutput(model: com.example.core.network.AiModelDescriptor): Boolean =
        model.modalityLabel.substringAfter("->", "").contains("image", ignoreCase = true)

    suspend fun resolveGenerationBrief(brief: PosterBrief): PosterBrief {
        val model = selectedModel(brief) ?: return brief
        return if (!imageOutput(model) && brief.textStrategy != PosterTextStrategy.ART_ONLY)
            brief.copy(textStrategy = PosterTextStrategy.HYBRID_OVERLAY) else brief
    }

    private suspend fun structured(brief: PosterBrief, prompt: String, schema: Schema, maxTokens: Int): String {
        val model = selectedModel(brief)
        if (model == null || imageOutput(model)) return geminiAi.generateStructuredJson(prompt, schema, maxTokens = maxTokens)
        val result = requireNotNull(openRouter).chatCompletionWithOptionalTavilyTool(
            model = model, history = emptyList(), userPrompt = prompt + "\nReturn only a valid JSON object with the requested fields.",
            attachedBitmaps = emptyList(), temperature = 0.5, maxTokens = maxTokens,
            allowAutonomousTavilyTool = false, canAffordSearchTokens = { false }, onToolStatus = {}
        ).content
        val start = result.indexOf('{')
        val end = result.lastIndexOf('}')
        require(start >= 0 && end > start) { "El modelo no devolvió JSON válido." }
        return JSONObject(result.substring(start, end + 1)).toString()
    }


    suspend fun parseFreeformIdeaToBrief(
        freeformText: String,
        currentBrief: PosterBrief,
        availableAesthetics: List<AestheticPackage>
    ): PosterBrief {
        val fusion = PosterAestheticFusionEngine.resolve(currentBrief.aestheticBindings, availableAesthetics)
        val schema = Schema.obj(
            properties = mapOf(
                "mainTitle" to Schema.string("Título principal corto y potente (2-6 palabras)"),
                "subtitle" to Schema.string("Subtítulo descriptivo o bajada"),
                "secondaryText" to Schema.string("Texto secundario o detalle editorial"),
                "additionalInfo" to Schema.string("Fechas, sede, créditos o llamada a la acción si aplica, o vacío"),
                "theme" to Schema.string("Temática central del póster"),
                "compositionDescription" to Schema.string("Descripción concreta de composición visual, plano y elementos"),
                "creativeMode" to Schema.enumeration(
                    PosterCreativeMode.entries.map { it.name },
                    "Modo creativo más adecuado"
                ),
                "complexity" to Schema.enumeration(
                    PosterComplexity.entries.map { it.name },
                    "Complejidad visual adecuada"
                )
            )
        )

        val prompt = buildString {
            appendLine("Eres Director de Arte de ORBIT Atelier: Posters.")
            appendLine("Convierte la idea libre del usuario en un brief profesional de cartel/póster en español.")
            appendLine("Idea libre del usuario: \"${freeformText.trim()}\"")
            appendLine("Estética(s) seleccionadas en Atelier: ${fusion.fusionSummary}")
            appendLine("Filosofía estética base: ${fusion.primaryPackage.visualPhilosophy}")
            appendLine("Responde únicamente JSON válido siguiendo el esquema.")
        }

        val rawJson = structured(currentBrief, prompt + "\nJSON keys: mainTitle, subtitle, secondaryText, additionalInfo, theme, compositionDescription, creativeMode, complexity.", schema, 2048)
        val json = JSONObject(rawJson)
        return currentBrief.copy(
            freeformIdea = freeformText,
            mainTitle = json.optString("mainTitle", currentBrief.mainTitle).ifBlank { currentBrief.mainTitle },
            subtitle = json.optString("subtitle", currentBrief.subtitle),
            secondaryText = json.optString("secondaryText", currentBrief.secondaryText),
            additionalInfo = json.optString("additionalInfo", currentBrief.additionalInfo),
            theme = json.optString("theme", currentBrief.theme),
            compositionDescription = json.optString("compositionDescription", currentBrief.compositionDescription),
            creativeMode = PosterCreativeMode.fromString(json.optString("creativeMode")),
            complexity = PosterComplexity.fromString(json.optString("complexity"))
        )
    }

    suspend fun buildArtDirectionAndLayout(
        brief: PosterBrief,
        availableAesthetics: List<AestheticPackage>
    ): PosterArtDirectionBundle {
        val fusion = PosterAestheticFusionEngine.resolve(brief.aestheticBindings, availableAesthetics)
        val effectivePalette = brief.customPaletteHex.takeIf { it.isNotEmpty() } ?: fusion.blendedPaletteHex

        val overlaySchema = Schema.obj(
            properties = mapOf(
                "role" to Schema.enumeration(
                    listOf("MAIN_TITLE", "SUBTITLE", "SECONDARY", "METADATA", "BADGE"),
                    "Rol tipográfico en la jerarquía"
                ),
                "text" to Schema.string("Texto exacto de esta capa"),
                "xFraction" to Schema.double("Posición X normalizada 0.04 a 0.65"),
                "yFraction" to Schema.double("Posición Y normalizada 0.05 a 0.88"),
                "widthFraction" to Schema.double("Ancho máximo normalizado 0.35 a 0.90"),
                "fontChoice" to Schema.enumeration(
                    OrbitFontChoice.entries.map { it.name },
                    "Familia tipográfica del catálogo ORBIT"
                ),
                "fontSizeSpBase" to Schema.double("Tamaño relativo entre 11 y 68"),
                "uppercase" to Schema.boolean("Si va en mayúsculas"),
                "colorHex" to Schema.string("Color hex con alto contraste frente al fondo, ej. #FFFFFF"),
                "pillBackgroundHex" to Schema.string("Color hex para etiqueta o vacío si no lleva fondo"),
                "alignment" to Schema.enumeration(
                    PosterTextAlignment.entries.map { it.name },
                    "Alineación horizontal"
                )
            )
        )

        val schema = Schema.obj(
            properties = mapOf(
                "conceptSummary" to Schema.string("Resumen curatorial de la dirección de arte en español"),
                "compositionPlan" to Schema.string("Plan de retícula, focalización, equilibrio y respiración"),
                "visualHierarchyNotes" to Schema.string("Orden de lectura visual de 1er, 2do y 3er nivel"),
                "typographyDirection" to Schema.string("Criterio tipográfico: peso, contraste, ritmo y kerning"),
                "colorStrategy" to Schema.string("Uso real de color dominante, acentos y contraste"),
                "legibilityNotes" to Schema.string("Revisión de coherencia y legibilidad sobre el fondo"),
                "imageGenerationPrompt" to Schema.string(
                    "Detailed English prompt for a high-craft graphic design poster image model. Must describe geometry, lighting, texture, materials, palette hex moods, framing, and composition specifically—never just the aesthetic name."
                ),
                "negativeGuidance" to Schema.string("Visual flaws or clutter to avoid in English"),
                "suggestedPaletteHex" to Schema.array(Schema.string("5 a 6 hex colors"), "Paleta cromática coherente"),
                "overlayLayers" to Schema.array(overlaySchema, "Capas tipográficas ordenadas para el lienzo híbrido")
            )
        )

        val prompt = buildString {
            appendLine("Eres el Director de Arte Jefe de ORBIT Atelier · Posters Studio.")
            appendLine("Tu misión es diseñar dirección de arte profesional de cartel/póster (NO un prompt genérico).")
            appendLine()
            appendLine(fusion.dnaDirectivePromptBlock)
            appendLine()
            appendLine("=== BRIEF DEL PROYECTO ===")
            appendLine("- Modo creativo: ${brief.creativeMode.label} (${brief.creativeMode.aiGuidance})")
            appendLine("- Estrategia de texto elegida: ${brief.textStrategy.label}")
            appendLine("- Formato y proporción: ${brief.format.label} (${brief.format.shortBadge})")
            appendLine("- Complejidad visual: ${brief.complexity.label} (${brief.complexity.aiDirective})")
            appendLine("- Título principal: \"${brief.mainTitle.ifBlank { "ORBIT ATELIER" }}\"")
            if (brief.subtitle.isNotBlank()) appendLine("- Subtítulo: \"${brief.subtitle}\"")
            if (brief.secondaryText.isNotBlank()) appendLine("- Texto secundario: \"${brief.secondaryText}\"")
            if (brief.additionalInfo.isNotBlank()) appendLine("- Info adicional (fecha/sede/CTA): \"${brief.additionalInfo}\"")
            if (brief.theme.isNotBlank()) appendLine("- Temática: ${brief.theme}")
            if (brief.compositionDescription.isNotBlank()) appendLine("- Composición deseada: ${brief.compositionDescription}")
            if (brief.freeformIdea.isNotBlank()) appendLine("- Nota libre del usuario: ${brief.freeformIdea}")
            appendLine("- Paleta sugerida base: ${effectivePalette.joinToString(", ")}")
            appendLine()
            appendLine("=== REGLAS CRÍTICAS PARA EL PROMPT VISUAL (`imageGenerationPrompt`) ===")
            when (brief.textStrategy) {
                PosterTextStrategy.AI_INTEGRATED -> {
                    appendLine("Estrategia AI_INTEGRATED: el modelo visual DEBE renderizar un póster gráfico completo con tipografía artística integrada, legible y fiel al texto exacto: título \"${brief.mainTitle.ifBlank { "ORBIT" }}\", subtítulo \"${brief.subtitle}\", info \"${brief.additionalInfo}\".")
                    appendLine("Describe estilo tipográfico exacto, jerarquía y ubicación espacial dentro del cartel, traduciendo cada rasgo físico del ADN estético de Atelier.")
                }
                PosterTextStrategy.HYBRID_OVERLAY -> {
                    appendLine("Estrategia HYBRID_OVERLAY: pide al modelo visual generar EXCLUSIVAMENTE la lámina gráfica / obra de arte de fondo SIN NINGÚN TEXTO, LETRAS, NÚMEROS NI MARCAS DE AGUA.")
                    appendLine("Reserva zonas visuales respirables (alto contraste limpio) en la composición donde ORBIT superpondrá las capas tipográficas vectoriales nítidas.")
                }
                PosterTextStrategy.ART_ONLY -> {
                    appendLine("Estrategia ART_ONLY: genera una obra visual de cartel puramente gráfica sin texto ni palabras.")
                }
            }
            appendLine("Genera también `overlayLayers` con posiciones (xFraction, yFraction, widthFraction), fuentes de OrbitFontChoice y colores hex con excelente legibilidad para los textos no vacíos del brief.")
        }

        val rawJson = structured(brief, prompt + "\nJSON keys: conceptSummary, compositionPlan, visualHierarchyNotes, typographyDirection, colorStrategy, legibilityNotes, imageGenerationPrompt, negativeGuidance, suggestedPaletteHex (array), overlayLayers (array of objects with role, text, xFraction, yFraction, widthFraction, fontChoice, fontSizeSpBase, uppercase, colorHex, pillBackgroundHex, alignment).", schema, 4096)
        val json = JSONObject(rawJson)

        val paletteArr = json.optJSONArray("suggestedPaletteHex")
        val suggestedPalette = if (paletteArr != null && paletteArr.length() > 0) {
            (0 until paletteArr.length()).mapNotNull { i ->
                paletteArr.optString(i, "").takeIf { it.startsWith("#") }
            }.ifEmpty { effectivePalette }
        } else effectivePalette

        val artDirection = PosterArtDirection(
            conceptSummary = json.optString("conceptSummary", "Dirección curatorial basada en ${fusion.fusionSummary}"),
            compositionPlan = json.optString("compositionPlan", "Composición equilibrada en formato ${brief.format.shortBadge}"),
            visualHierarchyNotes = json.optString("visualHierarchyNotes", "Título dominante, subtítulo medio y bloque informativo inferior."),
            typographyDirection = json.optString("typographyDirection", "Tipografía ${fusion.primaryPackage.typography.displayFont.label} con contraste marcado."),
            colorStrategy = json.optString("colorStrategy", "Paleta ${suggestedPalette.joinToString(" · ")}"),
            legibilityNotes = json.optString("legibilityNotes", "Contraste validado sobre zona tipográfica."),
            imageGenerationPrompt = json.optString("imageGenerationPrompt", buildFallbackVisualPrompt(brief, fusion)),
            negativeGuidance = json.optString("negativeGuidance", "blurry text, watermarks, low contrast clutter"),
            suggestedPaletteHex = suggestedPalette
        )

        val parsedLayers = parseOverlayLayersFromArray(
            arr = json.optJSONArray("overlayLayers"),
            brief = brief,
            defaultFont = fusion.primaryPackage.typography.displayFont,
            secondaryFont = fusion.primaryPackage.typography.bodyFont,
            palette = suggestedPalette,
            isDarkBase = fusion.primaryPackage.colors.isDark
        )

        val defaultFilter = PosterBackgroundFilter(
            vignetteStrength = if (brief.creativeMode == PosterCreativeMode.CULTURAL || brief.creativeMode == PosterCreativeMode.ARTISTIC) 0.16f else 0.08f,
            grainStrength = if (fusion.primaryPackage.layout.surfaceTexture.name.contains("GRAIN")) 0.14f else 0.04f,
            overlayDensity = brief.complexity.defaultDensity
        )

        return PosterArtDirectionBundle(
            artDirection = artDirection,
            suggestedOverlayLayers = parsedLayers,
            suggestedFilter = defaultFilter
        )
    }

    suspend fun renderPosterVisual(
        brief: PosterBrief,
        artDirection: PosterArtDirection,
        referenceBitmap: Bitmap? = null,
        editDeltaPrompt: String? = null,
        variationSeedHint: String? = null
    ): Bitmap {
        val ratio = brief.format.toNearestAiAspectRatio(brief.customWidthRatio, brief.customHeightRatio)
        val usePro = brief.qualityMode == PosterImageQualityMode.PRO_TEXT_FIDELITY
        val finalPrompt = buildString {
            if (!editDeltaPrompt.isNullOrBlank() && referenceBitmap != null) {
                appendLine("Edit the provided graphic design poster while preserving core identity and visual craft.")
                appendLine("Requested visual modification: $editDeltaPrompt")
                appendLine("Style & color direction: ${artDirection.colorStrategy}")
            } else {
                appendLine(artDirection.imageGenerationPrompt)
                if (!variationSeedHint.isNullOrBlank()) {
                    appendLine("Creative variation direction: $variationSeedHint")
                }
            }
            when (brief.textStrategy) {
                PosterTextStrategy.AI_INTEGRATED -> {
                    appendLine("Typography requirement: Render clean, accurately spelled poster lettering for:")
                    if (brief.mainTitle.isNotBlank()) appendLine("- Primary headline: \"${brief.mainTitle}\"")
                    if (brief.subtitle.isNotBlank()) appendLine("- Subtitle: \"${brief.subtitle}\"")
                    if (brief.additionalInfo.isNotBlank()) appendLine("- Info footer: \"${brief.additionalInfo}\"")
                }
                PosterTextStrategy.HYBRID_OVERLAY, PosterTextStrategy.ART_ONLY -> {
                    appendLine("CRITICAL: Do NOT render any text, letters, numbers, typography, logos, or watermarks inside the image. Pure clean graphic poster artwork only.")
                }
            }
            if (artDirection.negativeGuidance.isNotBlank()) {
                appendLine("Avoid: ${artDirection.negativeGuidance}")
            }
        }

        val selected = selectedModel(brief)
        if (selected != null) {
            if (imageOutput(selected)) return requireNotNull(openRouter).generatePosterImage(selected.id, finalPrompt, referenceBitmap)
            val result = requireNotNull(openRouter).chatCompletionWithOptionalTavilyTool(
                model = selected, history = emptyList(),
                userPrompt = finalPrompt + "\nDesign the background as JSON only: {background: hex color, shapes: [{type: rect or oval, x: 0..1, y: 0..1, w: 0..1, h: 0..1, color: hex color}]}. Use creative geometry and leave room for editable text. No text in shapes.",
                attachedBitmaps = emptyList(), temperature = 0.7, maxTokens = 4096,
                allowAutonomousTavilyTool = false, canAffordSearchTokens = { false }, onToolStatus = {}
            ).content
            val json = JSONObject(result.substring(result.indexOf('{'), result.lastIndexOf('}') + 1))
            val (w, h) = brief.format.resolveExportDimensions(brief.customWidthRatio, brief.customHeightRatio)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            fun color(value: String, fallback: Int): Int = runCatching { android.graphics.Color.parseColor(value) }.getOrDefault(fallback)
            canvas.drawColor(color(json.optString("background"), android.graphics.Color.BLACK))
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val shapes = json.optJSONArray("shapes") ?: JSONArray()
            for (i in 0 until minOf(shapes.length(), 150)) {
                val shape = shapes.optJSONObject(i) ?: continue
                fun fraction(key: String): Float = shape.optDouble(key, 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                val x = fraction("x") * w
                val y = fraction("y") * h
                val rect = android.graphics.RectF(x, y, x + fraction("w") * w, y + fraction("h") * h)
                paint.color = color(shape.optString("color"), android.graphics.Color.WHITE)
                if (shape.optString("type") == "oval") canvas.drawOval(rect, paint) else canvas.drawRect(rect, paint)
            }
            return bitmap
        }
        return geminiAi.generatePosterImage(
            prompt = finalPrompt,
            aspectRatio = ratio,
            imageSize = ImageSize.SIZE_1K,
            useProModel = usePro,
            referenceBitmap = referenceBitmap
        )
    }

    suspend fun planNaturalLanguageRevision(
        revision: PosterRevision,
        instruction: String,
        availableAesthetics: List<AestheticPackage>
    ): PosterNaturalEditPlan {
        val fusion = PosterAestheticFusionEngine.resolve(revision.brief.aestheticBindings, availableAesthetics)
        val schema = Schema.obj(
            properties = mapOf(
                "requiresVisualRegeneration" to Schema.boolean("true si cambia fondo, composición ilustrada, sujeto, estilo visual o pide variación; false si solo cambia tipografía, filtros, tinte o jerarquía de texto"),
                "keepReferenceBitmap" to Schema.boolean("true para editar sobre la imagen actual con image-to-image; false solo para regenerar desde cero"),
                "imageEditPrompt" to Schema.string("Detailed English edit instruction for the image generator if requiresVisualRegeneration is true"),
                "changeNote" to Schema.string("Resumen corto en español de la revisión (máx 8 palabras)"),
                "updatedConceptSummary" to Schema.string("Resumen actualizado de dirección de arte"),
                "updatedColorStrategy" to Schema.string("Estrategia de color actualizada"),
                "fontChoiceOverride" to Schema.string("Nombre exacto de OrbitFontChoice si cambia tipografía, o vacío"),
                "primaryColorHexOverride" to Schema.string("Color hex para texto principal si cambia, o vacío"),
                "backgroundTintHex" to Schema.string("Hex de tinte atmosférico si ajusta paleta, o vacío"),
                "backgroundTintStrength" to Schema.double("Intensidad de tinte 0.0 a 0.65, o -1 si no aplica"),
                "contrastMultiplier" to Schema.double("Contraste 0.7 a 1.45, o -1 si no aplica"),
                "overlayDensityTarget" to Schema.double("Densidad visual 0.0 a 1.0, o -1 si no aplica"),
                "switchToStrategy" to Schema.string("AI_INTEGRATED, HYBRID_OVERLAY, ART_ONLY, o vacío")
            )
        )

        val prompt = buildString {
            appendLine("Eres Director de Arte interactivo en ORBIT Posters.")
            appendLine("El usuario solicita una modificación en lenguaje natural sobre un póster existente:")
            appendLine("Solicitud: \"${instruction.trim()}\"")
            appendLine("Estado actual:")
            appendLine("- Título: \"${revision.brief.mainTitle}\"")
            appendLine("- Modo: ${revision.brief.creativeMode.label}")
            appendLine("- Estrategia texto: ${revision.brief.textStrategy.name}")
            appendLine("- Estéticas: ${fusion.fusionSummary}")
            appendLine("- Dirección actual: ${revision.artDirection.conceptSummary}")
            appendLine("Fuentes disponibles: ${OrbitFontChoice.entries.joinToString { it.name }}")
        }

        val rawJson = structured(revision.brief, prompt + "\nJSON keys: requiresVisualRegeneration, keepReferenceBitmap, imageEditPrompt, changeNote, updatedConceptSummary, updatedColorStrategy, fontChoiceOverride, primaryColorHexOverride, backgroundTintHex, backgroundTintStrength, contrastMultiplier, overlayDensityTarget, switchToStrategy.", schema, 2048)
        val json = JSONObject(rawJson)
        val tintStr = json.optDouble("backgroundTintStrength", -1.0).toFloat()
        val contrastVal = json.optDouble("contrastMultiplier", -1.0).toFloat()
        val densityVal = json.optDouble("overlayDensityTarget", -1.0).toFloat()
        val fontRaw = json.optString("fontChoiceOverride", "").trim()
        val strategyRaw = json.optString("switchToStrategy", "").trim()

        return PosterNaturalEditPlan(
            requiresVisualRegeneration = json.optBoolean("requiresVisualRegeneration", true),
            keepReferenceBitmap = json.optBoolean("keepReferenceBitmap", true),
            imageEditPrompt = json.optString("imageEditPrompt", instruction),
            changeNote = json.optString("changeNote", "Edición: ${instruction.take(36)}"),
            updatedArtDirection = revision.artDirection.copy(
                conceptSummary = json.optString("updatedConceptSummary", revision.artDirection.conceptSummary),
                colorStrategy = json.optString("updatedColorStrategy", revision.artDirection.colorStrategy)
            ),
            overlayAdjustmentsNote = instruction,
            fontChoiceOverride = fontRaw.takeIf { it.isNotBlank() }?.let { raw ->
                OrbitFontChoice.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            },
            primaryColorHexOverride = json.optString("primaryColorHexOverride", "").takeIf { it.startsWith("#") },
            backgroundTintHex = json.optString("backgroundTintHex", "").takeIf { it.startsWith("#") },
            backgroundTintStrength = tintStr.takeIf { it >= 0f }?.coerceIn(0f, 0.65f),
            contrastMultiplier = contrastVal.takeIf { it > 0f }?.coerceIn(0.7f, 1.45f),
            overlayDensityTarget = densityVal.takeIf { it >= 0f }?.coerceIn(0f, 1f),
            switchToStrategy = strategyRaw.takeIf { it.isNotBlank() }?.let { raw ->
                PosterTextStrategy.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
        )
    }

    private fun parseOverlayLayersFromArray(
        arr: JSONArray?,
        brief: PosterBrief,
        defaultFont: OrbitFontChoice,
        secondaryFont: OrbitFontChoice,
        palette: List<String>,
        isDarkBase: Boolean
    ): List<PosterOverlayLayer> {
        val textHex = if (isDarkBase) "#FFFFFF" else "#0E1624"
        val accentHex = palette.getOrElse(1) { "#0084E8" }
        val pillTextHex = "#FFFFFF"

        val parsed = if (arr != null) {
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = obj.optString("text", "").trim()
                if (text.isBlank()) return@mapNotNull null
                val role = PosterOverlayRole.fromString(obj.optString("role"))
                val colorHex = obj.optString("colorHex", textHex).takeIf { it.startsWith("#") } ?: textHex
                PosterOverlayLayer(
                    id = "layer_${UUID.randomUUID().toString().take(8)}",
                    role = role,
                    text = text,
                    visible = true,
                    xFraction = obj.optDouble("xFraction", 0.08).toFloat().coerceIn(0.03f, 0.7f),
                    yFraction = obj.optDouble("yFraction", 0.08 + i * 0.14).toFloat().coerceIn(0.04f, 0.9f),
                    widthFraction = obj.optDouble("widthFraction", 0.84).toFloat().coerceIn(0.28f, 0.92f),
                    fontChoice = OrbitFontChoice.fromString(obj.optString("fontChoice", defaultFont.name)),
                    fontSizeSpBase = obj.optDouble("fontSizeSpBase", when (role) {
                        PosterOverlayRole.MAIN_TITLE -> 44.0
                        PosterOverlayRole.SUBTITLE -> 20.0
                        PosterOverlayRole.SECONDARY -> 14.0
                        PosterOverlayRole.METADATA -> 13.0
                        PosterOverlayRole.BADGE -> 12.0
                        else -> 16.0
                    }).toFloat().coerceIn(10f, 84f),
                    bold = role == PosterOverlayRole.MAIN_TITLE || role == PosterOverlayRole.BADGE,
                    uppercase = obj.optBoolean("uppercase", role == PosterOverlayRole.BADGE || role == PosterOverlayRole.METADATA),
                    letterSpacingSp = if (role == PosterOverlayRole.METADATA || role == PosterOverlayRole.BADGE) 1.6f else 0f,
                    colorHex = colorHex,
                    pillBackgroundHex = obj.optString("pillBackgroundHex", "").takeIf { it.startsWith("#") }.orEmpty(),
                    alignment = PosterTextAlignment.fromString(obj.optString("alignment")),
                    shadowStrength = if (isDarkBase) 0.55f else 0.18f
                )
            }
        } else emptyList()

        if (parsed.isNotEmpty()) return parsed

        return buildDefaultOverlayLayers(brief, defaultFont, secondaryFont, textHex, accentHex, pillTextHex)
    }

    fun buildDefaultOverlayLayers(
        brief: PosterBrief,
        displayFont: OrbitFontChoice,
        bodyFont: OrbitFontChoice,
        textHex: String = "#FFFFFF",
        accentHex: String = "#0084E8",
        pillTextHex: String = "#FFFFFF"
    ): List<PosterOverlayLayer> = buildList {
        val isMinimalOrEditorial = brief.creativeMode == PosterCreativeMode.MINIMAL ||
            brief.creativeMode == PosterCreativeMode.EDITORIAL
        val align = if (brief.creativeMode == PosterCreativeMode.CULTURAL) PosterTextAlignment.CENTER else PosterTextAlignment.START

        if (brief.secondaryText.isNotBlank()) {
            add(
                PosterOverlayLayer(
                    role = PosterOverlayRole.BADGE,
                    text = brief.secondaryText,
                    xFraction = 0.08f,
                    yFraction = 0.06f,
                    widthFraction = 0.84f,
                    fontChoice = bodyFont,
                    fontSizeSpBase = 12f,
                    bold = true,
                    uppercase = true,
                    letterSpacingSp = 1.6f,
                    colorHex = pillTextHex,
                    pillBackgroundHex = accentHex,
                    alignment = align
                )
            )
        }
        add(
            PosterOverlayLayer(
                role = PosterOverlayRole.MAIN_TITLE,
                text = brief.mainTitle.ifBlank { "ORBIT POSTER" },
                xFraction = 0.08f,
                yFraction = if (isMinimalOrEditorial) 0.13f else 0.56f,
                widthFraction = 0.84f,
                fontChoice = displayFont,
                fontSizeSpBase = if (brief.creativeMode == PosterCreativeMode.MINIMAL) 48f else 42f,
                bold = true,
                uppercase = brief.creativeMode != PosterCreativeMode.ARTISTIC,
                letterSpacingSp = if (brief.creativeMode == PosterCreativeMode.EDITORIAL) -0.8f else 0f,
                colorHex = textHex,
                alignment = align
            )
        )
        if (brief.subtitle.isNotBlank()) {
            add(
                PosterOverlayLayer(
                    role = PosterOverlayRole.SUBTITLE,
                    text = brief.subtitle,
                    xFraction = 0.08f,
                    yFraction = if (isMinimalOrEditorial) 0.27f else 0.72f,
                    widthFraction = 0.84f,
                    fontChoice = bodyFont,
                    fontSizeSpBase = 19f,
                    bold = false,
                    uppercase = false,
                    colorHex = textHex,
                    alignment = align
                )
            )
        }
        if (brief.additionalInfo.isNotBlank()) {
            add(
                PosterOverlayLayer(
                    role = PosterOverlayRole.METADATA,
                    text = brief.additionalInfo,
                    xFraction = 0.08f,
                    yFraction = 0.87f,
                    widthFraction = 0.84f,
                    fontChoice = OrbitFontChoice.JETBRAINS_MONO,
                    fontSizeSpBase = 13f,
                    bold = true,
                    uppercase = true,
                    letterSpacingSp = 1.4f,
                    colorHex = pillTextHex,
                    pillBackgroundHex = "#0B1018",
                    alignment = align
                )
            )
        }
    }

    private fun buildFallbackVisualPrompt(
        brief: PosterBrief,
        fusion: ResolvedAestheticFusion
    ): String {
        val pkg = fusion.primaryPackage
        return "High-craft ${brief.creativeMode.label.lowercase()} graphic design poster artwork. " +
            "Visual philosophy: ${pkg.visualPhilosophy}. Materials: ${pkg.materials.joinToString(", ")}. " +
            "Palette: ${fusion.blendedPaletteHex.joinToString(", ")}. " +
            "Theme: ${brief.theme.ifBlank { brief.mainTitle }}. ${brief.compositionDescription}"
    }
}
