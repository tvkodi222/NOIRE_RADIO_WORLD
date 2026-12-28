package com.noire.radioworld.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectPolicyTest {

    @Test
    fun `first three attempts are linear`() {
        val policy = ReconnectPolicy()
        assertEquals(2_500L, policy.delayFor(1))
        assertEquals(5_000L, policy.delayFor(2))
        assertEquals(7_500L, policy.delayFor(3))
    }

    @Test
    fun `fourth attempt is rejected`() {
        val policy = ReconnectPolicy()
        assertNull(policy.delayFor(4))
        assertFalse(policy.shouldRetry(4))
    }

    @Test
    fun `zero and negative attempts are rejected`() {
        val policy = ReconnectPolicy()
        assertNull(policy.delayFor(0))
        assertNull(policy.delayFor(-1))
    }

    @Test
    fun `delay respects maximum`() {
        val policy = ReconnectPolicy(maxAttempts = 5, baseDelayMs = 10_000L, maxDelayMs = 25_000L)
        assertEquals(20_000L, policy.delayFor(2))
        assertEquals(25_000L, policy.delayFor(3))
        assertEquals(25_000L, policy.delayFor(5))
        assertTrue(policy.shouldRetry(5))
    }
}
