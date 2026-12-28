package com.nexopulse.android.data

import android.content.Context
import com.nexopulse.android.data.collector.SystemCollector
import com.nexopulse.android.data.model.GovernanceSnapshot
import com.nexopulse.android.data.model.PermissionMode
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.data.model.ShizukuStatus
import com.nexopulse.android.data.model.TelemetrySnapshot
import com.nexopulse.android.data.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 统一采样仓库：自动融合 L1 标准采集与 L2 Shizuku 增强数据，异常无感降级
 */
class TelemetryRepository(private val context: Context) {

    val systemCollector = SystemCollector(context)
    val shizukuBridge = ShizukuBridge(context)

    private var lastUsageRefreshMs = 0L
    private var lastGovRefreshMs = 0L
    private var cachedUsage = emptyList<com.nexopulse.android.data.model.UsageAppEntry>()
    private var cachedGovernance = GovernanceSnapshot()
    private var cachedDevice = systemCollector.collectDeviceInfo()
    private val restrictedPkgs = mutableSetOf<String>()

    suspend fun sampleOnce(): TelemetrySnapshot = withContext(Dispatchers.IO) {
        val shizukuStatus = shizukuBridge.getStatus()
        val useShizuku = shizukuStatus == ShizukuStatus.GRANTED
        val mode = if (useShizuku) PermissionMode.L2_SHIZUKU else PermissionMode.L1_STANDARD

        val shizukuCpu = if (useShizuku) shizukuBridge.readTotalCpuPercent() else null
        val cpu = systemCollector.collectCpu(
            overrideTotalPercent = shizukuCpu,
            sourceLabel = if (useShizuku) "Shizuku" else "频率估算"
        )
        val memory = systemCollector.collectMemory()
        val network = systemCollector.collectNetwork()
        val battery = systemCollector.collectBattery()
        val storages = systemCollector.collectStorages()
        cachedDevice = systemCollector.collectDeviceInfo()

        val processes = if (useShizuku) {
            shizukuBridge.readProcesses(context.packageName).ifEmpty {
                listOf(systemCollector.collectSelfProcess())
            }
        } else {
            listOf(systemCollector.collectSelfProcess())
        }

        val ports = if (useShizuku) shizukuBridge.readPorts(context.packageName) else emptyList()

        val hasUsage = systemCollector.hasUsageStatsPermission()
        val now = System.currentTimeMillis()
        if (hasUsage && (cachedUsage.isEmpty() || now - lastUsageRefreshMs > 15_000L)) {
            cachedUsage = systemCollector.collectUsageApps()
            lastUsageRefreshMs = now
        }

        // 治理视图：服务与唤醒锁每 4.5s 刷新一次，已冻结列表同步轻量读取
        if (now - lastGovRefreshMs > 4_500L || cachedGovernance.lastUpdatedMs == 0L) {
            cachedGovernance = collectGovernanceInternal(useShizuku, now)
            lastGovRefreshMs = now
        }

        TelemetrySnapshot(
            timestampMs = now,
            permissionMode = mode,
            shizukuStatus = shizukuStatus,
            shizukuDiag = shizukuBridge.getDiagInfo(procCount = processes.size, portCount = ports.size),
            hasUsagePermission = hasUsage,
            cpu = cpu,
            memory = memory,
            network = network,
            battery = battery,
            storages = storages,
            device = cachedDevice,
            processes = processes,
            ports = ports,
            governance = cachedGovernance,
            usageApps = if (hasUsage) cachedUsage else emptyList()
        )
    }

    private fun collectGovernanceInternal(useShizuku: Boolean, now: Long): GovernanceSnapshot {
        val services = if (useShizuku) shizukuBridge.readRunningServices(context.packageName, restrictedPkgs) else emptyList()
        val wakeLocks = if (useShizuku) shizukuBridge.readWakeLocks() else emptyList()
        val frozen = shizukuBridge.readFrozenApps(useShizuku)
        return GovernanceSnapshot(
            services = services,
            wakeLocks = wakeLocks,
            frozenApps = frozen,
            lastUpdatedMs = now
        )
    }

    suspend fun refreshGovernance(): GovernanceSnapshot = withContext(Dispatchers.IO) {
        val useShizuku = shizukuBridge.getStatus() == ShizukuStatus.GRANTED
        val now = System.currentTimeMillis()
        cachedGovernance = collectGovernanceInternal(useShizuku, now)
        lastGovRefreshMs = now
        cachedGovernance
    }

    suspend fun enrichProcessMeminfo(proc: ProcessInfoItem): ProcessInfoItem = withContext(Dispatchers.IO) {
        if (proc.isSelf) return@withContext systemCollector.collectSelfProcess()
        if (shizukuBridge.getStatus() != ShizukuStatus.GRANTED) return@withContext proc
        val mem = shizukuBridge.readPackageMeminfo(proc.packageName) ?: return@withContext proc
        proc.copy(
            javaPssKb = mem.first,
            nativePssKb = mem.second,
            graphicsPssKb = mem.third.first,
            codePssKb = mem.third.second
        )
    }

    suspend fun forceStop(pkg: String): Boolean = withContext(Dispatchers.IO) {
        shizukuBridge.forceStop(pkg)
    }

    suspend fun setSuspended(pkg: String, suspend: Boolean): Boolean = withContext(Dispatchers.IO) {
        shizukuBridge.setAppSuspended(pkg, suspend)
    }

    suspend fun setBackgroundRestricted(pkg: String, restricted: Boolean): Boolean = withContext(Dispatchers.IO) {
        val ok = shizukuBridge.setBackgroundRestricted(pkg, restricted)
        if (ok) {
            if (restricted) restrictedPkgs.add(pkg) else restrictedPkgs.remove(pkg)
        }
        ok
    }

    suspend fun enablePackage(pkg: String): Boolean = withContext(Dispatchers.IO) {
        shizukuBridge.enablePackage(pkg)
    }
}
