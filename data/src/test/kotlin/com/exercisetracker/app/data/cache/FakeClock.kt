package com.exercisetracker.app.data.cache

class FakeClock(var now: Long = 0L) : Clock {
    override fun nowMillis(): Long = now

    fun advanceBy(millis: Long) {
        now += millis
    }
}
