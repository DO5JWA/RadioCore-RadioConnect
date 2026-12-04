# Changelog

Dates and versions refer to RadioCore / RadioConnect, not upstream FerriteFW releases.

## 2026-12-04 — First public preview candidate

### RadioCore v0.1.3 DEV
- Experimental POCSAG transmission: 512 / 1200 / 2400 baud, RIC, function/subaddress, numeric and alphanumeric messages, existing power selections and manual confirmation.
- Extended radio link for POCSAG TX and message/log management (including APRS and ACARS operations under development).
- New branded static splash with dynamically rendered version and power-on message; owner card and self-test retained.
- Firmware version reported to companion app updated.
- Clean publication-directory build and `slowcheck` passed on developer PC; splash observed on actual radio.
- Known: suspected timing problems at 2400 baud TX; comprehensive on-air verification pending.

### RadioConnect v0.0.10 DEV
- POCSAG message list, transmission requests and selected-message deletion.
- Estimated reception timestamps based on radio-reported age; deletion verification no longer depends on the recalculated timestamp.
- Firmware version shown from the radio; new launcher icon.
- Initial APRS/ACARS management; further development and tests planned.
- Clean publication-directory Android debug build passed on developer PC; `connectGatt` deprecation warning remains.

## Earlier RadioCore development
- 0.1.2 DEV: independent POCSAG RX audio mute.
- 0.1.1 DEV: experimental 512 baud POCSAG RX port.
- 0.1.0 DEV: initial branding and UI changes based on FerriteFW 0.9.9.

See the original development notes in [RadioCore/RADIOCORE.md](RadioCore/RADIOCORE.md). This changelog does not replace upstream history.
