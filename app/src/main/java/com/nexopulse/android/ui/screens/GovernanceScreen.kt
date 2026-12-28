package com.nexopulse.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.ui.components.NexoBadge
import com.nexopulse.android.ui.components.monoStyle
import com.nexopulse.android.ui.theme.NexoTheme
import com.nexopulse.android.viewmodel.GovernanceSubTab
import com.nexopulse.android.viewmodel.MainUiState

/**
 * 治理页（替代原低价值端口 Tab）：常驻后台服务 / WakeLock 唤醒锁 / 已冻结清单 + 一键管控
 */
@Composable
fun GovernanceScreen(
    uiState: MainUiState,
    onSubTabChange: (GovernanceSubTab) -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleShowSystem: () -> Unit,
    onForceStop: (pkg: String, label: String) -> Unit,
    onFreeze: (pkg: String, label: String) -> Unit,
    onUnfreeze: (pkg: String, label: String, isDisabled: Boolean) -> Unit,
    onToggleBgRestrict: (pkg: String, label: String, restricted: Boolean) -> Unit,
    onRefresh: () -> Unit,
    onRequestShizuku: () -> Unit
) {
    val c = NexoTheme.colors
    val gov = uiState.snapshot.governance
    val q = uiState.govQuery.trim()
    val isShizuku = uiState.snapshot.permissionMode == PermissionMode.L2_SHIZUKU

    val services = gov.services
        .filter { uiState.showSystemServices || !it.isSystem }
        .filter {
            q.isEmpty() ||
                it.appName.contains(q, true) ||
                it.packageName.contains(q, true) ||
                it.sampleService.contains(q, true)
        }
    val wakeLocks = gov.wakeLocks.filter {
        q.isEmpty() ||
            it.appName.contains(q, true) ||
            it.packageName.contains(q, true) ||
            it.tag.contains(q, true)
    }
    val frozenApps = gov.frozenApps.filter {
        q.isEmpty() ||
            it.appName.contains(q, true) ||
            it.packageName.contains(q, true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部摘要与子导航
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.appBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 三格汇总微卡
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GovStatChip("常驻服务", "${gov.services.count { !it.isSystem }}", c.accent, uiState.govSubTab == GovernanceSubTab.SERVICES, Modifier.weight(1f)) {
                    onSubTabChange(GovernanceSubTab.SERVICES)
                }
                GovStatChip("唤醒锁", "${gov.wakeLocks.size}", c.amber, uiState.govSubTab == GovernanceSubTab.WAKELOCKS, Modifier.weight(1f)) {
                    onSubTabChange(GovernanceSubTab.WAKELOCKS)
                }
                GovStatChip("已冻结", "${gov.frozenApps.size}", c.purple, uiState.govSubTab == GovernanceSubTab.FROZEN, Modifier.weight(1f)) {
                    onSubTabChange(GovernanceSubTab.FROZEN)
                }
            }

            // 搜索栏 + 系统服务开关/刷新
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceBg)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (uiState.govQuery.isEmpty()) {
                        Text("搜索应用名 / 包名 / Tag...", fontSize = 12.sp, color = c.textMuted)
                    }
                    BasicTextField(
                        value = uiState.govQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 12.sp, color = c.textPrimary),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (uiState.govSubTab == GovernanceSubTab.SERVICES) {
                    SmallTogglePill(
                        text = if (uiState.showSystemServices) "含系统" else "仅应用",
                        active = uiState.showSystemServices,
                        onClick = onToggleShowSystem
                    )
                }
                SmallTogglePill(text = "刷新", active = false, onClick = onRefresh)
            }
        }
        HorizontalDivider(color = c.border)

        // 主列表区域
        if (!isShizuku && uiState.govSubTab != GovernanceSubTab.FROZEN) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.amberSoft)
                    .border(1.dp, c.amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onRequestShizuku)
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "需要 Shizuku 解锁后台服务与唤醒锁",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.amber
                    )
                    Text(
                        text = "激活 Shizuku 后即可查看正在运行的服务、息屏持锁 WakeLock，并一键执行限后台 / 冻结 / 强停。注：「已冻结」清单免授权即可查看。",
                        fontSize = 12.sp,
                        color = c.textPrimary,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                when (uiState.govSubTab) {
                    GovernanceSubTab.SERVICES -> {
                        if (services.isEmpty()) {
                            item { EmptyHint("当前没有匹配的后台常驻服务") }
                        }
                        items(services, key = { "svc_${it.packageName}" }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(66.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.appName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        NexoBadge(
                                            text = "${item.serviceCount} 服务",
                                            fg = c.accent,
                                            bg = c.accentSoft
                                        )
                                        if (item.foregroundCount > 0) {
                                            NexoBadge("FG", c.green, c.greenSoft)
                                        }
                                        if (item.isBgRestricted) {
                                            NexoBadge("已限", c.amber, c.amberSoft)
                                        }
                                    }
                                    Text(
                                        text = "${item.sampleService} · ${item.packageName}",
                                        style = monoStyle(size = 10, color = c.textMuted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    RowActionBtn(
                                        label = if (item.isBgRestricted) "解限" else "限后台",
                                        fg = if (item.isBgRestricted) c.green else c.amber,
                                        bg = if (item.isBgRestricted) c.greenSoft else c.amberSoft
                                    ) { onToggleBgRestrict(item.packageName, item.appName, item.isBgRestricted) }
                                    RowActionBtn(
                                        label = "冻结",
                                        fg = c.purple,
                                        bg = c.purpleSoft
                                    ) { onFreeze(item.packageName, item.appName) }
                                    RowActionBtn(
                                        label = "强停",
                                        fg = c.red,
                                        bg = c.redSoft
                                    ) { onForceStop(item.packageName, item.appName) }
                                }
                            }
                            HorizontalDivider(color = c.border)
                        }
                    }

                    GovernanceSubTab.WAKELOCKS -> {
                        if (wakeLocks.isEmpty()) {
                            item { EmptyHint("当前没有活跃的 WakeLock（设备休眠状态良好）") }
                        }
                        items(wakeLocks, key = { "wl_${it.uid}_${it.pid}_${it.tag}_${it.durationText}" }) { wl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(66.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = wl.appName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        NexoBadge(
                                            text = if (wl.isPartial) "息屏锁" else "亮屏锁",
                                            fg = if (wl.isPartial) c.amber else c.accent,
                                            bg = if (wl.isPartial) c.amberSoft else c.accentSoft
                                        )
                                    }
                                    Text(
                                        text = "${wl.tag} · ${wl.durationText}",
                                        style = monoStyle(size = 10, color = c.textMuted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (wl.packageName.contains('.')) {
                                    RowActionBtn("强停", c.red, c.redSoft) {
                                        onForceStop(wl.packageName, wl.appName)
                                    }
                                } else {
                                    Text("UID ${wl.uid}", style = monoStyle(size = 10, color = c.textMuted))
                                }
                            }
                            HorizontalDivider(color = c.border)
                        }
                    }

                    GovernanceSubTab.FROZEN -> {
                        if (frozenApps.isEmpty()) {
                            item { EmptyHint("当前没有已冻结或已停用的应用") }
                        }
                        items(frozenApps, key = { "frz_${it.packageName}" }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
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
                                            text = app.appName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        NexoBadge(
                                            text = if (app.isDisabled) "已停用" else "已冻结",
                                            fg = if (app.isDisabled) c.red else c.purple,
                                            bg = if (app.isDisabled) c.redSoft else c.purpleSoft
                                        )
                                    }
                                    Text(
                                        text = app.packageName,
                                        style = monoStyle(size = 10, color = c.textMuted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                RowActionBtn(
                                    label = if (app.isDisabled) "启用" else "解冻",
                                    fg = c.green,
                                    bg = c.greenSoft
                                ) { onUnfreeze(app.packageName, app.appName, app.isDisabled) }
                            }
                            HorizontalDivider(color = c.border)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GovStatChip(
    label: String,
    value: String,
    accent: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = NexoTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else c.surfaceBg)
            .border(1.dp, if (selected) accent.copy(alpha = 0.5f) else c.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = monoStyle(size = 16, weight = FontWeight.SemiBold, color = if (selected) accent else c.textPrimary))
        Text(label, fontSize = 11.sp, color = if (selected) accent else c.textMuted)
    }
}

@Composable
private fun SmallTogglePill(text: String, active: Boolean, onClick: () -> Unit) {
    val c = NexoTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) c.accentSoft else c.surfaceBg)
            .border(1.dp, if (active) c.accent.copy(alpha = 0.5f) else c.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (active) c.accent else c.textMuted)
    }
}

@Composable
private fun RowActionBtn(label: String, fg: Color, bg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = fg)
    }
}

@Composable
private fun EmptyHint(text: String) {
    val c = NexoTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = c.textMuted)
    }
}
