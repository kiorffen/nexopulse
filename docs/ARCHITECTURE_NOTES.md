# NexoPulse Android · 架构与设计决策记录

记录项目演进中的关键架构与交互约定，保持与桌面端 Nexo 系列（NexoTerm / NexoDisk / NexoBento）的一致品味。

---

## ADR-001 · 方案 A 导航与信息架构

- **状态**：已实施（`v0.1.0`）
- **决策**：采用 **底部 5 项图标导航（总览 · 进程 · 端口 · 网络 · 设备）+ 顶栏微胶囊 + 底部详情抽屉**。
  - 顶栏仅保留：`Logo + 页标题`、`L1/L2 权限等级微胶囊`、`采样暂停/播放`、`HUD 开关`、`暗黑/白色主题切换`。
  - 进程行与端口行锁定固定行高（`60dp` / `58dp`），杜绝实时刷新时列表晃动。
  - 所有数字统一启用等宽表格数字特性（`fontFeatureSettings = "tnum"`）。

## ADR-002 · Nexo 家族 4 套哑光低饱和主题色板

- **状态**：已升级（`v0.2.1` — 1:1 同步 `NexoGrip` / `NexoSpeed` 工业哑光色板）
- **默认暗黑（石板青 `slate-teal`）**：`appBg #14181D` / `titlebarBg #181D23` / `surfaceBg #20272F` / `border #2D353E` / `accent #5EA6A0` / `green #63A682` / `amber #C99A54` / `red #C86D6D`。
- **暗黑备选**：**炭墨松绿 (`sage-charcoal`, `#6FA882`)**、**暖陶灰黑 (`warm-clay`, `#C97B5D`)**。
- **默认白色（浅岩极简 `mono-paper`）**：`appBg #F5F4F0` / `titlebarBg #ECEAE4` / `surfaceBg #FFFFFF` / `border #D6D3CB` / `accent #3E7C78` / `green #3C7E5D` / `amber #A67428` / `red #B04848`。
- 通过 `LocalNexoColors` 统一注入，持久化至 `SharedPreferences`；顶栏明暗键一键在当前暗黑主题与浅岩极简之间切换，「设备」页提供 2×2 色卡网格。

## ADR-003 · 三档渐进式权限模型（L1 / L2 / L3）

- **状态**：已实施 L1 + L2 真实桥接（`v0.1.0`），L3 Root 规划至 `v0.2`
- **背景**：Android 10+ 沙箱封锁了普通应用直接访问其他进程 `/proc/<pid>` 与 `/proc/net/tcp`。
- **决策**：
  - **L1 标准模式**：仅用公开 API（`ActivityManager`、`BatteryManager`、`PowerManager`、`TrafficStats`、`ConnectivityManager`、`StatFs`、`Debug.MemoryInfo`），开箱即用。
  - **L2 Shizuku 增强**：接入 `dev.rikka.shizuku:api:13.1.5`，免 Root 无线调试激活后执行 `top` / `ps -A` / `ss -tulnp` / `dumpsys meminfo` / `am force-stop` / `pm suspend`。
  - **降级原则**：无 Shizuku 时自动无缝回落 L1，界面如实标注可见范围并提供一键引导，绝不伪造系统进程或端口数据。

## ADR-004 · 第 3 个 Tab 由「端口」升级为「治理」

- **状态**：已实施（`v0.2.0`）
- **背景**：真机 Shizuku 实测显示，手机端随机监听端口（`:5353` / `:32481` 等）日常排查价值较低。
- **决策**：底部第 3 项升级为 **「治理」**（聚合 `dumpsys activity services` 常驻服务、`dumpsys power` WakeLock 息屏唤醒锁、`FLAG_SUSPENDED` / `pm list packages -d` 已冻结清单，提供限后台 / 冻结 / 强停 / 解冻操作）；原端口扫描切换为优先 `/proc/net` 映射真实应用名，折叠收纳至「网络」页底部。

## ADR-005 · 哑光双色脉冲折轨 Logo

- **状态**：已升级（`v0.2.1`）
- **决策**：参考 `NexoGrip` / `NexoSpeed` 家族符号语言，移除旧版高亮细网格背景，统一采用 `#1A1F24` 底板 + `#2D353E` 极细圆角内框 + **双色脉冲折轨（`#5EA6A0` + `#E6EAEE`）** + 两个 **`#5E6A77` 哑光方角锚点**。App 内部 `NexoLogoMark` 随 4 套主题实时变色。
