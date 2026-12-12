package com.example.posters

import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage

data class ResolvedAestheticFusion(
    val packagesWithWeights: List<Pair<AestheticPackage, Float>>,
    val primaryPackage: AestheticPackage,
    val blendedPaletteHex: List<String>,
    val fusionSummary: String,
    val dnaDirectivePromptBlock: String
)

object PosterAestheticFusionEngine {

    fun resolve(
        bindings: List<AestheticBlendWeight>,
        availableAesthetics: List<AestheticPackage>
    ): ResolvedAestheticFusion {
        val byId = availableAesthetics.associateBy { it.id }
        val resolved = bindings.mapNotNull { binding ->
            val pkg = byId[binding.aestheticId]
                ?: AestheticCatalog.builtInPackages.firstOrNull { it.id == binding.aestheticId }
            pkg?.let { it to binding.weight.coerceAtLeast(0.1f) }
        }.ifEmpty {
            listOf(AestheticCatalog.frutigerMetro to 1f)
        }

        val totalWeight = resolved.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(0.01f)
        val normalized = resolved
            .map { (pkg, w) -> pkg to (w / totalWeight) }
            .sortedByDescending { it.second }

        val primary = normalized.first().first

        val blendedPalette = buildList {
            normalized.forEachIndexed { index, (pkg, _) ->
                val c = pkg.colors
                if (index == 0) {
                    add(c.backgroundHex)
                    add(c.primaryHex)
                    add(c.secondaryHex)
                    add(c.tertiaryHex)
                    add(c.textPrimaryHex)
                } else {
                    add(c.primaryHex)
                    add(c.glowHex)
                }
            }
        }.distinct().take(6)

        val summary = if (normalized.size == 1) {
            primary.name
        } else {
            normalized.joinToString(" + ") { (pkg, w) ->
                "${pkg.name} ${(w * 100).toInt()}%"
            }
        }

        val dnaBlock = buildString {
            appendLine("=== ADN ESTÉTICO DE ATELIER (USO OBLIGATORIO DE CARACTERÍSTICAS REALES) ===")
            if (normalized.size > 1) {
                appendLine("MODO FUSIÓN MULTI-ESTÉTICA ($summary):")
                appendLine("Combina estructuralmente la gramática visual dominante con los acentos materiales, cromáticos y ornamentales de las estéticas secundarias. No te limites a mencionar sus nombres.")
            }
            normalized.forEachIndexed { idx, (pkg, weight) ->
                val pct = (weight * 100).toInt()
                val roleLabel = if (idx == 0) "ESTÉTICA DOMINANTE ($pct%)" else "ESTÉTICA DE FUSIÓN #$idx ($pct%)"
                appendLine("[$roleLabel: ${pkg.name} (${pkg.era})]")
                appendLine("- Filosofía visual: ${pkg.visualPhilosophy}")
                appendLine("- Origen cultural y referentes: ${pkg.culturalAssociations}")
                appendLine("- Paleta real: Fondo ${pkg.colors.backgroundHex} / ${pkg.colors.backgroundSecondaryHex}, Primario ${pkg.colors.primaryHex}, Secundario ${pkg.colors.secondaryHex}, Terciario ${pkg.colors.tertiaryHex}, Brillo ${pkg.colors.glowHex}, Texto ${pkg.colors.textPrimaryHex}")
                appendLine("- Superficie y patrón: ${pkg.surfaceTreatment.label} · Patrón ${pkg.backgroundPattern.label} · Textura ${pkg.layout.surfaceTexture.label}")
                appendLine("- Materiales reales: ${pkg.materials.joinToString(", ")}")
                appendLine("- Tipografía y geometría: Display ${pkg.typography.displayFont.label} (peso ${pkg.typography.displayWeight}), cuerpo ${pkg.typography.bodyFont.label}, esquinas ${pkg.shapes.cardCornerDp}dp, cutCorners=${pkg.shapes.cutCorners}, sombra dura=${pkg.shapes.hardShadowOffsetDp}dp")
                appendLine("- Iluminación: brillo especular ${(pkg.lighting.specularHighlightStrength * 100).toInt()}%, glow ${(pkg.lighting.glowIntensity * 100).toInt()}%, viñeta ${(pkg.lighting.vignetteStrength * 100).toInt()}%")
                appendLine("- Principios obligatorios: ${pkg.principles.joinToString(" | ")}")
            }
        }

        return ResolvedAestheticFusion(
            packagesWithWeights = normalized,
            primaryPackage = primary,
            blendedPaletteHex = blendedPalette,
            fusionSummary = summary,
            dnaDirectivePromptBlock = dnaBlock
        )
    }
}
