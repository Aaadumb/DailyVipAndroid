package com.moekoe.dailyvip.ui

import com.moekoe.dailyvip.protocol.VipStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class VipCardInfoTest {
    private val date = "2026-12-30"
    private val account = "测试账号"

    @Test
    fun unknownStatusIsNotReportedAsNoVip() {
        val info = buildVipCardInfo(date, account, null)
        assertEquals("未确认", info.listeningVip)
        assertEquals("未确认", info.conceptVip)
    }

    @Test
    fun confirmedNoVipShowsNotOpened() {
        val info = buildVipCardInfo(date, account, VipStatus())
        assertEquals("未开通", info.listeningVip)
        assertEquals("未开通", info.conceptVip)
    }

    @Test
    fun listeningVipShowsItsExpiry() {
        val info = buildVipCardInfo(
            date,
            account,
            VipStatus(hasListening = true, listeningEnd = "2026-12-30 23:59:59"),
        )
        assertEquals("2026-12-30 23:59:59 到期", info.listeningVip)
        assertEquals("未开通", info.conceptVip)
    }

    @Test
    fun conceptOnlyIncludesListeningBenefit() {
        val info = buildVipCardInfo(
            date,
            account,
            VipStatus(hasConcept = true, conceptEnd = "2027-01-05 23:59:59"),
        )
        assertEquals("随概念版生效", info.listeningVip)
        assertEquals("2027-01-05 23:59:59 到期", info.conceptVip)
    }

    @Test
    fun bothTiersShowTheirOwnExpiry() {
        val info = buildVipCardInfo(
            date,
            account,
            VipStatus(
                hasConcept = true,
                hasListening = true,
                conceptEnd = "2027-01-05 23:59:59",
                listeningEnd = "2026-12-30 23:59:59",
            ),
        )
        assertEquals("2026-12-30 23:59:59 到期", info.listeningVip)
        assertEquals("2027-01-05 23:59:59 到期", info.conceptVip)
    }

    @Test
    fun missingExpiryIsShownAsLongTerm() {
        val info = buildVipCardInfo(
            date,
            account,
            VipStatus(hasConcept = true, hasListening = true),
        )
        assertEquals("长期有效", info.listeningVip)
        assertEquals("长期有效", info.conceptVip)
    }

    @Test
    fun dateAndAccountArePreserved() {
        val info = buildVipCardInfo(date, account, VipStatus())
        assertEquals(date, info.date)
        assertEquals(account, info.accountName)
    }
}
