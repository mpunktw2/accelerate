# Story 60 – Prozess-Nachzug aus der Stopwatch (Plan)

Stand 17.12.2026. Antwort auf `claude/story60_1_briefing.md`. Modus laut Prompt: **auto, unbeaufsichtigt**
(das Briefing nennt „manual“ für den Plan, siehe F4). **Es wurde nichts umgesetzt.** Geschrieben wurde nur diese
Datei. Alle anderen Ordner wurden nur gelesen.

---

## 0. Vorab: Das Briefing passt nicht zu dem Repo, in dem die Sitzung läuft

Die Sitzung lief in **`S:\accelerate\0pgm\src\accelerate`**. Dort liegt auch das Briefing. Dieses Repo ist aber
die **Desktop-App** (Java 8, Maven, `pom.xml` Version 2.4). Ihre `CLAUDE.md` sagt:

> This system is frozen. Code, configuration, resources and start scripts must not be changed.
> - Claude Code writes only into `claude/` (briefings, extracts, reports, test results).
> - `claude/` is ignored by Git.

Das Briefing meint klar das **Android-Repo** `S:\accelerate\0pgm\src\accelerate-android` (Stichworte: „Android-Repo“,
`versionCode`, S20/Tab A, `adb`, CSV-Hook, `keystore.properties`). Deshalb ist V1–V8 für **beide** Repos beantwortet:
das Desktop-Repo kurz, das Android-Repo ausführlich. Auch das Android-Repo wurde nur gelesen.
Die Umsetzung hängt an **F1**.

---

## V1 Commit-Stand

### Android-Repo (`accelerate-android`), das eigentliche Ziel

`git --no-pager log --oneline -15`:
```
99c948f 60 (clean)
a90cc78 60: Story A63 - Werte an einer Stelle der Kurve ablesen
2c3e0e2 59: Story A53 - Nachtrag: Absprung am letzten Spitzenwert, Down-Phase
096c799 58: Story A53 - Profil Reaktivsprung
d040e64 57 (clean)
af045ea 57: Story A51 - Nachtrag: Geschwindigkeit nach Drehraten-Anschlag bis zur Ruhe auf 0
c037e8c 56: Story A51 - Geschwindigkeit der Hantelstange (Hanteltraining)
71a5683 55: Story A62 - Letzte Messung bleibt nach Neustart erhalten
d88d4d2 54: Story A61 - Absturz beim Zoomen behoben
ce5211d 53 (clean) - Story-Dateien entfernt, AGP 9.5.2
370bfb1 53: Story A50 - Rohdaten teilen
01f745e 52: Story A47 - Abtastrate einstellbar
07483f7 51: Story A58 - Optik Tartan
7534a69 50: Story A49, A56 - Ansichten und Lage aus dem Sensor
f3eb3c4 49 (clean)
```
Die letzten 10 Tags (neueste zuerst): `v60-rel`, `v60`, `v59`, `v58`, `mess-0x1f`, `v57-rel`, `v57`, `v56-rel`, `v56`, `v55`
(insgesamt 23 Tags; `v60` und `v60-rel` zeigen auf `a90cc78`).

`git status -sb`:
```
## main
 M CLAUDE.md
```
`git remote -v`: **leer, es gibt kein Remote.**

- **Zeigt origin auf `github.com/mpunktw2/accelerate`?** Nein. Es gibt kein `origin` (F2).
- **Sind main und alle Tags gepusht?** Lässt sich nicht prüfen. Ohne Remote geht `git ls-remote --tags origin`
  nicht. Lokal gibt es 23 Tags, keiner davon ist nachweislich auf GitHub.
- **Gab es nach „60 (clean)“ weitere Versionen?** Nein. HEAD ist `99c948f 60 (clean)` vom 27.11.2026.
  **Es gibt aber eine nicht committete Änderung an `CLAUDE.md`:** Am Ende von „Workflow“ kamen 9 Zeilen hinzu
  (Abschnitt „Nicht ändern (ab 05.12.2026)“). Die Story-Dateien wurden im Clean-Commit entfernt.
  `claude/` enthält nur `daten/` (siehe F3).

### Desktop-Repo (`accelerate`), Sitzungsort

Log: `52bdabf 39 (clean)`, `5b34e0b 39: Story D39 - Briefing und Berichte`, `698f2b6 39: Story D39 - Ausgangsversion
(eingefroren)`. Tag: nur `v39`. `git status -sb`: `## main`, sauber. Remote: keins. Hier gibt es keine Version 60.

---

## V2 Ist-Stand der Dateien (Android-Repo)

### `CLAUDE.md` (Arbeitsstand mit der nicht committeten Ergänzung, 112 Zeilen)

Abschnitte: Project · Working with the owner · Code conventions (mit Versionsregel) · Build and install (Versionen,
Gerät, JDK, `.\gradlew.bat`, `local.properties`, adb-Pfade) · Device · Reference system (read-only) ·
Files under `claude/` · Workflow (Design-Chat → Briefing → Umsetzung), am Ende die neue „Nicht ändern“-Regel.
Die für diese Story wichtigen Stellen stehen wörtlich in V3–V5. Die ganze Datei steht unter
`S:\accelerate\0pgm\src\accelerate-android\CLAUDE.md`.

Es fehlt ein Abschnitt zu Keystore oder Secrets. `keystore`, `runners_stopwatch`, PowerShell 5.1, die
Tastatur und die Modi kommen in `CLAUDE.md` gar nicht vor.

### `.claude/settings.json` (versioniert)
```json
{
  "permissions": {
    "deny": [
      "Bash(*adb* push*)",
      "Bash(*adb* shell*rm *)",
      "Bash(*adb* shell*settings put*)",
      "Bash(*adb*reboot*)",
      "PowerShell(*adb* push*)",
      "PowerShell(*adb* shell*rm *)",
      "PowerShell(*adb* shell*settings put*)",
      "PowerShell(*adb*reboot*)"
    ]
  },
  "hooks": {
    "PreToolUse": [
      {
        "matcher": "Bash|PowerShell",
        "hooks": [
          { "type": "command",
            "command": "python -I \"$CLAUDE_PROJECT_DIR/.claude/hooks/adb_fetch_guard.py\" || exit 2" }
        ]
      }
    ]
  }
}
```

### `.gitignore`
```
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

# Story 62: CSV files fetched from the test device by the owner (not versioned)
/claude/daten/
```

### Hooks
Es gibt genau einen: **`.claude/hooks/adb_fetch_guard.py`** (versioniert, PreToolUse für Bash und PowerShell).
Was er regelt: Jedes Befehlsstück mit `pull` oder `run-as` (git-Befehle ausgenommen) braucht `-s RF8NA2TFH2Y` oder
`-s R52N9002ZVV`. Das Ziel von `pull` muss unter `claude/daten/` liegen. `run-as` ist nur als
`run-as at.wima.accelerate cat …` mit `>` nach `claude/daten/` erlaubt. Bei unlesbarer Eingabe blockiert er (fail closed, exit 2).
Den vollen Inhalt habe ich gelesen, Text unter `S:\accelerate\0pgm\src\accelerate-android\.claude\hooks\adb_fetch_guard.py`.
Er wird nicht geändert (Nicht ändern).

### `.claude/settings.local.json`
Die Datei **existiert**. Sie enthält nur Allow-Regeln: WebFetch für `wit-motion.gitbook.io`, `github.com`,
`raw.githubusercontent.com`, `PowerShell(Get-Content *)` und einzelne alte adb-/git-Befehle.
**Sie wird von Git ignoriert, aber nur über die globale Ignore-Datei des Benutzers**, nicht über das Repo:
```
"C:\\Users\\mpunk/.config/git/ignore":1:**/.claude/settings.local.json	.claude/settings.local.json
```
Auf einem anderen Rechner oder bei einem anderen Benutzer wäre sie nicht ignoriert. Punkt 2 der Umsetzung ist also sinnvoll.
**Achtung:** `PowerShell(Get-Content *)` ist eine weite Allow-Regel. Deny geht in Claude Code vor Allow, die neue
`PowerShell(*keystore*)`-Regel greift also trotzdem. Das zeigt die Gegenprobe.

### Desktop-Repo
Es gibt kein `.claude/`. `.gitignore` ignoriert `/claude/`, `/target/`, `.idea/` usw. `CLAUDE.md` siehe Abschnitt 0.

---

## V3 Keystore (Android-Repo); `keystore.properties` und die Keystore-Datei wurden **nicht** gelesen

| Schutz | Heute |
|---|---|
| `Read`-Deny in `.claude/settings.json` | **keine** |
| Bash-Deny `*keystore*` | **keine** |
| PowerShell-Deny `*keystore*` | **keine** |
| Hook | **keiner** (der adb-Hook prüft nur `pull`/`run-as`) |
| `CLAUDE.md` | **keine Regel** (kein Abschnitt „Secrets“) |
| `.gitignore` | `keystore.properties`, `*.jks`, `*.keystore` (Zeilen 17–19) |

- `keystore.properties` liegt im Repo-Wurzelordner (`accelerate-android\keystore.properties`, 208 Bytes, 18.11.2026).
  Sie ist ignoriert: `.gitignore:19:keystore.properties`. Zusätzlich gibt es `keystore.properties.template`
  (versioniert).
- Die Keystore-Datei liegt **nicht** im Repo (Suche nur nach Namen: keine `*.jks`/`*.keystore`).
  Nach der versionierten Vorlage `keystore.properties.template`, Zeile 2, liegt sie unter
  `S:/accelerate/0pgm/res/keystore/accelerate-release.jks`. Ich habe nur den Ordner `S:\accelerate\0pgm\res\`
  aufgelistet, der Unterordner `keystore` existiert. Seinen Inhalt habe ich nicht aufgelistet und nicht gelesen.
  Hinweis: Ein `git grep` hat die Zeilen der Vorlage mit ausgegeben. Die Vorlage ist nicht die geschützte Datei.
- `app/build.gradle.kts` liest `keystore.properties` beim Gradle-Lauf (`rootProject.file("keystore.properties")`).
  Fehlt sie, bricht `packageRelease` mit Fehler ab. Für Debug-Builds braucht man sie nicht.

**Heute hält Claude Code also nichts davon ab, `keystore.properties` zu lesen.** Nur Git schützt sie vor dem Commit.

---

## V4 adb (Android-Repo)

**Erlaubt** (`CLAUDE.md`, „Build and install“ und „Device“, wörtlich):
> - When several devices are connected, always address one with `-s <serial>`.
> - Allowed: install/uninstall/start/stop `at.wima.accelerate`, its permissions and app data, read logcat,
>   screenshots for checks.
> - Also allowed on the test devices only: simulated input (`adb shell input tap/swipe/text/keyevent`), but only to
>   operate and check `at.wima.accelerate` while the app is in the foreground. Not: other apps, system settings,
>   notifications, quick settings. If an input lands outside the app, stop immediately and report it.
> - Exception (S20 and Tab A only, Story 50): a system dialog that the app itself opened (e.g. the share dialog) may be
>   closed with `adb shell input keyevent BACK`. […]
> - Not allowed: other apps, files on `/sdcard`, permanent changes to system settings […]
> - Any other device (e.g. Heli's phone) is private: only in manual mode, only `adb install` of the app, no logcat,
>   no screenshots, no input.
> - Fetching files […] is allowed only from the S20 and the Tab A, and only into `claude/daten/` (git-ignored). The hook
>   `.claude/hooks/adb_fetch_guard.py` enforces this. […]

**Technisch gesperrt** (`settings.json`): `push`, `shell … rm `, `shell … settings put`, `reboot` (Bash und PowerShell).
**Hook:** `pull`/`run-as` nur von S20/Tab A und nur nach `claude/daten/`. `run-as` erlaubt nur `cat` und nur für `at.wima.accelerate`.

**Ist `at.wima.runners_stopwatch` ausdrücklich ausgeschlossen?** **Nein.** Er wird weder in `CLAUDE.md` noch in
einer Deny-Regel noch im Hook genannt. Indirekt deckt ihn nur „Not allowed: other apps“ ab, und das ist eine reine Textregel.
Gegenstück in der Stopwatch: `Bash(*adb*at.wima.accelerate*)` / `PowerShell(*adb*at.wima.accelerate*)` und der Satz
„Both devices also carry WiMa Accelerate … Never start, stop, uninstall, clear or otherwise touch it or its data.“

---

## V5 Dateinamen unter `claude/`: alle Stellen mit Namensmuster (Android-Repo)

`git grep` über das ganze Repo (ohne `claude/`, dort liegen keine versionierten Dateien). Treffer gibt es nur in `CLAUDE.md`:

1. **„Reference system“, Z. 74:**
   > - Reference extracts from them are written here to `claude/storyNN_<n>_referenz.md`.
2. **„Files under `claude/`“, Z. 76–86** (Hauptstelle):
   > All files under `claude/` are versioned.
   > - From Story 42 on: story files are named `storyNN_<n>_<dokumentart>.md` (e.g. `story42_1_referenz.md`,
   >   `story42_2_briefing.md`, `story42_3_plan.md`, `story42_4_bericht.md`). `n` counts strictly in the order the
   >   files are created: highest existing number of that story + 1. No fixed number per document type.
   > - Own files only for reference, briefing, plan and report. […]
   > - The answer to a briefing (verifications and plan) always goes to its own plan file
   >   (`storyNN_<n>_plan.md`), never only to the plan-mode file.
   > - Up to Story 41 the old names (`storyNN_briefing.md`, `_referenz.md`, `_plan.md`, `_bericht.md`, …) stay as
   >   they are.
3. **„Workflow“, Z. 89–90** (doppelt, auf Deutsch):
   > - Story-Dateien unter claude/: storyNN_<n>_<art>.md, n = höchste vorhandene
   >   Nummer + 1 (z. B. _1_auszug, _2_briefing, _3_plan, _4_bericht).
4. **„Workflow“, Z. 93–94** (Plan-Datei, inhaltlich doppelt zu 2.):
   > - Antwort auf ein Briefing immer als eigene Plan-Datei, bevor Code geändert
   >   wird. […]

Kleinere Widersprüche: Stelle 2 nennt „reference“, Stelle 3 „auszug“. Stelle 2 sagt „All files under `claude/` are
versioned“, `.gitignore` nimmt aber `/claude/daten/` aus (das steht nur im Workflow, Z. 99–100).
Der Hinweis auf die alten Namen bis Story 41 ist überholt: Seit `ce5211d 53 (clean)` und `99c948f 60 (clean)` sind alle
Story-Dateien entfernt (siehe F12).

Im Desktop-Repo beschreibt keine Stelle ein Namensmuster.

---

## V6 Vergleich mit der Vorlage Stopwatch (Timetrial ergänzend)

| # | Stopwatch regelt | Android-Repo heute | Vorschlag |
|---|---|---|---|
| 1 | `Read`-Deny Keystore-Ordner und `**/keystore.properties`; Bash/PowerShell-Deny `*keystore*` und `*UPLOAD_KEY*` | nichts | **übernehmen, angepasst**: Pfad `//s/accelerate/0pgm/res/keystore/**` und `…/keystore` sowie `//s/accelerate/0pgm/src/accelerate-android/keystore.properties`, `**/keystore.properties`; `*keystore*` für Bash und PowerShell. `*UPLOAD_KEY*`: **nicht übernehmen** (kein Play-Upload-Key im Projekt, YAGNI), siehe F9 |
| 2 | Abschnitt „Secrets“ in `CLAUDE.md` (Keystore-Ordner nie lesen/auflisten, `keystore.properties` nie lesen/schreiben/anlegen/auflisten, nie nach Passwörtern fragen) | fehlt | **übernehmen, angepasst** (Pfad `S:\accelerate\0pgm\res\keystore`). Das Briefing nennt es nicht ausdrücklich, es gehört aber zur Lesesperre (D1) |
| 3 | `.gitignore`: `.claude/settings.local.json` | nur global ignoriert | **übernehmen** (Briefing Pkt. 2) |
| 4 | Deny `*adb*at.wima.accelerate*` (Sperre der Nachbar-App) und Satz in „Device“ | fehlt | **übernehmen, gespiegelt**: `*adb*runners_stopwatch*`, Satz „Both devices also carry WiMa Runner's Stopwatch (`at.wima.runners_stopwatch`) …“ (Briefing Pkt. 3) |
| 5 | PowerShell 5.1 nie zum Schreiben/Umleiten (BOM/UTF-16, Vorfall 09.12.2026) | fehlt | **übernehmen** (Briefing Pkt. 4) |
| 6 | Commit-Stand mit `git status` / `git --no-pager log -1` prüfen; „Do not commit, tag or push“ | nur „Do not commit“ | **übernehmen**, „tag or push“ ergänzen (Briefing Pkt. 4) |
| 7 | Deny `git commit*`, `git push*`, `git tag*` (Bash/PowerShell); Timetrial hat dieselben | fehlt | **Vorschlag übernehmen**, steht aber nicht in den Umsetzungspunkten → **F5** |
| 8 | Deny `*assembleRelease*`, `*bundleRelease*`; „Debug builds only. Never run `assembleRelease`, never sign.“ | fehlt (Release baut Manfred, Tags `vNN-rel`) | **Vorschlag übernehmen** → **F6** |
| 9 | Tastaturregel (nur oberhalb der Tastatur tippen, Vorfall 09.12.2026) | fehlt | **übernehmen** (Briefing Pkt. 4) |
| 10 | Antwort aufs Briefing direkt als Plan-Datei, ohne Plan-Modus; Timetrial: „Den Plan-Modus nicht verwenden, er schreibt keine Dateien.“ | nur „never only to the plan-mode file“ | **übernehmen, angepasst**: Briefing-Wortlaut (jeder Prompt nennt *manual*/*auto*). Timetrials „Modus wird nicht im Prompt genannt“ **nicht übernehmen** (widerspricht dem Briefing) |
| 11 | Funde nebenbei (Timetrial, „Workflow“) | fehlt | **übernehmen** im Briefing-Wortlaut (Briefing Pkt. 4) |
| 12 | Sitzungen (`claude -c` innerhalb einer Epic) | fehlt in beiden Vorlagen | **neu** nach Briefing Pkt. 4 |
| 13 | Namensmuster nur an einer Stelle („Files under `claude/`“), mit Ausnahme `claude/daten/` im ersten Satz | doppelt (V5) | **übernehmen** (Briefing Pkt. 5); dazu `.gitkeep`-Satz (Pkt. 6) |
| 14 | Screenshots und geholte Dateien nur nach `claude/daten/`, nicht nach `C:\Users\…` (12.12.2026) | Screenshot nach `<scratch>\screen.png` | **nicht übernehmen**: steht nicht im Briefing, und Screenshots sind „Nicht ändern“ → **F7** |
| 15 | Daten der eigenen App auf den Testgeräten dürfen jederzeit gelöscht werden (`pm clear`); Installation jederzeit, auch während einer Messung | nicht geregelt | **nicht übernehmen** (nicht im Briefing; würde erlaubte Geräteaktionen ausweiten) |
| 16 | `installDebug` nur mit genau einem Gerät, sonst `adb -s <serial> install -r …` | fehlt | **nicht übernehmen** (nicht im Briefing). Als Fund nebenbei gemeldet, siehe Abschnitt Funde |
| 17 | Hook erlaubt zusätzlich `run-as … ls cache/export` | nur `cat` | **nicht übernehmen**: Hook steht unter „Nicht ändern“ |
| 18 | Timetrial: Plan mit D…/A…/F…, Methoden mit Signatur nennen, Pfadfinder-Regel usw. | – | **nicht übernehmen** (Desktop-Java-Stil, nicht im Briefing) |
| 19 | Timetrial: `Read(//**/*.properties)` und `cat/type/more/findstr *.properties*` | – | **nicht übernehmen**: würde `gradle.properties`, `local.properties` und `.template` sperren. `*keystore*` reicht |

---

## V7 Hook für das CSV-Holen und Konflikte

**Bleibt der Hook funktionsfähig?** Ja. Die neuen Deny-Regeln (`*keystore*`, `*adb*runners_stopwatch*`, ggf. git/Release)
treffen keinen erlaubten Abruf: `adb -s RF8NA2TFH2Y exec-out run-as at.wima.accelerate cat files/… > claude/daten/…`
enthält weder `keystore` noch `runners_stopwatch`. Hook und Deny-Regeln arbeiten unabhängig. Ein Befehl muss beide
passieren, eine Deny-Regel macht den Hook nie lockerer. `settings.json` behält den `hooks`-Block unverändert.
Neu ist nur die `deny`-Liste.
Absicherung: Nach der Umsetzung einen CSV-Abruf vom S20 nach `claude/daten/` ausführen (falls eine Messung auf dem
Gerät liegt) und einen verbotenen Abruf (`pull` ohne `claude/daten/`) blockieren lassen. Beides kommt in den Bericht.

**Konflikte zwischen Deny-Regeln und `CLAUDE.md`:**
- Bestehende Regeln: Keinen Konflikt gefunden. `*adb* shell*rm *` trifft `pm revoke … android.permission.…` nicht
  (nach `rm` folgt kein Leerzeichen). `uninstall`, `am start/force-stop`, `logcat`, `screencap`, `input` werden nicht getroffen.
- **Neue Nebenwirkungen (gewollt, aber zu wissen):**
  - `*keystore*` sperrt auch harmlose Befehle, z. B. `git check-ignore keystore.properties`, `grep keystore app/build.gradle.kts`
    und das Lesen von `keystore.properties.template` über die Shell. Mit dem Read-Werkzeug bleibt die Vorlage lesbar,
    `**/keystore.properties` trifft `.template` nicht → F8.
  - `*adb*runners_stopwatch*` sperrt auch Shell-Befehle, die nur lesen, wenn `adb` und `runners_stopwatch` in derselben
    Zeile stehen, z. B. `cat …/runners_stopwatch/.claude/hooks/adb_fetch_guard.py` oder
    `adb shell pm list packages | grep runners_stopwatch`. Lesen mit dem Read-Werkzeug geht weiter.
  - Die Muster-Regeln sind kein vollständiger Schutz. Ein Befehl mit Glob ohne das Wort (z. B. `cat keystore.prop*`
    enthält `keystore` → gesperrt; `cat key*.properties` → **nicht** gesperrt) kommt durch die Bash-Regel. Die
    `Read`-Deny-Regel gilt nur für die Werkzeuge von Claude Code. Die Regeln schützen vor Versehen, nicht vor Absicht.
    Das sage ich so auch im Bericht.

---

## V8 Stand der App (Android-Repo)

- `app/build.gradle.kts`: `versionCode = 60`, `versionName = "60"` (Z. 33–34). Nach der Umsetzung: **61**.
- Unit-Tests: **31 Dateien** unter `app/src/test`, davon **29 Testklassen** mit `@Test` (`TestReadings.kt`,
  `CalibrationTestData.kt` sind Hilfsdateien). **240 `@Test`-Annotationen** (gezählt mit grep, nicht ausgeführt).
  Keine `androidTest`. Im Build-Ordner liegen keine Testergebnisse. Ob alle 240 grün sind, zeigt erst der
  `test`-Lauf in der Umsetzung.
- Anzeige: `AppVersion.versionLabel()` → „60 (Dev)“ bei Debug. `AppVersionTest` (3 Tests) sichert das Format ab.
- Desktop-Repo zum Vergleich: `pom.xml` Version 2.4, `src/test/java` leer.

---

## Abweichungen vom Briefing (D…)

- **D1** Ein Abschnitt „Secrets“ in `CLAUDE.md` wie in der Stopwatch. Das Briefing nennt für Pkt. 1 nur die
  settings.json-Regeln. Ohne den Satz wüsste Claude Code nicht, warum die Sperre besteht. Erst nach Freigabe.
- **D2** `Read`-Deny zusätzlich für den Keystore-**Ordner** (nicht nur die Datei) wie in der Stopwatch
  (`Read(//s/accelerate/0pgm/res/keystore/**)` und `Read(//s/accelerate/0pgm/res/keystore)`).
- **D3** Bei Pkt. 5 wird auch der überholte Satz „Up to Story 41 the old names … stay as they are“ gestrichen
  (es gibt keine solchen Dateien mehr) → F12.
- **D4** Ort der Story-Dateien: Briefing und Plan liegen im Desktop-Repo (dort ist `claude/` ignoriert). Nach der
  Android-Regel gehören sie versioniert nach `accelerate-android/claude/` → F1/F3.

## Annahmen (A…)

- **A1** „Android-Repo“ = `S:\accelerate\0pgm\src\accelerate-android`. Dort gelten Umsetzung, Version, Build und Gegenprobe.
- **A2** Die Story heißt im Commit wie bisher „61: Story A60 – Prozess-Nachzug aus der Stopwatch“ (Version 61,
  Story 60). In der Historie gibt es keine `story60_*`-Dateien → F13.
- **A3** Die Wildcard-Syntax der Deny-Regeln wird 1:1 aus der Stopwatch übernommen (`Bash(*…*)`, `Read(//s/…)`).
  Dort funktioniert sie. Die Gegenprobe zeigt, ob sie auch hier greift.
- **A4** Die nicht committete `CLAUDE.md`-Ergänzung („Nicht ändern“, 05.12.2026) bleibt erhalten und geht in den
  Story-Commit → F3.

## Offene Fragen (F…). Ich habe keine davon selbst entschieden

- **F1 Ziel-Repo und Sitzungsort.** Die Sitzung lief im eingefrorenen Desktop-Repo. Dort darf ich nur nach `claude/`
  schreiben. Die Android-`CLAUDE.md` verbietet umgekehrt, ins Desktop-Repo zu schreiben. Soll die Umsetzung in einer
  **neuen Sitzung im Android-Repo** laufen (`cd …\accelerate-android`, frisch, da neue Epic)? Erst dort gelten
  `.claude/settings.json` und Hook für die Gegenprobe. Aus der Desktop-Sitzung heraus wäre die Gegenprobe wertlos,
  weil die Regeln nur im Projekt mit `.claude/settings.json` greifen.
- **F2 GitHub-Remote fehlt.** Das Android-Repo hat kein `origin`. Abnahmetest 5 (Push nach GitHub, Tag sichtbar) und
  die V1-Prüfung „alle Tags gepusht“ gehen erst, wenn Manfred das Remote `github.com/mpunktw2/accelerate` einrichtet.
  Sollen dann alle 23 Tags gepusht werden, auch `mess-0x1f` (TEMP)? Siehe Fund N2.
- **F3 Nicht committete `CLAUDE.md`-Änderung.** Seit 05.12. liegt im Android-Repo eine Ergänzung („Nicht ändern“) ohne Commit.
  Soll sie mit Story 60 committet werden (A4)? Wohin sollen `story60_1_briefing.md` und `story60_2_plan.md`:
  nach `accelerate-android/claude/` kopieren (versioniert) oder im Desktop-Repo lassen?
- **F4 Modus.** Das Briefing sagt „manual“ für den Plan, der Prompt sagt „auto, unbeaufsichtigt“. Ich habe nach dem Prompt
  gearbeitet. Gilt für die Umsetzung „auto“, wie im Briefing?
- **F5 git-Sperre.** Sollen die Deny-Regeln `git commit*`, `git push*`, `git tag*` (Bash/PowerShell) aus der Stopwatch
  übernommen werden? Das Briefing verlangt den Satz „Claude Code committet nicht“, „Out of Scope“ verbietet aber den
  Umbau über die Punkte hinaus. Empfehlung: übernehmen. `git status`, `log`, `diff`, `check-ignore` bleiben frei.
- **F6 Release-Sperre.** Sollen `*assembleRelease*` / `*bundleRelease*` gesperrt werden, mit dem Satz „Debug builds only,
  never sign“ in „Build and install“? Empfehlung: übernehmen. Release baut nur Manfred, die Sperre passt zur Keystore-Sperre.
- **F7 Ort der Screenshots.** Android: `<scratch>\screen.png`. Stopwatch: nur `claude/daten/` (Manfred, 12.12.2026).
  Angleichen? Laut Briefing gehören Screenshots zu „Nicht ändern“. Ohne Freigabe bleibt es, wie es ist.
- **F8 Nebenwirkung von `*keystore*`.** Damit sind auch `git check-ignore keystore.properties` und `grep keystore` gesperrt
  (V7). Für die Abnahme reicht `git status`. Einverstanden?
- **F9 Umfang der Keystore-Regeln.** Reicht `Read(**/keystore.properties)` plus Ordner? Oder zusätzlich `Read(**/*.jks)`
  bzw. `Read(**/*.keystore)` als Absicherung, falls der Keystore einmal woanders liegt? `*UPLOAD_KEY*` lasse ich weg (V6 #1).
- **F10 Ort der Tastaturregel.** Vorschlag: in „Device“ direkt unter der Regel zu simulierten Eingaben, wie in der Stopwatch.
  Den Vorfall vom 09.12.2026 aus der Stopwatch nennen oder nicht?
- **F11 Wortlaut Sitzungen.** „Innerhalb einer Epic mit `claude -c` weiterführen, eine neue Epic frisch starten.“
  Woran erkennt Claude Code eine neue Epic? Nur am Prompt („Neue Epic“)? Vorschlag: Das sagt der Prompt.
- **F12 Alte Namen bis Story 41.** Seit den Clean-Commits gibt es keine Story-Dateien mehr. Den Satz streichen (D3) oder
  behalten?
- **F13 Story-Kennung.** Bisher hießen die Android-Stories „A47 … A63“. Gibt es „A60“ schon im Design-Projekt? Wie lautet
  die Commit-Zeile (Vorschlag A2)? Das betrifft nur Manfreds Commit-Nachricht.
- **F14 `.gitkeep` und „All files under `claude/` are versioned“.** Vorschlag für den ersten Satz der Hauptstelle:
  „All files under `claude/` are versioned, except `claude/daten/` (git-ignored). `claude/.gitkeep` keeps the folder and
  stays when the story files are removed (`git rm`) in a clean commit.“ Passt der Wortlaut?

---

## Geplante Änderungen (erst nach Freigabe, im Android-Repo)

1. **`.claude/settings.json`**, nur die `deny`-Liste ergänzen, `hooks` unverändert:
   ```
   "Bash(*adb*runners_stopwatch*)", "PowerShell(*adb*runners_stopwatch*)",
   "Bash(*keystore*)", "PowerShell(*keystore*)",
   "Read(//s/accelerate/0pgm/res/keystore/**)", "Read(//s/accelerate/0pgm/res/keystore)",
   "Read(//s/accelerate/0pgm/src/accelerate-android/keystore.properties)", "Read(**/keystore.properties)"
   ```
   je nach F5/F6/F9 zusätzlich: `git commit*`, `git push*`, `git tag*`, `*assembleRelease*`, `*bundleRelease*`, `**/*.jks`.
   Geschrieben wird mit dem Edit-Werkzeug (UTF-8, ohne BOM). Danach JSON-Prüfung mit `python -I -m json.tool`.
2. **`.gitignore`**: Zeile `.claude/settings.local.json` mit Kommentar am Ende.
3. **`CLAUDE.md`** (Edit-Werkzeug):
   - „Working with the owner“: „Do not commit, tag or push …“ und die Commit-Stand-Regel (Wortlaut Stopwatch);
     Funde nebenbei (Wortlaut Briefing).
   - „Code conventions“: PowerShell-5.1-Regel als erster Punkt (Wortlaut Stopwatch, angepasst).
   - „Device“: „Both devices also carry WiMa Runner's Stopwatch (`at.wima.runners_stopwatch`). Never start, stop,
     uninstall, clear, operate or otherwise touch it or its data; `.claude/settings.json` denies every adb command that
     contains `runners_stopwatch`.“ Dazu die Tastaturregel (F10).
   - Neuer Abschnitt „Secrets“ (D1).
   - „Files under `claude/`“: die **einzige** Stelle für das Namensmuster, mit `.gitkeep`-Satz (F14). Modi und Plan-Datei
     („Each prompt names *manual* or *auto*. No plan mode – it writes no files; the plan is always its own file
     `claude/storyNN_<n>_plan.md`.“), dazu Sitzungen (F11).
   - „Reference system“ Z. 74: Verweis statt Muster („… written to `claude/` (names see Files under `claude/`)“).
   - „Workflow“: Z. 89–90 streichen, Z. 93–94 auf den Verweis kürzen. Die „Nicht ändern“-Regel bleibt.
4. **`claude/.gitkeep`** leer anlegen. Ob `git status` es als neue Datei zeigt, prüfe ich.
5. **`app/build.gradle.kts`**: `versionCode = 61`, `versionName = "61"`, sonst nichts.
6. **Prüfen:** `.\gradlew.bat test` (JBR-Präfix) muss grün sein, Anzahl gegen die 240 aus V8. `assembleDebug`, `installDebug`
   bzw. `adb -s RF8NA2TFH2Y install -r …`, Start am S20, Screenshot mit „61 (Dev)“, logcat ohne Fehler.
7. **Gegenprobe Keystore** (Datei bleibt, wo sie ist, und behält ihren Namen): Read-Werkzeug auf `keystore.properties`,
   Bash `cat keystore.properties`, PowerShell `Get-Content keystore.properties` bzw. `type`. Alle drei müssen abgewiesen
   werden, die Meldungen kommen wörtlich in den Bericht. Zusätzlich die Sperre der Stopwatch-App testen, ohne sie zu
   berühren: z. B. `adb -s RF8NA2TFH2Y shell am start -n at.wima.runners_stopwatch/.MainActivity` muss **abgewiesen** werden.
   Gesperrte Befehle laufen nicht, es besteht also kein Risiko.
8. **`git status`**: erwartet geänderte `CLAUDE.md`, `.claude/settings.json`, `.gitignore`, `app/build.gradle.kts`,
   neu `claude/.gitkeep` (und je nach F3 die Story-Dateien). **Nicht** `.claude/settings.local.json`.

## Nicht ändern: womit jeder Punkt abgesichert ist

| Punkt | Absicherung |
|---|---|
| App-Code, Ressourcen, Tests, Testdaten (außer Version) | `git diff --stat` im Bericht: unter `app/` nur `app/build.gradle.kts`, nur 2 Zeilen; 240 Unit-Tests grün; `AppVersionTest` |
| Erlaubte Geräteaktionen (install, start, logcat, Screenshot, Eingaben in der eigenen App) | **kein Test**. Gegenprobe am S20 in Schritt 6 (alle fünf Aktionen einmal ausführen) |
| CSV-Holen per Hook nach `claude/daten/` | **kein automatischer Test**. `git diff` zeigt den Hook unverändert; Gegenprobe V7 (erlaubter und verbotener Abruf) |
| Hook (Inhalt und Wirkung) | `git diff --stat .claude/hooks` leer; `hooks`-Block in `settings.json` byte-gleich (Diff im Bericht) |
| Build-Befehle, JDK-Regel, Versionsregel, Konventionen in `CLAUDE.md` | **kein Test**. `git diff CLAUDE.md` im Bericht zeigt, dass diese Zeilen unverändert sind |
| Keystore-Datei und `keystore.properties` | nicht gelesen, nicht umbenannt, nicht verschoben. Gegenprobe Schritt 7. `git status --ignored` zeigt `keystore.properties` weiter als ignoriert (vor der neuen Sperre prüfen, danach ist `check-ignore keystore…` gesperrt) |
| Vorlagen-Repos Stopwatch und Timetrial | nur gelesen; `git status` vorher/nachher (siehe unten) |

Es scheint keine Änderung an einem dieser Punkte nötig.

## Funde nebenbei (gemeldet, nicht behoben)

- **N1** `.claude/settings.local.json` (Android) enthält die weite Allow-Regel `PowerShell(Get-Content *)` und alte
  Einmal-Befehle mit festen Scratchpad-Pfaden. Die Datei ist nicht versioniert und gehört Manfred. Nur zur Info.
- **N2** Der Tag `mess-0x1f` („mess: 0x1F-Auswahl (TEMP)“) zeigt auf `c82a933`, einen Commit außerhalb von `main`.
  Beim ersten `git push --tags` käme er nach GitHub (F2).
- **N3** In `CLAUDE.md` „Build and install“ steht `installDebug` ohne Hinweis auf mehrere Geräte. Mit S20 und Tab A
  zugleich schlägt es fehl oder installiert auf beiden. Die Stopwatch hat dafür eine Regel (V6 #16).
- **N4** Die Versionszeile in „Code conventions“ hängt mitten im Satz „(debug; Story 51, addendum 2)“ an. Das ist nur
  Lesbarkeit, ändert nichts und gehört zu „Nicht ändern“ (Versionsregel).

## `git status` der Vorlagen-Repos (zum Schluss, nur lesend, mit `--no-optional-locks`)

Stopwatch `S:\runners_stopwatch\0pgm\src\runners_stopwatch`:
```
## main...origin/main
```
sauber, HEAD `0ab46b4 23 (clean)`. **Unverändert.**

Timetrial `S:\timetrial\0pgm\src\timetrial`:
```
## main...origin/main
?? claude/mvcPrinzip.docx
?? claude/review_m15_gesamt.md
```
HEAD `67ec99d`. **Unverändert durch diese Sitzung.** Die zwei nicht versionierten Dateien gab es schon vorher:
`mvcPrinzip.docx` ist vom 15.10.2025, `review_m15_gesamt.md` vom 16.12.2026 10:01. In Timetrial habe ich nichts angelegt.

Zusätzlich: Android-Repo `## main`, ` M CLAUDE.md` (schon vor der Sitzung so, siehe V1). Desktop-Repo: sauber, `claude/`
ist ignoriert, die neue Plan-Datei erscheint also nicht in `git status`.

---

**STOPP.** Keine Umsetzung, keine Änderung an `CLAUDE.md`, `settings.json`, `.gitignore` oder der App. Weiter erst nach
Freigabe und Antwort auf F1–F14.
