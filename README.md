# NexoPulse

English | [简体中文](./README.zh-CN.md)

A matte, lightweight, native Android task manager & background governance monitor built with **Kotlin + Jetpack Compose (Material 3) + Shizuku**.

Designed with the same restrained matte visual language as the Nexo family (**NexoGrip** & **NexoSpeed** shared palettes: **Slate Teal**, **Sage Charcoal**, **Warm Clay**, and **Mono Paper**), tabular monospace metrics, fixed-height rows, and zero fake data.

<p align="center">
  <img src="./docs/screenshots/overview-dark.png" width="240" alt="Slate Teal Dark" />
  &nbsp;&nbsp;
  <img src="./docs/screenshots/overview-light.png" width="240" alt="Mono Paper Light" />
</p>

## Highlights

- **Progressive 2-Tier Permission Model (Honest & Safe)**
  - **L1 Standard (No Root / No Shizuku)**: Real RAM / ZRAM, storage & external volumes, live network throughput & Wi-Fi/VPN details, battery temperature/power/health, thermal throttling status, refresh rate, hardware info, self process `meminfo`, and frozen app visibility.
  - **L2 Shizuku (Rootless via Wireless Debugging)**: Full `ps -A` process list (CPU/RAM/Name sort), `dumpsys meminfo` breakdown, **Governance** (running services, `PARTIAL_WAKE_LOCK` drain culprits, one-tap background restrict / freeze / force-stop / unfreeze), and collapsible `/proc/net` port lookup mapped to real app names.
- **Floating Mini HUD**: Draggable matte overlay displaying live `CPU / RAM / Temp / Downlink`.
- **4 Matte Nexo Family Themes**: Instant toggle between **Slate Teal** (Dark) and **Mono Paper** (Light) from the top bar, plus **Sage Charcoal** and **Warm Clay** in the Device tab — all synced with the dynamic logo and Edge-to-Edge system bars.

## Download

Grab the latest signed Release APK from [**GitHub Releases**](https://github.com/kiorffen/nexopulse/releases).

## Build from Source

Requirements: JDK 17+, Android SDK (`compileSdk 36`, `buildTools 36.0.0`).

```bash
git clone https://github.com/kiorffen/nexopulse.git
cd nexopulse
./gradlew assembleDebug
```

For signed Release builds, supply your own keystore via `keystore.properties` (gitignored) or environment variables:

```bash
export NEXOPULSE_STORE_FILE=/path/to/release.jks
export NEXOPULSE_STORE_PASSWORD=***
export NEXOPULSE_KEY_ALIAS=***
export NEXOPULSE_KEY_PASSWORD=***
./gradlew assembleRelease
```

## Documentation

- [Architecture Decision Records](./docs/ARCHITECTURE_NOTES.md)
- [Project Guide & Code Reading Roadmap](./docs/PROJECT_GUIDE.md)

## License

[MIT](./LICENSE)
