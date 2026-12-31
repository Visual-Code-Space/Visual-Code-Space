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

package com.teixeira.vcspace.webserver

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.path
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import java.io.File

class LocalHttpServer(
    private val directory: String,
    private val port: Int = 0,
    private val serve: (suspend (File, ApplicationCall) -> Boolean)? = null
) {
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    val isAlive: Boolean
        get() = server != null

    suspend fun assignedPort(): Int {
        return server?.engine?.resolvedConnectors()?.firstOrNull()?.port ?: port
    }

    fun start(wait: Boolean = false) {
        if (server != null) return

        val baseDir = File(directory).canonicalFile

        server = embeddedServer(CIO, port = port) {
            routing {
                get("{...}") {
                    val requestedUri = call.request.path()
                    val relativePath = requestedUri.trimStart('/')
                    val file = if (relativePath.isEmpty()) {
                        File(baseDir, "index.html")
                    } else {
                        File(baseDir, relativePath)
                    }.canonicalFile

                    if (serve != null && serve(file, call)) {
                        return@get
                    }

                    if (!file.exists() && !file.isFile && !file.path.startsWith(baseDir.path)) {
                        call.respondText("404 Not Found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                        return@get
                    }

                    try {
                        call.respondFile(file)
                    } catch (e: Exception) {
                        if (e is CancellationException) ensureActive()

                        call.respondText(
                            "500 Internal Server Error",
                            ContentType.Text.Plain,
                            HttpStatusCode.InternalServerError
                        )
                    }
                }
            }
        }.start(wait = wait)
    }

    fun stop(gracePeriodMillis: Long = 100, timeoutMillis: Long = 500) {
        server?.stop(gracePeriodMillis, timeoutMillis)
        server = null
    }
}
