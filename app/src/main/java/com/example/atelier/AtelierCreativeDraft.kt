package com.example.atelier

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A creation workspace is independent of the active, saved and transformation packages. */
data class AtelierCreativeDraft(
    val packageDraft: AestheticPackage = newAtelierPackage(),
    val undo: List<AestheticPackage> = emptyList(),
    val redo: List<AestheticPackage> = emptyList(),
    val brief: String = "",
    val references: List<String> = emptyList(),
    val modelId: String = "",
    val webResearch: Boolean = false,
    val researchCredits: Int = 1,
    val conceptArt: Boolean = false
) {
    fun edit(next: AestheticPackage): AtelierCreativeDraft {
        val safe = next.copy(id = packageDraft.id, isBuiltIn = false)
        if (safe == packageDraft) return this
        return copy(packageDraft = safe, undo = (listOf(packageDraft) + undo).take(HISTORY_LIMIT), redo = emptyList())
    }

    fun undoEdit(): AtelierCreativeDraft = undo.firstOrNull()?.let {
        copy(packageDraft = it, undo = undo.drop(1), redo = (listOf(packageDraft) + redo).take(HISTORY_LIMIT))
    } ?: this

    fun redoEdit(): AtelierCreativeDraft = redo.firstOrNull()?.let {
        copy(packageDraft = it, redo = redo.drop(1), undo = (listOf(packageDraft) + undo).take(HISTORY_LIMIT))
    } ?: this

    fun encode(): String = JSONObject().apply {
        put("package", packageDraft.toJsonString())
        put("undo", JSONArray(undo.map { it.toJsonString() }))
        put("redo", JSONArray(redo.map { it.toJsonString() }))
        put("brief", brief)
        put("references", JSONArray(references))
        put("modelId", modelId)
        put("webResearch", webResearch)
        put("researchCredits", researchCredits)
        put("conceptArt", conceptArt)
    }.toString()

    companion object {
        const val HISTORY_LIMIT = 20
        const val REFERENCE_LIMIT = 6

        fun decode(raw: String): AtelierCreativeDraft? = runCatching {
            val json = JSONObject(raw)
            val pkg = requireNotNull(AestheticPackage.fromJsonString(json.getString("package")))
            require(pkg.id.startsWith("creative_"))
            fun history(key: String): List<AestheticPackage> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until minOf(arr.length(), HISTORY_LIMIT)).mapNotNull {
                    AestheticPackage.fromJsonString(arr.optString(it))?.takeIf { p -> p.id == pkg.id }
                }
            }
            val refs = json.optJSONArray("references") ?: JSONArray()
            AtelierCreativeDraft(
                packageDraft = pkg, undo = history("undo"), redo = history("redo"),
                brief = json.optString("brief").take(4000),
                references = (0 until minOf(refs.length(), REFERENCE_LIMIT)).map { refs.optString(it) }
                    .filter { it.startsWith("file:") }.distinct(),
                modelId = json.optString("modelId").take(200),
                webResearch = json.optBoolean("webResearch"),
                researchCredits = json.optInt("researchCredits", 1).takeIf { it in listOf(1, 3, 12) } ?: 1,
                conceptArt = json.optBoolean("conceptArt")
            )
        }.getOrNull()
    }
}

/** Neutral starting material, never a catalog aesthetic or a saved package. */
fun newAtelierPackage(): AestheticPackage = AestheticPackage(
    id = "creative_${UUID.randomUUID()}",
    name = "Nueva estética", subtitle = "", era = "Contemporánea",
    originSummary = "", culturalAssociations = "", visualPhilosophy = "",
    materials = emptyList(), principles = emptyList(), relatedAesthetics = emptyList(),
    variations = emptyList(), sourceAttribution = "Atelier Canvas",
    colors = AestheticColorTokens("#101216", "#1A1D24", "#252830", "#30343C", 1f,
        "#A7D8FF", "#101216", "#FFD7A8", "#BDB6EF", "#FFFFFF", "#C6CAD4", "#707681", "#A7D8FF", true),
    typography = AestheticTypographyTokens(), shapes = AestheticShapeTokens(),
    surfaceTreatment = SurfaceTreatment.FLAT_EDITORIAL,
    homeLayout = HomeLayoutStyle.EDITORIAL_MAGAZINE,
    navChrome = NavChromeStyle.DOCK_BAR,
    backgroundPattern = BackgroundPattern.EDITORIAL_PAPER_GRAIN,
    motionStyle = MotionStyle.FLUID_GLIDE,
    layout = AestheticLayoutTokens(patternIntensity = 0f),
    motion = AestheticMotionTokens(enableAmbientAnimation = false)
)

data class AtelierContrastCheck(val name: String, val ratio: Float, val minimum: Float) {
    val passes get() = ratio >= minimum
}

/** Checks opaque representative token pairs, not a certification of every rendered screen. */
fun atelierContrastAudit(pkg: AestheticPackage): List<AtelierContrastCheck> = with(pkg.colors) {
    listOf(
        AtelierContrastCheck("Texto / fondo", contrastRatio(textPrimary, background), 4.5f),
        AtelierContrastCheck("Texto / superficie", contrastRatio(textPrimary, surfaceOpaque), 4.5f),
        AtelierContrastCheck("Texto secundario / fondo", contrastRatio(textSecondary, background), 4.5f),
        AtelierContrastCheck("Texto secundario / superficie", contrastRatio(textSecondary, surfaceOpaque), 4.5f),
        AtelierContrastCheck("Botón / etiqueta", contrastRatio(onPrimary, primary), 4.5f)
    )
}
