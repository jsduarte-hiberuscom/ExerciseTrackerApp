package com.exercisetracker.app.data.remote

import com.exercisetracker.app.data.cache.FakeClock
import com.exercisetracker.app.data.repository.ExerciseRepositoryImpl
import com.exercisetracker.app.domain.model.ExerciseError
import kotlinx.coroutines.runBlocking
import okhttp3.ConnectionSpec
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class WorkoutXApiTest {

    private lateinit var server: MockWebServer
    private val key = "secret-test-key"

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun client(apiKey: String = key, readTimeoutMs: Long? = null) =
        WorkoutXApiFactory.buildClient(
            apiKey = apiKey,
            enableLogging = false,
            connectionSpecs = listOf(ConnectionSpec.CLEARTEXT),
        ).let { c ->
            if (readTimeoutMs == null) {
                c
            } else {
                c.newBuilder().readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS).build()
            }
        }

    private fun api(apiKey: String = key, readTimeoutMs: Long? = null) =
        WorkoutXApiFactory.create(server.url("/v1/").toString(), client(apiKey, readTimeoutMs))

    private fun repository(readTimeoutMs: Long? = null) =
        ExerciseRepositoryImpl(api(readTimeoutMs = readTimeoutMs), FakeClock())

    private fun json(code: Int, body: String) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun `search hits the name path, sends key in header only and tolerates unknown or null fields`() =
        runBlocking {
            server.enqueue(
                json(
                    200,
                    """{"total":46,"count":2,"data":[
                        {"id":"0001","name":"Bench Press","bodyPart":null,"unknown":{"a":1},"target":"pectorals"},
                        {"id":12,"name":"Squat"}]}""",
                ),
            )

            val result = api().searchByName("bench press")

            assertEquals(46, result.total)
            assertEquals(listOf("0001", "12"), result.data.orEmpty().map { it.id })
            val request = server.takeRequest()
            assertEquals("/v1/exercises/name/bench%20press", request.path)
            assertEquals(key, request.getHeader(API_KEY_HEADER))
            assertFalse(request.requestUrl.toString().contains(key))
        }

    @Test
    fun `detail hits the exercise path and parses`() = runBlocking {
        server.enqueue(
            json(200, """{"id":"5","name":"Row","instructions":["a","b"],"secondaryMuscles":null,"extra":1}"""),
        )

        val dto = api().getExercise("5")

        assertEquals("/v1/exercises/exercise/5", server.takeRequest().path)
        assertEquals(listOf("a", "b"), dto.instructions)
        assertNull(dto.secondaryMuscles)
    }

    @Test
    fun `detail id with special characters is percent encoded in a single path segment`() = runBlocking {
        server.enqueue(json(200, """{"id":"x","name":"Row"}"""))

        api().getExercise("a/b?c#d e")

        val request = server.takeRequest()
        assertEquals("/v1/exercises/exercise/a%2Fb%3Fc%23d%20e", request.path)
    }

    @Test
    fun `blank key sends no key header`() = runBlocking {
        server.enqueue(json(200, """{"total":0,"count":0,"data":[]}"""))

        api(apiKey = "").searchByName("ab")

        assertNull(server.takeRequest().getHeader(API_KEY_HEADER))
    }

    @Test
    fun `production client rejects cleartext http`() {
        val prod = WorkoutXApiFactory.buildClient(key, enableLogging = false)
        val api = WorkoutXApiFactory.create(server.url("/v1/").toString(), prod)

        val error = runCatching { runBlocking { api.searchByName("ab") } }.exceptionOrNull()

        assertTrue("$error", error is IOException)
        assertEquals(0, server.requestCount)
    }

    private fun assertDetailFails(code: Int, check: (Throwable?) -> Boolean) = runBlocking {
        server.enqueue(json(code, """{"error":"x","message":"y","status":$code}"""))
        val result = repository().getById("1")
        assertTrue("code $code -> ${result.exceptionOrNull()}", check(result.exceptionOrNull()))
    }

    @Test
    fun `401 maps to Unauthorized`() = assertDetailFails(401) { it is ExerciseError.Unauthorized }

    @Test
    fun `403 maps to Forbidden`() = assertDetailFails(403) { it is ExerciseError.Forbidden }

    @Test
    fun `404 on detail maps to NotFound`() = assertDetailFails(404) { it is ExerciseError.NotFound }

    @Test
    fun `429 maps to RateLimited`() = assertDetailFails(429) { it is ExerciseError.RateLimited }

    @Test
    fun `500 and 503 map to Server`() {
        assertDetailFails(500) { it is ExerciseError.Server }
        assertDetailFails(503) { it is ExerciseError.Server }
    }

    @Test
    fun `other 4xx maps to Unknown`() = assertDetailFails(418) { it is ExerciseError.Unknown }

    @Test
    fun `404 on search is an empty success`() = runBlocking {
        server.enqueue(json(404, """{"error":"not_found","message":"none","status":404}"""))

        val result = repository().search("zzzz")

        assertEquals(emptyList<Any>(), result.getOrThrow())
    }

    @Test
    fun `search error codes map the same way`() = runBlocking {
        server.enqueue(json(429, "{}"))

        assertTrue(repository().search("bench").exceptionOrNull() is ExerciseError.RateLimited)
    }

    @Test
    fun `malformed json maps to Unknown`() = runBlocking {
        server.enqueue(json(200, "not json"))

        assertTrue(repository().search("bench").exceptionOrNull() is ExerciseError.Unknown)
    }

    @Test
    fun `read timeout maps to Timeout`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        val result = repository(readTimeoutMs = 200).search("bench")

        assertTrue("${result.exceptionOrNull()}", result.exceptionOrNull() is ExerciseError.Timeout)
    }

    @Test
    fun `dropped connection maps to Network`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = repository().search("bench")

        assertTrue("${result.exceptionOrNull()}", result.exceptionOrNull() is ExerciseError.Network)
    }
}
