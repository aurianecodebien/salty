package com.axelfrache.salty.core.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoredSessionTest {

    private val session = StoredSession("jwt", expiresAt = 100_000L, user = alice)

    @Test
    fun `a session far from its end is fresh`() = assertTrue(session.isFresh(now = 0L))

    @Test
    fun `a session about to expire already counts as expired`() {
        assertTrue(session.isFresh(now = 69_999L))
        assertFalse(session.isFresh(now = 70_000L))
    }

    @Test
    fun `an expired session is not fresh`() = assertFalse(session.isFresh(now = 200_000L))
}
