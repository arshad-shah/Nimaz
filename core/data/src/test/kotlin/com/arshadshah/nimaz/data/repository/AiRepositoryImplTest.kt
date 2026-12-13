package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.data.ai.AiApiClient
import com.arshadshah.nimaz.data.ai.IntegrityTokenProvider
import com.arshadshah.nimaz.data.ai.integrityRequestHash
import com.arshadshah.nimaz.domain.model.AiError
import com.arshadshah.nimaz.domain.model.AnswerConfidence
import com.arshadshah.nimaz.domain.repository.AiRequestException
import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.IOException
import java.util.UUID

class AiRepositoryImplTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private fun repo(
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(
            io.ktor.client.request.HttpRequestData,
        ) -> io.ktor.client.request.HttpResponseData,
    ): AiRepositoryImpl = repo(
        mockk<IntegrityTokenProvider>().also { coEvery { it.getToken(any()) } returns "debug-skip" },
        handler,
    )

    private fun repo(
        integrity: IntegrityTokenProvider,
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(
            io.ktor.client.request.HttpRequestData,
        ) -> io.ktor.client.request.HttpResponseData,
    ): AiRepositoryImpl {
        val client = HttpClient(MockEngine(handler)) {
            expectSuccess = false
            install(ContentNegotiation) { json(json) }
        }
        val apiClient = AiApiClient(client, "https://example.workers.dev", json)
        return AiRepositoryImpl(apiClient, integrity, json)
    }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `success maps answer, terms, refs and confidence`() = runTest {
        val body = """
            {"answer":" Patience is virtuous. ",
             "quranRefs":["2:153","garbage","39:10","2:153"],
             "hadithRefs":["bukhari:6018","Muslim:2999","not-a-ref","bukhari:6018","bukhari:0"],
             "terms":["patience"," sabr ","","patience"],
             "confidence":"medium"}
        """.trimIndent()
        val result = repo { respond(body, HttpStatusCode.OK, jsonHeaders()) }
            .assist("How do I show patience?")

        assertThat(result.isSuccess).isTrue()
        val assist = result.getOrThrow()
        assertThat(assist.answer).isEqualTo("Patience is virtuous.")
        assertThat(assist.confidence).isEqualTo(AnswerConfidence.MEDIUM)
        // Malformed refs and blank/duplicate terms are dropped.
        assertThat(assist.quranRefs.map { it.raw })
            .containsExactly("quran:2:153", "quran:39:10")
        assertThat(assist.hadithRefs.map { it.reference })
            .containsExactly("bukhari:6018", "muslim:2999")
        assertThat(assist.terms).containsExactly("patience", "sabr")
    }

    @Test
    fun `a response without hadithRefs (older Worker) still parses`() = runTest {
        val body = """
            {"answer":"Patience is virtuous.",
             "quranRefs":["2:153"],
             "terms":["patience"],
             "confidence":"high"}
        """.trimIndent()
        val result = repo { respond(body, HttpStatusCode.OK, jsonHeaders()) }
            .assist("q?")

        assertThat(result.getOrThrow().hadithRefs).isEmpty()
    }

    @Test
    fun `429 maps to RateLimited with retryAfterSeconds`() = runTest {
        val body = """
            {"error":{"code":"RATE_LIMITED","message":"slow down","retryAfterSeconds":3600}}
        """.trimIndent()
        val result = repo { respond(body, HttpStatusCode.TooManyRequests, jsonHeaders()) }
            .assist("q?")

        val error = (result.exceptionOrNull() as AiRequestException).error
        assertThat(error).isEqualTo(AiError.RateLimited(3600))
    }

    @Test
    fun `403 maps to Unverified`() = runTest {
        val body = """{"error":{"code":"ATTESTATION_FAILED","message":"not verified"}}"""
        val result = repo { respond(body, HttpStatusCode.Forbidden, jsonHeaders()) }
            .assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.Unverified)
    }

    @Test
    fun `503 maps to BudgetExceeded`() = runTest {
        val body = """{"error":{"code":"BUDGET_EXCEEDED","message":"resting"}}"""
        val result = repo { respond(body, HttpStatusCode.ServiceUnavailable, jsonHeaders()) }
            .assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.BudgetExceeded)
    }

    @Test
    fun `400 maps to Invalid`() = runTest {
        val body = """{"error":{"code":"INVALID_INPUT","message":"bad"}}"""
        val result = repo { respond(body, HttpStatusCode.BadRequest, jsonHeaders()) }
            .assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isInstanceOf(AiError.Invalid::class.java)
    }

    @Test
    fun `502 upstream maps to Unknown`() = runTest {
        val body = """{"error":{"code":"UPSTREAM_ERROR","message":"boom"}}"""
        val result = repo { respond(body, HttpStatusCode.BadGateway, jsonHeaders()) }
            .assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.Unknown)
    }

    @Test
    fun `unrecognized error code falls back to the http status`() = runTest {
        // An old client talking to a newer Worker (or vice versa) must degrade
        // gracefully: unknown code + 429 still reads as RateLimited.
        val body = """{"error":{"code":"SOMETHING_NEW","message":"?","retryAfterSeconds":10}}"""
        val result = repo { respond(body, HttpStatusCode.TooManyRequests, jsonHeaders()) }
            .assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.RateLimited(10))
    }

    @Test
    fun `transport failure maps to Network`() = runTest {
        val result = repo { throw IOException("offline") }.assist("q?")
        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.Network)
    }

    @Test
    fun `no persistent id goes out - each question carries a fresh one-off deviceId`() = runTest {
        // #723: the Worker's envelope still requires `deviceId` (8..128 chars) but ignores it, so
        // the app sends a new random UUID per request. Two questions from the same install must
        // never share one, or every question becomes linkable in transit and in edge logs.
        val bodies = mutableListOf<JsonObject>()
        val ok = """{"answer":"a","quranRefs":[],"terms":[],"confidence":"low"}"""
        val repo = repo { request ->
            bodies += json.parseToJsonElement(
                request.body.toByteArray().decodeToString(),
            ).jsonObject
            respond(ok, HttpStatusCode.OK, jsonHeaders())
        }

        repo.assist("first question?")
        repo.assist("second question?")

        assertThat(bodies).hasSize(2)
        // The envelope carries exactly what the Worker's schema names — nothing extra.
        bodies.forEach {
            assertThat(it.keys)
                .containsExactly("capability", "integrityToken", "deviceId", "input")
        }
        val ids = bodies.map { it.getValue("deviceId").jsonPrimitive.content }
        // Generated, not borrowed from the OS (ANDROID_ID is 16 hex chars), and schema-valid.
        ids.forEach {
            assertThat(UUID.fromString(it).toString()).isEqualTo(it)
            assertThat(it.length in 8..128).isTrue()
        }
        assertThat(ids[0]).isNotEqualTo(ids[1])
        assertThat(bodies[0].getValue("input").jsonObject.keys).containsExactly("question")
    }

    @Test
    fun `the integrity token is requested for exactly the request it travels with`() = runTest {
        // #708: the Worker recomputes this hash from the envelope; any mismatch is a 403.
        val hashes = mutableListOf<String>()
        val integrity = mockk<IntegrityTokenProvider>()
        coEvery { integrity.getToken(capture(hashes)) } returns "debug-skip"
        var body: JsonObject? = null
        val repo = repo(integrity) { request ->
            body = json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            respond(
                """{"answer":"a","quranRefs":[],"terms":[],"confidence":"low"}""",
                HttpStatusCode.OK,
                jsonHeaders(),
            )
        }

        repo.assist("What is zakat?")

        val sent = body!!
        assertThat(hashes).containsExactly(
            integrityRequestHash(
                sent.getValue("capability").jsonPrimitive.content,
                sent.getValue("deviceId").jsonPrimitive.content,
                sent.getValue("input").jsonObject.getValue("question").jsonPrimitive.content,
            ),
        )
    }

    @Test
    fun `a 200 the app cannot read is a server problem, not the network`() = runTest {
        // #733: a Worker contract change used to surface as "check your connection".
        val result = repo { respond("""{"renamed":"field"}""", HttpStatusCode.OK, jsonHeaders()) }
            .assist("q")

        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.Unknown)
    }

    @Test
    fun `a 200 with a non-JSON body is a server problem too`() = runTest {
        val result = repo { respond("<html>oops</html>", HttpStatusCode.OK, jsonHeaders()) }
            .assist("q")

        assertThat((result.exceptionOrNull() as AiRequestException).error)
            .isEqualTo(AiError.Unknown)
    }
}
