package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OverviewScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onOutbound: (String) -> Unit,
    onFeature: (String, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text(
                            state.device.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextMain
                        )
                        Text(
                            listOf(state.device.platform, state.device.version)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .ifBlank { "Surge" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    if (state.demo) Pill("DEMO", Amber)
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMuted)
                    }
                }
            }
        }
        item {
            SectionCard("实时流量") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatTile("下行", fmtBytes(state.traffic.down) + "/s", Modifier.weight(1f), Cyan)
                    StatTile("上行", fmtBytes(state.traffic.up) + "/s", Modifier.weight(1f), Green)
                    StatTile(
                        "累计",
                        fmtBytes(state.traffic.totalIn + state.traffic.totalOut),
                        Modifier.weight(1f),
                        TextMain
                    )
                }
            }
        }
        item {
            SectionCard("出站模式") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("rule" to "规则", "proxy" to "全局", "direct" to "直连").forEach { (mode, label) ->
                        FilterChip(
                            selected = state.outbound == mode,
                            onClick = { onOutbound(mode) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
        item {
            SectionCard("功能开关") {
                FeatureRow("MITM", state.features.mitm) { onFeature("mitm", it) }
                FeatureRow("Rewrite", state.features.rewrite) { onFeature("rewrite", it) }
                FeatureRow("Scripting", state.features.scripting) { onFeature("scripting", it) }
                FeatureRow("Capture", state.features.capture) { onFeature("capture", it) }
            }
        }
        item {
            SectionCard("策略组") {
                if (state.groups.isEmpty()) {
                    Text("暂无数据", color = TextMuted)
                }
                state.groups.take(6).forEach { group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            group.name,
                            modifier = Modifier.weight(1f),
                            color = TextMain,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            group.selected ?: group.type.uppercase(),
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), color = TextMain)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
