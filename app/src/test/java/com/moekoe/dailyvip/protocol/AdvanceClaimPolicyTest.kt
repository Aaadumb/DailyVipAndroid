package com.moekoe.dailyvip.protocol

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AdvanceClaimPolicyTest {
    @Test
    fun defaultInputIsThreeDays() {
        assertEquals(3, AdvanceClaimPolicy.normalizeDays("3"))
    }

    @Test
    fun decimalsAreRoundedDown() {
        assertEquals(3, AdvanceClaimPolicy.normalizeDays("3.9"))
        assertEquals(3, AdvanceClaimPolicy.normalizeDays("3."))
        assertEquals(7, AdvanceClaimPolicy.normalizeDays(" 7.99 "))
        assertEquals(31, AdvanceClaimPolicy.normalizeDays("31.9"))
    }

    @Test
    fun zeroNegativeAndInvalidInputBecomeOneDay() {
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("0"))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("0.9"))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("-2"))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays(".5"))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays(""))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("   "))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("abc"))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("."))
        assertEquals(1, AdvanceClaimPolicy.normalizeDays("1e3"))
    }

    @Test
    fun valuesAreCappedAtThirtyOneDays() {
        assertEquals(31, AdvanceClaimPolicy.normalizeDays("31"))
        assertEquals(31, AdvanceClaimPolicy.normalizeDays("32"))
        assertEquals(31, AdvanceClaimPolicy.normalizeDays("999999999999999999999999"))
    }

    @Test
    fun targetDatesStartWithTodayAndIncludeEveryFollowingDay() {
        assertEquals(
            listOf("2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03"),
            AdvanceClaimPolicy.targetDates(LocalDate.of(2026, 12, 31), 3),
        )
    }

    @Test
    fun maximumSelectionReachesThirtyOneDaysAhead() {
        val target = AdvanceClaimPolicy.targetDates(LocalDate.of(2026, 12, 31), 31)
        assertEquals(32, target.size)
        assertEquals("2026-12-31", target.first())
        assertEquals("2027-01-31", target.last())
    }
}
