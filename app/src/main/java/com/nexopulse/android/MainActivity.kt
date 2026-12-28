package com.nexopulse.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexopulse.android.ui.NexoPulseRoot
import com.nexopulse.android.ui.theme.NexoPulseTheme
import com.nexopulse.android.viewmodel.MainViewModel
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            viewModel.showToast("Shizuku 已授权，正在切换到 L2 增强模式")
            viewModel.refreshNow()
        } else {
            viewModel.showToast("Shizuku 授权已拒绝，保持 L1 标准模式")
            viewModel.refreshNow()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        viewModel.refreshNow()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        viewModel.showToast("Shizuku 服务已断开，回落至 L1 标准模式")
        viewModel.refreshNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            ShizukuProvider.requestBinderForNonProviderProcess(this)
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        }

        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            // 动态同步状态栏/导航栏图标明暗色
            LaunchedEffect(uiState.isDarkTheme) {
                val style = if (uiState.isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            NexoPulseTheme(darkTheme = uiState.isDarkTheme) {
                NexoPulseRoot(uiState = uiState, viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 每次从 Shizuku 或系统设置切回时立即重新探测 Binder 与授权状态
        viewModel.refreshNow()
    }

    override fun onDestroy() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        }
        super.onDestroy()
    }
}
