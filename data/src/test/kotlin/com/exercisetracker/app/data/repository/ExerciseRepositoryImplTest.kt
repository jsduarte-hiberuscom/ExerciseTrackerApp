package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.FakeClock
import com.exercisetracker.app.data.cache.TimedCache
import com.exercisetracker.app.data.remote.FreeExerciseDto
import com.exercisetracker.app.domain.model.ExerciseError
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import kotlin.coroutines.cancellation.CancellationException

class ExerciseRepositoryImplTest {

    private val api = FakeFreeExerciseDbApi()
    private val clock = FakeClock(now = 1_000L)
    private val repository = ExerciseRepositoryImpl(api, clock)
    private val ttl = TimedCache.DEFAULT_TTL_MILLIS

    private fun dto(id: String, name: String = "Exercise $id") = FreeExerciseDto(id = id, name = name)

    private fun http(code: Int) =
        HttpException(Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType())))

    @Test
    fun `search filters the downloaded catalog locally`() = runTest {
        api.result = { listOf(dto("1", "Bench Press"), dto("2", "Squat")) }

        val result = repository.search("  BENCH ").getOrThrow()

        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun `several searches and details share one download while the cache is valid`() = runTest {
        api.result = { listOf(dto("1", "Bench Press"), dto("2", "Squat")) }

        repository.search("bench")
        repository.search("squat")
        repository.getById("1")

        assertEquals(1, api.calls)
    }

    @Test
    fun `catalog reloads and updates after ttl expires`() = runTest {
        api.result = { listOf(dto("1", "Bench Press")) }
        repository.search("bench")

        clock.advanceBy(ttl - 1)
        repository.search("bench")
        assertEquals(1, api.calls)

        api.result = { listOf(dto("2", "Bench Dip")) }
        clock.advanceBy(1)
        val refreshed = repository.search("bench").getOrThrow()

        assertEquals(2, api.calls)
        assertEquals(listOf("2"), refreshed.map { it.id })
        assertEquals(listOf("2"), repository.search("bench").getOrThrow().map { it.id })
        assertEquals(2, api.calls)
    }

    @Test
    fun `errors are not cached and the next call retries`() = runTest {
        api.result = { throw http(429) }
        assertTrue(repository.search("bench").exceptionOrNull() is ExerciseError.RateLimited)

        api.result = { listOf(dto("1", "Bench Press")) }
        val retry = repository.search("bench")

        assertEquals(2, api.calls)
        assertEquals(1, retry.getOrThrow().size)
    }

    @Test
    fun `HTTP errors map to domain errors for both search and detail`() = runTest {
        api.result = { throw http(500) }
        assertTrue(repository.search("bench").exceptionOrNull() is ExerciseError.Server)
        assertTrue(repository.getById("1").exceptionOrNull() is ExerciseError.Server)
    }

    @Test
    fun `query without matches is an empty success`() = runTest {
        api.result = { listOf(dto("1", "Bench Press")) }

        assertEquals(emptyList<Any>(), repository.search("zzz").getOrThrow())
    }

    @Test
    fun `blank query returns empty without network`() = runTest {
        assertEquals(emptyList<Any>(), repository.search("   ").getOrThrow())
        assertEquals(0, api.calls)
    }

    @Test
    fun `detail is resolved from the catalog and ids are trimmed`() = runTest {
        api.result = { listOf(dto("7", "Row")) }

        assertEquals("Row", repository.getById(" 7 ").getOrThrow().name)
        assertEquals(1, api.calls)
    }

    @Test
    fun `unknown detail id is NotFound`() = runTest {
        api.result = { listOf(dto("1")) }

        assertTrue(repository.getById("99").exceptionOrNull() is ExerciseError.NotFound)
    }

    @Test
    fun `blank detail id fails with NotFound without network`() = runTest {
        assertTrue(repository.getById("  ").exceptionOrNull() is ExerciseError.NotFound)
        assertEquals(0, api.calls)
    }

    @Test
    fun `concurrent requests trigger a single download`() = runTest {
        api.result = {
            delay(100)
            listOf(dto("1", "Bench Press"))
        }

        val results = listOf(
            async { repository.search("bench") },
            async { repository.search("press") },
            async { repository.getById("1") },
        ).awaitAll()

        assertTrue(results.all { it.isSuccess })
        assertEquals(1, api.calls)
    }

    @Test
    fun `cancellation is rethrown, not wrapped, and does not poison the next call`() = runTest {
        api.result = { throw CancellationException("cancelled") }

        try {
            repository.search("bench")
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
        try {
            repository.getById("1")
            fail("expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }

        api.result = { listOf(dto("1", "Bench Press")) }
        assertEquals(1, repository.search("bench").getOrThrow().size)
    }
}
