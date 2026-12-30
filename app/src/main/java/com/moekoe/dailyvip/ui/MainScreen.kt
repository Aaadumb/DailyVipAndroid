package com.moekoe.dailyvip.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun MainScreen(
    screen: AppScreen,
    onLogout: () -> Unit,
    onRetry: () -> Unit,
    onForceRefresh: () -> Unit,
    onExitApp: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = "每日畅听",
            onLogout = onLogout,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (screen) {
                    is AppScreen.Working -> WorkingContent(screen.stage, onExitApp)
                    is AppScreen.Success -> SuccessContent(screen, onForceRefresh, onExitApp)
                    is AppScreen.Failure -> FailureContent(screen, onRetry, onExitApp)
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun WorkingContent(stage: String, onExitApp: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    CircularProgressIndicator(
        modifier = Modifier.size(72.dp),
        strokeWidth = 6.dp,
    )
    Spacer(Modifier.height(34.dp))
    Text(
        text = stage,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "请稍候，正在自动完成",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(34.dp))
    ExitProgramButton(onExitApp)
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun SuccessContent(
    screen: AppScreen.Success,
    onForceRefresh: () -> Unit,
    onExitApp: () -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    ResultMark(success = true)
    Spacer(Modifier.height(22.dp))
    Text(
        text = "申请成功",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = screen.detail,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))
    VipInfoCard(screen.info)
    Spacer(Modifier.height(18.dp))
    Button(
        onClick = onForceRefresh,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text("强制刷新")
    }
    Spacer(Modifier.height(10.dp))
    ExitProgramButton(onExitApp)
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun FailureContent(
    screen: AppScreen.Failure,
    onRetry: () -> Unit,
    onExitApp: () -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    ResultMark(success = false)
    Spacer(Modifier.height(22.dp))
    Text(
        text = "申请失败",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = screen.reason,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))
    VipInfoCard(screen.info)
    Spacer(Modifier.height(20.dp))
    Button(
        onClick = onRetry,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text("重新尝试")
    }
    Spacer(Modifier.height(10.dp))
    ExitProgramButton(onExitApp)
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun VipInfoCard(info: VipCardInfo) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = info.date,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            InfoRow("账号", info.accountName)
            Spacer(Modifier.height(10.dp))
            InfoRow("畅听 VIP", info.listeningVip)
            Spacer(Modifier.height(10.dp))
            InfoRow("概念 VIP", info.conceptVip)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(78.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun ExitProgramButton(onExitApp: () -> Unit) {
    OutlinedButton(
        onClick = onExitApp,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Text("退出程序")
    }
}
