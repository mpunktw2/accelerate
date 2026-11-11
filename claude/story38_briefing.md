# Story 38 Teil B – [A] Infrastruktur Android – Briefing

Stand 11.11.2026. Etappe 0.1 (Stories 38–43). Teil A (Android Studio, USB-Debugging) ist erledigt.

## Ziel

Das Android-Repo `S:\accelerate\0pgm\src\accelerate-android` steht: Git, `.gitignore`, `CLAUDE.md`,
Gradle-Wrapper und eine Minimal-App, die nur „Accelerate 0.1 (38)" anzeigt. Die App ist gebaut und auf dem
S20 installiert. Damit ist die Kette vom Rechner bis zum Gerät erprobt. Das Grundgerüst ist kein
Wegwerf-Prototyp, sondern der Anfang des künftigen Systems.

## Ausgangslage

- Repo-Ordner: `S:\accelerate\0pgm\src\accelerate-android`. Er ist leer bis auf `claude\` mit diesem Briefing.
  Claude Code wird in cmd in diesem Ordner gestartet.
- Android Studio Rabbit 2 (2026.2.2 Patch 1), Standard-Setup. SDK unter `%LOCALAPPDATA%\Android\Sdk`.
- Gerät: Galaxy S20 FE (Android 13), per USB verbunden, `adb devices` zeigt `RF8NA2TFH2Y device`.
  Zweites Testgerät Galaxy Tab A 10.1 (Android 11) wird in dieser Story nicht gebraucht.
- Auf dem Rechner ist Java 8 (Azul Zulu 1.8) für das Desktop-System installiert. Gradle und das Android
  Gradle Plugin brauchen ein neueres JDK; Android Studio bringt eines mit (`jbr`).
- Git 2.52, globale Identität gesetzt, `core.autocrlf=false`. Auf System-Ebene ist `init.defaultBranch=master`,
  deshalb `git init -b main`.
- Blackbox-Prinzip: Manfred liest den Kotlin-Code nicht. Er prüft das Verhalten am Gerät.

## Regeln

- Geschrieben wird nur in `accelerate-android`. Desktop-Repo und Bridge werden in dieser Story nicht gebraucht
  und nicht angefasst.
- Keine globalen Einstellungen ändern: kein systemweites `JAVA_HOME`, kein `PATH`, keine globale
  `gradle.properties`, keine globalen Git-Einstellungen. Was Claude Code zum Bauen braucht, setzt es nur für
  die eigene Sitzung bzw. den einzelnen Befehl.
- Technik: Kotlin, Jetpack Compose, ein Modul `app`, eine Activity. Aktuelle **stabile** Versionen von Gradle,
  Android Gradle Plugin, Kotlin und Compose BOM, die zu Android Studio Rabbit 2 passen. Keine Alpha-, Beta- oder
  RC-Versionen.
- `applicationId` und Paket: `at.wima.accelerate`. App-Name: „Accelerate".
- `minSdk` 30 (Android 11). `compileSdk`/`targetSdk`: die aktuelle, vom Android Gradle Plugin empfohlene Stufe,
  die im SDK installiert ist.
- Version: `versionCode = 38`, `versionName = "0.1 (38)"` (Schema aus `how2deploy_android.md`:
  `versionCode` = Story-Nummer).
- Anzeige: mittig der Text „Accelerate " + `versionName`, also „Accelerate 0.1 (38)". So sieht Manfred später
  am Gerät, welche Version installiert ist.
- Logging: beim Start eine Zeile in `logcat` mit Tag `Accelerate`, z. B. `App started, version 0.1 (38)`.
- Nur Debug-Build. Keine Signierung mit eigenem Keystore (kommt in Story 43), keine Berechtigungen
  (BLE kommt in Story 40), keine Beispieltests aus der Projektvorlage, kein eigenes Icon, kein eigenes Theme
  über die Vorlage hinaus.
- Das Projekt muss sich in Android Studio über „Open" öffnen und synchronisieren lassen.

### `.gitignore`

Nicht ins Git: `build/` (alle Ebenen), `.gradle/`, `.kotlin/`, `local.properties` (rechnerabhängiger SDK-Pfad),
`.idea/`, `*.iml`, `captures/`, `.externalNativeBuild/`, `.cxx/`, Keystores und deren Passwörter vorsorglich
(`*.jks`, `*.keystore`, `keystore.properties`), OS-Dateien (`Thumbs.db`, `.DS_Store`).
Jede Regel mit kurzem englischem Kommentar.

**`claude/` wird versioniert** (Entscheidung Manfred 11.11.2026): Briefings, Auszüge und Berichte gehen mit dem
Story-Commit ins Git.

Ins Git: Gradle-Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), Build-Skripte, Version Catalog falls
verwendet, Quellcode, Ressourcen, `CLAUDE.md`, `claude/`.

### `CLAUDE.md` (Englisch)

Inhalt sinngemäß:

- Project: WiMa Accelerate Android app (Kotlin, Jetpack Compose). Measures acceleration with a WitMotion WT901
  BLE sensor for athletics training. Built step by step; each story is small and must be testable on the device.
- Owner treats the code as a black box: he does not review Kotlin code, he tests behaviour on the device.
  Reports to him are in German and in plain language (what to do on the phone, what he should see).
- KISS/YAGNI. Implement exactly the briefing's scope, nothing more. Deviations from the briefing must be approved
  before implementing.
- Comments, log messages and error messages in English.
- No silent paths: every skipped or rejected processing step is visible with a reason (log and, where it matters
  to the user, on screen). No silent fallback values.
- Meaningful logging for `logcat`, tag `Accelerate`.
- No test hooks in production code; constants as `const val` / companion constants instead of switches.
- Unit tests for logic (calculation, parsing); run with `gradlew test`.
- How to build and install: the exact commands that worked in Story 38 (including how the JDK is set for the
  session) and the device used.
- Reference system: desktop app `S:\accelerate\0pgm\src\accelerate` (Java 8) and BLE bridge
  `S:\accelerate\0pgm\src\Wt901BleBridge` (C#) are frozen and **read-only**. Reference extracts from them are
  written here to `claude/storyNNN_referenz.md`. Never write to the desktop or bridge repos.
- Files under `claude/`: `storyNNN_briefing.md`, `_referenz.md`, `_auszug.md`, `_bericht_vorab.md`, `_bericht.md`.
  They are versioned.
- Do not commit; the owner commits after acceptance.

Die Regel „kein `continue`/`break`/vorzeitiges `return`" aus dem Desktop gilt hier **nicht**
(Entscheidung Manfred 11.11.2026).

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 JDK:** Was liefert `java -version` im `PATH`, ist `JAVA_HOME` gesetzt? Wo liegt das JDK von Android Studio
  (`…\Android Studio\jbr`), welche Version? Wie bekommt Gradle dieses JDK, ohne globale Einstellungen zu ändern?
  Vorschlag mit Begründung.
- **V2 SDK:** Pfad, installierte Plattformen, Build-Tools, Platform-Tools. Welche `compileSdk` ist installiert?
  Fehlt etwas, das nachgeladen werden muss (z. B. per `sdkmanager`)? Was, wie groß – erst berichten.
- **V3 Versionen:** Gewählte stabile Versionen von Gradle, Android Gradle Plugin, Kotlin, Compose BOM und
  Compose-Compiler-Plugin; Quelle bzw. Begründung, dass sie zu Rabbit 2 passen.
- **V4 Gerät:** `adb devices` zeigt `RF8NA2TFH2Y device`; Android-Version des Geräts per `adb shell getprop`.
- **V5 Ordner:** Inhalt von `accelerate-android` (erwartet: nur `claude\`). Kein vorhandenes `.git`?
- **V6 Git:** wie in Story 39 nur auslesen; Plan mit `git init -b main`.

Der Vorab-Bericht `claude/story38_bericht_vorab.md` enthält: Befunde zu V1–V6, geplante Dateiliste,
`.gitignore`- und `CLAUDE.md`-Entwurf, Abweichungen (D…), Annahmen (A…), offene Fragen.
**Den Vorab-Bericht in diese Datei schreiben, nicht nur in die Konsole. Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. `git init -b main`.
2. Projekt anlegen: Gradle-Wrapper, Build-Skripte, Modul `app`, eine Activity mit dem Text laut Regeln,
   Log-Zeile beim Start.
3. `.gitignore` und `CLAUDE.md` laut Freigabe.
4. `gradlew assembleDebug`, dann auf dem S20 installieren (`gradlew installDebug` oder `adb install -r`) und
   starten (`adb shell am start …`). In `logcat` die Start-Zeile prüfen.
5. `git status`: nur gewollte Dateien, nichts aus `build/`, `.gradle/`, `local.properties`, `.idea/`.
6. **Nicht committen.** Das macht Manfred nach der Abnahme.

Bericht `claude/story38_bericht.md`, auf Deutsch und verständlich: angelegte Dateien (gekürzt), gewählte
Versionen, wie gebaut und installiert wurde (Befehle), das verwendete JDK, die `logcat`-Zeile, Ausgabe von
`git status`, Abweichungen.

## Abnahmetests (Manfred)

1. **App am Handy:** Im App-Menü des S20 gibt es „Accelerate". Antippen – es erscheint „Accelerate 0.1 (38)".
2. **Stabil:** App schließen und wieder öffnen; Handy quer und wieder hoch drehen. Der Text bleibt, nichts stürzt ab.
3. **Android Studio:** In Android Studio „Open" → `S:\accelerate\0pgm\src\accelerate-android`. Das Projekt öffnet
   sich, die Gradle-Synchronisation läuft ohne rote Fehlermeldung durch.
4. **Git:** In `accelerate-android` zeigt `git status` nur Projektdateien und `claude\`, keine `build`-Ordner.
   Danach committe ich:
   - `git add .`
   - `git commit -m "38: Story A38 - Android-Grundgeruest"`
   - `git tag -a v38 -m "Story A38"`
   - `git status` → „working tree clean". Test 3 hat dabei `.idea` angelegt – das darf nicht auftauchen.

## Out of Scope

- BLE, Berechtigungen, Sensor, Kalibrierung, Kurven (Stories 40–42).
- Release-Build, Keystore, Signierung, Release-Archiv (Story 43).
- Tab A, Emulator, Unit-Tests über die Vorlage hinaus, eigenes Icon oder Theme, Architektur-Schichten auf Vorrat,
  Bibliotheken über Compose hinaus, CI, Remote-Repo.
- Keine Änderungen an Desktop, Bridge, globalen Einstellungen oder am Backup-Job.

## Entscheidungen

- 11.11.2026: `claude/` im Android-Repo wird normal versioniert.
- 11.11.2026: Strukturierte Programmierung (kein `continue`/`break`/vorzeitiges `return`) gilt für Android nicht;
  Blackbox. KISS, keine stillen Pfade, Englisch im Code gelten.
- 11.11.2026: Claude Code committet nicht; Manfred committet nach der Abnahme.
