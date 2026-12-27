package me.mudkip.moememos.ui.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPinUnlocksTest {
    private val grace = mapOf("now" to 0L, "minute" to 60_000L)
    private val unlocks = AccountPinUnlocks { grace.getValue(it) }

    @Test
    fun startsLocked() {
        assertFalse("minute" in unlocks)
    }

    @Test
    fun eachAccountUsesItsOwnGraceTime() {
        unlocks.unlock("now")
        unlocks.unlock("minute")
        unlocks.onLeave(1_000)
        unlocks.onReturn(1_000)
        assertFalse("now" in unlocks)
        assertTrue("minute" in unlocks)
    }

    @Test
    fun locksWhenTheGraceTimeIsReached() {
        unlocks.unlock("minute")
        unlocks.onLeave(0)
        unlocks.onReturn(59_999)
        assertTrue("minute" in unlocks)
        unlocks.onLeave(100_000)
        unlocks.onReturn(160_000)
        assertFalse("minute" in unlocks)
    }

    @Test
    fun returningWithoutLeavingChangesNothing() {
        unlocks.unlock("now")
        unlocks.onReturn(1_000_000)
        assertTrue("now" in unlocks)
    }
}
