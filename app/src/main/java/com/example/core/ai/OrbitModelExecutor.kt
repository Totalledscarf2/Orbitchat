package com.example.core.ai

import com.example.core.OrbitContainer
import com.example.core.network.AiModelDescriptor
import com.example.core.network.SecretsConfig
import kotlinx.coroutines.flow.collect

data class OrbitModelRequest(
    val model: AiModelDescriptor,
    val system: String,
    val prompt: String,
    val temperature: Double,
    val maxOutputTokens: Int
) {
    // Approximation: neither a tokenizer nor a billable usage guarantee.
    val estimatedInputTokens: Long get() = ((system.length.toLong() + prompt.length + 2L) / 3L).coerceAtLeast(1)
    val estimatedUpperTokens: Long get() = estimatedInputTokens + maxOutputTokens
    val estimatedCostUsd: Double? get() = if (model.provider == "openrouter" &&
        model.promptPricePerMillion.isFinite() && model.completionPricePerMillion.isFinite() &&
        model.promptPricePerMillion >= 0 && model.completionPricePerMillion >= 0)
        (estimatedInputTokens * model.promptPricePerMillion + maxOutputTokens * model.completionPricePerMillion) / 1_000_000.0 else null
}

data class OrbitModelResult(
    val text: String,
    val requestedModelId: String,
    val resolvedModelId: String?,
    val tokens: Long?,
    val tokensEstimated: Boolean,
    val costUsd: Double?,
    val elapsedMillis: Long
)

fun interface OrbitModelExecutor {
    suspend fun execute(request: OrbitModelRequest, onPartial: (String) -> Unit): OrbitModelResult
}

/** Shared executor for Code Studio and future Workflows/Arena. No implicit conversation or tools. */
class DefaultOrbitModelExecutor(private val container: OrbitContainer) : OrbitModelExecutor {
    override suspend fun execute(request: OrbitModelRequest, onPartial: (String) -> Unit): OrbitModelResult {
        val model = request.model
        require(request.maxOutputTokens in 256..65536)
        require(model.contextLength <= 0 || request.estimatedUpperTokens <= model.contextLength) {
            "La entrada y la salida solicitada superan aproximadamente el contexto de ${model.name}."
        }
        val start = android.os.SystemClock.elapsedRealtime()
        val result = if (model.provider == "firebase_ai") {
            var text = ""
            var resolved: String? = null
            container.geminiAi.streamChat(
                modelId = model.id, systemPrompt = request.system, history = emptyList(),
                userMessage = request.prompt, attachedBitmaps = emptyList(), temperature = request.temperature.toFloat(),
                maxTokens = request.maxOutputTokens, onResolvedModel = { resolved = it }
            ).collect { partial -> text = partial; onPartial(partial) }
            OrbitModelResult(text,model.id,resolved,request.estimatedInputTokens + (text.length.toLong() / 3).coerceAtLeast(1),true,null,0)
        } else {
            require(model.provider == "openrouter" && SecretsConfig.isOpenRouterConfigured) { "OpenRouter no configurado o proveedor no admitido." }
            val response = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                model=model, history=emptyList(), userPrompt=request.prompt, attachedBitmaps=emptyList(),
                temperature=request.temperature, maxTokens=request.maxOutputTokens, allowAutonomousTavilyTool=false,
                canAffordSearchTokens={ false }, onToolStatus={}, systemPrompt=request.system, onPartial={ partial -> onPartial(partial) }
            )
            val actual = response.totalTokens.toLong().takeIf { it > 0 }
            OrbitModelResult(response.content,model.id,response.actualModelId,actual ?: request.estimatedInputTokens + (response.content.length.toLong()/3).coerceAtLeast(1),
                actual == null,response.estimatedCostUsd.takeIf { response.totalTokens > 0 && it.isFinite() },0)
        }
        return result.copy(elapsedMillis=android.os.SystemClock.elapsedRealtime()-start)
    }
}
