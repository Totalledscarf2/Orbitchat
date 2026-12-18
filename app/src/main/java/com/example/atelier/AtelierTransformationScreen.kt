package com.example.atelier

import android.graphics.ImageDecoder
import android.os.Build
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Separate navigation destination: editing saved/catalog aesthetics and blending bases. */
@Composable
fun AtelierTransformationScreen(
    viewModel: AtelierViewModel,
    onBack: () -> Unit,
    onJumpToHomePreview: () -> Unit,
    onApplied: (AestheticPackage) -> Unit,
    onWallpaper: (AestheticPackage) -> Unit,
    onPoster: (AestheticPackage) -> Unit
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val accent = LocalOrbitAesthetic.current.departmentAccents.atelier
    var mode by rememberSaveable { mutableStateOf(StudioModality.HYBRID) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { selectedUri ->
            runCatching {
                val image = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, selectedUri)) { decoder, info, _ ->
                        val maxSide = maxOf(info.size.width, info.size.height)
                        if (maxSide > 1280) decoder.setTargetSampleSize((maxSide + 1279) / 1280)
                    }
                } else {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(selectedUri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    var sample = 1
                    while (maxOf(options.outWidth, options.outHeight) / sample > 1280) sample *= 2
                    context.contentResolver.openInputStream(selectedUri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
                image?.let(viewModel::addReferenceImage)
            }
        }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        TextButton(onClick = onBack) { Text("Volver a Atelier") }
        OrbitDepartmentHeader(title = "Transformation Studio", subtitle = "Refinamiento, edición y fusión de estéticas", accent = accent)
        ui.statusMessage?.let { Text(it) }
        ui.errorMessage?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp))
        AtelierTransformationStudio(
            uiState = ui, selectedModality = mode, onSelectModality = { mode = it },
            onPickImage = { picker.launch("image/*") }, onRemoveImage = viewModel::removeReferenceImage,
            onSynthesize = { desc, a, b, art, coherence, tavily ->
                viewModel.synthesizeAestheticPackage(desc, a ?: ui.editingPackage, b, art, coherence, tavily)
            },
            onUpdateEditing = viewModel::updateEditingPackage, onUndo = viewModel::undoLastChange,
            onApplyCoherence = viewModel::applyCoherenceToEditing, onRefineConversation = viewModel::refineByConversation,
            onToggleGlobalPreview = { if (ui.previewPackage != null) viewModel.exitPreview() else viewModel.startPreview(ui.editingPackage) },
            onJumpToHomePreview = { viewModel.startPreview(ui.editingPackage); onJumpToHomePreview() },
            onGenerateWallpaper = onWallpaper, onCreatePoster = onPoster,
            onSaveDraft = { viewModel.saveCustomAesthetic(it, false) },
            onSaveAndInstall = { viewModel.saveCustomAesthetic(it, true, onApplied) },
            accent = accent, modifier = Modifier.weight(1f)
        )
    }
}
