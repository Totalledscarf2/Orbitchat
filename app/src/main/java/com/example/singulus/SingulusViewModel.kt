package com.example.singulus

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.ai.SmartMemoryEngine
import com.example.core.firebase.SingulusIdentity
import com.example.core.firebase.SingulusMemory
import com.example.core.local.SmartMemoryConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class SingulusUiState(
    val selectedIdentityId: String? = null,
    val isSaving: Boolean = false,
    val isGeneratingPortrait: Boolean = false,
    val isChatGenerating: Boolean = false,
    val streamingReply: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastAutoMemoryNote: String? = null
)

class SingulusViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(SingulusUiState())
    val uiState: StateFlow<SingulusUiState> = _uiState.asStateFlow()

    private var chatJob: Job? = null

    val identities: StateFlow<List<SingulusIdentity>> = (
        if (currentUserId.isNullOrBlank()) container.singulusStore.identitiesFlow
        else container.firestoreRepo.observeIdentities(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartMemoryConfig: StateFlow<SmartMemoryConfig> =
        container.memoryStore.configFlow
            .catch { emit(SmartMemoryConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SmartMemoryConfig())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedIdentityMemories: StateFlow<List<SingulusMemory>> = _uiState
        .map { it.selectedIdentityId }
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else if (currentUserId.isNullOrBlank()) {
                container.singulusStore.allMemoriesFlow.map { list ->
                    list.filter { it.identityId == id }
                }
            } else {
                container.firestoreRepo.observeIdentityMemories(currentUserId, id)
                    .catch { err ->
                        if (err is CancellationException && extractFirestore(err) == null) throw err
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private fun extractFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()

    fun selectIdentity(identityId: String?) {
        _uiState.update { it.copy(selectedIdentityId = identityId, streamingReply = "", errorMessage = null, lastAutoMemoryNote = null) }
    }

    fun setApplyGlobalPromptToSingulus(apply: Boolean) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateConfig { it.copy(applyGlobalPromptToSingulus = apply) }
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemoryConfig(updated)
            }
        }
    }

    fun saveIdentity(identity: SingulusIdentity) {
        if (identity.name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "El nombre de la identidad es obligatorio.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            if (currentUserId.isNullOrBlank()) {
                val id = container.singulusStore.upsertIdentity(identity)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        selectedIdentityId = id,
                        statusMessage = "Identidad '${identity.name}' guardada localmente en Mi Singulus."
                    )
                }
                return@launch
            }
            val res = container.firestoreRepo.saveIdentity(identity)
            if (res.isSuccess) {
                val id = res.getOrThrow()
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        selectedIdentityId = id,
                        statusMessage = "Identidad '${identity.name}' guardada en Mi Singulus."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar la identidad."
                    )
                }
            }
        }
    }

    fun deleteIdentity(identityId: String) {
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.deleteIdentity(identityId)
            } else {
                container.firestoreRepo.deleteIdentity(identityId)
            }
            if (_uiState.value.selectedIdentityId == identityId) {
                _uiState.update { it.copy(selectedIdentityId = null) }
            }
        }
    }

    fun generatePortrait(identity: SingulusIdentity, referenceBitmap: Bitmap?) {
        if (identity.name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Asigna un nombre a la identidad antes de generar su retrato.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingPortrait = true,
                    errorMessage = null,
                    statusMessage = "Generando retrato en Appearance Studio (Nano Banana 2.1, 30–60s)..."
                )
            }
            try {
                val prompt = buildString {
                    append("Editorial studio portrait of an artificial character named ${identity.name}, ")
                    append("${identity.archetype}. ")
                    if (identity.appearanceDescription.isNotBlank()) append("${identity.appearanceDescription}. ")
                    if (identity.hairStyle.isNotBlank()) append("Hair: ${identity.hairStyle}. ")
                    if (identity.facialFeatures.isNotBlank()) append("Features: ${identity.facialFeatures}. ")
                    if (identity.clothingStyle.isNotBlank()) append("Clothing: ${identity.clothingStyle}. ")
                    if (identity.expression.isNotBlank()) append("Expression: ${identity.expression}. ")
                    append("Cohesive artistic lighting, clean background, no text, clearly stylized digital character.")
                }
                val bmp = container.geminiAi.generatePortraitImage(prompt, referenceBitmap)
                val b64 = container.geminiAi.bitmapToCompressedBase64(bmp, maxDimension = 512, quality = 78)
                val updated = identity.copy(portraitBase64 = b64)
                if (currentUserId.isNullOrBlank()) {
                    val savedId = container.singulusStore.upsertIdentity(updated)
                    _uiState.update {
                        it.copy(
                            isGeneratingPortrait = false,
                            selectedIdentityId = savedId,
                            statusMessage = "Retrato generado y guardado localmente con consistencia visual."
                        )
                    }
                } else {
                    val saveRes = container.firestoreRepo.saveIdentity(updated)
                    if (saveRes.isSuccess) {
                        _uiState.update {
                            it.copy(
                                isGeneratingPortrait = false,
                                selectedIdentityId = saveRes.getOrThrow(),
                                statusMessage = "Retrato generado y guardado con consistencia visual."
                            )
                        }
                    } else {
                        throw saveRes.exceptionOrNull() ?: IllegalStateException("Error al guardar retrato.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SingulusVM", "Portrait generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingPortrait = false,
                        statusMessage = null,
                        errorMessage = e.localizedMessage ?: "Error al generar retrato."
                    )
                }
            }
        }
    }

    fun addIsolatedMemory(identityId: String, content: String, importance: Int = 3) {
        val clean = content.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.addMemory(
                    identityId = identityId,
                    kind = "memory",
                    content = clean,
                    importance = importance.toLong()
                )
            } else {
                container.firestoreRepo.addIdentityMemory(
                    identityId = identityId,
                    kind = "memory",
                    content = clean,
                    importance = importance.toLong()
                )
            }
        }
    }

    fun updateIsolatedMemory(identityId: String, memoryId: String, newContent: String, importance: Int) {
        val clean = newContent.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.updateMemoryContent(memoryId, clean, importance.toLong())
            } else {
                container.firestoreRepo.updateIdentityMemory(identityId, memoryId, clean, importance.toLong())
            }
        }
    }

    fun clearIdentityChat(identityId: String) {
        chatJob?.cancel()
        chatJob = null
        _uiState.update { it.copy(isChatGenerating = false, streamingReply = "") }
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.clearChatHistory(identityId)
            } else {
                container.firestoreRepo.clearIdentityChatHistory(identityId)
            }
            _uiState.update { it.copy(statusMessage = "Conversación limpiada. Las memorias aisladas se mantienen intactas.") }
        }
    }

    fun deleteMemory(identityId: String, memoryId: String) {
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.deleteMemory(memoryId)
            } else {
                container.firestoreRepo.deleteIdentityMemory(identityId, memoryId)
            }
        }
    }

    fun stopChatGeneration(identityId: String) {
        val partial = _uiState.value.streamingReply.trim()
        chatJob?.cancel()
        chatJob = null
        _uiState.update { it.copy(isChatGenerating = false, streamingReply = "") }
        if (partial.isNotBlank() && identityId.isNotBlank()) {
            val stoppedContent = "$partial\n\n_(Respuesta detenida)_"
            viewModelScope.launch {
                if (currentUserId.isNullOrBlank()) {
                    container.singulusStore.addMemory(identityId, "chat_persona", stoppedContent, 3L)
                } else {
                    container.firestoreRepo.addIdentityMemory(identityId, "chat_persona", stoppedContent, 3L)
                }
            }
        }
    }

    fun regenerateLastReply(identity: SingulusIdentity) {
        if (_uiState.value.isChatGenerating || identity.id.isBlank()) return
        val currentMemories = selectedIdentityMemories.value
        val chatEntries = currentMemories.filter { it.kind == "chat_user" || it.kind == "chat_persona" }
        val lastUser = chatEntries.lastOrNull { it.kind == "chat_user" } ?: return
        val lastPersonaToReplace = chatEntries.lastOrNull()?.takeIf { it.kind == "chat_persona" && it.id.isNotBlank() }
        val coreMemories = currentMemories.filter { it.kind == "memory" }.takeLast(12)
        val trimmedHistory = (if (lastPersonaToReplace != null) chatEntries.dropLast(1) else chatEntries)
            .takeLast(16)
            .map { (if (it.kind == "chat_user") "user" else "assistant") to it.content }

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _uiState.update { it.copy(isChatGenerating = true, streamingReply = "", errorMessage = null) }
            if (lastPersonaToReplace != null) {
                if (currentUserId.isNullOrBlank()) {
                    container.singulusStore.deleteMemory(lastPersonaToReplace.id)
                } else {
                    container.firestoreRepo.deleteIdentityMemory(identity.id, lastPersonaToReplace.id)
                }
            }
            executeIdentityReply(
                identity = identity,
                cleanUserMessage = lastUser.content,
                coreMemories = coreMemories,
                chatHistory = trimmedHistory
            )
        }
    }

    fun sendMessageToIdentity(identity: SingulusIdentity, userMessage: String) {
        val clean = userMessage.trim()
        if (clean.isBlank() || _uiState.value.isChatGenerating || identity.id.isBlank()) return

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _uiState.update { it.copy(isChatGenerating = true, streamingReply = "", errorMessage = null) }
            try {
                // Strictly read ONLY this identity's isolated memories & conversation history
                val currentMemories = selectedIdentityMemories.value
                val coreMemories = currentMemories.filter { it.kind == "memory" }.takeLast(12)
                val chatHistory = currentMemories
                    .filter { it.kind == "chat_user" || it.kind == "chat_persona" }
                    .takeLast(16)
                    .map { (if (it.kind == "chat_user") "user" else "assistant") to it.content }

                if (currentUserId.isNullOrBlank()) {
                    container.singulusStore.addMemory(
                        identityId = identity.id,
                        kind = "chat_user",
                        content = clean,
                        importance = 3L
                    )
                } else {
                    container.firestoreRepo.addIdentityMemory(
                        identityId = identity.id,
                        kind = "chat_user",
                        content = clean,
                        importance = 3L
                    ).getOrThrow()
                }

                executeIdentityReply(
                    identity = identity,
                    cleanUserMessage = clean,
                    coreMemories = coreMemories,
                    chatHistory = chatHistory
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SingulusVM", "Identity chat setup failed", e)
                _uiState.update {
                    it.copy(
                        isChatGenerating = false,
                        streamingReply = "",
                        errorMessage = e.localizedMessage ?: "Error en conversación con ${identity.name}."
                    )
                }
            }
        }
    }

    suspend fun loadPosterModels() = container.openRouterClient.fetchLiveModels()

    private suspend fun executeIdentityReply(
        identity: SingulusIdentity,
        cleanUserMessage: String,
        coreMemories: List<SingulusMemory>,
        chatHistory: List<Pair<String, String>>
    ) {
        try {
            val baseSystemPrompt = buildString {
                appendLine("Eres ${identity.name}, una identidad artificial creada en ORBIT Singulus.")
                appendLine("TRANSPARENCIA OBLIGATORIA: Si se te pregunta si eres humana o real, o cuando sea pertinente, comunica con naturalidad que eres una identidad artificial de Singulus. Nunca suplantes a personas reales.")
                appendLine("Arquetipo: ${identity.archetype}")
                if (identity.bio.isNotBlank()) appendLine("Biografía: ${identity.bio}")
                if (identity.backstory.isNotBlank()) appendLine("Trasfondo: ${identity.backstory}")
                if (identity.traits.isNotEmpty()) appendLine("Rasgos: ${identity.traits.joinToString(", ")}")
                if (identity.temperament.isNotBlank()) appendLine("Temperamento: ${identity.temperament}")
                if (identity.humorStyle.isNotBlank()) appendLine("Humor: ${identity.humorStyle}")
                if (identity.values.isNotBlank()) appendLine("Valores: ${identity.values}")
                if (identity.interests.isNotBlank()) appendLine("Intereses: ${identity.interests}")
                if (identity.communicationStyle.isNotBlank()) appendLine("Estilo comunicativo: ${identity.communicationStyle}")
                if (identity.vocabularyStyle.isNotBlank()) appendLine("Vocabulario: ${identity.vocabularyStyle}")
                appendLine("Idioma principal: ${identity.language}")
                if (identity.goals.isNotBlank()) appendLine("Objetivos: ${identity.goals}")
                if (identity.boundaries.isNotBlank()) appendLine("Límites del usuario: ${identity.boundaries}")
                if (coreMemories.isNotEmpty()) {
                    appendLine("\nMEMORIAS INDIVIDUALES AISLADAS DE ${identity.name.uppercase()}:")
                    coreMemories.forEach { m -> appendLine("- [Importancia ${m.importance}] ${m.content}") }
                }
            }

            val memConfig = container.memoryStore.getCurrentConfig()
            val systemPrompt = SmartMemoryEngine.composeSystemPrompt(
                basePrompt = baseSystemPrompt,
                config = memConfig,
                memories = emptyList(),
                isSingulus = true
            )

            var finalReply = ""
            if (identity.openRouterModelId.isNotBlank()) {
                val result = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                    model = container.openRouterClient.resolveTextModel(identity.openRouterModelId),
                    history = chatHistory, userPrompt = cleanUserMessage, attachedBitmaps = emptyList(),
                    temperature = 0.85, maxTokens = 1536, allowAutonomousTavilyTool = false,
                    canAffordSearchTokens = { false }, onToolStatus = {}, systemPrompt = systemPrompt,
                    onPartial = { partial -> _uiState.update { it.copy(streamingReply = partial) } }
                )
                finalReply = result.content
            } else container.geminiAi.streamChat(
                modelId = "gemini-4-hydrogen",
                systemPrompt = systemPrompt,
                history = chatHistory,
                userMessage = cleanUserMessage,
                temperature = 0.85f,
                maxTokens = 1536
            ).collect { partial ->
                finalReply = partial
                _uiState.update { it.copy(streamingReply = partial) }
            }

            if (currentUserId.isNullOrBlank()) {
                container.singulusStore.addMemory(
                    identityId = identity.id,
                    kind = "chat_persona",
                    content = finalReply,
                    importance = 3L
                )
            } else {
                container.firestoreRepo.addIdentityMemory(
                    identityId = identity.id,
                    kind = "chat_persona",
                    content = finalReply,
                    importance = 3L
                ).getOrThrow()
            }

            _uiState.update { it.copy(isChatGenerating = false, streamingReply = "") }

            if (memConfig.autoMemoryEnabled) {
                viewModelScope.launch {
                    val extracted = SmartMemoryEngine.extractIsolatedSingulusFacts(
                        geminiAi = container.geminiAi,
                        identityName = identity.name,
                        existingMemories = coreMemories.map { it.content },
                        userMessage = cleanUserMessage,
                        personaReply = finalReply
                    )
                    if (extracted.isNotEmpty()) {
                        extracted.forEach { (fact, imp) ->
                            if (currentUserId.isNullOrBlank()) {
                                container.singulusStore.addMemory(identity.id, "memory", fact, imp.toLong())
                            } else {
                                container.firestoreRepo.addIdentityMemory(identity.id, "memory", fact, imp.toLong())
                            }
                        }
                        _uiState.update {
                            it.copy(lastAutoMemoryNote = "${identity.name} recordó: ${extracted.first().first}")
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SingulusVM", "Identity chat failed", e)
            _uiState.update {
                it.copy(
                    isChatGenerating = false,
                    streamingReply = "",
                    errorMessage = e.localizedMessage ?: "Error en conversación con ${identity.name}."
                )
            }
        }
    }

    fun exportIdentityJson(identity: SingulusIdentity, memories: List<SingulusMemory>): String {
        val root = JSONObject().apply {
            put("orbitModule", "Singulus")
            put("artificialIdentityNotice", "Identidad artificial generada en ORBIT Singulus")
            put("name", identity.name)
            put("archetype", identity.archetype)
            put("bio", identity.bio)
            put("backstory", identity.backstory)
            put("traits", JSONArray(identity.traits))
            put("temperament", identity.temperament)
            put("humorStyle", identity.humorStyle)
            put("values", identity.values)
            put("interests", identity.interests)
            put("communicationStyle", identity.communicationStyle)
            put("vocabularyStyle", identity.vocabularyStyle)
            put("language", identity.language)
            put("goals", identity.goals)
            put("relationships", identity.relationships)
            put("boundaries", identity.boundaries)
            put("appearance", JSONObject().apply {
                put("description", identity.appearanceDescription)
                put("clothingStyle", identity.clothingStyle)
                put("hairStyle", identity.hairStyle)
                put("facialFeatures", identity.facialFeatures)
                put("expression", identity.expression)
            })
            put("isolatedMemories", JSONArray(memories.map { JSONObject().put("kind", it.kind).put("content", it.content) }))
        }
        return root.toString(2)
    }

    fun bookmarkIdentity(identity: SingulusIdentity) {
        if (currentUserId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Inicia sesión en Cuenta (ORBIT ID) para guardar en Colecciones.") }
            return
        }
        viewModelScope.launch {
            container.firestoreRepo.addToCollection(
                pillar = "singulus",
                refId = identity.id,
                title = identity.name,
                subtitle = identity.archetype
            )
            _uiState.update { it.copy(statusMessage = "'${identity.name}' añadido a Colecciones ORBIT.") }
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null, lastAutoMemoryNote = null) }
    }

    companion object {
        fun provideFactory(container: OrbitContainer, userId: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { SingulusViewModel(container, userId) }
            }
    }
}

fun decodePortraitBase64(b64: String): Bitmap? {
    if (b64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}
