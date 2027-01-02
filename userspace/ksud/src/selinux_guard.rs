//! SELinux enforce guard.
//!
//! A userspace watchdog that re-asserts `enforcing` whenever something flips the
//! kernel back to permissive. It exists because the common cause of a stray
//! `setenforce 0` is a root tool that asks for it once and never puts it back:
//! the tool goes away, the kernel stays permissive for the rest of the session,
//! and nothing tells the user.
//!
//! Three moving parts:
//!   * a marker file (`/data/adb/ksu/.selinux_guard`) holding the user's choice,
//!     so the guard survives a reboot without the manager running;
//!   * a daemon (`ksud selinux-guard daemon`) that polls the kernel and rewrites
//!     `1` when it reads `0`, logging every flip with the offending context;
//!   * a lock file so only one daemon survives repeated `--enable` calls.
//!
//! The daemon re-reads the marker every tick and exits when the user disables it,
//! so disable needs no signalling and no PID bookkeeping.
//!
//! Scope: this restores userspace enforcement. A root-capable process that also
//! patches the kernel, or that out-races a <1s poll window, is out of reach here.

use anyhow::{Context, Result, bail};
use log::{info, warn};
use std::fs::{self, File, OpenOptions};
use std::io::{self, ErrorKind, Write};
use std::os::fd::AsRawFd;
use std::os::unix::fs::OpenOptionsExt;
use std::os::unix::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::thread;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use crate::{assets, defs, utils};

/// Poll period. One read of a single-byte sysfs file; short enough that a flip
/// is undone before the tool that asked for it finishes its next step.
const GUARD_POLL_INTERVAL: Duration = Duration::from_millis(250);

/// How many restored flips to keep in the log before it is rotated.
const GUARD_LOG_MAX_BYTES: u64 = 256 * 1024;

const GUARD_FILE_MODE: u32 = 0o600;
const GUARD_DIR_MODE: u32 = 0o700;

const SELINUX_ENFORCE_PATH: &str = "/sys/fs/selinux/enforce";
const GUARD_LOG_NAME: &str = "selinux_guard.log";

/// Result of one restore attempt, so the caller can report what happened.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GuardRestore {
    /// The kernel was already enforcing; nothing to do.
    AlreadyEnforcing,
    /// The kernel read permissive and the write back to enforcing landed.
    Restored,
    /// The kernel read permissive and the write did not take.
    Failed,
    /// SELinux is absent or the file is unreadable.
    Unavailable,
}

fn guard_log_path() -> PathBuf {
    Path::new(defs::LOG_DIR).join(GUARD_LOG_NAME)
}

/// True when the user left the guard switched on.
pub fn is_enabled() -> bool {
    fs::read_to_string(defs::SELINUX_GUARD_CONFIG).is_ok_and(|raw| raw.trim() == "1")
}

fn set_enabled(enabled: bool) -> Result<()> {
    let path = Path::new(defs::SELINUX_GUARD_CONFIG);
    if enabled {
        ensure_private_dir(Path::new(defs::WORKING_DIR))?;
        let mut file = OpenOptions::new()
            .write(true)
            .create(true)
            .truncate(true)
            .mode(GUARD_FILE_MODE)
            .open(path)
            .with_context(|| format!("failed to open {}", path.display()))?;
        file.write_all(b"1\n")
            .with_context(|| format!("failed to write {}", path.display()))?;
    } else if path.exists() {
        fs::remove_file(path).with_context(|| format!("failed to remove {}", path.display()))?;
    }
    Ok(())
}

fn ensure_private_dir(path: &Path) -> Result<()> {
    use std::os::unix::fs::{DirBuilderExt, PermissionsExt};
    std::fs::DirBuilder::new()
        .recursive(true)
        .mode(GUARD_DIR_MODE)
        .create(path)
        .with_context(|| format!("failed to create {}", path.display()))?;
    let _ = fs::set_permissions(path, std::fs::Permissions::from_mode(GUARD_DIR_MODE));
    Ok(())
}

/// Read `/sys/fs/selinux/enforce`: `Some(1)` enforcing, `Some(0)` permissive,
/// `None` when SELinux is disabled or the node is missing.
fn read_enforce() -> Option<u8> {
    let raw = fs::read_to_string(SELINUX_ENFORCE_PATH).ok()?;
    match raw.trim() {
        "1" => Some(1),
        "0" => Some(0),
        _ => None,
    }
}

/// Write the kernel back to enforcing. Direct write first (one syscall, no fork);
/// `setenforce` as a fallback for the odd ROM that gates the sysfs write.
fn write_enforce() -> bool {
    if let Ok(mut file) = OpenOptions::new().write(true).open(SELINUX_ENFORCE_PATH)
        && file.write_all(b"1").is_ok()
    {
        return true;
    }
    Command::new(assets::BUSYBOX_PATH)
        .args(["setenforce", "1"])
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .status()
        .is_ok_and(|status| status.success())
}

/// Restore enforcing once. Does not touch the marker file.
pub fn restore_enforcing() -> GuardRestore {
    match read_enforce() {
        Some(1) => GuardRestore::AlreadyEnforcing,
        Some(0) => {
            if write_enforce() && read_enforce() == Some(1) {
                GuardRestore::Restored
            } else {
                GuardRestore::Failed
            }
        }
        _ => GuardRestore::Unavailable,
    }
}

/// The kernel records `avc: op=setenforce` with the source context when the mode
/// is changed, so the last such line names who asked for it. Best effort: the
/// ring buffer may already have wrapped, and some kernels drop the op field.
fn last_setenforce_actor() -> Option<String> {
    let output = Command::new(assets::BUSYBOX_PATH)
        .args([
            "sh",
            "-c",
            "dmesg 2>/dev/null | grep 'op=setenforce' | tail -n 1",
        ])
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .output()
        .ok()?;
    let line = String::from_utf8_lossy(&output.stdout).trim().to_string();
    if line.is_empty() { None } else { Some(line) }
}

fn rotate_log_if_needed(path: &Path) {
    if fs::metadata(path).is_ok_and(|meta| meta.len() > GUARD_LOG_MAX_BYTES) {
        let _ = fs::remove_file(path);
    }
}

fn append_log(line: &str) {
    let path = guard_log_path();
    if let Some(parent) = path.parent() {
        let _ = ensure_private_dir(parent);
    }
    rotate_log_if_needed(&path);
    let stamp = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |elapsed| elapsed.as_secs());
    if let Ok(mut file) = OpenOptions::new()
        .append(true)
        .create(true)
        .mode(GUARD_FILE_MODE)
        .open(&path)
    {
        let _ = writeln!(file, "{stamp} {line}");
    }
}

struct GuardLockGuard {
    _lock_file: File,
}

impl GuardLockGuard {
    fn acquire() -> Result<Option<Self>> {
        ensure_private_dir(Path::new(defs::WORKING_DIR))?;
        let file = OpenOptions::new()
            .read(true)
            .write(true)
            .create(true)
            .mode(GUARD_FILE_MODE)
            .open(defs::SELINUX_GUARD_LOCK_PATH)
            .with_context(|| format!("failed to open {}", defs::SELINUX_GUARD_LOCK_PATH))?;

        let ret = unsafe { libc::flock(file.as_raw_fd(), libc::LOCK_EX | libc::LOCK_NB) };
        if ret == 0 {
            return Ok(Some(Self { _lock_file: file }));
        }
        let err = io::Error::last_os_error();
        if let Some(code) = err.raw_os_error()
            && (code == libc::EWOULDBLOCK || code == libc::EAGAIN)
        {
            return Ok(None);
        }
        if err.kind() == ErrorKind::WouldBlock {
            return Ok(None);
        }
        bail!(err)
    }
}

/// The daemon body. Exits on its own when the marker file disappears, so the
/// manager's `--disable` needs no pid handling.
pub fn run_daemon() -> Result<()> {
    let Some(_lock_guard) = GuardLockGuard::acquire()? else {
        info!("selinux_guard: another daemon holds the lock, exiting");
        return Ok(());
    };

    info!("selinux_guard: watchdog started");

    let mut restores: u64 = 0;
    loop {
        if !is_enabled() {
            info!("selinux_guard: disabled by user after {restores} restore(s), exiting");
            return Ok(());
        }

        if restore_enforcing() == GuardRestore::Restored {
            restores = restores.saturating_add(1);
            let actor = last_setenforce_actor().unwrap_or_else(|| "actor unknown".to_string());
            warn!("selinux_guard: kernel flipped to permissive, restored (#{restores})");
            append_log(&format!("restore #{restores} {actor}"));
        }

        thread::sleep(GUARD_POLL_INTERVAL);
    }
}

/// Fork a detached daemon running `selinux-guard daemon`. The child execs this
/// same binary, so `create_daemon` returns in the parent only after the exec
/// chain has settled.
pub fn spawn_daemon() -> Result<()> {
    if utils::create_daemon(true)? {
        let mut command = Command::new("/proc/self/exe");
        command
            .arg("selinux-guard")
            .arg("daemon")
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .current_dir("/");

        let err = command.exec();
        log::error!("selinux_guard: failed to exec daemon: {err:#}");
        unsafe {
            libc::_exit(1);
        }
    }
    Ok(())
}

/// Switch the guard on, restore enforcing now, and make sure a daemon is alive.
pub fn enable() -> Result<()> {
    set_enabled(true)?;

    match restore_enforcing() {
        GuardRestore::Restored => {
            info!("selinux_guard: enabled, kernel was permissive and is enforcing again");
            append_log("enable: restored at activation");
        }
        GuardRestore::AlreadyEnforcing => info!("selinux_guard: enabled, kernel already enforcing"),
        GuardRestore::Failed => warn!("selinux_guard: enabled, restore write failed"),
        GuardRestore::Unavailable => warn!("selinux_guard: enabled, but SELinux is unavailable"),
    }

    spawn_daemon()
}

/// Switch the guard off. The running daemon notices the missing marker on its
/// next tick and exits; the kernel mode is left as it is.
pub fn disable() -> Result<()> {
    set_enabled(false)?;
    info!("selinux_guard: disabled");
    Ok(())
}

/// One-line status for `ksud selinux-guard status` and for the manager.
pub fn status() {
    let enabled = is_enabled();
    let enforce = match read_enforce() {
        Some(0) => "permissive",
        Some(_) => "enforcing",
        None => "unavailable",
    };
    let daemon = if Path::new(defs::SELINUX_GUARD_LOCK_PATH).exists() {
        match GuardLockGuard::acquire() {
            // We got the lock, so nobody else holds it.
            Ok(Some(_)) => "stopped",
            Ok(None) => "running",
            Err(_) => "unknown",
        }
    } else {
        "stopped"
    };
    println!("enabled: {}", u8::from(enabled));
    println!("selinux: {enforce}");
    println!("daemon: {daemon}");
}

/// Called from the post-fs-data stage: if the user left the guard on, bring the
/// daemon up this boot without waiting for the manager to be opened.
pub fn ensure_daemon_running() {
    if !is_enabled() {
        return;
    }
    if let Err(err) = spawn_daemon() {
        warn!("selinux_guard: failed to start at boot: {err:#}");
    }
}
