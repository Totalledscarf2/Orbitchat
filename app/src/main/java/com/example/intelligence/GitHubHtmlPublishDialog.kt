package com.example.intelligence

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.network.GitHubContentsClient
import com.example.core.network.GitHubWriteReview
import com.example.core.network.SecretsConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun GitHubHtmlPublishDialog(html: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snapshot by SecretsConfig.snapshotFlow.collectAsStateWithLifecycle()
    var repo by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("index.html") }
    var busy by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf<GitHubWriteReview?>(null) }
    var commit by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        busy = true
        error = null
        val reviewed = review
        val repository = repo.trim()
        val destination = branch.trim()
        val file = path.trim()
        scope.launch {
            try {
                val token = SecretsConfig.githubToken
                if (reviewed == null) {
                    review = GitHubContentsClient.reviewWrite(repository, file, destination, html, token)
                } else {
                    commit = GitHubContentsClient.writeNewHtml(repository, file, destination, html, token, reviewed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "No se pudo completar la operación."
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Subir HTML a GitHub") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val result = commit
                val reviewed = review
                if (result != null) {
                    Text("Archivo creado en $repo · $branch · $path. Commit: ${result.take(12)}.")
                } else if (reviewed != null) {
                    Text("Repositorio: $repo\nRama: $branch\nArchivo nuevo: $path")
                    Text(if (reviewed.isPrivate) "El repositorio es privado." else "El repositorio no es privado. El HTML podrá quedar visible para otras personas.")
                    Text("La confirmación creará un commit con este HTML. No reemplaza archivos, no abre PRs ni publica en Pages.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Crea un archivo nuevo en una rama de trabajo existente. No se toca la rama principal.")
                    if (!snapshot.githubConfigured) Text("Guarda un token fine-grained con Contents: Read and write en Llaves.")
                    OutlinedTextField(repo, { repo = it.take(201) }, singleLine = true, enabled = !busy,
                        label = { Text("Propietario/repositorio") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(branch, { branch = it.take(120) }, singleLine = true, enabled = !busy,
                        label = { Text("Rama de trabajo") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(path, { path = it.take(512) }, singleLine = true, enabled = !busy,
                        label = { Text("Ruta del nuevo .html") }, modifier = Modifier.fillMaxWidth())
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && (commit != null || (snapshot.githubConfigured && repo.isNotBlank() && branch.isNotBlank() && path.isNotBlank())),
                onClick = { if (commit != null) onDismiss() else submit() },
                modifier = Modifier.testTag("github_publish_confirm")
            ) {
                Text(when {
                    commit != null -> "Cerrar"
                    busy -> "En curso…"
                    review == null -> "Revisar destino"
                    else -> "Confirmar y subir"
                })
            }
        },
        dismissButton = {
            if (commit == null) TextButton(enabled = !busy, onClick = {
                if (review != null) { review = null; error = null } else onDismiss()
            }) { Text(if (review == null) "Cancelar" else "Volver") }
        }
    )
}
