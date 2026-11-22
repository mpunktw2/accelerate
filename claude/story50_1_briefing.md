# Story 50 – [A] Rohdaten einer Messung teilen – Briefing

Stand 22.11.2026. Grundlage: Stand Version 52 (Tag `v52`), Auszüge `story49_1_auszug.md` (Abschnitt 8) und
`story47_1_auszug.md` (Abschnitt 3) aus der Git-Historie. Version dieser Story: **N = 53**.
Letzte Story vor dem **Test-Release auf Manfreds S24**: Dort werden mit Heli echte Sätze an der Hantelstange
aufgezeichnet und per „Teilen“ zur Auswertung geschickt (danach Stories 51/52).

## Ziel

Nach einer Messung lässt sich die letzte Messung als CSV-Datei über den Android-Teilen-Dialog verschicken
(Mail, Drive, WhatsApp …) – mit allen Rohwerten, damit sie am PC ausgewertet werden kann.

## Fachliche Ausgangslage

- `Recording` speichert heute nur die berechneten Kurven des Profils und die Empfangszeit, **keine Rohwerte**.
- Es gibt keine Datei-Ausgabe, keinen `FileProvider`, keine Speicherberechtigungen.
- Rate bis 200 Hz; bei hohen Raten mehrere Werte je Notification mit gleicher Empfangszeit; Zeitachse = Index-Zeit
  t = i / f.
- Das S20 (Entwicklung) hat keine Verbindung nach außen; Teilen wird dort nur bis zum Teilen-Dialog geprüft.

## Regeln (Entscheidungen Manfred, 22.11.2026)

**R1 Teilen-Dialog.** `ACTION_SEND` mit einer Datei über `FileProvider` (App-Cache, keine Berechtigungen). Der Nutzer
wählt im System-Dialog das Ziel.

**R2 Knopf.** In **Default und Hanteltraining**, rechte Spalte: ein **quadratischer Knopf mit dem bekannten
Teilen-Symbol** neben „Start/Stopp“; „Start/Stopp“ wird dafür entsprechend schmaler. Wenig prominent: Stil „normale
Aktion“ (weiß, Rand Anthrazit), kein Orange. Höhe wie Start (44 dp), Breite 44 dp.
- Aktiv nur, wenn eine **gestoppte Messung mit mindestens 2 Werten** vorliegt; sonst deaktiviert (sichtbar, grau).
- Während einer Messung deaktiviert.
- In Rohwerte gibt es ihn nicht (dort gibt es keine Messung).

**R3 Nur die letzte Messung.** Teilen gilt für die zuletzt gestoppte Messung, bis zum nächsten Start oder
Profilwechsel (dann ist sie ohnehin verworfen). Keine Speicherung von Messungen.

**R4 Inhalt der Datei** – alles, was für die Auswertung nötig ist:
- **Kopfzeilen** (je Zeile `Schlüssel;Wert`), dann eine Leerzeile, dann die Spaltenüberschrift:
  App und Version (inkl. Dev/Rel), Datum und Uhrzeit des Starts (lokal, mit Zeitzone), Profil, Rate gewählt,
  Rate gemessen (aus der Messung), Anzahl Werte, Dauer, Sensor-Adresse, Bandbreitenregister (wie beim Verbinden
  gelesen), Kalibrierung (nur Default: Matrix bzw. „keine“; sonst „nicht verwendet“), Lageformel (nur
  Hanteltraining: kurz, z. B. „u aus Roll/Pitch, G = 1,0 g“), Verbindungsabbrüche bzw. Abbruchgrund der Messung,
  falls vorhanden.
- **Spalten je Messwert:** `i` (Index), `t_s` (Index-Zeit wie die Kurve), `empfang_s` (Empfangszeit relativ zum ersten
  Wert), `ax_g`, `ay_g`, `az_g`, `wx_dps`, `wy_dps`, `wz_dps`, `roll_deg`, `pitch_deg`, `yaw_deg` (Rohwerte vom Sensor,
  unkalibriert), danach die **berechneten Kurven des Profils** mit ihrer Bezeichnung aus der App
  (Default: X, Y, Z, XYZ – kalibriert, wie angezeigt; Hanteltraining: Z, XY).
- **Format für deutsches Excel:** Trennzeichen `;`, Dezimalkomma, kein Tausendertrennzeichen, UTF-8 **mit BOM**
  (damit Umlaute in Excel stimmen), Zeilenende `\r\n`. Genug Nachkommastellen, um nichts zu verlieren
  (Beschleunigung mind. 4, Winkel/Drehrate mind. 2, Zeiten in s mind. 4).

**R5 Dateiname.** `accelerate_<datum>_<zeit>_<profil>_<rate>.csv`, z. B.
`accelerate_2026-11-22_10-15-30_hanteltraining_50Hz.csv` (Datum/Uhrzeit des Starts, Profil als Schlüssel in
Kleinbuchstaben, Sekunden in der Zeit, damit zwei Messungen in derselben Minute nicht kollidieren).

**R6 Rohwerte mitschreiben.** `Recording` (oder eine Liste daneben) hält je Messwert zusätzlich die neun Rohwerte und
die Empfangszeit – in allen Profilen, mit Messen-Start beginnend. Speicherbedarf bei 200 Hz und langer Messung im Plan
abschätzen.

**R7 Keine stillen Wege.** Schlägt das Schreiben der Datei fehl oder gibt es keine App zum Teilen: Meldung (Art Fehler)
und Logzeile mit Grund. Erfolgreiches Erzeugen: Logzeile mit Dateiname, Zeilenzahl, Größe. Ob der Nutzer im Dialog
tatsächlich etwas teilt, erfährt die App nicht – das ist in Ordnung.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Rohwerte in der Aufnahme:** wo und wie speichern (in `Recording` oder daneben), Speicherbedarf bei 200 Hz für
  5, 30, 60 min, Auswirkung auf bestehende Tests.
- **V2 CSV als reine Funktion:** Aufbau (Kopf, Spalten, Format), testbar ohne Android; Erzeugung im Hintergrund
  (nicht auf dem Main-Thread bei großen Messungen), Dauer bei 200 Hz / 5 min abschätzen.
- **V3 FileProvider und Teilen:** Manifest, `file_paths.xml`, Cache-Ordner, alte Dateien aufräumen (z. B. vor jedem
  Teilen den Ordner leeren), Intent-Flags (Leserecht), MIME-Typ (`text/csv`), Betreff/Text des Intents.
- **V4 Knopf:** Teilen-Symbol (welche Quelle – Material-Icon ohne neue große Abhängigkeit oder eigene Vektorgrafik),
  Breite von Start/Stopp, Platz in der rechten Spalte je Profil (Designrichtlinie: Hauptaktion 44 dp, normale Knöpfe
  40 dp, alles ohne Scrollen), Bedienbarkeit, Inhaltsbeschreibung für Barrierefreiheit („Messung teilen“).
- **V5 Kopfzeilen:** woher jeder Wert kommt (Version, Sensor-Adresse, Bandbreite, Kalibrierung, Abbruchgrund).

Ergebnis in `claude/story50_2_plan.md`: Findings, Abweichungen D…, Annahmen A…, offene Fragen F…. Erst nach Freigabe
Code ändern.

## Umsetzung

1. Rohwerte in der Aufnahme (R6), Tests.
2. CSV-Funktion und Dateiname (R4, R5), Tests.
3. FileProvider, Erzeugen im Hintergrund, Teilen-Intent, Fehlerwege (R1, R7).
4. Knopf in Default und Hanteltraining (R2).
5. Version 53, `gradlew test`, Build, Installation am S20.
6. **Selbstprüfung am S20 mit Sensor** (Eingaben, logcat, Screenshots nicht ins Repo):
   - Messung in Hanteltraining (50 Hz, ca. 20 s) und Default (10 Hz), Teilen tippen → Teilen-Dialog erscheint.
   - Die erzeugte Datei prüfen (z. B. `adb shell run-as at.wima.accelerate cat cache/…` – App-Daten, erlaubt):
     Kopfzeilen, Spalten, Dezimalkomma, Zeilenzahl = Werte + Kopf, Anfang und Ende plausibel. Auszug (erste
     ca. 15 Zeilen) in den Bericht.
   - 200 Hz, 5 min: Dauer des Erzeugens, Dateigröße.
7. Bericht `claude/story50_<n>_bericht.md`.

## Tests (Unit)

- CSV: Trennzeichen, Dezimalkomma, BOM, Zeilenende, Kopfzeilen, Spalten je Profil, negative Werte, sehr kleine Werte.
- Dateiname: Datum/Zeit, Profil, Rate, keine unzulässigen Zeichen.
- Aufnahme mit Rohwerten: Anzahl, Reihenfolge, Zuordnung zu den berechneten Werten.
- Alle bestehenden 156 Tests bleiben grün.

## Abnahmetests (Manfred)

Am **S20**:
1. **Knopf:** In Default und Hanteltraining steht neben „Start“ ein kleiner quadratischer Knopf mit dem
   Teilen-Symbol. Vor der ersten Messung und während einer Messung ist er grau. In Rohwerte gibt es ihn nicht.
2. **Teilen:** Nach einer Messung ist er aktiv; Tippen öffnet den Teilen-Dialog von Android.

Nach dem **Test-Release am S24** (eigener Schritt nach dem Commit, siehe `how2deploy_android.md`):
3. **Datei schicken:** Messung in Hanteltraining, Teilen → an dich selbst per Mail oder Drive. Am PC kommt
   `accelerate_…_hanteltraining_50Hz.csv` an.
4. **Excel:** Die Datei öffnet sich per Doppelklick sauber in Spalten, Zahlen mit Komma, Umlaute richtig, oben die
   Kopfzeilen.

## Out of Scope

- Speichern von Messungen, Liste früherer Messungen
- Eingabe von Notizen (z. B. Sensorposition) in der App – Manfred notiert sie selbst
- Teilen in Rohwerte, laufendes Mitschreiben in eine Datei
- Auswertung in der App (Geschwindigkeit, Pausen – Stories 51/52)
- Helis Handy (erst nach dem Epic)

## Konventionen

- `CLAUDE.md` gilt. Version: `versionCode` 53, `versionName` "53".
- Commit (macht Manfred): `53: Story A50 - Rohdaten teilen`, Tag `v53`; danach Test-Release `v53-rel` auf dem S24.
- Bericht: `claude/story50_<n>_bericht.md`.
