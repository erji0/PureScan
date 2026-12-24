package com.purescan.app

import com.purescan.app.data.auth.LoginRateLimiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRateLimiterTest {

    @Test
    fun `locks account after 5 consecutive failures and unlocks after cooldown`() {
        var now = 1_000_000L
        val limiter = LoginRateLimiter(
            maxFailures = 5,
            lockDurationMs = 60_000L,
            clock = { now }
        )

        repeat(4) {
            assertEquals(0, limiter.recordFailure("demo"))
            assertEquals(0, limiter.remainingLockSeconds("demo"))
        }

        // 第 5 次失败触发 60 秒锁定
        val lockedSecs = limiter.recordFailure("demo")
        assertEquals(60, lockedSecs)
        assertTrue(limiter.remainingLockSeconds("demo") in 59..60)

        // 推进 30 秒仍在锁定中
        now += 30_000L
        assertEquals(30, limiter.remainingLockSeconds("demo"))

        // 推进至 61 秒自动解锁
        now += 31_000L
        assertEquals(0, limiter.remainingLockSeconds("demo"))
    }

    @Test
    fun `recordSuccess clears prior failure counter`() {
        val limiter = LoginRateLimiter(maxFailures = 5, lockDurationMs = 60_000L)
        repeat(4) { limiter.recordFailure("alice") }
        limiter.recordSuccess("alice")

        assertEquals(0, limiter.recordFailure("alice"))
        assertEquals(0, limiter.remainingLockSeconds("alice"))
    }
}
