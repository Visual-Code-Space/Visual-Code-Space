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

package com.teixeira.vcspace.github.auth

import com.teixeira.vcspace.github.User
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.RedirectResponseException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.util.appendAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

@Serializable
private data class OAuthErrorResponse(
    val error: String? = null,
    @SerialName("error_description")
    val errorDescription: String? = null
)

class GitHubApiException(
    override val message: String,
    val statusCode: Int? = null,
    override val cause: Throwable? = null
) : Exception(message, cause)

class GitHubClient(
    private val client: HttpClient,
    private val json: Json = Api.json
) {
    suspend fun getAccessToken(
        clientId: String,
        clientSecret: String,
        code: String
    ): Result<AccessToken> = safeRequest {
        val response = client.submitForm(
            url = "https://github.com/login/oauth/access_token",
            formParameters = Parameters.build {
                appendAll(
                    "client_id" to clientId,
                    "client_secret" to clientSecret,
                    "code" to code
                )
            }
        ) {
            header(HttpHeaders.Accept, "application/json")
        }

        val rawBody = response.bodyAsText()
        val oauthError = runCatching {
            json.decodeFromString<OAuthErrorResponse>(rawBody)
        }.getOrNull()

        if (oauthError?.error != null) {
            throw GitHubApiException(
                message = oauthError.errorDescription ?: oauthError.error,
                statusCode = response.status.value
            )
        }

        response.body<AccessToken>()
    }

    suspend fun getUserInfo(token: String): Result<User> = safeRequest {
        client.get("https://api.github.com/user") {
            header(HttpHeaders.Authorization, token)
            header(HttpHeaders.Accept, "application/vnd.github+json")
        }.body()
    }

    private suspend inline fun <T> safeRequest(
        crossinline block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            val status = e.response.status.value

            val errorBody = runCatching {
                e.response.bodyAsText()
            }.onFailure {
                if (it is CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }.getOrNull()

            val message = when (e) {
                is ClientRequestException -> "GitHub client error ($status)"
                is ServerResponseException -> "GitHub server error ($status)"
                is RedirectResponseException -> "Unexpected redirect ($status)"
                else -> "HTTP error ($status)"
            }

            Result.failure(
                GitHubApiException(
                    message = if (!errorBody.isNullOrBlank()) "$message: $errorBody" else message,
                    statusCode = status,
                    cause = e
                )
            )
        } catch (e: HttpRequestTimeoutException) {
            Result.failure(GitHubApiException("Request timed out", cause = e))
        } catch (e: IOException) {
            Result.failure(GitHubApiException("Network error: ${e.message}", cause = e))
        } catch (e: GitHubApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
