package com.chromapro.studio.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Url

interface GeminiApiService {

    /**
     * Supports dynamic full-URL routing between:
     * - Vertex AI Express Mode (AQ.* keys): aiplatform.googleapis.com
     * - Google AI Studio (AIza* and standard keys): generativelanguage.googleapis.com
     */
    @POST
    suspend fun generateContent(
        @Url fullUrl: String,
        @Body request: GeminiGenerateContentRequest
    ): Response<GeminiGenerateContentResponse>
}
