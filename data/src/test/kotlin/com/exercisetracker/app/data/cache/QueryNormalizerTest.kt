package com.exercisetracker.app.data.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryNormalizerTest {

    @Test
    fun `trims surrounding whitespace`() {
        assertEquals("bench", normalizeQuery("  bench  "))
    }

    @Test
    fun `lowercases`() {
        assertEquals("bench press", normalizeQuery("Bench PRESS"))
    }

    @Test
    fun `collapses inner whitespace`() {
        assertEquals("bench press", normalizeQuery("bench   \t press"))
    }

    @Test
    fun `equivalent queries share the same key`() {
        assertEquals(normalizeQuery("Bench  Press "), normalizeQuery(" bench press"))
    }

    @Test
    fun `blank becomes empty`() {
        assertEquals("", normalizeQuery("   "))
    }
}
