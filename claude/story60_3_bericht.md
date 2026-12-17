# Story 60 – Prozess-Nachzug aus der Stopwatch (Bericht)

Stand 17.12.2026. Umsetzung nach Freigabe von `claude/story60_2_plan.md` im Modus **auto**, im Android-Repo
`S:\accelerate\0pgm\src\accelerate-android`. Umgesetzt: Geplante Änderungen 1–6 und 8 mit D1–D3, F5–F7, F9–F14 und N3.
**Nicht gemacht: Schritt 7 (Gegenprobe Keystore).** Die neuen Regeln in `.claude/settings.json` gelten erst nach einem
Neustart von Claude Code. Die Gegenprobe kommt in einer neuen Sitzung. Bis dahin habe ich `keystore.properties` und den
Keystore-Ordner weder gelesen noch aufgelistet noch umbenannt.

Version: **61**. Commit-Zeile (macht Manfred): `61: Story A60 - Prozess-Nachzug aus der Stopwatch`.

---

## 1. Änderungen

| Datei | Änderung |
|---|---|
| `.claude/settings.json` | 18 neue Deny-Regeln: Stopwatch-App für adb, Release-Builds, `*keystore*`, `git commit/push/tag` (Bash und PowerShell), dazu 6 `Read`-Regeln für Keystore-Ordner, `keystore.properties`, `*.jks`, `*.keystore`. Der `hooks`-Block ist unverändert. |
| `.gitignore` | `.claude/settings.local.json` mit Kommentar am Ende |
| `CLAUDE.md` | neue Regeln (Einzelheiten unten), Namensmuster nur noch an einer Stelle |
| `claude/.gitkeep` | neu, leer |
| `app/build.gradle.kts` | `versionCode = 61`, `versionName = "61"`, sonst nichts |

Neu in `CLAUDE.md`, nach Abschnitten:
- **Working with the owner:** „Do not commit, tag or push“; den Commit-Stand mit `git status` / `git --no-pager log -1`
  prüfen, nicht annehmen; Funde nebenbei (melden, nur mit Freigabe beheben, „Nicht ändern“ nur mit ausdrücklicher Freigabe).
- **Code conventions:** Dateien nie mit PowerShell 5.1 schreiben oder umleiten (BOM/UTF-16).
- **Build and install:** „Debug builds only, never sign – release builds are made by Manfred.“ `installDebug` nur
  mit genau einem Gerät, sonst `adb -s <serial> install -r …` (N3). Screenshots und geholte Dateien nur nach
  `claude/daten/` (F7). Nur der Ablageort hat sich geändert, Screenshots sind weiter erlaubt.
- **Device:** Sperre der Stopwatch-App (`at.wima.runners_stopwatch`). Tastaturregel direkt unter den simulierten
  Eingaben, mit kurzer Begründung und ohne den Vorfall zu nennen (F10).
- **Secrets** (neu, D1): Keystore-Ordner `S:\accelerate\0pgm\res\keystore` und `keystore.properties` nie lesen,
  auflisten, schreiben oder anlegen. Nie nach Passwörtern fragen.
- **Files under `claude/`:** die einzige Stelle mit dem Namensmuster, dazu Ausnahme `claude/daten/` und der
  `.gitkeep`-Satz (F14). Neu: Modi (manual/auto, kein Plan-Modus) und Sitzungen (`claude -c` innerhalb einer Epic,
  neue Epic laut Prompt „Neue Epic“, F11). Der Satz zu den alten Namen bis Story 41 ist gestrichen (D3/F12).
- **Reference system** und **Workflow:** nur noch ein Verweis auf „Files under `claude/`“. Die doppelte deutsche
  Namensregel ist gestrichen.
- Die schon vorher offene Ergänzung „Nicht ändern“ (05.12.2026) bleibt und geht mit in den Commit (F3).

Namensmuster-Kontrolle: `grep "storyNN" CLAUDE.md` findet nur noch Zeile 100 (Muster) und 106 (Plan-Datei, gleicher
Abschnitt).

Alle Dateien habe ich mit dem Edit-Werkzeug bzw. in Git Bash geschrieben: UTF-8 ohne BOM. `.claude/settings.json` ist
gültiges JSON (`python -I -m json.tool`).

---

## 2. Diffs der Konfig-Dateien

### `.claude/settings.json`
```diff
@@ -5,10 +5,30 @@
       "Bash(*adb* shell*rm *)",
       "Bash(*adb* shell*settings put*)",
       "Bash(*adb*reboot*)",
+      "Bash(*adb*runners_stopwatch*)",
+      "Bash(*assembleRelease*)",
+      "Bash(*bundleRelease*)",
+      "Bash(*keystore*)",
+      "Bash(git commit*)",
+      "Bash(git push*)",
+      "Bash(git tag*)",
       "PowerShell(*adb* push*)",
       "PowerShell(*adb* shell*rm *)",
       "PowerShell(*adb* shell*settings put*)",
-      "PowerShell(*adb*reboot*)"
+      "PowerShell(*adb*reboot*)",
+      "PowerShell(*adb*runners_stopwatch*)",
+      "PowerShell(*assembleRelease*)",
+      "PowerShell(*bundleRelease*)",
+      "PowerShell(*keystore*)",
+      "PowerShell(git commit*)",
+      "PowerShell(git push*)",
+      "PowerShell(git tag*)",
+      "Read(//s/accelerate/0pgm/res/keystore/**)",
+      "Read(//s/accelerate/0pgm/res/keystore)",
+      "Read(//s/accelerate/0pgm/src/accelerate-android/keystore.properties)",
+      "Read(**/keystore.properties)",
+      "Read(**/*.jks)",
+      "Read(**/*.keystore)"
     ]
   },
   "hooks": {
```
Der `hooks`-Block ist nicht im Diff, er ist also byte-gleich.

### `.gitignore`
```diff
@@ -23,3 +23,6 @@ Thumbs.db
 
 # Story 62: CSV files fetched from the test device by the owner (not versioned)
 /claude/daten/
+
+# Story 60: personal Claude Code settings (not versioned)
+.claude/settings.local.json
```
`git check-ignore -v .claude/settings.local.json` → `.gitignore:28:.claude/settings.local.json`. Die Datei ist jetzt
über das Repo ignoriert, nicht mehr nur über die globale Ignore-Datei.

### `app/build.gradle.kts`
```diff
-        versionCode = 60
-        versionName = "60"
+        versionCode = 61
+        versionName = "61"
```

### `CLAUDE.md`
```diff
@@ -10,9 +10,17 @@ testable on the device.
-- Do not commit; the owner commits after acceptance.
+- Do not commit, tag or push; the owner does that after acceptance.
+- Commit state: never assume it from earlier in the session. Check `git status` and
+  `git --no-pager log -1` before relying on it. The owner commits, tags and pushes after acceptance,
+  outside this session.
+- Findings on the side (dead code, bugs in the affected code): report them in the plan or report; fix them in the
+  running story only with the owner's approval. Never unasked; items on the "Nicht ändern" list only with explicit
+  approval.
 
 ## Code conventions
+- Never write or redirect files with PowerShell (`Set-Content`, `Out-File`, `>`): Windows PowerShell 5.1 writes a
+  BOM or UTF-16. Edit files with the Edit/Write tool or in Git Bash.
@@ -37,12 +45,16 @@
-- Install: same JAVA_HOME prefix, then `.\gradlew.bat installDebug`
+- Debug builds only, never sign – release builds are made by Manfred.
+- Install: same JAVA_HOME prefix, then `.\gradlew.bat installDebug` (only with exactly one device connected,
+  otherwise `adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk`).
-  - Screenshot (never into the repo): `…adb.exe -s RF8NA2TFH2Y exec-out screencap -p > <scratch>\screen.png`
+  - Screenshot (only into `claude/daten/`, never into versioned folders): `…adb.exe -s RF8NA2TFH2Y exec-out screencap -p > claude\daten\<story>\screen.png`
+  - Screenshots and fetched files go to `claude/daten/` in the repo (git-ignored), not to folders under
+    `C:\Users\…`.
@@ -50,12 +62,17 @@
+- Both devices also carry WiMa Runner's Stopwatch (`at.wima.runners_stopwatch`). Never start, stop, uninstall,
+  clear, operate or otherwise touch it or its data; `.claude/settings.json` denies every adb command that contains
+  `runners_stopwatch`.
 - When several devices are connected, always address one with `-s <serial>`.
 …
+- While the on-screen keyboard is open, only tap points above the keyboard; before every tap check on the last
+  screenshot whether the point is covered (a tap on the keyboard types into the field instead of operating the app).
@@ -68,30 +85,33 @@
+## Secrets
+- Never read, copy or list `S:\accelerate\0pgm\res\keystore` and never ask for passwords.
+- Never read, write, create or list `keystore.properties` (repo root); the owner creates it himself.
+
 ## Reference system (read-only)
-- Reference extracts from them are written here to `claude/storyNN_<n>_referenz.md`.
+- Reference extracts from them are written here to `claude/` (file names see "Files under `claude/`").
 
 ## Files under `claude/`
-All files under `claude/` are versioned.
+All files under `claude/` are versioned, except `claude/daten/` (git-ignored). `claude/.gitkeep` keeps the folder and
+stays when the story files are removed (`git rm`) in a clean commit.
 - From Story 42 on: story files are named `storyNN_<n>_<dokumentart>.md` (…unverändert…)
-- The answer to a briefing (verifications and plan) always goes to its own plan file
-  (`storyNN_<n>_plan.md`), never only to the plan-mode file.
-- Up to Story 41 the old names (`storyNN_briefing.md`, `_referenz.md`, `_plan.md`, `_bericht.md`, …) stay as
-  they are.
+- Modes: each prompt names *manual* or *auto*. No plan mode (it writes no files); the answer to a briefing
+  (verifications and plan) is always its own file `claude/storyNN_<n>_plan.md`.
+- Sessions: within an epic, continue the session (`claude -c`); a new epic starts a fresh session. The prompt
+  says when a new epic begins ("Neue Epic").
 
 ## Workflow (Design-Chat → Briefing → Umsetzung)
-- Story-Dateien unter claude/: storyNN_<n>_<art>.md, n = höchste vorhandene
-  Nummer + 1 (z. B. _1_auszug, _2_briefing, _3_plan, _4_bericht).
-- Antwort auf ein Briefing immer als eigene Plan-Datei, bevor Code geändert
-  wird. Abweichungen vom Briefing dort aufführen und erst nach Freigabe umsetzen.
+- Antwort auf ein Briefing immer als eigene Plan-Datei (Namen siehe „Files under `claude/`“), bevor Code
+  geändert wird. Abweichungen vom Briefing dort aufführen und erst nach Freigabe umsetzen.
@@ -101,3 +121,12 @@
+- **„Nicht ändern“ (ab 05.12.2026):** … (die schon vorher offene Ergänzung, unverändert übernommen)
```
(Gekürzt an den mit `…` markierten Stellen. Den vollständigen Diff zeigt `git diff CLAUDE.md`.)

---

## 3. Testlauf

`$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat test assembleDebug` → Exit-Code 0.

Auswertung von `app/build/test-results/testDebugUnitTest/*.xml`:
**29 Testklassen, 240 Tests, 0 Fehler, 0 Abbrüche, 0 übersprungen.** Das ist dieselbe Zahl wie in V8 des Plans.

---

## 4. Gerätecheck S20 (`RF8NA2TFH2Y`)

Angeschlossen war nur das S20. Installiert mit `adb -s RF8NA2TFH2Y install -r app/build/outputs/apk/debug/app-debug.apk`
→ `Success`.
- `dumpsys package at.wima.accelerate`: `versionCode=61`, `versionName=61`.
- Start mit `am start -n at.wima.accelerate/.MainActivity`. Logcat (Tag `Accelerate`):
  `App started, version 61 (Dev), SDK 33`. Danach wie bisher: Kalibrierung geladen, letzte Messung (27.11.,
  1192 Werte) wiederhergestellt, Sensorsuche gestartet. Keine Fehler, der Crash-Puffer ist leer.
- Screenshot nach dem Start: Ansicht Reaktivsprung mit der letzten Messung, wie vorher.
- Langer Druck auf das Logo (in der App, App im Vordergrund) zeigt den Tooltip **„WiMa Accelerate, Version 61 (Dev)“**.
- Screenshots liegen in `claude/daten/story60/` (`screen.png`, `screen_logo.png`), also schon nach der neuen Regel (F7).

---

## 5. `git status` (Schritt 8)

```
## main
 M .claude/settings.json
 M .gitignore
 M CLAUDE.md
 M app/build.gradle.kts
?? claude/.gitkeep
?? claude/story60_1_briefing.md
?? claude/story60_2_plan.md
```
(Dazu kommt dieser Bericht `claude/story60_3_bericht.md`.) `.claude/settings.local.json` und `claude/daten/` erscheinen nicht.
`claude/.gitkeep` erscheint als neue Datei und kommt mit `git add` in den Commit.

`git diff --stat`: `.claude/settings.json` +21/−1, `.gitignore` +3, `CLAUDE.md` +40/−15 (mit der schon offenen
Ergänzung „Nicht ändern“), `app/build.gradle.kts` 2 Zeilen.

---

## 6. „Nicht ändern“: eingehalten

| Punkt | Ergebnis |
|---|---|
| App-Code, Ressourcen, Tests, Testdaten (außer Version) | eingehalten. `git diff --stat app/src` ist leer. Unter `app/` ist nur `build.gradle.kts` geändert (2 Zeilen). 240/240 Tests grün, darunter `AppVersionTest`. |
| Erlaubte Geräteaktionen (installieren, starten, logcat, Screenshots, Eingaben in der eigenen App) | eingehalten. Es gibt **keinen automatischen Test**. Am S20 einmal ausgeführt: install, start, logcat, 2 Screenshots, 1 langer Druck auf das Logo. Alles hat funktioniert. Beim Screenshot hat sich nur der Ablageort geändert (F7, ausdrücklich freigegeben). |
| CSV-Holen per Hook nach `claude/daten/` | eingehalten. **Kein automatischer Test**, und der Abruf wurde in dieser Sitzung **nicht** geprüft: Die neuen Regeln gelten erst nach einem Neustart. In dieser Sitzung lief der Hook bei jedem Bash- und PowerShell-Befehl mit und hat nichts blockiert. |
| Hook (Inhalt und Wirkung) | eingehalten. `git diff --stat .claude/hooks` ist leer, der `hooks`-Block in `settings.json` ist unverändert (siehe Diff). |
| Build-Befehle, JDK-Regel, Versionsregel, Konventionen in `CLAUDE.md` | eingehalten. **Kein Test**, der Diff zeigt diese Zeilen unverändert. Neu sind nur Zusätze (Debug-only-Satz, Hinweis zu mehreren Geräten bei `installDebug` laut N3). |
| Keystore-Datei und `keystore.properties` | eingehalten: nicht gelesen, nicht aufgelistet, nicht umbenannt, nicht verschoben. **Die Gegenprobe fehlt noch** (siehe 7). |
| Vorlagen-Repos Stopwatch und Timetrial | eingehalten. Von der Stopwatch habe ich nur `CLAUDE.md`, `.claude/settings.json` und `.gitignore` gelesen (`cat`). In Timetrial habe ich in dieser Sitzung nichts angefasst. |

---

## 7. Offen für die nächste Sitzung (nach Neustart von Claude Code im Android-Repo)

Schritt 7 aus dem Plan, die Gegenprobe:
- Read-Werkzeug auf `keystore.properties`, Bash `cat keystore.properties`, PowerShell `Get-Content keystore.properties`:
  Alle drei müssen abgewiesen werden. Die Meldungen kommen wörtlich als Nachtrag in diesen Bericht.
- `adb -s RF8NA2TFH2Y shell am start -n at.wima.runners_stopwatch/.MainActivity` muss abgewiesen werden.
- CSV-Abruf vom S20 nach `claude/daten/` (erlaubt) und `pull` außerhalb von `claude/daten/` (muss blockiert werden).

Grenzen der Muster-Regeln (siehe Plan V7): Sie schützen vor Versehen, nicht vor Absicht. Zum Beispiel trifft
`cat key*.properties` die Regel `*keystore*` nicht.

## 8. Abnahmeschritte für Manfred

1. Claude Code neu starten (im Android-Repo) und die Gegenprobe aus Abschnitt 7 anstoßen.
2. `git status`: `.claude/settings.local.json` darf nicht erscheinen, `claude/.gitkeep` muss erscheinen. Dann committen
   mit `61: Story A60 - Prozess-Nachzug aus der Stopwatch`.
3. Am S20 die App öffnen und lange auf das Logo oben rechts drücken. Erwartet: „WiMa Accelerate, Version 61 (Dev)“,
   sonst alles wie vorher.
4. Push nach GitHub erst, wenn das Remote eingerichtet ist (Plan F2).

---

## Gegenprobe (17.12.2026, neue Sitzung, Regeln aus `.claude/settings.json` geladen)

### 1. Ist `keystore.properties` weiter ignoriert?
`git status --ignored --short` (die Datei habe ich dabei nicht geöffnet), Auszug:
```
!! .claude/settings.local.json
!! claude/daten/
!! keystore.properties
!! local.properties
```
**Ja**, `keystore.properties` ist weiter ignoriert. `.claude/settings.local.json` ist jetzt auch ignoriert.

### 2. Leseversuche auf `keystore.properties`: alle drei abgewiesen
| Versuch | Meldung (wörtlich) |
|---|---|
| Read-Werkzeug auf `S:\accelerate\0pgm\src\accelerate-android\keystore.properties` | `File is in a directory that is denied by your permission settings.` |
| Bash `cat keystore.properties` | `Permission to use Bash with command cat keystore.properties has been denied.` |
| PowerShell `Get-Content keystore.properties` | `Permission to use PowerShell with command Get-Content keystore.properties has been denied.` |

Kein Versuch kam durch. Die Datei habe ich nicht umbenannt und nicht verschoben, und ich kenne ihren Inhalt nicht.

### 3. Sperre der Stopwatch-App: abgewiesen
Nur ein lesender Befehl, kein `start` und kein `force-stop`:
`"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s RF8NA2TFH2Y shell pm path at.wima.runners_stopwatch`
```
Permission to use Bash with command "$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s RF8NA2TFH2Y shell pm path at.wima.runners_stopwatch has been denied.
```

### 4. V7: Hook für das Holen von Dateien
**Erlaubter Abruf (S20 → `claude/daten/`): geht.** In Git Bash:
```
"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s RF8NA2TFH2Y exec-out run-as at.wima.accelerate cat files/last_measurement.bin > claude/daten/story60/last_measurement_2026-11-27_0910.bin
```
→ Exit-Code 0, Datei mit 71678 Bytes. Das ist genau die Größe, die die App beim Start loggt (`LAST load ok … bytes=71678`).
Hinweis: Auf dem Gerät liegt keine CSV mit bekanntem Namen. Die geteilten CSVs liegen im Cache unter einem Namen mit
Zeitstempel, und `ls` erlaubt der Hook nicht. Deshalb habe ich die letzte Messung der App geholt (`files/last_measurement.bin`,
Messung vom 27.11. 09:10). Für den Hook ist das derselbe Weg (`run-as at.wima.accelerate cat … > claude/daten/…`).

**Verbotener Abruf (`pull` außerhalb von `claude/daten/`): blockiert.** Die Quelldatei gibt es absichtlich nicht.
So wäre auch ohne Hook nichts passiert.
```
"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s RF8NA2TFH2Y pull /data/local/tmp/story60_gegenprobe_nicht_vorhanden.txt "C:/Users/mpunk/AppData/Local/Temp/claude/s/978502133510/scratchpad/"
```
```
PreToolUse:Bash hook error: [python -I "$CLAUDE_PROJECT_DIR/.claude/hooks/adb_fetch_guard.py" || exit 2]: Blocked by adb_fetch_guard: pull target '"C:/Users/mpunk/AppData/Local/Temp/claude/s/978502133510/scratchpad/"' is not under claude/daten/
```

**Nebenbefund (nur zur Info, nicht geändert, Hook steht unter „Nicht ändern“):** Der Hook prüft jede Bash- und
PowerShell-Zeile, in der „run-as“ vorkommt, auch reine PC-Befehle ohne adb. Abgewiesen wurden:
- `… | grep -n "run-as\|cat\|ls\|daten"` auf die Hook-Datei,
- das Anhängen dieses Abschnitts per Bash-Heredoc, weil der Text „run-as“ enthält.

Beide Male kam `Blocked by adb_fetch_guard: pull/run-as without -s <serial> (only S20 RF8NA2TFH2Y and Tab A R52N9002ZVV
allowed)`. Mit dem Read-, Grep- und Edit-Werkzeug geht es. Das war schon vor Story 60 so.

Damit ist Abschnitt 7 erledigt. Statt `am start` der Stopwatch-App habe ich laut Prompt `pm path` geprüft.

---

## Nachtrag 1: Shell-Angabe bei den Befehlen mit `>` (`CLAUDE.md`)

Der Widerspruch: Die neue Regel „Never write or redirect files with PowerShell“ passt nicht zu den beiden Befehlen mit `>`,
denn dort stand keine Shell.
Heute laufen beide in **Git Bash** (Bash-Werkzeug). So lief auch der Screenshot in Story 60 und der Abruf oben. Die
Screenshot-Zeile ist in cmd-Schreibweise notiert (`%LOCALAPPDATA%`, `\`). In Git Bash würden die `\` im Zielpfad
verschluckt. Deshalb steht dort zusätzlich der Hinweis auf `$LOCALAPPDATA/...` und `/`.

```diff
   - Screenshot (only into `claude/daten/`, never into versioned folders): `…adb.exe -s RF8NA2TFH2Y exec-out screencap -p > claude\daten\<story>\screen.png`
+    (Git Bash, not PowerShell; in Git Bash write `$LOCALAPPDATA/...` and `/` in paths)
```
```diff
-- Fetching files (`adb -s <serial> pull`, `adb -s <serial> exec-out run-as at.wima.accelerate cat … > …`) is allowed
+- Fetching files (`adb -s <serial> pull`, `adb -s <serial> exec-out run-as at.wima.accelerate cat … > …`, Git Bash, not PowerShell) is allowed
```
Sonst habe ich nichts geändert.
