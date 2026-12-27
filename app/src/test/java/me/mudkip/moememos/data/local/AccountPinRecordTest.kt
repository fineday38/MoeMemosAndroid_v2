package me.mudkip.moememos.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPinRecordTest {
    @Test
    fun onlyFourDigitsAreValid() {
        assertTrue(isValidAccountPin("0123"))
        listOf("", "123", "12345", "12a4", "١٢٣٤").forEach { assertFalse(it, isValidAccountPin(it)) }
    }

    @Test
    fun matchesOnlyTheSamePinAfterReload() {
        val record = checkNotNull(AccountPinRecord.parse(AccountPinRecord.create("0042").encode()))
        assertTrue(record.matches("0042"))
        assertFalse(record.matches("0043"))
        assertFalse(record.matches("42"))
    }

    @Test
    fun samePinIsStoredDifferentlyEachTime() {
        assertNotEquals(AccountPinRecord.create("1234").encode(), AccountPinRecord.create("1234").encode())
    }

    @Test
    fun locksFromTheFifthWrongAttempt() {
        var record = AccountPinRecord.create("1234")
        repeat(4) { record = record.afterFailure(now = 1_000) }
        assertEquals(0, record.lockRemainingMillis(1_000))

        record = checkNotNull(AccountPinRecord.parse(record.afterFailure(1_000).encode()))
        assertEquals(30_000, record.lockRemainingMillis(1_000))
        assertEquals(0, record.lockRemainingMillis(31_000))
        assertEquals(30_000, record.lockRemainingMillis(now = 0))
        assertEquals(30_000, record.afterFailure(31_000).lockRemainingMillis(31_000))
    }

    @Test
    fun successResetsAttempts() {
        val record = AccountPinRecord.create("1234").afterFailure(0).afterSuccess()
        assertEquals(0, record.failures)
        assertTrue(record.matches("1234"))
    }

    @Test
    fun damagedDataIsNotParsed() {
        assertNull(AccountPinRecord.parse(""))
        assertNull(AccountPinRecord.parse("a:b:c:d"))
    }
}
