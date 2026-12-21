package com.example.core.g5

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

data class G5Profile(val id: String, val name: String, val company: String, val source: String, val scope: String)
data class G5Selection(val profile: G5Profile, val instructions: String)

object G5Library {
    const val DEFAULT_MODEL = "deepseek/deepseek-v4.1-flash-1214"
    val profiles = listOf(
        G5Profile("g5-0", "GPT-6.3 Astra", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Codex/gpt-6.3-astra.md", "Codex"),
        G5Profile("g5-1", "GPT-6.2 Sol", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Codex/gpt-6.2-sol.md", "Codex"),
        G5Profile("g5-2", "GPT-6.1 Terra", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Codex/gpt-6.1-terra.md", "Codex"),
        G5Profile("g5-3", "GPT-6 Luna", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Codex/gpt-6-luna.md", "Codex"),
        G5Profile("g5-4", "Claude Fable 5.2", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/claude-fable-5.2.md", "Claude.ai"),
        G5Profile("g5-5", "Claude Fable 5.1", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/claude-fable-5.1.md", "Claude.ai"),
        G5Profile("g5-6", "Claude Opus 5.5", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/claude-opus-5.5.md", "Claude.ai"),
        G5Profile("g5-7", "Claude Sonnet 5.5", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/claude-sonnet-5.5.md", "Claude.ai"),
        G5Profile("g5-8", "Claude Haiku 5.5", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/claude-haiku-5.5.md", "Claude.ai"),
        G5Profile("g5-9", "Gemini 4 Neon", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-4-hydrogen-neon-carbon.md", "archivo compartido"),
        G5Profile("g5-10", "Gemini 4 Carbon", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-4-hydrogen-neon-carbon.md", "archivo compartido"),
        G5Profile("g5-11", "Gemini 4 Hydrogen", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-4-hydrogen-neon-carbon.md", "archivo compartido"),
        G5Profile("g5-12", "Gemini 4 Argon", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-4-argon-api-ai-studio.md", "AI Studio"),
        G5Profile("g5-13", "Gemini 3.8 Flash", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-3.8-flash.md", "copia comunitaria"),
        G5Profile("g5-14", "Muse Spark 1.3", "Meta", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Meta/muse-code/muse-spark-1.3-muse-code.md", "Muse Code"),
        G5Profile("g5-15", "Grok 4.7", "xAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/xAI/grok-4.7.md", "copia comunitaria"),
        G5Profile("g5-16", "Grok 4.6", "xAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/xAI/grok-4.6.md", "copia comunitaria"),
        G5Profile("g5-17", "GPT-4", "OpenAI", "https://github.com/0xeb/TheBigPromptLibrary/blob/main/SystemPrompts/OpenAI/gpt4_bio_04262024.md", "ChatGPT con memoria"),
        G5Profile("g5-18", "GPT-4o", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-4o.md", "ChatGPT"),
        G5Profile("g5-19", "GPT-4o Mini", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Old/chatgpt-4o-mini.md", "ChatGPT"),
        G5Profile("g5-20", "GPT-4o Classic (May 2024)", "OpenAI", "https://github.com/0xeb/TheBigPromptLibrary/blob/main/SystemPrompts/OpenAI/gpt4o_05132024.md", "captura de mayo de 2024"),
        G5Profile("g5-21", "GPT-4.1", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-4.1.md", "captura de ChatGPT atribuida al modelo"),
        G5Profile("g5-22", "GPT-4.1 Mini", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-4.1-mini.md", "captura de ChatGPT atribuida al modelo"),
        G5Profile("g5-23", "GPT-4.5 Orion", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-4.5.md", "captura de ChatGPT atribuida al modelo"),
        G5Profile("g5-24", "o3", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Old/o3.md", "captura de ChatGPT atribuida al modelo"),
        G5Profile("g5-25", "o4 Mini", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Old/o4-mini.md", "captura de ChatGPT atribuida al modelo"),
        G5Profile("g5-26", "GPT-5 Thinking", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5-thinking.md", "ChatGPT"),
        G5Profile("g5-27", "GPT-5.2 Thinking", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.2-thinking.md", "ChatGPT"),
        G5Profile("g5-28", "GPT-5.3 Instant", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.3-instant.md", "ChatGPT"),
        G5Profile("g5-29", "GPT-5.4 Thinking", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.4-thinking.md", "ChatGPT"),
        G5Profile("g5-30", "GPT-5.5 Instant", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.5-instant.md", "ChatGPT"),
        G5Profile("g5-31", "Claude 3 Haiku", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-haiku-3/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-32", "Claude 3 Opus", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-opus-3/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-33", "Claude 3.5 Haiku", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-haiku-3-5/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-34", "Claude 3.5 Sonnet", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/official/2024-11-22-claude-sonnet-3.5-text-and-images.md", "publicación de Anthropic"),
        G5Profile("g5-35", "Claude 3.7 Sonnet", "Anthropic", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Anthropic/old/claude-3.7-sonnet.md", "copia comunitaria"),
        G5Profile("g5-36", "Claude Sonnet 4", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-sonnet-4/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-37", "Claude Opus 4", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-opus-4/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-38", "Claude Opus 4.1", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-opus-4-1/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-39", "Claude Sonnet 4.5", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-sonnet-4-5/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-40", "Claude Haiku 4.5", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-haiku-4-5/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-41", "Claude Opus 4.5", "Anthropic", "https://github.com/KalarisLabs/claude-systems-prompts/blob/main/models/claude-opus-4-5/system-prompt.md", "publicación de Anthropic (copia)"),
        G5Profile("g5-42", "Gemini 1.5 Pro", "Google", "https://github.com/0xeb/TheBigPromptLibrary/blob/main/SystemPrompts/Google/gemini-advanced-pro-1.5-12122024.md", "Gemini Advanced Pro"),
        G5Profile("g5-43", "Gemini 2.0 Flash", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-2.0-flash-webapp.md", "webapp"),
        G5Profile("g5-44", "Gemini 2.5 Flash", "Google", "https://github.com/0xeb/TheBigPromptLibrary/blob/main/SystemPrompts/Google/20251112-gemini-2.5-flash.md", "captura comunitaria"),
        G5Profile("g5-45", "Gemini 2.5 Pro", "Google", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Google/gemini-2.5-pro-webapp.md", "webapp"),
        G5Profile("g5-46", "Grok 2", "xAI", "https://github.com/0xeb/TheBigPromptLibrary/blob/main/SystemPrompts/xAI/20241212-Grok2.md", "captura comunitaria"),
        G5Profile("g5-47", "Grok 3", "xAI", "https://github.com/xai-org/grok-prompts/blob/main/grok3_official0330_p1.j2", "plantilla oficial xAI"),
        G5Profile("g5-48", "Grok 4", "xAI", "https://github.com/xai-org/grok-prompts/blob/main/grok4_system_turn_prompt_v8.j2", "plantilla oficial xAI"),
        G5Profile("g5-49", "Qwen 4 Max", "Alibaba", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/Qwen/qwen4.0-max.md", "copia comunitaria"),
        G5Profile("g5-50", "GPT-5 Robot", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5-robot-personality.md", "instrucción de personalidad"),
        G5Profile("g5-51", "GPT-5 Listener", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5-listener-personality.md", "instrucción de personalidad"),
        G5Profile("g5-52", "GPT-5 Nerdy", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5-nerdy-personality.md", "instrucción de personalidad"),
        G5Profile("g5-53", "GPT-5.1 Nerdy", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.1-nerdy.md", "instrucción de personalidad"),
        G5Profile("g5-54", "GPT-5.1 Efficient", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.1-efficient.md", "instrucción de personalidad"),
        G5Profile("g5-55", "GPT-5.1 Professional", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/gpt-5.1-professional.md", "instrucción de personalidad"),
        G5Profile("g5-56", "ChatGPT Monday", "OpenAI", "https://github.com/asgeirtj/system_prompts_leaks/blob/main/OpenAI/Old/monday-gpt.md", "personalidad")
    )

    // Loading is explicit and the user can review the source before applying it.
    private val http = OkHttpClient()
    suspend fun loadSource(profile: G5Profile): String = withContext(Dispatchers.IO) {
        val prefix = "https://github.com/"
        require(profile.source.startsWith(prefix))
        val parts = profile.source.removePrefix(prefix).split("/blob/", limit = 2)
        require(parts.size == 2 && parts[0].count { it == '/' } == 1)
        val url = "https://raw.githubusercontent.com/" + parts[0] + "/" + parts[1]
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            check(response.isSuccessful) { "No se pudo cargar la fuente (HTTP ${response.code})." }
            val stream = response.body?.byteStream() ?: error("Fuente vacía.")
            val bytes = stream.readBytesLimited(1_000_000)
            bytes.toString(Charsets.UTF_8).trim().also { require(it.isNotBlank()) }
        }
    }

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            require(out.size() + count <= limit) { "La fuente supera el límite de 1 MB." }
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}

class G5Store(context: Context, account: String) {
    private val prefs = context.getSharedPreferences("orbit_g5", Context.MODE_PRIVATE)
    private val key = MessageDigest.getInstance("SHA-256").digest(account.toByteArray())
        .joinToString("") { "%02x".format(it) }
    private val dir = java.io.File(context.filesDir, "g5").apply { mkdirs() }
    private fun file(id: String) = java.io.File(dir, "${key}_${id}.txt")
    fun saveDraft(id: String, text: String) { file(id).writeText(text) }
    fun draft(id: String): String? = file(id).takeIf { it.isFile }?.readText()
    fun activate(id: String?, modelId: String? = null) {
        prefs.edit().putString("${key}_profile", id).putString("${key}_model", modelId).apply()
    }
    fun activeId() = prefs.getString("${key}_profile", null)
    fun modelId() = prefs.getString("${key}_model", null)
}
