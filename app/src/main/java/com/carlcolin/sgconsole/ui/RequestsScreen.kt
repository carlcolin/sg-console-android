package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlcolin.sgconsole.data.RequestItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RequestsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onTab: (String) -> Unit,
    onQuery: (String) -> Unit,
    onDetail: (RequestItem) -> Unit,
    onKill: (Long) -> Unit,
    onCloseDetail: () -> Unit
) {
    val active = state.requestTab == "active"
    val source = if (active) state.activeRequests else state.requests
    val query = state.requestQuery.trim().lowercase()
    val list = if (query.isEmpty()) {
        source
    } else {
        source.filter {
            "${it.url} ${it.policy} ${it.rule} ${it.method} ${it.status}".lowercase().contains(query)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = !active,
                    onClick = { onTab("recent") },
                    label = { Text("最近 ${state.requests.size}") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = active,
                    onClick = { onTab("active") },
                    label = { Text("活动 ${state.activeRequests.size}") }
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMuted)
                }
            }
            OutlinedTextField(
                value = state.requestQuery,
                onValueChange = onQuery,
                label = { Text("过滤 URL / 策略 / 规则") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (list.isEmpty()) {
            Text(
                if (active) "当前没有活动请求" else "暂无请求记录",
                color = TextMuted,
                modifier = Modifier.padding(24.dp)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(list, key = { it.id }) { item ->
                    RequestRow(
                        item = item,
                        active = active,
                        onClick = { onDetail(item) },
                        onKill = { onKill(item.id) }
                    )
                }
            }
        }
    }

    state.requestDetail?.let { detail ->
        RequestDetailDialog(detail, onCloseDetail)
    }
}

@Composable
private fun RequestRow(
    item: RequestItem,
    active: Boolean,
    onClick: () -> Unit,
    onKill: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(item.method, Cyan)
                Spacer(Modifier.width(8.dp))
                Text(
                    item.status,
                    color = statusColor(item.status),
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.weight(1f))
                Text(
                    item.policy,
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (active) {
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = onKill) {
                        Text("结束", color = Red, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                hostOf(item.url),
                color = TextMain,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                pathOf(item.url),
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${fmtBytes(item.inBytes + item.outBytes)} · ${item.rule}",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RequestDetailDialog(item: RequestItem, onClose: () -> Unit) {
    val duration = if (item.startDate > 0 && item.completedDate > 0) {
        ((item.completedDate - item.startDate) * 1000).toInt()
    } else null

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("请求详情", color = TextMain) },
        text = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp)
            ) {
                detailRow("方法", item.method)
                detailRow("状态", item.status)
                detailRow("URL", item.url)
                detailRow("策略", item.policy)
                detailRow("规则", item.rule)
                detailRow("时间", fmtTime(item.startDate))
                detailRow("耗时", duration?.let { fmtMs(it) } ?: "—")
                detailRow("流量", "${fmtBytes(item.inBytes)} ↓ / ${fmtBytes(item.outBytes)} ↑")
                if (item.requestHeader.isNotBlank()) {
                    HorizontalDivider(color = Color(0xFF1F2937), modifier = Modifier.padding(vertical = 8.dp))
                    Text("请求头", color = TextMuted, fontSize = 11.sp)
                    Text(
                        item.requestHeader,
                        color = TextMain,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (item.notes.isNotBlank()) {
                    HorizontalDivider(color = Color(0xFF1F2937), modifier = Modifier.padding(vertical = 8.dp))
                    Text("备注", color = TextMuted, fontSize = 11.sp)
                    Text(item.notes, color = TextMain, fontSize = 11.sp)
                }
                if (item.timing.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF1F2937), modifier = Modifier.padding(vertical = 8.dp))
                    Text("计时", color = TextMuted, fontSize = 11.sp)
                    item.timing.forEach { (name, ms) ->
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                            Text(name, Modifier.weight(1f), color = TextMuted, fontSize = 10.sp)
                            Text(fmtMs(ms.toInt()), color = TextMain, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("关闭") }
        },
        containerColor = Panel
    )
}

@Composable
private fun detailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = TextMuted, fontSize = 11.sp, modifier = Modifier.width(48.dp))
        Text(
            value,
            color = TextMain,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun statusColor(status: String): Color = when {
    status.startsWith("2") -> Green
    status.startsWith("3") -> Cyan
    status.startsWith("4") || status.startsWith("5") -> Red
    status == "活动" -> Amber
    else -> TextMuted
}

fun fmtTime(seconds: Double): String {
    if (seconds <= 0) return "—"
    val ms = if (seconds > 1_000_000_000_000.0) seconds.toLong() else (seconds * 1000).toLong()
    return SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ms))
}

fun hostOf(url: String): String =
    runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)

fun pathOf(url: String): String =
    runCatching {
        val path = java.net.URI(url).rawPath
        if (path.isNullOrBlank()) "/" else path
    }.getOrDefault("/")
