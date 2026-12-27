# WaguriSU CI/CD Guide

WaguriSU uses native **GitHub Actions** for building, signing, releasing, and delivering Manager APKs to Telegram. All inter-job artifacts flow through `actions/upload-artifact@v4` and `actions/download-artifact@v4`.

## Workflows

| File | Purpose |
| --- | --- |
| `ci.yml` | Runs on pushes to `main` / `dev` (filtered by code `paths`), pull requests, and `workflow_dispatch`. Builds PR-signed test APKs (`tungtx0507.wagurisu.pr`) on PRs, or production-signed rolling `manager-ci` / `manager-dev` pre-releases on branch pushes. |
| `release.yml` | Runs on `v*` tag pushes (e.g. `v3.0.1`) and `workflow_dispatch`. Builds all artifacts, signs & splits APKs, sends to Telegram, and publishes the full GitHub Release with APKs, LKMs, `ksud`, `ksuinit`, and `BuiltZygisk`. |
| `build-lkm.yml` / `ddk-lkm.yml` | Builds `kernelsu.ko` LKM modules for `aarch64` and `x86_64` across `android12-5.10` through `android17-6.18-kg5` / `android17-6.18-kg6`. |
| `ksuinit.yml` | Builds `ksuinit` for `aarch64`, `arm`, `x86_64`, and `riscv64`. |
| `builtzygisk.yml` | Builds embedded `NyaZygisk` binaries and libraries for all 4 architectures. |
| `ksud.yml` | Packages LKMs, `ksuinit`, and `BuiltZygisk` into `ksud` for all 4 targets. |
| `manager.yml` | Randomizes packaged native/entry class names, compiles the WaguriSU Manager APK with Gradle, embeds `ksud`, and repacks/signs via `repack_apk.py`. |
| `publish.yml` | Splits and signs the Manager APK per architecture (`split_apk_by_arch.py`), updates rolling `manager-ci` / `manager-dev` GitHub pre-releases on branch pushes, and posts the 4 split APKs to Telegram via `.github/scripts/upload-telegram.sh`. |

## Required Repository Secrets

Configure these under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| --- | --- |
| `KEYSTORE` | Base64-encoded release signing keystore (`.jks`) |
| `KEY_ALIAS` | Key alias inside `KEYSTORE` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |
| `BOT_TOKEN` | Telegram Bot API token for APK delivery |
| `CHAT_ID` | Target Telegram chat/group ID |
| `MESSAGE_THREAD_ID` | Optional Telegram forum topic thread ID |

> Pull requests automatically generate an ephemeral throwaway keystore (`pr-key`) and build the `WaguriSU PR` (`tungtx0507.wagurisu.pr`) variant so PRs can never produce production-signed APKs.

## Releasing a New Version

1. Ensure `main` is up to date and CI is green.
2. Create and push an annotated version tag:
   ```bash
   git tag -a v3.x.y origin/main -m "WaguriSU v3.x.y"
   git push origin v3.x.y
   ```
3. `release.yml` automatically builds, signs, sends the split APKs to Telegram, and creates the GitHub Release for `v3.x.y`.
4. The Manager app's built-in updater (`UpdateSourcePlatform.GITHUB`, `tungtx57-pixel/WaguriSU`) reads `/releases/latest` for stable updates and `/releases/tags/manager-ci` for CI updates.
