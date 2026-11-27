package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.data.cache.TimedCache
import com.exercisetracker.app.data.cache.normalizeQuery
import com.exercisetracker.app.data.remote.FreeExerciseDbApi
import com.exercisetracker.app.data.remote.toDomain
import com.exercisetracker.app.data.remote.toExerciseError
import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/**
 * Downloads the whole catalog once and keeps it in memory for [ttlMillis] (default 5 min):
 * with a valid cache there is no network call, once it expires the next request reloads it.
 * Search and detail are resolved locally from that catalog. Failures are never cached.
 */
class ExerciseRepositoryImpl(
    private val api: FreeExerciseDbApi,
    clock: Clock,
    ttlMillis: Long = TimedCache.DEFAULT_TTL_MILLIS,
) : ExerciseRepository {

    private val catalogCache = TimedCache<String, ExerciseCatalog>(clock, ttlMillis, maxEntries = 1)

    // A single download at a time: concurrent callers wait and then hit the cache.
    private val loadLock = Mutex()

    override suspend fun search(query: String): Result<List<Exercise>> {
        val key = normalizeQuery(query)
        if (key.isEmpty()) return Result.success(emptyList())
        val catalog = loadCatalog().getOrElse { return Result.failure(it) }
        return Result.success(catalog.search(key))
    }

    override suspend fun getById(id: String): Result<ExerciseDetail> {
        val key = id.trim()
        if (key.isEmpty()) return Result.failure(ExerciseError.NotFound())
        val catalog = loadCatalog().getOrElse { return Result.failure(it) }
        val detail = catalog.find(key) ?: return Result.failure(ExerciseError.NotFound())
        return Result.success(detail)
    }

    private suspend fun loadCatalog(): Result<ExerciseCatalog> {
        catalogCache.get(CATALOG_KEY)?.let { return Result.success(it) }
        return loadLock.withLock {
            catalogCache.get(CATALOG_KEY)?.let { return@withLock Result.success(it) }
            try {
                val catalog = ExerciseCatalog(api.getAll().toDomain())
                catalogCache.put(CATALOG_KEY, catalog)
                Result.success(catalog)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e.toExerciseError())
            }
        }
    }

    private companion object {
        const val CATALOG_KEY = "catalog"
    }
}
