package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onClearAvoided: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard("连接") {
            Text(state.device.name, color = TextMain, style = MaterialTheme.typography.titleMedium)
            Text(
                listOf(state.device.platform, state.device.version)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRefresh) { Text("刷新") }
                OutlinedButton(onClick = onDisconnect) { Text("断开连接", color = Red) }
            }
        }
        SectionCard("避让") {
            Text("当前避让 ${state.avoided.size} 个策略", color = TextMain)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onClearAvoided, enabled = state.avoided.isNotEmpty()) {
                Text("清除全部避让")
            }
        }
        SectionCard("关于") {
            Text(
                "SG Console 是非官方 Surge 控制台，不收集任何数据。",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "需要 Surge 开启 http-api，并允许局域网访问。",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "版本 0.1.0 · 包名 com.carlcolin.sgconsole",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
