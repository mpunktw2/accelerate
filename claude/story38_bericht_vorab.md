# Story 38 Teil B – [A] Infrastruktur Android – Vorab-Bericht

Stand 11.11.2026. V1–V6 nur lesend abgearbeitet, nichts angelegt oder geändert. Coding erst nach Freigabe.

## Befunde V1–V6

**V1 JDK**
- `java` im PATH: `C:\Program Files\Zulu\zulu-8\bin\java.exe`, Version 1.8.0_462 (Zulu 8).
- `JAVA_HOME` ist gesetzt, auf User- **und** Machine-Ebene: `C:\Program Files\Zulu\zulu-8\`.
- Android-Studio-JDK: `C:\Program Files\Android\Android Studio\jbr`, OpenJDK **25.0.4** (JetBrains, 2026-07-21).
- AGP 9.5 braucht mindestens JDK 17. Zulu 8 geht also nicht.
- **Vorschlag:** `JAVA_HOME` nur für den einzelnen Build-Befehl auf das jbr setzen.
  - PowerShell: `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat assembleDebug`
  - cmd: `set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr" && gradlew.bat assembleDebug`
  - Das gilt nur für diesen einen Prozess. Global ändert sich nichts.
  - Verworfen: `org.gradle.java.home` in `gradle.properties` (Pfad hängt vom Rechner ab und käme ins Git) und
    Foojay-Toolchain (lädt ein JDK aus dem Netz, YAGNI).

**V2 SDK**
- Pfad: `C:\Users\mpunk\AppData\Local\Android\Sdk`. `ANDROID_HOME` und `ANDROID_SDK_ROOT` sind nicht gesetzt.
- Plattformen: nur `android-37.0` (API 37, „Android 17", Rev. 2).
- Build-Tools: `36.0.0`. Das ist der Standard von AGP 9.5, es fehlt nichts.
- Platform-Tools: 37.0.1. `adb` ist nicht im PATH, ich rufe es mit vollem Pfad auf.
- Lizenz `android-sdk-license` ist vorhanden. `cmdline-tools`/`sdkmanager` sind nicht installiert, werden aber nicht gebraucht.
- **Nachladen im SDK: nichts.**
- Gradle lädt beim ersten Build Folgendes nach `%USERPROFILE%\.gradle` (der Ordner existiert noch nicht):
  - die Gradle-Distribution 9.6.1, ca. 140 MB,
  - Abhängigkeiten (AGP, Kotlin, Compose), geschätzt 300–500 MB.
  - Das ist nur ein Benutzer-Cache, keine Einstellung.

**V3 Versionen** (alle stabil)

| Teil | Version | Begründung/Quelle |
|---|---|---|
| Android Gradle Plugin | **9.5.1** | Rabbit 2 Patch 1 bringt AGP 9.5.1 mit (`plugins/android/lib/libagp-version.jar`: `buildVersion = 9.5.1`). Release Notes führen 9.5.1 als Release. |
| Gradle | **9.6.1** | AGP 9.5: minimum = default 9.6.0. Studio bringt `gradle-api-9.6.0.jar` mit. 9.6.1 ist der Patch dazu (26.06.2026). SHA-256 steht in der Studio-Liste: `9c0f7fae…e14`. |
| Kotlin | **2.4.21** | Neueste stabile Version (08.10.2026). Das Kotlin-IDE-Plugin von Studio ist 2.4.0, gleiche 2.4-Linie. AGP 9 hat Kotlin eingebaut, `org.jetbrains.kotlin.android` wird **nicht** angewendet. |
| Compose-Compiler-Plugin | **2.4.21** | `org.jetbrains.kotlin.plugin.compose`, laut Compose-Doku immer gleich der Kotlin-Version. |
| Compose BOM | **2026.09.00** | Stabiles BOM laut developer.android.com/develop/ui/compose/bom (ui 1.12.x, material3 1.4.0). |
| activity-compose | **1.13.0** | Neueste stabile Version (1.14 ist noch Alpha). |
| compileSdk / targetSdk | **37** | Einzige installierte Plattform. AGP 9.5 unterstützt maximal API 37. |
| minSdk | 30 | laut Briefing |
| Java-/JVM-Target | 17 | Minimum von AGP 9.x |

**V4 Gerät**
- `adb devices`: `RF8NA2TFH2Y device`, das passt.
- Modell SM-G780F (S20 FE), `ro.build.version.release=13`, SDK 33, ABI arm64-v8a.
- `at.wima.accelerate` ist noch nicht installiert.

**V5 Ordner**
- Inhalt: nur `claude\story38_briefing.md` (9210 Bytes).
- Kein `.git`, auch nicht in den Elternordnern (`src`, `0pgm`, `S:\accelerate`).

**V6 Git**
- Git 2.52.0.
- system: `init.defaultbranch=master`, `core.autocrlf=true`
- global: `user.name=mpunktw`, `user.email` gesetzt, `core.autocrlf=false` (überschreibt system, wirksam ist also `false`).
- Plan: `git init -b main`. Keine Git-Config wird geändert.

---

## Geplante Dateien

| Datei | Ins Git | Inhalt |
|---|---|---|
| `.gitignore` | ja | Entwurf unten |
| `.gitattributes` | ja | **D1**: `gradlew text eol=lf`, `*.bat text eol=crlf` |
| `CLAUDE.md` | ja | Entwurf unten |
| `settings.gradle.kts` | ja | pluginManagement/Repositories (google, mavenCentral), `rootProject.name = "accelerate-android"`, `include(":app")` |
| `build.gradle.kts` | ja | Plugins mit `apply false` (AGP application, Kotlin-Compose) |
| `gradle.properties` | ja | nur Projekt-Ebene: `org.gradle.jvmargs`, `android.useAndroidX=true`, `kotlin.code.style=official` |
| `gradle/libs.versions.toml` | ja | Version Catalog mit den Versionen aus V3 |
| `gradle/wrapper/gradle-wrapper.jar`, `gradle-wrapper.properties` | ja | jar aus der Studio-Vorlage, properties auf 9.6.1 + `distributionSha256Sum` |
| `gradlew`, `gradlew.bat` | ja | aus der Studio-Vorlage (`android.jar!templates/project/wrapper/`); es gibt kein lokales Gradle |
| `app/build.gradle.kts` | ja | namespace/applicationId `at.wima.accelerate`, SDKs, `versionCode = 38`, `versionName = "0.1 (38)"`, `buildFeatures { compose = true; buildConfig = true }`, Abhängigkeiten: Compose-BOM, ui, material3, activity-compose |
| `app/src/main/AndroidManifest.xml` | ja | eine Activity, Launcher-Intent, Label „Accelerate", keine Permissions |
| `app/src/main/java/at/wima/accelerate/MainActivity.kt` | ja | `onCreate`: `Log.i("Accelerate", "App started, version ${BuildConfig.VERSION_NAME}")`, Compose `Box(center) { Text("Accelerate " + BuildConfig.VERSION_NAME) }` in `MaterialTheme` |
| `app/src/main/res/values/strings.xml` | ja | `app_name` = Accelerate |
| `app/src/main/res/values/themes.xml` | ja | `android:Theme.Material.Light.NoActionBar` (Plattform-Theme, keine AppCompat-Abhängigkeit) |
| `local.properties` | **nein** | `sdk.dir=C\:\\Users\\mpunk\\AppData\\Local\\Android\\Sdk` |
| `claude/story38_bericht.md` | ja | Schlussbericht |

Nicht dabei: Tests, ProGuard-Datei, Theme-Kotlin-Dateien der Vorlage, Icons, Preview/Tooling.

## Entwurf `.gitignore`
```gitignore
# Build output (all levels)
build/
# Gradle cache and Kotlin compiler data
.gradle/
.kotlin/
# Machine-specific SDK path
local.properties
# Android Studio / IntelliJ project files
.idea/
*.iml
# Android Studio captures (profiler, layout inspector)
captures/
# Native build intermediates
.externalNativeBuild/
.cxx/
# Signing keys and their passwords (precaution)
*.jks
*.keystore
keystore.properties
# OS files
Thumbs.db
.DS_Store
```
`claude/` wird nicht ausgeschlossen, also versioniert (Entscheidung 11.11.2026).

## Entwurf `CLAUDE.md` (Englisch)
```markdown
# WiMa Accelerate – Android app

## Project
Kotlin, Jetpack Compose, one module `app`, package `at.wima.accelerate`. Measures acceleration with a
WitMotion WT901 BLE sensor for athletics training. Built step by step; each story is small and must be
testable on the device.

## Working with the owner
- The owner treats the code as a black box: he does not review Kotlin code, he tests behaviour on the device.
- Reports to him are in German and in plain language (what to do on the phone, what he should see).
- KISS/YAGNI. Implement exactly the briefing's scope, nothing more. Deviations from the briefing must be
  approved before implementing.
- Do not commit; the owner commits after acceptance.

## Code conventions
- Comments, log messages and error messages in English.
- No silent paths: every skipped or rejected processing step is visible with a reason (log and, where it
  matters to the user, on screen). No silent fallback values.
- Meaningful logging for `logcat`, tag `Accelerate`.
- No test hooks in production code; constants as `const val` / companion constants instead of switches.
- Unit tests for logic (calculation, parsing); run with `gradlew test`.
- `continue`/`break`/early `return` are allowed here (unlike the desktop project).

## Build and install
- Device: Galaxy S20 FE (SM-G780F, Android 13), serial `RF8NA2TFH2Y`, USB debugging.
- JDK: the system `JAVA_HOME` points to Java 8 and must not be changed. Set it per command to the JDK
  bundled with Android Studio:
  - cmd: `set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr" && gradlew.bat assembleDebug`
  - PowerShell: `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat assembleDebug`
- Install: `gradlew.bat installDebug` (same JAVA_HOME prefix)
- Start: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s RF8NA2TFH2Y shell am start -n at.wima.accelerate/.MainActivity`
- Log: `adb -s RF8NA2TFH2Y logcat -d -s Accelerate`
- (Commands will be updated to exactly what worked in Story 38.)

## Reference system (read-only)
- Desktop app `S:\accelerate\0pgm\src\accelerate` (Java 8) and BLE bridge `S:\accelerate\0pgm\src\Wt901BleBridge`
  (C#) are frozen and read-only. Never write to the desktop or bridge repos.
- Reference extracts are written here to `claude/storyNNN_referenz.md`.

## Files under `claude/`
`storyNNN_briefing.md`, `_referenz.md`, `_auszug.md`, `_bericht_vorab.md`, `_bericht.md`. They are versioned.
```

---

## Abweichungen (D…)
- **D1** `.gitattributes` zusätzlich, nicht im Briefing. Damit behält `gradlew` LF und `gradlew.bat` CRLF, egal welche
  `autocrlf`-Einstellung gilt. System-Ebene hat `true`, nur die globale Ebene überschreibt mit `false`.
  Empfehlung: ja. Ohne D1 funktioniert es auf diesem Rechner trotzdem.
- **D2** Kein App-Icon (`android:icon` entfällt). Der Launcher zeigt dann das Android-Standardsymbol.
  Die Vorlage hätte ca. 10 Icon-Dateien (adaptive Vektor-Icons). Empfehlung: weglassen, das eigene Icon kommt später.
- **D3** Kein Vorlagen-Theme in Kotlin (`ui/theme/Color.kt`, `Theme.kt`, `Type.kt`). Stattdessen direkt `MaterialTheme`
  (material3-Standard) und ein Plattform-Theme in `themes.xml`. Das ist weniger als die Vorlage, nicht mehr.

## Annahmen (A…)
- **A1** `compileSdk = 37` funktioniert mit der installierten Plattform `android-37.0`. Falls AGP 9.5 die neue
  DSL `compileSdk { version = release(37) }` verlangt, nehme ich diese. Das ist keine Verhaltensänderung.
- **A2** Mit Kotlin-Compose-Plugin 2.4.21 im Build verwendet AGP 9.5 diese KGP-Version statt seiner eigenen
  Laufzeit-Abhängigkeit. Gibt es einen Versionskonflikt, melde ich ihn, statt still eine andere Version zu nehmen.
- **A3** Gradle 9.6.1 läuft auf dem jbr JDK 25. Gradle 9.x unterstützt Java 25.
- **A4** Android Studio nimmt beim „Open" eines Projekts ohne `.idea` als Gradle-JDK das eingebaute jbr, nicht
  `JAVA_HOME` (Zulu 8). Falls Abnahmetest 3 mit „requires Java 17" scheitert: Settings → Build Tools → Gradle →
  Gradle JDK = „Embedded JDK". Das wird nur in `.idea/` gespeichert, ist also projektlokal, nicht global und nicht im Git.
- **A5** Download aus dem Internet (services.gradle.org, Google-Maven, Maven Central) ist erlaubt.
- **A6** `rootProject.name = "accelerate-android"`.

## Offene Fragen
1. D1 (`.gitattributes`): ja/nein?
2. D2 (kein Icon, Android-Standardsymbol im Launcher): einverstanden, oder Vorlagen-Icon übernehmen?
3. Downloads von ca. 0,5–0,7 GB nach `%USERPROFILE%\.gradle` beim ersten Build: OK?

---

## Umsetzung nach Freigabe (Briefing-Schritte 1–6)
1. `git init -b main`
2. Dateien laut Liste anlegen (Wrapper-Dateien aus `android.jar` der Studio-Vorlage kopieren)
3. Bauen: `$env:JAVA_HOME=…jbr; .\gradlew.bat assembleDebug`, dann `installDebug`, dann `adb … am start -n at.wima.accelerate/.MainActivity`
4. `adb logcat -d -s Accelerate` → Zeile `App started, version 0.1 (38)`
5. `git status` prüfen: nichts aus `build/`, `.gradle/`, `.kotlin/`, `local.properties`, `.idea/`
6. Nicht committen; `claude/story38_bericht.md` schreiben

## Verifikation
- Build grün, APK installiert, App startet, logcat-Zeile vorhanden
- Optional Screenshot per `adb exec-out screencap -p`, um den Text „Accelerate 0.1 (38)" zu prüfen
- `git status --short --untracked-files=all` zeigt nur die gewollten Dateien
- Abnahmetests 1–4 macht Manfred am Gerät und in Android Studio
