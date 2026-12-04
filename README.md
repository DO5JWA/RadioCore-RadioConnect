# RadioCore & RadioConnect

**Experimental firmware and Android companion app for the Radtel RT-950 Pro**

[Deutsch](README-DE.md) | [Installation](Documentation/INSTALL-EN.md) | [Known issues](Documentation/KNOWN-ISSUES.md) | [Changelog](CHANGELOG.md)

Developed by DO5JWA with AI assistance.

RadioCore is an independent, unofficial, noncommercial fork based on FerriteFW 0.9.9. RadioConnect is its Android companion app. Both are developed together to make digital radio messaging more convenient on the larger screen of a phone or tablet. No hardware modifications or touchscreen on the radio are required.

## First public development preview

| Component | Version |
| --- | --- |
| RadioCore | v0.1.3 DEV |
| RadioConnect | v0.0.10 DEV |

**Experimental software, not a stable release.** The cleaned source trees have been built successfully on the developer's Windows PC; this does not establish reliability on other devices or validate every radio function.

### RadioCore: POCSAG

- Extended reception with 512 baud, alongside the existing 1200 and 2400 baud modes.
- Experimental transmission at selectable 512, 1200 and 2400 baud.
- Configurable RIC, subaddress, numeric or alphanumeric message and existing calibrated power levels.
- Message composition using the radio's physical keys or RadioConnect; manual transmission confirmation.
- Independent POCSAG receive audio mute and received-message logging.
- Extended Bluetooth link commands for reading and deleting messages and requesting transmissions.
- New RadioCore startup screen with dynamic firmware version and configured power-on message.

**Known limitation:** POCSAG TX at 2400 baud may have timing problems; reliable operation is not established. All TX modes need further testing. See [known issues](Documentation/KNOWN-ISSUES.md).

### RadioConnect: current scope

- Bluetooth connection and device/firmware information.
- Read stored POCSAG messages and manage selected messages.
- Display reception date/time estimated from the reported message age when available; persistence of correct timestamps across radio restarts still needs testing.
- Compose POCSAG messages and submit transmission requests to the radio.
- Initial APRS and ACARS message-management work.

RadioConnect is not yet a complete remote-control application. Not every planned feature is implemented or thoroughly tested.

## Next development step: APRS and ACARS

The next app development phase will focus on extending APRS message reading, composition and management, improving the display and management of received ACARS messages, and making the interface more comfortable on phones and tablets. Bluetooth stability, practical testing and bug fixes remain priorities. ACARS work concerns reception and message display, not transmission to aircraft.

## Testers welcome

Radio amateurs interested in experimenting are welcome to test at their own risk and share reproducible bug reports, measurements and suggestions through this repository's Issues. Please include firmware/app versions, operating mode, baud rate and steps to reproduce. Use your own lawful test traffic and remove private information from logs and screenshots.

Back up your individual radio and its factory calibration before flashing. Do not use these development builds for emergency or other safety-critical communications. Follow applicable radio regulations; transmit only where authorized, preferably into a suitable dummy load during initial tests.

## Source and installation

- [RadioCore source](RadioCore/)
- [RadioConnect source](RadioConnect/)
- [English installation guide](Documentation/INSTALL-EN.md)
- [German installation guide](Documentation/INSTALL-DE.md)

The intended release artifacts are `RadioCore-0.1.3-DEV.btf` and `RadioConnect-0.0.10-DEV.apk`, accompanied by license notices and checksums. See this repository's Releases when the preview is published.

## Credits and licensing

Many thanks to the FerriteFW developers. Original project: https://github.com/FerriteFW/ferrite — https://ferritefw.dev/

RadioCore is unofficial, built from Ferrite, and **not supported by FerriteFW**. Please report RadioCore-specific issues here, not to the upstream developers.

Required Notice: Copyright 2026 Alex Harvey (https://ferritefw.dev)

RadioCore: [PolyForm Noncommercial License 1.0.0](RadioCore/LICENSE.md); original [third-party notices](RadioCore/THIRD-PARTY-LICENSES.md) and [trademark guidance](RadioCore/TRADEMARKS.md) remain applicable. RadioConnect: [PolyForm Noncommercial License 1.0.0](RadioConnect/LICENSE.md) for the project's own code; third-party components retain their respective licenses. Source is publicly available for permitted noncommercial purposes, not unrestricted open source.

**73 de DO5JWA**

## RadioCore screenshots

[View the RadioCore screenshot gallery](Screenshots/README.md)

