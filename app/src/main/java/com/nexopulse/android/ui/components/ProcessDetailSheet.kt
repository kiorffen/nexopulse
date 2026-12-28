package com.nexopulse.android.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.ui.theme.NexoTheme
import java.util.Locale

/**
 * 方案 A 进程底部详情抽屉：展示 meminfo 四层内存分布、冻结/解冻、强制停止与系统详情跳转
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessDetailSheet(
    proc: ProcessInfoItem,
    permMode: PermissionMode,
    onDismiss: () -> Unit,
    onToggleFreeze: (ProcessInfoItem) -> Unit,
    onForceStop: (ProcessInfoItem) -> Unit
) {
    val c = NexoTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surfaceBg,
        contentColor = c.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 标题区
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = proc.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        NexoBadge(
                            text = proc.stateBadge,
                            fg = if (proc.isFrozen) c.red else c.accent,
                            bg = if (proc.isFrozen) c.redSoft else c.accentSoft
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${proc.packageName} · PID ${proc.pid} · UID ${proc.uid}",
                        style = monoStyle(size = 11, color = c.textMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 四格核心数字
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatTile("CPU", String.format(Locale.US, "%.1f%%", proc.cpuPercent), c.accent, Modifier.weight(1f))
                MiniStatTile("内存", formatKbToMb(proc.rssKb), c.green, Modifier.weight(1f))
                MiniStatTile("线程", if (proc.threads > 0) proc.threads.toString() else "-", c.textPrimary, Modifier.weight(1f))
                MiniStatTile("分类", proc.category.label, c.purple, Modifier.weight(1f))
            }

            // meminfo 四层占比条
            val memTotal = (proc.javaPssKb + proc.nativePssKb + proc.graphicsPssKb + proc.codePssKb)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("内存构成剖析 (meminfo)", fontSize = 12.sp, color = c.textMuted)
                    if (memTotal > 0) {
                        Text(formatKbToMb(memTotal), style = monoStyle(size = 11, color = c.textMuted))
                    }
                }
                if (memTotal > 0) {
                    val f = memTotal.toFloat()
                    SegmentedBar(
                        segments = listOf(
                            (proc.javaPssKb / f) to c.green,
                            (proc.nativePssKb / f) to c.accent,
                            (proc.graphicsPssKb / f) to c.purple,
                            (proc.codePssKb / f) to c.amber
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDot("Java ${formatKbToMb(proc.javaPssKb)}", c.green)
                        LegendDot("Native ${formatKbToMb(proc.nativePssKb)}", c.accent)
                        LegendDot("Gfx ${formatKbToMb(proc.graphicsPssKb)}", c.purple)
                        LegendDot("Code ${formatKbToMb(proc.codePssKb)}", c.amber)
                    }
                } else {
                    Text(
                        text = if (permMode == PermissionMode.L1_STANDARD)
                            "L1 标准模式仅可剖析 NexoPulse 自身内存；激活 Shizuku 后支持全应用 dumpsys meminfo。"
                        else
                            "暂未解析到该进程的详细分层内存信息（可能为内核/系统精简进程）。",
                        fontSize = 12.sp,
                        color = c.textMuted
                    )
                }
            }

            // 操作按钮区
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetActionButton(
                    text = if (proc.packageName.contains('.') && !proc.isSelf) "系统详情" else "自身进程",
                    fg = c.textPrimary,
                    bg = c.elevatedBg,
                    borderColor = c.borderStrong,
                    modifier = Modifier.weight(1f)
                ) {
                    if (proc.packageName.contains('.')) {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", proc.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    }
                }
                if (!proc.isSelf && permMode == PermissionMode.L2_SHIZUKU) {
                    SheetActionButton(
                        text = if (proc.isFrozen) "解冻应用" else "冻结后台",
                        fg = c.accent,
                        bg = c.accentSoft,
                        borderColor = c.accent.copy(alpha = 0.4f),
                        modifier = Modifier.weight(1f)
                    ) { onToggleFreeze(proc) }
                }
                SheetActionButton(
                    text = "强制停止",
                    fg = c.red,
                    bg = c.redSoft,
                    borderColor = c.red.copy(alpha = 0.4f),
                    modifier = Modifier.weight(1f)
                ) { onForceStop(proc) }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun MiniStatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val c = NexoTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.elevatedBg)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 10.sp, color = c.textMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = monoStyle(size = 13, weight = FontWeight.SemiBold, color = color))
    }
}

@Composable
private fun LegendDot(text: String, color: Color) {
    val c = NexoTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text, style = monoStyle(size = 10, color = c.textMuted))
    }
}

@Composable
private fun SheetActionButton(
    text: String,
    fg: Color,
    bg: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = fg)
    }
}
