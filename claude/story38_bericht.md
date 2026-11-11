# Story 38 Teil B – [A] Infrastruktur Android – Bericht

Stand 11.11.2026. Umgesetzt laut Vorab-Bericht und Freigabe (D1–D3 ja, A1–A6 ok, Downloads ok).
**Nicht committet.**

## Ergebnis in Kürze
- Die App „Accelerate" ist gebaut und auf dem S20 FE installiert.
- Beim Start zeigt sie mittig „Accelerate 0.1 (38)". Das habe ich per Screenshot selbst geprüft. Der
  Screenshot liegt nur im temporären Ordner, nicht im Repo.
- `logcat` zeigt die Start-Zeile.
- Der Build lief beim ersten Versuch durch. Es gab keine Versionskonflikte, und keine Version musste
  geändert werden.

## Was du am Handy tun kannst (Abnahmetests 1–2)
1. Im App-Menü „Accelerate" suchen. Es hat das Android-Standardsymbol (D2: kein eigenes Icon).
2. Antippen. Mittig auf hellem Grund steht „Accelerate 0.1 (38)".
3. Schließen, wieder öffnen, quer und hoch drehen. Der Text bleibt.

## Angelegte Dateien
| Datei | Zweck |
|---|---|
| `.gitignore` | wie im Vorab-Bericht, jede Regel mit englischem Kommentar |
| `.gitattributes` | D1: `gradlew` LF, `*.bat` CRLF, `*.jar` binär |
| `CLAUDE.md` | Regeln für Claude Code. Alle adb-Befehle mit vollem Pfad, Build-Befehle so, wie sie funktioniert haben |
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` | Projekt-Build (nur Projektebene) |
| `gradle/libs.versions.toml` | alle Versionen an einer Stelle |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` | aus der Projektvorlage von Android Studio |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle 9.6.1 mit SHA-256-Prüfsumme |
| `app/build.gradle.kts` | `at.wima.accelerate`, minSdk 30, compileSdk/targetSdk 37, versionCode 38, versionName „0.1 (38)" |
| `app/src/main/AndroidManifest.xml` | eine Activity, keine Berechtigungen, kein Icon |
| `app/src/main/java/at/wima/accelerate/MainActivity.kt` | Log-Zeile beim Start, Text mittig |
| `app/src/main/res/values/strings.xml`, `themes.xml` | App-Name „Accelerate", Plattform-Theme (D3) |
| `local.properties` | SDK-Pfad, **nicht** im Git |
| `claude/story38_bericht_vorab.md`, `claude/story38_bericht.md` | Berichte |

Die Kernzeilen in `MainActivity.kt`:
```kotlin
Log.i(LOG_TAG, "App started, version ${BuildConfig.VERSION_NAME}")
...
Text(text = "Accelerate " + BuildConfig.VERSION_NAME)
```

## Gewählte Versionen
AGP 9.5.1 · Gradle 9.6.1 · Kotlin 2.4.21 (Compose-Compiler-Plugin 2.4.21) · Compose BOM 2026.09.00 ·
activity-compose 1.13.0 · compileSdk/targetSdk 37 · minSdk 30 · Java-Target 17. Alle stabil.

## JDK
- Verwendet wird das JDK von Android Studio: `C:\Program Files\Android\Android Studio\jbr` (OpenJDK 25.0.4).
- Es wird nur je Befehl über `JAVA_HOME` gesetzt.
- Das systemweite `JAVA_HOME` (Zulu 8) ist unverändert.

## Befehle, die funktioniert haben
Build (PowerShell, erster Lauf 1 min 50 s inklusive Download von Gradle und Abhängigkeiten):
```
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat assembleDebug
```
Build (cmd, ebenfalls geprüft):
```
set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr" && .\gradlew.bat assembleDebug
```
Installieren: gleiches `JAVA_HOME`, dann `.\gradlew.bat installDebug`. Ergebnis: „Installed on 1 device", SM-G780F - 13.

Starten:
```
%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s RF8NA2TFH2Y shell am start -n at.wima.accelerate/.MainActivity
```

## logcat-Zeile
```
11-11 17:22:26.227 29526 29526 I Accelerate: App started, version 0.1 (38)
```
Laut `dumpsys package` auf dem Gerät: `versionCode=38 minSdk=30 targetSdk=37`, `versionName=0.1 (38)`.

## git status
Branch `main`, noch keine Commits. `git status --short --untracked-files=all`:
```
?? .gitattributes
?? .gitignore
?? CLAUDE.md
?? app/build.gradle.kts
?? app/src/main/AndroidManifest.xml
?? app/src/main/java/at/wima/accelerate/MainActivity.kt
?? app/src/main/res/values/strings.xml
?? app/src/main/res/values/themes.xml
?? build.gradle.kts
?? claude/story38_bericht_vorab.md
?? claude/story38_briefing.md
?? gradle.properties
?? gradle/libs.versions.toml
?? gradle/wrapper/gradle-wrapper.jar
?? gradle/wrapper/gradle-wrapper.properties
?? gradlew
?? gradlew.bat
?? settings.gradle.kts
```
Diese Dateien werden ignoriert, wie gewollt: `.gradle/`, `app/build/`, `local.properties`.
`claude/story38_bericht.md` (diese Datei) kommt dazu.

## Abweichungen und Befunde
- D1–D3 wie freigegeben. Keine weiteren Abweichungen im Code.
- **Korrektur zum Vorab-Bericht (V1):** `JAVA_HOME` ist nur auf **Machine**-Ebene gesetzt, nicht zusätzlich auf
  User-Ebene. An der Lösung ändert das nichts.
- **Befund cmd:** In der Shell von Claude Code wird `gradlew.bat` ohne `.\` nicht gefunden, weil
  `NoDefaultCurrentDirectoryInExePath=1` gesetzt ist. In `CLAUDE.md` steht deshalb überall `.\gradlew.bat`.
  In deinem eigenen cmd funktioniert beides.
- Der Build gibt einen Hinweis aus („Unable to strip … libandroidx.graphics.path.so"). Das ist harmlos und
  kommt aus einer Compose-Bibliothek. Die Bibliothek wird dann ungekürzt eingepackt.
- Annahme A4 (Android Studio nimmt beim „Open" sein eingebautes JDK) konnte ich nicht selbst prüfen. Das zeigt
  erst dein Abnahmetest 3. Falls „requires Java 17" kommt: Settings → Build, Execution, Deployment → Build Tools →
  Gradle → Gradle JDK = „Embedded JDK". Das wird nur in `.idea/` gespeichert, und `.idea/` ist ignoriert.
- Drehen und Neustart (Abnahmetest 2) habe ich nicht am Gerät getestet. Das bleibt für deine Abnahme.

## Nächste Schritte (Manfred)
Abnahmetests 1–4 laut Briefing, dann `git add .`, Commit, Tag `v38`.
