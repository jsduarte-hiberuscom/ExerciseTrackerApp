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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class FreeExerciseDbApiTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun client(readTimeoutMs: Long? = null) =
        FreeExerciseDbApiFactory.buildClient(
            enableLogging = false,
            connectionSpecs = listOf(ConnectionSpec.CLEARTEXT),
        ).let { c ->
            if (readTimeoutMs == null) c else c.newBuilder().readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS).build()
        }

    private fun api(readTimeoutMs: Long? = null) =
        FreeExerciseDbApiFactory.create(server.url("/").toString(), client(readTimeoutMs))

    private fun repository(readTimeoutMs: Long? = null) =
        ExerciseRepositoryImpl(api(readTimeoutMs), FakeClock())

    private fun json(code: Int, body: String) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    // Real shape of dist/exercises.json: bare array, nulls for force/mechanic/equipment.
    private val sample = """[
        {"name":"3/4 Sit-Up","force":"pull","level":"beginner","mechanic":"compound","equipment":"body only",
         "primaryMuscles":["abdominals"],"secondaryMuscles":[],
         "instructions":["Lie down.","Repeat."],"category":"strength",
         "images":["3_4_Sit-Up/0.jpg","3_4_Sit-Up/1.jpg"],"id":"3_4_Sit-Up"},
        {"name":"Neck Stretch","force":null,"level":"beginner","mechanic":null,"equipment":null,
         "primaryMuscles":["neck"],"secondaryMuscles":[],"instructions":[],"category":"stretching",
         "images":[],"id":"Neck_Stretch","unknown":{"a":1}}
    ]"""

    @Test
    fun `getAll requests the catalog path, sends no credentials and parses the bare array`() = runBlocking {
        server.enqueue(json(200, sample))

        val result = api().getAll()

        val request = server.takeRequest()
        assertEquals("/yuhonas/free-exercise-db/main/dist/exercises.json", request.path)
        assertNull(request.getHeader("X-WorkoutX-Key"))
        assertNull(request.getHeader("Authorization"))
        assertEquals(listOf("3_4_Sit-Up", "Neck_Stretch"), result.map { it.id })
        assertNull(result[1].equipment)
        assertNull(result[1].force)
    }

    @Test
    fun `repository searches and opens detail from the parsed catalog`() = runBlocking {
        server.enqueue(json(200, sample))
        val repository = repository()

        val found = repository.search("sit up").getOrThrow()
        val detail = repository.getById("Neck_Stretch").getOrThrow()

        assertEquals(listOf("3_4_Sit-Up"), found.map { it.id })
        assertEquals("neck", detail.target)
        assertEquals("", detail.equipment)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `production client rejects cleartext http`() {
        val prod = FreeExerciseDbApiFactory.buildClient(enableLogging = false)
        val api = FreeExerciseDbApiFactory.create(server.url("/").toString(), prod)

        val error = runCatching { runBlocking { api.getAll() } }.exceptionOrNull()

        assertTrue("$error", error is IOException)
        assertEquals(0, server.requestCount)
    }

    private fun assertFails(code: Int, check: (Throwable?) -> Boolean) = runBlocking {
        server.enqueue(json(code, "{}"))
        val result = repository().search("bench")
        assertTrue("code $code -> ${result.exceptionOrNull()}", check(result.exceptionOrNull()))
    }

    @Test
    fun `429 maps to RateLimited`() = assertFails(429) { it is ExerciseError.RateLimited }

    @Test
    fun `404 maps to NotFound`() = assertFails(404) { it is ExerciseError.NotFound }

    @Test
    fun `500 and 503 map to Server`() {
        assertFails(500) { it is ExerciseError.Server }
        assertFails(503) { it is ExerciseError.Server }
    }

    @Test
    fun `other 4xx maps to Unknown`() = assertFails(418) { it is ExerciseError.Unknown }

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
