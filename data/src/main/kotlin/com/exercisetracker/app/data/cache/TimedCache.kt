package com.exercisetracker.app.data.cache

class TimedCache<K : Any, V : Any>(
    private val clock: Clock,
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private class Entry<V>(val value: V, val storedAt: Long)

    init {
        require(ttlMillis > 0) { "ttlMillis must be positive" }
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val entries = LinkedHashMap<K, Entry<V>>(16, 0.75f, true)
    private val lock = Any()

    fun get(key: K): V? = synchronized(lock) {
        val entry = entries[key] ?: return null
        if (clock.nowMillis() - entry.storedAt >= ttlMillis) {
            entries.remove(key)
            return null
        }
        entry.value
    }

    fun put(key: K, value: V) {
        synchronized(lock) {
            entries[key] = Entry(value, clock.nowMillis())
            while (entries.size > maxEntries) {
                val eldest = entries.keys.iterator()
                eldest.next()
                eldest.remove()
            }
        }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    companion object {
        const val DEFAULT_TTL_MILLIS: Long = 5 * 60 * 1000L
        const val DEFAULT_MAX_ENTRIES: Int = 50
    }
}
