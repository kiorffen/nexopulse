package com.nexopulse.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.data.model.TelemetrySnapshot
import com.nexopulse.android.ui.components.CoreBarGrid
import com.nexopulse.android.ui.components.NexoCard
import com.nexopulse.android.ui.components.SegmentedBar
import com.nexopulse.android.ui.components.SparklineChart
import com.nexopulse.android.ui.components.formatBytes
import com.nexopulse.android.ui.components.formatRate
import com.nexopulse.android.ui.components.monoStyle
import com.nexopulse.android.ui.theme.NexoTheme
import com.nexopulse.android.viewmodel.MainTab
import java.util.Locale

@Composable
fun OverviewScreen(
    snapshot: TelemetrySnapshot,
    onRequestShizuku: () -> Unit,
    onNavigateTab: (MainTab) -> Unit
) {
    val c = NexoTheme.colors
    val cpu = snapshot.cpu
    val mem = snapshot.memory
    val net = snapshot.network
    val bat = snapshot.battery

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // L1 标准模式轻量提示条（可一键引导检测/授权 Shizuku）
        if (snapshot.permissionMode == PermissionMode.L1_STANDARD) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.amberSoft)
                        .border(1.dp, c.amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onRequestShizuku)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "L1 标准模式运行中",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.amber
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "点击激活 Shizuku 解锁全机进程与监听端口",
                            fontSize = 11.sp,
                            color = c.textPrimary
                        )
                    }
                    Text(
                        text = "激活 →",
                        style = monoStyle(size = 11, weight = FontWeight.SemiBold, color = c.amber)
                    )
                }
            }
        }

        // CPU 总占用 + 曲线 + 核心条
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "CPU · ${cpu.coreCount} 核 (${cpu.usageSource})",
                                fontSize = 12.sp,
                                color = c.textMuted
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = String.format(Locale.US, "%.0f", cpu.totalUsagePercent),
                                    style = monoStyle(size = 30, weight = FontWeight.SemiBold, color = c.textPrimary)
                                )
                                Text(
                                    text = "%",
                                    style = monoStyle(size = 15, weight = FontWeight.Medium, color = c.accent),
                                    modifier = Modifier.padding(start = 2.dp, bottom = 5.dp)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (cpu.maxFreqMhz > 0) "峰值 ${cpu.maxFreqMhz} MHz" else cpu.arch,
                                style = monoStyle(size = 11, color = c.textMuted)
                            )
                            Text(
                                text = "热等级 · ${bat.thermalLevel}",
                                style = monoStyle(
                                    size = 11,
                                    color = if (bat.thermalLevel == "NONE" || bat.thermalLevel == "NORMAL") c.green else c.amber
                                )
                            )
                        }
                    }
                    SparklineChart(
                        data = cpu.history,
                        color = c.accent,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        fixedMax = 100f
                    )
                    CoreBarGrid(cores = cpu.cores)
                }
            }
        }

        // 内存分层卡
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val usedPct = (mem.usedRatio * 100f).toInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("内存 RAM", fontSize = 12.sp, color = c.textMuted)
                        Text(
                            text = "${formatBytes(mem.usedBytes)} / ${formatBytes(mem.totalBytes)} ($usedPct%)",
                            style = monoStyle(size = 12, weight = FontWeight.SemiBold, color = c.green)
                        )
                    }
                    val totalF = mem.totalBytes.coerceAtLeast(1L).toFloat()
                    val usedFrac = (mem.usedBytes / totalF).coerceIn(0f, 1f)
                    val zramFrac = (mem.zramUsedBytes / totalF).coerceIn(0f, (1f - usedFrac).coerceAtLeast(0f))
                    SegmentedBar(
                        segments = listOf(
                            usedFrac to c.green,
                            zramFrac to c.purple
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DotLegend("已用 ${formatBytes(mem.usedBytes)}", c.green)
                        DotLegend("可用 ${formatBytes(mem.availableBytes)}", c.barTrack)
                        DotLegend("ZRAM ${formatBytes(mem.zramUsedBytes)}", c.purple)
                    }
                }
            }
        }

        // 网络 & 电池双卡
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexoCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(MainTab.NETWORK) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("实时网络", fontSize = 12.sp, color = c.textMuted)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "↓ ${formatRate(net.downBytesPerSec)}",
                            style = monoStyle(size = 14, weight = FontWeight.SemiBold, color = c.accent)
                        )
                        Text(
                            text = "↑ ${formatRate(net.upBytesPerSec)}",
                            style = monoStyle(size = 12, color = c.purple)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${net.transportType}${if (net.isVpnActive) " · VPN" else ""}",
                            fontSize = 11.sp,
                            color = c.textMuted
                        )
                    }
                }

                NexoCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateTab(MainTab.DEVICE) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("电池与温度", fontSize = 12.sp, color = c.textMuted)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f℃ · %.1fW", bat.temperatureC, bat.powerWatts),
                            style = monoStyle(size = 14, weight = FontWeight.SemiBold, color = c.amber)
                        )
                        Text(
                            text = "${bat.percent}% ${bat.statusText}",
                            style = monoStyle(size = 12, color = c.green)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${bat.voltageMv}mV · ${bat.healthText}",
                            fontSize = 11.sp,
                            color = c.textMuted
                        )
                    }
                }
            }
        }

        // 存储空间卡片
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("存储空间", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                    snapshot.storages.forEach { vol ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(vol.label, fontSize = 12.sp, color = c.textPrimary)
                                Text(
                                    text = "${formatBytes(vol.usedBytes)} / ${formatBytes(vol.totalBytes)}",
                                    style = monoStyle(size = 11, color = c.textMuted)
                                )
                            }
                            SegmentedBar(
                                segments = listOf(vol.usedRatio to if (vol.isExternal) c.purple else c.accent),
                                height = 7.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DotLegend(label: String, color: Color) {
    val c = NexoTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, style = monoStyle(size = 10, color = c.textMuted))
    }
}
