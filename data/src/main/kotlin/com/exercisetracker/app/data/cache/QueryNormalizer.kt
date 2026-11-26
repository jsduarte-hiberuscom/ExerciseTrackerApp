package com.exercisetracker.app.data.cache

private val WHITESPACE = Regex("\\s+")

fun normalizeQuery(query: String): String =
    query.trim().lowercase().replace(WHITESPACE, " ")
