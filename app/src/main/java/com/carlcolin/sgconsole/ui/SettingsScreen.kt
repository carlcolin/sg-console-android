package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onClearAvoided: () -> Unit,
    onRefreshResources: () -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onLoadProfile: () -> Unit
) {
    var showProfile by remember { mutableStateOf(false) }
    var wantProfile by remember { mutableStateOf(false) }
    LaunchedEffect(state.profileText) {
        if (wantProfile && state.profileText.isNotBlank()) {
            showProfile = true
            wantProfile = false
        }
    }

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
            Text(
                state.baseUrl.ifBlank { "—" },
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRefresh) { Text("刷新") }
                OutlinedButton(onClick = onDisconnect) { Text("断开连接", color = Red) }
            }
        }

        SectionCard("外部资源") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${state.resources.size} 个资源", color = TextMain)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRefreshResources) { Text("刷新", fontSize = 11.sp) }
                TextButton(onClick = onUpdateAllResources) { Text("全部更新", fontSize = 11.sp) }
            }
            if (state.resources.isEmpty()) {
                Text("暂无外部资源", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            state.resources.forEach { resource ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            resource.path,
                            color = TextMain,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            buildString {
                                append(resource.type)
                                resource.fromModule?.let { append(" · $it") }
                                append(if (resource.ready && resource.error == null) " · 就绪" else " · 异常")
                                append(" · ")
                                append(if (resource.updatedAt > 0) "上次更新 ${fmtUpdatedAt(resource.updatedAt)}" else "从未更新")
                            },
                            color = if (resource.ready && resource.error == null) TextMuted else Red,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        resource.error?.let { err ->
                            Text(err, color = Red, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    TextButton(onClick = { onUpdateResource(resource.key) }) {
                        Text("更新", fontSize = 11.sp)
                    }
                }
            }
        }

        SectionCard("配置") {
            Text("查看 Surge 当前配置（密钥已脱敏）", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                wantProfile = true
                onLoadProfile()
                if (state.profileText.isNotBlank()) showProfile = true
            }) { Text("查看当前配置") }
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
                "版本 0.3.5 · 包名 com.carlcolin.sgconsole",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showProfile) {
        AlertDialog(
            onDismissRequest = { showProfile = false },
            title = { Text("当前配置", color = TextMain) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        state.profileText.ifBlank { "配置为空" },
                        color = TextMain,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfile = false }) { Text("关闭") }
            },
            containerColor = Panel
        )
    }
}


private fun fmtUpdatedAt(seconds: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(seconds * 1000))
