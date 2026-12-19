package io.github.zaza2h.hitgum.feature.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockSessionTest {
    @Test fun lockIsOptInAndNewSessionAlwaysStartsUnauthenticated() {
        assertFalse(LockOptions().enabled)
        for (delay in LockDelay.entries) {
            val session = LockSession()
            session.foreground(100, delay)
            assertFalse(session.unlocked)
        }
    }

    @Test fun immediateRequiresAuthenticationAfterLeavingButNotOnRotation() {
        val session = LockSession()
        session.authenticated()
        session.foreground(100, LockDelay.IMMEDIATE)
        assertTrue(session.unlocked)
        session.background(101)
        session.foreground(101, LockDelay.IMMEDIATE)
        assertFalse(session.unlocked)
        session.foreground(102, LockDelay.IMMEDIATE)
        assertFalse(session.unlocked)
    }

    @Test fun eachBackgroundIntervalHasItsOwnDeadline() {
        for ((delay, duration) in listOf(LockDelay.MINUTE to 60_000L, LockDelay.FIVE_MINUTES to 300_000L)) {
            val session = LockSession()
            session.authenticated()
            session.background(10)
            session.foreground(10 + duration - 1, delay)
            assertTrue(session.unlocked)
            session.background(20 + duration)
            session.foreground(20 + 2 * duration, delay)
            assertFalse(session.unlocked)
        }
    }

    @Test fun policyChangeInvalidatesEvenRestartOnlySession() {
        val session = LockSession()
        session.authenticated()
        session.background(100)
        session.invalidate()
        session.foreground(110, LockDelay.RESTART)
        assertFalse(session.unlocked)
    }

    @Test fun restartOnlyDoesNotPersistTheUnlock() {
        val session = LockSession()
        session.authenticated()
        session.background(0)
        session.foreground(86_400_000, LockDelay.RESTART)
        assertTrue(session.unlocked)
        assertFalse(LockSession().unlocked)
    }
}
