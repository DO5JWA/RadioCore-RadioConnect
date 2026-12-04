# Installation und Build (Windows)

**Nur für experimentierfreudige Anwender.** Getestete Zielhardware: Radtel RT-950 Pro. Diese Anleitung beschreibt den bisher verwendeten Entwickler-Workflow mit BTF, keinen universell geprüften Erstinstallationsweg.

## Vorbereitungen

1. Eigenes vollständiges Funkgeräte-Backup einschließlich SPI-Flash und Werkskalibrierung erstellen und außerhalb des Repositorys sichern. Passende Originalfirmware und Rückkehrmöglichkeit bereithalten.
2. Akku ausreichend laden, geeignetes Programmierkabel verwenden und den tatsächlichen COM-Port ermitteln.
3. Release-Dateien und SHA256-Prüfsummen kontrollieren. Lizenzhinweise lesen.
4. Für Geräte mit Originalfirmware zunächst den zum eigenen Gerät passenden Sicherungs- und Installationsweg anhand der [Ferrite-Dokumentation](https://ferritefw.dev/dev/building/) klären. Nicht davon ausgehen, dass eine BTF allein eine Erstinstallation oder vollständige Wiederherstellung erledigt. Keine fremden Backups verwenden.

## RadioCore-Quellcode bauen

Voraussetzungen: Rust/rustup gemäß dem mitgelieferten Toolchain-Setup, ARM GNU Toolchain (insbesondere `arm-none-eabi-objcopy`), Python und die im RadioCore-Projekt dokumentierten weiteren Werkzeuge. Für genaue Abhängigkeiten siehe [RadioCore README](../RadioCore/README.md).

In PowerShell vom Repository-Stamm aus:

```powershell
cd RadioCore
cargo fw-clippy --features tx
cargo fw --features tx
python .\tools\slowcheck.py
arm-none-eabi-objcopy -O binary .\target\thumbv7em-none-eabihf\release\ferrite .\RadioCore-0.1.3-DEV.bin
python .\tools\btf.py pack .\RadioCore-0.1.3-DEV.bin .\RadioCore-0.1.3-DEV.btf
```

Bei einem Fehler nicht fortfahren. `slowcheck: ok` ist keine vollständige Hardware- oder Funktionsprüfung.

## BTF-Update einer vorbereiteten Installation

Die folgenden Befehle entsprechen dem beim Entwickler verwendeten Update-Verfahren. Aus `RadioCore` ausführen. Pfad zum **eigenen** bereits vorhandenen Backup, COM-Port und ggf. BTF-Pfad anpassen. Zunächst die Optionen des mitgelieferten Skripts prüfen (`python .\tools\flash.py --help`).

```powershell
python .\tools\flash.py --dry-run - .\RadioCore-0.1.3-DEV.btf --backup "C:\Pfad\zum\eigenen\FLASH.BIN"
```

Nur wenn Dry-Run, Backup, Zielgerät und Update-Voraussetzungen geprüft sind, das tatsächliche Update ausführen (COM10 ist nur ein Beispiel):

```powershell
python .\tools\flash.py COM10 .\RadioCore-0.1.3-DEV.btf --backup "C:\Pfad\zum\eigenen\FLASH.BIN"
```

Nicht unterbrechen. Bei Fehlern nicht blind erneut flashen. Nach dem Neustart Firmwareversion, Selbsttest, Einstellungen und Empfang prüfen; Sendetests nur im zulässigen Rahmen und möglichst an geeigneter Dummyload. Bei Problemen die eigene Sicherung und den für das Gerät passenden dokumentierten Wiederherstellungsweg nutzen. RadioCore ist kein signiertes offizielles FerriteFW-Release; Kompatibilität mit aktuellen Ferrite-Console-Installationsabläufen ist nicht zugesichert.

## RadioConnect

Die APK aus Releases auf ein kompatibles Android-Gerät übertragen und nach Prüfung installieren. Android kann eine Freigabe zur Installation aus dieser Quelle verlangen. Bluetooth-Berechtigungen erteilen, das eigene Funkgerät auswählen und zuerst die Versionsanzeige und den Empfang testen. Bestehende APKs mit anderer Signatur lassen sich ggf. nicht direkt aktualisieren; vor Deinstallation eigene App-Daten sichern.

Alternativ den Ordner `RadioConnect` in Android Studio öffnen, Android SDK und JDK passend zur Gradle-Konfiguration einrichten; `local.properties` wird lokal erzeugt und gehört nicht ins Repository. In PowerShell in diesem Ordner:

```powershell
.\gradlew.bat assembleDebug
```

Ergebnis: `app/build/outputs/apk/debug/app-debug.apk`.

Siehe [bekannte Probleme](KNOWN-ISSUES.md). Nicht für sicherheitskritische Einsätze verwenden.
