package com.nexopulse.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.TelemetrySnapshot
import com.nexopulse.android.ui.components.KvRow
import com.nexopulse.android.ui.components.NexoBadge
import com.nexopulse.android.ui.components.NexoCard
import com.nexopulse.android.ui.components.SparklineChart
import com.nexopulse.android.ui.components.formatBytes
import com.nexopulse.android.ui.components.formatRate
import com.nexopulse.android.ui.components.monoStyle
import com.nexopulse.android.ui.theme.NexoTheme

@Composable
fun NetworkScreen(
    snapshot: TelemetrySnapshot,
    portsExpanded: Boolean,
    onTogglePortsExpanded: () -> Unit
) {
    val c = NexoTheme.colors
    val net = snapshot.network

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("下行速率波形", fontSize = 12.sp, color = c.textMuted)
                        Text(
                            text = "↓ ${formatRate(net.downBytesPerSec)}",
                            style = monoStyle(size = 13, weight = FontWeight.SemiBold, color = c.accent)
                        )
                    }
                    SparklineChart(
                        data = net.downHistoryKb,
                        color = c.accent,
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("上行速率波形", fontSize = 12.sp, color = c.textMuted)
                        Text(
                            text = "↑ ${formatRate(net.upBytesPerSec)}",
                            style = monoStyle(size = 13, weight = FontWeight.SemiBold, color = c.purple)
                        )
                    }
                    SparklineChart(
                        data = net.upHistoryKb,
                        color = c.purple,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    )
                }
            }
        }

        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "当前连接 · ${net.transportType}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.textPrimary
                    )
                    KvRow("内网 IP", net.localIp)
                    KvRow("DNS 服务器", net.dnsServers)
                    KvRow(
                        "VPN 隧道",
                        if (net.isVpnActive) "活跃" else "未开启",
                        if (net.isVpnActive) c.purple else c.textMuted
                    )
                    net.linkSpeedMbps?.let { KvRow("协商速率", "$it Mbps", c.green) }
                    net.frequencyMhz?.let {
                        val band = if (it >= 5900) "6 GHz" else if (it >= 4900) "5 GHz" else "2.4 GHz"
                        KvRow("频段", "$band ($it MHz)")
                    }
                    net.rssiDbm?.let { KvRow("信号强度 (RSSI)", "$it dBm") }
                }
            }
        }

        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("开机累计流量", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                    KvRow("累计接收 (RX)", formatBytes(net.totalRxBytes), c.accent)
                    KvRow("累计发送 (TX)", formatBytes(net.totalTxBytes), c.purple)
                }
            }
        }

        // 收纳的精简端口列表（按需展开，优先 /proc/net 映射真实应用名）
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onTogglePortsExpanded),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "监听与活跃端口（${snapshot.ports.size}）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (portsExpanded) "收起 ▲" else "展开 ▼",
                            style = monoStyle(size = 11, color = c.accent)
                        )
                    }

                    if (portsExpanded) {
                        if (snapshot.ports.isEmpty()) {
                            Text(
                                text = "暂未扫到端口（需 L2 Shizuku 权限）",
                                fontSize = 12.sp,
                                color = c.textMuted,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        } else {
                            snapshot.ports.take(40).forEach { pt ->
                                HorizontalDivider(color = c.border)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = ":${pt.port}",
                                            style = monoStyle(size = 12, weight = FontWeight.SemiBold, color = c.purple)
                                        )
                                        NexoBadge(
                                            text = pt.protocol,
                                            fg = if (pt.protocol == "TCP") c.accent else c.amber,
                                            bg = if (pt.protocol == "TCP") c.accentSoft else c.amberSoft
                                        )
                                        Text(
                                            text = pt.appName,
                                            fontSize = 12.sp,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = pt.state,
                                        style = monoStyle(size = 10, color = if (pt.state == "LISTEN") c.green else c.textMuted)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
