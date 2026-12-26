# Private Build Notes

Fully privatized SU build: the public branding, package name and upstream
signing key have been replaced so the build is private and self-contained.

## Identity

| Item | Value |
|------|-------|
| App display name | `Flowers` |
| applicationId (installed package) | `com.acme.nimbus` |
| Java / JNI / namespace package | `com.acme.nimbus` |
| JNI native library | `libnimbus.so` (CMake target `nimbus`) |
| Embedded daemon library in APK | `libnimbusd.so` |
| Manager version name | `1.0.0` (pinned, not git describe) |
| Manager version code | `30000 + git commit count` |
| ksud default package name | `com.acme.nimbus` |
| ksud version name | `1.0.0` (pinned) |
| Kernel trusted manager cert | `EXPECTED_SIZE_FLOWERS` / `EXPECTED_HASH_FLOWERS` in `kernel/manager/manager_sign.h` |
| GitHub repo (update check / setup) | `12rafayet34/BakaSU` |
| Private data root | `/data/.dusk` (nothing is stored in `/data/adb` any more) |
| Daemon (private ksud) | `/data/.dusk/.dusk` |
| Working dir | `/data/.dusk/dusk` |
| Module dirs | `/data/.dusk/pmods` + `/data/.dusk/pmods_update` |
| adb root helper lib | `libadbrt.so` (CMake target `adbrt`) |
| SELinux domain / file type | `u:r:dusk:s0` / `u:object_r:dusk_file:s0` |
| `/data/adb` | left clean (stock); old installs are migrated out of it on late-load |

Override at build time without editing code:

```
./gradlew assembleRelease -PKSU_PACKAGE_NAME=com.acme.custom -PKSU_NAME=Custom
```

## Signing key

Keystore: `manager/signing/nimbus.jks` (git-ignored).

- alias: `nimbus`
- store password: `017947`
- key password: `017947`
- full values (base64 for GitHub Actions, cert hash): `manager/signing/key-details.txt`

The kernel only trusts this key (`kernel/manager/apk_sign.c`), so the manager
APK MUST be signed with it.

### Local build

```sh
cd manager
cat >> gradle.properties <<'EOF'
KEYSTORE_FILE=signing/nimbus.jks
KEYSTORE_PASSWORD=017947
KEY_ALIAS=nimbus
KEY_PASSWORD=017947
EOF
./gradlew assembleRelease
```

### GitHub Actions secrets

- `KEYSTORE` = base64 of `manager/signing/nimbus.jks`
- `KEYSTORE_PASSWORD` = `017947`
- `KEY_ALIAS` = `nimbus`
- `KEY_PASSWORD` = `017947`

## SuSFS

Already fully integrated (no work needed):

- Kernel: `CONFIG_KSU_SUSFS` in `kernel/Kconfig`, inline hook in `kernel/Kbuild`,
  `kernel/feature/selinux_hide/selinux_hide_susfs.c`.
- Userspace: `userspace/ksud/src/android/susfs/**`.
- Manager UI: `manager/app/src/main/java/com/acme/nimbus/ui/screen/susfs/**`.

## Repo references

The update checker and kernel setup point to `12rafayet34/BakaSU`. If you rename the
GitHub repo again, update:

- `manager/.../data/update/ManagerUpdateRepository.kt` (`REPOSITORY`)
- `kernel/setup.sh`
