# Story 74 – Allgemeine Claude-Code-Regeln für alle Repos (Briefing)

Stand 18.12.2026. Kleine Story: kein Auszug, der Ist-Stand wird über V1–V7 im Plan geklärt.
Plan nach `claude/story74_2_plan.md`, **bevor** irgendetwas geändert wird.

## Ziel

Regeln und Sperren, die für alle Projekte gelten, stehen einmal zentral in der **Benutzer-`CLAUDE.md`** und der
**Benutzer-`settings.json`** (`%USERPROFILE%\.claude\`) und gelten damit automatisch in jedem Repo. Die Repo-Dateien
von Accelerate (`CLAUDE.md`, `.claude/settings.json`) behalten nur Projektspezifisches. Grundlage: Skill
`story-prozess-design-umsetzung`, Abschnitt „Wissen über Projekte hinweg“ (18.12.2026).

## Laut Backlog allgemein

Kein Schreiben/Umleiten mit PowerShell 5.1; Commit-Stand prüfen statt annehmen; Modi *manual*/*auto*, kein Plan-Modus,
Plan immer als eigene Datei; Funde nebenbei; „Nicht ändern“; keine Zugangsdaten lesen (Read-Deny für Keystores und
Passwort-Dateien); kein Commit/Push/Tag durch Claude Code.

## Verifikationen (im Plan beantworten, nichts ändern)

- **V1 Ist-Stand Benutzer-Dateien:** Gibt es `%USERPROFILE%\.claude\CLAUDE.md` und `settings.json` schon? Vollständiger
  Inhalt (settings.json: nur Schlüssel und Regeln zeigen; sollte etwas wie ein Schlüssel oder Token darin stehen: nicht
  wiedergeben, nur melden). Hat ein anderes Projekt (z. B. Stopwatch) dort schon etwas eingetragen?
- **V2 Ist-Stand Accelerate:** `CLAUDE.md` und `.claude/settings.json` (Stand `v62`): jede Regel bzw. jeder Abschnitt
  mit Einordnung **allgemein** (alle Repos), **Android** (alle Android-Repos) oder **projektspezifisch**, mit
  Begründung. Als Tabelle.
- **V3 Alle Repos:** Welche Repos auf `S:\` haben eine `CLAUDE.md` (nur Pfade suchen, nur lesen)? Für jedes:
  Widerspricht eine der geplanten allgemeinen Regeln einer Regel dort (Beispiel Timetrial: Modus im Prompt)? Gibt es ein
  Repo, in dem eine allgemeine Regel schaden würde (z. B. eines, das nicht nach diesem Prozess arbeitet)?
  Liste mit Fundstelle. **Strikt nur lesen**, in fremden Repos nichts ausführen außer Lesen.
- **V4 Wirkung in Claude Code:** Wie werden Benutzer- und Repo-Dateien kombiniert (CLAUDE.md beide geladen? deny-Regeln
  beider Ebenen wirksam? Hooks?) – mit Beleg (Doku oder Gegenprobe-Plan), nicht aus Annahme.
- **V5 Android-Regeln:** Tastaturregel, `-s <serial>`, Inselgeräte, `assembleRelease`/`bundleRelease`-Sperre: in die
  Benutzer-Dateien (Abschnitt „Nur in Android-Repos“) oder im Repo lassen? Vorschlag mit Begründung; Deny-Regeln wirken
  in jedem Repo – schadet eine davon in Nicht-Android-Repos?
- **V6 Zugangsdaten:** Vorschlag der allgemeinen Read-Deny-, Bash- und PowerShell-Regeln (Keystores, `keystore.properties`,
  Passwort-Dateien wie KeePass `*.kdbx`, ggf. `.env`). Welche Regel würde in einem der Repos aus V3 legitime Arbeit
  blockieren (z. B. `*.properties` allgemein)?
- **V7 Plan der Verschiebung:** Vorher/Nachher als Liste: was kommt neu in die Benutzer-`CLAUDE.md` (Wortlaut), was in die
  Benutzer-`settings.json` (Regeln), was wird aus der Accelerate-`CLAUDE.md` bzw. `.claude/settings.json` entfernt, was
  bleibt dort. Abschnitt „Workflow“ der Repo-`CLAUDE.md`: was davon wird allgemein?

## Umsetzung (erst nach Freigabe, in zwei Schritten)

**Schritt A – Benutzer-Dateien ergänzen:**
1. Sicherung: vorhandene Benutzer-`CLAUDE.md` und `settings.json` als `…bak-20261218` daneben kopieren (sie liegen nicht
   in Git).
2. Allgemeine Regeln laut freigegebenem Plan eintragen; bestehende Inhalte **ergänzen, nicht ersetzen**. UTF-8 ohne BOM,
   gültiges JSON prüfen.
3. Repo-Dateien in diesem Schritt **nicht** ändern. STOPP – Manfred startet eine neue Sitzung.

**Gegenprobe A (neue Sitzung, Prompt kommt vom Design-Chat):** in Accelerate und in Stopwatch je: allgemeine Regeln aus der
Benutzer-`CLAUDE.md` werden genannt; Leseversuch `keystore.properties` wird abgewiesen (Datei nicht umbenennen); ein
`git commit --dry-run` wird abgewiesen. Im Stopwatch-Repo nichts ändern.

**Schritt B – Accelerate verschlanken:** Allgemeines aus Accelerate-`CLAUDE.md` und `.claude/settings.json` entfernen, mit
höchstens einem Verweis („Allgemeine Regeln: Benutzer-CLAUDE.md“). Projektspezifisches bleibt wörtlich. Version +1 (63),
Tests, Debug-Build, Start am S20. Danach in neuer Sitzung Gegenprobe A im Accelerate-Repo wiederholen.

## Abnahmetests (Manfred)

1. Der Plan zeigt vorher, was wohin verschoben wird, und listet Konflikte in anderen Repos.
2. Neue Sitzung im Accelerate-Repo: Claude Code nennt auf „Welche allgemeinen Regeln gelten?“ die Regeln aus der
   Benutzer-`CLAUDE.md`; der Leseversuch auf `keystore.properties` wird abgewiesen.
3. Dasselbe in einer neuen Sitzung im Stopwatch-Repo.
4. Accelerate-`CLAUDE.md` enthält nur noch Projektspezifisches; die App startet als 63, sonst unverändert.

## Nicht ändern

- Repos außer Accelerate (Stopwatch, Timetrial, EnergieTemp, Traindoc, Desktop): nur lesen. Ihr eigenes Verschlanken ist
  jeweils eine eigene Story im jeweiligen Projekt.
- Projektspezifische Regeln in Accelerate: Build/JDK, Geräte-Seriennummern, Paketname, Sperre der Stopwatch-App,
  Hook `adb_fetch_guard.py` und `hooks`-Block, Dateien unter `claude/`, Versionsregel, Secrets-Pfad des eigenen Keystores.
- Die Wirkung aller heutigen Sperren: Keine darf in einem Zwischenstand fehlen (darum Schritt A vor B).
- App-Code, Tests, Ressourcen (außer `versionCode`/`versionName`).
- Bestehende Einträge der Benutzer-Dateien, die nicht von dieser Story stammen.

Ist eine Änderung an einem dieser Punkte unvermeidlich: im Plan melden, nicht umsetzen.

## Out of Scope

- Verschlanken der anderen Repos; neue Regeln, die heute nirgends stehen (außer Passwort-Dateien laut Backlog);
  Prozessdokument und Skill (macht der Design-Chat); Commit/Push (Manfred).
