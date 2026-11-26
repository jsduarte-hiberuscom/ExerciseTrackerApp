package com.exercisetracker.app.domain.model

sealed class ExerciseError(message: String? = null, cause: Throwable? = null) :
    Exception(message, cause) {

    class Network(cause: Throwable? = null) : ExerciseError("Network error", cause)
    class Timeout(cause: Throwable? = null) : ExerciseError("Request timed out", cause)
    class Unauthorized(cause: Throwable? = null) : ExerciseError("Unauthorized", cause)
    class Forbidden(cause: Throwable? = null) : ExerciseError("Forbidden", cause)
    class RateLimited(cause: Throwable? = null) : ExerciseError("Rate limit exceeded", cause)
    class NotFound(cause: Throwable? = null) : ExerciseError("Not found", cause)
    class Server(cause: Throwable? = null) : ExerciseError("Server error", cause)
    class Unknown(cause: Throwable? = null) : ExerciseError("Unknown error", cause)
}
