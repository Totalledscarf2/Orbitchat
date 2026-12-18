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
import com.example.core.network.SecretsConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun GitHubHtmlImportDialog(onImport: (String, String) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snapshot by SecretsConfig.snapshotFlow.collectAsStateWithLifecycle()
    var repo by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("index.html") }
    var ref by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val close = { task?.cancel(); onDismiss() }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Importar HTML desde GitHub") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (snapshot.githubConfigured) "El token de Llaves se enviará solo a la API de GitHub."
                     else "Sin token solo se pueden leer repositorios públicos. Para uno privado, guarda el token en Llaves.")
                Text("Se copiará el HTML a Mis apps. Si iniciaste sesión, también se guardará en tu cuenta. Revísalo en Código antes de abrir la vista previa.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(repo, { repo = it.take(201); error = null }, singleLine = true, enabled = !busy,
                    label = { Text("Propietario/repositorio") }, modifier = Modifier.fillMaxWidth().testTag("github_import_repo"))
                OutlinedTextField(path, { path = it.take(512); error = null }, singleLine = true, enabled = !busy,
                    label = { Text("Ruta al archivo .html") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ref, { ref = it.take(200); error = null }, singleLine = true, enabled = !busy,
                    label = { Text("Rama o commit (opcional)") }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && repo.isNotBlank() && path.isNotBlank(),
                onClick = {
                    busy = true
                    error = null
                    task = scope.launch {
                        try {
                            val html = GitHubContentsClient.readHtml(repo, path, ref, SecretsConfig.githubToken)
                            onImport(path.trim().substringAfterLast('/'), html)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "No se pudo importar."
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "Importando…" else "Importar") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } }
    )
}
