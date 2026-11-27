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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlcolin.sgconsole.data.TrafficDetail
import com.carlcolin.sgconsole.data.TrafficEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TrafficSort { TOTAL, CURRENT, MAX, OUT, IN, NAME }

@Composable
fun TrafficScreen(state: UiState, onRefresh: () -> Unit) {
    var sort by remember { mutableStateOf(TrafficSort.TOTAL) }
    var desc by remember { mutableStateOf(true) }
    val detail = state.trafficDetail
    val ifaces = sortEntries(detail.ifaces, sort, desc)
    val policies = sortEntries(detail.policies, sort, desc)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard("实时统计") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("下载", fmtBytes(detail.down) + "/s", Modifier.weight(1f), Cyan)
                    StatTile("上传", fmtBytes(detail.up) + "/s", Modifier.weight(1f), Green)
                    StatTile("总流量", fmtBytes(detail.totalIn + detail.totalOut), Modifier.weight(1f), TextMain)
                }
                Spacer(Modifier.height(10.dp))
                TrafficChart(
                    points = state.trafficHistory,
                    modifier = Modifier.fillMaxWidth().height(110.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "开启 ${fmtStart(detail.startTime)} · 运行 ${fmtUptime(detail.uptimeSeconds())}",
                    color = TextMuted,
                    fontSize = 11.sp
                )
                Text(
                    "峰值 ↓ ${fmtBytes(detail.maxDown)}/s · ↑ ${fmtBytes(detail.maxUp)}/s",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    TrafficSort.TOTAL to "总计",
                    TrafficSort.CURRENT to "当前",
                    TrafficSort.MAX to "峰值",
                    TrafficSort.OUT to "上传",
                    TrafficSort.IN to "下载",
                    TrafficSort.NAME to "名称"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = sort == key,
                        onClick = {
                            if (sort == key) desc = !desc else { sort = key; desc = true }
                        },
                        label = { Text(label + if (sort == key) (if (desc) " ↓" else " ↑") else "") }
                    )
                }
            }
        }
        item {
            SectionCard("网络接口") {
                if (ifaces.isEmpty()) {
                    Text("暂无数据", color = TextMuted, fontSize = 12.sp)
                } else {
                    ifaces.forEachIndexed { index, entry ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        TrafficEntryCard(entry)
                    }
                }
            }
        }
        item {
            SectionCard("策略 / 连接器") {
                if (policies.isEmpty()) {
                    Text("暂无数据", color = TextMuted, fontSize = 12.sp)
                } else {
                    policies.forEachIndexed { index, entry ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        TrafficEntryCard(entry)
                    }
                }
            }
        }
    }
}

private fun TrafficDetail.uptimeSeconds(): Long =
    startTime?.let { (System.currentTimeMillis() / 1000 - it).coerceAtLeast(0) } ?: 0

private fun fmtStart(start: Long?): String {
    if (start == null || start <= 0) return "—"
    return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(start * 1000))
}

@Composable
private fun TrafficEntryCard(entry: TrafficEntry) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Bg)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.name,
                    modifier = Modifier.weight(1f),
                    color = TextMain,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    fmtBytes(entry.inBytes + entry.outBytes),
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(8.dp))
            Row {
                MiniStat("上传", fmtBytes(entry.outBytes), Modifier.weight(1f))
                MiniStat("下载", fmtBytes(entry.inBytes), Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Row {
                MiniStat("当前 ↑", fmtBytes(entry.outSpeed) + "/s", Modifier.weight(1f), Green)
                MiniStat("当前 ↓", fmtBytes(entry.inSpeed) + "/s", Modifier.weight(1f), Cyan)
            }
            Spacer(Modifier.height(4.dp))
            Row {
                MiniStat("峰值 ↑", fmtBytes(entry.outMax) + "/s", Modifier.weight(1f))
                MiniStat("峰值 ↓", fmtBytes(entry.inMax) + "/s", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = TextMain) {
    Column(modifier) {
        Text(label, color = TextMuted, fontSize = 10.sp)
        Text(value, color = color, fontSize = 12.sp)
    }
}

private fun sortEntries(
    list: List<TrafficEntry>,
    sort: TrafficSort,
    desc: Boolean
): List<TrafficEntry> {
    val comparator: Comparator<TrafficEntry> = when (sort) {
        TrafficSort.TOTAL -> compareBy { it.inBytes + it.outBytes }
        TrafficSort.CURRENT -> compareBy { it.inSpeed + it.outSpeed }
        TrafficSort.MAX -> compareBy { it.inMax + it.outMax }
        TrafficSort.OUT -> compareBy { it.outBytes }
        TrafficSort.IN -> compareBy { it.inBytes }
        TrafficSort.NAME -> compareBy { it.name.lowercase() }
    }
    return if (desc) list.sortedWith(comparator.reversed()) else list.sortedWith(comparator)
}
