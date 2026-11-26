package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.FakeClock
import com.exercisetracker.app.data.cache.TimedCache
import com.exercisetracker.app.data.remote.ExerciseDetailDto
import com.exercisetracker.app.data.remote.ExerciseDto
import com.exercisetracker.app.domain.model.ExerciseError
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

    private val api = FakeWorkoutXApi()
    private val clock = FakeClock(now = 1_000L)
    private val repository = ExerciseRepositoryImpl(api, clock)
    private val ttl = TimedCache.DEFAULT_TTL_MILLIS

    private fun dto(id: String, name: String = "N$id") = ExerciseDto(id = id, name = name)

    private fun http(code: Int) =
        HttpException(Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType())))

    @Test
    fun `second search with same normalized query does not hit the network`() = runTest {
        api.searchResult = { listOf(dto("1")) }

        val first = repository.search("Bench  Press").getOrThrow()
        val second = repository.search(" bench press ").getOrThrow()

        assertEquals(first, second)
        assertEquals(listOf("bench press"), api.searchCalls)
    }

    @Test
    fun `search reloads and updates after ttl expires`() = runTest {
        api.searchResult = { listOf(dto("1")) }
        repository.search("bench")

        clock.advanceBy(ttl - 1)
        repository.search("bench")
        assertEquals(1, api.searchCalls.size)

        api.searchResult = { listOf(dto("2")) }
        clock.advanceBy(1)
        val refreshed = repository.search("bench").getOrThrow()

        assertEquals(2, api.searchCalls.size)
        assertEquals(listOf("2"), refreshed.map { it.id })
        assertEquals(listOf("2"), repository.search("bench").getOrThrow().map { it.id })
        assertEquals(2, api.searchCalls.size)
    }

    @Test
    fun `different queries are cached independently`() = runTest {
        repository.search("bench")
        repository.search("squat")

        assertEquals(listOf("bench", "squat"), api.searchCalls)
    }

    @Test
    fun `errors are not cached`() = runTest {
        api.searchResult = { throw http(429) }
        assertTrue(repository.search("bench").exceptionOrNull() is ExerciseError.RateLimited)

        api.searchResult = { listOf(dto("1")) }
        val retry = repository.search("bench")

        assertEquals(2, api.searchCalls.size)
        assertEquals(1, retry.getOrThrow().size)
    }

    @Test
    fun `404 on search yields cached empty list`() = runTest {
        api.searchResult = { throw http(404) }

        assertEquals(emptyList<Any>(), repository.search("zzz").getOrThrow())
        assertEquals(emptyList<Any>(), repository.search("zzz").getOrThrow())
        assertEquals(1, api.searchCalls.size)
    }

    @Test
    fun `blank query returns empty without network`() = runTest {
        assertEquals(emptyList<Any>(), repository.search("   ").getOrThrow())
        assertTrue(api.searchCalls.isEmpty())
    }

    @Test
    fun `detail is cached and reloaded after ttl`() = runTest {
        repository.getById("7")
        repository.getById("7")
        assertEquals(listOf("7"), api.detailCalls)

        clock.advanceBy(ttl)
        repository.getById("7")

        assertEquals(listOf("7", "7"), api.detailCalls)
    }

    @Test
    fun `detail error is not cached and 404 is NotFound`() = runTest {
        api.detailResult = { throw http(404) }
        assertTrue(repository.getById("9").exceptionOrNull() is ExerciseError.NotFound)

        repository.getById("9")

        assertEquals(2, api.detailCalls.size)
    }

    @Test
    fun `detail ttl boundary keeps cache until expiry and refresh updates content`() = runTest {
        api.detailResult = { ExerciseDetailDto(id = it, name = "Old") }
        assertEquals("Old", repository.getById("7").getOrThrow().name)

        clock.advanceBy(ttl - 1)
        assertEquals("Old", repository.getById("7").getOrThrow().name)
        assertEquals(1, api.detailCalls.size)

        api.detailResult = { ExerciseDetailDto(id = it, name = "New") }
        clock.advanceBy(1)
        assertEquals("New", repository.getById("7").getOrThrow().name)
        assertEquals("New", repository.getById("7").getOrThrow().name)
        assertEquals(2, api.detailCalls.size)
    }

    @Test
    fun `detail ids are cached independently and trimmed for the key`() = runTest {
        repository.getById("1")
        repository.getById(" 1 ")
        repository.getById("2")

        assertEquals(listOf("1", "2"), api.detailCalls)
    }

    @Test
    fun `blank detail id fails with NotFound without network`() = runTest {
        assertTrue(repository.getById("  ").exceptionOrNull() is ExerciseError.NotFound)
        assertTrue(api.detailCalls.isEmpty())
    }

    @Test
    fun `detail 429 is RateLimited, makes a single call and is not cached`() = runTest {
        api.detailResult = { throw http(429) }
        assertTrue(repository.getById("3").exceptionOrNull() is ExerciseError.RateLimited)
        assertEquals(1, api.detailCalls.size)

        api.detailResult = { ExerciseDetailDto(id = it, name = "Ok") }
        assertEquals("Ok", repository.getById("3").getOrThrow().name)
        assertEquals(2, api.detailCalls.size)
    }

    @Test
    fun `detail 404 is a single call with no automatic retry`() = runTest {
        api.detailResult = { throw http(404) }
        repository.getById("9")
        assertEquals(1, api.detailCalls.size)
    }

    @Test
    fun `cancellation is rethrown and not wrapped`() = runTest {
        api.searchResult = { throw CancellationException("cancelled") }
        api.detailResult = { throw CancellationException("cancelled") }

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
    }
}
