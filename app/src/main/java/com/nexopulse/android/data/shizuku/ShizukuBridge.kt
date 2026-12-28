package com.nexopulse.android.data.shizuku

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.nexopulse.android.data.model.FrozenAppEntry
import com.nexopulse.android.data.model.PortEntry
import com.nexopulse.android.data.model.ProcessCategory
import com.nexopulse.android.data.model.ProcessInfoItem
import com.nexopulse.android.data.model.RunningServiceEntry
import com.nexopulse.android.data.model.ShizukuDiagInfo
import com.nexopulse.android.data.model.ShizukuStatus
import com.nexopulse.android.data.model.WakeLockEntry
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.net.InetAddress

/**
 * L2 Shizuku 增强权限桥接层：免 Root（通过无线调试 ADB shell 权限）解锁全机进程、端口、强停与冻结能力
 * - 优先判断 Shizuku.pingBinder()，兼容原版与分支/Sui
 * - 完整捕获诊断信息（绝不静默吞掉异常）
 * - 端口扫描提供 ss → netstat → /proc/net/{tcp,tcp6,udp,udp6} 三级回退
 */
class ShizukuBridge(private val context: Context) {

    private val shizukuPackages = listOf(
        "moe.shizuku.privileged.api",
        "moe.shizuku.manager"
    )
    private var uidToPkgCache: Map<Int, String> = emptyMap()
    private var lastUidMapRefreshMs = 0L

    @Volatile
    private var lastError: String = ""

    @Volatile
    private var lastPortSource: String = "-"

    // 通过反射复用 Shizuku.newProcess（Shizuku 13.x 中为 private static）
    private val newProcessMethod: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        }.onFailure {
            lastError = "反射 newProcess 失败: ${it.message}"
        }.getOrNull()
    }

    fun getInstalledShizukuPackage(): String? {
        for (pkg in shizukuPackages) {
            val ok = runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
            if (ok) return pkg
        }
        return null
    }

    fun getStatus(): ShizukuStatus {
        // 关键修复：先检测 Binder 是否在线，避免衍生版包名或 <queries> 限制误判为未安装
        val alive = runCatching { Shizuku.pingBinder() }
            .onFailure { lastError = "pingBinder 异常: ${it.message}" }
            .getOrDefault(false)

        if (!alive) {
            return if (getInstalledShizukuPackage() != null) {
                ShizukuStatus.NOT_RUNNING
            } else {
                ShizukuStatus.NOT_INSTALLED
            }
        }

        if (runCatching { Shizuku.isPreV11() }.getOrDefault(false)) {
            lastError = "Shizuku 版本过低（需 v11+）"
            return ShizukuStatus.NEED_PERMISSION
        }

        val perm = runCatching { Shizuku.checkSelfPermission() }
            .onFailure { lastError = "checkSelfPermission 异常: ${it.message}" }
            .getOrDefault(PackageManager.PERMISSION_DENIED)

        return if (perm == PackageManager.PERMISSION_GRANTED) {
            ShizukuStatus.GRANTED
        } else {
            ShizukuStatus.NEED_PERMISSION
        }
    }

    fun getDiagInfo(procCount: Int = 0, portCount: Int = 0): ShizukuDiagInfo {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val ver = if (alive) runCatching { Shizuku.getVersion() }.getOrDefault(-1) else -1
        val uid = if (alive) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        val granted = alive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return ShizukuDiagInfo(
            binderAlive = alive,
            shizukuVersion = ver,
            shizukuUid = uid,
            permissionGranted = granted,
            procCountRaw = procCount,
            portCountRaw = portCount,
            portSource = lastPortSource,
            lastError = lastError
        )
    }

    fun requestPermission(requestCode: Int = 1001): String {
        val status = getStatus()
        return when (status) {
            ShizukuStatus.NOT_INSTALLED -> "未检测到 Shizuku，请先安装并启动服务"
            ShizukuStatus.NOT_RUNNING -> "Shizuku 服务未运行（或 Binder 未连接），请打开 Shizuku 确认已启动并重试"
            ShizukuStatus.NEED_PERMISSION -> {
                val res = runCatching {
                    Shizuku.requestPermission(requestCode)
                    "已发起 Shizuku 授权请求，请在弹窗中点击允许"
                }.getOrElse {
                    lastError = "requestPermission 异常: ${it.message}"
                    "发起授权失败：${it.message}"
                }
                res
            }
            ShizukuStatus.GRANTED -> "Shizuku 已激活并授权，正在采集全机真实数据"
        }
    }

    /**
     * 在 Shizuku shell 权限下执行命令（并发排空 stdout/stderr，记录异常原因）
     */
    fun execCommand(cmd: String): String {
        if (getStatus() != ShizukuStatus.GRANTED) return ""
        val method = newProcessMethod ?: return ""
        return runCatching {
            val process = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
            val errBuf = StringBuilder()
            val errThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(process.errorStream)).use { r ->
                        var line = r.readLine()
                        while (line != null && errBuf.length < 400) {
                            errBuf.append(line).append(' ')
                            line = r.readLine()
                        }
                    }
                }
            }.apply { start() }

            val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            errThread.join(1500)
            val exit = process.waitFor()
            if (exit != 0 && out.isBlank() && errBuf.isNotEmpty()) {
                lastError = "cmd exit=$exit: ${errBuf.toString().trim().take(120)}"
            } else if (exit == 0 && out.isNotBlank()) {
                // 命令成功时清理旧错误
                lastError = ""
            }
            out
        }.getOrElse {
            lastError = "execCommand 失败: ${it.cause?.message ?: it.message}"
            ""
        }
    }

    /**
     * 读取全机 CPU 总占用（解析 top -b -n 1 摘要行）
     */
    fun readTotalCpuPercent(): Float? {
        val out = execCommand("top -b -n 1 -m 1 2>/dev/null | head -n 6")
        if (out.isBlank()) return null
        val match = Regex("(\\d+(?:\\.\\d+)?)%cpu\\s+.*?(\\d+(?:\\.\\d+)?)%idle").find(out)
            ?: return null
        val totalCap = match.groupValues[1].toFloatOrNull() ?: return null
        val idle = match.groupValues[2].toFloatOrNull() ?: return null
        if (totalCap <= 0f) return null
        return (((totalCap - idle) / totalCap) * 100f).coerceIn(0f, 100f)
    }

    /**
     * 读取全机进程列表（ps -A 两级参数回退）并关联应用名称
     */
    fun readProcesses(selfPkg: String): List<ProcessInfoItem> {
        var out = execCommand("ps -A -o PID,UID,RSS,PCPU,NAME 2>/dev/null")
        var hasCpuCol = true
        if (out.lines().size < 3) {
            out = execCommand("ps -A -o PID,UID,RSS,NAME 2>/dev/null")
            hasCpuCol = false
        }
        if (out.isBlank()) return emptyList()
        refreshUidMapIfNeeded()
        val pm = context.packageManager

        return out.lineSequence()
            .drop(1)
            .mapNotNull { line ->
                val minCols = if (hasCpuCol) 5 else 4
                val parts = line.trim().split(Regex("\\s+"), limit = minCols)
                if (parts.size < minCols) return@mapNotNull null
                val pid = parts[0].toIntOrNull() ?: return@mapNotNull null
                val uid = parts[1].toIntOrNull() ?: 0
                val rssKb = parts[2].toLongOrNull() ?: 0L
                val cpu = if (hasCpuCol) parts[3].toFloatOrNull() ?: 0f else 0f
                val cmdName = if (hasCpuCol) parts[4] else parts[3]
                if (rssKb <= 0L) return@mapNotNull null

                val pkg = if (cmdName.contains('.')) {
                    cmdName.substringBefore(':')
                } else {
                    uidToPkgCache[uid] ?: cmdName
                }
                val isUser = uid >= 10000 && pkg.contains('.')
                val label = if (isUser) {
                    runCatching {
                        val info = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(pkg.substringAfterLast('.'))
                } else {
                    cmdName.substringAfterLast('/')
                }

                ProcessInfoItem(
                    pid = pid,
                    uid = uid,
                    name = label,
                    packageName = pkg,
                    category = if (isUser) ProcessCategory.USER else ProcessCategory.SYSTEM,
                    stateBadge = when {
                        pkg == selfPkg -> "FG"
                        isUser -> "APP"
                        else -> "SYS"
                    },
                    cpuPercent = cpu,
                    rssKb = rssKb,
                    threads = 0,
                    isSelf = pkg == selfPkg
                )
            }
            .sortedByDescending { it.rssKb }
            .take(150)
            .toList()
    }

    /**
     * 读取全机监听/活跃端口（优先 /proc/net 拿真实 UID → 包名映射，回退 ss / netstat）
     */
    fun readPorts(selfPkg: String): List<PortEntry> {
        refreshUidMapIfNeeded()

        // 1) 优先读取 /proc/net/{tcp,tcp6,udp,udp6}：跨机型格式统一且能精准通过 UID 反查应用名
        val procPorts = mutableListOf<PortEntry>()
        val targets = listOf(
            "/proc/net/tcp" to "TCP",
            "/proc/net/tcp6" to "TCP",
            "/proc/net/udp" to "UDP",
            "/proc/net/udp6" to "UDP"
        )
        for ((path, proto) in targets) {
            val content = execCommand("cat $path 2>/dev/null")
            if (content.isNotBlank()) {
                procPorts += parseProcNet(content, proto, selfPkg)
            }
        }
        if (procPorts.isNotEmpty()) {
            lastPortSource = "/proc/net"
            return procPorts
                .distinctBy { "${it.protocol}:${it.port}:${it.bindAddress}:${it.state}" }
                .sortedWith(compareBy<PortEntry> { if (it.state == "LISTEN") 0 else 1 }.thenBy { it.port })
        }

        // 2) 回退 ss（含监听与连接）
        val ssOut = execCommand("ss -tulnp 2>/dev/null || ss -tuln 2>/dev/null")
        val ssParsed = parseSsOrNetstat(ssOut, selfPkg)
        if (ssParsed.isNotEmpty()) {
            lastPortSource = "ss"
            return ssParsed
        }

        // 3) 回退 netstat
        val nsOut = execCommand("netstat -tulnp 2>/dev/null || netstat -tuln 2>/dev/null")
        val nsParsed = parseSsOrNetstat(nsOut, selfPkg)
        lastPortSource = if (nsParsed.isNotEmpty()) "netstat" else "empty"
        return nsParsed
    }

    private fun parseSsOrNetstat(out: String, selfPkg: String): List<PortEntry> {
        if (out.isBlank()) return emptyList()
        val regex = Regex(
            """^(tcp6?|udp6?)\s+\S+\s+\S+\s+(\S+):(\d+)\s+\S+(?:\s+(.+))?$""",
            RegexOption.IGNORE_CASE
        )
        val result = mutableListOf<PortEntry>()
        out.lineSequence().forEach { raw ->
            val line = raw.trim()
            val m = regex.find(line) ?: return@forEach
            val proto = if (m.groupValues[1].startsWith("tcp", true)) "TCP" else "UDP"
            val bind = m.groupValues[2].trim('[', ']').ifBlank { "*" }
            val port = m.groupValues[3].toIntOrNull() ?: return@forEach
            val tail = m.groupValues[4]
            val pid = Regex("""pid=(\d+)""").find(tail)?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""(\d+)/\S+""").find(tail)?.groupValues?.get(1)?.toIntOrNull()
                ?: 0
            val state = when {
                line.contains("LISTEN", true) -> "LISTEN"
                line.contains("ESTAB", true) -> "ESTAB"
                proto == "UDP" -> "LISTEN"
                else -> "OPEN"
            }
            val pkg = when {
                line.contains("adbd") -> "shell"
                pid == android.os.Process.myPid() -> selfPkg
                else -> "system"
            }
            val appName = when {
                line.contains("adbd") -> "adbd (调试)"
                pkg == selfPkg -> "NexoPulse"
                else -> Regex("\"([^\"]+)\"").find(tail)?.groupValues?.get(1)
                    ?: Regex("""\d+/(\S+)""").find(tail)?.groupValues?.get(1)
                    ?: "系统/应用"
            }
            result += PortEntry(
                port = port,
                protocol = proto,
                state = state,
                bindAddress = bind,
                appName = appName,
                packageName = pkg,
                pid = pid,
                isSelf = pkg == selfPkg
            )
        }
        return result
            .distinctBy { "${it.protocol}:${it.port}:${it.bindAddress}" }
            .sortedWith(compareBy<PortEntry> { if (it.state == "LISTEN") 0 else 1 }.thenBy { it.port })
    }

    private fun parseProcNet(content: String, proto: String, selfPkg: String): List<PortEntry> {
        val pm = context.packageManager
        val list = mutableListOf<PortEntry>()
        content.lineSequence().drop(1).forEach { raw ->
            val cols = raw.trim().split(Regex("\\s+"))
            if (cols.size < 8) return@forEach
            val localParts = cols[1].split(':')
            if (localParts.size != 2) return@forEach
            val port = localParts[1].toIntOrNull(16) ?: return@forEach
            if (port == 0) return@forEach

            val stCode = cols[3].uppercase()
            val state = when (stCode) {
                "0A" -> "LISTEN"
                "01" -> "ESTAB"
                "07" -> if (proto == "UDP") "LISTEN" else return@forEach
                else -> return@forEach
            }
            val bind = decodeHexIp(localParts[0])
            val uid = cols[7].toIntOrNull() ?: 0
            val pkg = uidToPkgCache[uid] ?: when (uid) {
                0 -> "root"
                1000 -> "android"
                2000 -> "shell"
                else -> "uid:$uid"
            }
            val appName = when {
                pkg == selfPkg -> "NexoPulse"
                pkg == "shell" -> "adbd / shell"
                pkg == "android" -> "系统服务"
                pkg == "root" -> "内核/root"
                pkg.contains('.') -> runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                else -> pkg
            }
            list += PortEntry(
                port = port,
                protocol = proto,
                state = state,
                bindAddress = bind,
                appName = appName,
                packageName = pkg,
                pid = 0,
                isSelf = pkg == selfPkg
            )
        }
        return list
    }

    private fun decodeHexIp(hex: String): String = runCatching {
        when (hex.length) {
            8 -> {
                val b = ByteArray(4) { i -> hex.substring(6 - i * 2, 8 - i * 2).toInt(16).toByte() }
                InetAddress.getByAddress(b).hostAddress ?: "*"
            }
            32 -> {
                if (hex == "00000000000000000000000000000000") "::"
                else if (hex.startsWith("0000000000000000FFFF0000", true)) {
                    val v4 = hex.substring(24)
                    val b = ByteArray(4) { i -> v4.substring(6 - i * 2, 8 - i * 2).toInt(16).toByte() }
                    InetAddress.getByAddress(b).hostAddress ?: "::"
                } else {
                    "::*"
                }
            }
            else -> "*"
        }
    }.getOrDefault("*")

    /**
     * 通过 dumpsys meminfo 读取单个应用的四层内存分布
     */
    fun readPackageMeminfo(pkg: String): Triple<Long, Long, Pair<Long, Long>>? {
        if (pkg.isBlank() || !pkg.contains('.')) return null
        val out = execCommand("dumpsys meminfo $pkg 2>/dev/null | sed -n '/App Summary/,/TOTAL/p'")
        if (out.isBlank()) return null
        fun pick(label: String): Long =
            Regex("$label\\s+(\\d+)").find(out)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return Triple(pick("Java Heap:"), pick("Native Heap:"), pick("Graphics:") to pick("Code:"))
    }

    fun forceStop(pkg: String): Boolean {
        if (pkg.isBlank() || !pkg.contains('.')) return false
        if (getStatus() != ShizukuStatus.GRANTED) return false
        execCommand("am force-stop $pkg")
        return true
    }

    fun setAppSuspended(pkg: String, suspend: Boolean): Boolean {
        if (pkg.isBlank() || !pkg.contains('.')) return false
        if (getStatus() != ShizukuStatus.GRANTED) return false
        val sub = if (suspend) "suspend" else "unsuspend"
        execCommand("pm $sub $pkg")
        return true
    }

    /**
     * 切换应用后台运行限制（cmd appops set RUN_ANY_IN_BACKGROUND ignore|allow）
     */
    fun setBackgroundRestricted(pkg: String, restricted: Boolean): Boolean {
        if (pkg.isBlank() || !pkg.contains('.')) return false
        if (getStatus() != ShizukuStatus.GRANTED) return false
        val mode = if (restricted) "ignore" else "allow"
        execCommand("cmd appops set $pkg RUN_ANY_IN_BACKGROUND $mode")
        return true
    }

    /**
     * 启用被 pm disable-user 停用的应用
     */
    fun enablePackage(pkg: String): Boolean {
        if (pkg.isBlank() || !pkg.contains('.')) return false
        if (getStatus() != ShizukuStatus.GRANTED) return false
        execCommand("pm enable $pkg")
        return true
    }

    /**
     * 读取正在运行的常驻服务（解析 dumpsys activity services 并按应用聚合）
     */
    fun readRunningServices(selfPkg: String, restrictedPkgs: Set<String> = emptySet()): List<RunningServiceEntry> {
        val out = execCommand("dumpsys activity services 2>/dev/null")
        if (out.isBlank()) return emptyList()
        val pm = context.packageManager

        data class Acc(var count: Int = 0, var fgCount: Int = 0, var sample: String = "")
        val map = linkedMapOf<String, Acc>()
        var currentPkg: String? = null
        val recRegex = Regex("""\* ServiceRecord\{[^}]*\s+([a-zA-Z0-9_.]+)/([a-zA-Z0-9_.$]+)""")

        out.lineSequence().forEach { raw ->
            val line = raw.trim()
            val m = recRegex.find(line)
            if (m != null) {
                val pkg = m.groupValues[1]
                val svc = m.groupValues[2].substringAfterLast('.').ifBlank { m.groupValues[2] }
                currentPkg = pkg
                val acc = map.getOrPut(pkg) { Acc(sample = svc) }
                acc.count++
            } else if (line.startsWith("isForeground=true") && currentPkg != null) {
                map[currentPkg]?.fgCount = (map[currentPkg]?.fgCount ?: 0) + 1
            }
        }

        return map.entries
            .filter { it.key != selfPkg }
            .map { (pkg, acc) ->
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
                    ?: pkg.substringAfterLast('.')
                val isSys = appInfo?.let { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 } ?: true
                RunningServiceEntry(
                    packageName = pkg,
                    appName = label,
                    serviceCount = acc.count,
                    foregroundCount = acc.fgCount,
                    sampleService = acc.sample,
                    isSystem = isSys,
                    isBgRestricted = pkg in restrictedPkgs
                )
            }
            .sortedWith(
                compareBy<RunningServiceEntry> { if (it.isSystem) 1 else 0 }
                    .thenByDescending { it.foregroundCount }
                    .thenByDescending { it.serviceCount }
            )
            .take(80)
    }

    /**
     * 读取活跃 WakeLock 唤醒锁（解析 dumpsys power 中 Wake Locks 区块）
     */
    fun readWakeLocks(): List<WakeLockEntry> {
        val out = execCommand("dumpsys power 2>/dev/null | sed -n '/Wake Locks:/,/Suspend Blockers:/p'")
        if (out.isBlank()) return emptyList()
        refreshUidMapIfNeeded()
        val pm = context.packageManager

        val lockRegex = Regex("""^([A-Z_]+_WAKE_LOCK)\s+'([^']*)'\s+.*?ACQ=([^\s(]+).*?uid=(\d+)\s+pid=(\d+)""")
        val list = mutableListOf<WakeLockEntry>()
        out.lineSequence().forEach { raw ->
            val line = raw.trim()
            val m = lockRegex.find(line) ?: return@forEach
            val type = m.groupValues[1]
            val tag = m.groupValues[2].ifBlank { "(unnamed)" }
            val dur = m.groupValues[3]
            val uid = m.groupValues[4].toIntOrNull() ?: 0
            val pid = m.groupValues[5].toIntOrNull() ?: 0
            val pkg = uidToPkgCache[uid] ?: when (uid) {
                0 -> "root"
                1000 -> "android"
                2000 -> "shell"
                else -> "uid:$uid"
            }
            val appName = if (pkg.contains('.')) {
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
            } else {
                pkg
            }
            list += WakeLockEntry(
                type = type,
                tag = tag,
                durationText = dur,
                uid = uid,
                pid = pid,
                appName = appName,
                packageName = pkg,
                isPartial = type == "PARTIAL_WAKE_LOCK"
            )
        }
        return list.sortedByDescending { if (it.isPartial) 1 else 0 }.take(60)
    }

    /**
     * 读取已冻结 (FLAG_SUSPENDED，公开 API 零开销) 与已停用 (pm list packages -d) 应用清单
     */
    fun readFrozenApps(useShizuku: Boolean): List<FrozenAppEntry> {
        val pm = context.packageManager
        val result = linkedMapOf<String, FrozenAppEntry>()

        // 1) 通过 Android 公开标志读取 suspended（冻结）应用
        runCatching {
            pm.getInstalledApplications(0).forEach { info ->
                if ((info.flags and ApplicationInfo.FLAG_SUSPENDED) != 0) {
                    val label = runCatching { pm.getApplicationLabel(info).toString() }
                        .getOrDefault(info.packageName.substringAfterLast('.'))
                    result[info.packageName] = FrozenAppEntry(
                        packageName = info.packageName,
                        appName = label,
                        reason = "已冻结 (suspend)",
                        isDisabled = false
                    )
                }
            }
        }

        // 2) 若有 Shizuku，补充 pm disable-user 停用的用户应用
        if (useShizuku) {
            val disabledOut = execCommand("pm list packages -d -3 2>/dev/null")
            disabledOut.lineSequence().forEach { line ->
                val pkg = line.removePrefix("package:").trim()
                if (pkg.isNotBlank() && pkg.contains('.') && pkg !in result) {
                    val label = runCatching {
                        val info = pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS)
                        pm.getApplicationLabel(info).toString()
                    }.getOrDefault(pkg.substringAfterLast('.'))
                    result[pkg] = FrozenAppEntry(
                        packageName = pkg,
                        appName = label,
                        reason = "已停用 (disable)",
                        isDisabled = true
                    )
                }
            }
        }

        return result.values.sortedBy { it.appName.lowercase() }
    }

    private fun refreshUidMapIfNeeded() {
        val now = System.currentTimeMillis()
        if (uidToPkgCache.isNotEmpty() && now - lastUidMapRefreshMs < 60_000L) return
        val out = execCommand("pm list packages -U 2>/dev/null")
        if (out.isBlank()) return
        val map = mutableMapOf<Int, String>()
        out.lineSequence().forEach { line ->
            val pkg = Regex("package:(\\S+)").find(line)?.groupValues?.get(1)
            val uid = Regex("uid:(\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull()
            if (pkg != null && uid != null) map[uid] = pkg
        }
        uidToPkgCache = map
        lastUidMapRefreshMs = now
    }
}
