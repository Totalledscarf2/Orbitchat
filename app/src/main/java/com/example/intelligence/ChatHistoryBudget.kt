package com.example.intelligence

// Conservative approximation across providers. Never split a message or start with an orphan reply.
internal fun budgetHistory(
    history: List<Pair<String, String>>,
    contextLength: Int,
    outputTokens: Int,
    inputChars: Int,
    mediaCount: Int
): List<Pair<String, String>> {
    val window = contextLength.takeIf { it > 0 } ?: 8192
    var remaining = window.toLong() * 85 / 100 - outputTokens - inputChars / 2 - mediaCount * 2048L - 256
    var start = history.size
    while (start > 0) {
        val text = history[start - 1].second
        remaining -= 8L + (text.toByteArray().size + 1) / 2
        if (remaining < 0) break
        start--
    }
    while (start < history.size && history[start].first != "user") start++
    return history.subList(start, history.size)
}

internal fun continuationPrompt(prompt: String, prefix: String): String =
    prompt + "\n\nTu respuesta se interrumpió. Continúa exactamente desde el final del fragmento, sin repetirlo ni añadir introducción:\n" + prefix
