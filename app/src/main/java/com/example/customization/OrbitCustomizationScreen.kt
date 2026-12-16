package com.example.customization

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape

@Composable
fun OrbitCustomizationScreen(
    viewModel: OrbitCustomizationViewModel,
    onOpenWallpapersStudio: () -> Unit = {},
    modifier: Modifier = Modifier,
    onOpenAestheticLab: () -> Unit = {}
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Visual, 1=Escritorio, 2=Pilares, 3=Temas
    var showPreview by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = activeProfile.global.screenPaddingDp.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "Personalización",
            subtitle = "Editor modular del ecosistema · Cambios reales e inmediatos",
            accent = c.primary,
            badge = "PERFIL ACTIVO: ${activeProfile.name.uppercase()}",
            trailing = {
                IconButton(
                    onClick = { showPreview = !showPreview },
                    modifier = Modifier.testTag("customization_toggle_preview")
                ) {
                    Icon(
                        imageVector = if (showPreview) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Alternar vista previa",
                        tint = c.primary
                    )
                }
            }
        )

        Spacer(Modifier.height(8.dp))

        TextButton(
            onClick = onOpenAestheticLab,
            modifier = Modifier.fillMaxWidth().testTag("customization_open_aesthetic_lab")
        ) {
            Text("Laboratorio de estéticas", color = c.primary)
        }

        if (showPreview && activeTab != 2) {
            LiveOrbitPreviewCard(profile = activeProfile)
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "Visual Global",
                1 to "Escritorio y Nav",
                2 to "Pilares",
                3 to "Temas y Perfiles"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = aes.chipShape(),
                    modifier = Modifier.testTag("customization_tab_$idx")
                )
            }
        }

        notice.message?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(
                accentColor = if (notice.isError) MaterialTheme.colorScheme.error else c.primary,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (notice.isError) MaterialTheme.colorScheme.error else c.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.clearNotice() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = c.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when (activeTab) {
            0 -> VisualGlobalTab(
                profile = activeProfile,
                viewModel = viewModel,
                onOpenWallpapersStudio = onOpenWallpapersStudio,
                modifier = Modifier.weight(1f)
            )
            1 -> DesktopAndNavTab(
                profile = activeProfile,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
            2 -> PillarsCustomizationTab(
                profile = activeProfile,
                customProfiles = customProfiles,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
            3 -> ThemesAndProfilesTab(
                activeProfile = activeProfile,
                customProfiles = customProfiles,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
