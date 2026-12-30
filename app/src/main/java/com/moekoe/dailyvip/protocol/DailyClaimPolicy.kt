package com.moekoe.dailyvip.protocol

object DailyClaimPolicy {
    /**
     * A new day forces claim + upgrade even if the VIP query still returns the
     * previous day's active entitlement. Only an accepted claim advances the
     * daily record.
     */
    fun requiresForcedAttempt(
        today: String,
        lastAcceptedDate: String?,
        forceRefresh: Boolean = false,
    ): Boolean = forceRefresh || lastAcceptedDate != today

    fun isClaimAccepted(status: Int?, errorCode: Int?): Boolean =
        status == 1 || errorCode == 131001
}
