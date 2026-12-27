# WaguriSU

<img align="right" src="docs/wagurisu-logo.png" width="180px" alt="WaguriSU logo">

**English** | [Tiếng Việt](docs/vi/README.md) | [简体中文](docs/zh/README.md)

A kernel-based root solution for Android, forked from **SukiSU-Nova** (evolved from [`tiann/KernelSU`](https://github.com/tiann/KernelSU)) with a custom **WaguriSU** identity, a dedicated **MIUIX (Kaorios)** glass UI mode, landscape optimization, Telegram avatar fetching, and native GitHub Actions CI/CD.

[![Latest Release](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?label=Release&logo=github)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
[![CI Build](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?include_prereleases&label=CI%20Build&logo=githubactions)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)
[![CI Status](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml/badge.svg)](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml)
[![License: GPL 3.0 or later](https://img.shields.io/badge/License-GPL%203.0%20or%20later-orange.svg?logo=gnu)](./LICENSE)

---

## Features

1. **Kernel-based `su` & permission management** with [App Profile](https://github.com/tiann/KernelSU) sandboxing to isolate root access per app.
2. **KPM (KernelPatch Module) support** when built with `CONFIG_KPM=y`.
3. **Built-in Zygisk (`NyaZygisk`)** — no separate Zygisk module required; runtime status is displayed right on the home screen.
4. **Built-in SUSFS & Kernel Extension Center** — manage root hiding, CPU/vvar spoofing, AVC log spoofing, version spoofing, and mount view hiding in one place.
5. **Theme Store** — browse, install, and submit themes with multi-source mirrors and automatic anonymous guest-credential recovery.
6. **Three Distinct UI Modes**:
   - **MIUIX (Kaorios)** — dedicated Kaorios-inspired frosted glass UI with a custom floating glass bottom dock (`KaoriosGlassDock`), Bento home dashboard, lag-optimized landscape `GlassNavigationRail` (collapsed floating pill on `640–899dp`, expanded sidebar on `>= 900dp`), and seamless top-bar progressive blur.
   - **MIUIX** — original SukiSU-Nova Miuix UI preserved independently.
   - **Material 3 Expressive** — modern MD3E interface.
7. **Telegram Avatar Fetcher** — fetch and apply your custom avatar directly from a Telegram username (no API key required).
8. **Native GitHub Actions CI & Updater** — built-in updater backed by GitHub Releases (`v3.0.1` stable and `manager-ci` rolling pre-release), plus automated Telegram APK delivery.

## Package Information

| Channel | App Name | Package Name |
| --- | --- | --- |
| Release / `main` | `WaguriSU` | `tungtx0507.wagurisu` |
| Pull Request test | `WaguriSU PR` | `tungtx0507.wagurisu.pr` |

## Compatibility

- **GKI 2.0 devices** (`5.10+` through `android17-6.18-kg5` / `android17-6.18-kg6`): LKM mode recommended.
- **Non-GKI / older kernels** (`4.14+`, or `3.4–3.18` with backports): supported via manual kernel compilation.
- **Architectures**: `arm64-v8a`, `armeabi-v7a (bare)`, `x86_64`, `riscv64`.
- **Note**: WaguriSU evolves independently from upstream `tiann/KernelSU` and `SukiSU-Nova`; compatibility reflects builds and testing in this repository.

## Kernel Compatibility Status

| Scenario | Method | Notes |
| --- | --- | --- |
| GKI devices (kernel `5.10+`) | LKM mode recommended | Prebuilt LKMs attached to every release |
| Non-GKI / older kernels (`4.14+`) | Compile kernel manually | Integrate `kernel/` into your device kernel tree |
| KPM features | Requires `CONFIG_KPM=y` | See [KPM Support](#kpm-support) below |

## KPM Support

Based on [KernelPatch](https://github.com/bmax121/KernelPatch), retaining KPM module loading without duplicating KernelSU functionality:

- Basic KPM loading is available (requires `CONFIG_KPM=y`).
- Non-GKI devices additionally require `CONFIG_KALLSYMS=y` and `CONFIG_KALLSYMS_ALL=y`.
- Kernels below `4.19` need `set_memory.h` backported from `4.19`.
- Related repositories: [ShirkNeko/SukiSU_KernelPatch_patch](https://github.com/ShirkNeko/SukiSU_KernelPatch_patch) and [udochina/KPM-Build-Anywhere](https://github.com/udochina/KPM-Build-Anywhere).

## Downloads & Releases

- **Stable releases**: [GitHub Releases (`latest`)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
- **Rolling CI builds**: [Pre-release (`manager-ci`)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)

Each tagged release includes split, signed Manager APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `riscv64`), prebuilt LKM `.ko` modules, `ksud`, `ksuinit`, and `BuiltZygisk` artifacts.

## Troubleshooting

1. **KPM fails to load?** Verify `CONFIG_KPM=y` is enabled in the kernel; Non-GKI kernels also need `CONFIG_KALLSYMS=y` and `CONFIG_KALLSYMS_ALL=y`.
2. **Manager does not recognize root?** Ensure the flashed kernel/LKM version matches the installed WaguriSU Manager and that `su` is available in `PATH`.
3. **In-app updater points to an old source?** Open Settings → Update Sources and confirm the built-in **WaguriSU releases** source is selected.

## CI/CD Documentation

See [.github/CI.md](.github/CI.md) for details on the GitHub Actions build, signing, release, and Telegram delivery workflows.

## Contributing

Bug reports and feature requests are welcome via [Issues](https://github.com/tungtx57-pixel/WaguriSU/issues); contributions via [Pull Requests](https://github.com/tungtx57-pixel/WaguriSU/pulls).

## License

- All files under `kernel/` are licensed under [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html).
- All other parts of the project are licensed under [GPL-3.0-or-later](./LICENSE).

## Acknowledgements

- **SukiSU-Nova** — upstream base that WaguriSU forks from.
- [KernelSU](https://github.com/tiann/KernelSU) — original root solution.
- [/xxksu](https://github.com/backslashxx/KernelSU) — kernel compatibility reference.
- [susfs4ksu](https://gitlab.com/simonpunk/susfs4ksu) — hiding kernel patches and userspace add-on.
- [KernelPatch](https://github.com/bmax121/KernelPatch) — KPM foundation.
- **NyaZygisk** — built-in Zygisk implementation.
- [Miuix](https://github.com/compose-miuix-ui/miuix) — Compose Multiplatform MIUIX UI library.

<details>
<summary>KernelSU acknowledgements</summary>

- [kernel-assisted-superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/): inspiration for KernelSU.
- [Magisk](https://github.com/topjohnwu/Magisk): the powerful root toolbox.
- [genuine](https://github.com/brevent/genuine/): APK v2 signature verification.
- [Diamorphine](https://github.com/m0nad/Diamorphine): rootkit techniques reference.
</details>
