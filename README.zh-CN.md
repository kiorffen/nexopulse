# NexoPulse

[English](./README.md) | 简体中文

一款基于 **Kotlin + Jetpack Compose (Material 3) + Shizuku** 的原生轻量安卓任务管理器与后台治理工具。

延续 Nexo 家族（**NexoGrip / NexoSpeed**）同源的工业哑光低饱和色板，内置 **石板青（默认暗黑）**、**炭墨松绿**、**暖陶灰黑** 与 **浅岩极简（默认白色）** 4 套主题、动态变色双色脉冲 Logo、等宽对齐数字（`tnum`）、固定行高防抖动，**零伪造数据**。

<p align="center">
  <img src="./docs/screenshots/overview-dark.png" width="240" alt="石板青暗黑主题" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/overview-light.png" width="240" alt="浅岩极简白色主题" />
</p>

## 核心特性

- **L1 / L2 渐进式权限架构（透明真实）**
  - **L1 标准模式（免 Root / 免授权，开箱即用）**：内存 RAM / ZRAM、存储与外接卷、实时上下行网速波形与 Wi-Fi / VPN 详情、电池温度 / 瞬时功率 / 健康度、热节流等级、刷新率、硬件信息、自身进程 `meminfo` 分层及已冻结清单。
  - **L2 Shizuku 增强模式（免 Root，无线调试激活）**：解锁全机 `ps -A` 进程列表（支持 CPU / 内存 / 名称正倒排）、`dumpsys meminfo` 四层内存剖析、**后台治理**（常驻服务聚合、息屏唤醒锁 `PARTIAL_WAKE_LOCK` 排查、一键限后台 / 冻结 / 强停 / 解冻），以及折叠收纳在「网络」页的 `/proc/net` 真实应用名端口列表。
- **可拖拽悬浮微窗 HUD**：实时显示 `CPU / RAM / TMP / ↓速率`。
- **4 套 Nexo 家族哑光主题**：顶栏一键切换当前暗黑主题与 **浅岩极简**，「设备」页提供 2×2 色卡（**石板青 / 炭墨松绿 / 暖陶灰黑 / 浅岩极简**），动态同步 Logo、悬浮窗与 Edge-to-Edge 系统栏。

## 下载安装

前往 [**GitHub Releases**](https://github.com/kiorffen/nexopulse/releases) 下载最新签名 Release APK（开启 R8 混淆瘦身）。

## 使用 Shizuku 解锁完整能力

1. 安装并启动 **Shizuku**（通过系统「无线调试」免 Root 激活）。
2. 打开 NexoPulse，点击顶栏 `L1 标准` 微胶囊即可完成授权切换至 `Shizuku` 模式。
3. 如授权异常，可在「设备」页查看实时诊断明细（Binder 状态、Shizuku 版本、UID、最近错误）。

## 从源码构建

依赖：JDK 17+、Android SDK（`compileSdk 36`、`buildTools 36.0.0`）。

```bash
git clone https://github.com/kiorffen/nexopulse.git
cd nexopulse
./gradlew assembleDebug
```

如需构建签名 Release APK，可通过未入库的 `keystore.properties` 或环境变量注入签名信息（严禁硬编码密码）：

```bash
export NEXOPULSE_STORE_FILE=/path/to/release.jks
export NEXOPULSE_STORE_PASSWORD=***
export NEXOPULSE_KEY_ALIAS=***
export NEXOPULSE_KEY_PASSWORD=***
./gradlew assembleRelease
```

## 文档

- [架构与设计决策记录](./docs/ARCHITECTURE_NOTES.md)
- [项目开发与源码阅读手册](./docs/PROJECT_GUIDE.md)

## 开源协议

[MIT](./LICENSE)
