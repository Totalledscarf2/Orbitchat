package com.example.workflows

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject

internal enum class Block { MODEL, SEARCH, CONDITION, TRANSFORM }
internal enum class Transform { TRIM, UPPERCASE, LOWERCASE, NONEMPTY_LINES, JSON_TEXT }

internal data class Node(
    val id: String, val title: String, val stage: String, val block: Block,
    val instruction: String, val after: List<String>, val model: String = ""
)
internal data class Plan(val title: String, val nodes: List<Node>) {
    fun encode(): String = JSONObject().put("title", title).put("nodes", JSONArray().apply {
        nodes.forEach { n ->
            put(JSONObject().put("id", n.id).put("title", n.title).put("stage", n.stage)
                .put("kind", n.block.name).put("instruction", n.instruction)
                .put("after", JSONArray(n.after)).put("model", n.model))
        }
    }).toString()

    fun ordered(): List<Node> {
        require(nodes.size in 1..12) { "El flujo debe tener de 1 a 12 pasos." }
        val ids = nodes.map { it.id }.toSet()
        require(ids.size == nodes.size) { "Hay pasos con identificadores duplicados." }
        require(nodes.all { n -> n.id.matches(Regex("[A-Za-z][A-Za-z0-9_-]{0,31}")) &&
            n.after.size <= 12 && n.after.distinct().size == n.after.size &&
            n.after.all { it in ids && it != n.id } &&
            n.title.isNotBlank() && n.stage.isNotBlank() && n.instruction.isNotBlank() &&
            (n.block != Block.TRANSFORM || runCatching { parseTransform(n.instruction) }.isSuccess)
        }) { "Hay un paso, una conexión o una transformación no válida." }
        val done = linkedMapOf<String, Node>()
        while (done.size < nodes.size) {
            val next = nodes.firstOrNull { it.id !in done && it.after.all(done::containsKey) }
                ?: error("Las conexiones forman un ciclo.")
            done[next.id] = next
        }
        return done.values.toList()
    }

    companion object {
        fun decode(raw: String, trustModels: Boolean = false): Plan {
            require(raw.length <= 64_000) { "El plan es demasiado grande." }
            val root = JSONObject(raw)
            val a = root.getJSONArray("nodes")
            require(a.length() in 1..12) { "El flujo debe tener de 1 a 12 pasos." }
            return Plan(root.getString("title").trim().take(100).ifBlank { "Mi flujo" },
                (0 until a.length()).map { i ->
                    val n = a.getJSONObject(i)
                    val deps = n.getJSONArray("after")
                    require(deps.length() <= 12)
                    Node(n.getString("id"), n.getString("title").trim().take(80),
                        n.getString("stage").trim().take(50), Block.valueOf(n.getString("kind")),
                        n.getString("instruction").trim().take(2000), 
                        (0 until deps.length()).map { deps.getString(it) },
                        if (trustModels) n.optString("model").take(200) else "")
                }).also { it.ordered() }
        }
    }
}

internal data class StepValue(val text: String, val route: Boolean = true, val modelId: String? = null)
internal class WorkflowRun {
    // Only ancestors needed before the focus are evaluated; a pinned node is a new starting point.
    suspend fun run(
        plan: Plan, request: String, pinned: Map<String, StepValue>, focus: Set<String>,
        model: suspend (Node, String) -> StepValue, search: suspend (String) -> String,
        onStep: (Node) -> Unit = {},
        record: suspend (Node, StepValue?, String?) -> Unit
    ) {
        val ordered = plan.ordered()
        val needed = mutableSetOf<String>()
        fun include(node: Node) {
            if (!needed.add(node.id) || node.id in pinned) return
            node.after.forEach { a -> include(ordered.first { it.id == a }) }
        }
        if (focus.isEmpty()) ordered.forEach(::include)
        else ordered.filter { it.id in focus }.forEach(::include)
        val values = mutableMapOf<String, StepValue>()
        for (node in ordered.filter { it.id in needed }) {
            currentCoroutineContext().ensureActive()
            onStep(node)
            val frozen = pinned[node.id]
            if (frozen != null) {
                values[node.id] = frozen
                record(node, frozen, null)
                continue
            }
            val upstream = node.after.map { values.getValue(it) }
            if (upstream.any { !it.route }) {
                val skipped = StepValue("Omitido por condición anterior.", false)
                values[node.id] = skipped
                record(node, skipped, null)
                continue
            }
            val input = (if (upstream.isEmpty()) request else upstream.joinToString("\n\n") { it.text }).take(20_000)
            try {
                val value = when (node.block) {
                    Block.MODEL -> model(node, input)
                    Block.SEARCH -> StepValue(search((node.instruction + "\n" + input.take(240)).take(480)))
                    Block.CONDITION -> StepValue(input, input.contains(node.instruction, ignoreCase = true))
                    Block.TRANSFORM -> StepValue(applyTransform(node.instruction, input))
                }
                val bounded = value.copy(text = value.text.take(20_000))
                values[node.id] = bounded
                currentCoroutineContext().ensureActive()
                record(node, bounded, null)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                record(node, null, "Falló este paso. Revisa su configuración o las Llaves del entorno.")
                return
            }
        }
    }
}

internal fun requireExactModel(requested: String, returned: String?) {
    require(returned == requested) { "OpenRouter no confirmó el modelo exacto seleccionado." }
}

private data class TransformCommand(val op: String, val find: String = "", val with: String = "")

private fun parseTransform(source: String): List<TransformCommand> {
    if (Transform.values().any { it.name == source }) return listOf(TransformCommand(source))
    val list = JSONArray(source)
    require(list.length() in 1..8)
    return (0 until list.length()).map { i ->
        val item = list.get(i)
        if (item is String) {
            require(Transform.values().any { it.name == item })
            TransformCommand(item)
        } else {
            val obj = list.getJSONObject(i)
            require(obj.getString("op") == "REPLACE")
            val find = obj.getString("find")
            val with = obj.getString("with")
            require(find.isNotEmpty() && find.length <= 120 && with.length <= 120)
            TransformCommand("REPLACE", find, with)
        }
    }
}

internal fun validTransform(source: String): Boolean = runCatching { parseTransform(source) }.isSuccess

internal fun applyTransform(source: String, input: String): String =
    parseTransform(source).fold(input.take(20_000)) { value, step ->
        when (step.op) {
            "TRIM" -> value.trim()
            "UPPERCASE" -> value.uppercase(java.util.Locale.ROOT)
            "LOWERCASE" -> value.lowercase(java.util.Locale.ROOT)
            "NONEMPTY_LINES" -> value.lines().map(String::trim).filter(String::isNotEmpty).joinToString("\n")
            "JSON_TEXT" -> JSONObject().put("text", value).toString()
            "REPLACE" -> value.replace(step.find, step.with)
            else -> error("Transformación no permitida.")
        }.take(20_000)
    }
