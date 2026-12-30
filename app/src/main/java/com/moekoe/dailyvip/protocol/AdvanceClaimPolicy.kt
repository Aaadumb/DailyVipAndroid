package com.moekoe.dailyvip.protocol

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Rules for the "提前领取" action. Dates are always anchored to today, not to
 * the current VIP expiry: the KuGou client display and the VIP query can lag
 * behind each other around midnight, so every selected date is retried.
 */
object AdvanceClaimPolicy {
    const val MAX_ADVANCE_DAYS = 31
    const val DEFAULT_ADVANCE_DAYS = 3

    private val INPUT_PATTERN = Regex("^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$")

    /**
     * Normalize the dialog input to 1..31 days.
     * Decimals are floored; zero, negative and malformed input become 1 day.
     */
    fun normalizeDays(raw: String): Int {
        val text = raw.trim()
        if (text.isEmpty() || !INPUT_PATTERN.matches(text)) return 1

        var number = text.removePrefix("+")
        if (number.startsWith(".")) number = "0$number"
        if (number.startsWith("-.")) number = "-0" + number.substring(1)
        if (number.endsWith(".")) number = number.dropLast(1)

        val value = number.toBigDecimalOrNull() ?: return 1
        val floored = value.setScale(0, RoundingMode.FLOOR)
        return when {
            floored <= BigDecimal.ZERO -> 1
            floored > BigDecimal(MAX_ADVANCE_DAYS) -> MAX_ADVANCE_DAYS
            else -> floored.toInt()
        }
    }

    /**
     * The first date is today. The remaining [advanceDays] dates are tomorrow
     * through today + [advanceDays], all of which are attempted in order.
     */
    fun targetDates(today: LocalDate, advanceDays: Int): List<String> {
        val days = advanceDays.coerceIn(1, MAX_ADVANCE_DAYS)
        return (0..days).map { today.plusDays(it.toLong()).toString() }
    }
}
