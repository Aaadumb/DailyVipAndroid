package com.moekoe.dailyvip

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moekoe.dailyvip.ui.AppScreen
import com.moekoe.dailyvip.ui.LoginScreen
import com.moekoe.dailyvip.ui.MainScreen
import com.moekoe.dailyvip.ui.QqLoginScreen
import com.moekoe.dailyvip.ui.UiState

@Composable
fun DailyVipApp(
    viewModel: MainViewModel = viewModel(),
    onExitApp: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val screen = state.screen

    BackHandler(enabled = screen is AppScreen.QqLogin) {
        viewModel.cancelQqLogin()
    }

    when (screen) {
        AppScreen.Login -> LoginScreen(
            state = state,
            onSelectMethod = viewModel::selectLoginMethod,
            onPhoneChange = viewModel::updatePhone,
            onCodeChange = viewModel::updateCode,
            onSendCode = viewModel::sendSmsCode,
            onLogin = { viewModel.loginWithSms() },
            onBeginQq = viewModel::beginQqLogin,
            onChooseAccount = viewModel::chooseAccount,
            onDismissAccounts = viewModel::dismissAccountChoices,
        )

        is AppScreen.QqLogin -> QqLoginScreen(
            url = screen.url,
            busy = state.qqBusy,
            onBack = { viewModel.cancelQqLogin() },
            onTokens = viewModel::completeQqAuthorization,
            onError = { viewModel.cancelQqLogin(it) },
        )

        is AppScreen.Working,
        is AppScreen.Success,
        is AppScreen.Failure,
        -> MainScreen(
            screen = screen,
            onLogout = viewModel::logout,
            onRetry = viewModel::retryVip,
            onForceRefresh = viewModel::forceRefreshVip,
            onAdvanceClaim = viewModel::advanceClaim,
            onExitApp = {
                viewModel.stopBackgroundForExit()
                onExitApp()
            },
        )
    }
}
