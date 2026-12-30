package com.moekoe.dailyvip.protocol

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class VipStatusParserTest {
    private val now = ZonedDateTime.of(
        2026, 12, 30, 12, 0, 0, 0,
        VipStatusParser.CHINA_ZONE,
    ).toInstant().toEpochMilli()

    @Test
    fun noVipNeedsClaimAndUpgrade() {
        val status = VipStatusParser.parse(obj("[]"), now)
        assertFalse(status.hasVip)
        assertEquals(VipAction.CLAIM_AND_UPGRADE, VipStatusParser.nextAction(status))
    }

    @Test
    fun expiredConceptWithActiveListeningOnlyUpgrades() {
        val status = VipStatusParser.parse(
            obj(
                """[
                    {"is_vip":1,"product_type":"svip","vip_begin_time":"2026-12-01 00:00:00","vip_end_time":"2026-12-29 23:59:59"},
                    {"is_vip":1,"product_type":"tvip","vip_begin_time":"2026-12-30 00:00:00","vip_end_time":"2026-12-30 23:59:59"}
                ]""",
            ),
            now,
        )
        assertFalse(status.hasConcept)
        assertTrue(status.hasListening)
        assertEquals(VipAction.UPGRADE_ONLY, VipStatusParser.nextAction(status))
    }

    @Test
    fun activeConceptSkipsEverythingEvenIfListeningIsExpired() {
        val status = VipStatusParser.parse(
            obj(
                """[
                    {"is_vip":1,"product_type":"svip","vip_begin_time":"2026-12-30 00:00:00","vip_end_time":"2027-01-05 23:59:59"},
                    {"is_vip":0,"product_type":"tvip","vip_begin_time":"2026-12-01 00:00:00","vip_end_time":"2026-12-29 23:59:59"}
                ]""",
            ),
            now,
        )
        assertTrue(status.hasConcept)
        assertEquals(VipAction.NONE, VipStatusParser.nextAction(status))
        assertTrue(status.hasVip)
    }

    @Test
    fun activeWvipCountsAsListeningBenefit() {
        val status = VipStatusParser.parse(
            obj(
                """[{"is_vip":1,"product_type":"wvip","vip_begin_time":"2026-12-30 00:00:00","vip_end_time":"2026-12-30 23:59:59"}]""",
            ),
            now,
        )
        assertTrue(status.hasListening)
        assertEquals(VipAction.UPGRADE_ONLY, VipStatusParser.nextAction(status))
    }

    @Test
    fun futureOrMalformedWindowsDoNotCountAsActive() {
        val future = VipStatusParser.parse(
            obj(
                """[{"is_vip":1,"product_type":"tvip","vip_begin_time":"2026-12-31 00:00:00","vip_end_time":"2027-01-01 00:00:00"}]""",
            ),
            now,
        )
        val malformed = VipStatusParser.parse(
            obj("""[{"is_vip":1,"product_type":"tvip","vip_end_time":"not-a-date"}]"""),
            now,
        )
        assertFalse(future.hasVip)
        assertFalse(malformed.hasVip)
    }

    @Test
    fun expiryExactlyAtNowIsNoLongerActive() {
        val status = VipStatusParser.parse(
            obj(
                """[{"is_vip":1,"product_type":"tvip","vip_end_time":"2026-12-30 12:00:00"}]""",
            ),
            now,
        )
        assertFalse(status.hasVip)
    }

    @Test
    fun noExpiryFieldWithIsVipIsAccepted() {
        val status = VipStatusParser.parse(
            obj("""[{"is_vip":1,"product_type":"tvip"}]"""),
            now,
        )
        assertTrue(status.hasListening)
    }

    private fun obj(busiVipJson: String) =
        Json.parseToJsonElement("""{"busi_vip":$busiVipJson}""")
}

