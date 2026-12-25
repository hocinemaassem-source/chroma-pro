package com.chromapro.studio.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Google AI Studio REST interface with editable model ID (default: gemini-3.5-flash-lite).
 *
 * ALL API keys (both AQ. and AIza...) authenticate strictly via the `x-goog-api-key`
 * HTTP header on `generativelanguage.googleapis.com` (never `?key=` query params).
 */
interface GeminiApiService {

    @Headers("Content-Type: application/json")
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateContentRequest
    ): Response<GeminiGenerateContentResponse>
}
