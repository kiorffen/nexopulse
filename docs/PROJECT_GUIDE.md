---
tags:
  - android
  - kotlin
  - jetpack-compose
  - nexopulse
  - shizuku
aliases:
  - NexoPulse Android
  - NexoPulse 项目手册
---

# NexoPulse Android · 项目开发与源码阅读手册

> 对标桌面端 NexoBento 的安卓任务管理器与后台治理工具。采用 **Kotlin + Jetpack Compose (Material 3) + Shizuku L2 桥接**，支持 **Midnight Aurora（暗黑） / Daylight Paper（白色）** 双主题。

---

## 一、 架构全景与核心流程图

### 1.1 系统分层架构

```mermaid
flowchart TB
    UI["Compose UI 层 (方案 A)<br/>Overview / Processes / Governance / Network / Device / ProcessDetailSheet"]
    VM["状态编排层<br/>MainViewModel (StateFlow + 1.5s 采样调度)"]
    HUD["悬浮微窗服务<br/>MiniHudService (WindowManager Overlay)"]
    REPO["统一采样仓库<br/>TelemetryRepository"]
    L1["L1 标准采集器<br/>SystemCollector<br/>(RAM / Battery / Thermal / Net / Storage / Self PSS)"]
    L2["L2 Shizuku 桥接层<br/>ShizukuBridge<br/>(top / ps / dumpsys services·power / proc net / appops / suspend)"]
    OS["Android 16 系统 / Shizuku Binder (UID 2000)"]

    UI --> VM
    HUD --> REPO
    VM --> REPO
    REPO --> L1
    REPO --> L2
    L1 --> OS
    L2 --> OS
```

### 1.2 采样与权限自动降级时序

```mermaid
sequenceDiagram
    participant VM as MainViewModel
    participant R as TelemetryRepository
    participant S as ShizukuBridge (L2)
    participant C as SystemCollector (L1)

    loop 每 1.5s（未暂停）
        VM->>R: sampleOnce()
        R->>S: getStatus() (先检测 pingBinder)
        alt Shizuku 已授权 (GRANTED)
            R->>S: readTotalCpuPercent / readProcesses / readPorts(/proc/net)
            R->>S: readRunningServices / readWakeLocks / readFrozenApps (每 4.5s)
            R->>C: collectMemory / Network / Battery / Storage
            R-->>VM: TelemetrySnapshot (mode = L2_SHIZUKU)
        else 未安装 / 未启动 / 未授权
            R->>C: collectCpu / Memory / Network / Battery / Storage / SelfProcess
            R->>S: readFrozenApps(false) (FLAG_SUSPENDED 公开标志)
            R-->>VM: TelemetrySnapshot (mode = L1_STANDARD)
        end
    end
```

### 1.3 后台治理与安全管控流

```mermaid
flowchart LR
    Tab["治理 Tab"] --> Sub{"子视图"}
    Sub -- "常驻服务" --> Svc["dumpsys activity services<br/>按应用聚合 + FG 标记"]
    Sub -- "唤醒锁" --> WL["dumpsys power<br/>高亮 PARTIAL_WAKE_LOCK"]
    Sub -- "已冻结" --> Frz["FLAG_SUSPENDED + pm list packages -d"]
    Svc --> Ops["限后台 (appops) / 冻结 (pm suspend) / 强停 (am force-stop)"]
    WL --> Ops
    Frz --> Restore["解冻 / 启用"]
```

---

## 二、 项目目录与模块结构

```text
<project-root>/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml         # AGP 8.11.2 / Kotlin 2.2.10 / Compose BOM 2025.10.01 / Shizuku 13.1.5
├── LICENSE                           # MIT
├── README.md / README.zh-CN.md
├── docs/
│   ├── ARCHITECTURE_NOTES.md         # ADR-001 ~ ADR-004
│   └── PROJECT_GUIDE.md              # 本手册
└── app/src/main/java/com/nexopulse/android/
    ├── NexoPulseApp.kt               # Application 全局仓库初始化
    ├── MainActivity.kt               # Edge-to-Edge + Sticky Binder 监听 + onResume 即时刷新
    ├── data/
    │   ├── model/TelemetryModels.kt  # 全量数据模型（含 GovernanceSnapshot / ShizukuDiagInfo）
    │   ├── collector/SystemCollector.kt  # L1 公开 API 采集
    │   ├── shizuku/ShizukuBridge.kt      # L2 Shizuku 桥接与治理命令
    │   └── TelemetryRepository.kt        # 自动切换与降级调度
    ├── overlay/MiniHudService.kt     # 可拖拽悬浮微窗前台服务
    ├── viewmodel/MainViewModel.kt    # 状态管理、筛选排序、治理操作与 Toast 回执
    └── ui/
        ├── theme/NexoTheme.kt        # Midnight Aurora / Daylight Paper 双主题
        ├── components/               # Sparkline / CoreBar / SegmentedBar / ProcessDetailSheet
        ├── screens/                  # Overview / Processes / Governance / Network / Device
        └── NexoPulseRoot.kt          # 方案 A 顶栏 + 5 项底栏 + 抽屉壳层
```

---

## 三、 启动、配置与构建方式

- **JDK**: `17+`（推荐 JDK 21）
- **Android SDK**: `<ANDROID_SDK>`（`compileSdk 36`、`build-tools;36.0.0`）

```bash
cd <project-root>
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.nexopulse.android/.MainActivity
```

---

## 四、 核心代码索引

| 模块/文件 | 职责 | 关键权限 / API |
| :--- | :--- | :--- |
| `SystemCollector.kt` | RAM、ZRAM、电池功率/温度、热等级、网速、存储、自身 PSS、UsageStats | `ActivityManager` / `BatteryManager` / `TrafficStats` / `StatFs` |
| `ShizukuBridge.kt` | 状态探测、诊断明细、`ps` / `top` / `/proc/net` 端口 / 服务 / WakeLock / 强停 / 冻结 / 限后台 | `dev.rikka.shizuku:api:13.1.5` |
| `GovernanceScreen.kt` | 常驻服务、唤醒锁、已冻结清单及一键管控 | Jetpack Compose |
| `NetworkScreen.kt` | 实时上下行波形、Wi-Fi/VPN 详情、可折叠精简端口列表 | Jetpack Compose |
| `MiniHudService.kt` | 置顶可拖拽悬浮微窗实时显示 `CPU / RAM / TMP / ↓速率` | `SYSTEM_ALERT_WINDOW` + `FOREGROUND_SERVICE_SPECIAL_USE` |

---

## 五、 分阶段代码阅读学习路线

1. **契约层**：`TelemetryModels.kt` → 理清 L1/L2 边界与治理模型。
2. **采集与桥接层**：`SystemCollector.kt` → `ShizukuBridge.kt` → `TelemetryRepository.kt`。
3. **主题与组件层**：`NexoTheme.kt` → `CommonComponents.kt` → `ProcessDetailSheet.kt`。
4. **状态与页面层**：`MainViewModel.kt` → `NexoPulseRoot.kt` → `ui/screens/*.kt`。
5. **系统集成层**：`MainActivity.kt`（Sticky Binder + Edge-to-Edge）→ `MiniHudService.kt`。
