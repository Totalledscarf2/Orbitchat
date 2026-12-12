package com.example.core.ai

import android.util.Log
import com.example.core.firebase.OrbitFirestoreRepository
import com.example.core.local.AutoMemoryAction
import com.example.core.local.AutoMemoryMutation
import com.example.core.local.MemoryCategory
import com.example.core.local.SmartMemoryConfig
import com.example.core.local.SmartMemoryEntry
import com.example.core.local.SmartMemoryLocalStore
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

data class SmartMemoryUpdateEvent(
    val id: Long = System.currentTimeMillis(),
    val addedContents: List<String> = emptyList(),
    val updatedContents: List<String> = emptyList(),
    val deletedCount: Int = 0
) {
    val hasChanges: Boolean
        get() = addedContents.isNotEmpty() || updatedContents.isNotEmpty() || deletedCount > 0

    val headline: String
        get() = when {
            addedContents.isNotEmpty() -> "Memoria guardada: ${addedContents.first()}"
            updatedContents.isNotEmpty() -> "Memoria actualizada: ${updatedContents.first()}"
            deletedCount > 0 -> if (deletedCount == 1) "Recuerdo eliminado de la memoria" else "$deletedCount recuerdos eliminados"
            else -> ""
        }
}

object SmartMemoryEngine {
    private const val TAG = "SmartMemoryEngine"

    private val trivialOnlyRegex = Regex(
        "^(hola|hi|hey|buenas|gracias|ok|okay|vale|listo|si|sí|no|genial|perfecto|claro|jaja+|xd+|bye|adios|adiós)[!?.\\s]*$",
        RegexOption.IGNORE_CASE
    )

    private val memorySignalKeywords = listOf(
        "soy", "me llamo", "mi nombre", "trabajo", "estudio", "vivo", "tengo",
        "prefiero", "me gusta", "no me gusta", "odio", "amo", "siempre", "nunca",
        "mi proyecto", "mi app", "estoy haciendo", "quiero lograr", "mi objetivo",
        "háblame", "responde", "recuerda", "memoriza", "olvida", "borra", "ya no",
        "uso ", "utilizo", "lenguaje", "android", "kotlin", "diseño", "estética"
    )

    fun composeSystemPrompt(
        basePrompt: String,
        config: SmartMemoryConfig,
        memories: List<SmartMemoryEntry>,
        isSingulus: Boolean = false
    ): String = buildString {
        appendLine(basePrompt.trim())

        val shouldApplyGlobalPrompt = config.globalPromptEnabled &&
            config.globalPrompt.isNotBlank() &&
            (!isSingulus || config.applyGlobalPromptToSingulus)

        if (shouldApplyGlobalPrompt) {
            appendLine()
            appendLine("INSTRUCCIONES GLOBALES DEL USUARIO (APLICAR SIEMPRE CON ALTA PRIORIDAD):")
            appendLine(config.globalPrompt.trim())
        }

        if (!isSingulus && config.useMemoryInConversations && memories.isNotEmpty()) {
            val selected = memories
                .sortedWith(
                    compareByDescending<SmartMemoryEntry> { it.pinned }
                        .thenByDescending { it.importance }
                        .thenByDescending { it.updatedAtMillis }
                )
                .take(28)

            appendLine()
            appendLine("MEMORIA INTELIGENTE DEL USUARIO (úsalas de forma natural para personalizar tus respuestas; no digas 'según mi base de datos' salvo que el usuario te pregunte qué recuerdas):")
            var budget = 0
            for (mem in selected) {
                val line = "- [${mem.category.label}] ${mem.content}"
                if (budget + line.length > 2200) break
                appendLine(line)
                budget += line.length + 1
            }
        }
    }.trim()

    fun shouldAnalyzeTurn(userMessage: String): Boolean {
        val clean = userMessage.trim()
        if (clean.length < 10) return false
        if (trivialOnlyRegex.matches(clean)) return false
        val lower = clean.lowercase()
        if (memorySignalKeywords.any { lower.contains(it) }) return true
        return clean.length >= 22
    }

    suspend fun analyzeAndPersistTurn(
        geminiAi: GeminiAiService,
        memoryStore: SmartMemoryLocalStore,
        userMessage: String,
        assistantReply: String,
        sourceLabel: String = "Auto · Chat",
        firestoreRepo: OrbitFirestoreRepository? = null,
        userId: String? = null
    ): SmartMemoryUpdateEvent? {
        val config = memoryStore.getCurrentConfig()
        if (!config.autoMemoryEnabled || !shouldAnalyzeTurn(userMessage)) return null

        val existing = memoryStore.getCurrentMemories()
        val existingBlock = if (existing.isEmpty()) {
            "(sin memorias guardadas todavía)"
        } else {
            existing.take(45).joinToString("\n") { m ->
                "- id=\"${m.id}\" | cat=${m.category.name} | imp=${m.importance} | text=\"${m.content}\""
            }
        }

        val schema = Schema.obj(
            properties = mapOf(
                "operations" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "action" to Schema.string(),
                            "targetId" to Schema.string(),
                            "content" to Schema.string(),
                            "category" to Schema.string(),
                            "importance" to Schema.integer()
                        )
                    )
                )
            )
        )

        val extractionPrompt = """
            Eres el módulo de Memoria Inteligente de ORBIT (estilo ChatGPT Memory).
            Tu trabajo es detectar AUTOMÁTICAMENTE hechos duraderos sobre el usuario sin que el usuario tenga que decir "guarda esto".

            MEMORIAS ACTUALES DEL USUARIO:
            $existingBlock

            ÚLTIMO INTERCAMBIO:
            Usuario: ${userMessage.take(1200)}
            Asistente: ${assistantReply.take(700)}

            REGLAS ESTRICTAS:
            1. Extrae SOLO información útil a largo plazo sobre el usuario:
               - PROFILE: nombre, rol, profesión, edad, ubicación, idioma, herramientas habituales.
               - PREFERENCE: gustos, disgustos, frameworks, formatos preferidos, hobbies, marcas, música.
               - PROJECT: apps, negocios, estudios o proyectos activos en los que trabaja.
               - STYLE: cómo quiere que le hablen o respondan (ej. "Prefiere respuestas directas", "Prefiere código en Kotlin").
               - GOAL: metas o planes a mediano/largo plazo.
               - FACT: contexto personal o restricciones relevantes (ej. equipo que usa, limitaciones, horarios).
            2. NO guardes preguntas puntuales sin contexto personal ("¿qué es Kotlin?", "haz un poema"), chistes pasajeros ni suposiciones.
            3. Si el mensaje contradice, actualiza o amplía una memoria existente en la lista, usa action="UPDATE" con el targetId exacto de esa memoria.
            4. Si el usuario pide olvidar o dejar de considerar un dato guardado, usa action="DELETE" con ese targetId.
            5. Si es información nueva duradera que no está en la lista, usa action="ADD" con targetId="".
            6. Redacta cada `content` como una frase atómica, clara y breve en tercera persona o descriptiva (máx. 130 caracteres), en el idioma del usuario.
            7. `importance` debe ser un entero del 1 al 5 (5 = muy central o explícito, 3 = preferencia útil).
            8. Si NO hay nada duradero que guardar, actualizar ni borrar, devuelve `operations: []`.
        """.trimIndent()

        return try {
            val rawJson = geminiAi.generateStructuredJson(
                prompt = extractionPrompt,
                schema = schema,
                systemPrompt = "Extrae memoria de usuario en JSON estricto. Sé conservador contra ruido y evita duplicados.",
                maxTokens = 1024
            )
            val arr = JSONObject(rawJson).optJSONArray("operations") ?: return null
            if (arr.length() == 0) return null

            val mutations = mutableListOf<AutoMemoryMutation>()
            var deletedCount = 0
            val addedContents = mutableListOf<String>()
            val updatedContents = mutableListOf<String>()

            for (i in 0 until arr.length().coerceAtMost(5)) {
                val o = arr.optJSONObject(i) ?: continue
                val actionRaw = o.optString("action").trim().uppercase()
                val targetId = o.optString("targetId").trim()
                val content = o.optString("content").trim()
                val category = MemoryCategory.fromString(o.optString("category"))
                val importance = o.optInt("importance", 3).coerceIn(1, 5)

                when (actionRaw) {
                    "DELETE" -> {
                        if (targetId.isNotBlank() && existing.any { it.id == targetId }) {
                            mutations.add(AutoMemoryMutation(action = AutoMemoryAction.DELETE, targetId = targetId))
                            deletedCount++
                        }
                    }

                    "UPDATE" -> {
                        if (content.isNotBlank()) {
                            mutations.add(
                                AutoMemoryMutation(
                                    action = AutoMemoryAction.UPDATE,
                                    targetId = targetId,
                                    content = content,
                                    category = category,
                                    importance = importance,
                                    source = sourceLabel
                                )
                            )
                            updatedContents.add(content)
                        }
                    }

                    "ADD" -> {
                        if (content.isNotBlank()) {
                            mutations.add(
                                AutoMemoryMutation(
                                    action = AutoMemoryAction.ADD,
                                    targetId = "",
                                    content = content,
                                    category = category,
                                    importance = importance,
                                    source = sourceLabel
                                )
                            )
                            addedContents.add(content)
                        }
                    }
                }
            }

            if (mutations.isEmpty()) return null
            val changedEntries = memoryStore.applyOperations(mutations)
            if (!userId.isNullOrBlank() && firestoreRepo != null) {
                changedEntries.forEach { entry ->
                    firestoreRepo.saveSmartMemory(entry)
                }
                mutations
                    .filter { it.action == AutoMemoryAction.DELETE && it.targetId.isNotBlank() }
                    .forEach { del -> firestoreRepo.deleteSmartMemory(del.targetId) }
            }

            SmartMemoryUpdateEvent(
                addedContents = addedContents,
                updatedContents = updatedContents,
                deletedCount = deletedCount
            ).takeIf { it.hasChanges }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Background smart memory extraction skipped: ${e.message}")
            null
        }
    }

    suspend fun extractIsolatedSingulusFacts(
        geminiAi: GeminiAiService,
        identityName: String,
        existingMemories: List<String>,
        userMessage: String,
        personaReply: String
    ): List<Pair<String, Int>> {
        if (!shouldAnalyzeTurn(userMessage)) return emptyList()
        val existingBlock = if (existingMemories.isEmpty()) "(ninguno)" else existingMemories.takeLast(20).joinToString("\n") { "- $it" }

        val schema = Schema.obj(
            properties = mapOf(
                "facts" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "content" to Schema.string(),
                            "importance" to Schema.integer()
                        )
                    )
                )
            )
        )

        val prompt = """
            Extrae únicamente hechos duraderos que el usuario compartió con la identidad "$identityName" en Singulus para su memoria individual aislada.
            Recuerdos ya guardados en $identityName:
            $existingBlock

            Mensaje del usuario: ${userMessage.take(800)}
            Respuesta de $identityName: ${personaReply.take(500)}

            Devuelve máximo 2 hechos nuevos y breves no repetidos en la lista anterior. Si no hay hechos relevantes nuevos, devuelve `facts: []`.
        """.trimIndent()

        return try {
            val json = geminiAi.generateStructuredJson(
                prompt = prompt,
                schema = schema,
                systemPrompt = "Extrae recuerdos aislados de conversación en JSON.",
                maxTokens = 512
            )
            val arr = JSONObject(json).optJSONArray("facts") ?: return emptyList()
            (0 until arr.length().coerceAtMost(2)).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val content = o.optString("content").trim().take(160)
                if (content.isBlank()) null else content to o.optInt("importance", 3).coerceIn(1, 5)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
}
