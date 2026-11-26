# Story 53 – Bericht 3: Mess-Build Bandbreite 0x1F

Stand 26.11.2026 · Branch `mess-0x1f` · App zeigt „Accelerate 57 (Dev)“ (keine neue Versionsnummer) · nicht committet

Kurzfassung:
- Auswahl „Bandbreite 0x1F (TEMP)“ in Rohwerte unter „Abtastrate“, Codes `0x00`–`0x06`, darunter „gelesen: …“.
- **Unlock war nicht nötig:** `0x00` wurde ohne Unlock übernommen (Rücklesen `0x00`). Gespeichert wurde nie.
- CSV-Kopf einer Prüfmessung mit `0x00`: „Bandbreite (Register 0x1F);0x00“.
- Teilen-Ordner wird nicht mehr geleert; mehrere geteilte CSVs bleiben am S20.
- Am Ende steht der Sensor auf `0x04` (Rücklesen `0x04`).
- Unit-Tests: 212, 0 Fehler.

## Änderungen (nur Branch `mess-0x1f`, alle mit „TEMP Story 53“ markiert)

| Datei | Änderung |
|---|---|
| `sensor/SensorCommand.kt` | `setBandwidth(code)` = `FF AA 1F <code> 00` |
| `sensor/RateSetup.kt` | Neue Schritte `UNLOCK_BANDWIDTH` (nur bei `BANDWIDTH_UNLOCK = true`, heute `false`) und `WRITE_BANDWIDTH` vor `READ_BANDWIDTH`. Beim Verbinden: Rate wie bisher, dann Bandbreite schreiben und zurücklesen. Modus „nur Bandbreite“ (`rateSteps = false`) für die Änderung während der Verbindung, Ergebnis ohne Rate. Rücklesen wird mit dem geschriebenen Wert verglichen (Log `ok` / `mismatch`). Kein Speicherschritt für die Bandbreite. Konstanten `BANDWIDTH_CODES` (0x00–0x06), `BANDWIDTH_START = 0x04` |
| `sensor/Wt901BleClient.kt` | `connect(…, bandwidth)` schreibt die gewählte Bandbreite beim Verbinden; `changeBandwidth(code)` während der Verbindung (abgelehnt mit Logzeile, wenn nicht verbunden oder ein Schreibablauf läuft); Rückmeldung `onBandwidthChanged(code, gelesen)` |
| `SensorViewModel.kt` | Gewählter Code (Start `0x04`, nicht gespeichert, Logzeile `BW start`), gelesener Wert, Sperre wie bei der Rate (Messung, Kalibrierung, wartender Start, Verbindungsaufbau, laufende Änderung; Rate und Bandbreite sperren sich gegenseitig). Abweichung oder fehlendes Rücklesen → Fehlermeldung am Schirm („Bandbreite 0x00 nicht übernommen – Sensor liefert 0x04“ bzw. „… nicht bestätigt – 0x1F nicht gelesen“). Der CSV-Kopf bekommt den zuletzt zurückgelesenen Wert (A2). Teilen: Ordner `cache/share/` wird nicht geleert (F1, Weg 3), Logzeile `SHARE cleanup skipped …` |
| `SensorScreen.kt`, `MainActivity.kt` | `BandwidthSelection` in Rohwerte: Überschrift, 3 Umschalter je Zeile, „gelesen: 0x04“ (fett bei Abweichung), „gelesen: …“ während des Schreibens, „gelesen: –“ vor dem ersten Rücklesen |
| Tests | `SensorCommandTest`: Bytes für `0x00` und `0x04`. `RateSetupTest`: Verbinden mit Schreiben der Bandbreite nach der Rate; nur Bandbreite ändern (kein Rate-Schritt, kein Rate-Ergebnis); Unlock vor dem Schreiben und kein Speichern; falscher Wert zurück wird geloggt; abgelehntes Schreiben → trotzdem Rücklesen |

Bestehende Tests mussten nicht geändert werden (ohne Bandbreiten-Code verhält sich `RateSetup` wie bisher).

Außerdem (gehört zu main, nicht in den Branch-Commit): `CLAUDE.md`, Abschnitt „Workflow“, Satz zu Praxisterminen,
Testdaten aus CSVs und einmaliger Messung der Sensor-Einstellungen ergänzt.

## Tests

`gradlew test assembleDebug`: 212 Tests, 0 Fehler; Build ok.

## Prüfung am S20 (26.11.2026, 11:06–11:14, Sensor am Tisch)

| Schritt | Ergebnis |
|---|---|
| Rohwerte zeigt „Bandbreite 0x1F (TEMP)“ unter „Abtastrate“ | ok (Screenshot). Die Spalte ist länger als der Bildschirm: Zeile `0x06` und „gelesen“ erst nach Wischen nach oben sichtbar (Spalte scrollt, wie seit Story 47 vorgesehen) |
| Nach dem Start, verbunden: „gelesen: 0x04“ | ok |
| `0x00` tippen | Log: `write_bandwidth bytes=FF AA 1F 00 00`, Bestätigung status=0, `bandwidth reg=0x1F value=0x00 ok`, `BW confirmed 0x00`; Anzeige „gelesen: 0x00“. **Ohne Unlock** |
| Default, kurze Messung (3 s), Teilen, Dialog mit Zurück geschlossen | 624 Werte, 201,6 Hz; CSV geholt: Kopf „Bandbreite (Register 0x1F);0x00“ |
| Zweite kurze Messung, Teilen | Log `SHARE cleanup skipped …, files in folder=2`: die vorige Datei blieb erhalten |
| Rohwerte: Trennen, Verbinden (0x00 gewählt) | Log beim Verbinden: `setting bandwidth 0x00`, `FF AA 1F 00 00`, `value=0x00 ok`, Rate 200 Hz bestätigt |
| `0x04` tippen | `FF AA 1F 04 00`, `value=0x04 ok`, „gelesen: 0x04“. **Sensor steht auf 0x04** |
| Speichern | Kein `FF AA 00 …` im Log; der Code hat keinen Speicherschritt für die Bandbreite, `RATE_SAVE = false` |

Nebenbei:
- Vor dem Profilwechsel habe ich die „Letzte Messung“ (Hanteltraining, 26.11. 08:12, 1576 Werte) gesichert, weil
  der Wechsel sie löscht: `claude/daten/story53_vorher_last_measurement_2026-11-26_0812.bin`.
- Die Prüf-CSV liegt in `claude/daten/` und steht im Messprotokoll als Prüfung, nicht als M1–M3.
- Das S20 steht jetzt in Rohwerte, verbunden, 200 Hz, 0x04.

## Hinweise für Manfred

- **Commit auf dem Branch:** statt `git add .` bitte `git add app`, dann
  `git commit -m "mess: 0x1F-Auswahl (TEMP)"`. So kommen `CLAUDE.md` und `claude/` nicht in den Branch-Commit; beide
  bleiben beim `git switch main` als Änderung im Arbeitsverzeichnis erhalten.
- **Messen:** In Rohwerte Bandbreite tippen und „gelesen“ prüfen (ggf. nach oben wischen), dann zu Default wechseln
  und messen; nach jeder Messung „Teilen“ und den Dialog mit Zurück schließen.
- Nach einem App-Neustart ist wieder `0x04` gewählt und wird beim Verbinden geschrieben.
- Zum Schluss: `0x04` wählen („gelesen: 0x04“), dann main installieren.

## Messung

Manfred, 26.11.2026, 11:20–11:25, S20, 200 Hz, Profil Default. Dateien am 26.11. 11:26 vom S20 geholt
(`cache/share/`, Größen wie im logcat), Liste in `claude/daten/messprotokoll.md`. Zuordnung M1–M3 nach Reihenfolge
und Dauer, von Manfred bestätigt. Laut Manfred alles nach Plan verlaufen; kein Zeitlupen-Video (allein gemessen). Keine fachliche Auswertung.

Ablauf laut logcat: 0x04 bestätigt (11:14:08) → 3 Messungen → `0x00` gewählt, gelesen `0x00` (11:22:42) → 3
Messungen → `0x04` gewählt, gelesen `0x04` (11:25:01). **Der Sensor steht wieder auf 0x04.** Alle Messungen mit
„Stopp“ beendet, keine Verbindungsabbrüche (Verbindung 3 durchgehend).

| Datei | Nr. | 0x1F gelesen | Rate gemessen | Werte | Dauer | gleiche Zeile wie davor (9 Rohwerte) | gleiche Beschl. wie davor (ax, ay, az) | längste Folge gleicher Beschl. | Empfangsabstand max | Abstände > 50 ms | Lücken (App-Regel) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| `…_11-20-15_…` | M1 Ruhe | 0x04 | 199,416 Hz | 2376 | 11,910 s | 570 | 1496 | 20 | 92,0 ms | 103 | 0 |
| `…_11-20-47_…` | M2 Klopfen | 0x04 | 199,890 Hz | 1920 | 9,600 s | 161 | 827 | 26 | 65,8 ms | 82 | 0 |
| `…_11-21-37_…` | M3 Satz | 0x04 | 198,808 Hz | 10200 | 51,301 s | 26 | 258 | 5 | 88,8 ms | 438 | 0 |
| `…_11-23-08_…` | M1 Ruhe | 0x00 | 199,358 Hz | 2136 | 10,709 s | 5 | 64 | 3 | 90,1 ms | 91 | 0 |
| `…_11-23-26_…` | M2 Klopfen | 0x00 | 200,226 Hz | 1232 | 6,148 s | 0 | 8 | 2 | 91,6 ms | 52 | 0 |
| `…_11-23-52_…` | M3 Satz | 0x00 | 198,704 Hz | 11488 | 57,810 s | 0 | 13 | 3 | 122,5 ms | 531 | 0 |

Spalten:
- „gleiche Zeile / Beschl. wie davor“: Anzahl Werte, deren Rohwerte (alle 9 bzw. ax, ay, az) exakt dem vorigen Wert
  gleichen, so wie sie in der CSV stehen (5 Nachkommastellen bei g, 3 bei °/s und °).
- „Empfangsabstand“: Spalte `empfang_s` (Empfangszeit am Handy). Der Sensor schickt bei 200 Hz 8 Werte je
  Notification (Story 47), deshalb haben etwa 7 von 8 Werten den Abstand 0 und dazwischen liegen ≈ 40 ms.
- „Lücken (App-Regel)“: Abstand > 3 × Mittel und ≥ 250 ms, wie `SampleStatistics`.

Auffälligkeiten (nur Befund):
- **Doppelte Werte:** Mit `0x04` sind in Ruhe (M1) 570 von 2376 Zeilen exakt gleich der vorigen, die
  Beschleunigung allein 1496-mal, bis zu 20 gleiche Werte in Folge. Mit `0x00` sind es 5 bzw. 64, höchstens 3 in
  Folge. In M2 und M3 gleiche Richtung (0x04 mehr gleiche Werte als 0x00).
- **Lücken:** keine nach der App-Regel. Der größte Empfangsabstand ist 122,5 ms (M3, 0x00), sonst ≤ 92 ms.
- **Rate:** gemessen 198,7–200,2 Hz bei allen sechs Messungen.
- **Dauer M3:** 51 s bzw. 58 s statt der im Briefing geschätzten ≈ 1,5 min. Ob alle 3 Sprünge enthalten sind, habe
  ich nicht geprüft (wäre fachliche Auswertung).
- Prüfmessung von Claude Code (`…_11-13-01_…`, 0x00, 624 Werte) ist nicht Teil des Messprogramms.

## Nachtrag 1: Rückstellung geprüft mit der main-Version (26.11.2026, 11:32)

Manfred hat den Branch-Commit gemacht (`c82a933 mess: 0x1F-Auswahl (TEMP)`) und auf main gewechselt. Auf main ist
kein Code von Story 53 mehr (keine `TEMP Story 53`-Stellen); im Arbeitsverzeichnis sind nur `CLAUDE.md` und
`claude/` geändert.

| Schritt | Ergebnis |
|---|---|
| main-Version installiert (`installDebug`, S20), gestartet | App „Accelerate 57 (Dev)“, Profil zuletzt Rohwerte |
| Verbinden (automatisch) | Log: `read_bandwidth bytes=FF AA 27 1F 00`, `bandwidth reg=0x1F value=0x04`, `rate result confirmed 200 Hz`. main schreibt 0x1F nicht, nur lesen |
| Default, kurze Messung (Sensor am Tisch, 3 s), Teilen, Dialog mit Zurück geschlossen | 632 Werte, 202,6 Hz, „Stopp“ |
| CSV geholt: `claude/daten/accelerate_2026-11-26_11-32-39_default_200Hz.csv` | Kopf **„Bandbreite (Register 0x1F);0x04“** – bestanden (Abnahme 3) |

Nebenbei: Das Teilen der main-Version leert wie vorgesehen den Teilen-Ordner; die sechs Mess-CSVs und die
Prüf-CSVs sind dadurch am S20 gelöscht (Log `SHARE cleanup … deleted=true`). Alle Mess-CSVs lagen vorher schon in
`claude/daten/`. Das S20 steht jetzt in Default, verbunden, main-Version.
