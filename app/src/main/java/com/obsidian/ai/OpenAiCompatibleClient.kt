package com.obsidian.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CloudAiConfig(val backendUrl: String, val appToken: String)

/** Encrypts the app-to-backend token at rest. The OpenAI key is never stored on Android. */
class SecureAiConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("obsidian_ai_config", Context.MODE_PRIVATE)

    fun save(config: CloudAiConfig): Boolean {
        val url = config.backendUrl.trim().trimEnd('/')
        val token = config.appToken.trim()
        if (!url.startsWith("https://") || token.isBlank()) return false
        return try {
            prefs.edit()
                .putString(KEY_URL, url)
                .putString(KEY_TOKEN, encrypt(token))
                .commit()
        } catch (_: Exception) { false }
    }

    fun load(): CloudAiConfig? {
        val url = prefs.getString(KEY_URL, null) ?: return null
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        return try { CloudAiConfig(url, decrypt(token)) } catch (_: Exception) { null }
    }

    fun clear(): Boolean = prefs.edit().remove(KEY_URL).remove(KEY_TOKEN).commit()

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val parts = value.split(':', limit = 2)
        require(parts.size == 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "obsidian_backend_token_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_URL = "backend_url"
        private const val KEY_TOKEN = "backend_app_token"
    }
}

/** Android talks only to the user's private proxy; the OpenAI credential remains server-side. */
class OpenAiBackendClient(
    private val configStore: SecureAiConfigStore,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(java.time.Duration.ofSeconds(75))
        .build()
) : AiEngine {
    override val id = "openai-responses-via-private-backend"

    override suspend fun respond(messages: List<AiMessage>): AiEngineResult = withContext(Dispatchers.IO) {
        val config = configStore.load()
            ?: return@withContext AiEngineResult.Failure("Configure the private OpenAI backend first.")
        if (messages.isEmpty()) return@withContext AiEngineResult.Failure("No message to send.")
        try {
            val input = JSONArray()
            messages.forEach { message ->
                val role = when (message.role) {
                    AiMessage.Role.SYSTEM -> "system"
                    AiMessage.Role.USER -> "user"
                    AiMessage.Role.ASSISTANT -> "assistant"
                }
                input.put(JSONObject().put("role", role).put("content", message.content))
            }
            val body = JSONObject().put("messages", input).toString()
            val request = Request.Builder()
                .url("${config.backendUrl}/v1/chat")
                .header("Authorization", "Bearer ${config.appToken}")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!response.isSuccessful) {
                    return@withContext AiEngineResult.Failure(
                        json?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Backend request failed (HTTP ${response.code}).",
                        retryable = response.code == 429 || response.code >= 500
                    )
                }
                val text = json?.optString("text").orEmpty().trim()
                if (text.isBlank()) AiEngineResult.Failure("The AI backend returned an empty answer.")
                else AiEngineResult.Success(AiReply(text, id, json?.optString("model")?.takeIf { it.isNotBlank() } ?: "OpenAI"))
            }
        } catch (e: Exception) {
            AiEngineResult.Failure(e.message?.take(200) ?: "Could not reach the private AI backend.", true)
        }
    }
}
