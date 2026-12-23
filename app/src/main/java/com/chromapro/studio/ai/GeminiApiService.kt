package com.chromapro.studio.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Google AI Studio REST interface targeting gemini-3.5-flash-lite.
 *
 * ALL API keys (both AQ. and AIza...) authenticate strictly via the `x-goog-api-key`
 * HTTP header on `generativelanguage.googleapis.com` (never `?key=` query params).
 */
interface GeminiApiService {

    @Headers("Content-Type: application/json")
    @POST("v1beta/models/gemini-3.5-flash-lite:generateContent")
    suspend fun generateContent(
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateContentRequest
    ): Response<GeminiGenerateContentResponse>
}
