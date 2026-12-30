package com.moekoe.dailyvip

import android.app.Application
import android.util.Log
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moekoe.dailyvip.data.DailyAttemptStore
import com.moekoe.dailyvip.data.SessionStore
import com.moekoe.dailyvip.protocol.AccountChoice
import com.moekoe.dailyvip.protocol.AdvanceClaimPolicy
import com.moekoe.dailyvip.protocol.ApiEnvelope
import com.moekoe.dailyvip.protocol.DailyClaimPolicy
import com.moekoe.dailyvip.protocol.DeviceInfo
import com.moekoe.dailyvip.protocol.KugouApi
import com.moekoe.dailyvip.protocol.KugouApiException
import com.moekoe.dailyvip.protocol.KugouCrypto
import com.moekoe.dailyvip.protocol.LoginOutcome
import com.moekoe.dailyvip.protocol.QqTokens
import com.moekoe.dailyvip.protocol.UserSession
import com.moekoe.dailyvip.protocol.VipAction
import com.moekoe.dailyvip.protocol.VipStatus
import com.moekoe.dailyvip.protocol.VipStatusParser
import com.moekoe.dailyvip.ui.AppScreen
import com.moekoe.dailyvip.ui.LoginMethod
import com.moekoe.dailyvip.ui.UiState
import com.moekoe.dailyvip.ui.VipCardInfo
import com.moekoe.dailyvip.ui.buildVipCardInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val dailyAttempts = DailyAttemptStore(application)
    private val api = KugouApi()

    private var session: UserSession? = null
    private var device: DeviceInfo = store.loadOrCreateDevice()
    private var flowJob: Job? = null
    private var countdownJob: Job? = null
    private var lastAutoTriggerDate: String? = null

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        session = store.loadSession()
        if (session != null) {
            startVipFlow()
        } else {
            _uiState.value = UiState(screen = AppScreen.Login)
        }
    }

    fun selectLoginMethod(method: LoginMethod) {
        val state = _uiState.value
        if (state.screen !is AppScreen.Login || state.loginBusy || state.sendingCode) return
        _uiState.update {
            it.copy(
                loginMethod = method,
                loginError = null,
                loginNotice = null,
            )
        }
    }

    fun updatePhone(value: String) {
        val digits = value.filter(Char::isDigit).take(11)
        _uiState.update { it.copy(phone = digits, loginError = null, loginNotice = null) }
    }

    fun updateCode(value: String) {
        val digits = value.filter(Char::isDigit).take(8)
        _uiState.update { it.copy(code = digits, loginError = null, loginNotice = null) }
    }

    fun sendSmsCode() {
        val state = _uiState.value
        if (state.screen !is AppScreen.Login || state.sendingCode || state.loginBusy) return
        if (state.countdown > 0) return
        if (!PHONE_REGEX.matches(state.phone)) {
            _uiState.update { it.copy(loginError = "请输入正确的 11 位手机号") }
            return
        }

        val phone = state.phone
        _uiState.update {
            it.copy(
                sendingCode = true,
                countdown = 60,
                loginError = null,
                loginNotice = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val activeDevice = ensureDevice()
                    api.sendSmsCode(activeDevice, phone)
                }
                if (result.isSuccess) {
                    _uiState.update { it.copy(sendingCode = false, countdown = 60) }
                    startCountdown()
                } else {
                    _uiState.update {
                        it.copy(
                            sendingCode = false,
                            countdown = 0,
                            loginError = AppError.messageForApi(result.code, result.message, result.httpStatus),
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        sendingCode = false,
                        countdown = 0,
                        loginError = loginErrorMessage(error),
                    )
                }
            }
        }
    }

    fun loginWithSms(selectedUserId: String? = null) {
        val state = _uiState.value
        if (state.screen !is AppScreen.Login || state.loginBusy || state.sendingCode) return
        if (!PHONE_REGEX.matches(state.phone)) {
            _uiState.update { it.copy(loginError = "请输入正确的 11 位手机号") }
            return
        }
        if (state.code.isBlank()) {
            _uiState.update { it.copy(loginError = "请输入短信验证码") }
            return
        }
        performSmsLogin(state.phone, state.code, selectedUserId)
    }

    fun chooseAccount(account: AccountChoice) {
        val state = _uiState.value
        if (state.loginBusy) return
        performSmsLogin(state.phone, state.code, account.userId)
    }

    fun dismissAccountChoices() {
        if (_uiState.value.loginBusy) return
        _uiState.update { it.copy(accountChoices = emptyList()) }
    }

    private fun performSmsLogin(mobile: String, code: String, selectedUserId: String?) {
        _uiState.update {
            it.copy(
                loginBusy = true,
                loginError = null,
                loginNotice = null,
                accountChoices = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val activeDevice = ensureDevice()
                    api.loginBySms(activeDevice, mobile, code, selectedUserId)
                }
                handleLoginResult(result)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                showLoginFailure(loginErrorMessage(error))
            }
        }
    }

    fun beginQqLogin() {
        val state = _uiState.value
        if (state.screen !is AppScreen.Login || state.loginBusy) return
        _uiState.update {
            it.copy(
                loginBusy = true,
                loginError = null,
                loginNotice = null,
                accountChoices = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) { api.prepareQqAuthorizeUrl() }
                _uiState.update {
                    it.copy(
                        screen = AppScreen.QqLogin(url),
                        loginBusy = false,
                        qqBusy = false,
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        loginMethod = LoginMethod.QQ,
                        loginBusy = false,
                        loginError = "无法打开 QQ 授权页：${loginErrorMessage(error)}",
                    )
                }
            }
        }
    }

    fun completeQqAuthorization(tokens: QqTokens) {
        val state = _uiState.value
        if (state.screen !is AppScreen.QqLogin || state.qqBusy || state.loginBusy) return
        _uiState.update { it.copy(qqBusy = true) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val activeDevice = ensureDevice()
                    api.loginByQq(activeDevice, tokens)
                }
                handleLoginResult(result, fromQq = true)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                clearWebViewCookies()
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Login,
                        loginMethod = LoginMethod.QQ,
                        loginBusy = false,
                        qqBusy = false,
                        loginNotice = null,
                        loginError = "QQ 登录失败：${loginErrorMessage(error)}",
                        accountChoices = emptyList(),
                    )
                }
            }
        }
    }

    fun cancelQqLogin(message: String? = null) {
        clearWebViewCookies()
        _uiState.update {
            it.copy(
                screen = AppScreen.Login,
                loginMethod = LoginMethod.QQ,
                loginBusy = false,
                qqBusy = false,
                loginNotice = null,
                loginError = message,
                accountChoices = emptyList(),
            )
        }
    }

    fun retryVip() {
        if (session == null) {
            handleExpiredSession()
            return
        }
        startVipFlow()
    }

    /**
     * Manual "强制刷新" on the success screen: always perform claim + upgrade,
     * ignoring both the daily record and the VIP query's skip decision.
     */
    fun forceRefreshVip() {
        if (session == null) {
            handleExpiredSession()
            return
        }
        if (flowJob?.isActive == true) return
        startVipFlow(forceRefresh = true)
    }

    /**
     * Manual "提前领取" on the success screen. Retries today first, then
     * attempts each of the following N calendar days in order. Already claimed
     * dates are deliberately attempted again as well, because the KuGou client
     * UI and the backend VIP state can be out of sync.
     */
    fun advanceClaim(advanceDays: Int) {
        if (_uiState.value.screen !is AppScreen.Success) return
        if (session == null) {
            handleExpiredSession()
            return
        }
        if (flowJob?.isActive == true) return

        val days = advanceDays.coerceIn(1, AdvanceClaimPolicy.MAX_ADVANCE_DAYS)
        flowJob?.cancel()
        _uiState.value = UiState(screen = AppScreen.Working("正在准备提前领取…"))
        flowJob = viewModelScope.launch { runAdvanceClaim(days) }
    }

    /**
     * Called when the activity resumes. If the process stayed alive across
     * midnight, a successful or failed result screen from the previous day
     * should automatically run the new day's attempt once.
     */
    fun onAppForegrounded() {
        if (session == null || flowJob?.isActive == true) return
        val screen = _uiState.value.screen
        if (screen !is AppScreen.Success && screen !is AppScreen.Failure) return
        if (lastAutoTriggerDate == chinaToday()) return
        startVipFlow()
    }

    fun logout() {
        flowJob?.cancel()
        flowJob = null
        countdownJob?.cancel()
        countdownJob = null
        session = null
        store.clearSession()
        clearWebViewCookies()
        _uiState.value = UiState(screen = AppScreen.Login)
    }

    /**
     * "退出程序" is not logout: keep the saved session, cancel the current
     * network/retry work, drop QQ WebView cookies, and let the activity remove
     * this task. There are no services or alarms to leave behind.
     */
    fun stopBackgroundForExit() {
        flowJob?.cancel()
        flowJob = null
        countdownJob?.cancel()
        countdownJob = null
        api.shutdown()
        clearWebViewCookies()
    }

    private fun startVipFlow(forceRefresh: Boolean = false) {
        if (session == null) {
            handleExpiredSession()
            return
        }
        lastAutoTriggerDate = chinaToday()
        flowJob?.cancel()
        _uiState.value = UiState(
            screen = AppScreen.Working(
                if (forceRefresh) "正在强制刷新…" else "正在检查 VIP 状态…",
            ),
        )
        flowJob = viewModelScope.launch { runVipFlow(forceRefresh) }
    }

    private suspend fun runVipFlow(forceRefresh: Boolean) {
        val currentSession = session ?: run {
            handleExpiredSession()
            return
        }
        val activeDevice = try {
            withContext(Dispatchers.IO) { ensureDevice() }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            showFailure(loginErrorMessage(error), null)
            return
        }

        val receiveDay = chinaToday()
        val forceDaily = DailyClaimPolicy.requiresForcedAttempt(
            today = receiveDay,
            lastAcceptedDate = dailyAttempts.lastClaimAcceptedDate(currentSession.userId),
            forceRefresh = forceRefresh,
        )
        if (forceDaily) {
            claimAndUpgrade(
                currentSession = currentSession,
                activeDevice = activeDevice,
                initial = null,
                receiveDay = receiveDay,
            )
            return
        }

        setWorking("正在检查 VIP 状态…")
        val initialCheck = try {
            withContext(Dispatchers.IO) { api.fetchVip(activeDevice, currentSession) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            showFailure(loginErrorMessage(error), null)
            return
        }
        if (!initialCheck.isSuccess) {
            if (initialCheck.isAuthExpired) {
                handleExpiredSession()
            } else {
                showFailure(
                    AppError.messageForApi(initialCheck.code, initialCheck.message, initialCheck.httpStatus),
                    null,
                )
            }
            return
        }

        val initialStatus = VipStatusParser.parse(initialCheck.data)
        when (VipStatusParser.nextAction(initialStatus)) {
            VipAction.NONE -> {
                showSuccess("已拥有概念版 VIP，本次无需领取或升级", initialStatus)
                return
            }

            VipAction.UPGRADE_ONLY -> {
                setWorking("正在尝试升级概念 VIP…")
                val upgradeResult = try {
                    withContext(Dispatchers.IO) { api.upgradeVip(activeDevice, currentSession) }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    null
                }
                if (upgradeResult?.isAuthExpired == true) {
                    handleExpiredSession()
                    return
                }
                val upgradeAccepted = upgradeResult?.let(::isAcceptedUpgrade) == true
                delay(600)
                verifyAfterChange(
                    currentSession = currentSession,
                    activeDevice = activeDevice,
                    initial = initialStatus,
                    action = VipAction.UPGRADE_ONLY,
                    duplicateClaim = false,
                    upgradeAccepted = upgradeAccepted,
                )
            }

            VipAction.CLAIM_AND_UPGRADE -> {
                claimAndUpgrade(
                    currentSession = currentSession,
                    activeDevice = activeDevice,
                    initial = initialStatus,
                    receiveDay = receiveDay,
                )
            }
        }
    }

    private suspend fun runAdvanceClaim(advanceDays: Int) {
        val currentSession = session ?: run {
            handleExpiredSession()
            return
        }
        val activeDevice = try {
            withContext(Dispatchers.IO) { ensureDevice() }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            showFailure(loginErrorMessage(error), null)
            return
        }

        val today = chinaToday()
        val dates = AdvanceClaimPolicy.targetDates(LocalDate.parse(today), advanceDays)
        var newlyAccepted = 0
        var alreadyClaimed = 0
        var failure: String? = null
        var failedDate: String? = null

        for ((index, date) in dates.withIndex()) {
            setWorking("正在领取 $date（${index + 1}/${dates.size}）…")
            val claimResult = try {
                withContext(Dispatchers.IO) {
                    api.claimVip(activeDevice, currentSession, date)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failure = loginErrorMessage(error)
                failedDate = date
                break
            }

            if (claimResult.isAuthExpired) {
                handleExpiredSession()
                return
            }
            if (!DailyClaimPolicy.isClaimAccepted(claimResult.status, claimResult.code)) {
                failure = AppError.messageForApi(claimResult.code, claimResult.message, claimResult.httpStatus)
                failedDate = date
                break
            }

            if (claimResult.isSuccess) {
                newlyAccepted++
            } else {
                alreadyClaimed++
            }
            if (date == today) {
                dailyAttempts.markClaimAccepted(currentSession.userId, today)
            }
            if (index < dates.lastIndex) delay(ADVANCE_CLAIM_INTERVAL_MS)
        }

        delay(600)
        setWorking("正在确认会员权益…")
        var finalStatus: VipStatus? = null
        var statusError: String? = null
        for (attempt in 0 until 3) {
            val check = try {
                withContext(Dispatchers.IO) { api.fetchVip(activeDevice, currentSession) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                statusError = loginErrorMessage(error)
                null
            }

            if (check != null) {
                if (check.isAuthExpired) {
                    handleExpiredSession()
                    return
                }
                if (check.isSuccess) {
                    val parsed = VipStatusParser.parse(check.data)
                    finalStatus = parsed
                    if (parsed.hasVip) break
                } else {
                    statusError = AppError.messageForApi(check.code, check.message, check.httpStatus)
                }
            }
            if (attempt < 2) delay(800)
        }

        val confirmed = finalStatus
        if (failure != null) {
            val processed = newlyAccepted + alreadyClaimed
            val prefix = if (processed > 0) "已完成 $processed 天；" else ""
            showFailure("$prefix${failedDate ?: "领取"} 失败：$failure", confirmed)
            return
        }
        if (confirmed == null) {
            showFailure(statusError ?: "无法确认会员状态，请检查网络后重试", null)
            return
        }
        if (!confirmed.hasVip) {
            showFailure("领取请求已受理，但未查询到有效会员，请稍后重试", confirmed)
            return
        }

        showSuccess(
            advanceSuccessDetail(
                advanceDays = advanceDays,
                startDate = today,
                endDate = dates.last(),
                newlyAccepted = newlyAccepted,
                alreadyClaimed = alreadyClaimed,
            ),
            confirmed,
        )
    }

    private suspend fun claimAndUpgrade(
        currentSession: UserSession,
        activeDevice: DeviceInfo,
        initial: VipStatus?,
        receiveDay: String,
    ) {
        setWorking("正在领取畅听 VIP…")
        val claimResult = try {
            withContext(Dispatchers.IO) {
                api.claimVip(activeDevice, currentSession, receiveDay)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            showFailure(loginErrorMessage(error), null)
            return
        }

        if (!DailyClaimPolicy.isClaimAccepted(claimResult.status, claimResult.code)) {
            if (claimResult.isAuthExpired) {
                handleExpiredSession()
            } else {
                showFailure(
                    AppError.messageForApi(claimResult.code, claimResult.message, claimResult.httpStatus),
                    initial,
                )
            }
            return
        }

        // Only an accepted claim advances the daily gate. A network error,
        // risk-control rejection or auth expiry leaves the day retryable.
        dailyAttempts.markClaimAccepted(currentSession.userId, receiveDay)
        val duplicateClaim = !claimResult.isSuccess && claimResult.code == 131001

        delay(500)
        setWorking("正在尝试升级概念 VIP…")
        val upgradeResult = try {
            withContext(Dispatchers.IO) { api.upgradeVip(activeDevice, currentSession) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
        if (upgradeResult?.isAuthExpired == true) {
            handleExpiredSession()
            return
        }
        val upgradeAccepted = upgradeResult?.let(::isAcceptedUpgrade) == true

        delay(600)
        verifyAfterChange(
            currentSession = currentSession,
            activeDevice = activeDevice,
            initial = initial,
            action = VipAction.CLAIM_AND_UPGRADE,
            duplicateClaim = duplicateClaim,
            upgradeAccepted = upgradeAccepted,
        )
    }

    private suspend fun verifyAfterChange(
        currentSession: UserSession,
        activeDevice: DeviceInfo,
        initial: VipStatus?,
        action: VipAction,
        duplicateClaim: Boolean,
        upgradeAccepted: Boolean,
    ) {
        setWorking("正在确认会员权益…")
        var finalStatus: VipStatus? = null
        var lastError: String? = null

        for (attempt in 0 until 3) {
            val check = try {
                withContext(Dispatchers.IO) { api.fetchVip(activeDevice, currentSession) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                lastError = loginErrorMessage(error)
                null
            }

            if (check != null) {
                if (check.isAuthExpired) {
                    handleExpiredSession()
                    return
                }
                if (check.isSuccess) {
                    finalStatus = VipStatusParser.parse(check.data)
                    if (finalStatus.hasVip) break
                } else {
                    lastError = AppError.messageForApi(check.code, check.message, check.httpStatus)
                }
            }
            if (attempt < 2) delay(800)
        }

        val confirmed = finalStatus
        val hasConfirmedVip = confirmed?.hasVip == true
        val canUsePreviouslyConfirmedListening =
            !hasConfirmedVip && action == VipAction.UPGRADE_ONLY && initial?.hasListening == true

        when {
            canUsePreviouslyConfirmedListening -> {
                showSuccess("畅听 VIP 仍然有效，概念版升级状态暂未确认", initial!!)
            }
            hasConfirmedVip -> {
                showSuccess(successDetail(confirmed!!, action, duplicateClaim, upgradeAccepted), confirmed)
            }
            confirmed != null -> {
                showFailure(
                    if (duplicateClaim) "今日已领取，但未查询到有效会员，请稍后重试"
                    else "未查询到有效会员，请稍后重试",
                    confirmed,
                )
            }
            else -> {
                showFailure(lastError ?: "无法确认会员状态，请检查网络后重试", null)
            }
        }
    }

    private fun successDetail(
        finalStatus: VipStatus,
        action: VipAction,
        duplicateClaim: Boolean,
        upgradeAccepted: Boolean,
    ): String = when (action) {
        VipAction.UPGRADE_ONLY -> {
            if (finalStatus.hasConcept) "畅听 VIP 已升级为概念版 VIP"
            else "畅听 VIP 仍然有效，概念版暂未升级"
        }
        VipAction.CLAIM_AND_UPGRADE -> {
            if (duplicateClaim) {
                if (finalStatus.hasConcept) {
                    "今日已领取，重复申请按成功处理；概念版已升级"
                } else {
                    "今日已领取，重复申请按成功处理"
                }
            } else {
                when {
                    finalStatus.hasConcept -> "畅听 VIP 已领取，概念版 VIP 已升级"
                    upgradeAccepted -> "畅听 VIP 已领取，概念版尚未生效"
                    else -> "畅听 VIP 已领取，概念版未升级"
                }
            }
        }
        VipAction.NONE -> "已拥有概念版 VIP，本次无需领取或升级"
    }

    private fun advanceSuccessDetail(
        advanceDays: Int,
        startDate: String,
        endDate: String,
        newlyAccepted: Int,
        alreadyClaimed: Int,
    ): String = when {
        alreadyClaimed == 0 ->
            "已领取今天及未来 $advanceDays 天，共 ${newlyAccepted + alreadyClaimed} 天畅听 VIP"

        newlyAccepted == 0 ->
            "$startDate 至 $endDate 共 $alreadyClaimed 天此前均已领取，已重新确认"

        else ->
            "已完成 $startDate 至 $endDate：新领取 $newlyAccepted 天，$alreadyClaimed 天此前已领取"
    }

    private fun isAcceptedUpgrade(result: ApiEnvelope): Boolean =
        result.isSuccess || result.code == 297000 || result.code == 297002

    private fun handleLoginResult(result: LoginOutcome, fromQq: Boolean = false) {
        when (result) {
            is LoginOutcome.Success -> {
                try {
                    store.saveSession(result.session)
                } catch (_: Exception) {
                    showLoginFailure("无法安全保存登录状态，请重试")
                    return
                }
                session = result.session
                if (fromQq) clearWebViewCookies()
                countdownJob?.cancel()
                countdownJob = null
                _uiState.value = UiState(screen = AppScreen.Working("正在检查 VIP 状态…"))
                startVipFlow()
            }

            is LoginOutcome.MultipleAccounts -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.Login,
                        loginMethod = LoginMethod.SMS,
                        loginBusy = false,
                        qqBusy = false,
                        loginError = null,
                        accountChoices = result.accounts,
                    )
                }
            }

            is LoginOutcome.Failure -> {
                if (fromQq) clearWebViewCookies()
                val message = if (fromQq) "QQ 登录失败：${result.message}" else result.message
                showLoginFailure(message)
            }
        }
    }

    private fun showLoginFailure(message: String) {
        _uiState.update {
            it.copy(
                screen = AppScreen.Login,
                loginBusy = false,
                qqBusy = false,
                loginError = message,
                accountChoices = emptyList(),
            )
        }
    }

    private fun handleExpiredSession() {
        session = null
        store.clearSession()
        countdownJob?.cancel()
        countdownJob = null
        _uiState.value = UiState(
            screen = AppScreen.Login,
            loginNotice = "登录已过期，请重新登录",
        )
    }

    private fun ensureDevice(): DeviceInfo {
        if (device.isRegistered) return device
        return try {
            val registered = api.registerDevice(device)
            device = registered
            store.saveDevice(registered)
            registered
        } catch (error: Exception) {
            Log.w(TAG, "Device registration failed; continuing with a generated device id", error)
            device.copy(dfid = KugouCrypto.randomUpperDigits(24))
        }
    }

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in 60 downTo 1) {
                _uiState.update { it.copy(countdown = remaining) }
                delay(1000)
            }
            _uiState.update { it.copy(countdown = 0) }
        }
    }

    private fun setWorking(stage: String) {
        _uiState.update { it.copy(screen = AppScreen.Working(stage)) }
    }

    private fun showSuccess(detail: String, status: VipStatus) {
        val info = resultInfo(status)
        _uiState.update {
            it.copy(
                screen = AppScreen.Success(detail = detail, info = info),
                loginBusy = false,
                qqBusy = false,
            )
        }
    }

    private fun showFailure(reason: String, status: VipStatus?) {
        val info = resultInfo(status)
        _uiState.update {
            it.copy(
                screen = AppScreen.Failure(reason = reason, info = info),
                loginBusy = false,
                qqBusy = false,
            )
        }
    }

    private fun resultInfo(status: VipStatus?): VipCardInfo {
        val activeSession = session
        val accountName = activeSession?.nickname
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: activeSession?.let { "UID ${it.userId}" }
            ?: "未登录"
        return buildVipCardInfo(
            date = chinaToday(),
            accountName = accountName,
            status = status,
        )
    }

    private fun loginErrorMessage(error: Throwable): String = when (error) {
        is KugouApiException -> error.message
        else -> AppError.messageForThrowable(error)
    }

    private fun clearWebViewCookies() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    private fun chinaToday(): String =
        LocalDate.now(VipStatusParser.CHINA_ZONE).format(DateTimeFormatter.ISO_LOCAL_DATE)

    companion object {
        private const val TAG = "DailyVip"
        private const val ADVANCE_CLAIM_INTERVAL_MS = 800L
        private val PHONE_REGEX = Regex("^1\\d{10}$")
    }
}
