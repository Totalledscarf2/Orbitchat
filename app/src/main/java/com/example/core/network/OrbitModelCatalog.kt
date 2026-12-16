package com.example.core.network

import android.os.SystemClock
import com.example.core.ai.DEFAULT_GEMINI_TEXT_MODEL
import com.example.core.ai.GeminiAiService
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.local.CachedAiModelDao
import com.example.core.local.CachedAiModelEntity
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CatalogRefreshResult(val message: String)

private fun geminiDescriptor(id: String, name: String, description: String, ctx: Int, multimodal: Boolean) =
    AiModelDescriptor(
        id = id, name = name, provider = "firebase_ai", description = description, contextLength = ctx,
        promptPricePerMillion = 0.0, completionPricePerMillion = 0.0,
        supportsVision = multimodal, supportsFiles = multimodal, supportsTools = false,
        modalityLabel = if (multimodal) "text+image+file->text" else "text->text"
    )

// Firebase AI Logic's documented general-use, named models; Developer API keys are listed separately.
val firebaseGeminiModels: List<AiModelDescriptor> = listOf(
    geminiDescriptor(DEFAULT_GEMINI_TEXT_MODEL, "Gemini 4 Hydrogen", "Gemini multimodal para chat, código y JSON.", 1_000_000, true),
    geminiDescriptor("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Gemini ligero de baja latencia.", 1_000_000, true),
    geminiDescriptor("gemini-3.8-flash", "Gemini 3.8 Flash", "Gemini Flash multimodal.", 1_000_000, true)
)

class OrbitModelCatalog(
    private val gemini: GeminiAiService,
    private val openRouter: OpenRouterClient,
    private val dao: CachedAiModelDao
) {
    private data class GoogleCatalog(val keyFingerprint: String, val entries: List<AiModelDescriptor>)
    private val google = MutableStateFlow<GoogleCatalog?>(null)
    private val lock = Mutex()
    private var refreshAtMs = -10_000L
    private var lastResult: CatalogRefreshResult? = null
    private var lastNetworkKey = ""

    val models: Flow<List<AiModelDescriptor>> = combine(google, dao.observeAll(), SecretsConfig.statusFlow) { snapshot, rows, _ ->
        val key = SecretsConfig.geminiApiKey
        val googleChoices = when {
            key.isNotBlank() -> snapshot?.takeIf { it.keyFingerprint == fingerprint(key) }?.entries.orEmpty()
            OrbitFirebaseBootstrap.isDefaultFirebaseAppReady() -> firebaseGeminiModels
            else -> emptyList()
        }
        googleChoices + rows.filter { it.provider == "openrouter" }.map {
            AiModelDescriptor(
                id = it.id, name = it.name, provider = it.provider, description = it.description,
                contextLength = it.contextLength, promptPricePerMillion = it.promptPricePerMillion,
                completionPricePerMillion = it.completionPricePerMillion, supportsVision = it.supportsVision,
                supportsFiles = it.supportsFiles, supportsTools = it.supportsTools, modalityLabel = it.modalityLabel
            )
        }
    }

    suspend fun refresh(): CatalogRefreshResult = lock.withLock {
        val key = SecretsConfig.geminiApiKey
        val marker = fingerprint(key)
        val networkMarker = marker + ":" + fingerprint(SecretsConfig.openRouterApiKey)
        if (lastNetworkKey == networkMarker && SystemClock.elapsedRealtime() - refreshAtMs < 4000L) {
            lastResult?.let { return@withLock it }
        }
        if (google.value?.keyFingerprint != marker) google.value = null

        val message = coroutineScope {
            val googleResult = async {
                when {
                    key.isNotBlank() -> catalogResult {
                        val discovered = gemini.listUserGeminiModels().map { entry ->
                            val known = firebaseGeminiModels.firstOrNull { it.id == entry.id }
                            if (known != null) known.copy(
                                name = entry.name.ifBlank { known.name },
                                description = entry.description.ifBlank { known.description },
                                contextLength = entry.contextLength.takeIf { it > 0 } ?: known.contextLength
                            ) else geminiDescriptor(entry.id, entry.name, entry.description, entry.contextLength, false)
                        }
                        require(discovered.isNotEmpty()) { "La clave de Gemini no mostró modelos de chat disponibles." }
                        if (SecretsConfig.geminiApiKey == key) google.value = GoogleCatalog(marker, discovered)
                        "Google: ${discovered.size}"
                    }
                    OrbitFirebaseBootstrap.isDefaultFirebaseAppReady() -> "Gemini por Firebase: ${firebaseGeminiModels.size}"
                    else -> "Gemini: configura una clave en Llaves."
                }
            }
            val routerResult = async {
                catalogResult {
                    val listed = openRouter.fetchLiveModels()
                    require(listed.isNotEmpty()) { "OpenRouter devolvió un catálogo vacío; se conservó el anterior." }
                    val now = System.currentTimeMillis()
                    dao.replaceProvider("openrouter", listed.map { model ->
                        CachedAiModelEntity(
                            id = model.id, name = model.name, provider = model.provider, description = model.description,
                            contextLength = model.contextLength, promptPricePerMillion = model.promptPricePerMillion,
                            completionPricePerMillion = model.completionPricePerMillion, supportsVision = model.supportsVision,
                            supportsFiles = model.supportsFiles, supportsTools = model.supportsTools,
                            modalityLabel = model.modalityLabel, updatedAtMs = now
                        )
                    })
                    "OpenRouter: ${listed.size}"
                }
            }
            listOf(googleResult.await(), routerResult.await()).joinToString(" · ")
        }
        CatalogRefreshResult(message).also {
            lastResult = it
            refreshAtMs = SystemClock.elapsedRealtime()
            lastNetworkKey = networkMarker
        }
    }

    private suspend fun catalogResult(block: suspend () -> String): String =
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            e.localizedMessage?.take(170) ?: "No se pudo actualizar el catálogo."
        }

    private fun fingerprint(key: String): String = if (key.isBlank()) "" else
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8)).joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
}
