package com.nexopulse.android.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.ui.components.NexoLogoMark
import com.nexopulse.android.ui.components.ProcessDetailSheet
import com.nexopulse.android.ui.components.monoStyle
import com.nexopulse.android.ui.screens.DeviceScreen
import com.nexopulse.android.ui.screens.GovernanceScreen
import com.nexopulse.android.ui.screens.NetworkScreen
import com.nexopulse.android.ui.screens.OverviewScreen
import com.nexopulse.android.ui.screens.ProcessesScreen
import com.nexopulse.android.ui.theme.NexoTheme
import com.nexopulse.android.viewmodel.MainTab
import com.nexopulse.android.viewmodel.MainViewModel
import com.nexopulse.android.viewmodel.MainUiState

/**
 * 方案 A 主框架：顶栏微胶囊（权限等级 / 采样暂停 / 明暗主题 / HUD）+ 5 项底部导航 + 进程详情抽屉
 */
@Composable
fun NexoPulseRoot(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val c = NexoTheme.colors
    val context = LocalContext.current

    val onToggleHud: () -> Unit = {
        if (!uiState.isHudRunning && !Settings.canDrawOverlays(context)) {
            viewModel.showToast("请先授予悬浮窗权限以开启微窗 HUD")
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        } else {
            val next = !uiState.isHudRunning
            viewModel.setHudRunning(next)
            viewModel.showToast(if (next) "已开启右上角悬浮微窗 HUD" else "已关闭悬浮微窗 HUD")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.appBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 沉浸式顶部标题栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.titlebarBg)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoLogoMark()
                    Text(
                        text = if (uiState.activeTab == MainTab.OVERVIEW) "NexoPulse" else uiState.activeTab.label,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 权限等级微胶囊
                    val isL2 = uiState.snapshot.permissionMode == PermissionMode.L2_SHIZUKU
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isL2) c.accentSoft else c.amberSoft)
                            .clickable { viewModel.requestShizuku() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = uiState.snapshot.permissionMode.label,
                            style = monoStyle(
                                size = 11,
                                weight = FontWeight.Medium,
                                color = if (isL2) c.accent else c.amber
                            )
                        )
                    }

                    // 采样暂停/继续
                    TopIconButton(
                        icon = if (uiState.isSampling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        tint = if (uiState.isSampling) c.textMuted else c.green,
                        onClick = { viewModel.toggleSampling() }
                    )

                    // HUD 开关
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (uiState.isHudRunning) c.accentSoft else c.surfaceBg)
                            .border(1.dp, if (uiState.isHudRunning) c.accent else c.border, RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleHud)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "HUD",
                            style = monoStyle(
                                size = 10,
                                weight = FontWeight.SemiBold,
                                color = if (uiState.isHudRunning) c.accent else c.textMuted
                            )
                        )
                    }

                    // 暗黑 / 白色主题一键切换
                    TopIconButton(
                        icon = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        tint = c.textPrimary,
                        onClick = { viewModel.toggleTheme() }
                    )
                }
            }
            HorizontalDivider(color = c.border)

            // 主内容区域
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (uiState.activeTab) {
                    MainTab.OVERVIEW -> OverviewScreen(
                        snapshot = uiState.snapshot,
                        onRequestShizuku = { viewModel.requestShizuku() },
                        onNavigateTab = { viewModel.selectTab(it) }
                    )
                    MainTab.PROCESSES -> ProcessesScreen(
                        uiState = uiState,
                        onQueryChange = viewModel::setProcQuery,
                        onCategoryChange = viewModel::setProcCategory,
                        onSortClick = viewModel::toggleProcSort,
                        onProcessClick = viewModel::openProcessDetail,
                        onRequestShizuku = { viewModel.requestShizuku() }
                    )
                    MainTab.GOVERNANCE -> GovernanceScreen(
                        uiState = uiState,
                        onSubTabChange = viewModel::selectGovSubTab,
                        onQueryChange = viewModel::setGovQuery,
                        onToggleShowSystem = viewModel::toggleShowSystemServices,
                        onForceStop = viewModel::forceStopByPackage,
                        onFreeze = viewModel::freezeByPackage,
                        onUnfreeze = viewModel::unfreezeOrEnableApp,
                        onToggleBgRestrict = viewModel::toggleBgRestrict,
                        onRefresh = viewModel::refreshGovernanceNow,
                        onRequestShizuku = { viewModel.requestShizuku() }
                    )
                    MainTab.NETWORK -> NetworkScreen(
                        snapshot = uiState.snapshot,
                        portsExpanded = uiState.networkPortsExpanded,
                        onTogglePortsExpanded = viewModel::toggleNetworkPortsExpanded
                    )
                    MainTab.DEVICE -> DeviceScreen(
                        uiState = uiState,
                        onRequestShizuku = { viewModel.requestShizuku() },
                        onSelectTheme = { viewModel.selectTheme(it) },
                        onToggleHud = onToggleHud
                    )
                }
            }

            // 底部 5 项哑光导航栏
            HorizontalDivider(color = c.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.titlebarBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(MainTab.OVERVIEW, Icons.Rounded.Dashboard, uiState.activeTab == MainTab.OVERVIEW) {
                    viewModel.selectTab(MainTab.OVERVIEW)
                }
                BottomNavItem(MainTab.PROCESSES, Icons.Rounded.Memory, uiState.activeTab == MainTab.PROCESSES) {
                    viewModel.selectTab(MainTab.PROCESSES)
                }
                BottomNavItem(MainTab.GOVERNANCE, Icons.Rounded.Shield, uiState.activeTab == MainTab.GOVERNANCE) {
                    viewModel.selectTab(MainTab.GOVERNANCE)
                }
                BottomNavItem(MainTab.NETWORK, Icons.Rounded.SwapVert, uiState.activeTab == MainTab.NETWORK) {
                    viewModel.selectTab(MainTab.NETWORK)
                }
                BottomNavItem(MainTab.DEVICE, Icons.Rounded.DeveloperBoard, uiState.activeTab == MainTab.DEVICE) {
                    viewModel.selectTab(MainTab.DEVICE)
                }
            }
        }

        // 顶部轻提示 Toast
        AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 76.dp, start = 20.dp, end = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.elevatedBg)
                    .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = uiState.toastMessage.orEmpty(),
                    fontSize = 12.sp,
                    color = c.textPrimary
                )
            }
        }

        // 进程详情底部抽屉
        uiState.selectedProc?.let { proc ->
            ProcessDetailSheet(
                proc = proc,
                permMode = uiState.snapshot.permissionMode,
                onDismiss = { viewModel.closeProcessDetail() },
                onToggleFreeze = { viewModel.toggleFreezeProcess(it) },
                onForceStop = { viewModel.forceStopProcess(it) }
            )
        }
    }
}

@Composable
private fun TopIconButton(
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = NexoTheme.colors
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.surfaceBg)
            .border(1.dp, c.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun BottomNavItem(
    tab: MainTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = NexoTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (selected) c.accentSoft else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = if (selected) c.accent else c.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) c.textPrimary else c.textMuted
        )
    }
}
