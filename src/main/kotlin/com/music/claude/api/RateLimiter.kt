package com.music.claude.api

class RateLimiter(
    private val maxRequestsPerMinute: Int = 15,
    private val minIntervalMs: Long = 2000
) {
    private val requestTimestamps = ArrayDeque<Long>()
    private var lastRequestTime = 0L

    fun canRequest(): Boolean {
        val now = System.currentTimeMillis()

        // Minimum interval between requests
        if (now - lastRequestTime < minIntervalMs) return false

        // Clean old timestamps
        while (requestTimestamps.isNotEmpty() && now - requestTimestamps.first() > 60_000) {
            requestTimestamps.removeFirst()
        }

        // Check rate limit
        return requestTimestamps.size < maxRequestsPerMinute
    }

    fun recordRequest() {
        val now = System.currentTimeMillis()
        requestTimestamps.addLast(now)
        lastRequestTime = now
    }

    fun getWaitTimeMs(): Long {
        val now = System.currentTimeMillis()
        val timeSinceLast = now - lastRequestTime
        if (timeSinceLast < minIntervalMs) return minIntervalMs - timeSinceLast

        if (requestTimestamps.size >= maxRequestsPerMinute) {
            return 60_000 - (now - requestTimestamps.first())
        }
        return 0
    }

    fun requestsThisMinute(): Int {
        val now = System.currentTimeMillis()
        return requestTimestamps.count { now - it <= 60_000 }
    }
}
