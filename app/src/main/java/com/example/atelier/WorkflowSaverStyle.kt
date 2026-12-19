package com.example.atelier

import org.json.JSONObject

enum class WorkflowSaverMotif {
    BUBBLES, RIBBONS, SPARKLES, FILM, GRID, ORBITS, QUADRANTS, PAPER, STARBURSTS;

    companion object {
        fun read(raw: String): WorkflowSaverMotif? = entries.firstOrNull { it.name.equals(raw.trim(), true) }

        fun forPattern(pattern: BackgroundPattern): WorkflowSaverMotif = when (pattern) {
            BackgroundPattern.FRUTIGER_AERO_BUBBLES -> BUBBLES
            BackgroundPattern.METRO_VECTOR_SWOOSH -> RIBBONS
            BackgroundPattern.GLITTER_SPARKLES -> SPARKLES
            BackgroundPattern.LOMO_LIGHT_LEAKS -> FILM
            BackgroundPattern.FOUR_COLORS_QUADRANTS -> QUADRANTS
            BackgroundPattern.SYNTH_GRID_HORIZON, BackgroundPattern.DOT_MATRIX -> GRID
            BackgroundPattern.EDITORIAL_PAPER_GRAIN -> PAPER
            BackgroundPattern.ATOMIC_STARBURST -> STARBURSTS
            BackgroundPattern.STARFIELD_ORBIT -> ORBITS
        }
    }
}

data class WorkflowSaverStyle(
    val motif: WorkflowSaverMotif,
    val pace: Double = 0.65,
    val density: Int = 6
) {
    fun toJson(): JSONObject = JSONObject().put("motif", motif.name)
        .put("pace", safePace(pace)).put("density", density.coerceIn(3, 10))

    companion object {
        private fun safePace(value: Double): Double = if (value.isFinite()) value.coerceIn(0.25, 1.0) else 0.65

        fun read(value: JSONObject?): WorkflowSaverStyle? {
            value ?: return null
            val motif = WorkflowSaverMotif.read(value.optString("motif")) ?: return null
            return WorkflowSaverStyle(motif, safePace(value.optDouble("pace", 0.65)),
                value.optInt("density", 6).coerceIn(3, 10))
        }

        fun fromModel(value: JSONObject, pattern: BackgroundPattern): WorkflowSaverStyle =
            WorkflowSaverStyle(WorkflowSaverMotif.read(value.optString("workflowSaverMotif"))
                ?: WorkflowSaverMotif.forPattern(pattern),
                safePace(value.optDouble("workflowSaverPace", 0.65)),
                value.optInt("workflowSaverDensity", 6).coerceIn(3, 10))
    }
}

fun AestheticPackage.resolvedWorkflowSaver(): WorkflowSaverStyle =
    workflowSaver ?: WorkflowSaverStyle(WorkflowSaverMotif.forPattern(backgroundPattern))
