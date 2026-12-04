# Known issues / Bekannte Probleme

| Area | Status (EN) | Stand (DE) |
| --- | --- | --- |
| POCSAG TX 2400 baud | Suspected timing problem; cause not confirmed; unreliable operation possible. | Vermutetes Timingproblem; Ursache nicht bestätigt; unzuverlässiger Betrieb möglich. |
| POCSAG TX 512/1200 | Implemented; comprehensive validation pending. | Implementiert; umfassende Validierung steht aus. |
| POCSAG RX 512 | Extended support; further regression testing needed. | Erweiterte Unterstützung; weitere Regressionstests nötig. |
| Reception timestamps | Derived from message age; behavior across radio reboots still needs testing. | Aus Nachrichtenalter berechnet; Verhalten nach Funkgeräte-Neustart noch zu testen. |
| APRS / ACARS app | Incomplete; next development focus. | Noch nicht vollständig; nächster Entwicklungsschwerpunkt. |
| Android BLE | Deprecated connectGatt API warning; wider device and reconnect tests pending. | Warnung wegen veralteter connectGatt-API; weitere Geräte- und Wiederverbindungstests offen. |

## Reporting / Fehler melden

Include exact versions, radio model, Android version if relevant, steps, expected and actual behavior, and baud/mode for POCSAG. For RF tests use authorized frequencies or an appropriate dummy load and your own test messages. Never post radio backups, calibration files, private messages or credentials.

Bitte genaue Versionen, Funkgerätemodell, ggf. Android-Version, Schritte, erwartetes und tatsächliches Verhalten sowie Baudrate/Betriebsart nennen. Nur zulässige eigene Testsendungen bzw. geeignete Dummyload nutzen. Keine Funkgeräte-Backups, Kalibrierdaten, privaten Nachrichten oder Zugangsdaten veröffentlichen.
