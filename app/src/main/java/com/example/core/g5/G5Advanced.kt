package com.example.core.g5

import android.content.Context
import com.example.core.network.AiModelDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

data class G5Behavior(
    val tone: String = "",
    val examples: String = "",
    val secondaryId: String = "",
    val adaptive: Boolean = false,
    val budgetUsd: Double = 0.05,
    val localUrl: String = "http://127.0.0.1:11434/v1",
    val localModel: String = "",
    val integrations: Boolean = false
) {
    fun json() = JSONObject().put("tone", tone).put("examples", examples)
        .put("secondaryId", secondaryId).put("adaptive", adaptive).put("budgetUsd", budgetUsd)
        .put("localUrl", localUrl).put("localModel", localModel).put("integrations", integrations)
    companion object {
        fun parse(j: JSONObject) = G5Behavior(j.optString("tone"), j.optString("examples"),
            j.optString("secondaryId"), j.optBoolean("adaptive"), j.optDouble("budgetUsd", 0.05),
            j.optString("localUrl", "http://127.0.0.1:11434/v1"), j.optString("localModel"),
            j.optBoolean("integrations"))
    }
}

// Tool schemas from the source environment cannot be executed by Orbit.
fun g5RuntimeInstructions(instructions: String): String {
    if (instructions.length <= 48000) return instructions
    val tools = Regex("(?m)^# Tools\\s*$").findAll(instructions).firstOrNull { it.range.first >= 12000 }
    val end = tools?.range?.first?.coerceAtMost(48000) ?: 48000
    return instructions.take(end).trimEnd() + "\n\n[Se omitió el resto de la fuente por el límite de ejecución de G5.]"
}

fun composeG5Behavior(instructions: String, behavior: G5Behavior): String = buildList {
    add(g5RuntimeInstructions(instructions))
    if (behavior.tone.isNotBlank()) add("Preferencias de estilo:\n${behavior.tone}")
    if (behavior.examples.isNotBlank()) add("Ejemplos de estilo orientativos:\n${behavior.examples}")
}.filter { it.isNotBlank() }.joinToString("\n\n")

class G5AdvancedStore(private val context: Context, account: String) {
    private val prefs = context.getSharedPreferences("orbit_g5_advanced", Context.MODE_PRIVATE)
    private val key = java.security.MessageDigest.getInstance("SHA-256").digest(account.toByteArray())
        .joinToString("") { "%02x".format(it) }
    fun behavior() = runCatching { G5Behavior.parse(JSONObject(prefs.getString("$key.settings", "{}")!!)) }
        .getOrDefault(G5Behavior())
    fun saveBehavior(value: G5Behavior) { prefs.edit().putString("$key.settings", value.json().toString()).apply() }
    fun snapshot(id: String, instructions: String) {
        val old = versions(id)
        if (old.firstOrNull() == instructions) return
        val f = versionFile(id)
        f.parentFile?.mkdirs()
        f.writeText(JSONArray((listOf(instructions) + old).take(5)).toString())
    }
    private fun versionFile(id: String): java.io.File {
        require(id.matches(Regex("[a-zA-Z0-9-]+")))
        return java.io.File(context.filesDir, "g5_versions/$key/$id.json")
    }
    fun versions(id: String): List<String> = runCatching {
        val a = JSONArray(versionFile(id).takeIf { it.isFile }?.readText() ?: "[]")
        (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())
    fun record(profile: String, model: String, tokens: Long, cost: Double) {
        val entry = JSONObject().put("time", System.currentTimeMillis()).put("profile", profile)
            .put("model", model).put("tokens", tokens).put("cost", cost.coerceAtLeast(0.0))
        val old = usage()
        prefs.edit().putString("$key.usage", JSONArray(listOf(entry) + old.take(499)).toString()).apply()
    }
    fun usage(): List<JSONObject> = runCatching {
        val a = JSONArray(prefs.getString("$key.usage", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }
    }.getOrDefault(emptyList())
    fun addVote(prompt: String, winner: String) {
        val entry = JSONObject().put("winner", winner).put("time", System.currentTimeMillis())
        val a = runCatching { JSONArray(prefs.getString("$key.votes", "[]")) }.getOrDefault(JSONArray())
        val next = JSONArray().put(entry)
        for (i in 0 until minOf(a.length(), 99)) next.put(a.getJSONObject(i))
        prefs.edit().putString("$key.votes", next.toString()).apply()
    }
    fun votes() = prefs.getString("$key.votes", "[]") ?: "[]"
    fun customProfiles(): List<G5Profile> = runCatching {
        val a = JSONArray(prefs.getString("$key.custom", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            G5Profile(o.getString("id"), o.getString("name"), "Personal", "local", "Importado")
        }
    }.getOrDefault(emptyList())
    fun addCustom(name: String): G5Profile {
        val p = G5Profile("custom-" + UUID.randomUUID(), name.trim().take(80), "Personal", "local", "Importado")
        val a = JSONArray()
        (customProfiles() + p).forEach { a.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString("$key.custom", a.toString()).apply()
        return p
    }
}

// Conservative estimate for opt-in routing. Unknown prices never qualify.
fun g5EstimatedCost(model: AiModelDescriptor, inputChars: Int, maxTokens: Int): Double? {
    if (model.provider == "g5_local") return 0.0
    if (model.provider != "openrouter" || !model.promptPricePerMillion.isFinite() ||
        !model.completionPricePerMillion.isFinite() || model.promptPricePerMillion < 0 ||
        model.completionPricePerMillion < 0) return null
    val input = inputChars.toDouble() / 2 + 128
    if (model.contextLength > 0 && input + maxTokens > model.contextLength) return null
    return (input * model.promptPricePerMillion + maxTokens * model.completionPricePerMillion) / 1_000_000
}

fun g5Route(base: AiModelDescriptor, candidates: List<AiModelDescriptor>, settings: G5Behavior,
            text: String, inputChars: Int, maxTokens: Int): AiModelDescriptor {
    if (base.provider != "openrouter" || !settings.adaptive || settings.budgetUsd <= 0 || text.length < 1200) return base
    val alternate = candidates.firstOrNull { it.id == settings.secondaryId && it.provider == "openrouter" } ?: return base
    val estimate = g5EstimatedCost(alternate, inputChars, maxTokens) ?: return base
    return if (estimate <= settings.budgetUsd) alternate else base
}

fun g5LocalDescriptor(settings: G5Behavior): AiModelDescriptor {
    require(settings.localModel.isNotBlank()) { "Indica el nombre del modelo local." }
    G5LocalClient.validateUrl(settings.localUrl)
    return AiModelDescriptor("g5-local:" + settings.localModel.trim(), settings.localModel.trim() + " · Local",
        "g5_local", "Servidor local compatible con OpenAI", 8192, 0.0, 0.0, false, false, false, "text->text")
}

object G5LocalClient {
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build()
    fun validateUrl(raw: String): String {
        val uri = URI(raw.trim().trimEnd('/'))
        val host = uri.host ?: error("Dirección local inválida.")
        val octets = host.split(".").map { it.toIntOrNull() ?: -1 }
        val privateIp = octets.size == 4 && octets.all { it in 0..255 } &&
            (octets[0] == 127 || octets[0] == 10 || (octets[0] == 192 && octets[1] == 168) ||
                (octets[0] == 172 && octets[1] in 16..31))
        require((uri.scheme == "http" || uri.scheme == "https") && (host == "localhost" || privateIp) &&
            uri.userInfo == null && uri.query == null && uri.fragment == null &&
            (uri.path.isNullOrEmpty() || uri.path == "/" || uri.path == "/v1")) {
            "Usa localhost o una IP privada con ruta /v1."
        }
        return uri.toString().trimEnd('/').let { if (uri.path == "/v1") it else "$it/v1" }
    }
    suspend fun complete(settings: G5Behavior, model: String, system: String, history: List<Pair<String,String>>,
                         prompt: String, temperature: Double, maxTokens: Int, partial: (String) -> Unit): String =
        suspendCancellableCoroutine { continuation ->
            val messages = JSONArray().put(JSONObject().put("role", "system").put("content", system))
            history.filter { it.first == "user" || it.first == "assistant" }.forEach {
                messages.put(JSONObject().put("role", it.first).put("content", it.second))
            }
            messages.put(JSONObject().put("role", "user").put("content", prompt))
            val body = JSONObject().put("model", model).put("messages", messages).put("temperature", temperature)
                .put("max_tokens", maxTokens).put("stream", true)
            val request = Request.Builder().url(validateUrl(settings.localUrl) + "/chat/completions")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    try {
                        val value = response.use {
                            check(it.isSuccessful) { "Servidor local HTTP ${it.code}" }
                            val result = StringBuilder()
                            val reader = it.body?.byteStream()?.bufferedReader() ?: error("Respuesta local vacía.")
                            reader.useLines { lines ->
                                for (line in lines) {
                                    if (!continuation.isActive || call.isCanceled()) break
                                    if (!line.startsWith("data:")) continue
                                    val data = line.removePrefix("data:").trim()
                                    if (data == "[DONE]") break
                                    val delta = JSONObject(data).optJSONArray("choices")?.optJSONObject(0)
                                        ?.optJSONObject("delta")?.optString("content", "").orEmpty()
                                    if (delta.isNotEmpty()) { result.append(delta); partial(result.toString()) }
                                }
                            }
                            result.toString().also { check(it.isNotBlank()) { "El servidor debe admitir streaming SSE." } }
                        }
                        if (continuation.isActive) continuation.resume(value)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            })
        }
}

fun exportG5Profile(selection: G5Selection): String = JSONObject().put("format", "orbit-g5-v1")
    .put("name", selection.profile.name).put("instructions", selection.instructions)
    .put("source", selection.profile.source).toString(2)

fun parseG5Import(raw: String): Pair<String, String> {
    require(raw.length <= 1_100_000) { "El perfil supera el límite." }
    val o = JSONObject(raw)
    require(o.optString("format") == "orbit-g5-v1") { "Formato G5 desconocido." }
    val name = o.optString("name").trim()
    val instructions = o.optString("instructions").trim()
    require(name.isNotBlank() && instructions.isNotBlank() && instructions.length <= 1_000_000)
    return name to instructions
}

fun g5IntegrationPrompt(context: Context, account: String?, base: String): String {
    val key = account ?: "local_guest"
    val advanced = G5AdvancedStore(context, key)
    val settings = advanced.behavior()
    if (!settings.integrations) return base
    val store = G5Store(context, key)
    val id = store.activeId() ?: return base
    val instructions = store.draft(id) ?: return base
    return base + "\n\nPreferencias de estilo G5. Conserva los requisitos técnicos y el formato de salida de la tarea.\n" +
        composeG5Behavior(instructions, settings)
}


// Public, read-only community catalog. Entries are reviewed through repository pull requests.
data class G5CommunityEntry(val name: String, val source: String, val json: String)

object G5CommunityCatalog {
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()
    private const val URL = "https://raw.githubusercontent.com/Totalledscarf2/Orbitchat/HEAD/g5-community/catalog.json"
    suspend fun fetch(): List<G5CommunityEntry> = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(URL).get().build()).execute().use { response ->
            check(response.isSuccessful) { "Catálogo no disponible (HTTP ${response.code})." }
            val stream = response.body?.byteStream() ?: error("Catálogo vacío.")
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                require(out.size() + n <= 2_000_000) { "El catálogo supera el límite." }
                out.write(buffer, 0, n)
            }
            val root = JSONObject(out.toString("UTF-8"))
            require(root.optString("format") == "orbit-g5-catalog-v1") { "Formato de catálogo desconocido." }
            val entries = root.getJSONArray("profiles")
            require(entries.length() <= 100) { "Demasiados perfiles." }
            (0 until entries.length()).mapNotNull { i ->
                runCatching {
                    val entry = entries.getJSONObject(i)
                    val raw = entry.toString()
                    val (name, _) = parseG5Import(raw)
                    G5CommunityEntry(name, entry.optString("source").take(200), raw)
                }.getOrNull()
            }
        }
    }
}
