# WiMa Accelerate – Android app

## Project
Kotlin, Jetpack Compose, one module `app`, one activity, package `at.wima.accelerate`. Measures acceleration
with a WitMotion WT901 BLE sensor for athletics training. Built step by step; each story is small and must be
testable on the device.

## Working with the owner
- The owner treats the code as a black box: he does not review Kotlin code, he tests behaviour on the device.
- Reports to him are in German and in plain language (what to do on the phone, what he should see).
- KISS/YAGNI. Implement exactly the briefing's scope, nothing more. Deviations from the briefing must be
  approved before implementing.
- Do not commit, tag or push; the owner does that after acceptance.
- Commit state: never assume it from earlier in the session. Check `git status` and
  `git --no-pager log -1` before relying on it. The owner commits, tags and pushes after acceptance,
  outside this session.
- Findings on the side (dead code, bugs in the affected code): report them in the plan or report; fix them in the
  running story only with the owner's approval. Never unasked; items on the "Nicht ändern" list only with explicit
  approval.

## Code conventions
- Never write or redirect files with PowerShell (`Set-Content`, `Out-File`, `>`): Windows PowerShell 5.1 writes a
  BOM or UTF-16. Edit files with the Edit/Write tool or in Git Bash.
- Comments, log messages and error messages in English.
- No silent paths: every skipped or rejected processing step is visible with a reason (log and, where it
  matters to the user, on screen). No silent fallback values.
- Meaningful logging for `logcat`, tag `Accelerate`.
- No test hooks in production code; constants as `const val` / companion constants instead of switches.
- Unit tests for logic (calculation, parsing); run with `gradlew test`.
- `continue`/`break`/early `return` are allowed here (unlike the desktop project).
- Version (deployment process, as of 17.11.2026): version number N is an integer, consecutive and independent of
  the story numbers. `versionCode = N` and `versionName = "N"` in `app/build.gradle.kts`; the app shows
  "Accelerate N" (release) or "Accelerate N (Dev)" (debug; Story 51, addendum 2). One version = one story commit (may contain several stories); N is increased
  by 1 per story commit. The story number does not go into the version.

## Build and install
- Versions (Story 38): AGP 9.5.2, Gradle 9.6.1 (wrapper), Kotlin 2.4.21, Compose BOM 2026.09.00,
  compileSdk/targetSdk 37, minSdk 30. All versions are in `gradle/libs.versions.toml`.
- Device: Galaxy S20 FE (SM-G780F, Android 13), serial `RF8NA2TFH2Y`, USB debugging.
- JDK: the machine-wide `JAVA_HOME` points to Java 8 (desktop system) and must not be changed. Set it per
  command to the JDK bundled with Android Studio (JBR 25):
  - cmd: `set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr" && .\gradlew.bat assembleDebug`
  - PowerShell: `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat assembleDebug`
  - Use `.\gradlew.bat`, not `gradlew.bat`: in the Claude Code shell `NoDefaultCurrentDirectoryInExePath=1`
    is set, so cmd does not find programs in the current directory without `.\`.
- `local.properties` (not versioned) holds `sdk.dir=C\:\\Users\\mpunk\\AppData\\Local\\Android\\Sdk`;
  `ANDROID_HOME` is not set.
- Debug builds only, never sign – release builds are made by Manfred.
- Install: same JAVA_HOME prefix, then `.\gradlew.bat installDebug` (only with exactly one device connected,
  otherwise `adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk`).
- `adb` is not in `PATH`; always use the full path:
  - Devices: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe devices`
  - Start: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s RF8NA2TFH2Y shell am start -n at.wima.accelerate/.MainActivity`
  - Log: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s RF8NA2TFH2Y logcat -d -s Accelerate`
  - Screenshot (only into `claude/daten/`, never into versioned folders): `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s RF8NA2TFH2Y exec-out screencap -p > claude\daten\<story>\screen.png`
    (Git Bash, not PowerShell; in Git Bash write `$LOCALAPPDATA/...` and `/` in paths)
  - Screenshots and fetched files go to `claude/daten/` in the repo (git-ignored), not to folders under
    `C:\Users\…`.
  - In PowerShell write `$env:LOCALAPPDATA\...\adb.exe` and call it with `&`.

## Device
- Test devices (dedicated, no private data); the same rules apply to both:
  - Galaxy S20 FE (SM-G780F, Android 13), serial `RF8NA2TFH2Y` (factory reset 16.11.2026).
  - Galaxy Tab A 10.1 (SM-T510, Android 11), serial `R52N9002ZVV` (reset 19.11.2026, no accounts/data,
    USB debugging on).
- Both devices also carry WiMa Runner's Stopwatch (`at.wima.runners_stopwatch`). Never start, stop, uninstall,
  clear, operate or otherwise touch it or its data; `.claude/settings.json` denies every adb command that contains
  `runners_stopwatch`.
- When several devices are connected, always address one with `-s <serial>`.
- Allowed: install/uninstall/start/stop `at.wima.accelerate`, its permissions and app data, read logcat,
  screenshots for checks.
- Also allowed on the test devices only: simulated input (`adb shell input tap/swipe/text/keyevent`), but only to
  operate and check `at.wima.accelerate` while the app is in the foreground. Not: other apps, system settings,
  notifications, quick settings. If an input lands outside the app, stop immediately and report it.
- While the on-screen keyboard is open, only tap points above the keyboard; before every tap check on the last
  screenshot whether the point is covered (a tap on the keyboard types into the field instead of operating the app).
- Exception (S20 and Tab A only, Story 50): a system dialog that the app itself opened (e.g. the share dialog) may be
  closed with `adb shell input keyevent BACK`. Nothing else in such a dialog (no target, no scrolling).
- Not allowed: other apps, files on `/sdcard`, permanent changes to system settings (temporary ones like
  Bluetooth off for a test must be restored).
- Any other device (e.g. Heli's phone) is private: only in manual mode, only `adb install` of the app, no logcat,
  no screenshots, no input.
- Fetching files (`adb -s <serial> pull`, `adb -s <serial> exec-out run-as at.wima.accelerate cat … > …`, Git Bash, not PowerShell) is allowed
  only from the S20 and the Tab A, and only into `claude/daten/` (git-ignored). The hook
  `.claude/hooks/adb_fetch_guard.py` enforces this. `.claude/settings.json` still denies `push`, `rm` in
  `adb shell`, `settings put` and `reboot`. Fetching from any other device (S24, Heli's phone, unknown devices)
  stays forbidden.

## Secrets
- Never read, copy or list `S:\accelerate\0pgm\res\keystore` and never ask for passwords.
- Never read, write, create or list `keystore.properties` (repo root); the owner creates it himself.

## Reference system (read-only)
- Desktop app `S:\accelerate\0pgm\src\accelerate` (Java 8) and BLE bridge `S:\accelerate\0pgm\src\Wt901BleBridge`
  (C#) are frozen and read-only. Never write to the desktop or bridge repos.
- Reference extracts from them are written here to `claude/` (file names see "Files under `claude/`").

## Files under `claude/`
All files under `claude/` are versioned, except `claude/daten/` (git-ignored). `claude/.gitkeep` keeps the folder and
stays when the story files are removed (`git rm`) in a clean commit.
- From Story 42 on: story files are named `storyNN_<n>_<dokumentart>.md` (e.g. `story42_1_referenz.md`,
  `story42_2_briefing.md`, `story42_3_plan.md`, `story42_4_bericht.md`). `n` counts strictly in the order the
  files are created: highest existing number of that story + 1. No fixed number per document type.
- Own files only for reference, briefing, plan and report. Evaluations, measurements, axis/fall tests and
  addenda (Nachträge) go as sections into the story's report, not into separate files.
- Modes: each prompt names *manual* or *auto*. No plan mode (it writes no files); the answer to a briefing
  (verifications and plan) is always its own file `claude/storyNN_<n>_plan.md`.
- Sessions: within an epic, continue the session (`claude -c`); a new epic starts a fresh session. The prompt
  says when a new epic begins ("Neue Epic").

## Workflow (Design-Chat → Briefing → Umsetzung)
- Auszug: nur lesen, keine Codeänderung; am Ende „angesehen / bewusst
  weggelassen“.
- Antwort auf ein Briefing immer als eigene Plan-Datei (Namen siehe „Files under `claude/`“), bevor Code
  geändert wird. Abweichungen vom Briefing dort aufführen und erst nach Freigabe umsetzen.
- Bericht: Änderungen, Tests, Abnahme. Abnahme, Messungen und Nachträge kommen
  als Abschnitte in den Bericht, nicht in eigene Dateien.
- Jede Story erhöht die Version um 1 (unabhängig von der Story-Nummer).
- Kein Commit – das macht Manfred nach der Abnahme.
- Vom Testgerät geholte Messdateien liegen in claude/daten/ (von Git ignoriert);
  Claude Code darf sie von S20 und Tab A selbst holen (siehe Device).
- Praxistermine dienen dem Datensammeln. Algorithmen werden gegen aufgezeichnete CSVs entwickelt; ausgewählte
  CSVs liegen als Testdaten unter den Test-Ressourcen und werden in Unit-Tests verwendet. Sensor-interne
  Einstellungen (Rate, 0x1F) werden einmal gezielt gemessen.
- **„Nicht ändern“ (ab 05.12.2026):** Jedes Briefing enthält eine Liste „Nicht ändern“ mit angrenzenden,
  bereits funktionierenden Funktionen. Diese Funktionen werden in der Story nicht verändert – auch nicht
  „nebenbei“ (Umbenennen, Aufräumen, Vereinheitlichen, Layout).
  - **Plan:** Zu jedem Punkt der Liste die Tests nennen, die ihn absichern, oder ausdrücklich sagen, dass
    es keinen Test gibt.
  - **Bericht:** Bestätigen, dass die Liste eingehalten wurde und die zugehörigen Tests grün sind.
    Jede Abweichung und jeden fehlenden Test nennen.
  - Scheint eine Änderung an einer gelisteten Funktion unvermeidlich: nicht umsetzen, sondern im Plan
    melden und Freigabe abwarten.