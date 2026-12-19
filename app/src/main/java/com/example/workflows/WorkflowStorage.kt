package com.example.workflows

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.room.*
import com.example.core.network.AiModelDescriptor
import com.example.core.network.OpenRouterClient
import com.example.core.network.TavilyClient
import com.example.core.network.TavilySearchMode
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Entity(tableName = "workflow_drafts")
internal data class WorkflowDraft(
    @PrimaryKey val id: String, val owner: String, val name: String, val request: String, val planner: String,
    val graph: String, val updated: Long
)

@Entity(tableName = "workflow_steps", primaryKeys = ["draft", "environment", "node"])
internal data class WorkflowStepRow(
    val draft: String, val environment: String, val node: String, val output: String,
    val route: Boolean, val modelId: String?, val pin: Boolean, val error: String?
) {
    fun value() = StepValue(output, route, modelId)
}

@Dao
internal interface WorkflowDao {
    @Query("SELECT * FROM workflow_drafts WHERE owner = :owner ORDER BY updated DESC LIMIT 100")
    suspend fun drafts(owner: String): List<WorkflowDraft>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(draft: WorkflowDraft)
    @Query("SELECT * FROM workflow_steps WHERE draft = :id AND environment = :environment")
    suspend fun steps(id: String, environment: String): List<WorkflowStepRow>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(step: WorkflowStepRow)
    @Query("DELETE FROM workflow_steps WHERE draft = :id AND environment = :environment AND pin = 0")
    suspend fun clearLiveResults(id: String, environment: String)
    @Query("DELETE FROM workflow_steps WHERE draft = :id AND node = :node")
    suspend fun invalidate(id: String, node: String)
    @Query("DELETE FROM workflow_drafts WHERE id = :id AND owner = :owner")
    suspend fun deleteDraft(id: String, owner: String)
    @Query("DELETE FROM workflow_steps WHERE draft = :id")
    suspend fun deleteSteps(id: String)
    @Transaction suspend fun delete(id: String, owner: String) {
        deleteDraft(id, owner)
        deleteSteps(id)
    }
}

@Database(entities = [WorkflowDraft::class, WorkflowStepRow::class], version = 1, exportSchema = false)
internal abstract class WorkflowDatabase : RoomDatabase() {
    abstract fun workflows(): WorkflowDao
    companion object {
        @Volatile private var instance: WorkflowDatabase? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WorkflowDatabase::class.java,
                "orbit_workflows.db").build().also { instance = it }
        }
    }
}

internal enum class WorkspaceEnv(val label: String) {
    SIMULATION("Simulación sin API"), TEST("Pruebas con API"), LIVE("Producción")
}

internal data class WorkflowKeys(val router: String = "", val tavily: String = "")

internal class WorkflowVault(private val context: Context, owner: String) {
    private val scope = MessageDigest.getInstance("SHA-256").digest(owner.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun file(env: WorkspaceEnv) = AtomicFile(File(context.noBackupFilesDir, "workflow_$scope-${env.name}"))
    private fun key(): SecretKey = synchronized(WorkflowVault::class.java) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "orbitchat.workflow.v1"
        (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        ).apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
        }.generateKey()
    }
    suspend fun read(env: WorkspaceEnv): WorkflowKeys = withContext(Dispatchers.IO) {
        if (env == WorkspaceEnv.SIMULATION || !file(env).baseFile.exists()) return@withContext WorkflowKeys()
        val encrypted = JSONObject(file(env).readFully().decodeToString())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(encrypted.getString("iv"), Base64.NO_WRAP)))
            updateAAD("$scope:${env.name}".toByteArray())
        }
        val value = JSONObject(cipher.doFinal(Base64.decode(encrypted.getString("data"), Base64.NO_WRAP)).decodeToString())
        WorkflowKeys(value.optString("router"), value.optString("tavily"))
    }
    suspend fun save(env: WorkspaceEnv, value: WorkflowKeys) = withContext(Dispatchers.IO) {
        require(env != WorkspaceEnv.SIMULATION)
        require(listOf(value.router, value.tavily).all { s -> s.length <= 512 && s.none { it.isWhitespace() || it.isISOControl() } })
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key())
            updateAAD("$scope:${env.name}".toByteArray())
        }
        val encoded = JSONObject().put("router", value.router).put("tavily", value.tavily).toString()
        val blob = JSONObject().put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(cipher.doFinal(encoded.toByteArray()), Base64.NO_WRAP))
        val destination = file(env)
        val stream = destination.startWrite()
        try {
            stream.write(blob.toString().toByteArray())
            destination.finishWrite(stream)
        } catch (e: Exception) {
            destination.failWrite(stream)
            throw e
        }
    }
}

internal class WorkflowProviders {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(60, TimeUnit.SECONDS).build()
    fun cancelInFlight() = http.dispatcher.cancelAll()

    private val tavily = TavilyClient(http)
    private val router = OpenRouterClient(tavily, http)
    private var cachedModels: List<AiModelDescriptor> = emptyList()
    private var loadedAt = 0L

    suspend fun models(): List<AiModelDescriptor> {
        if (cachedModels.isNotEmpty() && android.os.SystemClock.elapsedRealtime() - loadedAt < 60_000) return cachedModels
        return router.fetchLiveModels(apiKeyOverride = "").filter {
            it.modalityLabel.substringBefore("->").contains("text", true) &&
                it.modalityLabel.substringAfter("->", "").contains("text", true) &&
                !it.id.startsWith("openrouter/") && !it.id.endsWith(":nitro") && !it.id.endsWith(":floor")
        }.also { cachedModels = it; loadedAt = android.os.SystemClock.elapsedRealtime() }
    }

    suspend fun text(key: String, id: String, rules: String, prompt: String, limit: Int): StepValue {
        require(key.isNotBlank())
        val description = models().firstOrNull { it.id == id } ?: error("El modelo elegido no está disponible.")
        val result = router.chatCompletionWithOptionalTavilyTool(
            model = description, history = emptyList(), userPrompt = prompt, attachedBitmaps = emptyList(),
            temperature = 0.3, maxTokens = limit, allowAutonomousTavilyTool = false,
            canAffordSearchTokens = { false }, onToolStatus = {}, systemPrompt = rules,
            apiKeyOverride = key, strictModel = true
        )
        requireExactModel(id, result.actualModelId)
        require(result.content.isNotBlank())
        return StepValue(result.content, modelId = result.actualModelId)
    }

    suspend fun sources(key: String, query: String): String {
        require(key.isNotBlank())
        val result = tavily.search(query, TavilySearchMode.BUSCA, apiKeyOverride = key)
        return JSONArray().apply {
            result.sources.take(5).forEach {
                put(JSONObject().put("title", it.title).put("url", it.url).put("excerpt", it.snippet))
            }
        }.toString()
    }
}
