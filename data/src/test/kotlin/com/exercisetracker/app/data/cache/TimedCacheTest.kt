package com.exercisetracker.app.data.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimedCacheTest {

    private val clock = FakeClock(now = 1_000L)
    private val ttl = TimedCache.DEFAULT_TTL_MILLIS

    private fun cache(maxEntries: Int = 10) =
        TimedCache<String, String>(clock = clock, maxEntries = maxEntries)

    @Test
    fun `default ttl is 5 minutes`() {
        assertEquals(300_000L, ttl)
    }

    @Test
    fun `missing key returns null`() {
        assertNull(cache().get("x"))
    }

    @Test
    fun `hit before ttl`() {
        val cache = cache()
        cache.put("k", "v")

        clock.advanceBy(ttl - 1)

        assertEquals("v", cache.get("k"))
    }

    @Test
    fun `miss exactly at ttl`() {
        val cache = cache()
        cache.put("k", "v")

        clock.advanceBy(ttl)

        assertNull(cache.get("k"))
    }

    @Test
    fun `miss after ttl and entry is evicted`() {
        val cache = cache()
        cache.put("k", "v")

        clock.advanceBy(ttl + 1)

        assertNull(cache.get("k"))
        clock.now = 1_000L
        assertNull(cache.get("k"))
    }

    @Test
    fun `put overwrites value and restarts time`() {
        val cache = cache()
        cache.put("k", "old")
        clock.advanceBy(ttl - 1)

        cache.put("k", "new")
        clock.advanceBy(ttl - 1)

        assertEquals("new", cache.get("k"))
        clock.advanceBy(1)
        assertNull(cache.get("k"))
    }

    @Test
    fun `clear removes everything`() {
        val cache = cache()
        cache.put("a", "1")
        cache.put("b", "2")

        cache.clear()

        assertNull(cache.get("a"))
        assertNull(cache.get("b"))
    }

    @Test
    fun `least recently used entry is dropped when exceeding max entries`() {
        val cache = cache(maxEntries = 2)
        cache.put("a", "1")
        cache.put("b", "2")

        cache.put("c", "3")

        assertNull(cache.get("a"))
        assertEquals("2", cache.get("b"))
        assertEquals("3", cache.get("c"))
    }

    @Test
    fun `reading an entry protects it from LRU eviction`() {
        val cache = cache(maxEntries = 2)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.get("a")

        cache.put("c", "3")

        assertEquals("1", cache.get("a"))
        assertNull(cache.get("b"))
        assertEquals("3", cache.get("c"))
    }
}
