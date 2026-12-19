package com.example.intelligence

import com.example.core.firebase.IntelligenceMessage

// Conservative estimate, not a provider-specific tokenizer. Keep only complete messages.
internal fun budgetHistory(
    history: List<Pair<String, String>>,
    contextLength: Int,
    outputTokens: Int,
    inputBytes: Int,
    mediaCount: Int
): List<Pair<String, String>> {
    val window = contextLength.takeIf { it > 0 } ?: 8192
    var remaining = window.toLong() * 85 / 100 - outputTokens - (inputBytes.toLong() + 1) / 2 - mediaCount * 2048L - 256
    var start = history.size
    val floor = (history.size - 180).coerceAtLeast(0)
    while (start > floor) {
        remaining -= 8L + (history[start - 1].second.encodeToByteArray().size.toLong() + 1) / 2
        if (remaining < 0) break
        start--
    }
    while (start < history.size && history[start].first != "user") start++
    return history.subList(start, history.size)
}

internal fun replaceOrAppendAssistant(
    previous: List<IntelligenceMessage>, replaceId: String?, next: IntelligenceMessage
): List<IntelligenceMessage> {
    if (replaceId == null) return previous + next
    val index = previous.indexOfFirst { it.id == replaceId && it.role == "assistant" }
    check(index >= 0 && next.role == "assistant") { "La respuesta original ya no está disponible." }
    return previous.toMutableList().apply { this[index] = next }
}
