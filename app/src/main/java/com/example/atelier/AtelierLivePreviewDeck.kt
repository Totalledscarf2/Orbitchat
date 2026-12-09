package com.example.atelier

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.customization.OrbitDynamicBackground
import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitProfileThemeRoot
import com.example.customization.resolveOrbitIcon

/**
 * Embedded real-time sandbox rendering an AestheticPackage across ORBIT's actual
 * runtime components (dynamic background, textures, nav chrome badge, typography,
 * adaptive panel, filter chips, text input, and action button).
 */
@Composable
fun AtelierLivePreviewDeck(
    pkg: AestheticPackage,
    isGlobalPreviewActive: Boolean,
    onToggleGlobalPreview: () -> Unit,
    onJumpToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewProfile = remember(pkg) { OrbitPresetProfiles.fromAestheticPackage(pkg) }
    var sampleInput by remember { mutableStateOf("ORBIT Vista Previa") }
    var sampleChipActive by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VISTA PREVIA EN TIEMPO REAL",
                style = MaterialTheme.typography.labelSmall,
                color = LocalOrbitAesthetic.current.colors.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onToggleGlobalPreview,
                    modifier = Modifier.testTag("atelier_toggle_global_preview")
                ) {
                    Icon(
                        imageVector = if (isGlobalPreviewActive) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isGlobalPreviewActive) "Preview global ON" else "Preview global OFF")
                }
                if (isGlobalPreviewActive) {
                    TextButton(onClick = onJumpToHome) {
                        Text("Ver en Home →")
                    }
                }
            }
        }

        val frameShape = when (pkg.frameStyle) {
            AestheticFrameStyle.BRUTALIST_INK_BLOCK,
            AestheticFrameStyle.RETRO_OS_BEVEL,
            AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
            else -> RoundedCornerShape(20.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(frameShape)
                .border(1.5.dp, pkg.colors.primary.copy(alpha = 0.65f), frameShape)
        ) {
            OrbitProfileThemeRoot(profile = previewProfile) {
                val pAes = LocalOrbitAesthetic.current
                val pc = pAes.colors
                OrbitDynamicBackground(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Mini simulated Nav Chrome bar showing position & style
                        Surface(
                            shape = when (pAes.navChrome) {
                                NavChromeStyle.BRUTAL_STRIP -> RoundedCornerShape(0.dp)
                                NavChromeStyle.ORB_RAIL -> CircleShape
                                else -> RoundedCornerShape(16.dp)
                            },
                            color = pc.surfaceOpaque.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, pc.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf("home", "auto_awesome", "palette", "music_note", "face").forEachIndexed { idx, key ->
                                        Icon(
                                            imageVector = resolveOrbitIcon(key, previewProfile.global.iconStyle),
                                            contentDescription = null,
                                            tint = if (idx == 2) pc.primary else pc.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "NAV: ${pkg.layout.navPositionName} · ${pkg.navChrome.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pc.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OrbitDepartmentHeader(
                            title = pkg.name.ifBlank { "Estética" },
                            subtitle = "${pkg.frameStyle.label} · ${pkg.surfaceTreatment.label} · ${pkg.layout.surfaceTexture.label}",
                            accent = pc.primary,
                            badge = "${pkg.typography.displayFont.label} · ${pkg.frameStyle.label}"
                        )

                        OrbitPanel(
                            accentColor = pc.secondary,
                            onClick = { sampleChipActive = !sampleChipActive },
                            contentPadding = PaddingValues(12.dp),
                            frameLabel = if (pkg.frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL) "PREVIEW.EXE" else null,
                            compactFrame = true
                        ) {
                            Text(
                                text = "Módulo adaptativo · ${pkg.homeLayout.label}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = pc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Escala ${(pkg.typography.fontScale * 100).toInt()}% · Densidad ${(pkg.layout.densityMultiplier * 100).toInt()}% · Chat ${pkg.layout.intelligenceChatLayout} · Player ${pkg.layout.musicPlayerLayout}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pc.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OrbitFilterChip(
                                    selected = sampleChipActive,
                                    onClick = { sampleChipActive = !sampleChipActive },
                                    label = pkg.iconography.ornamentStyle.label,
                                    accent = pc.primary
                                )
                                OrbitFilterChip(
                                    selected = !sampleChipActive,
                                    onClick = { sampleChipActive = !sampleChipActive },
                                    label = "${pkg.layout.pillarColumns} Col",
                                    accent = pc.secondary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OrbitAdaptiveTextField(
                                value = sampleInput,
                                onValueChange = { sampleInput = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OrbitActionButton(
                                    text = "Pulsa para probar",
                                    icon = Icons.Default.AutoAwesome,
                                    onClick = { sampleChipActive = !sampleChipActive },
                                    accent = pc.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        pkg.departmentAccents.intelligence,
                                        pkg.departmentAccents.atelier,
                                        pkg.departmentAccents.music,
                                        pkg.departmentAccents.singulus
                                    ).forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
