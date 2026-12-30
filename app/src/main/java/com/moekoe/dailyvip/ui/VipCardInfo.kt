package com.moekoe.dailyvip.ui

import com.moekoe.dailyvip.protocol.VipStatus

data class VipCardInfo(
    val date: String,
    val accountName: String,
    val listeningVip: String,
    val conceptVip: String,
)

/**
 * Turns the last *confirmed* VIP state into user-readable card values.
 * null means the app could not confirm the state and must not claim "未开通".
 */
fun buildVipCardInfo(
    date: String,
    accountName: String,
    status: VipStatus?,
): VipCardInfo {
    if (status == null) {
        return VipCardInfo(
            date = date,
            accountName = accountName,
            listeningVip = "未确认",
            conceptVip = "未确认",
        )
    }

    val listening = when {
        status.hasListening -> expiryText(status.listeningEnd)
        status.hasConcept -> "随概念版生效"
        else -> "未开通"
    }
    val concept = if (status.hasConcept) expiryText(status.conceptEnd) else "未开通"

    return VipCardInfo(
        date = date,
        accountName = accountName,
        listeningVip = listening,
        conceptVip = concept,
    )
}

private fun expiryText(value: String?): String =
    value?.trim()?.takeIf { it.isNotEmpty() }?.let { "$it 到期" } ?: "长期有效"
