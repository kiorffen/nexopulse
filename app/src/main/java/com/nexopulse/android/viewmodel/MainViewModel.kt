package com.nexopulse.android.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexopulse.android.NexoPulseApp
import com.nexopulse.android.data.model.ProcessCategory
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.data.model.ShizukuStatus
import com.nexopulse.android.data.model.TelemetrySnapshot
import com.nexopulse.android.overlay.MiniHudService
import com.nexopulse.android.ui.theme.NexoThemeId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    OVERVIEW("总览"),
    PROCESSES("进程"),
    GOVERNANCE("治理"),
    NETWORK("网络"),
    DEVICE("设备")
}

enum class GovernanceSubTab(val label: String) {
    SERVICES("服务"),
    WAKELOCKS("唤醒锁"),
    FROZEN("已冻结")
}

enum class ProcessSortKey { CPU, MEMORY, NAME }
enum class PortProtoFilter(val label: String) { ALL("全部"), TCP("TCP"), UDP("UDP") }
enum class PortStateFilter(val label: String) { ALL("全部"), LISTEN("LISTEN"), ESTAB("ESTAB") }

data class MainUiState(
    val activeTab: MainTab = MainTab.OVERVIEW,
    val themeId: NexoThemeId = NexoThemeId.SLATE_TEAL,
    val lastDarkThemeId: NexoThemeId = NexoThemeId.SLATE_TEAL,
    val isSampling: Boolean = true,
    val isHudRunning: Boolean = false,
    val snapshot: TelemetrySnapshot = TelemetrySnapshot(),
    // 进程页筛选与排序
    val procQuery: String = "",
    val procCategory: ProcessCategory? = null,
    val procSortKey: ProcessSortKey = ProcessSortKey.MEMORY,
    val procSortAsc: Boolean = false,
    val selectedProc: ProcessInfoItem? = null,
    // 治理页状态
    val govSubTab: GovernanceSubTab = GovernanceSubTab.SERVICES,
    val govQuery: String = "",
    val showSystemServices: Boolean = false,
    // 网络页可折叠监听端口
    val networkPortsExpanded: Boolean = false,
    // 轻提示
    val toastMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("nexopulse_prefs", Context.MODE_PRIVATE)
    private val repo = (application as NexoPulseApp).telemetryRepository

    private val _uiState = MutableStateFlow(run {
        val savedKey = prefs.getString("theme_id", null)
        val initial = if (savedKey != null) {
            NexoThemeId.fromKey(savedKey)
        } else if (prefs.getBoolean("dark_theme", true)) {
            NexoThemeId.SLATE_TEAL
        } else {
            NexoThemeId.MONO_PAPER
        }
        val lastDark = NexoThemeId.fromKey(prefs.getString("last_dark_theme_id", NexoThemeId.SLATE_TEAL.storageKey))
            .let { if (it.isDark) it else NexoThemeId.SLATE_TEAL }
        MainUiState(themeId = initial, lastDarkThemeId = lastDark)
    })
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        startSamplingLoop()
    }

    private fun startSamplingLoop() {
        viewModelScope.launch {
            while (isActive) {
                if (_uiState.value.isSampling) {
                    val snap = repo.sampleOnce()
                    _uiState.update { it.copy(snapshot = snap) }
                }
                delay(1500L)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectTheme(themeId: NexoThemeId) {
        val nextDark = if (themeId.isDark) themeId else _uiState.value.lastDarkThemeId
        prefs.edit()
            .putString("theme_id", themeId.storageKey)
            .putString("last_dark_theme_id", nextDark.storageKey)
            .putBoolean("dark_theme", themeId.isDark)
            .apply()
        _uiState.update { it.copy(themeId = themeId, lastDarkThemeId = nextDark) }
    }

    fun toggleTheme() {
        val cur = _uiState.value
        val next = if (cur.themeId.isDark) NexoThemeId.MONO_PAPER else cur.lastDarkThemeId
        selectTheme(next)
    }

    fun toggleSampling() {
        _uiState.update { it.copy(isSampling = !it.isSampling) }
    }

    fun setProcQuery(q: String) {
        _uiState.update { it.copy(procQuery = q) }
    }

    fun setProcCategory(cat: ProcessCategory?) {
        _uiState.update { it.copy(procCategory = cat) }
    }

    fun toggleProcSort(key: ProcessSortKey) {
        _uiState.update { st ->
            if (st.procSortKey == key) {
                st.copy(procSortAsc = !st.procSortAsc)
            } else {
                st.copy(procSortKey = key, procSortAsc = (key == ProcessSortKey.NAME))
            }
        }
    }

    fun selectGovSubTab(sub: GovernanceSubTab) {
        _uiState.update { it.copy(govSubTab = sub) }
    }

    fun setGovQuery(q: String) {
        _uiState.update { it.copy(govQuery = q) }
    }

    fun toggleShowSystemServices() {
        _uiState.update { it.copy(showSystemServices = !it.showSystemServices) }
    }

    fun toggleNetworkPortsExpanded() {
        _uiState.update { it.copy(networkPortsExpanded = !it.networkPortsExpanded) }
    }

    fun forceStopByPackage(pkg: String, label: String) {
        if (pkg.isBlank() || !pkg.contains('.')) {
            showToast("系统内核/非包名条目不支持强制停止")
            return
        }
        viewModelScope.launch {
            val ok = repo.forceStop(pkg)
            if (ok) {
                showToast("已强制停止 $label")
                val gov = repo.refreshGovernance()
                _uiState.update { st -> st.copy(snapshot = st.snapshot.copy(governance = gov)) }
            } else {
                showToast("需要 L2 Shizuku 授权后才能强制停止应用")
            }
        }
    }

    fun freezeByPackage(pkg: String, label: String) {
        if (pkg.isBlank() || !pkg.contains('.')) {
            showToast("仅支持冻结普通应用包")
            return
        }
        viewModelScope.launch {
            val ok = repo.setSuspended(pkg, true)
            if (ok) {
                showToast("已冻结 $label（保留数据，零后台唤醒）")
                val gov = repo.refreshGovernance()
                _uiState.update { st -> st.copy(snapshot = st.snapshot.copy(governance = gov)) }
            } else {
                showToast("需要 L2 Shizuku 授权后才能冻结应用")
            }
        }
    }

    fun unfreezeOrEnableApp(pkg: String, label: String, isDisabled: Boolean) {
        viewModelScope.launch {
            val ok = if (isDisabled) repo.enablePackage(pkg) else repo.setSuspended(pkg, false)
            if (ok) {
                showToast("已恢复 $label")
                val gov = repo.refreshGovernance()
                _uiState.update { st -> st.copy(snapshot = st.snapshot.copy(governance = gov)) }
            } else {
                showToast("需要 L2 Shizuku 授权后才能解冻/启用应用")
            }
        }
    }

    fun toggleBgRestrict(pkg: String, label: String, currentlyRestricted: Boolean) {
        viewModelScope.launch {
            val next = !currentlyRestricted
            val ok = repo.setBackgroundRestricted(pkg, next)
            if (ok) {
                showToast(if (next) "已限制 $label 后台运行" else "已允许 $label 后台运行")
                val gov = repo.refreshGovernance()
                _uiState.update { st -> st.copy(snapshot = st.snapshot.copy(governance = gov)) }
            } else {
                showToast("需要 L2 Shizuku 授权后才能修改后台限制")
            }
        }
    }

    fun refreshGovernanceNow() {
        viewModelScope.launch {
            val gov = repo.refreshGovernance()
            _uiState.update { st -> st.copy(snapshot = st.snapshot.copy(governance = gov)) }
            showToast("已刷新治理数据")
        }
    }

    fun openProcessDetail(proc: ProcessInfoItem) {
        _uiState.update { it.copy(selectedProc = proc) }
        viewModelScope.launch {
            val enriched = repo.enrichProcessMeminfo(proc)
            _uiState.update { st ->
                if (st.selectedProc?.pid == enriched.pid) st.copy(selectedProc = enriched) else st
            }
        }
    }

    fun openProcessByPid(pid: Int) {
        val hit = _uiState.value.snapshot.processes.firstOrNull { it.pid == pid }
        if (hit != null) openProcessDetail(hit) else showToast("未找到 PID $pid 对应的进程详情")
    }

    fun closeProcessDetail() {
        _uiState.update { it.copy(selectedProc = null) }
    }

    fun requestShizuku() {
        val msg = repo.shizukuBridge.requestPermission()
        showToast(msg)
        refreshNow()
    }

    fun forceStopProcess(proc: ProcessInfoItem) {
        if (proc.isSelf) {
            showToast("不能强制停止 NexoPulse 自身")
            return
        }
        viewModelScope.launch {
            val ok = repo.forceStop(proc.packageName)
            if (ok) {
                showToast("已请求强制停止 ${proc.name}")
                _uiState.update { it.copy(selectedProc = null) }
                refreshNow()
            } else {
                showToast("需要 L2 Shizuku 授权后才能强制停止其他应用")
            }
        }
    }

    fun toggleFreezeProcess(proc: ProcessInfoItem) {
        viewModelScope.launch {
            val nextFreeze = !proc.isFrozen
            val ok = repo.setSuspended(proc.packageName, nextFreeze)
            if (ok) {
                showToast(if (nextFreeze) "已冻结 ${proc.name}" else "已解冻 ${proc.name}")
                _uiState.update { st ->
                    st.copy(selectedProc = proc.copy(isFrozen = nextFreeze, stateBadge = if (nextFreeze) "FRZ" else "APP"))
                }
            } else {
                showToast("需要 L2 Shizuku 授权后才能冻结应用")
            }
        }
    }

    fun setHudRunning(running: Boolean) {
        val ctx = getApplication<Application>()
        if (running) MiniHudService.start(ctx) else MiniHudService.stop(ctx)
        _uiState.update { it.copy(isHudRunning = running) }
    }

    fun refreshNow() {
        viewModelScope.launch {
            val snap = repo.sampleOnce()
            _uiState.update { it.copy(snapshot = snap) }
        }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2600L)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }
}
