# Story 43 – Auslieferung an Heli (Version 49) – Bericht

Stand 18.11.2026. Umgesetzt laut `claude/story43_2_plan.md` mit der Freigabe vom 18.11. (F1–F3 ja).
**Nicht committet.** Version 49.

## Was gemacht wurde

- **`keystore.properties.template`** (neu, Repo-Wurzel, ins Git): enthält Pfad und Alias, die Passwörter sind leer.
- **`app/build.gradle.kts`:**
  - `versionCode = 49`, `versionName = "49"`.
  - Die Release-Signierung liest `keystore.properties`. `isMinifyEnabled = false`.
  - Die neue Task `checkReleaseSigning` hängt an `packageRelease`. Fehlen Datei, Eintrag oder `.jks`, bricht der
    Release-Build mit „Release signing not configured: …“ ab.
- **`AppVersion.kt`** (neu): `versionLabel()` macht aus Version und Build-Typ „49 (Rel)“ oder „49 (Dev)“.
  Andere Build-Typen werden offen angezeigt.
- **`MainActivity.kt`:** Versionstext für Screen und Start-Log.
- **`SensorScreen.kt`:** Abstand zu Systemleisten und Kamera-Aussparung (`windowInsetsPadding(WindowInsets.safeDrawing)`,
  F1).
- **Dateiname der Release-APK** (Nachtrag): `accelerate-<versionName>.apk`. Das sind 8 Zeilen in
  `androidComponents.onVariants`, nur für Release. Debug bleibt `app-debug.apk`.
- **Schlüssel** von Manfred angelegt: `S:\accelerate\0pgm\res\keystore\accelerate-release.jks`. Claude Code hat
  `keystore.properties` nicht gelesen, die Passwörter stehen in keiner Ausgabe.

## Prüfungen

- `gradlew test`: **88 Tests, 0 Fehler**. Neu: `AppVersionTest` mit 3 Tests (release, debug, anderer Typ). Läuft
  ohne `keystore.properties`.
- `assembleRelease` **ohne** `keystore.properties`: bricht wie gewollt ab:
  `Release signing not configured: file not found: S:\accelerate\0pgm\src\accelerate-android\keystore.properties
  (copy keystore.properties.template)`. Es entsteht keine APK.
- `installDebug` aufs S20: erfolgreich. Log `App started, version 49 (Dev), SDK 33`. Oben rechts steht
  „Accelerate 49 (Dev)“, der Sensor verbindet von selbst. Die Darstellung ist unverändert, weil Android 13 noch
  nicht randlos zeichnet. Ob der neue Abstand wirkt, sieht man erst am S24.
- `assembleRelease` **mit** Schlüssel: erfolgreich, `lintVitalRelease` ohne Befund.
  - Gradle meldet eine Kotlin-Warnung, die es schon vorher gab: `connectGatt(...)` ist veraltet (deprecated), in
    `sensor/Wt901BleClient.kt:228`. Das ist hier nicht geändert, weil Änderungen an der Verbindung Out of Scope
    sind.
- `apksigner verify --verbose --print-certs`:
  - Verified using v2 scheme: **true**. v1, v3 und v4 sind false, das reicht ab minSdk 30.
  - Number of signers: 1
  - Certificate DN: `CN=WiMa Accelerate, O=WiMa, C=AT`
  - Certificate SHA-256: `861970241c5b5da0907f2448b579633c8967d7e6e5de948c6cbe9b8c23e25489`
- `aapt2 dump badging`: `package: name='at.wima.accelerate' versionCode='49' versionName='49'`, minSdk 30,
  targetSdk 37.
- **APK:** `S:\accelerate\0pgm\src\accelerate-android\app\build\outputs\apk\release\accelerate-49.apk`,
  **23,0 MB** (23 016 308 Bytes). Der Ordner ist von Git ignoriert (`build/`).

## Nachtrag 18.11.2026 – kein Release-Archiv (Entscheidung Design-Chat)

- Die APK bleibt im Bau-Ordner, so wie das JAR im Java-Projekt. Der Ordner `S:\accelerate\0pgm\releases-android\`
  mit der früheren Kopie `accelerate-v49.apk` ist gelöscht.
- Dateiname jetzt `accelerate-49.apk`. Das Setzen geht über `VariantOutputImpl.outputFileName`. Diese Klasse ist
  **intern** in AGP, eine öffentliche Schnittstelle dafür gibt es nicht. Nach einem AGP-Update kann das brechen,
  dann meldet der Build einen Kompilierfehler in `app/build.gradle.kts`, es passiert also nichts still.
- Neu gebaut (`assembleRelease`) und geprüft:
  - `apksigner verify` ohne Fehler.
  - Zertifikat `CN=WiMa Accelerate, O=WiMa, C=AT`, SHA-256 `861970241c5b5da0907f2448b579633c8967d7e6e5de948c6cbe9b8c23e25489`
    (unverändert).
  - `versionCode='49' versionName='49'`.
- `gradlew test` weiter ohne Fehler.

## Abnahme 18.11.2026

**Bestanden.** Manfred: Tests 2–4 ok (S20 „Accelerate 49 (Dev)“, Installation der APK auf dem S24, S24 „Accelerate
49 (Rel)“ mit Verbinden, Kalibrieren, Start/Stopp und Zoomen). Den Abschnitt „Accelerate installieren“ in der
Kurzanleitung habe ich durch Manfreds Ablauf vom S24 ersetzt: „Automatische Sperre“ bei Samsung und Scan durch Play
Protect.

## Anleitung für die Abnahmetests (Manfred)

1. **Schlüssel:** schon erledigt. Kontrolle: `git status` zeigt weder `keystore.properties` noch die `.jks`.
   Das habe ich geprüft, beide fehlen in der Liste.
2. **S20 (Entwicklung):** App öffnen. Oben rechts steht „Accelerate 49 (Dev)“, alles funktioniert wie bisher.
3. **S24 installieren:**
   1. App am S20 schließen (sonst belegt sie den Sensor).
   2. `S:\accelerate\0pgm\src\accelerate-android\app\build\outputs\apk\release\accelerate-49.apk` per WhatsApp an
      dich selbst schicken.
   3. Am S24 die Datei antippen und weiter wie in der Kurzanleitung für Heli (unten).
4. **S24 prüfen:**
   - Oben rechts steht „Accelerate 49 (Rel)“.
   - Berechtigung „Geräte in der Nähe“ erlauben. Die App verbindet sich mit dem Sensor von selbst.
   - Kalibrieren, Messung mit Start/Stopp, Zoomen.
   - **Neu darauf achten:** Meldungszeile oben, „Accelerate 49 (Rel)“ und alle Knöpfe rechts müssen ganz sichtbar
     sein, nicht unter der Kamera-Aussparung, der Statusleiste oder den Navigationstasten.
5. **Freigabe:** Wenn 3 und 4 passen, Commit „49: Story A43 - Auslieferung an Heli“, `git tag v49` und
   `git tag v49-rel`.
6. **Heli:** APK per WhatsApp schicken und beim nächsten Treffen mit der Kurzanleitung installieren.

## Kurzanleitung für Heli

**Accelerate installieren**

1. In WhatsApp die Datei **accelerate-49.apk** antippen.
2. Das Handy fragt, ob WhatsApp Apps installieren darf: **„Einstellungen“** antippen, **„Von dieser Quelle
   erlauben“** einschalten, zurück.
3. Bei Samsung-Handys kommt die Meldung **„Unbekannte App gesperrt“** mit Hinweis auf die **„Automatische
   Sperre“**: Einstellungen → Sicherheit und Datenschutz → Automatische Sperre → ausschalten. Dabei **„In 30
   Minuten automatisch aktivieren“** wählen, dann schaltet sie sich von selbst wieder ein.
4. Zurück in WhatsApp die Datei nochmals antippen.
5. **Google Play Protect** verlangt, die App zu scannen: **„Scannen“** antippen und warten.
6. **„Installieren“** antippen, dann **„Öffnen“**.
7. Einige Rückfragen mit **„OK“** bzw. **„Zulassen“** bestätigen.

**Erster Start**

1. Die App fragt nach **„Geräte in der Nähe“**. **„Zulassen“** antippen. Ohne diese Erlaubnis findet die App den
   Sensor nicht.
2. Den **Sensor einschalten**. Die App verbindet sich von selbst, oben steht dann **„Verbunden“**.
3. Ist Bluetooth aus, fragt die App, ob sie es einschalten darf. **„Zulassen“** antippen.

**Kalibrieren** (einmal am Anfang, und immer wenn der Sensor anders angebracht wird)

1. **„Kalibrieren“** antippen.
2. Den Anweisungen am Bildschirm folgen: Zuerst den Sensor einige Sekunden **still halten**. Wenn der Bildschirm
   es sagt, **zügig in Bewegungsrichtung anschieben**.
3. Danach steht rechts „Kalibriert am …“.

**Messen**

1. **„Start“** antippen, die Bewegung ausführen und dann **„Stopp“** antippen.
2. Die Kurve bleibt stehen und kann angeschaut werden.

**Kurve anschauen**

- **Zoomen:** mit zwei Fingern auf der Kurve auseinander- oder zusammenziehen.
- **Verschieben:** mit einem Finger wischen.
- **Zurück zur ganzen Kurve:** zweimal schnell auf die Kurve tippen.
- Mit den Kästchen **ax, ay, az, aRes** wählt man, welche Kurven zu sehen sind.

**Neue Versionen**

- Neue Versionen kommen genauso per WhatsApp: Datei antippen und **„Aktualisieren“** antippen.
- Die Kalibrierung bleibt erhalten, man muss nichts neu einstellen.
- Die App **nicht vorher deinstallieren**, sonst ist die Kalibrierung weg.
