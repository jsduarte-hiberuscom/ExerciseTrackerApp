package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.data.cache.TimedCache
import com.exercisetracker.app.data.cache.normalizeQuery
import com.exercisetracker.app.data.remote.WorkoutXApi
import com.exercisetracker.app.data.remote.toDomain
import com.exercisetracker.app.data.remote.toExerciseError
import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException

/**
 * In-memory cache per normalized query (search) and per id (detail), TTL 5 min.
 * Only successes are cached (a 404 on search is a success with an empty list).
 */
class ExerciseRepositoryImpl(
    private val api: WorkoutXApi,
    clock: Clock,
    ttlMillis: Long = TimedCache.DEFAULT_TTL_MILLIS,
) : ExerciseRepository {

    private val searchCache = TimedCache<String, List<Exercise>>(clock, ttlMillis)
    private val detailCache = TimedCache<String, ExerciseDetail>(clock, ttlMillis)

    override suspend fun search(query: String): Result<List<Exercise>> {
        val key = normalizeQuery(query)
        if (key.isEmpty()) return Result.success(emptyList())
        searchCache.get(key)?.let { return Result.success(it) }
        return try {
            val items = api.searchByName(key).data.orEmpty().toDomain()
            searchCache.put(key, items)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 404) {
                searchCache.put(key, emptyList())
                Result.success(emptyList())
            } else {
                Result.failure(e.toExerciseError())
            }
        } catch (e: Exception) {
            debugLog("search('$key') failed", e)
            Result.failure(e.toExerciseError())
        }
    }

    override suspend fun getById(id: String): Result<ExerciseDetail> {
        val key = id.trim()
        if (key.isEmpty()) return Result.failure(ExerciseError.NotFound())
        detailCache.get(key)?.let { return Result.success(it) }
        return try {
            val detail = api.getExercise(key).toDomain(requestedId = key)
            detailCache.put(key, detail)
            Result.success(detail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            debugLog("getById('$key') failed", e)
            Result.failure(e.toExerciseError())
        }
    }

    // TEMPORARY: remove once the unexpected-error cause is found.
    // runCatching because android.util.Log is not mocked in JVM unit tests.
    private fun debugLog(message: String, e: Throwable) {
        runCatching { android.util.Log.e("ExerciseRepo", message, e) }
    }
}
