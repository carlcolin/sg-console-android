package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        item { HeaderCard(state, onRefresh) }
        item { TrafficCard(state) }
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
        item { EventsCard(state) }
        item { RecentCard(state) }
    }
}

@Composable
private fun HeaderCard(state: UiState, onRefresh: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.device.name, style = MaterialTheme.typography.titleLarge, color = TextMain)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("运行中", Green)
                    if (state.device.platform.isNotBlank()) {
                        Pill(state.device.platform, Cyan)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.device.version.isNotBlank()) {
                        Pill("v${state.device.version}", TextMuted)
                    }
                    Pill(if (state.demo) "演示数据" else "HTTP API", Amber)
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMuted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LatencyRing(state.apiLatency)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("API 响应", color = TextMuted, fontSize = 11.sp)
                Text(
                    latencyLabel(state.apiLatency),
                    color = latencyColor(state.apiLatency?.toInt()),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("最近一次 /v1/environment", color = TextMuted, fontSize = 10.sp)
                Text("更新 ${fmtClock(state.lastUpdated)}", color = TextMuted, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EngineStat("引擎内存", state.metrics.mem?.let { fmtBytes(it) } ?: "—", Modifier.weight(1f))
            EngineStat("运行时长", state.metrics.uptime?.let { fmtUptime(it) } ?: "—", Modifier.weight(1f))
            EngineStat("资源异常", state.resourceErrors.toString(), Modifier.weight(1f), state.resourceErrors > 0)
        }
    }
}

@Composable
private fun LatencyRing(latency: Long?) {
    val color = latencyColor(latency?.toInt())
    val pct = when {
        latency == null || latency < 0 -> 0f
        else -> ((100f - latency / 5f).coerceIn(15f, 100f)) / 100f
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(78.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            drawArc(Color(0xFF1F2937), -90f, 360f, false, style = Stroke(stroke))
            if (pct > 0f) {
                drawArc(color, -90f, 360f * pct, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(latency?.toString() ?: "—", color = TextMain, fontSize = 18.sp)
            Text("ms", color = TextMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun EngineStat(label: String, value: String, modifier: Modifier = Modifier, bad: Boolean = false) {
    Column(modifier) {
        Text(label, color = TextMuted, fontSize = 10.sp)
        Text(value, color = if (bad) Red else TextMain, fontSize = 12.sp)
    }
}

private fun latencyLabel(latency: Long?): String = when {
    latency == null -> "—"
    latency < 100 -> "良好"
    latency < 250 -> "一般"
    else -> "偏慢"
}

private fun fmtClock(ms: Long): String {
    if (ms <= 0) return "—"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ms))
}

@Composable
private fun TrafficCard(state: UiState) {
    val detail = state.trafficDetail
    SectionCard("实时流量") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StatTile("下载", fmtBytes(detail.down) + "/s", Modifier.weight(1f), Cyan)
            StatTile("上传", fmtBytes(detail.up) + "/s", Modifier.weight(1f), Green)
            StatTile("总计", fmtBytes(detail.totalIn + detail.totalOut), Modifier.weight(1f), TextMain)
        }
        Spacer(Modifier.height(10.dp))
        TrafficChart(
            points = state.trafficHistory,
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "峰值 下行 ${fmtBytes(detail.maxDown)}/s · 上行 ${fmtBytes(detail.maxUp)}/s",
            color = TextMuted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun EventsCard(state: UiState) {
    if (state.events.isEmpty()) return
    SectionCard("事件") {
        state.events.take(6).forEach { event ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        event.content.ifBlank { "—" },
                        color = TextMain,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(event.date, color = TextMuted, fontSize = 10.sp)
                }
                Pill(event.type.take(10), eventColor(event.type))
            }
        }
    }
}

private fun eventColor(type: String): Color = when {
    type.contains("error", true) -> Red
    type.contains("warn", true) -> Amber
    type.contains("notify", true) -> Cyan
    else -> TextMuted
}

@Composable
private fun RecentCard(state: UiState) {
    if (state.requests.isEmpty()) return
    SectionCard("最近请求") {
        state.requests.take(5).forEach { request ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Pill(request.method, Cyan)
                Spacer(Modifier.width(6.dp))
                Text(
                    hostOf(request.url),
                    modifier = Modifier.weight(1f),
                    color = TextMain,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(request.policy, color = TextMuted, fontSize = 10.sp)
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
