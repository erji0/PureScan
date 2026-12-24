package com.purescan.app.data.auth

import java.util.concurrent.ConcurrentHashMap

/**
 * 登录防暴力破解限流器：同一账号连续输错 5 次锁定 60 秒
 */
class LoginRateLimiter(
    private val maxFailures: Int = 5,
    private val lockDurationMs: Long = 60_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private data class AttemptState(
        val failureCount: Int = 0,
        val lockedUntilMs: Long = 0L
    )

    private val states = ConcurrentHashMap<String, AttemptState>()

    fun remainingLockSeconds(username: String): Int {
        val key = username.trim().lowercase()
        val state = states[key] ?: return 0
        val remainingMs = state.lockedUntilMs - clock()
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 999L) / 1000L).toInt()
    }

    fun recordFailure(username: String): Int {
        val key = username.trim().lowercase()
        val now = clock()
        val prev = states[key]
        val baseCount = if (prev != null && prev.lockedUntilMs <= now && prev.failureCount >= maxFailures) {
            0
        } else {
            prev?.failureCount ?: 0
        }
        val nextCount = baseCount + 1
        val lockedUntil = if (nextCount >= maxFailures) now + lockDurationMs else 0L
        states[key] = AttemptState(failureCount = nextCount, lockedUntilMs = lockedUntil)
        return if (lockedUntil > now) ((lockedUntil - now + 999L) / 1000L).toInt() else 0
    }

    fun recordSuccess(username: String) {
        states.remove(username.trim().lowercase())
    }
}
