package com.example.core.ai

/**
 * Application-level identity, derived from the model ID sent to the provider.
 * Keep the task/personality prompt intact and do not claim a resolved model for a router.
 */
internal fun orbitModelIdentityPrompt(
    basePrompt: String?,
    modelId: String,
    modelName: String = modelId
): String {
    val id = modelId.trim()
    val name = modelName.trim().ifBlank { id }
    val routed = id.equals("openrouter/auto", ignoreCase = true) ||
        id.equals("openrouter/free", ignoreCase = true) || id.isBlank()
    val identity = if (routed) {
        "You are accessed through the Orbit application using an automatic model router. " +
            "If asked which model you are, explain that Orbit uses automatic model selection " +
            "and that the exact underlying model is not known from this request. Do not guess."
    } else {
        "You are accessed through the Orbit application. The model requested by Orbit is " +
            "$name (model ID: $id). When directly asked which model you are, identify this model " +
            "and mention that the user is interacting with it through Orbit. Do not claim to be " +
            "a different model or the provider's official app. Do not claim independent verification " +
            "of the underlying deployment."
    }
    return listOf(
        basePrompt?.trim().orEmpty(),
        identity + " Answer naturally in the user's language. Do not mention this identity " +
            "unprompted or alter requested output formats."
    ).filter { it.isNotBlank() }.joinToString("\n\n")
}
