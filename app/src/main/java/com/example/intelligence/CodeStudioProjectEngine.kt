package com.example.intelligence

import com.example.core.local.CodeProjectFiles
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal data class CodeFileOperation(val action: String, val path: String, val content: String? = null) {
    fun json() = JSONObject().put("action", action).put("path", path).apply { content?.let { put("content", it) } }
}

internal data class CodeProposal(
    val baseHash: String,
    val title: String,
    val summary: String,
    val plan: List<String>,
    val operations: List<CodeFileOperation>,
    val requestedModel: String = "",
    val resolvedModel: String? = null,
    val tokens: Long? = null,
    val tokensEstimated: Boolean = false,
    val cost: Double? = null,
    val elapsed: Long? = null,
    val prompt: String = ""
) {
    fun encode(): String = JSONObject().put("baseHash", baseHash).put("title", title).put("summary", summary)
        .put("plan", JSONArray(plan)).put("operations", JSONArray(operations.map { it.json() }))
        .put("requestedModel", requestedModel).put("resolvedModel", resolvedModel).put("tokens", tokens)
        .put("tokensEstimated", tokensEstimated).put("cost", cost).put("elapsed", elapsed).put("prompt", prompt).toString()

    companion object {
        // Parse one complete model response, not a substring of partial output.
        fun parse(raw: String, base: Map<String, String>, fallbackTitle: String): CodeProposal {
            val trimmed = raw.trim()
            val jsonText = if (trimmed.startsWith("```json") && trimmed.endsWith("```"))
                trimmed.removePrefix("```json").removeSuffix("```").trim()
            else trimmed
            require(jsonText.startsWith("{") && jsonText.endsWith("}")) { "Respuesta incompleta: se esperaba JSON con operaciones." }
            val tokener = JSONTokener(jsonText)
            val obj = tokener.nextValue() as? JSONObject ?: error("Respuesta JSON inválida.")
            require(tokener.nextClean() == '\u0000') { "Contenido extra después del JSON." }
            val result = fields(obj, CodeProjectFiles.snapshotHash(base), fallbackTitle)
            apply(base, result, result.operations.map { it.path }.toSet())
            return result
        }

        fun decode(raw: String): CodeProposal {
            val obj = JSONObject(raw)
            return fields(obj, obj.getString("baseHash"), obj.getString("title")).copy(
                requestedModel = obj.optString("requestedModel"),
                resolvedModel = obj.optString("resolvedModel").takeIf { it.isNotBlank() },
                tokens = obj.optLong("tokens").takeIf { obj.has("tokens") && !obj.isNull("tokens") },
                tokensEstimated = obj.optBoolean("tokensEstimated"),
                cost = obj.optDouble("cost").takeIf { it.isFinite() },
                elapsed = obj.optLong("elapsed").takeIf { obj.has("elapsed") && !obj.isNull("elapsed") },
                prompt = obj.optString("prompt")
            )
        }

        private fun fields(obj: JSONObject, baseHash: String, fallback: String): CodeProposal {
            val operations = obj.getJSONArray("operations")
            require(operations.length() <= CodeProjectFiles.MAX_FILES * 2)
            val paths = mutableSetOf<String>()
            val parsed = (0 until operations.length()).map { i ->
                val op = operations.getJSONObject(i)
                val action = op.getString("action")
                val path = CodeProjectFiles.validatePath(op.getString("path"))
                require(paths.add(path.lowercase())) { "Operación duplicada: $path" }
                require(action in setOf("create", "update", "delete")) { "Acción inválida: $action" }
                val content = if (action == "delete") null else op.get("content").let {
                    require(it is String) { "Contenido inválido en $path" }; it
                }
                CodeFileOperation(action, path, content)
            }
            val arr = obj.optJSONArray("plan") ?: JSONArray()
            require(arr.length() <= 30)
            val plan = (0 until arr.length()).map { arr.getString(it).take(500) }
            val summary = obj.getString("summary")
            require(summary.isNotBlank() && summary.length <= 8000) { "Resumen faltante o demasiado largo." }
            return CodeProposal(baseHash, obj.optString("title", fallback).take(48).ifBlank { fallback }, summary, plan, parsed)
        }

        fun apply(base: Map<String, String>, proposal: CodeProposal, selected: Set<String>): Map<String, String> {
            require(CodeProjectFiles.snapshotHash(base) == proposal.baseHash) { "La propuesta está obsoleta. Genera una nueva." }
            require(selected.all { path -> proposal.operations.any { it.path == path } })
            val files = base.toMutableMap()
            for (op in proposal.operations.filter { it.path in selected }) {
                CodeProjectFiles.validatePath(op.path)
                when (op.action) {
                    "create" -> { require(op.path !in files) { "Ya existe ${op.path}" }; files[op.path] = checkNotNull(op.content) }
                    "update" -> { require(op.path in files) { "No existe ${op.path}" }; files[op.path] = checkNotNull(op.content) }
                    "delete" -> { require(op.path != CodeProjectFiles.ENTRY && op.path in files) { "No se puede eliminar ${op.path}" }; files.remove(op.path) }
                    else -> error("Operación inválida.")
                }
            }
            CodeProjectFiles.validate(files)
            require(isCompleteCodeStudioHtml(files.getValue(CodeProjectFiles.ENTRY))) { "index.html debe ser un documento HTML completo." }
            return files.toMap()
        }
    }
}

/** Small line-oriented unified diff with context; avoids quadratic work on large files. */
internal fun codeStudioDiff(old: String?, new: String?): String {
    val a = old?.lines().orEmpty()
    val b = new?.lines().orEmpty()
    if (a == b) return "Sin modificaciones"
    val first = (0 until minOf(a.size, b.size)).firstOrNull { a[it] != b[it] } ?: minOf(a.size, b.size)
    var suffix = 0
    while (suffix < minOf(a.size, b.size) - first && a[a.lastIndex - suffix] == b[b.lastIndex - suffix]) suffix++
    val start = (first - 3).coerceAtLeast(0)
    val endA = a.size - suffix
    val endB = b.size - suffix
    return buildString {
        appendLine("@@ -${start + 1},${endA - start + minOf(3, suffix)} +${start + 1},${endB - start + minOf(3, suffix)} @@")
        a.subList(start, first).forEach { appendLine(" $it") }
        a.subList(first, endA).forEach { appendLine("-$it") }
        b.subList(first, endB).forEach { appendLine("+$it") }
        a.subList(endA, endA + minOf(3, suffix)).forEach { appendLine(" $it") }
    }
}

internal data class CodeDiagnostic(val path: String, val line: Int, val message: String)

internal fun diagnoseCodeProject(files: Map<String, String>): List<CodeDiagnostic> = buildList {
    if (!isCompleteCodeStudioHtml(files[CodeProjectFiles.ENTRY].orEmpty()))
        add(CodeDiagnostic(CodeProjectFiles.ENTRY, 1, "Documento HTML incompleto."))
    for ((path, text) in files) {
        if (path.endsWith(".json", true)) {
            if (runCatching {
                val tokener = JSONTokener(text)
                tokener.nextValue()
                require(tokener.nextClean() == '\u0000')
            }.isFailure) add(CodeDiagnostic(path, 1, "JSON no válido."))
        }
        if (path.endsWith(".html", true) || path.endsWith(".css", true)) {
            val refs = Regex("""(?i)(?:src|href)\s*=\s*["']([^"']+)["']|url\(\s*["']?([^"')]+)["']?\s*\)""")
            for (match in refs.findAll(text)) {
                if (size >= 100) break
                val target = match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
                if (target.startsWith("#") || target.startsWith("data:") || target.isEmpty()) continue
                val line = text.take(match.range.first).count { it == '\n' } + 1
                if (target.contains("://") || target.startsWith("//")) {
                    add(CodeDiagnostic(path, line, "Recurso externo bloqueado: ${target.take(120)}"))
                } else {
                    val raw = target.substringBefore('?').substringBefore('#')
                    val resolved = if (raw.startsWith("/")) raw.drop(1) else path.substringBeforeLast('/', "").let { if (it.isEmpty()) raw else "$it/$raw" }
                    if (resolved !in files && resolved.isNotEmpty() && !resolved.startsWith("../"))
                        add(CodeDiagnostic(path, line, "Recurso local no encontrado: ${target.take(120)}"))
                }
            }
        }
    }
}

internal fun codeStudioViewportHtml(html: String, width: Int): String {
    require(width in setOf(390, 768, 1280))
    val viewport = "<meta name=\"viewport\" content=\"width=$width\">"
    val existing = Regex("""(?is)<meta\b[^>]*\bname\s*=\s*["']?viewport["']?[^>]*>""")
    if (existing.containsMatchIn(html)) return existing.replaceFirst(html, viewport)
    val head = Regex("(?is)<head(?:\\s[^>]*)?>").find(html)
    return if (head != null) html.substring(0, head.range.last + 1) + viewport + html.substring(head.range.last + 1)
    else Regex("(?is)<html(?:\\s[^>]*)?>").find(html)?.let {
        html.substring(0, it.range.last + 1) + "<head>$viewport</head>" + html.substring(it.range.last + 1)
    } ?: html
}
