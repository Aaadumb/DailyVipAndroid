package com.moekoe.dailyvip.protocol

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

data class DeviceInfo(
    val dev: String,
    val uuid: String,
    val mac: String = "02:00:00:00:00:00",
    val mid: String,
    val webgl: String,
    val dfid: String = "",
) {
    val isRegistered: Boolean get() = dfid.isNotBlank()
}

data class UserSession(
    val token: String,
    val userId: String,
    val nickname: String = "",
    val t1: String = "",
    val vipType: String = "",
    val vipToken: String = "",
)

data class ApiEnvelope(
    val httpStatus: Int,
    val status: Int?,
    val code: Int?,
    val errorCodeRaw: String?,
    val message: String?,
    val data: JsonElement?,
    val rawBody: String,
) {
    val isSuccess: Boolean get() = status == 1
    val isAuthExpired: Boolean get() = code == 20017 || code == 20018
}

data class VipStatus(
    val hasConcept: Boolean = false,
    val hasListening: Boolean = false,
    val conceptEnd: String? = null,
    val listeningEnd: String? = null,
) {
    val hasVip: Boolean get() = hasConcept || hasListening
}

enum class VipAction {
    CLAIM_AND_UPGRADE,
    UPGRADE_ONLY,
    NONE,
}

data class AccountChoice(
    val userId: String,
    val nickname: String,
    val avatarUrl: String?,
    val level: Int?,
)

sealed interface LoginOutcome {
    data class Success(val session: UserSession) : LoginOutcome
    data class MultipleAccounts(val accounts: List<AccountChoice>) : LoginOutcome
    data class Failure(val code: Int?, val message: String) : LoginOutcome
}

data class QqTokens(val openid: String, val accessToken: String)

class KugouApiException(
    val businessCode: Int?,
    val httpStatus: Int?,
    override val message: String,
) : Exception(message)

internal fun JsonElement?.asStringOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull

internal fun JsonElement?.asIntOrNull(): Int? =
    (this as? JsonPrimitive)?.intOrNull

internal fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject
