# WaguriSU

<img align="right" src="../wagurisu-logo.png" width="180px" alt="WaguriSU logo">

[English](../../README.md) | [Tiếng Việt](../vi/README.md) | **简体中文**

一个基于内核的 Android Root 方案，分叉自 **SukiSU-Nova**（演进自 [`tiann/KernelSU`](https://github.com/tiann/KernelSU)），采用全新的 **WaguriSU** 品牌与图标，新增独立的 **MIUIX (Kaorios)** 玻璃界面、横屏优化、Telegram 头像获取以及原生 GitHub Actions CI/CD 流程。

[![最新发行](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?label=Release&logo=github)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
[![CI 构建](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?include_prereleases&label=CI%20Build&logo=githubactions)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)
[![CI 状态](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml/badge.svg)](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml)
[![协议: GPL 3.0 or later](https://img.shields.io/badge/License-GPL%203.0%20or%20later-orange.svg?logo=gnu)](../../LICENSE)

---

## 特性

1. **基于内核的 `su` 和权限管理**，支持 App Profile 隔离应用 Root 权限。
2. **KPM（KernelPatch Module）支持**（需内核开启 `CONFIG_KPM=y`）。
3. **内置 Zygisk（NyaZygisk）** — 无需另装 Zygisk 模块，首页直接显示运行状态。
4. **内置 SUSFS 与内核扩展中心** — 集中管理 Root 隐藏、CPU/vvar 伪装、AVC 日志伪装、版本伪装与挂载视图隐藏。
5. **主题商店** — 浏览、安装、投稿主题，支持多来源镜像与匿名访客凭据自动恢复。
6. **三套独立界面模式**：
   - **MIUIX (Kaorios)** — 参考 Kaorios Toolbox 的毛玻璃界面，配备悬浮玻璃底栏（`KaoriosGlassDock`）、Bento 首页仪表盘、优化掉帧的横屏 `GlassNavigationRail`（`640–899dp` 默认顶部胶囊，`>= 900dp` 默认侧边栏）以及平滑渐进模糊顶栏。
   - **MIUIX** — 完整保留原版 SukiSU-Nova Miuix 界面。
   - **Material 3 Expressive** — 现代 MD3E 界面。
7. **Telegram 头像获取** — 直接输入 Telegram 用户名拉取并设置头像（无需 API Key）。
8. **GitHub Actions CI 与内置更新器** — 默认读取本仓库 GitHub Releases（`v3.0.1` 正式版与 `manager-ci` 滚动版），并支持自动推送 APK 至 Telegram。

## 应用包名

| 渠道 | 应用名称 | 包名 |
| --- | --- | --- |
| 正式版 / `main` | `WaguriSU` | `tungtx0507.wagurisu` |
| Pull Request 测试版 | `WaguriSU PR` | `tungtx0507.wagurisu.pr` |

## 兼容状态

- **GKI 2.0 设备**（`5.10+` 至 `android17-6.18-kg5` / `android17-6.18-kg6`）：推荐使用 LKM 模式。
- **非 GKI / 旧内核**（`4.14+`，通过反向移植可支持 `3.4–3.18`）：需手动编译内核。
- **支持架构**：`arm64-v8a`、`armeabi-v7a (bare)`、`x86_64`、`riscv64`。
- **注意**：本项目自 `SukiSU-Nova` 与 `tiann/KernelSU` 分叉后独立演进，兼容性以本仓库实测为准。

## 内核兼容性状态

| 场景 | 方式 | 说明 |
| --- | --- | --- |
| GKI 设备（内核 `5.10+`） | 推荐使用 LKM 模式 | 每次发行附带预编译 LKM |
| 非 GKI / 旧内核（`4.14+`） | 手动编译内核 | 将 `kernel/` 集成到内核源码树 |
| 需要使用 KPM 功能 | 需开启 `CONFIG_KPM=y` | 见下方「KPM 支持」 |

## KPM 支持

基于 [KernelPatch](https://github.com/bmax121/KernelPatch) 开发，移除了与 KernelSU 重复的功能，仅保留 KPM 支持：

- 基础 KPM 加载已可用（需开启 `CONFIG_KPM=y`）。
- Non-GKI 设备需额外开启 `CONFIG_KALLSYMS=y` 和 `CONFIG_KALLSYMS_ALL=y`。
- 内核低于 `4.19` 需从 `4.19` 反向移植 `set_memory.h`。
- 相关仓库：[ShirkNeko/SukiSU_KernelPatch_patch](https://github.com/ShirkNeko/SukiSU_KernelPatch_patch) 与 [udochina/KPM-Build-Anywhere](https://github.com/udochina/KPM-Build-Anywhere)。

## 下载与发行

- **稳定版**: [GitHub Releases (`latest`)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
- **滚动 CI 版**: [Pre-release (`manager-ci`)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)

每次 tag 发布均包含按 ABI 分包并签名的 Manager APK（`arm64-v8a`、`armeabi-v7a`、`x86_64`、`riscv64`）、预编译 LKM `.ko`、`ksud`、`ksuinit` 与 `BuiltZygisk` 产物。

## 故障排除

1. **KPM 加载失败？** 确认内核已开启 `CONFIG_KPM=y`；Non-GKI 设备还需开启 `CONFIG_KALLSYMS=y` 和 `CONFIG_KALLSYMS_ALL=y`。
2. **管理器无法识别 root？** 确认刷入的内核/LKM 与 WaguriSU 管理器版本匹配，并检查 `su` 是否在 `PATH` 中。
3. **更新源异常？** 前往 设置 → 更新源，确认已选择内置的 **WaguriSU 发布页**。

## CI/CD 文档

参阅 [.github/CI.md](../../.github/CI.md) 了解 GitHub Actions 构建、签名、发行与 Telegram 推送流程。

## 参与贡献

欢迎通过 [Issues](https://github.com/tungtx57-pixel/WaguriSU/issues) 反馈问题，或通过 [Pull Requests](https://github.com/tungtx57-pixel/WaguriSU/pulls) 提交改进。

## 许可证

- `kernel/` 目录下所有文件遵循 [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)。
- 其余部分遵循 [GPL-3.0-or-later](../../LICENSE)。

## 鸣谢

- **SukiSU-Nova**：WaguriSU 分叉的上游基线。
- [KernelSU](https://github.com/tiann/KernelSU)：原始项目。
- [/xxksu](https://github.com/backslashxx/KernelSU)：内核兼容性参考。
- [susfs4ksu](https://gitlab.com/simonpunk/susfs4ksu)：隐藏内核补丁与用户空间模块。
- [KernelPatch](https://github.com/bmax121/KernelPatch)：KPM 基础实现。
- **NyaZygisk**：内置 Zygisk 实现。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：Compose Miuix 界面库。
