package com.moekoe.dailyvip.protocol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyClaimPolicyTest {
    @Test
    fun firstAttemptForAnAccountForcesClaim() {
        assertTrue(DailyClaimPolicy.requiresForcedAttempt("2026-12-31", null))
    }

    @Test
    fun previousDayAcceptanceForcesClaim() {
        assertTrue(DailyClaimPolicy.requiresForcedAttempt("2026-12-31", "2026-12-30"))
    }

    @Test
    fun sameDayAcceptanceUsesNormalStatusRules() {
        assertFalse(DailyClaimPolicy.requiresForcedAttempt("2026-12-31", "2026-12-31"))
    }

    @Test
    fun manualRefreshForcesEvenAfterAcceptanceToday() {
        assertTrue(
            DailyClaimPolicy.requiresForcedAttempt(
                today = "2026-12-31",
                lastAcceptedDate = "2026-12-31",
                forceRefresh = true,
            ),
        )
    }

    @Test
    fun onlySuccessOrAlreadyClaimedCountsAsAccepted() {
        assertTrue(DailyClaimPolicy.isClaimAccepted(status = 1, errorCode = 0))
        assertTrue(DailyClaimPolicy.isClaimAccepted(status = 0, errorCode = 131001))
        assertFalse(DailyClaimPolicy.isClaimAccepted(status = 0, errorCode = 20028))
        assertFalse(DailyClaimPolicy.isClaimAccepted(status = null, errorCode = null))
    }
}
