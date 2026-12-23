package com.chromapro.studio

import com.chromapro.studio.ai.GeminiApiService
import com.chromapro.studio.ai.GeminiCandidate
import com.chromapro.studio.ai.GeminiColoristClient
import com.chromapro.studio.ai.GeminiContent
import com.chromapro.studio.ai.GeminiGenerateContentRequest
import com.chromapro.studio.ai.GeminiGenerateContentResponse
import com.chromapro.studio.ai.GeminiInteractionRequest
import com.chromapro.studio.ai.GeminiPart
import com.chromapro.studio.media.VideoMetadataAnalyzer
import com.chromapro.studio.security.ApiKeyStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class GeminiSchemaAndParsingTest {

    @Test
    fun cleansClipboardNewlinesAndMasksAqOrArbitraryKeys() {
        val pastedWithNewlines = "  AQ.Ab8RN6\nSampleKey\r\n1234  "
        val cleaned = ApiKeyStore.cleanKeyInput(pastedWithNewlines)
        assertEquals("AQ.Ab8RN6SampleKey1234", cleaned)
        assertEquals("AQ.Ab8••••••1234", ApiKeyStore.maskKey(cleaned))

        val arbitrary = ApiKeyStore.cleanKeyInput("custom_token_9999")
        assertEquals("custom_token_9999", arbitrary)
        assertEquals("custom••••••9999", ApiKeyStore.maskKey(arbitrary))
    }

    @Test
    fun routesBothAqAndAizaKeysToGoogleAiStudioHeaderAuth() {
        val aqKey = "AQ.Ab8RN6SampleStudioKey123"
        val aizaKey = "AIzaSySampleStudioKey456"

        assertEquals("Google AI Studio (Header Auth)", GeminiColoristClient.detectEndpointLabel(aqKey))
        assertEquals("Google AI Studio (Header Auth)", GeminiColoristClient.detectEndpointLabel(aizaKey))
        assertTrue(GeminiColoristClient.AI_STUDIO_BASE_URL.startsWith("https://generativelanguage.googleapis.com/"))
        assertFalse(GeminiColoristClient.INTERACTIONS_ENDPOINT.contains("?key="))
        assertFalse(GeminiColoristClient.GENERATE_CONTENT_ENDPOINT.contains("?key="))
        assertFalse(GeminiColoristClient.GENERATE_CONTENT_ENDPOINT.contains("aiplatform.googleapis.com"))
    }

    @Test
    fun testApiKeySendsAqKeyViaHeaderToInteractionsAndFallsBackToGenerateContent() = runTest {
        var capturedHeaderOnInteractions: String? = null
        var capturedModelOnInteractions: String? = null
        var capturedHeaderOnFallback: String? = null

        val fakeService = object : GeminiApiService {
            override suspend fun pingInteraction(
                apiKey: String,
                request: GeminiInteractionRequest
            ): Response<ResponseBody> {
                capturedHeaderOnInteractions = apiKey
                capturedModelOnInteractions = request.model
                return Response.error(
                    404,
                    """{"error":{"code":404,"message":"model not found"}}""".toResponseBody("application/json".toMediaType())
                )
            }

            override suspend fun generateContent(
                apiKey: String,
                request: GeminiGenerateContentRequest
            ): Response<GeminiGenerateContentResponse> {
                capturedHeaderOnFallback = apiKey
                return Response.success(
                    GeminiGenerateContentResponse(
                        candidates = listOf(
                            GeminiCandidate(
                                content = GeminiContent(parts = listOf(GeminiPart(text = "OK")))
                            )
                        )
                    )
                )
            }
        }

        val client = GeminiColoristClient(fakeService)
        val result = client.testApiKey("  AQ.TestHeaderKey999\n")

        assertTrue(result.success)
        assertEquals(200, result.httpCode)
        assertEquals("Google AI Studio (Header Auth)", result.endpointLabel)
        assertEquals("AQ.TestHeaderKey999", capturedHeaderOnInteractions)
        assertEquals("gemini-4-hydrogen", capturedModelOnInteractions)
        assertEquals("AQ.TestHeaderKey999", capturedHeaderOnFallback)
    }

    @Test
    fun extractsStructuredErrorMessageFromApiErrorJson() {
        val raw = """{"error":{"code":403,"message":"API key not valid. Please pass a valid API key.","status":"PERMISSION_DENIED"}}"""
        assertEquals(
            "API key not valid. Please pass a valid API key.",
            GeminiColoristClient.extractErrorMessage(raw)
        )
    }

    @Test
    fun responseSchemaContainsAllRequiredColoristFields() {
        val schema = GeminiColoristClient.buildGradingResponseSchema()
        val required = schema["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()
        val properties = schema["properties"]!!.jsonObject.keys

        val expected = setOf(
            "exposure",
            "contrast",
            "saturation",
            "vibrance",
            "warmth",
            "highlights",
            "shadows",
            "sharpness",
            "skinToneProtect",
            "reasoning"
        )

        assertEquals(expected, required)
        assertEquals(expected, properties)
    }

    @Test
    fun parsesStrictAndMarkdownFencedJsonWithClamping() {
        val fencedPayload = """
            ```json
            {
              "exposure": 0.35,
              "contrast": 1.15,
              "saturation": 1.08,
              "vibrance": 0.22,
              "warmth": 0.12,
              "highlights": -0.25,
              "shadows": 0.18,
              "sharpness": 0.15,
              "skinToneProtect": true,
              "reasoning": "Balanced skin tones and recovered sky highlights."
            }
            ```
        """.trimIndent()

        val parsed = GeminiColoristClient.parseGradingJson(fencedPayload)
        assertEquals(0.35f, parsed.exposure, 0.001f)
        assertEquals(1.15f, parsed.contrast, 0.001f)
        assertEquals(1.08f, parsed.saturation, 0.001f)
        assertEquals(0.22f, parsed.vibrance, 0.001f)
        assertEquals(0.12f, parsed.warmth, 0.001f)
        assertEquals(-0.25f, parsed.highlights, 0.001f)
        assertEquals(0.18f, parsed.shadows, 0.001f)
        assertEquals(0.15f, parsed.sharpness, 0.001f)
        assertTrue(parsed.skinToneProtect)
        assertEquals("Balanced skin tones and recovered sky highlights.", parsed.reasoning)
    }

    @Test
    fun keyframeSelectionExtractsBetweenOneAndThreeFrames() {
        assertEquals(1, VideoMetadataAnalyzer.selectKeyframeTimestampsUs(2_000L).size)
        assertEquals(2, VideoMetadataAnalyzer.selectKeyframeTimestampsUs(5_000L).size)
        assertEquals(3, VideoMetadataAnalyzer.selectKeyframeTimestampsUs(30_000L).size)
    }
}
