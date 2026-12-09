pub mod magica;

use std::{process::Command, time::Instant};

use anyhow::{Context, Result};
use log::{info, warn};
use rustix::cstr;

use crate::{
    android::{
        dynamic_manager, init_event,
        module::{ScriptWait, handle_updated_modules, metamodule, prune_modules},
        restorecon, utils,
    },
    assets, defs,
};

fn dump_process_info(label: &str) {
    use rustix::process::{getgid, getgroups, getpid, getuid};

    let pid = getpid().as_raw_nonzero();
    let uid = getuid().as_raw();
    let gid = getgid().as_raw();
    let groups: Vec<String> = getgroups()
        .unwrap_or_default()
        .iter()
        .map(|g| g.as_raw().to_string())
        .collect();
    let selinux = std::fs::read_to_string("/proc/self/attr/current")
        .unwrap_or_else(|_| "unknown".to_string());
    let seccomp = std::fs::read_to_string("/proc/self/status")
        .ok()
        .and_then(|s| {
            s.lines()
                .find(|l| l.starts_with("Seccomp:"))
                .map(|l| l.trim().to_string())
        })
        .unwrap_or_else(|| "unknown".to_string());

    info!(
        "[{label}] pid={pid}, uid={uid}, gid={gid}, groups=[{}], selinux={}, {seccomp}",
        groups.join(","),
        selinux.trim(),
    );
}

/// Move the contents of a real legacy directory into the private one, then drop
/// the legacy directory so no stock path name remains on disk.
fn migrate_dir(legacy: &str, private: &str) {
    let Ok(meta) = std::fs::symlink_metadata(legacy) else {
        return;
    };
    if meta.file_type().is_symlink() || !meta.is_dir() {
        return;
    }
    let _ = std::fs::create_dir_all(private);
    if let Ok(entries) = std::fs::read_dir(legacy) {
        for entry in entries.flatten() {
            let target = std::path::Path::new(private).join(entry.file_name());
            if target.exists() {
                continue;
            }
            if let Err(e) = std::fs::rename(entry.path(), &target) {
                warn!("legacy {} migrate failed: {e}", entry.path().display());
            }
        }
    }
    if std::fs::remove_dir(legacy).is_err() {
        let _ = std::fs::remove_dir_all(legacy);
    }
}

/// Detectors scan for the stock KernelSU/Magisk names, so those names must not
/// exist on disk. Migrate any real legacy directory into the private one, then
/// delete every legacy name (real dir or leftover symlink). Modules use the
/// private paths (/data/adb/pmods, /data/adb/.dusk) directly.
fn remove_legacy_paths() {
    for (legacy, private) in [
        ("/data/adb/modules", "/data/adb/pmods"),
        ("/data/adb/modules_update", "/data/adb/pmods_update"),
        ("/data/adb/ksu", "/data/adb/dusk"),
        ("/data/adb/ksud", "/data/adb/.dusk"),
    ] {
        migrate_dir(legacy, private);
        if let Ok(meta) = std::fs::symlink_metadata(legacy) {
            if meta.file_type().is_symlink() || meta.is_file() {
                let _ = std::fs::remove_file(legacy);
            } else if meta.is_dir() {
                let _ = std::fs::remove_dir_all(legacy);
            }
        }
    }
}

pub fn run(package_name: &String, kmi: Option<String>, allow_shell: bool) -> Result<()> {
    utils::daemonize(false)?;
    info!("late-load command triggered!");
    dump_process_info("late-load start");

    // 1. Check if KernelSU is already loaded
    if ksuinit::has_kernelsu() {
        info!("KernelSU already loaded, skip loading ko");
    } else {
        // 2. Detect current KMI version
        let kmi = kmi.map_or_else(
            || crate::boot_patch::get_current_kmi().context("Failed to detect current KMI version"),
            Ok,
        )?;
        info!("Detected KMI: {kmi}");

        // 3. Get kernelsu.ko from embedded assets
        let ko_name = format!("{kmi}_kernelsu.ko");
        let ko_data = assets::get_asset(&ko_name)
            .with_context(|| format!("Failed to get {ko_name} from assets"))?;

        // 4. Load kernelsu.ko from memory with manual relocation
        info!("Loading kernelsu.ko for KMI {kmi}...");
        // bundled flag is meaningless in jailbreak mode since we can't flash boot to update it.
        let params = if allow_shell {
            cstr!("allow_shell=1")
        } else {
            cstr!("")
        };
        ksuinit::load_module(&ko_data, params).context("Failed to load kernelsu.ko")?;
        info!("kernelsu.ko loaded successfully!");
        dump_process_info("after load_module");
    }

    // We need to reset stdin/stdout/stderr; otherwise, sending file descriptors via cmd transactions
    // will be blocked by SELinux because its fsec->sid is still u:r:su:s0 instead of u:r:dusk:s0.
    utils::reset_std()?;

    utils::umask(0);

    if let Err(e) = crate::android::module::module_config::clear_all_temp_configs() {
        warn!("clear temp configs failed: {e}");
    }

    utils::install(None, None).context("Failed to install ksud")?;

    crate::android::hot_install::clean_trash();

    // Stock path names (/data/adb/modules, /data/adb/ksu, /data/adb/ksud) are
    // scanned by root detectors, so migrate any legacy data and delete them.
    remove_legacy_paths();

    // 5. Handle module updates
    if let Err(e) = handle_updated_modules() {
        warn!("handle updated modules failed: {e}");
    }

    if let Err(e) = prune_modules() {
        warn!("prune modules failed: {e}");
    }

    if let Err(e) = restorecon::restorecon() {
        warn!("restorecon failed: {e}");
    }

    // 6. Load SELinux rules
    if crate::android::module::load_sepolicy_rule().is_err() {
        warn!("load sepolicy.rule failed");
    }

    if let Err(e) = crate::android::profile::apply_sepolies() {
        warn!("apply root profile sepolicy failed: {e}");
    }

    // 7. Initialize features
    crate::android::feature::init_forced_features();
    if let Err(e) = crate::android::feature::init_features() {
        warn!("init features failed: {e}");
    }

    // 8. Execute late-load stage scripts with a shared boot deadline
    let wait = ScriptWait::Until(Instant::now() + defs::BOOT_STAGE_TIMEOUT);
    init_event::run_stage("late-load", wait);

    // 9. Load system.prop
    if let Err(e) = crate::android::module::load_system_prop() {
        warn!("load system.prop failed: {e}");
    }

    // 10. Execute metamodule mount script (OverlayFS)
    if let Err(e) = metamodule::exec_mount_script(defs::MODULE_DIR) {
        warn!("execute metamodule mount failed: {e}");
    }
    // 11. Execute dynamic manager booted load
    if let Err(e) = dynamic_manager::booted_load() {
        warn!("set dynamic manager failed: {e}");
    }

    // 12. Execute post-mount stage scripts (blocking)
    init_event::run_stage("post-mount", wait);

    // 13. Execute service stage scripts (non-blocking)
    init_event::run_stage("service", ScriptWait::NoWait);

    // 14. Execute boot-completed stage scripts (non-blocking)
    init_event::run_stage("boot-completed", ScriptWait::NoWait);

    // 15. Restart Manager so it gets a fresh ksu fd from the newly loaded kernel module
    info!("Restarting KernelSU Manager {package_name}...");
    let _ = Command::new("am")
        .args(["force-stop", package_name])
        .status();
    let _ = Command::new("am")
        .args(["start", "-n", &format!("{package_name}/.ui.MainActivity")])
        .status();

    Ok(())
}
