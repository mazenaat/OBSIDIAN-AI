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
import java.net.HttpURLConnection
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CloudAiConfig(
    val endpoint: String,
    val model: String,
    val apiKey: String
)

/**
 * Stores the provider endpoint/model in app-private preferences and encrypts the API key
 * with an AES-GCM key held by Android Keystore.
 */
class SecureAiConfigStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("obsidian_ai_config", Context.MODE_PRIVATE)

    fun save(config: CloudAiConfig): Boolean {
        val cleanEndpoint = config.endpoint.trim().trimEnd('/')
        val cleanModel = config.model.trim()
        val cleanKey = config.apiKey.trim()
        if (cleanEndpoint.isBlank() || cleanModel.isBlank() || cleanKey.isBlank()) return false
        return try {
            val encrypted = encrypt(cleanKey)
            prefs.edit()
                .putString(KEY_ENDPOINT, cleanEndpoint)
                .putString(KEY_MODEL, cleanModel)
                .putString(KEY_API_KEY, encrypted)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    fun load(): CloudAiConfig? {
        val endpoint = prefs.getString(KEY_ENDPOINT, null) ?: return null
        val model = prefs.getString(KEY_MODEL, null) ?: return null
        val encrypted = prefs.getString(KEY_API_KEY, null) ?: return null
        return try {
            CloudAiConfig(endpoint, model, decrypt(encrypted))
        } catch (_: Exception) {
            null
        }
    }

    fun clear(): Boolean = prefs.edit()
        .remove(KEY_ENDPOINT)
        .remove(KEY_MODEL)
        .remove(KEY_API_KEY)
        .commit()

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$iv:$body"
    }

    private fun decrypt(value: String): String {
        val parts = value.split(':', limit = 2)
        require(parts.size == 2)
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val body = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "obsidian_ai_cloud_key_v1"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_ENDPOINT = "cloud_endpoint"
        private const val KEY_MODEL = "cloud_model"
        private const val KEY_API_KEY = "cloud_api_key_encrypted"
    }
}

/**
 * OpenAI-compatible Chat Completions client. It does not contain a bundled API key.
 * The user must explicitly configure a compatible endpoint, model and key.
 */
class OpenAiCompatibleClient(
    private val configStore: SecureAiConfigStore,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(java.time.Duration.ofSeconds(60))
        .build()
) : AiEngine {
    override val id: String = "openai-compatible"

    override suspend fun respond(messages: List<AiMessage>): AiEngineResult =
        withContext(Dispatchers.IO) {
            val config = configStore.load()
                ?: return@withContext AiEngineResult.Failure(
                    "Cloud AI is not configured. Add a compatible endpoint, model and API key in settings."
                )
            if (messages.isEmpty()) {
                return@withContext AiEngineResult.Failure("There is no message to send.")
            }

            try {
                val url = normalizeEndpoint(config.endpoint)
                val payloadMessages = JSONArray()
                messages.forEach { message ->
                    val role = when (message.role) {
                        AiMessage.Role.SYSTEM -> "system"
                        AiMessage.Role.USER -> "user"
                        AiMessage.Role.ASSISTANT -> "assistant"
                    }
                    payloadMessages.put(
                        JSONObject()
                            .put("role", role)
                            .put("content", message.content)
                    )
                }
                val payload = JSONObject()
                    .put("model", config.model)
                    .put("messages", payloadMessages)
                    .put("temperature", 0.4)
                    .toString()

                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${config.apiKey}")
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = runCatching {
                            JSONObject(body).optJSONObject("error")?.optString("message")
                        }.getOrNull().orEmpty()
                        return@withContext AiEngineResult.Failure(
                            detail.ifBlank { "Cloud provider returned HTTP ${response.code}." },
                            retryable = response.code == 429 || response.code >= 500
                        )
                    }
                    val answer = JSONObject(body)
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        ?.trim()
                        .orEmpty()
                    if (answer.isBlank()) {
                        AiEngineResult.Failure("The cloud provider returned an empty response.")
                    } else {
                        AiEngineResult.Success(AiReply(answer, id, config.model))
                    }
                }
            } catch (error: Exception) {
                AiEngineResult.Failure(
                    error.message?.take(240) ?: "Could not connect to the cloud AI provider.",
                    retryable = true
                )
            }
        }

    private fun normalizeEndpoint(endpoint: String): String {
        val clean = endpoint.trim().trimEnd('/')
        require(clean.startsWith("https://") || clean.startsWith("http://")) {
            "Endpoint must begin with https:// or http://."
        }
        require(!clean.startsWith("http://", ignoreCase = true) ||
            clean.contains("localhost") || clean.contains("127.0.0.1")) {
            "Use HTTPS for remote cloud endpoints."
        }
        return if (clean.endsWith("/chat/completions")) clean
        else "$clean/v1/chat/completions"
    }
}
