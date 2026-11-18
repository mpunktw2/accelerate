# Story 43 – [A] Auslieferung an Heli (Version 49) – Briefing

Stand 18.11.2026. Letzte Story der Etappe (Epic 38–43, dazu 48). Kein Referenzauszug nötig.

## Ziel

Eine signierte Release-Version 49 der App wird gebaut, im Release-Archiv abgelegt, auf Manfreds Handy (S24) über
die APK-Datei installiert und geprüft. Danach bekommt Heli die APK-Datei per WhatsApp. Release- und
Entwicklungsversion sind in der App erkennbar.

## Ausgangslage

- Stand `v48`. Bisher nur Debug-Builds (`installDebug` aufs S20).
- Versionsschema neu (siehe Projekt `how2deploy_android.md`): Version N fortlaufend je Story-Commit; diese Version
  ist **N = 49**. Commit „49: Story A43 - Auslieferung an Heli", Tag `v49`; nach erfolgreichem Test auf dem S24
  zusätzlich `v49-rel`.
- `.gitignore` enthält bereits `*.jks`, `*.keystore`, `keystore.properties`.
- Testgerät S20 behält die Entwicklungsversion. Die Release-Version wird **nicht** auf dem S20 installiert, sondern
  auf Manfreds privatem S24 – **ohne USB-Debugging**, nur über die APK-Datei, also genau so, wie Heli es macht.
- Heli: Handy mit Android 17. Bekommt die APK per WhatsApp, Manfred zeigt ihm die Installation beim nächsten Treffen.

## Regeln

### Schlüssel (Keystore)
- Ablage: `S:\accelerate\0pgm\res\keystore\accelerate-release.jks` (außerhalb des Repos, im NAS-Backup).
  Manfred sichert ihn zusätzlich in KeePass.
- **Passwörter sieht Claude Code nicht.** Claude Code bereitet den `keytool`-Befehl vor (JDK von Android Studio,
  Alias `accelerate`, RSA 2048, Gültigkeit 10000 Tage o. ä.), **Manfred führt ihn selbst aus** und tippt die
  Passwörter ein.
- Claude Code legt `keystore.properties.template` (ins Git, ohne Passwörter) an; Manfred kopiert sie nach
  `keystore.properties` im Repo-Wurzelordner (von Git ignoriert) und trägt die Passwörter ein.
- `app/build.gradle.kts`: Release-Signierung liest `keystore.properties`. Fehlt die Datei oder ein Eintrag, bricht
  `assembleRelease` mit klarer Meldung ab (nicht still unsigniert). Debug-Builds funktionieren ohne die Datei.

### Version und Anzeige
- `versionCode = 49`, `versionName = "49"`.
- Die App zeigt **„Accelerate 49 (Rel)"** im Release-Build und **„Accelerate 49 (Dev)"** im Debug-Build
  (aus dem Build-Typ, z. B. `BuildConfig.BUILD_TYPE`). Gleiches im Log beim Start.
- Kein eigener Paketname für Debug; `applicationId` bleibt `at.wima.accelerate`.

### Release-Build
- Keine Verkleinerung/Verschleierung (`minifyEnabled false`), KISS.
- Logging bleibt im Release-Build wie im Debug-Build.
- Ergebnis: `accelerate-v49.apk` im Release-Archiv `S:\accelerate\0pgm\releases-android\`.

### Kurzanleitung für Heli
- Claude Code schreibt in den Bericht einen Abschnitt „Kurzanleitung für Heli" auf Deutsch, eine Seite, ohne
  Fachwörter: APK in WhatsApp öffnen, Installation aus dieser Quelle erlauben, ggf. Warnung von Google Play
  Protect bestätigen, App öffnen, „Geräte in der Nähe" erlauben, Sensor einschalten (verbindet von selbst),
  kalibrieren, Start/Stopp, Zoomen. Und: Updates kommen genauso, Daten/Kalibrierung bleiben erhalten.
  Keine Aussagen dazu, wo oder wie der Sensor am Körper sitzt.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Repo:** Stand `v48`, `git status` sauber.
- **V2 Signierung:** Entwurf für `build.gradle.kts` (signingConfigs aus `keystore.properties`), Verhalten ohne
  Datei, `keytool`-Befehl für Manfred (Pfad zum JDK, Parameter).
- **V3 Anzeige Rel/Dev:** Wo die Versionszeile entsteht, wie der Zusatz bestimmt wird.
- **V4 Release-Build:** Befehle (`assembleRelease` mit JDK wie in `CLAUDE.md`), Ausgabepfad, Kopieren ins Archiv,
  Prüfung der Signatur (`apksigner verify`), Größe der APK.
- **V5 Android 17 / S24:** Gibt es für `targetSdk 37` bei der Installation aus Dateien oder bei den
  Bluetooth-Berechtigungen etwas zu beachten (z. B. Play-Protect-Warnung, neue Berechtigungsdialoge)?

Plan als nächste Datei (`claude/story43_2_plan.md`). **Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. `keystore.properties.template`, Signierung, Anzeige Rel/Dev, Version 49.
2. `gradlew test`, `installDebug` aufs S20 (zeigt „Accelerate 49 (Dev)").
3. Den `keytool`-Befehl und die Schritte für `keystore.properties` im Bericht für Manfred bereitstellen und
   **warten**, bis Manfred den Schlüssel angelegt hat.
4. Danach `assembleRelease`, Signatur prüfen, `accelerate-v49.apk` ins Release-Archiv.
5. Nicht committen. Bericht als nächste Datei mit Anleitung für die Abnahmetests und der Kurzanleitung für Heli.

## Abnahmetests (Manfred)

1. **Schlüssel:** `keytool`-Befehl selbst ausführen, Passwörter wählen, in KeePass speichern;
   `keystore.properties` anlegen. Datei `S:\accelerate\0pgm\res\keystore\accelerate-release.jks` vorhanden.
   `git status` zeigt **weder** `keystore.properties` **noch** die `.jks`.
2. **S20 (Entwicklung):** App zeigt „Accelerate 49 (Dev)", funktioniert wie bisher.
3. **S24 installieren:** App am S20 schließen (sonst belegt sie den Sensor). `accelerate-v49.apk` auf das S24
   bringen (z. B. per WhatsApp an dich selbst), öffnen, Installation erlauben, installieren.
4. **S24 prüfen:** App zeigt „Accelerate 49 (Rel)". Berechtigung erlauben, verbindet von selbst, kalibrieren,
   Messung mit Start/Stopp, Zoomen.
5. **Freigabe:** Wenn 3 und 4 passen: `git tag v49-rel`.
6. **Heli:** APK per WhatsApp schicken; beim nächsten Treffen mit der Kurzanleitung installieren.

## Out of Scope

- Play Store, App-Icon, automatische Updates, Tab A, Helis Tablet.
- Eigener Paketname für Debug-Builds.
- Änderungen an Messung, Kalibrierung, Verbindung.

## Entscheidungen

- 18.11.2026: Keystore unter `S:\accelerate\0pgm\res\keystore\`, zweite Sicherung in KeePass; Passwörter nur bei
  Manfred.
- 18.11.2026: Kein eigener Debug-Paketname; Anzeige „Accelerate 49 (Rel)" bzw. „(Dev)".
- 18.11.2026: Release-Test auf Manfreds S24 per APK-Datei (wie bei Heli), nicht auf dem S20; Tab A jetzt nicht.
- 18.11.2026: Auslieferung an Heli per WhatsApp; Einweisung beim nächsten Treffen.
