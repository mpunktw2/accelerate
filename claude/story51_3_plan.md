# Story 51 – Geschwindigkeit der Hantelstange (Hanteltraining) – Plan

Stand 25.11.2026. Antwort auf `claude/story51_2_briefing.md`. Grundlage: Auszug `story51_1_auszug.md`, Code nach
Commit `71a5683` (Version 55), Messungen in `claude/daten/` (9 CSVs vom 23.11., 2 vom 24.11.). Noch keine
Codeänderung.

**Hinweis zur Nachrechnung:** V1–V3 habe ich vor dem Coding mit einem
Python-Skript nachgerechnet, das nur liest und genau die Regeln 2–5 und 7 umsetzt (Zeilen mit Rohwerten der CSV,
`u` wie `Attitude.up`). Den Kotlin-`VelocityTracker` und den Mess-Test schreibe ich als ersten Schritt nach der
Freigabe. Der Mess-Test muss dann dieselben Zahlen liefern (Rundung ±0,01 m/s). Weichen sie ab, melde ich das vor
dem Weiterbauen.

## Zuordnung der Dateien

| Datei (Startzeit) | Inhalt laut Daten |
|---|---|
| 23.11. 17-02, 17-04, 17-18 | Umsetzen + Ausstoß (Paare mit kurzer Ruhe dazwischen) |
| 23.11. 17-07, 17-11, 17-14 | Reißen (Spitzen 2,6–3,3 m/s) |
| 23.11. 17-20 | 12 s Ruhe, keine Bewegung |
| 23.11. 17-21 | **kein Training:** Drehrate bis 2000 °/s (Anschlag), Schütteln oder Werfen |
| 23.11. 17-24 | **nicht Hanteltraining** (laut Manfred: 3 Reaktivsprünge, Sensor am Sprunggelenk, 200 Hz). In V1/V2 nicht ausgewertet |
| 24.11. 10-08, 10-19 | Schüttel-Messungen |

## V1 – Nachrechnung

Einstellungen: Ruhe |w| < 100 °/s und ||a| − 1| < 0,1 g über ≥ 0,25 s. g_Ruhe = Mittel von a·u über die ganze Ruhe.
Δt = 1 / gewählte Rate (siehe Abweichung 1). Zugbeginn = Ende der Ruhe davor. Gelistet sind Buckel über 1,2 m/s.

| Datei | Ruhen | Dauer | g_Ruhe | Lage max | Zugbeginn → **Spitze** @ Zeitpunkt (s) |
|---|---|---|---|---|---|
| 17-02 | 14 | 0,35–5,79 s | 0,973–1,014 | 4,9° | 10,0 → **2,04** @ 10,6; 22,6 → **2,07** @ 23,1; 25,7 → **2,25** @ 26,4; 36,9 → **2,11** @ 37,4; 39,7 → **1,97** @ 40,3 |
| 17-04 | 11 | 0,28–5,33 | 0,982–1,015 | 2,4° | 10,2 → **1,97** @ 10,7; 23,1 → **1,97** @ 23,6; 26,1 → **1,98** @ 26,8 |
| 17-07 | 17 | 0,25–8,63 | 0,974–1,036 | 2,5° | 14,8 → **3,26** @ 15,5; 31,0 → **2,91** @ 31,6; 44,5 → **2,86** @ 45,2 |
| 17-11 | 21 | 0,26–5,56 | 0,984–1,019 | 4,6° | 9,8 → **2,92** @ 10,4; 22,8 → **2,69** @ 23,5; 38,1 → **2,65** @ 38,8 |
| 17-14 | 20 | 0,27–4,10 | 0,967–1,039 | 4,7° | 13,5 → **2,91** @ 14,3; 25,0 → **3,00** @ 25,6; 36,8 → **2,77** @ 37,6; 40,4 → **2,07** @ 42,8 ⁽²⁾ |
| 17-18 | 22 | 0,26–4,49 | 0,915–1,006 | **19,7°** ⁽¹⁾ | 6,5 → **1,45** @ 8,0 ⁽¹⁾; 14,8 → **2,25** @ 15,5; 17,9 → **2,12** @ 18,6; 28,1 → **2,18** @ 28,9; 31,6 → **2,21** @ 32,6; 44,7 → **2,29** @ 45,4; 48,0 → **2,18** @ 48,7; 51,0 → **1,64** @ 53,5 ⁽²⁾ |
| 17-20 | 1 | 11,96 | 1,012 | 0,0° | – (v bleibt 12 s auf 0) |
| 17-21 | 4 | 1,20–5,75 | 1,005–1,011 | 7,1° | Schütteln, nicht auswertbar |
| 24.11. 10-08 | 5 | 0,47–5,52 | **−0,19**–1,01 | **100,6°** | Schütteln |
| 24.11. 10-19 | 6 | 0,39–6,80 | **−0,61**–1,01 | **127,3°** | Schütteln |

**Vergleich mit der Auswertung:** Umsetzen 1,97–2,29 (Auswertung 1,95–2,32), Ausstoß 1,97–2,25 (1,95–2,27),
Reißen 2,65–3,26 (2,68–3,28). Alle innerhalb ±0,1 m/s. Die Spitze kommt 0,5–0,8 s nach dem Zugbeginn. Die
gleitende Lageprüfung ist in den Ruhen in Ordnung.

⁽¹⁾ **Falsche Ruhe** in 17-18 bei 6,3 s: Die Stange dreht sich langsam (37–54 °/s, also unter 100), und |a| ≈ 0,95.
Die Lage weicht dabei 20° ab. g_Ruhe = 0,915 statt ≈ 1,0 ergibt danach einen vorgetäuschten Buckel von 1,45 m/s.
Siehe V2.
⁽²⁾ Spitze erst 2,4–2,6 s nach dem „Zugbeginn“, also Bewegung ohne erkennbare Ruhe davor (vermutlich Absetzen
oder Nachfassen am Ende der Serie). Kein Hauptzug.

## V2 – Ruheschwellen

| Variante | Hauptzüge > 1,5 m/s gefunden | Lage max im Training | Bemerkung |
|---|---|---|---|
| **Briefing: 100 °/s, 0,1 g, 0,25 s** | **alle** | 19,7° (eine falsche Ruhe) | **entschieden** |
| 0,05 g statt 0,1 g | 8 Züge fehlen | 4,8° | Schulter-Ruhe (Atmung) wird verpasst, Ausstoß verschmilzt mit Umsetzen → **zu streng** |
| 50 °/s statt 100 °/s | 1 Ausstoß fehlt (17-02) | 5,6° | Schulter-Ruhe bei 25,3 s verpasst |
| 0,30 s statt 0,25 s | alle, Werte gleich | 4,9° | entfernt die falsche Ruhe, aber kürzeste Schulter-Ruhe in den Daten: 0,32 s (17-18) → sehr knapp |
| 150 °/s | alle | 17,7° | kein Vorteil |

- **Falsche Ruhe mitten in einem Zug** (Spitze abgeschnitten): bei keinem Hauptzug. Jede Spitze liegt 0,5–0,8 s nach
  dem Ruhe-Ende, und keine Ruhe beginnt vor einer Spitze.
- **Verpasste Ruhe:** Vor jedem Hauptzug wird eine Ruhe am Boden erkannt (0,4–8,6 s) und vor jedem Ausstoß eine in
  Schulterlage (0,32–0,76 s).
- Die Variantenrechnung lief zunächst mit 17-24. Ohne diese Datei ändert sich keine Aussage der Tabelle:
  17-24 hatte in jeder Variante dieselbe Zahl an Buckeln, und die Lage blieb ≤ 2,6°. Die fehlenden bzw. falschen
  Züge stammen alle aus den Hanteldateien.
- **Entschieden (Manfred, 25.11.): Schwellen wie im Briefing.** Die eine falsche Ruhe (⁽¹⁾) lässt sich in diesen Daten nur mit 0,30 s
  vermeiden, und das gefährdet kurze Schulter-Ruhen. Mit der Lageschwelle 10° zeigt die App dort 1,5 s lang
  „Lage unsicher“, und das stimmt in diesem Fall auch: Die Ruhe war unsicher.

## V3 – Lageschwelle

| | größter Lagewinkel in Ruhe |
|---|---|
| Training (6 Dateien, ohne 17-24) ohne die falsche Ruhe | **4,9°** |
| falsche Ruhe 17-18 (V2) | 19,7° |
| Schütteln 23.11. 17-21 (Sensor hat sich nicht verfangen) | 7,1° |
| Schütteln 24.11. 10-08 | **100,6°** (bleibt 5,5 s lang falsch) |
| Schütteln 24.11. 10-19 | **42,2°**, **127,3°**. Springt **mitten in einer Ruhe** bei 17,5 s auf 0,3° |

**Vorschlag: 10° wie im Briefing.** Das ist doppelt so viel wie das Maximum echter Trainings-Ruhen (4,9°) und
weniger als ein Viertel des kleinsten Schüttel-Werts (42°).

**Wichtig für Abnahme 4:** Wird die Lage nur zu Beginn einer Ruhe geprüft, bliebe die Meldung beim Liegen auf dem
Tisch stehen. Der Sensor fängt sich nämlich erst nach etwa 2 s Liegen, also mitten in der Ruhe. → Abweichung 2:
Ich prüfe die Lage in jeder laufenden Ruhe **gleitend über die letzten 0,25 s**. Nachgerechnet: In 10-19
erscheint die Meldung bei 3,6 s und verschwindet bei 17,7 s. In 10-08 bleibt sie (Sensor nicht gefangen). Im
Training erscheint sie einmal in 17-18 (6,6–8,0 s), sonst nie.

## V4 – Einbau

**Berechnung:** neue reine Kotlin-Klasse `measurement/VelocityTracker.kt` (Zustand einer Messung).
- `VelocityTracker(rateHz: Int)`; `fun next(reading: SensorReading): Step` mit `Step(v: Double, event: Event?)`.
- `Event`: `RestStart`, `RestEnd(durationS, gravityG, attitudeDeg)`, `AttitudeChanged(uncertain, angleDeg)`.
  Dazu `restCount`.
- Ablauf je Wert: Ruhekandidat prüfen (|w|, ||a| − 1|). Bestätigt nach `ceil(0,25 s × Rate)` Werten → ab dann v = 0.
  Werte davor behalten den integrierten Wert (Regel 5). Summen für g_Ruhe (Mittel a·u über die ganze Ruhe). Fenster
  der letzten N Werte für die Lageprüfung. Außerhalb der Ruhe (und nach der ersten Ruhe): `v += (a·u − g_Ruhe) ·
  9,80665 / Rate`. Vor der ersten Ruhe v = 0.
- Wiederverwendet: `Attitude.up` (u aus Roll/Pitch), `Vec3`.
- Konstanten im Companion: `REST_GYRO_DPS = 100.0`, `REST_ACCEL_G = 0.1`, `REST_MIN_S = 0.25`,
  `ATTITUDE_MAX_DEG = 10.0`, `STANDARD_GRAVITY = 9.80665`.

**Sitz und Lebensdauer:** `SensorViewModel`, Feld `velocity: VelocityTracker?`.
- `startMeasurement`: neu anlegen, wenn `ui.view == BARBELL`, mit `ui.rate.hz`. Log `VEL start rate=… state=…`.
- `recordSample` (BARBELL): `step = velocity.next(reading)`, `rec.add(reading, doubleArrayOf(step.v))`.
  Ereignisse loggen: `VEL rest start t=…`, `VEL rest end dur_s=… g=… attitude_deg=…`, `VEL attitude uncertain|ok
  angle_deg=…`. Bei `uncertain`: `ui.message` = Fehler „Lage des Sensors unsicher – kurz ganz ruhig ablegen“. Bei
  `ok`: Meldung weg, wenn es noch diese ist.
- `stopMeasurement`: Gab es keine Ruhe und n > 0, wird an die Stoppmeldung „ – keine Ruhe erkannt – vor dem Zug kurz
  ruhig halten“ angehängt. Log `VEL summary rests=…`.

**Einheit und Titel je Profil, mit möglichst wenig Neuem:**
- `Curve` bekommt ein Feld `csvColumn` mit dem vollständigen Spaltennamen: `X_g`, `Y_g`, `Z_g`, `XYZ_g` (Default
  unverändert) und `v_m/s`. Die CSV nimmt den Spaltennamen daraus statt aus `"${label}_g"`. Grund: Der Button
  heißt weiter „Z“, die Spalte laut Briefing aber `v_m/s` (Manfred, 25.11.). `ExportInfo.curveLabels` bleibt, wie
  es ist (Dateiformat Story 62).
- y-Titel und Überschrift: In `SensorScreen` gibt es schon `when (ui.view)`. Dort kommen für BARBELL die neuen
  Strings `axis_velocity` „v [m/s]“ und `curves_heading_velocity` „Geschwindigkeit“ dazu. Kein neues Konzept.
- Seitenleiste (Manfred, 25.11.): Im Hanteltraining fällt nur der XY-Button weg. Es bleiben die Überschrift
  „Geschwindigkeit“ und der Z-Button. Dieser ist immer ausgewählt dargestellt und reagiert nicht auf Antippen
  (kein Umschalten, keine Meldung). Allgemeine Regel in `SensorScreen`: Hat ein Profil genau eine Kurve, ist ihr
  Button fest ausgewählt.

**Kurven:** In `Curve` fallen `AV`, `AH` weg, neu ist `V("v", R.string.curve_z, View.BARBELL, csvColumn = "v_m/s")`.
Der Button heißt also „Z“.
- Farbe blau `0xFF1D4ED8`.
- `DisplayStore.FIRST_START = {ARES, V}`. Alte Schlüssel `show_av`/`show_ah` werden nicht mehr gelesen, `show_v`
  bekommt den Startwert (Log „first start: v“).

**Weitere Stellen:**
- `CsvExport`: Zweig `else` → `View.BARBELL`. Die Kopfzeile „Lageformel“ wird ersetzt durch „Geschwindigkeit; v
  senkrecht = Summe (a·u − g_Ruhe) · 9,80665 m/s² · Δt, in Ruhe 0; Ruhe = |w| < 100 °/s und ||a| − 1 g| < 0,1 g für
  ≥ 0,25 s; g_Ruhe = Mittel a·u der letzten Ruhe“. Die Zahlen kommen aus den Konstanten des Trackers.
- `MeasurementFile`: keine Änderung. Eine Hanteltraining-Datei aus v55 hat 2 Kurvenbeschriftungen, das
  Hanteltraining jetzt 1 → `labels_mismatch` → „nicht lesbar – verworfen“ (Regel 10). Weil der Schlüssel neu ist
  (`v`), ist eine Verwechslung ausgeschlossen.
- `YAxis`: Zahlen unverändert. Das Log „-1..+1 g“ bekommt keine Einheit mehr, und die Kommentare werden neutral.
- Nicht geändert: `Recording`, `Attitude`, Default, Rohwerte (auch „a vertikal/horizontal“), Kalibrierung,
  `Decimator`, `AccelChart` (bis auf Kommentare).
- `app/build.gradle.kts`: Version 56.
- `CLAUDE.md`: Abschnitt „Workflow (Design-Chat → Briefing → Umsetzung)“ wörtlich wie vorgegeben ergänzen.

**Tests:**
- Neu `VelocityTrackerTest`: alle Fälle aus dem Briefing. Dazu: Werte in den ersten 0,25 s einer Ruhe bleiben
  integriert; Lage springt in einer laufenden Ruhe → Meldung an und wieder aus.
- Neu `VelocityEvaluation` (Mess-Test, JUnit 4 `@Ignore("Nur auf Anforderung")`): liest
  `../claude/daten/*.csv` und schreibt `claude/daten/story51_auswertung.csv` (Ruhen und Buckel je Datei).
- Angepasst: `RecordingTest`, `CurveVisibilityTest`, `DisplayStoreTest`, `ViewTest` (AV/AH → V),
  `CsvExportTest` (Spalte `v_m/s`, Kopfzeile), `MeasurementFileTest`/`LastMeasurementStoreTest`
  (Hanteltraining mit 1 Kurve, plus: eine Datei im v55-Aufbau mit `av`, `ah` → unlesbar).
- Default-Tests bleiben unverändert grün.

## Abweichungen / Auslegungen zur Freigabe

1. **Δt = 1 / gewählte Rate** statt Index-Zeit. Ein Wert wird beim Eintreffen einmal berechnet (Regel 5). Die
   laufend geschätzte Rate liegt in den ersten 2 s bis zu 9 % daneben (Bündelung). Die gewählte Rate liegt in allen
   11 Dateien gleichmäßig 0,4–0,7 % über der gemessenen. Die Spitzen fallen dadurch um 0,6 % zu niedrig aus
   (≤ 0,02 m/s). Risiko: Übernimmt der Sensor die Rate nicht („nicht übernommen“), stimmt v nicht. Deshalb wird der
   Ratenzustand beim Start geloggt.
2. **Lageprüfung gleitend über die letzten 0,25 s** in jeder laufenden Ruhe, statt einmal über die ganze Ruhe (V3,
   Abnahme 4). g_Ruhe bleibt das Mittel über die ganze Ruhe (Regel 3). Mit Fenster streuen die Spitzen um
   ±0,1–0,2 m/s (Atmung).
3. **JUnit 4:** `@Ignore` statt `@Disabled` (das Projekt hat JUnit 4.13.2).
4. Die Stoppmeldung ersetzt eine stehende Lage-Meldung, wie bei allen Meldungen (die neueste gilt).
5. **Seitenleiste** (Regel 8 sagt „Umschalter entfällt“): Nach Rücksprache bleibt der Z-Button, fest ausgewählt und
   ohne Reaktion. Nur XY fällt weg.
6. **CSV-Spaltenname** als eigenes Feld `Curve.csvColumn`, weil Button-Beschriftung („Z“) und Spalte (`v_m/s`) jetzt
   verschieden sind.

## Entscheidungen 25.11.2026 (Rückfragen)

- Ruheschwellen wie im Briefing: 100 °/s, 0,1 g, 0,25 s.
- Seitenleiste: Überschrift „Geschwindigkeit“ und Z-Button, fest ausgewählt, reagiert nicht. XY fällt weg.
- CSV-Spalte `v_m/s`.
- 17-24-10: drei Reaktivsprünge, Sensor am Sprunggelenk, nicht Hanteltraining. Nicht ausgewertet.

## Abnahme

Wie im Briefing, 1–8, logcat durchgehend mitgeschrieben. Für Abnahme 6 lege ich vor der Installation von v56 mit
v55 eine Hanteltraining-Messung ab. Die gerade installierte v55 hat keine abgelegte Datei.
