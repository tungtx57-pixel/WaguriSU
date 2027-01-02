#include <linux/compiler.h>
#include <linux/cred.h>
#include <linux/dcache.h>
#include <linux/err.h>
#include <linux/fs.h>
#include <linux/gfp.h>
#include <linux/init.h>
#include <linux/kernel.h>
#include <linux/mm.h>
#include <linux/mutex.h>
#include <linux/path.h>
#include <linux/printk.h>
#include <linux/rcupdate.h>
#include <linux/string.h>
#include <linux/types.h>

#include "feature/pkgdata_hide.h"
#include "infra/symbol_resolver.h"
#include "hook/lsm_hook.h"
#include "manager/manager_identity.h"
#include "policy/allowlist.h"
#include "policy/feature.h"
#include "klog.h" // IWYU pragma: keep

/*
 * Package data hiding.
 *
 * Blocks non-root-granted app/isolated processes from opening the data
 * directories of apps that are granted root (allow_su). Covered paths:
 *   /data/user/<n>/<pkg>[/...]
 *   /data/user_de/<n>/<pkg>[/...]
 *   /data/data/<pkg>[/...]       (resolves to /data/user/<n>/<pkg> normally)
 *   .../Android/data/<pkg>[/...] (covers /storage/emulated, /mnt/user, ...)
 *
 * Implemented as an LSM file_open hook on selinux_file_open. We let the
 * original SELinux check run for allowed cases, and short-circuit with
 * -EACCES when the current task is not root-granted and the opened file
 * belongs to a root-granted package's data directory.
 */

/* AID_MEDIA_RW — legacy sdcardfs presents emulated storage owned by this uid. */
#define KSU_PKGDATA_MEDIA_RW_UID 1023

typedef int (*ksu_file_open_fn)(struct file *file);

static DEFINE_MUTEX(ksu_pkgdata_hide_mutex);
static bool ksu_pkgdata_hide_enabled __read_mostly = false;
static bool ksu_pkgdata_hide_running __read_mostly = false;

static int __nocfi ksu_pkgdata_file_open(struct file *file);

static struct ksu_lsm_hook pkgdata_file_open_hook =
    KSU_LSM_HOOK_INIT(file_open, "selinux_file_open", ksu_pkgdata_file_open, 0);

/* Package-name characters: [A-Za-z0-9_.], terminated by '\0', '/' or ' '. */
static bool ksu_pkgdata_copy_component(const char *src, char *pkg, size_t pkg_size)
{
    size_t len = 0;
    const char *p = src;

    if (!src || !pkg_size)
        return false;

    while ((*p >= 'A' && *p <= 'Z') || (*p >= 'a' && *p <= 'z') || (*p >= '0' && *p <= '9') || *p == '.' ||
           *p == '_') {
        if (len + 1 >= pkg_size)
            return false;
        pkg[len++] = *p++;
    }

    if (len == 0)
        return false;

    if (*p != '\0' && *p != '/' && *p != ' ')
        return false;

    pkg[len] = '\0';
    return true;
}

static bool ksu_pkgdata_extract_pkg(const char *path, char *pkg, size_t pkg_size)
{
    const char *p = path;
    const char *start = NULL;

    if (!path || *path != '/')
        return false;

    if (strncmp(p, "/data/user/", 11) == 0) {
        p += 11;
        if (*p < '0' || *p > '9')
            return false;
        while (*p >= '0' && *p <= '9')
            p++;
        if (*p != '/')
            return false;
        start = p + 1;
    } else if (strncmp(p, "/data/user_de/", 14) == 0) {
        p += 14;
        if (*p < '0' || *p > '9')
            return false;
        while (*p >= '0' && *p <= '9')
            p++;
        if (*p != '/')
            return false;
        start = p + 1;
    } else if (strncmp(p, "/data/data/", 11) == 0) {
        start = p + 11;
    } else {
        const char *ad = strstr(p, "/Android/data/");
        if (!ad)
            return false;
        start = ad + 14;
    }

    return ksu_pkgdata_copy_component(start, pkg, pkg_size);
}

static int __nocfi ksu_pkgdata_file_open(struct file *file)
{
    ksu_file_open_fn orig = (ksu_file_open_fn)pkgdata_file_open_hook.original;
    struct inode *inode;
    char *buf, *path;
    char pkg[KSU_MAX_PACKAGE_NAME];
    uid_t uid;
    bool blocked = false;

    if (likely(!READ_ONCE(ksu_pkgdata_hide_enabled)))
        return orig(file);

    uid = current_uid().val;
    if (uid == 0 || is_uid_manager(uid))
        return orig(file);
    if (!is_appuid(uid) && !is_isolated_process(uid))
        return orig(file);
    /* Root-granted apps keep access to their own and other root apps' data. */
    if (ksu_is_uid_granted_root(uid))
        return orig(file);

    /*
     * Fast path: a file owned by a non-root app itself cannot belong to a
     * root-granted package's data directory. Avoids d_path() on self-opens.
     */
    inode = file_inode(file);
    if (!inode)
        return orig(file);
    if (inode->i_uid.val == uid)
        return orig(file);
    /*
     * Second fast path: content of an app data directory is owned by an app
     * uid (media_rw too on legacy sdcardfs). Anything else (/system, /data/app,
     * /data/misc, root-created files) cannot live in a protected tree, so skip
     * the d_path() walk.
     */
    if (!is_appuid(inode->i_uid.val) && inode->i_uid.val != KSU_PKGDATA_MEDIA_RW_UID)
        return orig(file);

    buf = (char *)__get_free_page(GFP_KERNEL);
    if (!buf)
        return orig(file);

    path = d_path(&file->f_path, buf, PAGE_SIZE);
    if (!IS_ERR(path) && ksu_pkgdata_extract_pkg(path, pkg, sizeof(pkg)) &&
        ksu_is_root_granted_package(pkg))
        blocked = true;

    free_page((unsigned long)buf);

    if (blocked) {
        pr_info_ratelimited("pkgdata_hide: deny uid %u access to %s\n", uid, pkg);
        return -EACCES;
    }

    return orig(file);
}

static int ksu_pkgdata_hide_enable(void)
{
    int ret;

    /* Resolve before publishing the hook so the first caller sees a valid original. */
    pkgdata_file_open_hook.original = ksu_resolve_symbol_for_functable_hook("selinux_file_open");
    if (!pkgdata_file_open_hook.original) {
        pr_err("pkgdata_hide: failed to resolve selinux_file_open\n");
        return -ENOENT;
    }

    ret = ksu_lsm_hook(&pkgdata_file_open_hook);
    if (ret) {
        pr_err("pkgdata_hide: failed to hook file_open: %d\n", ret);
        pkgdata_file_open_hook.original = NULL;
        return ret;
    }

    pr_info("pkgdata_hide: file_open hook installed\n");
    return 0;
}

static void ksu_pkgdata_hide_disable(void)
{
    ksu_lsm_unhook(&pkgdata_file_open_hook);
    pr_info("pkgdata_hide: file_open hook removed\n");
}

static int pkgdata_hide_feature_get(u64 *value)
{
    *value = READ_ONCE(ksu_pkgdata_hide_enabled) ? 1 : 0;
    return 0;
}

static int pkgdata_hide_feature_set(u64 value)
{
    bool enable = value != 0;
    int ret = 0;

    pr_info("pkgdata_hide: set to %d\n", enable);
    mutex_lock(&ksu_pkgdata_hide_mutex);
    if (enable) {
        if (!ksu_pkgdata_hide_running) {
            ret = ksu_pkgdata_hide_enable();
            if (!ret)
                ksu_pkgdata_hide_running = true;
        }
        if (!ret)
            WRITE_ONCE(ksu_pkgdata_hide_enabled, true);
    } else {
        WRITE_ONCE(ksu_pkgdata_hide_enabled, false);
        if (ksu_pkgdata_hide_running) {
            ksu_pkgdata_hide_disable();
            ksu_pkgdata_hide_running = false;
        }
    }
    mutex_unlock(&ksu_pkgdata_hide_mutex);
    return ret;
}

static const struct ksu_feature_handler pkgdata_hide_handler = {
    .feature_id = KSU_FEATURE_PKGDATA_HIDE,
    .name = "pkgdata_hide",
    .get_handler = pkgdata_hide_feature_get,
    .set_handler = pkgdata_hide_feature_set,
};

void __init ksu_pkgdata_hide_init(void)
{
    if (ksu_register_feature_handler(&pkgdata_hide_handler))
        pr_err("Failed to register pkgdata_hide feature handler\n");
}

void __exit ksu_pkgdata_hide_exit(void)
{
    mutex_lock(&ksu_pkgdata_hide_mutex);
    WRITE_ONCE(ksu_pkgdata_hide_enabled, false);
    if (ksu_pkgdata_hide_running) {
        ksu_pkgdata_hide_disable();
        ksu_pkgdata_hide_running = false;
    }
    mutex_unlock(&ksu_pkgdata_hide_mutex);
    ksu_unregister_feature_handler(KSU_FEATURE_PKGDATA_HIDE);
}
