package com.example.intelligence

internal fun isCompleteCodeStudioHtml(html: String): Boolean {
    val trimmed = html.trim()
    return Regex("(?is)<html(?:\\s|>)").containsMatchIn(trimmed) &&
        Regex("(?is)</html\\s*>\\s*$").containsMatchIn(trimmed)
}

internal fun codeStudioMatchOffsets(text: String, query: String): List<Int> {
    if (query.isEmpty()) return emptyList()
    val result = mutableListOf<Int>()
    var from = 0
    while (from <= text.length - query.length) {
        val index = text.indexOf(query, from)
        if (index < 0) break
        result.add(index)
        from = index + query.length
    }
    return result
}
