# Story 53 – Bericht 6: Profil „Reaktivsprung“ (Version 59)

Stand 26.11.2026 · main · Teil A, B und Nachträge 1–3 in Version 58 committet; Nachtrag 5 = Version 59, committet

## Teil A – Profil und Sensor-Einstellungen

Kurzfassung:
- Neues Profil „Reaktivsprung“ (Menü: Default, Hanteltraining, Reaktivsprung, Rohwerte), Kurve |a|, y-Achse
  „|a| [g]“, Überschrift „Beschleunigung“, Knopf „XYZ“ fest.
- Rate und 0x1F je Profil: Reaktivsprung 200 Hz / `0x00`, alle anderen die in Rohwerte gewählte Rate / `0x04`.
  Geschrieben und zurückgelesen beim Verbinden, beim Profilwechsel und bei der Ratenwahl; nie gespeichert.
- Rohwerte zeigt „Bandbreite 0x1F …… 0x04“.
- Version 58. Unit-Tests: 217, 0 Fehler. Abnahme 1–4 am S20 vorab bestanden (Abnahme 2 nur in einer Lage, siehe
  unten).

### Änderungen

| Datei | Änderung |
|---|---|
| `measurement/View.kt` | `JUMP("jump", „Reaktivsprung“)` zwischen Hanteltraining und Rohwerte |
| `measurement/Recording.kt` | Kurve `AABS` (Knopf „XYZ“, CSV-Spalte `XYZ_g`) |
| `DisplayStore.kt` | `FIRST_START` um `AABS`; bestehende Installationen bekommen sie beim ersten Start sichtbar (Log `DISPLAY load … (first start: aabs)`) |
| `sensor/SensorSettings.kt` (neu) | `SensorSettings(rate, bandwidth)`, `of(view, gewählteRate)`: JUMP → 200 Hz / `0x00` (`JUMP_RATE`, `JUMP_BANDWIDTH`), sonst gewählte Rate / `0x04` (`DEFAULT_BANDWIDTH`) |
| `sensor/SensorCommand.kt` | `setBandwidth(code)` = `FF AA 1F <code> 00` |
| `sensor/RateSetup.kt` | Schritt `WRITE_BANDWIDTH` vor `READ_BANDWIDTH` (wie Mess-Branch, ohne TEMP-Teile), Rücklesen verglichen (Log `ok` / `mismatch`), nie speichern, kein Unlock |
| `sensor/Wt901BleClient.kt` | `connect(…, settings)` schreibt Rate und 0x1F; `changeRate` → `changeSettings(settings)` (Rate und 0x1F); Rückmeldung `onSettingsChanged(result, 0x1F gelesen)` |
| `SensorViewModel.kt` | `applySensorSettings(reason)`: schreibt, wenn verbunden, keine Änderung läuft und gewünscht ≠ zuletzt geschrieben; aufgerufen nach dem Verbinden, beim Profilwechsel, bei der Ratenwahl und nach jeder beendeten Änderung (Log `SENSOR apply …`, `SENSOR apply deferred …`). Kein automatisches Wiederholen bei nicht bestätigtem Wert (A2); Tippen auf die schon gewählte, nicht bestätigte Rate schreibt erneut. Abweichung beim Rücklesen von 0x1F → Fehlermeldung („Bandbreite 0x00 nicht übernommen – Sensor liefert 0x04“). Start wird abgelehnt, solange eine Änderung läuft (A1, Log `MEAS start ignored, sensor settings change running`). Reaktivsprung zeichnet |a| der Rohwerte auf. „Rate gewählt“ und CSV mit der wirksamen Rate |
| `SensorScreen.kt` | Diagramm auch für Reaktivsprung (y-Titel „|a| [g]“); Start-Knopf ausgegraut, solange eine Änderung läuft (A1); Rohwerte: Zeile „Bandbreite 0x1F“ |
| `ui/theme/Color.kt` | Farbe der Kurve wie „XYZ“ in Default |
| `measurement/CsvExport.kt` | Dateiname `…_reaktivsprung_200Hz.csv`, Kopf „Kalibrierung;nicht verwendet“ |
| `strings.xml`, `app/build.gradle.kts` | Texte „Reaktivsprung“, „|a| [g]“, „Bandbreite 0x1F“; Version 58 |

`MeasurementFile` (letzte Messung) brauchte keine Änderung; das Profil wird über seinen Key gespeichert.

### Tests

`gradlew testDebugUnitTest`: 217 Tests, 0 Fehler. Neu bzw. geändert:
- `SensorSettingsTest` (neu): Reaktivsprung immer 200 Hz / `0x00`; andere Profile gewählte Rate / `0x04`;
  Default und Hanteltraining gleich (Wechsel schreibt nichts).
- `RateSetupTest`: Verbinden schreibt 0x1F nach der Rate und liest zurück; Änderung schreibt Rate und 0x1F ohne
  Speichern; falscher Wert zurück wird geloggt und behalten; fehlgeschlagene Rate → 0x1F wird trotzdem geschrieben
  und gelesen.
- `SensorCommandTest`: Bytes für `0x00`, `0x04`.
- `CsvExportTest`: Reaktivsprung-Kopf, Spalte `XYZ_g`, Dateiname.
- `MeasurementFileTest`: Reaktivsprung bitgleich nach dem Lesen; CSV aus gelesener Datei = Original.
- `ViewTest`, `DisplayStoreTest`, `CurveVisibilityTest`: an das vierte Profil angepasst; neu: Installation von
  Version 57 bekommt die Reaktivsprung-Kurve sichtbar.

### Prüfung am S20 (26.11.2026, 12:12–12:15, Sensor ruhig am Tisch, leicht gekippt)

| Abnahme | Ergebnis |
|---|---|
| 1 Profilmenü, Kurve, Achse, Knopf | Menü Default / Hanteltraining / Reaktivsprung / Rohwerte; Reaktivsprung: y-Achse „|a| [g]“, Überschrift „Beschleunigung“, Knopf „XYZ“ fest gewählt, keine Kalibrierung (Screenshots) – **bestanden** |
| 2 Sensor ruhig: ≈ 1 g | Kurve bei 1,0 g, CSV `XYZ_g` 1,014 bei Pitch −32° – bestanden **in einer Lage**; andere Lagen braucht Manfred (Sensor bewegen) |
| 3 Messung Reaktivsprung, Teilen | CSV-Kopf „Profil;Reaktivsprung“, „Rate gewählt;200 Hz“, „Rate gemessen;202,340 Hz“, „Bandbreite (Register 0x1F);0x00“, „Kalibrierung;nicht verwendet“, Spalte `XYZ_g` – **bestanden** |
| 4 Hanteltraining, Messung, Teilen | CSV-Kopf „Rate gewählt;200 Hz“ (gewählte Rate), „Bandbreite (Register 0x1F);0x04“ – **bestanden** |

Zusätzlich (logcat):
- Verbinden in Default: `FF AA 1F 04 00`, `value=0x04 ok`.
- Default → Reaktivsprung: `SENSOR apply … from=200 Hz, 0x1F=0x04 to=200 Hz, 0x1F=0x00`, Rate und 0x1F bestätigt.
- Reaktivsprung → Hanteltraining: zurück auf `0x04`, bestätigt.
- Rohwerte 50 Hz gewählt: schreibt 50 Hz / `0x04`; Rohwerte zeigt „Rate gewählt 50 Hz“, „Bandbreite 0x1F 0x04“
  (Screenshot). Dann Reaktivsprung → 200 Hz / `0x00`, Hanteltraining → 50 Hz / `0x04`.
- Profilwechsel **während des Verbindens** (Rohwerte, 50 Hz → während „baue Verbindung auf“ zu Reaktivsprung):
  Verbinden schreibt 50 Hz / `0x04`, danach sofort `SENSOR apply reason=after_connect … to=200 Hz, 0x1F=0x00`,
  bestätigt.
- A1: Profilwechsel und Start-Tipp im selben Moment: keine Messung gestartet (Knopf in den ≈ 0,3 s ausgegraut).
  Die Logzeile `MEAS start ignored …` erscheint nur, wenn der Start doch durchkommt; beim ausgegrauten Knopf zeigen
  `SENSOR apply` und `settings change result` den Zeitraum.
- Ein Profilwechsel während einer laufenden Änderung ließ sich per adb nicht schnell genug auslösen (Menü braucht
  zwei Taps). Der Weg ist derselbe wie nach dem Verbinden (`applySensorSettings("after_change")`).
- Keine Abstürze (`logcat -b crash` leer). Am Ende: Rohwerte, 200 Hz gewählt (wie vorher), verbunden.
- Geholt nach `claude/daten/`: `accelerate_2026-11-26_12-12-44_reaktivsprung_200Hz.csv`,
  `accelerate_2026-11-26_12-13-13_hanteltraining_200Hz.csv`.

## Teil B – Sprünge erkennen

Kurzfassung:
- Erkennung nach den Regeln des Briefings mit den zwei Änderungen der Freigabe (Median |a| im Flug < 0,7 g;
  Wert ≥ 2,0 g unmittelbar vor einer Landung verwirft den Absprung nicht).
- Alle Sollwerte der Testdateien getroffen (je 3 Sprünge, ±5 ms), Ruhe und Klopfen ohne Sprung.
- Live: Meldezeile „Sprung 3: Kontakt 0,32 s · Flug 0,28 s · 9,3 cm“, Liste in der rechten Spalte (neuester oben,
  höchstens 5). Nach dem Stopp und nach einem Neustart aus den Daten neu berechnet.
- Unit-Tests gesamt: 224, 0 Fehler. **Abnahme 5 (Sprünge an der Kiste) steht aus – macht Manfred.**

### Änderungen

| Datei | Änderung |
|---|---|
| `measurement/JumpDetector.kt` (neu) | Zustände „warte auf Landung“ / „Kontakt“; Landung = |a| über 3,0 g und 4,0 g binnen 30 ms; Absprung = erstes Unterschreiten von 1,0 g nach dem letzten Wert ≥ 2,0 g; gültig bei Flug 0,10–0,80 s **und** Median |a| im Flug < 0,7 g (`JUMP_FLIGHT_MEDIAN_MAX_G`), sonst zählt die Landung wie ein Wert ≥ 2,0 g; Ausnahme: ein Wert ≥ 2,0 g, auf den binnen 30 ms eine Landung folgt, verwirft den Absprung nicht; 1,8 s ohne gültigen Sprung → verworfen; 1,0 s Sperre nach einem Sprung. Zeiten linear interpoliert, Höhe = 9,81 · Flug² / 8. Alle Schwellen als Konstanten. Werte einzeln (`add`, live, ≈ 60 ms Verzögerung durch die zwei 30-ms-Fenster) oder alle auf einmal (`detectAll`) – gleiche Logik |
| `SensorViewModel.kt` | Reaktivsprung: Erkennung live mit 1/200 s je Wert; nach dem Stopp und beim Wiederherstellen der letzten Messung neu mit der gemessenen Rate (= `t_s` der CSV). Log je Sprung (`JUMP n=… land_s=… takeoff_s=… land2_s=… contact_s=… flight_s=… height_cm=…`), je Verwerfen mit Grund (`JUMP reject t_s=… reason=…`, z. B. „flight median 1.02 g >= 0.70“), Zusammenfassung `JUMP recompute reason=stop|restore … jumps=… rejected=…`. Liste leer bei Start und Profilwechsel |
| `SensorScreen.kt` | Liste „Nr · Kontakt · Flug · Höhe“ unter Start/Teilen, `JUMP_ROWS = 5`, neuester oben; vor dem ersten Sprung nichts |
| Test-Ressourcen `app/src/test/resources/jumps/` | 7 CSVs aus `claude/daten/` (≈ 4,1 MB): 11-23-52, 11-21-37, 17-24-10 (Tim), Ruhe 11-20-15 / 11-23-08, Klopfen 11-20-47 / 11-23-26 |

### Tests

`JumpDetectorTest` (7): Manfred 0x00 (Zeiten, Kontakt, Flug, Höhe), Manfred 0x04, Tim 0x04 (braucht die Ausnahme
vor der Landung), Ruhe und Klopfen ohne Sprung, Klopfen wird über den Flug-Median verworfen, Wert für Wert = alles
auf einmal, Höhenformel. Ergebnis (Zeiten in s, Sollwerte ±5 ms):

| Datei | Sprünge | Landung / Absprung / Landung |
|---|---|---|
| 11-23-52 (0x00) | 3 | 4,783/5,063/5,316 · 29,447/29,733/30,017 · 53,774/54,090/54,364 – Kontakt 0,280/0,285/0,316, Flug 0,254/0,285/0,275, Höhe 7,9/9,9/9,3 cm |
| 11-21-37 (0x04) | 3 | 4,690/5,021/5,269 · 15,335/15,660/15,883 · 44,719/45,013/45,268 |
| 17-24-10 (Tim, 0x04) | 3 | 5,515/5,826/6,065 · 12,844/13,173/13,487 · 20,548/20,863/21,167 |
| Ruhe, Klopfen (4 Dateien) | 0 | – |

### Prüfung am S20 (26.11.2026, 12:18, Sensor am Tisch)

- Reaktivsprung, Messung 4 s: `JUMP start rate=200`, nach dem Stopp `JUMP recompute reason=stop rate_hz=200.280
  n=824 jumps=0 rejected=0`; keine Liste (kein Sprung), kein Absturz.
- App beendet und neu gestartet: `JUMP recompute reason=restore … jumps=0`.
- **Nicht geprüft:** Liste und Meldung mit echten Sprüngen (geht nur mit Sprüngen, Abnahme 5). Platz gerechnet:
  Kopf + 5 Zeilen à 14 sp ≈ 92 dp, frei ≈ 140 dp (getrennt) bzw. ≈ 190 dp (verbunden). Passt es nicht, meldet das
  Log `UI side bar does not fit …`.

### Hinweise für Abnahme 5 (Manfred)

- Reaktivsprung wählen, Sensor oberhalb des Sprunggelenks, Start, drei Niedersprünge von der 22-cm-Kiste, dazwischen
  gehen, Stopp, Teilen.
- Erwartet: nach jedem Sprung eine Zeile, Kontakt etwa 0,25–0,35 s, Flug etwa 0,2–0,3 s; Gehen und Klopfen keine Zeile.
- Danach bitte Bescheid geben: Ich hole CSV und logcat und trage das Ergebnis hier ein.

## Nachtrag 1: Distanz statt |a| in Reaktivsprung (26.11.2026)

Entscheidung Manfred (Design-Chat): In Reaktivsprung wird statt |a| die Höhe über der Zeit gezeigt.

### Änderungen

| Datei | Änderung |
|---|---|
| `measurement/Recording.kt` | `Curve.inChart` (Standard `true`); `AABS` mit `inChart = false` (aufgezeichnet, CSV `XYZ_g`, nicht gezeichnet, kein Knopf); neue Kurve `S` („Z“, CSV `s_cm`); `View.chartCurves`; `Recording.setValue` (Wert nachträglich ersetzen, Min/Max werden nur erweitert) |
| `measurement/JumpDetector.kt` | `flightDistance(jump, rate, size, set)`: Wurfparabel s(τ) = g/2 · τ · (T − τ) in cm für die Werte strikt im Flug; `distanceCm(jumps, size, rate)`: 0 außerhalb der Flüge |
| `SensorViewModel.kt` | Reaktivsprung zeichnet je Wert |a| und s = 0 auf; bei jedem erkannten Sprung wird die Parabel rückwirkend für die Werte des Flugs eingetragen (Live-Rate 1/200 s); nach dem Stopp und beim Wiederherstellen wird s komplett aus der Neuberechnung (gemessene Rate) gesetzt. Meldezeile und Liste unverändert |
| `SensorScreen.kt` | Kurvenknöpfe nur für `chartCurves`; Überschrift „Distanz“, y-Achse „s [cm]“ |
| `DisplayStore.kt` | `FIRST_START` mit `S` statt `AABS`; Kurven mit `inChart = false` sind nie sichtbar (auch wenn ein Dev-Build sie gespeichert hat) |
| `ui/theme/Color.kt`, `strings.xml` | `S` blau `#1D4ED8` wie Z; „Distanz“, „s [cm]“ (Text „|a| [g]“ entfernt) |

### Tests

226 Tests, 0 Fehler. Neu bzw. geändert:
- `JumpDetectorTest.distanceIsZeroOutsideTheFlightAndPeaksWithTheHeight` (11-23-52, Sprung 1): s = 0 bis zum
  Absprung und von der Landung bis zum nächsten Sprung, > 0 im Flug, Wert in der Mitte des Flugs 7,9 cm ± 0,1,
  Maximum = Höhe ± 0,01 cm.
- `CsvExportTest.jumpHeadColumnsAndFileName`: Spalten `…;XYZ_g;s_cm`, Wertezeile mit beiden.
- `MeasurementFileTest`: Reaktivsprung mit zwei Kurven bitgleich nach dem Lesen, CSV aus gelesener Datei = Original.
- `DisplayStoreTest`, `CurveVisibilityTest`: `S` statt `AABS`; neu: |a| nie sichtbar.

### Prüfung am S20 (26.11.2026, 12:24, Sensor am Tisch)

- Reaktivsprung: Überschrift „Distanz“, Knopf „Z“ fest (blau), y-Achse „s [cm]“, leere Kurve (Screenshot); nach
  einer Messung von 3 s eine Linie bei 0 cm (Screenshot), `JUMP recompute reason=stop … jumps=0`.
- CSV `claude/daten/accelerate_2026-11-26_12-24-33_reaktivsprung_200Hz.csv`: Spalten `…;yaw_deg;XYZ_g;s_cm`, z. B.
  `XYZ_g` 1,01715, `s_cm` 0,00000; Kopf Reaktivsprung, 0x00.
- App beendet und neu gestartet: `LAST load ok view=jump`, `JUMP recompute reason=restore`.
- Beim ersten Start nach dem Update meldete die App „Letzte Messung nicht lesbar – verworfen“
  (`labels_mismatch labels=1 curves=2 view=jump`): Die gespeicherte Messung stammte aus dem Dev-Build mit nur
  einer Kurve. Das betrifft nur Geräte mit diesem Dev-Build (nur das S20), nicht Version 57.
- Keine Abstürze (`logcat -b crash` leer).
- **Nicht geprüft:** die Parabel mit echten Sprüngen (Abnahme 5).

## Abnahme 5 (Manfred, zu Hause, S20, 26.11.2026, 12:28)

Reaktivsprung, 200 Hz, 0x1F = `0x00`, drei Niedersprünge von der Kiste, dazwischen gehen. Eine Messung, 61,6 s,
12 240 Werte, gemessen 198,715 Hz. CSV: `claude/daten/accelerate_2026-11-26_12-28-09_reaktivsprung_200Hz.csv`.

Nach dem Stopp (Neuberechnung mit der gemessenen Rate, so wie die Liste sie zeigt):

| Sprung | Landung | Absprung | Landung | Kontakt | Flug | Höhe |
|---|---|---|---|---|---|---|
| 1 | 6,901 s | 7,250 s | 7,519 s | 0,348 s | 0,269 s | 8,9 cm |
| 2 | 31,659 s | 32,015 s | 32,281 s | 0,357 s | 0,266 s | 8,7 cm |
| 3 | 56,253 s | 56,572 s | 56,892 s | 0,320 s | 0,320 s | 12,6 cm |

- Live (mit 1/200 s) dieselben drei Sprünge: Kontakt 0,346 / 0,354 / 0,318 s, Flug 0,267 / 0,264 / 0,318 s, Höhe
  8,8 / 8,6 / 12,4 cm. Die absoluten Zeiten verschieben sich beim Stopp um bis zu 0,36 s (Rate 200 → 198,7 Hz),
  Kontakt und Flug um höchstens 3 ms – wie im Plan erwartet.
- Verworfen (Log, mit Grund): 3 erste Landungen ohne gültigen Sprung binnen 1,8 s (Gehen, t ≈ 12,9 / 20,9 / 38,5 s),
  1 Landung mit Flug 1,388 s außerhalb 0,10–0,80 s, 3 Landungen in der Sperre nach einem Sprung. Keine Zeile durchs
  Gehen.
- Kontakt 0,32–0,36 s: am oberen Rand des erwarteten Bereichs 0,25–0,35 s (Sprung 2 knapp darüber). Flug
  0,27–0,32 s: im bzw. knapp über dem Bereich 0,2–0,3 s. Fachliche Bewertung: Design-Chat.
- Kein Absturz, rechte Spalte ohne Scrollen (keine Logzeile `UI side bar does not fit`).

## Nachtrag 2: Liste der Sprünge als Tabelle (26.11.2026)

Entscheidung Manfred (Design-Chat): Einheiten nur im Kopf, Werte in ms.

### Änderungen

| Datei | Änderung |
|---|---|
| `SensorScreen.kt` | `JumpList`: Kopf zweizeilig („Nr · Kontakt · Flug · Höhe“ fett, darunter „[ms] · [ms] · [cm]“), dünne Linie in `Divider` (#EFE6E0); Zeilen ohne Einheiten: Nr, Kontakt und Flug in ms ganzzahlig, Höhe mit einer Nachkommastelle; alle Spalten rechtsbündig in Monospace, gleiche Spaltenbreiten in Kopf und Zeilen (`JUMP_COLUMNS` 0,6 / 1,2 / 1,0 / 1,0); neuester oben, `JUMP_ROWS = 5` |
| `SensorViewModel.kt` | Meldezeile „Sprung 3: Kontakt 320 ms · Flug 320 ms · 12,6 cm“ |

Logzeilen und CSV unverändert. Der einzeilige Kopf „Kontakt [ms]“ passt in der 200-dp-Spalte nicht (12 Zeichen in
≈ 58 dp), deshalb zweizeilig wie im Nachtrag vorgesehen.

### Tests

226 Tests, 0 Fehler (die Anzeige hat keine Unit-Tests; Erkennung und Werte unverändert).

### Prüfung am S20 (26.11.2026, 12:43)

- App neu gestartet: letzte Messung (Abnahme 5) wiederhergestellt, `JUMP recompute reason=restore … jumps=3`.
- Tabelle (Screenshot): Kopf „Nr Kontakt Flug Höhe“ / „[ms] [ms] [cm]“, Linie darunter, Zeilen
  3 · 320 · 320 · 12,6 – 2 · 357 · 266 · 8,7 – 1 · 348 · 269 · 8,9; rechtsbündig, Spalten bündig mit dem Kopf.
- Kurve „Distanz“ zeigt die drei Parabeln (8,9 / 8,7 / 12,6 cm).
- Rechte Spalte ohne Scrollen (keine Logzeile `UI side bar does not fit`); unter der dritten Zeile ist Platz für
  zwei weitere bis zur Überschrift „Distanz“.
- **Nicht geprüft:** die neue Meldezeile in ms – sie erscheint nur live bei einem Sprung (nach dem Wiederherstellen
  zeigt die Meldezeile „Letzte Messung …“).

## Nachtrag 3: alle Sprünge, Tabelle scrollt (26.11.2026)

Rückmeldung Heli (Design-Chat): ein Satz kann 10 und mehr Sprünge haben.

### Änderungen

| Datei | Änderung |
|---|---|
| `measurement/JumpTable.kt` (neu) | `rows(jumps)`: alle Sprünge, neuester zuerst, ohne Einheiten (Nr; Kontakt, Flug in ms ganzzahlig; Höhe in cm mit einer Nachkommastelle) – reine Funktion, aus `SensorScreen` herausgelöst |
| `SensorScreen.kt` | `JumpList`: Kopf (zweizeilig, Linie) bleibt stehen; darunter ein Bereich mit fester Höhe von `JUMP_ROWS = 5` Zeilen (5 × 14 sp), in dem alle Zeilen scrollen. Die übrige rechte Spalte bewegt sich nicht. Bei neuer Liste (neuer Sprung live, Neuberechnung nach dem Stopp, Wiederherstellen) springt der Bereich nach oben (`scrollTo(0)`, Schlüssel: Anzahl und letzter Sprung) |

Keine Obergrenze mehr für die Zahl der Sprünge (`JUMP_ROWS` ist nur noch die sichtbare Höhe). Logzeilen, CSV,
Meldezeile unverändert.

### Tests

229 Tests, 0 Fehler. Neu `JumpTableTest`: 12 Sprünge → 12 Zeilen, Nr 12 … 1 (neuester zuerst); Werte
„3 / 320 / 320 / 12,6“ ohne Einheiten; keine Sprünge → keine Zeilen.

### Prüfung am S20 (26.11.2026, 13:03)

- Installiert, App startet ohne Absturz (`logcat -b crash` leer).
- **Offen:** Screenshot mit der Messung von 12:28. Beim Neustart meldete die App `LAST load none` – die letzte
  Messung war nicht mehr gespeichert (um 12:43 wurde sie noch geladen). Gelöscht wird sie beim Start einer neuen
  Messung oder beim Profilwechsel. **Geklärt:** Manfred hat zwischen 12:43 und 13:03 das Profil gewechselt; damit
  wurde die letzte Messung wie vorgesehen gelöscht (Story 62, Regel 3) – kein Fehler. Die CSV der Messung liegt in
  `claude/daten/`. Außerdem war der Bildschirm aus (App sofort im
  Hintergrund).
- **Offen (Manfred heute Abend):** Scrollen mit mehr als 5 Sprüngen und Sprung nach oben bei einem neuen Sprung –
  geht nur mit echten Sprüngen.

## Nachtrag 5: Absprung am letzten Maximum, Down-Phase in „Distanz“ (26.11.2026, Version 59)

Design-Chat 26.11.2026 (Zeitlupenvideo Tim, 240 Bilder/s): Der Fuß hebt auf der Spitze des letzten kurzen
Ausschlags ab. Version 58 war schon committet, deshalb **Version 59**.

### Änderungen

| Datei | Änderung |
|---|---|
| `measurement/JumpDetector.kt` | A: Gemeldeter Absprung = letztes lokales Maximum von |a| ≥ 2,0 g vor dem Flug (Abtastzeitpunkt, ohne Interpolation): vom letzten Wert ≥ 2,0 g zurück die steigende Flanke hinauf. Das Unterschreiten von 1,0 g bleibt die Bedingung für den Flugbeginn: Flug-Median und Prüfung 0,10–0,80 s laufen wie bisher ab dem Unterschreiten; Kontakt, Flug, Höhe und Parabel ab dem neuen Absprung. B: `JUMP_DROP_HEIGHT_CM = 10.0`, `dropPhase(landing)`: s(τ) = h0 − g/2 · τ² von 10 cm bis 0 genau zur ersten Landung, Fallzeit 0,143 s, 20 Teilstücke |
| `chart/AccelChart.kt` | `HintLine` (Andeutungslinie): in der Farbe der Kurve mit 40 % Deckkraft, nicht gestrichelt |
| `SensorScreen.kt` | Reaktivsprung: je Sprung eine Down-Phase vor der ersten Landung (aus `ui.jumps`, also live erst mit dem Sprung, nach dem Stopp/Wiederherstellen aus der Neuberechnung). y-Achse reicht bei vorhandenen Sprüngen mindestens bis 11 cm (10 cm + Rand), damit die Down-Phase bei niedrigen Sprüngen (z. B. 8,8 cm) oben nicht abgeschnitten wird |
| `app/build.gradle.kts` | Version 59 |
| Test-Ressource | `jumps/accelerate_2026-11-26_18-51-18_reaktivsprung_200Hz.csv` (Tim, 0x00) |

Nicht geändert: Tabelle, Meldezeile, Log-Format, CSV (`s_cm` bleibt die gemessene Größe, 0 vor der ersten
Landung). Bodenkontakt bleibt flach auf 0.

### Tests

231 Tests, 0 Fehler. `JumpDetectorTest`:
- Tim 18-51-18 (0x00): Zeiten, Kontakt, Flug, Höhe – getroffen.
- Manfred 11-23-52 (0x00): Zeiten – getroffen.
- Absprung liegt auf einem Abtastwert, ist lokales Maximum ≥ 2,0 g, danach bis zum Flug kein neues Maximum ≥ 2,0 g.
- 0x04-Dateien (11-21-37, Tim 17-24-10): je 3 Sprünge (nur Anzahl). Ruhe und Klopfen: 0.
- Down-Phase: beginnt 0,143 s vor der Landung bei 10 cm, endet bei 0 genau zur Landung, fällt stetig, halbe Fallzeit
  = 7,5 cm.
- Distanz: 0 außerhalb des Flugs, Maximum = Höhe.

Ergebnisse (Zeiten in s, Sollwerte ±5 ms):

| Datei | Sprünge | Landung / Absprung / Landung | Kontakt / Flug / Höhe |
|---|---|---|---|
| 18-51-18 (Tim, 0x00) | 3 | 16,365/16,579/16,962 · 23,905/24,121/24,551 · 31,678/31,890/32,278 | 214/216/212 ms · 383/429/388 ms · 18,0/22,6/18,5 cm |
| 11-23-52 (Manfred, 0x00) | 3 | 4,783/5,048/5,316 · 29,447/29,718/30,017 · 53,774/54,080/54,364 | 265/270/307 ms · 269/300/284 ms · 8,9/11,0/9,9 cm |
| 11-21-37 (0x04) | 3 | 4,690/4,975/5,269 · 15,335/15,588/15,883 · 44,719/44,998/45,268 | – |
| 17-24-10 (Tim, 0x04) | 3 | 5,515/5,789/6,065 · 12,844/13,135/13,487 · 20,548/20,834/21,167 | – |
| Ruhe, Klopfen (4 Dateien) | 0 | – | – |

Tim Sprung 2: Kontakt 216 ms, Flug 429 ms (Soll 430, innerhalb ±5 ms); Sprung 3 Kontakt 212 ms (Soll 213).

### Abnahme 5 neu gerechnet (12-28-09, gemessene Rate 198,715 Hz)

| Sprung | Landung | Absprung | Landung | Kontakt | Flug | Höhe |
|---|---|---|---|---|---|---|
| 1 | 6,901 s | 7,231 s | 7,519 s | 330 ms | 287 ms | 10,1 cm |
| 2 | 31,659 s | 31,996 s | 32,281 s | 337 ms | 286 ms | 10,0 cm |
| 3 | 56,253 s | 56,558 s | 56,892 s | 306 ms | 334 ms | 13,7 cm |

Vorher (Version 58): Kontakt 348/357/320 ms, Flug 269/266/320 ms, Höhe 8,9/8,7/12,6 cm. Der Absprung liegt 14–19 ms
früher; Kontakt kürzer, Flug und Höhe größer um denselben Betrag.

### Prüfung am S20 (26.11.2026, 19:28)

- Version 59 installiert, App gestartet: letzte Messung (Tim 18-51-18) wiederhergestellt,
  `JUMP recompute reason=restore rate_hz=198.869 n=8192 jumps=3 rejected=4`, Sprünge wie in der Tabelle oben
  (16,579 / 24,121 / 31,890 s).
- Bildschirm war zunächst aus (Screenshot schwarz); Manfred hat ihn eingeschaltet und um 19:31 eine neue Messung
  gemacht (31,2 s, 6208 Werte, gemessen 198,751 Hz). Live: `JUMP n=1 land_s=4.056 takeoff_s=4.205 land2_s=4.442`
  (Kontakt 149 ms, Flug 237 ms, 6,9 cm); nach dem Stopp neu gerechnet: Landung 4,081 s, Absprung 4,231 s, Landung
  4,470 s, Kontakt 150 ms, Flug 239 ms, 7,0 cm. Zwei Landungen ohne gültigen Sprung verworfen (2,102 s, 9,565 s).
- Screenshot 19:33 (Kurve auf ≈ 3,2–5,2 s gezoomt): hellblaue Down-Phase von 10 cm (≈ 3,94 s) auf 0 genau bei der
  ersten Landung (≈ 4,08 s), danach flach auf 0 (Bodenkontakt), dunkelblaue Parabel bis 7,0 cm, wieder 0 ab der
  Landung. y-Achse bis über 10 cm, die Down-Phase ist nicht abgeschnitten. Tabelle: 1 · 150 · 239 · 7,0. Down-Phase
  nicht beschriftet.
- **Nicht geprüft:** dass die Down-Phase live mit dem Sprung erscheint (kein Screenshot während der Messung).
- Keine Abstürze (`logcat -b crash` leer).

### Abnahme Nachtrag 5

Manfred, 26.11.2026: Abnahme ok. Commit durch Manfred.
