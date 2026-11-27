package com.carlcolin.sgconsole.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlcolin.sgconsole.data.DnsRecord

@Composable
fun DnsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onTab: (String) -> Unit,
    onQuery: (String) -> Unit,
    onFlush: () -> Unit,
    onTestDelay: () -> Unit
) {
    val dynamic = state.dnsTab == "dynamic"
    val source = if (dynamic) state.dns.dynamic else state.dns.static
    val query = state.dnsQuery.trim().lowercase()
    val list = if (query.isEmpty()) {
        source
    } else {
        source.filter {
            "${it.domain} ${it.server} ${it.addresses.joinToString(" ")} ${it.source} ${it.comment} ${it.path}"
                .lowercase()
                .contains(query)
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
                    selected = dynamic,
                    onClick = { onTab("dynamic") },
                    label = { Text("动态 ${state.dns.dynamic.size}") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = !dynamic,
                    onClick = { onTab("static") },
                    label = { Text("静态 ${state.dns.static.size}") }
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onTestDelay) { Text("测延迟", fontSize = 11.sp) }
                TextButton(onClick = onFlush) { Text("清缓存", fontSize = 11.sp) }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMuted)
                }
            }
            OutlinedTextField(
                value = state.dnsQuery,
                onValueChange = onQuery,
                label = { Text("搜索域名 / IP / DNS 服务器") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (dynamic) "DNS 缓存" else "本地静态记录",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.weight(1f))
                state.dnsDelay?.let { delay ->
                    Text("DNS 延迟 ${delay}ms", color = latencyColor(delay.toInt()), fontSize = 11.sp)
                }
            }
        }
        if (list.isEmpty()) {
            Text(
                if (query.isBlank()) "暂无记录" else "没有匹配的 DNS 记录",
                color = TextMuted,
                modifier = Modifier.padding(24.dp)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(list) { record ->
                    DnsRow(record, dynamic)
                }
            }
        }
    }
}

@Composable
private fun DnsRow(record: DnsRecord, dynamic: Boolean) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    record.domain.ifBlank { "—" },
                    modifier = Modifier.weight(1f),
                    color = TextMain,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (record.server.isNotBlank() && dynamic) {
                    Pill("DNS ${record.server}", TextMuted)
                }
            }
            if (record.addresses.isNotEmpty()) {
                Text(
                    record.addresses.joinToString("  "),
                    color = Cyan,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                Text("N/A", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            val meta = listOfNotNull(
                record.source.takeIf { it.isNotBlank() }?.let { "来源 $it" },
                record.comment.takeIf { it.isNotBlank() }?.let { "备注 $it" },
                record.path.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    meta,
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
