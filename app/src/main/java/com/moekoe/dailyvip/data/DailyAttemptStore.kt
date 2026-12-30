package com.moekoe.dailyvip.data

import android.annotation.SuppressLint
import android.content.Context

/**
 * Small local record of the last day a daily claim was accepted per account.
 * It is deliberately not derived from the VIP query, whose midnight-day
 * semantics do not match the KuGou client UI.
 */
class DailyAttemptStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun lastClaimAcceptedDate(userId: String): String? =
        prefs.getString(keyFor(userId), null)

    @SuppressLint("ApplySharedPref")
    fun markClaimAccepted(userId: String, date: String) {
        // commit (not apply) so a "退出程序" immediately after the claim keeps
        // the daily record without relying on background flushing.
        prefs.edit().putString(keyFor(userId), date).commit()
    }

    private fun keyFor(userId: String): String = "last_claim_accepted_$userId"

    companion object {
        private const val PREFS_NAME = "daily_vip_attempts"
    }
}
