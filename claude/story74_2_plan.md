# Story 74 – Allgemeine Claude-Code-Regeln für alle Repos: Plan

Stand 18.12.2026, Antwort auf `claude/story74_1_briefing.md`.

**Ist-Stand geprüft:**
- `git status`: sauber; neu ist nur `claude/story74_1_briefing.md`.
- `git --no-pager log -1`: `e4a22a4 62: Story A72 - Leistung im Hanteltraining`.

**Nichts geändert:** weder im Repo (außer dieser Datei) noch in `%USERPROFILE%\.claude\` noch in anderen Repos. In fremden
Repos wurde nur gelesen (Dateien, `.gitignore`, `git log -1` im alten Stopwatch-Ordner).

---

## V1 – Ist-Stand der Benutzer-Dateien (`C:\Users\mpunk\.claude\`)

- **`CLAUDE.md`:** gibt es **nicht**.
- **`settings.json`:** gibt es (76 Bytes). Vollständiger Inhalt, kein Schlüssel und kein Token darin:
  ```json
  {
    "model": "opus",
    "autoUpdatesChannel": "latest",
    "theme": "light"
  }
  ```
  Es gibt dort keine `permissions` und keine `hooks`. **Kein Projekt hat dort etwas eingetragen**, auch Stopwatch nicht.
- **Sonst im Ordner:**
  - Verwaltungsdateien von Claude Code: `history.jsonl`, `projects/`, `plugins/`, `skills/`, `backups/`, `sessions/` u. a.
  - Kein Ordner `hooks/`.
  - `.credentials.json` ist die Anmeldung von Claude Code. Ich habe die Datei **nicht gelesen**, nur ihr Vorhandensein gesehen.
- **Skill:** Der Skill `story-prozess-design-umsetzung` liegt synchronisiert unter `plugins/synced/…/story-prozess-design-umsetzung~g2/`.
  Er enthält den Abschnitt „Wissen über Projekte hinweg (ab 18.12.2026)“ (gelesen).

## V2 – Ist-Stand Accelerate (Stand v62)

### `CLAUDE.md`

| Abschnitt / Regel | Einordnung | Begründung |
|---|---|---|
| Project (Kotlin, Compose, Paket, WT901) | projektspezifisch | beschreibt nur diese App |
| Owner treats code as black box; tests on device | projektspezifisch (Profil Blackbox) | Timetrial ist Profil Mitverantwortung (Diff-Review) |
| Reports in German, plain language | **allgemein** (Deutsch) / projektspezifisch („was am Telefon tun“) | Deutsch gilt überall; die Telefon-Sprache nur für Blackbox |
| KISS/YAGNI, exactly the briefing's scope, deviations approved first | allgemein-Kandidat, **bleibt** (nicht in der Backlog-Liste) | steht auch in Timetrial; laut Skill gehören Code-Konventionen in die Repo-`CLAUDE.md` |
| Do not commit, tag or push | **allgemein** | Backlog-Liste; gleich in Stopwatch und Timetrial |
| Commit state: check `git status` / `git log -1` | **allgemein** | Backlog-Liste; gleich in Stopwatch und Timetrial |
| Findings on the side | **allgemein** (mit Vorbehalt, siehe V3 Timetrial) | Backlog-Liste |
| Never write/redirect files with PowerShell 5.1 | **allgemein** (Windows) | Backlog-Liste; gleich in Stopwatch und Timetrial |
| Comments/logs/errors in English | allgemein-Kandidat, **bleibt** | Code-Konvention, laut Skill in die Repo-`CLAUDE.md`; nicht in der Backlog-Liste |
| No silent paths; no test hooks; constants | allgemein-Kandidat, **bleibt** | wie oben |
| Logging tag `Accelerate` | projektspezifisch | Tag der App |
| Unit tests with `gradlew test` | Android | Werkzeug |
| `continue`/`break` allowed | projektspezifisch (Profil Blackbox) | Timetrial verbietet es |
| Version rule (N, versionCode/versionName, „(Dev)“) | projektspezifisch | „Nicht ändern“ |
| Build and install (AGP/Gradle/JDK/JBR, `.\gradlew.bat`, local.properties, adb-Pfade) | Android / projektspezifisch | „Nicht ändern“ (Build/JDK) |
| Debug builds only, never sign | Android | nur Android-Repos haben Release-Signierung |
| Device: Testgeräte mit Seriennummern | projektspezifisch | „Nicht ändern“ |
| Device: Stopwatch-App nicht anfassen | projektspezifisch | „Nicht ändern“ |
| Device: `-s <serial>`, erlaubte Aktionen, Eingaben nur in eigener App, Tastaturregel, Teilen-Dialog mit BACK, private Geräte, Holen nur nach `claude/daten/` | Android (Wortlaut mit Paketname) | siehe V5 |
| Secrets: `S:\accelerate\0pgm\res\keystore` | projektspezifisch | „Nicht ändern“ (eigener Keystore-Pfad) |
| Secrets: `keystore.properties` (repo root) nie lesen/schreiben/anlegen/listen | **allgemein** (Lesen) / Android (Schreiben/Anlegen) | Lesen von Zugangsdaten: Backlog-Liste; die Datei selbst gibt es nur in Android-Repos |
| Reference system (Desktop, Bridge read-only) | projektspezifisch | |
| Files under `claude/`: Namensschema, eigene Dateien nur für Referenz/Briefing/Plan/Bericht | allgemein-Kandidat, **bleibt** | „Nicht ändern“ nennt „Dateien unter `claude/`“ (siehe D1) |
| Files under `claude/`: Modi manual/auto im Prompt, kein Plan-Modus, Plan als eigene Datei | **allgemein** (kein Plan-Modus, Plan als Datei) / projektspezifisch („Prompt nennt den Modus“) | Timetrial: Modus wird **nicht** im Prompt genannt (V3) |
| Files under `claude/`: Sessions `claude -c`, „Neue Epic“ | allgemein-Kandidat, **bleibt** | nicht in der Backlog-Liste |
| Workflow: Auszug nur lesen, „angesehen / weggelassen“ | allgemein-Kandidat | siehe V7 |
| Workflow: Plan-Datei vor Code, Abweichungen erst nach Freigabe | **allgemein** | Backlog-Liste (Plan immer als eigene Datei) |
| Workflow: Bericht; Abnahme/Messungen/Nachträge als Abschnitte | allgemein-Kandidat | siehe V7 |
| Workflow: Version +1 je Story | projektspezifisch | Versionsregel, „Nicht ändern“ |
| Workflow: Kein Commit | **allgemein** | doppelt zu oben |
| Workflow: Messdateien in `claude/daten/`, selbst holen | projektspezifisch | Geräte und Hook |
| Workflow: Praxistermine, Algorithmen gegen CSVs, Sensor-Einstellungen | projektspezifisch | Messprojekt |
| Workflow: „Nicht ändern“ (Plan, Bericht, unvermeidliche Änderung melden) | **allgemein** | Backlog-Liste; gleich in Stopwatch und Timetrial |

### `.claude/settings.json` (versioniert)

| Regel | Einordnung | Begründung |
|---|---|---|
| `Bash/PowerShell(*adb* push*)`, `(*adb* shell*rm *)`, `(*adb* shell*settings put*)`, `(*adb*reboot*)` | Android | nur Android-Repos nutzen adb; siehe V5 |
| `Bash/PowerShell(*adb*runners_stopwatch*)` | projektspezifisch | „Nicht ändern“ (Sperre der Stopwatch-App) |
| `Bash/PowerShell(*assembleRelease*)`, `(*bundleRelease*)` | Android | siehe V5 |
| `Bash/PowerShell(*keystore*)` | **allgemein** (Zugangsdaten) | gleich in Stopwatch |
| `Bash/PowerShell(git commit*)`, `(git push*)`, `(git tag*)` | **allgemein** | gleich in Stopwatch und Timetrial |
| `Read(//s/accelerate/0pgm/res/keystore/**)`, `Read(//s/accelerate/0pgm/res/keystore)` | projektspezifisch | „Nicht ändern“ (eigener Keystore-Pfad) |
| `Read(//s/accelerate/0pgm/src/accelerate-android/keystore.properties)` | projektspezifisch | eigener Pfad; durch die allgemeine Regel zusätzlich abgedeckt |
| `Read(**/keystore.properties)`, `Read(**/*.jks)`, `Read(**/*.keystore)` | **allgemein** | Zugangsdaten |
| `hooks.PreToolUse` mit `adb_fetch_guard.py` | projektspezifisch | „Nicht ändern“; der Hook enthält Paketname und Pfad `accelerate-android/claude/daten` |

### `.claude/settings.local.json` (nicht versioniert, steht in `.gitignore`)

Darin stehen nur `allow`-Regeln aus früheren Sitzungen: WebFetch für drei Domains und einzelne alte PowerShell-Befehle.
Sie sind projektspezifisch und lokal. Diese Story fasst die Datei nicht an.

## V3 – Alle Repos auf `S:\` mit `CLAUDE.md`

**Wie gesucht:**
- Nur in den Quellordnern `S:\*\0pgm\src\*` und `S:\garminFit`, Tiefe ≤ 4, ohne Build-Ordner.
- Die `res`-Ordner habe ich bewusst ausgelassen, damit kein Keystore-Ordner gelistet wird.
- Ein erster Suchbefehl, der das Wort „keystore“ zum Ausschließen enthielt, wurde von der Deny-Regel `Bash(*keystore*)`
  abgewiesen. Das ist ein Beleg, dass die Regel wirkt; siehe auch die Nebenwirkung in V6.

| Repo | `CLAUDE.md` | `.claude/settings.json` | Git |
|---|---|---|---|
| `S:\accelerate\0pgm\src\accelerate-android` | ja | ja (+ Hook, + local) | ja |
| `S:\accelerate\0pgm\src\accelerate` (Desktop, eingefroren) | ja, 7 Zeilen | nein | ja |
| `S:\accelerate\0pgm\src\Wt901BleBridge` (eingefroren) | ja, 7 Zeilen | nein | ja |
| `S:\runners_stopwatch\0pgm\src\runners_stopwatch` | ja | ja (+ Hook, + local) | ja |
| `S:\timetrial\0pgm\src\timetrial` | ja | ja (+ local) | ja |
| `S:\runners_stopwatch\0pgm\src\runners_stopwatch1` | nein | nein | ja (alte Kopie, letzter Commit `efbd02f` 04.12.2026) |
| `S:\energieTempEkzKosten\0pgm\src\energieTemp` (+ Versionsordner `energieTemp25…38`) | nein | nein | nein (Versionsordner, `readme.txt`) |
| `S:\garminFit` | nein | nein | nein |

**Traindoc** liegt nicht auf `S:` (nicht gefunden), siehe F5.

### Widersprüche und mögliche Schäden je Repo

**Stopwatch** (`runners_stopwatch/CLAUDE.md`, `.claude/settings.json`):
- Kein Widerspruch. Die allgemeinen Regeln stehen dort fast wörtlich wie in Accelerate:
  - Commit (Z. 17–20)
  - PowerShell (Z. 23–25)
  - Plan-Datei, kein Plan-Modus (Z. 114–122)
  - „Nicht ändern“ (Z. 128–136)
- Settings: `git commit/push/tag`, `*keystore*` und `Read(**/keystore.properties)` sind schon da.
- **Neu käme hinzu:** `Read(**/*.jks)`, `Read(**/*.keystore)` und die `*.kdbx`-Regeln. Das schadet nicht: Im Repo gibt es
  keine solchen Dateien.
- Stopwatch hat zusätzlich `Bash/PowerShell(*UPLOAD_KEY*)`. Das bleibt dort, denn es ist eine neue Regel für alle anderen
  (Out of Scope).
- „Funde nebenbei“ fehlt in Stopwatch. Durch die allgemeine Regel gälte es dort neu, und das passt zum Skill.

**Timetrial** (`timetrial/CLAUDE.md`):
- **Widerspruch Modus:** Z. 14–15 sagt „Der Modus wird nicht im Prompt genannt, Manfred stellt ihn ein. Auszug, Plan,
  Umsetzung und Nachträge laufen in auto.“ Accelerate dagegen: „each prompt names manual or auto“.
  → Die Regel „Prompt nennt den Modus“ darf **nicht** allgemein werden. Allgemein nur: kein Plan-Modus; der Plan ist
  immer eine eigene Datei.
- **Widerspruch Funde nebenbei:** Z. 20–24 und 41–55 (Pfadfinder-Regel): Bestimmte Verstöße werden **sofort ohne Frage**
  bereinigt. Die Accelerate-Regel sagt „nie ungefragt“.
  → Die allgemeine Regel braucht den Vorbehalt „sofern die Repo-`CLAUDE.md` nichts anderes festlegt“ (siehe F2).
- **Programmierstil:** Z. 62 verbietet `continue`/`break`, Accelerate erlaubt sie. Das bleibt projektspezifisch, wird
  also nicht allgemein. Kein Konflikt.
- **Dateinamen:** Z. 11 verwendet `storyNNN_<n>_<art>.md` (dreistellig). Eine allgemeine Namensregel müsste die Stellenzahl
  offen lassen. Ich schlage vor, sie gar nicht allgemein zu machen (D1).
- **Settings:** `Read(//**/*.properties)` (alle Properties-Dateien) und `git commit/push/tag` gibt es schon.
  `*keystore*`, `*.jks` und `*.kdbx` kämen neu hinzu; kein Schaden.
- **Keine Schäden** durch die geplanten allgemeinen Regeln.

**Desktop `accelerate` und `Wt901BleBridge`** (eingefroren):
- Die Bridge sagt „Claude Code does not write into this repository … this repo has no `claude/` folder“.
- Der allgemeine Prozessteil (Plan-Datei unter `claude/`) würde dort nicht passen, wenn er ohne Bedingung formuliert ist.
  → Der Prozessteil der Benutzer-`CLAUDE.md` gilt nur „in Repos, die nach dem Story-Prozess arbeiten (Briefings unter
  `claude/`)“. Ein eingefrorenes Repo arbeitet so nicht.
- Sperren (git, Zugangsdaten) schaden dort nicht.

**EnergieTemp** (kein Git, keine `CLAUDE.md`):
- Die allgemeinen Regeln wären dort die einzigen.
- „`git status` prüfen“ ist ohne Git sinnlos, schadet aber nicht.
- Es gibt `src/main/resources/properties/energieTemp.properties` und `version.properties`. Eine allgemeine Sperre
  `*.properties` würde dort das Lesen von `version.properties` verhindern. Darum keine allgemeine `*.properties`-Sperre
  (V6).

**garminFit, `runners_stopwatch1`:** keine `CLAUDE.md`, kein Konflikt.

**Traindoc:** laut Skill „Manfreds eigener Code und Prozess“. Dort würde der allgemeine Story-Prozess stören, wenn er ohne
Bedingung gilt. Mit der Bedingung „nur in Repos mit Story-Prozess“ ist er dort unwirksam. Die Sperren (kein Commit
durch Claude Code, keine Zugangsdaten) gelten aber auch dort. Siehe F5.

## V4 – Wirkung in Claude Code (Beleg)

Quelle: offizielle Doku, gelesen am 18.12.2026: `code.claude.com/docs/en/memory`, `…/settings`, `…/permissions`, `…/hooks`.
Die Zitate unten sind wörtlich.

1. **`CLAUDE.md` – beide Ebenen werden geladen, nichts wird überschrieben:**
   - Die Benutzer-`CLAUDE.md` `~/.claude/CLAUDE.md` gilt für „all projects“.
   - „All discovered files are concatenated into context rather than overriding each other.“
   - Die Reihenfolge geht von breit nach spezifisch: „a project instruction appears in context after a user instruction.“
   - Bei Widerspruch gibt es **keine** feste Vorrangregel. Die Doku warnt, dass Claude dann eine Regel beliebig wählen kann
     (sinngemäß, nicht wörtlich geprüft).
   → Darum muss die Benutzer-`CLAUDE.md` selbst sagen: „Wo die Repo-`CLAUDE.md` ausdrücklich etwas anderes festlegt, gilt
   die Repo-`CLAUDE.md`.“ Und echte Widersprüche (V3 Timetrial) vermeiden.
2. **Settings – Listen werden zusammengeführt, ein Deny gilt überall:**
   - „When you set the same list key, such as `permissions.allow`, in more than one file, Claude Code combines the lists
     instead of picking one.“
   - „Rules are evaluated in order: deny, then ask, then allow. The first match in that order determines the outcome.“
   - „An allow rule can't carve an exception out of a deny rule.“
   → Ein Deny in der Benutzer-`settings.json` wirkt in **jedem** Repo, und kein Repo kann ihn per `allow` aufheben.
     Doppelte Regeln (Benutzer- und Repo-Ebene) schaden nicht.
   - Rangfolge der Einstellungen sonst: managed, Kommandozeile, project local, shared project, user.
3. **Hooks – Ebenen addieren sich:**
   - „Hook entries merge across settings levels rather than replacing each other.“
   - Derselbe Hook in mehreren Dateien läuft einmal.
   → Der Accelerate-Hook bleibt im Repo. In die Benutzer-Datei kommt **kein** Hook, weil das nicht geplant ist.
4. **Read-Deny und Bash:**
   - „Read and Edit deny rules apply to Claude's built-in file tools. In a Bash command Claude Code can analyze, they can
     also apply to redirection targets and file commands it recognizes, such as `cat`, `head`, `tail`, `sed`, and `tee`.“
   - Einschränkung: „In Bash, some commands can still read or change a denied file“ (z. B. `grep -r`, Skripte).
   → Darum bleiben die Bash-/PowerShell-Regeln mit `*keystore*` zusätzlich nötig.
   - Selbst beobachtet in dieser Sitzung: Ein `sed` auf eine Datei wurde mit Verweis auf die Read-Deny-Regel
     `//s/accelerate/0pgm/res/keystore/**` abgewiesen, weil der Zielordner nicht auflösbar war.
5. **Pfad-Syntax in der Benutzer-`settings.json`:**
   - Laut Doku (Zusammenfassung, nicht wörtlich gelesen) bedeutet `//pfad` absolut ab Laufwerkswurzel und `~/pfad` ab dem
     Benutzerordner.
   - Ein `/pfad` bezieht sich auf den Ort der Einstellungsdatei, bei der Benutzerebene also auf `~/.claude/`.
   - Wie ein `**/…` ohne Präfix auf Benutzerebene verankert ist, ist nicht eindeutig belegt.
   → Vorschlag: In der Benutzer-`settings.json` Read-Regeln als `//**/keystore.properties` usw. schreiben. Das ist absolut
     und gilt auf jedem Laufwerk, so wie Timetrial schon `Read(//**/*.properties)` verwendet. Die Gegenprobe A prüft es.

**Gegenprobe-Plan (Ergänzung zu Gegenprobe A):** Damit sicher die **Benutzer**-Ebene wirkt und nicht die Repo-Regel:
- **Read-Deny:** In Accelerate und Stopwatch `Read` auf eine Datei `claude/daten/probe.kdbx`, die es nicht gibt.
  - Erwartet: „denied“, nicht „file not found“.
  - Grund: `*.kdbx` gibt es nur in der Benutzer-Datei.
- **Bash-Deny:** In Stopwatch `Read` auf `x.jks`. Erwartet abgewiesen, denn `*.jks` steht in Stopwatch nicht im Repo.
- **Benutzer-`CLAUDE.md`:** Auf „Welche allgemeinen Regeln gelten?“ werden die Regeln aus der Benutzer-`CLAUDE.md` genannt
  (Briefing).
- `keystore.properties` und `git commit --dry-run` wie im Briefing.

## V5 – Android-Regeln: Benutzer-Dateien oder Repo?

**Vorschlag: im Repo lassen (Variante A).**

Begründung:
- Es gibt nur zwei Android-Repos (Accelerate, Stopwatch). Beide haben die Regeln schon, wörtlich fast gleich.
- Die Regeln hängen fast alle an Projektdaten: Paketname der eigenen bzw. der fremden App, Seriennummern, Hook-Pfad,
  `claude/daten`. Ein allgemeiner Abschnitt „Nur in Android-Repos“ müsste sie entweder weglassen und damit verwässern, oder
  Claude Code müsste in jedem Repo erst prüfen, ob er gilt.
- Der Skill sagt im Baustein Android selbst: „Regeln in der `CLAUDE.md` (Abschnitt ‚Device‘), riskante Befehle zusätzlich
  per Deny-Regeln bzw. Hook sperren“. Das meint die Repo-`CLAUDE.md`.
- „Nicht ändern“ schützt Geräte, Seriennummern, Stopwatch-Sperre und Hook ohnehin.

**Variante B (nur falls gewünscht, F3):**
- Tastaturregel, `-s <serial>` und Inselgeräte als drei Sätze in der Benutzer-`CLAUDE.md` unter „Nur in Android-Repos“.
- Die Deny-Regeln `*adb* push*`, `*adb* shell*rm *`, `*adb* shell*settings put*`, `*adb*reboot*`, `*assembleRelease*` und
  `*bundleRelease*` in die Benutzer-`settings.json`.

**Schaden der Android-Denies in Nicht-Android-Repos:**
- **Keiner gefunden.** Timetrial und EnergieTemp sind Maven/JavaFX ohne adb.
- `*assembleRelease*` und `*bundleRelease*` treffen auch jeden Befehl, der das Wort nur enthält, etwa ein `grep` danach.
  Das passiert heute schon in den Android-Repos und ist harmlos.
- `*adb*reboot*` würde auch einen Befehl treffen, in dem „adb“ und „reboot“ zufällig beide vorkommen. In Nicht-Android-Repos
  ist das unwahrscheinlich.

## V6 – Zugangsdaten: allgemeine Regeln

**Vorschlag für die Benutzer-`settings.json` (`permissions.deny`):**

| Regel | Zweck |
|---|---|
| `Read(//**/keystore.properties)` | Signierdaten Android (alle Repos, jedes Laufwerk) |
| `Read(//**/*.jks)`, `Read(//**/*.keystore)` | Keystore-Dateien |
| `Read(//**/*.kdbx)` | KeePass-Datenbanken (neu laut Backlog) |
| `Bash(*keystore*)`, `PowerShell(*keystore*)` | Bash/PowerShell-Zugriffe, die Read-Deny nicht erkennt (V4.4) |
| `Bash(*.kdbx*)`, `PowerShell(*.kdbx*)` | dasselbe für KeePass (neu laut Backlog) |
| `.env`: siehe F4 | |

**Was legitime Arbeit blockieren würde:**
- **`*.properties` allgemein: nein, nicht vorschlagen.** Das würde blockieren:
  - in Accelerate und Stopwatch: `gradle.properties` und `local.properties` (`sdk.dir`, in `CLAUDE.md` erwähnt) bei
    Build-Problemen,
  - in EnergieTemp: `version.properties`.
  Timetrial behält seine eigene Regel `Read(//**/*.properties)` im Repo.
- **`Bash(*keystore*)`** blockiert jeden Befehl, der das Wort enthält, auch harmlose (`grep -n keystore build.gradle.kts`,
  ein `find` mit Ausschluss eines Keystore-Ordners, siehe V3). Das ist heute in Accelerate und Stopwatch schon so. In
  Timetrial und EnergieTemp gibt es keinen Keystore, dort also kein Nachteil. Das Write- und Edit-Werkzeug sind nicht
  betroffen; ein Plan mit dem Wort „keystore“ kann weiter geschrieben werden.
- **`*.kdbx`:** In keinem Repo auf `S:` gibt es eine solche Datei (geprüft in Timetrial; in Accelerate und Stopwatch
  steht sie nicht im Baum). Kein Nachteil.
- **`.env`:** In keinem Repo gefunden. Eine Regel würde heute nichts blockieren (F4).

## V7 – Plan der Verschiebung

### Schritt A: neu in die Benutzer-`CLAUDE.md` (`C:\Users\mpunk\.claude\CLAUDE.md`, neue Datei, UTF-8 ohne BOM)

Wortlaut-Vorschlag, englisch wie die Accelerate- und Stopwatch-`CLAUDE.md` (Sprache: F1):

```markdown
# General rules for Claude Code (all of Manfred's repositories)

These rules apply in every repository. The repository's `CLAUDE.md` adds the project-specific rules; where it explicitly
says something different, the repository's `CLAUDE.md` applies.

## Owner
- Conversation and reports with the owner (Manfred) in German.

## Git
- Do not commit, tag or push; the owner does that after acceptance.
- Commit state: never assume it from earlier in the session. Check `git status` and `git --no-pager log -1` before
  relying on it.

## Windows
- Never write or redirect files with PowerShell (`Set-Content`, `Out-File`, `>`): Windows PowerShell 5.1 writes a BOM or
  UTF-16. Edit files with the Edit/Write tool or in Git Bash.

## Credentials
- Never read, copy or list credentials: keystores (`*.jks`, `*.keystore`), `keystore.properties`, password databases
  (`*.kdbx`). Never ask for passwords; the owner enters them himself. The repository's `CLAUDE.md` names further
  credential files and folders of the project.

## Story process (only in repositories that work with briefings under `claude/`)
- Never use plan mode (it writes no files). The answer to a briefing (verifications, deviations D…, assumptions A…,
  open questions F…) always goes to its own plan file under `claude/` before any code is changed. How the mode
  (manual/auto) is set is described in the repository's `CLAUDE.md`.
- Deviations from the briefing and open questions are not decided by Claude Code: list them in the plan and implement
  only after approval.
- Findings on the side (dead code, bugs in the affected code): report them in the plan or report; fix them in the
  running story only with the owner's approval, never unasked – unless the repository's `CLAUDE.md` defines its own
  rule for this.
- "Nicht ändern": every briefing contains a list "Nicht ändern" of adjacent, already working functions. They are not
  changed in the story – not even "on the side" (renaming, tidying up, unifying, layout).
  - Plan: for every item name the tests that cover it, or say explicitly that there is no test.
  - Report: confirm that the list was kept and the related tests are green; name every deviation and every missing
    test.
  - If a change to a listed function seems unavoidable: do not implement it, report it in the plan and wait for
    approval.
```

Quellen: Wortlaut aus Accelerate- bzw. Stopwatch-`CLAUDE.md` übernommen. Angepasst sind nur:
- die Vorbehalte für Modus und Funde nebenbei (V3 Timetrial),
- die Bedingung „only in repositories that work with briefings“ (V3 Desktop, Bridge, Traindoc),
- `*.kdbx` (neu laut Backlog).

### Schritt A: neu in die Benutzer-`settings.json` (ergänzt, nichts ersetzt)

```json
{
  "model": "opus",
  "autoUpdatesChannel": "latest",
  "theme": "light",
  "permissions": {
    "deny": [
      "Bash(git commit*)",
      "Bash(git push*)",
      "Bash(git tag*)",
      "PowerShell(git commit*)",
      "PowerShell(git push*)",
      "PowerShell(git tag*)",
      "Bash(*keystore*)",
      "PowerShell(*keystore*)",
      "Bash(*.kdbx*)",
      "PowerShell(*.kdbx*)",
      "Read(//**/keystore.properties)",
      "Read(//**/*.jks)",
      "Read(//**/*.keystore)",
      "Read(//**/*.kdbx)"
    ]
  }
}
```

Die drei vorhandenen Schlüssel bleiben unverändert. Vorher kommt die Sicherung `settings.json.bak-20261218`. Eine
Benutzer-`CLAUDE.md` gibt es nicht, also gibt es davon auch keine Sicherung (siehe A2). Danach prüfe ich, ob das JSON gültig
ist, und dass beide Dateien UTF-8 ohne BOM sind. Variante B aus V5 und F4 würden hier ergänzen.

### Schritt B: aus Accelerate entfernen bzw. dort lassen

**Aus der Accelerate-`CLAUDE.md` entfernen:**
- „Working with the owner“: „Do not commit, tag or push …“ und „Commit state: …“ (beide Punkte).
- „Working with the owner“: „Findings on the side …“.
- „Code conventions“: „Never write or redirect files with PowerShell …“.
- „Files under `claude/`“, Punkt Modi: nur der Teil „No plan mode (it writes no files); the answer to a briefing … is
  always its own file“. Der Teil „each prompt names *manual* or *auto*“ bleibt (projektspezifisch).
- „Workflow“: „Antwort auf ein Briefing immer als eigene Plan-Datei … erst nach Freigabe umsetzen“, „Kein Commit – das
  macht Manfred nach der Abnahme.“ und den ganzen Punkt **„Nicht ändern“**.
- Neu dazu eine Zeile ganz oben: „General rules (Git, PowerShell, credentials, story process): see the user `CLAUDE.md`
  (`%USERPROFILE%\.claude\CLAUDE.md`).“

**Bleibt in der Accelerate-`CLAUDE.md` wörtlich:**
- Project
- Blackbox-Sätze, deutsche Berichte in Klartext, KISS/YAGNI
- übrige Code-Konventionen (Englisch, keine stillen Pfade, Logging-Tag, keine Test-Hooks, Unit-Tests, `continue` erlaubt,
  Versionsregel)
- Build and install
- Device (vollständig, Variante A)
- Secrets (beide Punkte: eigener Keystore-Pfad; `keystore.properties` nie schreiben oder anlegen)
- Reference system
- Files under `claude/` (Namensschema, eigene Dateien, Modus im Prompt, Sessions)
- Workflow-Reste: Auszug, Bericht, Version +1, Messdateien in `claude/daten/`, Praxistermine/CSVs

**Aus der Accelerate-`.claude/settings.json` entfernen:**
- `Bash/PowerShell(git commit*)`, `(git push*)`, `(git tag*)` (6 Regeln)
- `Bash/PowerShell(*keystore*)` (2 Regeln)
- `Read(**/keystore.properties)`, `Read(**/*.jks)`, `Read(**/*.keystore)` (3 Regeln)

**Bleibt in der Accelerate-`.claude/settings.json`:**
- die vier adb-Regeln, `*adb*runners_stopwatch*`, `*assembleRelease*`, `*bundleRelease*` (je Bash und PowerShell,
  14 Regeln)
- `Read(//s/accelerate/0pgm/res/keystore/**)`, `Read(//s/accelerate/0pgm/res/keystore)`,
  `Read(//s/accelerate/0pgm/src/accelerate-android/keystore.properties)` (eigener Pfad, „Nicht ändern“)
- der `hooks`-Block unverändert

Keine Sperre fehlt in einem Zwischenstand: Schritt A fügt nur hinzu. Schritt B entfernt in Accelerate nur Regeln, die nach
A wörtlich gleich oder strenger (`//**/…`) auf Benutzer-Ebene stehen.

### Abschnitt „Workflow“ der Accelerate-`CLAUDE.md`: was wird allgemein?

| Punkt | allgemein? |
|---|---|
| Auszug: nur lesen; „angesehen / weggelassen“ | nein (nicht in der Backlog-Liste; Kandidat für später) |
| Antwort auf ein Briefing als eigene Plan-Datei; Abweichungen erst nach Freigabe | **ja** |
| Bericht: Änderungen, Tests, Abnahme; Nachträge als Abschnitte | nein (Kandidat; steht mit Unterschieden in allen drei Repos) |
| Jede Story erhöht die Version um 1 | nein (projektspezifisch, „Nicht ändern“) |
| Kein Commit | **ja** |
| Messdateien in `claude/daten/` | nein (projektspezifisch) |
| Praxistermine, Algorithmen gegen CSVs | nein (projektspezifisch) |
| „Nicht ändern“ | **ja** |

## Abweichungen (D…)

- **D1 – Namensschema und „eigene Dateien nur für …“ bleiben im Repo:** Das Briefing nennt „Dateien unter `claude/`“ unter
  „Nicht ändern“. Darum werden sie nicht allgemein, obwohl sie es inhaltlich fast sind (Timetrial: dreistellige
  Nummern). Wenn Manfred sie doch allgemein will, wäre das eine Änderung an einem „Nicht ändern“-Punkt und braucht seine
  ausdrückliche Freigabe.
- **D2 – Read-Regeln auf Benutzer-Ebene mit `//**/…` statt `**/…`:** Die Verankerung von `**/…` auf Benutzer-Ebene ist
  nicht belegt (V4.5). `//**/…` ist eindeutig und ein in Timetrial bewährtes Muster.
- **D3 – Allgemeine Regeln mit Vorbehalten:** Zwei Vorbehalte: der Modus steht in der Repo-`CLAUDE.md`, und für Funde
  nebenbei gilt eine eigene Regel des Repos. Ohne sie widerspräche die Benutzer-`CLAUDE.md` Timetrial (V3).

## Annahmen (A…)

- **A1:** „Keine Zugangsdaten lesen“ umfasst nur Dateien. `.credentials.json` von Claude Code wird weiterhin nicht
  gelesen, aber auch nicht per Regel gesperrt, weil das eine neue Regel wäre (Out of Scope).
- **A2:** Sicherung in Schritt A nur von `settings.json`. Eine Benutzer-`CLAUDE.md` gibt es noch nicht; ich lege keine
  leere Sicherung an.
- **A3:** Der Hook und der `hooks`-Block bleiben nur im Repo. Es gibt keinen allgemeinen Hook.
- **A4:** Schritt B ändert in Accelerate nur `CLAUDE.md`, `.claude/settings.json` und `versionCode`/`versionName` (63).
  `settings.local.json` bleibt unberührt.

## Offene Fragen (F…)

- **F1 – Sprache der Benutzer-`CLAUDE.md`:**
  - Vorschlag: Englisch, wie Accelerate und Stopwatch und wie die Konvention „comments … in English“.
  - Timetrial ist deutsch; gemischt im Kontext funktioniert beides.
- **F2 – Funde nebenbei:**
  - Soll der Vorbehalt „unless the repository's `CLAUDE.md` defines its own rule“ (Timetrial-Pfadfinder) so stehen?
  - Oder bleibt die Regel ganz projektspezifisch?
- **F3 – Android-Regeln:** Variante A (im Repo lassen, Vorschlag) oder B (drei Sätze und Deny-Regeln in die
  Benutzer-Dateien)?
- **F4 – `.env`:** `Read(//**/.env)` und `Read(//**/.env.*)` mit aufnehmen?
  - Heute gibt es nirgends eine `.env`, also blockiert die Regel nichts.
  - Das Briefing sagt „ggf.“, und Out of Scope erlaubt neue Regeln nur für Passwort-Dateien laut Backlog.
  - Vorschlag: nicht aufnehmen (YAGNI).
- **F5 – Traindoc:**
  - Wo liegt das Repo? Auf `S:` nicht gefunden.
  - Die Sperren (kein Commit, keine Zugangsdaten) gälten dort automatisch mit. Ist das gewünscht?
  - Der Story-Prozess gilt dort nur, wenn Briefings unter `claude/` liegen.
- **F6 – Stopwatch nach Schritt A:**
  - In Stopwatch stehen die allgemeinen Regeln dann doppelt, im Repo und beim Benutzer.
  - Das ist harmlos (V4.2) und bleibt bis zur eigenen Stopwatch-Story so.
  - Bitte bestätigen, dass in dieser Story dort nichts geändert wird.

## „Nicht ändern“ – Absicherung

| Punkt | Absicherung |
|---|---|
| Andere Repos nur lesen | Schritt A schreibt nur in `C:\Users\mpunk\.claude\`, Schritt B nur in Accelerate. Kein Test; geprüft per `git status` in Stopwatch und Timetrial in der Gegenprobe (nur lesen). |
| Projektspezifische Regeln in Accelerate | Liste „bleibt“ in V7. Kein Unit-Test; Vergleich per `git diff` von `CLAUDE.md` und `settings.json` im Bericht. |
| Wirkung aller heutigen Sperren | Schritt A vor B. Nach B dieselbe Gegenprobe A in Accelerate (Briefing). Kein Unit-Test. |
| App-Code, Tests, Ressourcen | Schritt B ändert nur `versionCode`/`versionName`. Alle Unit-Tests (Stand v62: 274 in 32 Klassen) laufen grün. Start am S20 als 63. |
| Bestehende Einträge der Benutzer-Dateien | `model`, `autoUpdatesChannel`, `theme` bleiben. Sicherung `settings.json.bak-20261218`. Vergleich vorher/nachher im Bericht. |

## Funde nebenbei

- **Stopwatch `CLAUDE.md` Z. 114–115:** Dort steht „never only to the plan-mode file“, in Z. 121 aber „ohne Plan-Modus“.
  Das ist leicht widersprüchlich. Es ist nur ein Hinweis für die eigene Stopwatch-Story; ich ändere es nicht.
- **Stopwatch `.claude/settings.json`:** Es fehlen `Read(**/*.jks)` und `Read(**/*.keystore)`. Schritt A schließt die
  Lücke über die Benutzer-Ebene.
- **Accelerate `.claude/settings.local.json`:** Dort stehen einmalige alte `allow`-Regeln mit Scratchpad-Pfaden vom
  November. Sie sind harmlos und werden nicht angefasst.
