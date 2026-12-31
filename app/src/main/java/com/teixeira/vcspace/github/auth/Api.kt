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

import androidx.compose.ui.platform.UriHandler
import androidx.core.content.edit
import com.teixeira.vcspace.BuildConfig
import com.teixeira.vcspace.KEY_GIT_USER_ACCESS_TOKEN
import com.teixeira.vcspace.KEY_GIT_USER_INFO
import com.teixeira.vcspace.extensions.isNotNull
import com.teixeira.vcspace.github.User
import com.teixeira.vcspace.preferences.encryptedPrefs
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object Api {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val httpClient: HttpClient by lazy {
        HttpClient {
            expectSuccess = true

            install(ContentNegotiation) {
                json(json)
            }

            install(HttpTimeout) {
                connectTimeoutMillis = 10_000L
                requestTimeoutMillis = 15_000L
                socketTimeoutMillis = 15_000L
            }
        }
    }

    val gitHubClient: GitHubClient by lazy {
        GitHubClient(client = httpClient, json = json)
    }

    val startLogin: (UriHandler) -> Unit = { uriHandler ->
        val clientId = BuildConfig.CLIENT_ID
        val callback = BuildConfig.OAUTH_REDIRECT_URL
        val url =
            "https://github.com/login/oauth/authorize?client_id=$clientId&redirect_uri=$callback&scope=repo"

        uriHandler.openUri(url)
    }

    suspend fun exchangeCodeForToken(
        code: String,
        onSuccess: suspend CoroutineScope.(AccessToken) -> Unit = {},
        onFailure: suspend CoroutineScope.(Throwable) -> Unit = {}
    ) {
        withContext(Dispatchers.IO) {
            gitHubClient.getAccessToken(
                clientId = BuildConfig.CLIENT_ID,
                clientSecret = BuildConfig.CLIENT_SECRET,
                code = code
            ).onSuccess { accessToken ->
                withContext(Dispatchers.Main) {
                    onSuccess(accessToken)
                }
            }.onFailure { throwable ->
                withContext(Dispatchers.Main) {
                    onFailure(throwable)
                }
            }
        }
    }

    suspend fun getUser(
        token: String,
        onSuccess: suspend CoroutineScope.(User) -> Unit = {},
        onFailure: suspend CoroutineScope.(Throwable) -> Unit = {}
    ) {
        withContext(Dispatchers.IO) {
            gitHubClient.getUserInfo(
                token = "Bearer $token"
            ).onSuccess { user ->
                withContext(Dispatchers.Main) {
                    onSuccess(user)
                }
            }.onFailure { throwable ->
                withContext(Dispatchers.Main) {
                    onFailure(throwable)
                }
            }
        }
    }

    val saveUser: (UserInfo) -> Unit = { (val user, val accessToken) ->
        encryptedPrefs.edit(commit = true) {
            putString(KEY_GIT_USER_INFO, json.encodeToString(user))
            putString(
                "$KEY_GIT_USER_ACCESS_TOKEN${user.username}",
                json.encodeToString(accessToken)
            )
        }
    }

    val removeUserFromDevice: (User) -> Unit = {
        encryptedPrefs.edit(commit = true) {
            remove(KEY_GIT_USER_INFO)
            remove("$KEY_GIT_USER_ACCESS_TOKEN${it.username}")
        }
    }

    val getUserInfo = {
        val userJson = encryptedPrefs.getString(KEY_GIT_USER_INFO, null)
        val user = userJson?.let { json.decodeFromString<User>(it) }

        if (user.isNotNull()) UserInfo(user!!, getUserAccessToken(user)) else null
    }

    val getUserAccessToken: (User) -> AccessToken = { user ->
        val accessTokenJson =
            encryptedPrefs.getString("$KEY_GIT_USER_ACCESS_TOKEN${user.username}", "")
        json.decodeFromString<AccessToken>(accessTokenJson.orEmpty())
    }
}

data class UserInfo(val user: User, val accessToken: AccessToken)
