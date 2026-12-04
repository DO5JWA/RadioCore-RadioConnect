# RadioCore & RadioConnect

**Experimentelle Firmware und Android-Begleit-App für das Radtel RT-950 Pro**

[English](README.md) | [Installation](Documentation/INSTALL-DE.md) | [Bekannte Probleme](Documentation/KNOWN-ISSUES.md) | [Changelog](CHANGELOG.md)

Entwickelt von DO5JWA mit KI-Unterstützung.

RadioCore ist ein unabhängiger, inoffizieller und nichtkommerzieller Fork auf Basis von FerriteFW 0.9.9. RadioConnect ist die dazugehörige Android-App. Beide Projekte werden gemeinsam weiterentwickelt, um digitale Nachrichten auf dem größeren Display eines Smartphones oder Tablets komfortabler bedienen zu können. Am Funkgerät sind weder Hardwareumbauten noch ein Touchdisplay erforderlich.

## Erste öffentliche Entwicklervorschau

| Komponente | Version |
| --- | --- |
| RadioCore | v0.1.3 DEV |
| RadioConnect | v0.0.10 DEV |

**Experimentelle Software, keine stabile Version.** Beide bereinigten Quellcodeprojekte wurden auf dem Windows-PC des Entwicklers erfolgreich kompiliert. Das bedeutet noch nicht, dass alle Funktionen oder Geräte vollständig getestet wurden.

### RadioCore: POCSAG

- Erweiterter Empfang mit 512 Baud zusätzlich zu den vorhandenen 1200 und 2400 Baud.
- Experimenteller Versand mit wählbaren 512, 1200 und 2400 Baud.
- Einstellbare RIC, Subadresse, numerische oder alphanumerische Nachrichten und vorhandene kalibrierte Sendeleistungsstufen.
- Nachrichtenerstellung über die physischen Tasten des Funkgeräts oder RadioConnect; manuelle Sendebestätigung.
- Unabhängige POCSAG-Empfangsstummschaltung und Speicherung empfangener Nachrichten.
- Erweiterte Bluetooth-Schnittstelle zum Lesen und Löschen von Nachrichten sowie zur Übermittlung von Sendeaufträgen.
- Eigenständiger RadioCore-Startbildschirm mit dynamischer Firmwareversion und konfigurierter Einschaltmeldung.

**Bekannte Einschränkung:** Beim POCSAG-Versand mit 2400 Baud bestehen vermutlich noch Timingprobleme. Ein zuverlässiger Betrieb ist nicht nachgewiesen. Weitere Tests sind bei allen Sendegeschwindigkeiten erforderlich. Siehe [bekannte Probleme](Documentation/KNOWN-ISSUES.md).

### RadioConnect: aktueller Stand

- Bluetooth-Verbindung und Anzeige von Geräte- und Firmwareinformationen.
- Auslesen gespeicherter POCSAG-Nachrichten und Verwaltung ausgewählter Nachrichten.
- Berechnung von Empfangsdatum und Uhrzeit aus dem gemeldeten Nachrichtenalter, sofern verfügbar; korrekte Zeitstempel über einen Neustart des Funkgeräts hinweg sind noch zu testen.
- Erstellen eigener POCSAG-Nachrichten und Übermitteln von Sendeaufträgen an das Funkgerät.
- Erste Arbeiten an der APRS- und ACARS-Nachrichtenverwaltung.

RadioConnect ist noch keine vollständige Fernbedienung des Funkgeräts. Nicht alle geplanten Funktionen sind implementiert oder umfassend getestet.

## Nächster Entwicklungsschritt: APRS und ACARS

Der Schwerpunkt der nächsten App-Entwicklungsphase liegt auf dem weiteren Ausbau der APRS-Nachrichtenfunktionen (Lesen, Verfassen und Verwalten), der komfortableren Darstellung und Verwaltung empfangener ACARS-Nachrichten sowie einer verbesserten Bedienoberfläche für Smartphones und Tablets. Weitere Praxistests, Bluetooth-Stabilität und Fehlerbehebungen bleiben wichtige Ziele. ACARS betrifft hier den Empfang und die Nachrichtendarstellung, nicht das Senden an Luftfahrzeuge.

## Tester gesucht

Interessierte Funkamateure sind eingeladen, die aktuellen Entwicklerversionen auf eigene Verantwortung zu testen und das Projekt durch nachvollziehbare Fehlerberichte, Messungen und Verbesserungsvorschläge im Issues-Bereich dieses Repositorys zu unterstützen. Bitte Firmware- und App-Version, Betriebsart, Baudrate und Schritte zur Reproduktion nennen. Nur eigene zulässige Testnachrichten verwenden und private Daten aus Protokollen und Screenshots entfernen.

Vor dem Flashen unbedingt eine individuelle Sicherung des Funkgeräts einschließlich Werkskalibrierung erstellen. Nicht für Notfunk oder andere sicherheitskritische Kommunikation einsetzen. Die geltenden Funkvorschriften sind einzuhalten; erste Sendeversuche möglichst an einer geeigneten Dummyload durchführen und nur im zulässigen Rahmen senden.

## Quellcode und Installation

- [RadioCore-Quellcode](RadioCore/)
- [RadioConnect-Quellcode](RadioConnect/)
- [Deutsche Installationsanleitung](Documentation/INSTALL-DE.md)
- [Englische Installationsanleitung](Documentation/INSTALL-EN.md)

Vorgesehene Release-Dateien sind `RadioCore-0.1.3-DEV.btf` und `RadioConnect-0.0.10-DEV.apk`, ergänzt um Lizenzhinweise und Prüfsummen. Nach der Veröffentlichung sind sie im Releases-Bereich dieses Repositorys zu finden.

## Danksagung und Lizenz

Ein besonderer Dank gilt den FerriteFW-Entwicklern. Originalprojekt: https://github.com/FerriteFW/ferrite — https://ferritefw.dev/

RadioCore ist ein inoffizieller Fork auf Basis von Ferrite und wird **nicht durch FerriteFW unterstützt**. RadioCore-spezifische Fehler bitte hier melden, nicht beim Originalprojekt.

Required Notice: Copyright 2026 Alex Harvey (https://ferritefw.dev)

RadioCore: [PolyForm Noncommercial License 1.0.0](RadioCore/LICENSE.md); ursprüngliche [Drittanbieter-Lizenzen](RadioCore/THIRD-PARTY-LICENSES.md) und [Namens- und Logoregeln](RadioCore/TRADEMARKS.md) bleiben erhalten. RadioConnect: [PolyForm Noncommercial License 1.0.0](RadioConnect/LICENSE.md) für den eigenen Projektcode; Drittanbieterkomponenten behalten ihre jeweiligen Lizenzen. Der Quellcode ist öffentlich für zulässige nichtkommerzielle Zwecke verfügbar, nicht uneingeschränkt Open Source.

**73 de DO5JWA**

## RadioCore Screenshots

[RadioCore-Bildergalerie ansehen](Screenshots/README.md)

