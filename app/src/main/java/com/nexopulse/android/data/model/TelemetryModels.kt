package com.nexopulse.android.data.model

/**
 * 权限运行等级（L1 标准免授权 / L2 Shizuku 免 Root 增强 / L3 Root 预留）
 */
enum class PermissionMode(val code: String, val label: String) {
    L1_STANDARD("L1", "L1 标准"),
    L2_SHIZUKU("L2", "Shizuku"),
    L3_ROOT("L3", "Root")
}

/**
 * Shizuku 连接与授权状态
 */
enum class ShizukuStatus(val label: String) {
    NOT_INSTALLED("未安装 Shizuku"),
    NOT_RUNNING("Shizuku 未启动"),
    NEED_PERMISSION("待授权"),
    GRANTED("已激活")
}

/**
 * 单个 CPU 核心状态
 */
data class CpuCoreInfo(
    val index: Int,
    val curMhz: Int?,
    val maxMhz: Int?,
    val loadPercent: Float
)

/**
 * CPU 总览指标
 */
data class CpuMetrics(
    val totalUsagePercent: Float,
    val usageSource: String, // "Shizuku" | "频率估算"
    val coreCount: Int,
    val maxFreqMhz: Int,
    val arch: String,
    val cores: List<CpuCoreInfo>,
    val history: List<Float>
)

/**
 * 内存分层指标
 */
data class MemoryMetrics(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val cachedBytes: Long,
    val zramUsedBytes: Long,
    val zramTotalBytes: Long,
    val isLowMemory: Boolean
) {
    val usedRatio: Float
        get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * 网络连接与速率指标
 */
data class NetworkMetrics(
    val downBytesPerSec: Long,
    val upBytesPerSec: Long,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val downHistoryKb: List<Float>,
    val upHistoryKb: List<Float>,
    val transportType: String, // Wi-Fi / 蜂窝 / 以太网 / 离线
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val rssiDbm: Int?,
    val localIp: String,
    val dnsServers: String,
    val isVpnActive: Boolean
)

/**
 * 电池与热节流指标
 */
data class BatteryMetrics(
    val percent: Int,
    val isCharging: Boolean,
    val statusText: String,
    val temperatureC: Float,
    val voltageMv: Int,
    val currentMa: Int,
    val powerWatts: Float,
    val healthText: String,
    val technology: String,
    val thermalLevel: String
)

/**
 * 存储卷信息
 */
data class StorageVolumeInfo(
    val label: String,
    val path: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val isExternal: Boolean
) {
    val usedRatio: Float
        get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * 硬件与系统基本信息
 */
data class DeviceInfo(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abi: String,
    val kernelVersion: String,
    val refreshRateHz: Int,
    val resolution: String,
    val uptimeText: String
)

/**
 * 进程分类
 */
enum class ProcessCategory(val label: String) {
    USER("应用"),
    SYSTEM("系统"),
    CACHE("缓存")
}

/**
 * 进程条目
 */
data class ProcessInfoItem(
    val pid: Int,
    val uid: Int,
    val name: String,
    val packageName: String,
    val category: ProcessCategory,
    val stateBadge: String, // FG / SVC / SYS / CCH / FRZ
    val cpuPercent: Float,
    val rssKb: Long,
    val threads: Int,
    val isSelf: Boolean,
    val isFrozen: Boolean = false,
    // 内存分层构成（KB），可通过 Debug.MemoryInfo 或 dumpsys meminfo 获取
    val javaPssKb: Long = 0,
    val nativePssKb: Long = 0,
    val graphicsPssKb: Long = 0,
    val codePssKb: Long = 0
)

/**
 * 监听 / 活跃端口信息
 */
data class PortEntry(
    val port: Int,
    val protocol: String, // TCP / UDP
    val state: String,    // LISTEN / ESTAB
    val bindAddress: String,
    val appName: String,
    val packageName: String,
    val pid: Int,
    val isSelf: Boolean
)

/**
 * 今日活跃应用（免 Root 可通过 UsageStats 读取）
 */
data class UsageAppEntry(
    val appName: String,
    val packageName: String,
    val foregroundMinutes: Long,
    val lastUsedLabel: String
)

/**
 * 后台/前台常驻服务聚合条目（按应用汇总，源自 dumpsys activity services）
 */
data class RunningServiceEntry(
    val packageName: String,
    val appName: String,
    val serviceCount: Int,
    val foregroundCount: Int,
    val sampleService: String,
    val isSystem: Boolean,
    val isBgRestricted: Boolean = false
)

/**
 * WakeLock 唤醒锁条目（息屏掉电元凶排查，源自 dumpsys power）
 */
data class WakeLockEntry(
    val type: String,        // PARTIAL_WAKE_LOCK / FULL_WAKE_LOCK 等
    val tag: String,
    val durationText: String,
    val uid: Int,
    val pid: Int,
    val appName: String,
    val packageName: String,
    val isPartial: Boolean   // PARTIAL 表示息屏仍保持 CPU 唤醒
)

/**
 * 已冻结 / 已停用应用条目
 */
data class FrozenAppEntry(
    val packageName: String,
    val appName: String,
    val reason: String,      // "已挂起 (suspend)" | "已停用 (disable)"
    val isDisabled: Boolean
)

/**
 * Shizuku 治理视图汇总数据
 */
data class GovernanceSnapshot(
    val services: List<RunningServiceEntry> = emptyList(),
    val wakeLocks: List<WakeLockEntry> = emptyList(),
    val frozenApps: List<FrozenAppEntry> = emptyList(),
    val lastUpdatedMs: Long = 0L
)

/**
 * Shizuku 连接与执行诊断信息（便于真机排查卡在哪一步）
 */
data class ShizukuDiagInfo(
    val binderAlive: Boolean = false,
    val shizukuVersion: Int = -1,
    val shizukuUid: Int = -1,
    val permissionGranted: Boolean = false,
    val procCountRaw: Int = 0,
    val portCountRaw: Int = 0,
    val portSource: String = "-",
    val lastError: String = ""
)

/**
 * 全量实时采样快照
 */
data class TelemetrySnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val permissionMode: PermissionMode = PermissionMode.L1_STANDARD,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val shizukuDiag: ShizukuDiagInfo = ShizukuDiagInfo(),
    val hasUsagePermission: Boolean = false,
    val cpu: CpuMetrics = CpuMetrics(0f, "频率估算", 0, 0, "", emptyList(), List(24) { 0f }),
    val memory: MemoryMetrics = MemoryMetrics(0, 0, 0, 0, 0, 0, false),
    val network: NetworkMetrics = NetworkMetrics(
        0, 0, 0, 0, List(24) { 0f }, List(24) { 0f },
        "检测中", null, null, null, "-", "-", false
    ),
    val battery: BatteryMetrics = BatteryMetrics(0, false, "未知", 0f, 0, 0, 0f, "良好", "-", "NONE"),
    val storages: List<StorageVolumeInfo> = emptyList(),
    val device: DeviceInfo = DeviceInfo("", "", "", 0, "", "", 60, "", ""),
    val processes: List<ProcessInfoItem> = emptyList(),
    val ports: List<PortEntry> = emptyList(),
    val governance: GovernanceSnapshot = GovernanceSnapshot(),
    val usageApps: List<UsageAppEntry> = emptyList()
)
