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

import kotlinx.serialization.Serializable

@Serializable
data class GenerateContentConfig(
    val temperature: Double? = null,
    val topP: Double? = null,
    val maxOutputTokens: Int? = null,
)

@Serializable
data class SafetySetting(
    val category: String,
    val threshold: String,
)

@Serializable
data class Content(
    val parts: List<Part> = emptyList(),
)

@Serializable
data class Part(
    val text: String? = null,
)

@Serializable
internal data class GenerateContentRequest(
    val contents: List<Content>,
    val safetySettings: List<SafetySetting> = emptyList(),
    val generationConfig: GenerateContentConfig? = null,
)

@Serializable
data class GenerateContentResponse(
    val candidates: List<Candidate>? = null,
    val usageMetadata: UsageMetadata? = null,
) {
    val text: String?
        get() = candidates
            ?.firstOrNull()
            ?.content
            ?.parts
            ?.mapNotNull { it.text }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString("")
}

@Serializable
data class Candidate(
    val content: Content? = null,
)

@Serializable
data class UsageMetadata(
    val promptTokenCount: Int? = null,
    val candidatesTokenCount: Int? = null,
    val totalTokenCount: Int? = null,
)

@Serializable
internal data class ListModelsResponse(
    val models: List<ModelInfo> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
internal data class ModelInfo(
    val name: String? = null,
)

@Serializable
internal data class GeminiErrorResponse(
    val error: GeminiError? = null,
)

@Serializable
internal data class GeminiError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
)
