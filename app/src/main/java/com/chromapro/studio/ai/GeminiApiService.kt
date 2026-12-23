package com.chromapro.studio.ai

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Google AI Studio REST interface.
 *
 * ALL API keys (both AQ. and AIza...) MUST authenticate strictly via the `x-goog-api-key`
 * HTTP header on `generativelanguage.googleapis.com` (never `?key=` query params).
 */
interface GeminiApiService {

    @Headers("Content-Type: application/json")
    @POST("v1beta/interactions")
    suspend fun pingInteraction(
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiInteractionRequest
    ): Response<ResponseBody>

    @Headers("Content-Type: application/json")
    @POST("v1beta/models/gemini-2.5-flash:generateContent")
    suspend fun generateContent(
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateContentRequest
    ): Response<GeminiGenerateContentResponse>
}
