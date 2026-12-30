package com.moekoe.dailyvip.ui

import com.moekoe.dailyvip.protocol.AccountChoice

enum class LoginMethod { SMS, QQ }

sealed interface AppScreen {
    data object Login : AppScreen
    data class QqLogin(val url: String) : AppScreen
    data class Working(val stage: String) : AppScreen
    data class Success(val detail: String, val info: VipCardInfo) : AppScreen
    data class Failure(val reason: String, val info: VipCardInfo) : AppScreen
}

data class UiState(
    val screen: AppScreen = AppScreen.Login,
    val loginMethod: LoginMethod = LoginMethod.SMS,
    val phone: String = "",
    val code: String = "",
    val sendingCode: Boolean = false,
    val countdown: Int = 0,
    val loginBusy: Boolean = false,
    val qqBusy: Boolean = false,
    val loginNotice: String? = null,
    val loginError: String? = null,
    val accountChoices: List<AccountChoice> = emptyList(),
)
