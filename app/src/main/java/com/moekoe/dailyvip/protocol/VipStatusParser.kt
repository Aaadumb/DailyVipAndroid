package com.moekoe.dailyvip.protocol

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object VipStatusParser {
    val CHINA_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

    private val dateTimePatterns = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    )

    fun parse(
        data: JsonElement?,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = CHINA_ZONE,
    ): VipStatus {
        val root = data as? JsonObject ?: return VipStatus()
        val busiVip = root["busi_vip"] as? JsonArray ?: return VipStatus()

        var hasConcept = false
        var hasListening = false
        var conceptEnd: String? = null
        var listeningEnd: String? = null

        for (element in busiVip) {
            val item = element as? JsonObject ?: continue
            if ((item["is_vip"].asIntOrNull() ?: 0) != 1) continue
            if (!isWithinValidity(item, nowMs, zone)) continue

            val type = item["product_type"].asStringOrNull()?.lowercase() ?: continue
            val end = item["vip_end_time"].asStringOrNull()?.takeIf { it.isNotBlank() }
            when (type) {
                "svip" -> {
                    hasConcept = true
                    conceptEnd = laterOf(conceptEnd, end)
                }
                "tvip", "wvip" -> {
                    hasListening = true
                    listeningEnd = laterOf(listeningEnd, end)
                }
            }
        }

        return VipStatus(
            hasConcept = hasConcept,
            hasListening = hasListening,
            conceptEnd = conceptEnd,
            listeningEnd = listeningEnd,
        )
    }

    fun nextAction(status: VipStatus): VipAction = when {
        status.hasConcept -> VipAction.NONE
        status.hasListening -> VipAction.UPGRADE_ONLY
        else -> VipAction.CLAIM_AND_UPGRADE
    }

    private fun isWithinValidity(item: JsonObject, nowMs: Long, zone: ZoneId): Boolean {
        val beginRaw = item["vip_begin_time"].asStringOrNull()?.takeIf { it.isNotBlank() }
        val endRaw = item["vip_end_time"].asStringOrNull()?.takeIf { it.isNotBlank() }

        val begin = beginRaw?.let { parseTime(it, zone) } ?: Long.MIN_VALUE
        if (begin == INVALID_TIME) return false
        if (begin > nowMs) return false

        if (endRaw != null) {
            val end = parseTime(endRaw, zone)
            if (end == INVALID_TIME || end <= nowMs) return false
        }
        return true
    }

    private fun parseTime(raw: String, zone: ZoneId): Long {
        val trimmed = raw.trim()
        if (trimmed.all { it.isDigit() }) {
            return try {
                val number = trimmed.toLongOrNull() ?: return INVALID_TIME
                when (trimmed.length) {
                    10 -> number * 1000L
                    13 -> number
                    else -> if (number == 0L) Long.MAX_VALUE else INVALID_TIME
                }
            } catch (_: NumberFormatException) {
                INVALID_TIME
            }
        }

        for (pattern in dateTimePatterns) {
            try {
                return LocalDateTime.parse(trimmed, pattern).atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                // Try the next known server format.
            }
        }

        return try {
            LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
                .plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(trimmed).toEpochMilli()
            } catch (_: DateTimeParseException) {
                try {
                    OffsetDateTime.parse(trimmed).toInstant().toEpochMilli()
                } catch (_: DateTimeParseException) {
                    INVALID_TIME
                }
            }
        }
    }

    private fun laterOf(current: String?, candidate: String?): String? {
        if (candidate == null) return current
        if (current == null) return candidate
        return if (candidate > current) candidate else current
    }

    private const val INVALID_TIME = Long.MIN_VALUE + 1
}
