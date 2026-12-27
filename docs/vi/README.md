# WaguriSU

<img align="right" src="../wagurisu-logo.png" width="180px" alt="WaguriSU logo">

[English](../../README.md) | **Tiếng Việt** | [简体中文](../zh/README.md)

Giải pháp root dựa trên kernel cho Android, fork từ **SukiSU-Nova** (phát triển từ [`tiann/KernelSU`](https://github.com/tiann/KernelSU)), được tùy biến thương hiệu **WaguriSU**, bổ sung giao diện kính **MIUIX (Kaorios)** tách biệt, tối ưu màn hình ngang, tải ảnh đại diện trực tiếp từ Telegram và CI/CD hoàn toàn trên GitHub Actions.

[![Latest Release](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?label=Release&logo=github)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
[![CI Build](https://img.shields.io/github/v/release/tungtx57-pixel/WaguriSU?include_prereleases&label=CI%20Build&logo=githubactions)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)
[![CI Status](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml/badge.svg)](https://github.com/tungtx57-pixel/WaguriSU/actions/workflows/ci.yml)
[![License: GPL 3.0 or later](https://img.shields.io/badge/License-GPL%203.0%20or%20later-orange.svg?logo=gnu)](../../LICENSE)

---

## Tính năng nổi bật

1. **Quản lý quyền `su` dựa trên kernel** và cô lập quyền root theo từng ứng dụng bằng App Profile.
2. **Hỗ trợ KPM (KernelPatch Module)** khi kernel được bật `CONFIG_KPM=y`.
3. **Tích hợp sẵn Zygisk (`NyaZygisk`)** — không cần cài module Zygisk rời; hiển thị trạng thái ngay trên màn hình chính.
4. **SUSFS & Trung tâm mở rộng Kernel** — gom gọn cấu hình ẩn root, giả mạo CPU/vvar, log AVC, phiên bản và ẩn mount view.
5. **Theme Store** — duyệt, cài đặt và gửi giao diện với nhiều nguồn mirror, tự động làm mới guest credential ẩn danh khi bị thu hồi.
6. **3 chế độ giao diện độc lập**:
   - **MIUIX (Kaorios)** — giao diện kính mờ lấy cảm hứng từ Kaorios Toolbox với thanh điều hướng kính nổi (`KaoriosGlassDock`), trang chủ Bento, giao diện ngang `GlassNavigationRail` (dạng pill nổi ở `640–899dp`, sidebar mở rộng ở `>= 900dp`) đã tối ưu lag chuyển động, và progressive blur mượt dưới top bar.
   - **MIUIX** — giao diện Miuix gốc của SukiSU-Nova giữ nguyên tách biệt.
   - **Material 3 Expressive** — giao diện MD3E hiện đại.
7. **Lấy ảnh đại diện Telegram** — tải và đặt avatar trực tiếp từ username Telegram (không cần API key).
8. **CI/CD & Cập nhật qua GitHub Actions** — nguồn cập nhật tích hợp sẵn trỏ về GitHub Releases (`v3.0.1` ổn định và `manager-ci` rolling), tự động gửi APK về Telegram.

## Thông tin gói ứng dụng

| Kênh phát hành | Tên ứng dụng | Package Name |
| --- | --- | --- |
| Release / `main` | `WaguriSU` | `tungtx0507.wagurisu` |
| Bản test Pull Request | `WaguriSU PR` | `tungtx0507.wagurisu.pr` |

## Khả năng tương thích

- **Thiết bị GKI 2.0** (`5.10+` đến `android17-6.18-kg5` / `android17-6.18-kg6`): khuyến nghị dùng chế độ LKM.
- **Non-GKI / kernel cũ** (`4.14+`, hoặc `3.4–3.18` kèm backport): hỗ trợ thông qua tự biên dịch kernel.
- **Kiến trúc hỗ trợ**: `arm64-v8a`, `armeabi-v7a (bare)`, `x86_64`, `riscv64`.
- **Lưu ý**: WaguriSU phát triển độc lập từ `SukiSU-Nova` và `tiann/KernelSU`; khả năng tương thích dựa trên các bản build và kiểm thử của repo này.

## Trạng thái tương thích Kernel

| Trường hợp | Phương pháp | Ghi chú |
| --- | --- | --- |
| Thiết bị GKI (kernel `5.10+`) | Khuyến nghị LKM | File LKM build sẵn đi kèm mỗi bản phát hành |
| Non-GKI / kernel cũ (`4.14+`) | Tự compile kernel | Tích hợp thư mục `kernel/` vào source kernel |
| Cần tính năng KPM | Cần `CONFIG_KPM=y` | Xem mục [Hỗ trợ KPM](#hỗ-trợ-kpm) |

## Hỗ trợ KPM

Phát triển dựa trên [KernelPatch](https://github.com/bmax121/KernelPatch), giữ lại khả năng nạp module KPM mà không trùng lặp chức năng với KernelSU:

- Đã hỗ trợ nạp KPM cơ bản (cần `CONFIG_KPM=y`).
- Thiết bị Non-GKI cần bật thêm `CONFIG_KALLSYMS=y` và `CONFIG_KALLSYMS_ALL=y`.
- Kernel dưới `4.19` cần backport `set_memory.h` từ `4.19`.
- Kho mã liên quan: [ShirkNeko/SukiSU_KernelPatch_patch](https://github.com/ShirkNeko/SukiSU_KernelPatch_patch) và [udochina/KPM-Build-Anywhere](https://github.com/udochina/KPM-Build-Anywhere).

## Tải về & Phát hành

- **Bản ổn định (Release)**: [GitHub Releases (`latest`)](https://github.com/tungtx57-pixel/WaguriSU/releases/latest)
- **Bản build CI mới nhất**: [Pre-release (`manager-ci`)](https://github.com/tungtx57-pixel/WaguriSU/releases/tag/manager-ci)

Mỗi bản tag phát hành bao gồm APK WaguriSU đã ký tách theo từng ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `riscv64`), các file LKM `.ko`, `ksud`, `ksuinit` và `BuiltZygisk`.

## Khắc phục sự cố

1. **Không nạp được KPM?** Kiểm tra kernel đã bật `CONFIG_KPM=y`; với Non-GKI cần thêm `CONFIG_KALLSYMS=y` và `CONFIG_KALLSYMS_ALL=y`.
2. **Manager không nhận root?** Đảm bảo phiên bản kernel/LKM khớp với bản WaguriSU Manager và lệnh `su` có trong `PATH`.
3. **Không kiểm tra được cập nhật?** Vào Cài đặt → Nguồn cập nhật và đảm bảo đã chọn nguồn mặc định **Bản phát hành WaguriSU**.

## Tài liệu CI/CD

Xem [.github/CI.md](../../.github/CI.md) để biết chi tiết các workflow build, ký APK, phát hành và gửi Telegram trên GitHub Actions.

## Đóng góp

Báo lỗi và đề xuất tính năng tại [Issues](https://github.com/tungtx57-pixel/WaguriSU/issues); gửi đóng góp mã nguồn qua [Pull Requests](https://github.com/tungtx57-pixel/WaguriSU/pulls).

## Giấy phép

- Toàn bộ file trong thư mục `kernel/` sử dụng giấy phép [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html).
- Các phần còn lại sử dụng giấy phép [GPL-3.0-or-later](../../LICENSE).

## Lời cảm ơn

- **SukiSU-Nova** — mã nguồn upstream mà WaguriSU fork về.
- [KernelSU](https://github.com/tiann/KernelSU) — dự án gốc.
- [/xxksu](https://github.com/backslashxx/KernelSU) — tham khảo tương thích kernel.
- [susfs4ksu](https://gitlab.com/simonpunk/susfs4ksu) — bộ vá ẩn root cho kernel và userspace.
- [KernelPatch](https://github.com/bmax121/KernelPatch) — nền tảng KPM.
- **NyaZygisk** — Zygisk tích hợp sẵn.
- [Miuix](https://github.com/compose-miuix-ui/miuix) — thư viện giao diện MIUIX cho Compose.
