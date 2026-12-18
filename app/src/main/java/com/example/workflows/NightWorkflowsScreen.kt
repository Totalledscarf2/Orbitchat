package com.example.workflows

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal class NightClient(origin: String, private val token: String) {
    private val base = origin.toHttpUrlOrNull()?.also {
        require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query == null &&
            it.fragment == null && it.encodedPath == "/")
    } ?: error("Usa un origen HTTPS, sin ruta ni credenciales.")
    init { require(token.matches(Regex("[A-Za-z0-9_-]{32,160}"))) }

    suspend fun call(path: List<String>, data: JSONObject? = null, query: Pair<String, String>? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val url = base.newBuilder().addPathSegment("v1").apply {
                path.forEach { addPathSegment(it) }
                query?.let { addQueryParameter(it.first, it.second) }
            }.build()
            val request = Request.Builder().url(url).header("Authorization", "Bearer $token").apply {
                if (data != null) post(data.toString().toRequestBody(json))
            }.build()
            http.newCall(request).execute().use { response ->
                val source = response.body?.source() ?: error("Respuesta vacía del servidor.")
                if (source.request(3_000_001L)) error("Respuesta del servidor demasiado grande.")
                val result = JSONObject(source.readUtf8())
                if (!response.isSuccessful) throw NightFailure(result.optString("error", "HTTP ${response.code}").take(160))
                result
            }
        }

    private companion object {
        private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(14, TimeUnit.SECONDS).build()
        private val json = "application/json".toMediaType()
    }
}
private class NightFailure(message: String) : Exception(message)
private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else
    (0 until length()).mapNotNull(this::optJSONObject)
private fun formatted(seconds: Long): String = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    .format(Date(seconds * 1000L))
private fun nextHour(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
    .format(Date(System.currentTimeMillis() + 3600000L))
private fun parseDue(value: String): Long {
    val pos = ParsePosition(0)
    val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { isLenient = false }.parse(value, pos)
    require(date != null && pos.index == value.length)
    return date.time / 1000L
}
private fun startOfLastNight(): Long = Calendar.getInstance().apply {
    if (get(Calendar.HOUR_OF_DAY) < 20) add(Calendar.DATE, -1)
    set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis / 1000L
private fun budget(value: String): Int = value.replace(',', '.').toBigDecimal()
    .multiply(BigDecimal(1000000)).intValueExact().also { require(it in 0..5_000_000) }
private fun statusLabel(value: String) = when (value) {
    "done" -> "Terminado"; "failed" -> "Falló"; "approval" -> "Esperando aprobación"
    "queued" -> "En cola"; "running" -> "En curso"; "expired" -> "Ventana vencida"
    "cancelled" -> "Cancelado"; "skipped" -> "Omitido"; "retry" -> "Reintento pendiente"
    "denied" -> "Rechazado"; "calling" -> "Consultando proveedor"; else -> value
}

@Composable
internal fun NightWorkflowsScreen(
    owner: String, initialPlan: Plan?, initialRequest: String,
    onBack: () -> Unit, onRestore: (Plan) -> Unit, modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val vault = remember(context, owner) { WorkflowVault(context, "$owner:workflow-remote-v1") }
    var saved by remember { mutableStateOf(WorkflowKeys()) }
    var host by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Turno nocturno") }
    var planText by remember { mutableStateOf(initialPlan?.encode().orEmpty()) }
    var request by remember { mutableStateOf(initialRequest.take(4000)) }
    var revisions by remember { mutableStateOf(emptyList<JSONObject>()) }
    var revision by remember { mutableStateOf("") }
    var compareReport by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(nextHour()) }
    var hours by remember { mutableStateOf("8") }
    var ceiling by remember { mutableStateOf("0.10") }
    var key by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var history by remember { mutableStateOf(emptyList<JSONObject>()) }
    var summary by remember { mutableStateOf("") }
    var historySince by remember { mutableStateOf(0L) }
    var fullOutput by remember { mutableStateOf<JSONObject?>(null) }
    var action by remember { mutableStateOf<(() -> Unit)?>(null) }
    var actionText by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var event by remember { mutableStateOf("webhook") }
    var enabled by remember { mutableStateOf(false) }
    var subscriptions by remember { mutableStateOf(emptyList<JSONObject>()) }

    fun client() = NightClient(saved.tavily, saved.router)
    fun run(clear: Boolean = true, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        if (clear) message = ""
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: NightFailure) { message = e.message.orEmpty() }
            catch (_: Exception) { message = "No se pudo completar. Revisa la conexión HTTPS, las llaves y los campos." }
            finally { busy = false }
        }
    }
    suspend fun refreshHistory(since: Long) {
        val result = client().call(listOf("history"), query = "since" to since.toString())
        val counts = result.optJSONObject("counts") ?: JSONObject()
        summary = "${counts.optInt("done")} terminados · ${counts.optInt("failed")} fallidos · " +
            "${counts.optInt("approval")} esperan aprobación · ${counts.optInt("queued")} en cola · " +
            "${counts.optInt("running")} en curso · ${counts.optInt("expired")} vencidos"
        history = result.optJSONArray("runs").objects()
    }
    fun ask(text: String, next: () -> Unit) { actionText = text; action = next }
    fun changeSchedule() { key = UUID.randomUUID().toString() }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            val text = planText
            run {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        out.write(JSONObject(text).toString(2).toByteArray())
                    } ?: error("No se abrió el archivo.")
                }
                message = "JSON exportado."
            }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            run {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(it)?.use { input ->
                        val buffer = ByteArray(65_537)
                        var count = 0
                        while (count < buffer.size) {
                            val read = input.read(buffer, count, buffer.size - count)
                            if (read <= 0) break
                            count += read
                        }
                        require(count <= 65_536)
                        buffer.copyOf(count).decodeToString()
                    } ?: error("No se abrió el archivo.")
                }
                planText = JSONObject(text).toString(2)
                revision = ""; changeSchedule(); message = "Importado para revisar. No se ejecutó nada."
            }
        }
    }
    LaunchedEffect(owner) {
        try { saved = vault.read(WorkspaceEnv.LIVE); host = saved.tavily }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { message = "No se pudo leer la conexión guardada." }
    }
    BackHandler { onBack() }

    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onBack) { Text("Volver al lienzo") }
        Text("Workflows · Servicio remoto", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Turno nocturno", "Versiones", "Disparadores", "Conexión").forEach { section ->
                FilterChip(tab == section, onClick = { tab = section }, label = { Text(section) })
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message)
        if (saved.router.isBlank() && tab != "Conexión") {
            Text("Conecta tu servidor de Workflows para ejecutar con el teléfono apagado.")
            Button(onClick = { tab = "Conexión" }) { Text("Configurar servidor") }
        }
        when (tab) {
            "Conexión" -> {
                Text("Usa el origen HTTPS de tu propio servicio. Guardar no envía solicitudes.")
                OutlinedTextField(host, { host = it.take(512) }, enabled = !busy,
                    label = { Text("https://workflows.tu-dominio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(token, { token = it.take(160) }, enabled = !busy, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), label = { Text("Token del servicio") },
                    modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && host.isNotBlank() && token.isNotBlank(), onClick = {
                    run {
                        val next = WorkflowKeys(token.trim(), host.trim())
                        NightClient(next.tavily, next.router)
                        vault.save(WorkspaceEnv.LIVE, next)
                        saved = next; token = ""; revisions = emptyList(); revision = ""; history = emptyList()
                        summary = ""; subscriptions = emptyList(); changeSchedule(); message = "Conexión guardada."
                    }
                }) { Text("Guardar conexión") }
                if (saved.router.isNotBlank()) TextButton(enabled = !busy, onClick = {
                    run {
                        vault.save(WorkspaceEnv.LIVE, WorkflowKeys())
                        saved = WorkflowKeys(); host = ""; token = ""; history = emptyList(); summary = ""
                        revision = ""; revisions = emptyList(); subscriptions = emptyList(); message = "Conexión eliminada del dispositivo."
                    }
                }) { Text("Olvidar conexión") }
            }
            "Versiones" -> {
                Text("JSON de la revisión. Las llaves y salidas no se incluyen.")
                if (compareReport.isNotBlank()) Text(compareReport)
                OutlinedTextField(planText, { planText = it.take(65_536); revision = ""; changeSchedule() },
                    label = { Text("Definición JSON") }, modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 12)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = !busy, onClick = { import.launch(arrayOf("application/json", "text/plain")) }) { Text("Importar JSON") }
                    TextButton(enabled = !busy && planText.isNotBlank(), onClick = { export.launch("orbit-workflow.json") }) { Text("Exportar JSON") }
                    TextButton(enabled = !busy && planText.isNotBlank(), onClick = {
                        val restored = runCatching { Plan.decode(planText, trustModels = true) }.getOrNull()
                        if (restored != null) onRestore(restored)
                        else message = "Esta revisión usa bloques remotos o no es válida para el lienzo local."
                    }) { Text("Restaurar al lienzo") }
                }
                Text("Para reutilizar una revisión en otra, un nodo SUBFLOW usa su ID completo en instruction. Para una pausa manual, usa APPROVAL.")
                Button(enabled = !busy && saved.router.isNotBlank() && planText.isNotBlank(), onClick = {
                    ask("Se guardará una revisión inmutable del flujo en ${saved.tavily}. No se iniciará ningún proceso.") {
                        run {
                            revision = client().call(listOf("revisions"),
                                JSONObject().put("graph", JSONObject(planText))).getString("id")
                            changeSchedule(); message = "Revisión seleccionada: ${revision.take(12)}"
                        }
                    }
                }) { Text("Guardar revisión en el servidor") }
                OutlinedButton(enabled = !busy && saved.router.isNotBlank(), onClick = {
                    run { revisions = client().call(listOf("revisions")).optJSONArray("revisions").objects() }
                }) { Text("Cargar versiones") }
                revisions.forEach { r ->
                    TextButton(enabled = !busy, onClick = {
                        run {
                            val id = r.getString("id")
                            val graph = client().call(listOf("revisions", id)).getJSONObject("graph")
                            val previous = runCatching { JSONObject(planText) }.getOrNull()
                            if (previous != null) {
                                val old = previous.optJSONArray("nodes").objects().associateBy { it.optString("id") }
                                val new = graph.optJSONArray("nodes").objects().associateBy { it.optString("id") }
                                val added = new.keys - old.keys
                                val removed = old.keys - new.keys
                                val changed = (old.keys intersect new.keys).filter { k ->
                                    val left = old.getValue(k)
                                    val right = new.getValue(k)
                                    val fields = setOf("title", "kind", "stage", "instruction", "model", "after")
                                    fields.any { left.optString(it) != right.optString(it) }
                                }
                                compareReport = "Respecto al borrador actual: +${added.size} · −${removed.size} · ${changed.size} modificados."
                            }
                            planText = graph.toString(2); revision = id; changeSchedule()
                            message = "Revisión seleccionada. Puedes compararla en Git o usarla para un nuevo turno."
                        }
                    }) { Text(r.optString("title") + " · " + r.optString("id").take(12)) }
                }
            }
            "Disparadores" -> {
                Text("Revisión: " + revision.take(12).ifBlank { "elige una en Versiones" })
                Text("Solo llegan eventos autenticados. No se consulta periódicamente al proveedor.")
                OutlinedTextField(source, { source = it.take(48) }, label = { Text("Identificador de fuente configurada") })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("webhook", "file.created", "status.changed").forEach { kind ->
                        FilterChip(event == kind, onClick = { event = kind }, label = { Text(kind) })
                    }
                }
                OutlinedTextField(ceiling, { ceiling = it.take(10) }, label = { Text("Tope reservado por evento (USD)") }, singleLine = true)
                FilterChip(enabled, onClick = { enabled = !enabled }, label = { Text(if (enabled) "Activo" else "Desactivado") })
                Button(enabled = !busy && saved.router.isNotBlank() && revision.isNotBlank() && source.isNotBlank(), onClick = {
                    ask(if (enabled) "Esta fuente podrá iniciar el flujo cuando reciba un evento firmado, con el tope indicado."
                        else "La fuente dejará de iniciar nuevas ejecuciones.") {
                        run {
                            client().call(listOf("subscriptions"), JSONObject().put("source", source.trim()).put("event", event)
                                .put("revision", revision).put("budgetMicros", budget(ceiling)).put("enabled", enabled))
                            subscriptions = client().call(listOf("subscriptions")).optJSONArray("subscriptions").objects()
                            message = if (enabled) "Disparador habilitado." else "Disparador deshabilitado."
                        }
                    }
                }) { Text("Guardar disparador") }
                OutlinedButton(enabled = !busy && saved.router.isNotBlank(), onClick = {
                    run { subscriptions = client().call(listOf("subscriptions")).optJSONArray("subscriptions").objects() }
                }) { Text("Ver disparadores") }
                subscriptions.forEach { s ->
                    TextButton(enabled = !busy, onClick = {
                        source = s.optString("source"); event = s.optString("event"); revision = s.optString("revision")
                        ceiling = BigDecimal.valueOf(s.optLong("budget"), 6).toPlainString()
                        enabled = s.optInt("enabled") == 1; changeSchedule()
                    }) { Text(s.optString("source") + " · " + s.optString("event") + if (s.optInt("enabled") == 1) " · Activo" else " · Pausado") }
                }
            }
            else -> {
                Text("Revisión: " + revision.take(12).ifBlank { "elige o guarda una en Versiones" })
                OutlinedTextField(request, { request = it.take(4000); changeSchedule() }, label = { Text("Solicitud") },
                    modifier = Modifier.fillMaxWidth(), maxLines = 5)
                OutlinedTextField(due, { due = it.take(16); changeSchedule() }, label = { Text("Inicio local: AAAA-MM-DD HH:mm") }, singleLine = true)
                OutlinedTextField(hours, { hours = it.take(2); changeSchedule() }, label = { Text("Ventana en horas (1 a 24)") }, singleLine = true)
                OutlinedTextField(ceiling, { ceiling = it.take(10); changeSchedule() }, label = { Text("Tope reservado (USD)") }, singleLine = true)
                Button(enabled = !busy && saved.router.isNotBlank() && revision.isNotBlank() && request.isNotBlank(), onClick = {
                    ask("Se enviará esta solicitud a ${saved.tavily}. Allí puede usar OpenRouter o Tavily durante la ventana. El tope es de reserva; tu cuenta del proveedor debe tener su propio límite.") {
                        run {
                            val start = parseDue(due)
                            val window = hours.toInt().also { require(it in 1..24) }
                            val queued = client().call(listOf("runs"), JSONObject().put("revision", revision)
                                .put("request", request).put("due", start).put("deadline", start + window * 3600)
                                .put("budgetMicros", budget(ceiling)).put("key", key))
                            message = "En cola: " + queued.getString("id").take(12)
                        }
                    }
                }) { Text("Programar turno") }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(enabled = !busy && saved.router.isNotBlank(), onClick = {
                        run { historySince = startOfLastNight(); refreshHistory(historySince) }
                    }) { Text("¿Qué hicimos esta noche?") }
                    TextButton(enabled = !busy && saved.router.isNotBlank(), onClick = {
                        run { historySince = 0L; refreshHistory(0) }
                    }) { Text("Ver todo") }
                }
                if (summary.isNotBlank()) Text(summary, style = MaterialTheme.typography.titleSmall)
                history.forEach { entry ->
                    val state = entry.optString("status")
                    val id = entry.optString("id")
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text(entry.optString("title"), style = MaterialTheme.typography.titleSmall)
                            Text(statusLabel(state) + " · " + formatted(entry.optLong("due")))
                            Text("Reserva: US$" + BigDecimal.valueOf(entry.optLong("reserved"), 6).toPlainString())
                            if (!entry.isNull("error")) Text(entry.optString("error"))
                            entry.optJSONArray("steps").objects().forEach { step ->
                                val model = if (step.isNull("model")) "" else " · " + step.optString("model")
                                val cost = if (step.isNull("cost")) "" else " · US$" + BigDecimal.valueOf(step.optLong("cost"), 6).toPlainString()
                                Text(step.optString("title") + ": " + statusLabel(step.optString("state")) + model + cost)
                                if (!step.isNull("error")) Text(step.optString("error"))
                                if (step.optString("output").isNotBlank()) TextButton(enabled = !busy, onClick = {
                                    run { fullOutput = client().call(listOf("runs", id, "output"), query = "node" to step.getString("node")) }
                                }) { Text("Abrir salida") }
                            }
                            if (state == "approval") {
                                TextButton(enabled = !busy, onClick = {
                                    ask("Esta aprobación deja continuar los pasos restantes del flujo.") {
                                        run {
                                            client().call(listOf("runs", id, "approval"), JSONObject().put("accepted", true))
                                            refreshHistory(historySince)
                                        }
                                    }
                                }) { Text("Aprobar y continuar") }
                            }
                            if (state == "queued" || state == "approval") TextButton(enabled = !busy, onClick = {
                                ask("¿Cancelar esta ejecución en espera?") {
                                    run { client().call(listOf("runs", id, "cancel"), JSONObject()); refreshHistory(historySince) }
                                }
                            }) { Text("Cancelar ejecución") }
                        }
                    }
                }
            }
        }
    }
    action?.let { proceed ->
        AlertDialog(onDismissRequest = { action = null }, title = { Text("Confirmar") }, text = { Text(actionText) },
            confirmButton = { Button(onClick = { action = null; proceed() }) { Text("Confirmar") } },
            dismissButton = { TextButton(onClick = { action = null }) { Text("Cancelar") } })
    }
    fullOutput?.let { output ->
        AlertDialog(onDismissRequest = { fullOutput = null }, title = { Text(output.optString("title")) },
            text = {
                SelectionContainer {
                    Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Entrada", style = MaterialTheme.typography.titleSmall)
                        Text(output.optString("input"))
                        Text("Salida", style = MaterialTheme.typography.titleSmall)
                        Text(output.optString("output"))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { fullOutput = null }) { Text("Cerrar") } })
    }
}
