package com.moekoe.dailyvip.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moekoe.dailyvip.protocol.AccountChoice

@Composable
fun LoginScreen(
    state: UiState,
    onSelectMethod: (LoginMethod) -> Unit,
    onPhoneChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onLogin: () -> Unit,
    onBeginQq: () -> Unit,
    onChooseAccount: (AccountChoice) -> Unit,
    onDismissAccounts: () -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "♪",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "登录酷狗账号",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "登录后自动检查并领取每日 VIP",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))

        LoginMethodSwitch(
            selected = state.loginMethod,
            enabled = !state.loginBusy && !state.sendingCode,
            onSelect = onSelectMethod,
        )
        Spacer(Modifier.height(18.dp))

        if (state.loginNotice != null) {
            MessageCard(text = state.loginNotice)
            Spacer(Modifier.height(12.dp))
        }
        if (state.loginError != null) {
            MessageCard(text = state.loginError, error = true)
            Spacer(Modifier.height(12.dp))
        }

        when (state.loginMethod) {
            LoginMethod.SMS -> SmsLoginForm(
                state = state,
                onPhoneChange = onPhoneChange,
                onCodeChange = onCodeChange,
                onSendCode = onSendCode,
                onLogin = onLogin,
            )

            LoginMethod.QQ -> QqLoginEntry(
                busy = state.loginBusy,
                onBeginQq = onBeginQq,
            )
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "非酷狗官方应用 · 仅用于管理你本人的账号",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    if (state.accountChoices.isNotEmpty()) {
        AccountPickerDialog(
            accounts = state.accountChoices,
            busy = state.loginBusy,
            onChoose = onChooseAccount,
            onDismiss = onDismissAccounts,
        )
    }
}

@Composable
private fun LoginMethodSwitch(
    selected: LoginMethod,
    enabled: Boolean,
    onSelect: (LoginMethod) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(4.dp),
    ) {
        LoginMethodTab(
            text = "短信登录",
            selected = selected == LoginMethod.SMS,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(LoginMethod.SMS) },
        )
        LoginMethodTab(
            text = "QQ 登录",
            selected = selected == LoginMethod.QQ,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(LoginMethod.QQ) },
        )
    }
}

@Composable
private fun LoginMethodTab(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .background(
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SmsLoginForm(
    state: UiState,
    onPhoneChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onLogin: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val codeFocusRequester = remember { FocusRequester() }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = state.phone,
            onValueChange = onPhoneChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.loginBusy && !state.sendingCode,
            label = { Text("手机号") },
            placeholder = { Text("请输入 11 位手机号") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { codeFocusRequester.requestFocus() },
            ),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.code,
            onValueChange = onCodeChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(codeFocusRequester),
            enabled = !state.loginBusy && !state.sendingCode,
            label = { Text("短信验证码") },
            placeholder = { Text("请输入验证码") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onLogin()
                },
            ),
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
        ) {
            TextButton(
                onClick = onSendCode,
                enabled = !state.sendingCode && state.countdown == 0 && !state.loginBusy,
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(
                    text = when {
                        state.sendingCode -> "发送中…"
                        state.countdown > 0 -> "${state.countdown} 秒后可重发"
                        else -> "发送验证码"
                    },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                focusManager.clearFocus()
                onLogin()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !state.loginBusy && !state.sendingCode,
            shape = RoundedCornerShape(14.dp),
        ) {
            if (state.loginBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (state.loginBusy) "登录中…" else "登录")
        }
    }
}

@Composable
private fun QqLoginEntry(
    busy: Boolean,
    onBeginQq: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "使用 QQ 账号授权",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "将打开腾讯 QQ 官方授权页面。账号登录与安全验证由腾讯完成，授权成功后会自动返回并开始检查会员。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onBeginQq,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (busy) "正在打开授权页…" else "前往 QQ 授权")
            }
        }
    }
}

@Composable
private fun AccountPickerDialog(
    accounts: List<AccountChoice>,
    busy: Boolean,
    onChoose: (AccountChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("选择要登录的账号") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "该手机号绑定了多个酷狗账号，请选择一个。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                accounts.forEach { account ->
                    OutlinedButton(
                        onClick = { onChoose(account) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = account.nickname.ifBlank { "未命名用户" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = buildString {
                                    append("UID ")
                                    append(account.userId)
                                    if (account.level != null) {
                                        append(" · Lv ")
                                        append(account.level)
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("取消")
            }
        },
    )
}
