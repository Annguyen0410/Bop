package com.example.twoaccmess.live.playback

/** Backoff lũy thừa có giới hạn cho các lần tự kết nối lại. */
class ReconnectPolicy(
    private val baseDelayMs: Long = 1_500L,
    private val maxDelayMs: Long = 20_000L,
) {

    fun delayFor(attempt: Int): Long {
        if (attempt <= 0) return 0L
        val shift = (attempt - 1).coerceAtMost(10)
        return (baseDelayMs shl shift).coerceAtMost(maxDelayMs)
    }

    fun shouldRetry(attempt: Int, maxAttempts: Int, autoReconnect: Boolean): Boolean =
        autoReconnect && attempt <= maxAttempts
}
