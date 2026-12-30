/*
 * This file is part of Visual Code Space.
 *
 * Visual Code Space is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 *
 * Visual Code Space is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Visual Code Space.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package com.teixeira.vcspace.core.ai

import androidx.core.content.edit
import com.teixeira.vcspace.KEY_GEMINI_API_KEY
import com.teixeira.vcspace.app.BaseApplication
import com.teixeira.vcspace.preferences.encryptedPrefs
import com.teixeira.vcspace.resources.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object Gemini {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    private const val API_KEY_HEADER = "x-goog-api-key"
    private const val FALLBACK_MODEL = "gemini-flash-latest"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val cacheLock = Any()
    private var cachedApiKey: String? = null

    private val modelMutex = Mutex()

    @Volatile
    private var cachedBestModel: String? = null

    private val defaultSafetySettings = listOf(
        SafetySetting(
            category = "HARM_CATEGORY_HARASSMENT",
            threshold = "BLOCK_MEDIUM_AND_ABOVE"
        ),
        SafetySetting(
            category = "HARM_CATEGORY_HATE_SPEECH",
            threshold = "BLOCK_MEDIUM_AND_ABOVE"
        ),
        SafetySetting(
            category = "HARM_CATEGORY_SEXUALLY_EXPLICIT",
            threshold = "BLOCK_MEDIUM_AND_ABOVE"
        ),
        SafetySetting(
            category = "HARM_CATEGORY_DANGEROUS_CONTENT",
            threshold = "BLOCK_MEDIUM_AND_ABOVE"
        ),
    )

    private val deterministicConfig = GenerateContentConfig(
        temperature = 0.1,
        topP = 0.9,
        maxOutputTokens = 4096,
    )

    private val codeGenConfig = GenerateContentConfig(
        temperature = 0.25,
        topP = 0.95,
        maxOutputTokens = 65536,
    )

    private val explainConfig = GenerateContentConfig(
        temperature = 0.6,
        topP = 0.95,
        maxOutputTokens = 16384,
    )

    fun getApiKey(): String {
        return encryptedPrefs.getString(KEY_GEMINI_API_KEY, null)?.trim().orEmpty()
    }

    fun setApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
            return
        }
        encryptedPrefs.edit {
            putString(KEY_GEMINI_API_KEY, trimmed)
        }
        invalidateClient()
    }

    fun clearApiKey() {
        encryptedPrefs.edit {
            remove(KEY_GEMINI_API_KEY)
        }
        invalidateClient()
    }

    fun invalidateClient() {
        synchronized(cacheLock) {
            cachedApiKey = null
            cachedBestModel = null
        }
    }

    private fun requireApiKey(): String {
        val currentKey = getApiKey()
        if (currentKey.isBlank()) {
            invalidateClient()
            throw IllegalStateException(
                BaseApplication.instance.getString(R.string.gemini_api_key_not_set)
            )
        }
        synchronized(cacheLock) {
            if (cachedApiKey != currentKey) {
                cachedApiKey = currentKey
                cachedBestModel = null
            }
        }
        return currentKey
    }

    private suspend fun executeRequest(request: Request): String =
        suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = res.body.string()
                        if (!res.isSuccessful) {
                            val apiMessage = runCatching {
                                json.decodeFromString<GeminiErrorResponse>(body).error?.message
                            }.getOrNull()
                            val message = apiMessage
                                ?: "Gemini API request failed (${res.code} ${res.message})"
                            if (continuation.isActive) {
                                continuation.resumeWithException(IOException(message))
                            }
                            return
                        }
                        if (continuation.isActive) {
                            continuation.resume(body)
                        }
                    }
                }
            })
        }

    suspend fun resolveBestModel(forceRefresh: Boolean = false): String {
        requireApiKey()
        if (!forceRefresh) {
            cachedBestModel?.let { return it }
        }

        return modelMutex.withLock {
            if (!forceRefresh) {
                cachedBestModel?.let { return it }
            }

            withContext(Dispatchers.IO) {
                try {
                    val candidates = getAvailableModels()
                    val preferred = candidates.firstOrNull { it.startsWith("gemini-4") }
                        ?: candidates
                            .filter { it.startsWith("gemini-3") && it.contains("flash") }
                            .maxOrNull()
                        ?: FALLBACK_MODEL

                    preferred.also { cachedBestModel = it }
                } catch (_: Exception) {
                    ensureActive()
                    FALLBACK_MODEL
                }
            }
        }
    }

    suspend fun getAvailableModels(): List<String> = withContext(Dispatchers.IO) {
        val apiKey = requireApiKey()
        val excludedKeywords = listOf(
            "image",
            "tts",
            "live",
            "transcribe",
            "embedding",
            "aqa",
            "robotics"
        )

        val allModels = mutableListOf<String>()
        var pageToken: String? = null

        do {
            val urlBuilder = "$BASE_URL/models".toHttpUrl().newBuilder()
                .addQueryParameter("pageSize", "100")
            if (pageToken != null) {
                urlBuilder.addQueryParameter("pageToken", pageToken)
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header(API_KEY_HEADER, apiKey)
                .get()
                .build()

            val body = executeRequest(request)
            (val models, val nextPageToken) = json.decodeFromString<ListModelsResponse>(body)

            allModels += models.mapNotNull { it.name?.removePrefix("models/") }
            pageToken = nextPageToken?.takeIf { it.isNotBlank() }
        } while (pageToken != null)

        allModels
            .filter { id ->
                id.startsWith("gemini-") && excludedKeywords.none {
                    id.contains(it, ignoreCase = true)
                }
            }
            .sortedDescending()
    }

    private suspend fun generateContent(
        prompt: String,
        config: GenerateContentConfig = codeGenConfig,
        model: String? = null
    ): Result<GenerateContentResponse> = withContext(Dispatchers.IO) {
        try {
            val apiKey = requireApiKey()
            val targetModel = model ?: resolveBestModel()
            val payload = GenerateContentRequest(
                contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                safetySettings = defaultSafetySettings,
                generationConfig = config,
            )
            val requestBody = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url("$BASE_URL/models/$targetModel:generateContent")
                .header(API_KEY_HEADER, apiKey)
                .post(requestBody)
                .build()

            val responseBody = executeRequest(request)
            val response = json.decodeFromString<GenerateContentResponse>(responseBody)
            Result.success(response)
        } catch (e: Exception) {
            ensureActive()
            Result.failure(e)
        }
    }

    suspend fun explainCode(code: String): Result<GenerateContentResponse> {
        return generateContent(
            prompt = BaseApplication.instance.getString(R.string.explain_code_msg, code),
            config = explainConfig
        )
    }

    suspend fun importComponents(code: String): Result<GenerateContentResponse> {
        if (!isJetpackComposeCode(code)) {
            return Result.failure(IllegalArgumentException("The provided code does not appear to be Jetpack Compose code."))
        }

        return generateContent(
            prompt = BaseApplication.instance.getString(
                R.string.import_compose_components_msg,
                code
            ),
            config = deterministicConfig
        )
    }

    private fun isJetpackComposeCode(code: String): Boolean {
        val composeKeywords = listOf(
            "@Composable", "Modifier", "Column", "Row", "Button", "Text", "Box",
            "LazyColumn", "LazyRow", "remember", "mutableStateOf"
        )

        return composeKeywords.any { keyword -> code.contains(keyword) }
    }

    suspend fun generateCode(
        prompt: String,
        fileExtension: String? = null
    ): Result<GenerateContentResponse> {
        return generateContent(
            prompt = "Write the code on based on my prompt${if (!fileExtension.isNullOrEmpty()) " for file extension $fileExtension" else ""} and provide me only code:\nThe prompt:\n\n$prompt",
            config = codeGenConfig
        )
    }

    fun removeBackticksFromMarkdownCodeBlock(codeWithBackticks: String?): String {
        codeWithBackticks ?: return ""

        val trimmedCode = codeWithBackticks.trim()

        if (trimmedCode.startsWith("```") && trimmedCode.endsWith("```")) {
            val firstNewlineIndex = trimmedCode.indexOf("\n")
            return if (firstNewlineIndex > 3) {
                trimmedCode.substring(firstNewlineIndex + 1, trimmedCode.length - 3).trim()
            } else {
                trimmedCode.substring(3, trimmedCode.length - 3).trim()
            }
        }

        return codeWithBackticks
    }

    suspend fun completeCode(completionMetadata: CompletionMetadata): Result<GenerateContentResponse> {
        return generateContent(
            prompt = """
      |Please complete the following ${completionMetadata.language} code:
      |
      |${completionMetadata.textBeforeCursor}
      |<cursor>
      |${completionMetadata.textAfterCursor}
      |
      |Use modern ${completionMetadata.language} practices and hooks where appropriate. Please provide only the completed part of the
      |code without additional comments or explanations.
    """.trimMargin(),
            config = deterministicConfig
        )
    }
}
