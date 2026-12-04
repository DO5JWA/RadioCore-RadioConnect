# RadioCore 0.1.0 DEV – design baseline
Unofficial noncommercial fork of Ferrite 0.9.9, not supported by FerriteFW.
Required Notice: Copyright 2026 Alex Harvey (https://ferritefw.dev)
See LICENSE.md and TRADEMARKS.md.

Changed only crates/ferrite-ui/src/{boot,gfx,home}.rs: original static signal mark and wordmark, dark palette, splash-specific tests. No radio, key, storage, protocol, satellite or TX changes. Upstream version stays 0.9.9 for compatibility. No POCSAG 512 changes in this build. All three banks remain. Select Dark theme for the new palette.

Not compiled or tested on hardware. First run cargo fw-clippy --features tx, then cargo fw --features tx. Do not flash until build and size checks pass; retain backup and original firmware. Existing upstream screenshot/golden tests may need updating for new colors.

## 0.1.1 DEV
Ported experimental POCSAG RX 512 from the earlier fork; retained 1200/2400 indices and current 0.9.9 modem ownership logic. Updated splash version. No POCSAG TX or new theme. Not compiled or hardware-tested here.

## 0.1.2 DEV
Added POCSAG RX Audio Mute (0 4 2 6), default On, independent of APRS. Uses existing slot C audio mute, not modem control. Stored in a previously unused settings flag bit; existing settings layout length unchanged. Quick mute on C follows the pager setting. Added a unit test for switching between APRS and Pager. Updated splash. Build and hardware tests pending; upstream golden snapshots not regenerated.

## 0.1.3 DEV - First Public Development Preview

- Added experimental POCSAG TX at 512, 1200 and 2400 baud.
- Configurable RIC, subaddress and calibrated TX power levels.
- Numeric and alphanumeric message support.
- Message composition and manual transmission confirmation.
- Extended communication protocol for RadioConnect.
- Remote management of POCSAG, APRS and ACARS messages.
- New RadioCore splash screen with dynamic firmware version.
- Existing hardware buttons and radio hardware remain unchanged.
- Firmware successfully compiled and slowcheck passed.
- Initial hardware tests completed.

### Known issues

POCSAG TX at 2400 baud may still have timing issues.
Further testing and debugging are required.

### Next development steps

RadioCore and RadioConnect will be developed together.
The next major focus of RadioConnect is the further
development of APRS and ACARS message handling on
Android smartphones and tablets.

RadioConnect is not yet feature-complete.

Developed by DO5JWA with AI assistance.
Unofficial noncommercial fork, not supported by FerriteFW.
