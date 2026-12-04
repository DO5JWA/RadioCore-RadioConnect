# Installation and build (Windows)

**For experimental users only.** Target hardware tested by the developer: Radtel RT-950 Pro. This guide describes the developer's existing BTF workflow, not a universally validated first-install procedure.

## Before proceeding

1. Create a full backup of your own radio, including SPI flash and factory calibration, and keep it outside this repository. Retain the matching stock firmware and a verified recovery route.
2. Charge the battery, use a suitable programming cable and identify the actual COM port.
3. Check release files, SHA256 checksums and licensing notices.
4. For a radio still running stock firmware, establish the correct backup and installation route for your hardware using the [Ferrite documentation](https://ferritefw.dev/dev/building/). A BTF alone must not be assumed to perform a first install or a full recovery. Never use another radio's backup.

## Build RadioCore

Requirements: Rust/rustup matching the included toolchain setup, ARM GNU Toolchain (`arm-none-eabi-objcopy`), Python and the other tools documented in the RadioCore project. See the [RadioCore README](../RadioCore/README.md) for dependencies.

In PowerShell, from the repository root:

```powershell
cd RadioCore
cargo fw-clippy --features tx
cargo fw --features tx
python .\tools\slowcheck.py
arm-none-eabi-objcopy -O binary .\target\thumbv7em-none-eabihf\release\ferrite .\RadioCore-0.1.3-DEV.bin
python .\tools\btf.py pack .\RadioCore-0.1.3-DEV.bin .\RadioCore-0.1.3-DEV.btf
```

Stop on any error. `slowcheck: ok` is not a full hardware or functional validation.

## BTF update of an already prepared installation

These commands reflect the developer's update procedure. Run from `RadioCore`. Substitute the path to **your own** existing backup, actual COM port and BTF location. Check the included script's options first (`python .\tools\flash.py --help`).

```powershell
python .\tools\flash.py --dry-run - .\RadioCore-0.1.3-DEV.btf --backup "C:\path\to\your\FLASH.BIN"
```

Proceed with the actual update only after verifying the dry run, backup, target radio and update prerequisites (COM10 is an example):

```powershell
python .\tools\flash.py COM10 .\RadioCore-0.1.3-DEV.btf --backup "C:\path\to\your\FLASH.BIN"
```

Do not interrupt. If it fails, do not blindly repeat flashing. After restart check the version, self-test, settings and reception. Test transmission only where authorized, preferably into a suitable dummy load. Use your own backup and the documented recovery procedure for your device if needed. RadioCore is not an official signed FerriteFW release; compatibility with current Ferrite Console installation flows is not assured.

## RadioConnect

Transfer the APK from Releases to a compatible Android device, verify it and install it. Android may ask permission to install from that source. Grant Bluetooth permissions, select your radio and first check device information and reception. APKs signed with a different key may not update an existing installation; save app data before uninstalling.

Alternatively open `RadioConnect` in Android Studio, configure the Android SDK and JDK to match the Gradle project, and let it generate local `local.properties` (never commit that file). In PowerShell in that folder:

```powershell
.\gradlew.bat assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

See [known issues](KNOWN-ISSUES.md). Do not use for safety-critical communications.
