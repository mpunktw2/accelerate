# Story 60 – Prozess-Nachzug aus der Stopwatch (Briefing)

Stand 17.12.2026. Kleine Story: kein eigener Auszug, der Ist-Stand wird über V1–V8 im Plan geklärt.
Modus: **manual** für den Plan (`claude/story60_2_plan.md`), Umsetzung erst nach Freigabe im Modus **auto**.

## Ziel

Das Android-Repo bekommt die Schutz- und Workflow-Regeln, die sich in WiMa Runner's Stopwatch und WiMa Timetrial
bewährt haben. Die App selbst ändert sich nicht.

## Aufteilung

- **Claude Code:** `CLAUDE.md`, `.claude/settings.json`, `.gitignore` im Android-Repo.
- **Design-Chat:** Prozessdokument und `how2deploy_android.md` (im Projekt, nicht im Repo).
- **Manfred:** GitHub-Remote und Anmeldung, Commit, Push.

## Vorlagen – STRENG NUR LESEND

- `S:\runners_stopwatch\0pgm\src\runners_stopwatch\CLAUDE.md` und `...\.claude\settings.json` (Hauptvorlage)
- `S:\timetrial\0pgm\src\timetrial` (`CLAUDE.md`, `.claude\settings.json`, `.gitignore`), nur zum Vergleich

In diesen Ordnern nichts anlegen, ändern oder löschen und keinen git-Befehl ausführen, der schreibt. Nur lesen.

## Verifikationen (im Plan beantworten, vor jeder Änderung)

- **V1 Commit-Stand:** `git --no-pager log --oneline -15`, letzte 10 Tags, `git status -sb`, `git remote -v`.
  Zeigt origin auf `github.com/mpunktw2/accelerate`? Sind main und alle Tags gepusht (`git ls-remote --tags origin`
  gegen `git tag`)? Gab es nach „60 (clean)“ weitere Versionen?
- **V2 Ist-Stand der Dateien:** vollständiger Inhalt von `CLAUDE.md`, `.claude/settings.json`, `.gitignore` und aller
  Hooks (Pfad und Inhalt). Existiert `.claude/settings.local.json`, und wird sie von Git ignoriert?
- **V3 Keystore:** Welche Regeln schützen heute `keystore.properties` und die Keystore-Datei (Read-Deny, Bash- und
  PowerShell-Regeln, Hook)? **Die Dateien dabei nicht lesen.** Wo liegt `keystore.properties`, ist sie ignoriert?
- **V4 adb:** Was ist heute erlaubt oder gesperrt, und wodurch (`CLAUDE.md`, Deny-Regeln, Hook)? Ist
  `at.wima.runners_stopwatch` ausdrücklich ausgeschlossen?
- **V5 Dateinamen unter `claude/`:** alle Stellen in `CLAUDE.md` (und sonst im Repo), die das Namensmuster beschreiben,
  mit Zitat.
- **V6 Vergleich mit der Vorlage:** Was regelt die Stopwatch in `CLAUDE.md` und `settings.json`, das hier fehlt oder
  abweicht? Liste je Punkt mit Vorschlag „übernehmen / anpassen / nicht übernehmen (Grund)“. Timetrial nur ergänzend.
- **V7 Hook für CSV-Holen (S20/Tab A):** Bleibt er durch die neuen Deny-Regeln funktionsfähig? Gibt es Konflikte
  zwischen Deny-Regeln und dem, was laut `CLAUDE.md` erlaubt ist?
- **V8 Stand der App:** `versionCode`/`versionName`, Anzahl der Unit-Tests und Testklassen.

## Umsetzung

1. **Keystore-Lesesperre** wie in der Stopwatch: `Read`-Deny in `.claude/settings.json` für `keystore.properties` und
   die Keystore-Datei, dazu Bash- und PowerShell-Regeln mit `*keystore*`.
2. **`.gitignore`:** `.claude/settings.local.json` eintragen.
3. **adb:** Jeder adb-Befehl wirkt nur auf `at.wima.accelerate`. `at.wima.runners_stopwatch` ausdrücklich sperren
   (Deny-Regeln für adb-Befehle, die `runners_stopwatch` enthalten, und Satz in `CLAUDE.md`, Abschnitt „Device“).
   Grund: Die Testgeräte teilen sich beide Apps. Bestehende Regeln (`-s <serial>`, Eingaben nur in der eigenen App)
   bleiben.
4. **`CLAUDE.md` ergänzen** (Wortlaut nach der Stopwatch, angepasst):
   - Dateien nie mit PowerShell 5.1 schreiben (UTF-16/BOM); Werkzeuge von Claude Code oder UTF-8-fähige Befehle.
   - Commit-Stand mit `git log` / `git status` prüfen, nicht annehmen. Claude Code committet nicht.
   - Tastaturregel: Bei offener Bildschirmtastatur nur oberhalb der Tastatur tippen.
   - Funde nebenbei (toter Code, Fehler im betroffenen Code): im Plan bzw. Bericht melden, mit Manfreds Freigabe gleich in
     der laufenden Story beheben; nie ungefragt, Punkte aus „Nicht ändern“ nur mit ausdrücklicher Freigabe.
   - Modi: Jeder Prompt nennt *manual* oder *auto*. Kein Plan-Modus (er schreibt keine Dateien); der Plan steht immer in
     einer eigenen Datei `claude/storyNN_<n>_plan.md`.
   - Sitzungen: innerhalb einer Epic weiterführen (`claude -c`), neue Epic frisch starten.
5. **Dateinamen unter `claude/`:** die doppelte Beschreibung auf **eine** Stelle in `CLAUDE.md` zusammenführen, an den
   anderen Stellen höchstens ein Verweis. Inhalt unverändert: `storyNN_<n>_<dokumentart>.md`, n strikt in der Reihenfolge
   des Entstehens.
6. **Ordner `claude/` dauerhaft:** `claude/.gitkeep` anlegen (leer, versioniert), damit der Ordner nach dem Aufräumen
   (`git rm` der Story-Dateien) erhalten bleibt. Beim Aufräumen bleibt `.gitkeep` stehen – Satz dazu in `CLAUDE.md`
   bei der Beschreibung des Namensmusters.
7. **Version:** `versionCode`/`versionName` um 1 erhöhen (Regel +1 je Story-Commit), sonst nichts an der App.
   Debug-Build bauen, Tests laufen lassen, am S20 installieren und starten.

## Gegenprobe Keystore-Sperre (nach der Umsetzung)

Claude Code versucht, `keystore.properties` zu lesen (Read-Werkzeug und `type`/`cat` über die Shell) und wird
abgewiesen. Ergebnis im Bericht zitieren. **Die Datei dafür nicht umbenennen und nicht verschieben** – eine umbenannte
Datei ist nicht mehr ignoriert und käme ins Git.

## Abnahmetests (Manfred)

1. Bericht zeigt: Claude Code wollte `keystore.properties` lesen und wurde abgewiesen.
2. `git status` zeigt `.claude/settings.local.json` nicht an; `claude/.gitkeep` ist im Commit.
3. In `CLAUDE.md` stehen die neuen Regeln (PowerShell 5.1, Commit-Stand, Tastatur, Funde nebenbei, Modi, Sitzungen,
   Sperre Stopwatch-App), das Namensmuster unter `claude/` steht nur an einer Stelle.
4. Die App am S20 startet und zeigt die neue Versionsnummer, sonst ist alles wie vorher.
5. Nach dem Commit geht `git push` und `git push --tags` nach GitHub, auf github.com ist der neue Tag sichtbar.

## Nicht ändern

- App-Code und Ressourcen (außer `versionCode`/`versionName`), Tests, Testdaten.
- Bestehende erlaubte Geräteaktionen am S20 und Tab A: installieren, starten, `logcat`, Screenshots, Eingaben in der eigenen
  App, CSV-Holen per Hook nach `claude/daten/`.
- Hook für das CSV-Holen (Inhalt und Wirkung).
- Build-Befehle und JDK-Regel in `CLAUDE.md`, Versionsregel, Konventionen (KISS/YAGNI, keine stillen Pfade, Englisch in
  Code/Logs).
- Keystore-Datei und `keystore.properties`: nicht lesen, nicht umbenennen, nicht verschieben.
- Die Vorlagen-Repos Stopwatch und Timetrial.

Ist eine Änderung an einem dieser Punkte unvermeidlich: im Plan melden, nicht umsetzen.
Der Plan nennt zu jedem Punkt, wodurch er abgesichert ist (Test, Gegenprobe) oder dass es keine Absicherung gibt.

## Out of Scope

- Prozessdokument, `how2deploy_android.md` (macht der Design-Chat).
- GitHub einrichten oder Anmeldung; `git commit`/`push` (macht Manfred).
- Neue Hooks, Umbau bestehender Regeln über die Punkte oben hinaus, Aufräumen außerhalb von `CLAUDE.md`.
