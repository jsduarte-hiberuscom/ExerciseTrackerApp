package com.exercisetracker.app.data.cache

import android.os.SystemClock

fun interface Clock {
    fun nowMillis(): Long
}

object MonotonicClock : Clock {
    override fun nowMillis(): Long = SystemClock.elapsedRealtime()
}
