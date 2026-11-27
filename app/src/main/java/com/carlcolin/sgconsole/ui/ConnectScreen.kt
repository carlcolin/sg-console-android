package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlcolin.sgconsole.data.SavedConnection

@Composable
fun ConnectScreen(
    state: UiState,
    onConnect: (String, String, Boolean) -> Unit,
    onSelectSaved: (SavedConnection) -> Unit,
    onRemoveSaved: (SavedConnection) -> Unit,
    onDemo: () -> Unit,
    snackbar: SnackbarHostState
) {
    var base by rememberSaveable { mutableStateOf("") }
    var key by rememberSaveable { mutableStateOf("") }
    var remember by rememberSaveable { mutableStateOf(true) }
    var showKey by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(56.dp))
            Text("SG Console", style = MaterialTheme.typography.headlineMedium, color = TextMain)
            Text(
                "非官方 Surge 局域网控制台",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = base,
                onValueChange = { base = it },
                label = { Text("API 地址") },
                placeholder = { Text("http://192.168.1.10:6171") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None
                else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showKey = !showKey }) {
                        Text(if (showKey) "隐藏" else "显示")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = remember, onCheckedChange = { remember = it })
                Spacer(Modifier.width(8.dp))
                Text(
                    "记住连接（Key 加密保存在本机）",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            state.error?.let {
                Text(
                    it,
                    color = Red,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onConnect(base, key, remember) },
                enabled = !state.busy && base.isNotBlank() && key.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Bg
                    )
                } else {
                    Text("连接")
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDemo, modifier = Modifier.fillMaxWidth()) {
                Text("先看演示界面")
            }
            Spacer(Modifier.height(20.dp))
            if (state.saved.isNotEmpty()) {
                Text("已保存的连接", style = MaterialTheme.typography.titleSmall, color = TextMain)
                Spacer(Modifier.height(4.dp))
                state.saved.forEach { connection ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSaved(connection) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                connection.name,
                                color = TextMain,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                connection.base,
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { onRemoveSaved(connection) }) {
                            Text("删除", color = Red, fontSize = 11.sp)
                        }
                    }
                }
                Text(
                    "点条目直接连接；删除只移除本机保存",
                    color = TextMuted,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(16.dp))
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "需要 Surge 开启 http-api，且手机与 Surge 在同一局域网或 VPN 内。",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(Modifier.height(56.dp))
        }
    }
}
