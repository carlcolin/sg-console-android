package com.carlcolin.sgconsole.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlcolin.sgconsole.data.Group

@Composable
fun PoliciesScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onSelect: (Group, String) -> Unit,
    onAvoid: (String, Boolean) -> Unit,
    onClearAvoided: () -> Unit,
    onTestGroup: (String) -> Unit,
    onTestAll: () -> Unit
) {
    var expanded by remember { mutableStateOf(setOf<String>()) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("策略组", style = MaterialTheme.typography.titleMedium, color = TextMain)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onTestAll) {
                Text("测试全部", fontSize = 11.sp)
            }
            if (state.avoided.isNotEmpty()) {
                TextButton(onClick = onClearAvoided) {
                    Text("清除避让 (${state.avoided.size})")
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = TextMuted)
            }
        }
        if (state.groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无策略组", color = TextMuted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.groups, key = { it.name }) { group ->
                    GroupCard(
                        group = group,
                        expanded = expanded.contains(group.name),
                        onToggle = {
                            expanded = if (expanded.contains(group.name)) {
                                expanded - group.name
                            } else {
                                expanded + group.name
                            }
                        },
                        onSelect = onSelect,
                        onAvoid = onAvoid,
                        onTest = { onTestGroup(group.name) },
                        overridden = state.overrides.containsKey(group.name)
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupCard(
    group: Group,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelect: (Group, String) -> Unit,
    onAvoid: (String, Boolean) -> Unit,
    onTest: () -> Unit,
    overridden: Boolean
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(group.name, color = TextMain, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${group.members.size} 个节点 · ${group.type.uppercase()}",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                group.selected?.let { Pill(it, if (overridden) Amber else Green) }
                TextButton(onClick = onTest) {
                    Text("测速", fontSize = 10.sp)
                }
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = TextMuted
                )
            }
            if (expanded) {
                HorizontalDivider(color = Color(0xFF1F2937))
                group.members.forEach { member ->
                    val selected = group.selected == member.name
                    val accent = if (overridden) Amber else Green
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    member.avoided -> Red.copy(alpha = 0.06f)
                                    selected -> accent.copy(alpha = 0.08f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onSelect(group, member.name) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            member.name,
                            modifier = Modifier.weight(1f),
                            color = when {
                                member.avoided -> Red
                                selected -> accent
                                else -> TextMain
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selected) {
                            Pill("当前", accent)
                            Spacer(Modifier.width(4.dp))
                        }
                        member.type?.let {
                            Spacer(Modifier.width(4.dp))
                            Pill(it.take(12), TextMuted)
                        }
                        Text(
                            fmtMs(member.ms),
                            color = latencyColor(member.ms),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                        if (isAutoType(group.type)) {
                            TextButton(onClick = { onAvoid(member.name, !member.avoided) }) {
                                Text(
                                    if (member.avoided) "恢复" else "避让",
                                    fontSize = 11.sp,
                                    color = if (member.avoided) Red else TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun isAutoType(type: String): Boolean =
    listOf("smart", "url-test", "fallback", "load-balance", "subnet").any { type.contains(it) }
