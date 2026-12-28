package com.nexopulse.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.data.model.ProcessCategory
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.ui.components.NexoBadge
import com.nexopulse.android.ui.components.formatKbToMb
import com.nexopulse.android.ui.components.monoStyle
import com.nexopulse.android.ui.theme.NexoTheme
import com.nexopulse.android.viewmodel.MainUiState
import com.nexopulse.android.viewmodel.ProcessSortKey
import java.util.Locale

@Composable
fun ProcessesScreen(
    uiState: MainUiState,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (ProcessCategory?) -> Unit,
    onSortClick: (ProcessSortKey) -> Unit,
    onProcessClick: (ProcessInfoItem) -> Unit,
    onRequestShizuku: () -> Unit
) {
    val c = NexoTheme.colors
    val filtered = uiState.snapshot.processes
        .filter { uiState.procCategory == null || it.category == uiState.procCategory }
        .filter {
            val q = uiState.procQuery.trim()
            q.isEmpty() ||
                it.name.contains(q, ignoreCase = true) ||
                it.packageName.contains(q, ignoreCase = true) ||
                it.pid.toString().contains(q)
        }
        .let { list ->
            val cmp: Comparator<ProcessInfoItem> = when (uiState.procSortKey) {
                ProcessSortKey.CPU -> compareBy { it.cpuPercent }
                ProcessSortKey.MEMORY -> compareBy { it.rssKb }
                ProcessSortKey.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            }
            if (uiState.procSortAsc) list.sortedWith(cmp) else list.sortedWith(cmp.reversed())
        }

    fun arrow(key: ProcessSortKey): String =
        if (uiState.procSortKey == key) (if (uiState.procSortAsc) " ↑" else " ↓") else ""

    Column(modifier = Modifier.fillMaxSize()) {
        // 搜索 + 分类 + 排序表头
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.appBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 哑光自定义搜索框
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceBg)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    if (uiState.procQuery.isEmpty()) {
                        Text("搜索进程名 / 包名 / PID...", fontSize = 12.sp, color = c.textMuted)
                    }
                    BasicTextField(
                        value = uiState.procQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 12.sp, color = c.textPrimary),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 分类分段切换
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceBg)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CatChip("全部", uiState.procCategory == null) { onCategoryChange(null) }
                    CatChip("应用", uiState.procCategory == ProcessCategory.USER) { onCategoryChange(ProcessCategory.USER) }
                    CatChip("系统", uiState.procCategory == ProcessCategory.SYSTEM) { onCategoryChange(ProcessCategory.SYSTEM) }
                }
                Text(
                    text = "${filtered.size} 项",
                    style = monoStyle(size = 11, color = c.textMuted)
                )
            }

            // 排序表头
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "进程 / 包名${arrow(ProcessSortKey.NAME)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (uiState.procSortKey == ProcessSortKey.NAME) c.accent else c.textMuted,
                    modifier = Modifier.clickable { onSortClick(ProcessSortKey.NAME) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.width(50.dp), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            text = "CPU${arrow(ProcessSortKey.CPU)}",
                            style = monoStyle(
                                size = 12,
                                weight = FontWeight.Medium,
                                color = if (uiState.procSortKey == ProcessSortKey.CPU) c.accent else c.textMuted
                            ),
                            modifier = Modifier.clickable { onSortClick(ProcessSortKey.CPU) }
                        )
                    }
                    Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            text = "内存${arrow(ProcessSortKey.MEMORY)}",
                            style = monoStyle(
                                size = 12,
                                weight = FontWeight.Medium,
                                color = if (uiState.procSortKey == ProcessSortKey.MEMORY) c.accent else c.textMuted
                            ),
                            modifier = Modifier.clickable { onSortClick(ProcessSortKey.MEMORY) }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = c.border)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (uiState.snapshot.permissionMode == PermissionMode.L1_STANDARD) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.amberSoft)
                            .border(1.dp, c.amber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onRequestShizuku)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Android 10+ 系统沙箱限制普通应用读取其他进程。当前展示真实自身进程；点击此处激活 Shizuku 可解锁全机进程列表、强停与冻结。",
                            fontSize = 12.sp,
                            color = c.textPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            items(filtered, key = { it.pid }) { proc ->
                // 锁定固定行高 60dp，杜绝实时刷新时列表晃动
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clickable { onProcessClick(proc) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = proc.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val (fg, bg) = when {
                                proc.isFrozen -> c.red to c.redSoft
                                proc.isSelf -> c.accent to c.accentSoft
                                proc.category == ProcessCategory.USER -> c.green to c.greenSoft
                                else -> c.textMuted to c.elevatedBg
                            }
                            NexoBadge(text = proc.stateBadge, fg = fg, bg = bg)
                        }
                        Text(
                            text = "PID ${proc.pid} · ${proc.packageName}",
                            style = monoStyle(size = 10, color = c.textMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(50.dp), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = String.format(Locale.US, "%.1f%%", proc.cpuPercent),
                                style = monoStyle(
                                    size = 12,
                                    weight = FontWeight.SemiBold,
                                    color = if (proc.cpuPercent >= 10f) c.amber else c.accent
                                )
                            )
                        }
                        Column(
                            modifier = Modifier.width(56.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = formatKbToMb(proc.rssKb),
                                style = monoStyle(size = 12, weight = FontWeight.SemiBold, color = c.textPrimary)
                            )
                            val frac = (proc.rssKb / (1024f * 1024f)).coerceIn(0.05f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(c.barTrack)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .fillMaxHeight()
                                        .background(c.green)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = c.border)
            }

            // 免 Root 可选：最近活跃应用
            if (uiState.snapshot.permissionMode == PermissionMode.L1_STANDARD && uiState.snapshot.usageApps.isNotEmpty()) {
                item {
                    Text(
                        text = "近 24 小时前台活跃应用（UsageStats）",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.textMuted,
                        modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 6.dp)
                    )
                }
                items(uiState.snapshot.usageApps, key = { "usage_${it.packageName}" }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, fontSize = 13.sp, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = monoStyle(size = 10, color = c.textMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = "${app.foregroundMinutes} min · ${app.lastUsedLabel}",
                            style = monoStyle(size = 11, color = c.green)
                        )
                    }
                    HorizontalDivider(color = c.border)
                }
            }
        }
    }
}

@Composable
private fun CatChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = NexoTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) c.accent else c.textMuted
        )
    }
}
