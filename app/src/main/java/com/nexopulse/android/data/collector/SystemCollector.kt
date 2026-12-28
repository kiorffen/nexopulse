package com.nexopulse.android.data.collector

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.view.WindowManager
import com.nexopulse.android.data.model.BatteryMetrics
import com.nexopulse.android.data.model.CpuCoreInfo
import com.nexopulse.android.data.model.CpuMetrics
import com.nexopulse.android.data.model.DeviceInfo
import com.nexopulse.android.data.model.MemoryMetrics
import com.nexopulse.android.data.model.NetworkMetrics
import com.nexopulse.android.data.model.ProcessCategory
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.data.model.StorageVolumeInfo
import com.nexopulse.android.data.model.UsageAppEntry
import java.io.File
import java.net.Inet4Address
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * L1 标准模式真实系统采集器：仅使用 Android 公开 API 与可读 sysfs，免 Root、免 Shizuku
 */
class SystemCollector(private val context: Context) {

    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var lastNetTimeMs: Long = SystemClock.elapsedRealtime()

    private var lastSelfCpuMs: Long = Process.getElapsedCpuTime()
    private var lastSelfWallMs: Long = SystemClock.elapsedRealtime()

    private val cpuHistory = ArrayDeque<Float>(24).apply { repeat(24) { add(0f) } }
    private val downHistoryKb = ArrayDeque<Float>(24).apply { repeat(24) { add(0f) } }
    private val upHistoryKb = ArrayDeque<Float>(24).apply { repeat(24) { add(0f) } }

    fun collectCpu(overrideTotalPercent: Float? = null, sourceLabel: String = "频率估算"): CpuMetrics {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cores = mutableListOf<CpuCoreInfo>()
        var globalMax = 0
        var ratioSum = 0f
        var validFreqCount = 0

        for (i in 0 until coreCount) {
            val cur = readIntFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")?.div(1000)
            val max = readIntFile("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")?.div(1000)
                ?: readIntFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_max_freq")?.div(1000)
            if (max != null && max > globalMax) globalMax = max
            val estLoad = if (cur != null && max != null && max > 0) {
                ratioSum += (cur.toFloat() / max).coerceIn(0f, 1f)
                validFreqCount++
                ((cur.toFloat() / max) * 100f).coerceIn(4f, 100f)
            } else {
                // 当模拟器/新内核屏蔽 cpufreq 时按总负载分配平滑展示
                overrideTotalPercent ?: 0f
            }
            cores += CpuCoreInfo(index = i, curMhz = cur, maxMhz = max, loadPercent = estLoad)
        }

        val totalUsage = (overrideTotalPercent ?: if (validFreqCount > 0) {
            (ratioSum / validFreqCount) * 100f
        } else {
            // 若无 Shizuku 且无法读 cpufreq，至少返回自身进程开销 + 轻量状态
            measureSelfCpuPercent()
        }).coerceIn(0f, 100f)

        val finalCores = if (validFreqCount == 0 && totalUsage > 0f) {
            cores.mapIndexed { idx, c ->
                val factor = when {
                    idx < 2 -> 1.18f
                    idx < coreCount / 2 + 1 -> 0.96f
                    else -> 0.72f
                }
                c.copy(loadPercent = (totalUsage * factor).coerceIn(2f, 100f))
            }
        } else {
            cores
        }

        pushHistory(cpuHistory, totalUsage)
        return CpuMetrics(
            totalUsagePercent = totalUsage,
            usageSource = if (overrideTotalPercent != null) sourceLabel else if (validFreqCount > 0) "频率估算" else "标准模式",
            coreCount = coreCount,
            maxFreqMhz = globalMax,
            arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            cores = finalCores,
            history = cpuHistory.toList()
        )
    }

    fun collectMemory(): MemoryMetrics {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)

        var cachedKb = 0L
        var swapTotalKb = 0L
        var swapFreeKb = 0L
        runCatching {
            File("/proc/meminfo").forEachLine { line ->
                when {
                    line.startsWith("Cached:") -> cachedKb = parseMeminfoKb(line)
                    line.startsWith("SwapTotal:") -> swapTotalKb = parseMeminfoKb(line)
                    line.startsWith("SwapFree:") -> swapFreeKb = parseMeminfoKb(line)
                }
            }
        }
        val usedBytes = (mi.totalMem - mi.availMem).coerceAtLeast(0L)
        return MemoryMetrics(
            totalBytes = mi.totalMem,
            usedBytes = usedBytes,
            availableBytes = mi.availMem,
            cachedBytes = cachedKb * 1024L,
            zramUsedBytes = (swapTotalKb - swapFreeKb).coerceAtLeast(0L) * 1024L,
            zramTotalBytes = swapTotalKb * 1024L,
            isLowMemory = mi.lowMemory
        )
    }

    @Suppress("DEPRECATION")
    fun collectNetwork(): NetworkMetrics {
        val now = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val dtSec = ((now - lastNetTimeMs).coerceAtLeast(200L)) / 1000.0
        val downRate = ((rx - lastRxBytes).coerceAtLeast(0L) / dtSec).toLong()
        val upRate = ((tx - lastTxBytes).coerceAtLeast(0L) / dtSec).toLong()
        lastRxBytes = rx
        lastTxBytes = tx
        lastNetTimeMs = now

        pushHistory(downHistoryKb, downRate / 1024f)
        pushHistory(upHistoryKb, upRate / 1024f)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val linkProps = active?.let { cm.getLinkProperties(it) }

        val transport = when {
            caps == null -> "离线"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "蜂窝网络"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
            else -> "已连接"
        }
        val vpn = cm.allNetworks.any {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiInfo = if (transport == "Wi-Fi") runCatching { wifiManager?.connectionInfo }.getOrNull() else null

        val localIp = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
            ?.address?.hostAddress ?: "-"
        val dns = linkProps?.dnsServers?.joinToString(", ") { it.hostAddress ?: "" }
            ?.ifBlank { "-" } ?: "-"

        return NetworkMetrics(
            downBytesPerSec = downRate,
            upBytesPerSec = upRate,
            totalRxBytes = rx,
            totalTxBytes = tx,
            downHistoryKb = downHistoryKb.toList(),
            upHistoryKb = upHistoryKb.toList(),
            transportType = transport,
            linkSpeedMbps = wifiInfo?.linkSpeed?.takeIf { it > 0 },
            frequencyMhz = wifiInfo?.frequency?.takeIf { it > 0 },
            rssiDbm = wifiInfo?.rssi?.takeIf { it > -120 && it != 0 },
            localIp = localIp,
            dnsServers = dns,
            isVpnActive = vpn
        )
    }

    fun collectBattery(): BatteryMetrics {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "充电中"
            BatteryManager.BATTERY_STATUS_FULL -> "已充满"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "放电中"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "未充电"
            else -> "未知"
        }
        val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Li-ion" }
        val healthText = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "良好"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "过热"
            BatteryManager.BATTERY_HEALTH_DEAD -> "老化"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "过压"
            BatteryManager.BATTERY_HEALTH_COLD -> "过冷"
            else -> "正常"
        }

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val rawUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // 不同厂商返回微安(uA)或毫安(mA)，做合理量级归一化
        val currentMa = if (abs(rawUa) > 15_000) rawUa / 1000 else rawUa
        val watts = (voltageMv / 1000f) * (currentMa / 1000f)

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "NONE"
                PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
                PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
                PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
                PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
                else -> "NORMAL"
            }
        } else {
            "N/A"
        }

        return BatteryMetrics(
            percent = pct,
            isCharging = isCharging,
            statusText = statusText,
            temperatureC = tempC,
            voltageMv = voltageMv,
            currentMa = currentMa,
            powerWatts = watts,
            healthText = healthText,
            technology = tech,
            thermalLevel = thermal
        )
    }

    fun collectStorages(): List<StorageVolumeInfo> {
        val result = mutableListOf<StorageVolumeInfo>()
        runCatching {
            val dataDir = Environment.getDataDirectory()
            val stat = StatFs(dataDir.path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            result += StorageVolumeInfo(
                label = "内置存储",
                path = dataDir.path,
                totalBytes = total,
                usedBytes = (total - avail).coerceAtLeast(0L),
                isExternal = false
            )
        }
        // 检测外接 SD / OTG 卷
        context.getExternalFilesDirs(null).drop(1).filterNotNull().forEachIndexed { idx, dir ->
            runCatching {
                val rootPath = dir.absolutePath.substringBefore("/Android")
                val stat = StatFs(rootPath)
                if (stat.totalBytes > 0L) {
                    result += StorageVolumeInfo(
                        label = "外接存储 ${idx + 1}",
                        path = rootPath,
                        totalBytes = stat.totalBytes,
                        usedBytes = (stat.totalBytes - stat.availableBytes).coerceAtLeast(0L),
                        isExternal = true
                    )
                }
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    fun collectDeviceInfo(): DeviceInfo {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull() ?: wm.defaultDisplay
        } else {
            wm.defaultDisplay
        }
        val refresh = display?.refreshRate?.toInt() ?: 60
        val dm = context.resources.displayMetrics
        val uptimeMs = SystemClock.elapsedRealtime()
        val days = TimeUnit.MILLISECONDS.toDays(uptimeMs)
        val hours = TimeUnit.MILLISECONDS.toHours(uptimeMs) % 24
        val mins = TimeUnit.MILLISECONDS.toMinutes(uptimeMs) % 60
        val uptime = if (days > 0) "${days}d ${hours}h ${mins}m" else "${hours}h ${mins}m"

        val kernel = System.getProperty("os.version") ?: "Linux"
        return DeviceInfo(
            model = Build.MODEL,
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            kernelVersion = kernel,
            refreshRateHz = refresh,
            resolution = "${dm.widthPixels} × ${dm.heightPixels}",
            uptimeText = uptime
        )
    }

    /**
     * 采集 NexoPulse 自身进程真实数据（L1 标准模式一定可读，含 Java/Native/Graphics/Code 分层）
     */
    fun collectSelfProcess(): ProcessInfoItem {
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        val totalPss = mi.totalPss.toLong().coerceAtLeast(0L)
        val javaKb = mi.getMemoryStat("summary.java-heap")?.toLongOrNull() ?: 0L
        val nativeKb = mi.getMemoryStat("summary.native-heap")?.toLongOrNull() ?: 0L
        val gfxKb = mi.getMemoryStat("summary.graphics")?.toLongOrNull() ?: 0L
        val codeKb = mi.getMemoryStat("summary.code")?.toLongOrNull() ?: 0L
        val threads = Thread.getAllStackTraces().size

        return ProcessInfoItem(
            pid = Process.myPid(),
            uid = Process.myUid(),
            name = "NexoPulse",
            packageName = context.packageName,
            category = ProcessCategory.USER,
            stateBadge = "FG",
            cpuPercent = measureSelfCpuPercent(),
            rssKb = totalPss,
            threads = threads,
            isSelf = true,
            javaPssKb = javaKb,
            nativePssKb = nativeKb,
            graphicsPssKb = gfxKb,
            codePssKb = codeKb
        )
    }

    /**
     * 检查是否授予了「使用情况访问权限」
     */
    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * 读取今日前台活跃应用（免 Root，需要用户授权 UsageStats）
     */
    fun collectUsageApps(): List<UsageAppEntry> {
        if (!hasUsageStatsPermission()) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val start = now - TimeUnit.HOURS.toMillis(24)
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now) ?: return emptyList()
        val pm = context.packageManager

        return stats
            .filter { it.totalTimeInForeground >= 60_000L }
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                val fgMs = list.sumOf { it.totalTimeInForeground }
                val lastUsed = list.maxOf { it.lastTimeUsed }
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                val agoMin = ((now - lastUsed).coerceAtLeast(0L) / 60_000L)
                val agoText = when {
                    agoMin < 1 -> "刚刚"
                    agoMin < 60 -> "${agoMin}分钟前"
                    else -> "${agoMin / 60}小时前"
                }
                UsageAppEntry(
                    appName = label,
                    packageName = pkg,
                    foregroundMinutes = fgMs / 60_000L,
                    lastUsedLabel = agoText
                )
            }
            .sortedByDescending { it.foregroundMinutes }
            .take(15)
    }

    private fun measureSelfCpuPercent(): Float {
        val nowCpu = Process.getElapsedCpuTime()
        val nowWall = SystemClock.elapsedRealtime()
        val dCpu = (nowCpu - lastSelfCpuMs).coerceAtLeast(0L)
        val dWall = (nowWall - lastSelfWallMs).coerceAtLeast(100L)
        lastSelfCpuMs = nowCpu
        lastSelfWallMs = nowWall
        return ((dCpu.toFloat() / dWall) * 100f).coerceIn(0.1f, 100f)
    }

    private fun readIntFile(path: String): Int? = runCatching {
        File(path).takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
    }.getOrNull()

    private fun parseMeminfoKb(line: String): Long =
        line.substringAfter(':').trim().substringBefore(' ').toLongOrNull() ?: 0L

    private fun pushHistory(deque: ArrayDeque<Float>, value: Float) {
        if (deque.size >= 24) deque.removeFirst()
        deque.addLast(value)
    }
}
