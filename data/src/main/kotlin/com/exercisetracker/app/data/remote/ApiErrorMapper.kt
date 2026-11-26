package com.exercisetracker.app.data.remote

import com.exercisetracker.app.domain.model.ExerciseError
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Maps a transport/HTTP failure to a domain error. Never swallows cancellation:
 * a [CancellationException] is rethrown so structured concurrency keeps working.
 */
fun Throwable.toExerciseError(): ExerciseError = when (this) {
    is CancellationException -> throw this
    is ExerciseError -> this
    is HttpException -> when (code()) {
        401 -> ExerciseError.Unauthorized(this)
        403 -> ExerciseError.Forbidden(this)
        404 -> ExerciseError.NotFound(this)
        429 -> ExerciseError.RateLimited(this)
        in 500..599 -> ExerciseError.Server(this)
        else -> ExerciseError.Unknown(this)
    }
    // SocketTimeoutException and OkHttp's call timeout are InterruptedIOException.
    is InterruptedIOException -> ExerciseError.Timeout(this)
    is IOException -> ExerciseError.Network(this)
    is SerializationException -> ExerciseError.Unknown(this)
    else -> ExerciseError.Unknown(this)
}
