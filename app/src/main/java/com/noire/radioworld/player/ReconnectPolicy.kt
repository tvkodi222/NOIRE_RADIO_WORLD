package com.noire.radioworld.player

class ReconnectPolicy(
    private val maxAttempts: Int = 3,
    private val baseDelayMs: Long = 2_500L,
    private val maxDelayMs: Long = 30_000L,
) {
    init {
        require(maxAttempts > 0) { "maxAttempts must be positive" }
        require(baseDelayMs > 0) { "baseDelayMs must be positive" }
        require(maxDelayMs >= baseDelayMs) { "maxDelayMs must be >= baseDelayMs" }
    }

    fun delayFor(attempt: Int): Long? {
        if (attempt !in 1..maxAttempts) return null
        return (baseDelayMs * attempt).coerceAtMost(maxDelayMs)
    }

    fun shouldRetry(attempt: Int): Boolean = delayFor(attempt) != null
}
