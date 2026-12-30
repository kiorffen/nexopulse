package com.nexopulse.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.ShizukuStatus
import com.nexopulse.android.ui.components.KvRow
import com.nexopulse.android.ui.components.NexoBadge
import com.nexopulse.android.ui.components.NexoCard
import com.nexopulse.android.ui.theme.ALL_NEXO_THEMES
import com.nexopulse.android.ui.theme.NexoTheme
import com.nexopulse.android.ui.theme.NexoThemeId
import com.nexopulse.android.viewmodel.MainUiState
import java.util.Locale

@Composable
fun DeviceScreen(
    uiState: MainUiState,
    onRequestShizuku: () -> Unit,
    onSelectTheme: (NexoThemeId) -> Unit,
    onToggleHud: () -> Unit
) {
    val c = NexoTheme.colors
    val context = LocalContext.current
    val snap = uiState.snapshot
    val bat = snap.battery
    val dev = snap.device

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 电池与热管理
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("电池与热管理", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                    KvRow("当前电量", "${bat.percent}% (${bat.statusText})", c.green)
                    KvRow("电池温度", String.format(Locale.US, "%.1f ℃", bat.temperatureC), c.amber)
                    KvRow("瞬时功率", String.format(Locale.US, "%.2f W (%d mA)", bat.powerWatts, bat.currentMa))
                    KvRow("电压 / 化学体系", "${bat.voltageMv} mV · ${bat.technology}")
                    KvRow("健康状态", bat.healthText)
                    KvRow(
                        "热节流等级",
                        bat.thermalLevel,
                        if (bat.thermalLevel == "NONE" || bat.thermalLevel == "NORMAL") c.green else c.amber
                    )
                }
            }
        }

        // 硬件与系统信息
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("硬件与系统", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                    KvRow("设备型号", "${dev.manufacturer} ${dev.model}")
                    KvRow("Android 版本", "Android ${dev.androidVersion} (API ${dev.sdkInt})")
                    KvRow("指令集架构", dev.abi)
                    KvRow("屏幕分辨率", dev.resolution)
                    KvRow("实时刷新率", "${dev.refreshRateHz} Hz", c.accent)
                    KvRow("内核版本", dev.kernelVersion)
                    KvRow("连续运行时间", dev.uptimeText)
                }
            }
        }

        // 权限增强诊断与引导
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("权限与增强模式", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                        val granted = snap.shizukuStatus == ShizukuStatus.GRANTED
                        NexoBadge(
                            text = snap.permissionMode.label,
                            fg = if (granted) c.green else c.amber,
                            bg = if (granted) c.greenSoft else c.amberSoft
                        )
                    }

                    val diag = snap.shizukuDiag
                    KvRow("Shizuku 状态", snap.shizukuStatus.label, if (snap.shizukuStatus == ShizukuStatus.GRANTED) c.green else c.amber)
                    KvRow("Binder 在线", if (diag.binderAlive) "是 (v${diag.shizukuVersion}, UID ${diag.shizukuUid})" else "否", if (diag.binderAlive) c.green else c.red)
                    KvRow("端口采集源", "${diag.portSource} (${diag.portCountRaw} 条)", if (diag.portCountRaw > 0) c.green else c.textMuted)
                    if (diag.lastError.isNotBlank()) {
                        Text(
                            text = "最近错误：${diag.lastError}",
                            fontSize = 11.sp,
                            color = c.red,
                            lineHeight = 16.sp
                        )
                    }
                    KvRow("使用情况访问", if (snap.hasUsagePermission) "已授权" else "未授权", if (snap.hasUsagePermission) c.green else c.textMuted)
                    KvRow("L3 Root 模式", "规划预留（v0.2）", c.textMuted)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeviceBtn("检测 / 授权 Shizuku", c.accent, c.accentSoft, Modifier.weight(1f), onRequestShizuku)
                        DeviceBtn("使用情况权限", c.textPrimary, c.elevatedBg, Modifier.weight(1f)) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        }
                    }
                }
            }
        }

        // 外观（4 套 Nexo 家族哑光色板）与悬浮微窗
        item {
            NexoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("主题与微窗设置", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                        Text(uiState.themeId.displayName, fontSize = 11.sp, color = c.accent, fontWeight = FontWeight.Medium)
                    }

                    // 2x2 哑光主题色卡
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ALL_NEXO_THEMES.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { preset ->
                                    val selected = uiState.themeId == preset.id
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) c.accentSoft else c.elevatedBg)
                                            .border(
                                                1.dp,
                                                if (selected) c.accent else c.border,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable { onSelectTheme(preset.id) }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(preset.logoTile)
                                                .border(1.dp, preset.logoBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(preset.accent)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = preset.id.displayName,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) c.accent else c.textPrimary
                                            )
                                            Text(
                                                text = preset.id.note,
                                                fontSize = 10.sp,
                                                color = c.textMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    DeviceBtn(
                        label = if (uiState.isHudRunning) "关闭右上角悬浮微窗 HUD" else "开启右上角悬浮微窗 HUD",
                        fg = if (uiState.isHudRunning) c.red else c.accent,
                        bg = if (uiState.isHudRunning) c.redSoft else c.accentSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!uiState.isHudRunning && !Settings.canDrawOverlays(context)) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        } else {
                            onToggleHud()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceBtn(
    label: String,
    fg: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = NexoTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}
