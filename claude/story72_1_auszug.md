# Story 72 – Leistung im Hanteltraining (Auszug)

Stand 17.12.2026, Modus auto. Ich habe nur gelesen und keinen Code geändert. Am S20 habe ich zwei Screenshots gemacht,
sonst nichts. Code-Stand: `1a77e2d 61: Story A60 - Prozess-Nachzug aus der Stopwatch`, Arbeitsbaum sauber.
Pfade unten relativ zu `app/src/main/java/at/wima/accelerate/`.

---

## 1. Rechnung im Hanteltraining (`measurement/VelocityTracker.kt`)

**Aufbau:** `VelocityTracker(rateHz: Int)` ist reines Kotlin und rechnet kausal. `next(reading)` wird je Messwert einmal
aufgerufen und gibt `Step(v, events)` zurück. Ein einmal berechneter Wert wird nie mehr geändert.

**Eingänge je Wert** (`SensorReading`): `ax, ay, az` (g, roh, **ohne** Kalibrierung), `wx, wy, wz` (°/s), `roll, pitch` (°).
`yaw` wird nicht verwendet. `rateHz` ist die **gewählte** Rate (`effectiveRate().hz`, im Hanteltraining = Rate aus
„Rohwerte“), nicht die gemessene.

**Rechnung je Wert** (`next`, Z. 73–126):
- `u = Attitude.up(roll, pitch)` = Einheitsvektor „oben“. `a = (ax, ay, az)`. `au = a·u` (g).
- `w = |(wx, wy, wz)|`. **Ruhig** heißt: `w < 100 °/s` **und** `||a| − 1| < 0,1 g` (`REST_GYRO_DPS`, `REST_ACCEL_G`).
- **Ruheerkennung:** Ruhig ab mindestens `REST_MIN_S = 0,25 s`, das sind `restSamples = ceil(0,25 · Rate)` Werte, z. B. 25 bei 100 Hz.
  Ab der Bestätigung ist `v = 0`. Die Werte davor behalten ihren integrierten Wert. Die Ruhe endet mit dem ersten
  nicht ruhigen Wert. Dann gilt **g_Ruhe = Mittel von a·u über die ganze letzte Ruhe** (`gravity`).
- **Außerhalb einer Ruhe:** `v += (au − g_Ruhe) · 9,80665 / rateHz` (m/s). **Vor der ersten Ruhe** gibt es kein g_Ruhe,
  `v` bleibt 0.
- **Reset von v:**
  - in jeder bestätigten Ruhe (`v = 0`),
  - beim Drehraten-Anschlag: sobald eine Achse `|w| ≥ 1990 °/s` (`SATURATION_DPS`) erreicht, ist `v = 0` ohne Integration
    bis zur nächsten bestätigten Ruhe (Ereignisse `Saturated`, `Resumed`).
- **Lageprüfung:** In jeder laufenden, bestätigten Ruhe wird der Winkel zwischen Σa und Σu über die letzten
  `restSamples` Werte mit `ATTITUDE_MAX_DEG = 10°` verglichen. Ändert sich das Urteil, kommt das Ereignis `AttitudeChanged`.
  Die App zeigt dann „Lage des Sensors unsicher – kurz ganz ruhig ablegen“ und nimmt die Meldung zurück, sobald die Lage wieder passt.
- **Ereignisse:** `RestStart`, `RestEnd` (Dauer, g_Ruhe, Winkel), `AttitudeChanged`, `Saturated`, `Resumed`. Alle gehen ins Log
  (`VEL …`, `SensorViewModel.onVelocityEvent`, Z. 852–890). Auf dem Bildschirm erscheint nur die Lagewarnung. Nach dem Stopp
  ohne jede Ruhe kommt die Meldung „… – keine Ruhe erkannt – vor dem Zug kurz ruhig halten“.

**Ausgänge je Wert:** **nur `v`** (und die Ereignisse). `a·u`, `a·u − g_Ruhe` und `g_Ruhe` sind lokale bzw. private
Größen (`au`, `gravity`). Sie werden **nicht** herausgegeben und **nicht** gespeichert.

**Ist „a vertikal + g_Ruhe je Wert“ verfügbar?** **Nein, heute nicht.**
- Live: Der Tracker kennt beides in `next()`, gibt es aber nicht weiter.
- In der Aufzeichnung (`Recording`) stehen je Wert nur `v` und die 9 Rohwerte (ax…yaw als `float`).
  Aus roll/pitch/ax/ay/az ließe sich `a·u` nachträglich neu rechnen. g_Ruhe ginge nur, wenn man den Tracker über die
  gespeicherten Rohwerte noch einmal laufen lässt. Das ist wegen `float` nicht bit-gleich zum Live-Wert (`double`).
- Vor der ersten Ruhe gibt es kein g_Ruhe, dort ist auch „a vertikal“ im Sinn des Trackers nicht bestimmt.
- Zum Vergleich: `Attitude.vertical(a, u) = a·u − 1 g` (fester Wert 1 g, nicht g_Ruhe). Das zeigt die Ansicht „Rohwerte“
  („senkrecht“).

**Live und nach dem Stopp gleich?** **Ja, die Werte sind dieselben, es gibt keine Nachberechnung.**
- `recordSample` (Z. 776–795): Im Hanteltraining wird `v` nur live berechnet und in die `Recording` geschrieben.
- `stopMeasurement` (Z. 604–664) rechnet im Hanteltraining **nichts** neu. Das ist anders als im Reaktivsprung:
  Dort laufen `recomputeJumps` mit der gemessenen Rate und `JumpDetector` erneut.
- Nach einem Neustart kommt `v` 1:1 aus `last_measurement.bin` und wird nicht neu berechnet.
- **Zeitbasis:** `v` integriert mit Δt = 1/**gewählte** Rate. Die x-Achse im Diagramm, die Ablese-Linie und `t_s` in der CSV
  verwenden `i / gemessene Rate` (`Recording.rateHz()`). Das steht so auch im CSV-Kopf („Δt = 1/Rate gewählt“).
- Die Zeiten in den `VEL`-Logzeilen rechnen mit `ui.rate.hz` (gewählt).

**Tests:** `VelocityTrackerTest` mit 11 Tests: Ruhe gibt 0; vor der ersten Ruhe 0; konstante Beschleunigung gibt
lineares v; g ≠ 1 ohne Drift; zu kurze Ruhe; Werte vor der Bestätigung; kurze Ruhe zwischen zwei Zügen setzt zurück;
RestEnd mit Dauer/g/Lage; Anschlag gibt 0 bis zur nächsten Ruhe; Lage über/unter der Grenze; Lage erholt sich in der Ruhe.
`AttitudeTest` (11 Tests) deckt `up`/`vertical` ab.

---

## 2. Diagramm (`chart/AccelChart.kt`, `chart/YAxis.kt`, `chart/ChartCursor.kt`, `SensorScreen.kt`)

- **Zeichnen:** ein Compose-`Canvas`, nur Linien, ungeglättet, Strichstärke 1,5 dp. Gezeichnet werden alle Kurven der
  Aufzeichnung, die in `visible` sind (`rec.curves`). Die Punkte kommen über `Decimator.points(...)`, höchstens ein Punkt
  je Pixelspalte. `hints` sind zusätzliche, hellere Linien (Alpha 0,4) in Kurvenfarbe, heute nur die Niedersprung-Phase im Reaktivsprung.
- **Ränder:** links 44 dp (y-Beschriftung), rechts 8 dp, oben 8 dp, unten 20 dp (`LEFT_PAD_DP` usw.). **Rechts ist kein Platz
  für eine zweite Beschriftung.**
- **y-Achse:** **genau eine.** `YRange(min, max)` in der Einheit der Kurven. `YAxis.required` bildet die Vereinigung über
  **alle sichtbaren** Kurven: 10 % Rand, mindestens 2 (g oder m/s) breit und symmetrisch erweitert, ohne Daten −1…+1.
  Live wird der Bereich nur größer (`grow`). Beim Stopp, beim Umschalten einer Kurve und beim Laden wird er neu bestimmt (`recompute`).
  Teilstriche: `NiceTicks`, Ziel 6. Die Nulllinie ist dunkler (`ChartZeroLine`).
- **Beschriftung:** Der y-Titel steht oben links in der Zeichenfläche: „v [m/s]“ (`R.string.axis_velocity`), im Default
  „a [g]“, im Reaktivsprung „s [cm]“. Der x-Titel „t [s]“ steht unten rechts. Zahlen in deutscher Schreibweise (Komma), 12 sp, Farbe `ChartLabel`.
- **Zweite y-Achse:** **gibt es nirgends in der App.** Auch die Reaktivsprung-Sonderregel (`yRange.union(...)` in
  `SensorScreen`, Z. 176–180) erweitert nur die eine Achse.
- **Farben:** nur in `ui/theme/Color.kt`. `Curve.color()`: X orange `#C2410C`, Y grün `#2B8A3E`, Z blau `#1D4ED8`,
  XYZ anthrazit `#1F2933`. **v blau `#1D4ED8`** (wie Z), s blau. Raster `#EFE6E0`, Hintergrund weiß.
- **Zoom und Schwenken:** nur nach dem Stopp (`gesturesEnabled = !measuring && durationS != null`), nur in der Zeit.
  Zwei Finger zoomen um den Mittelpunkt, ein Finger schwenkt, Doppeltippen zeigt alles (`TimeViewport`, kleinste Spanne 0,2 s).
  Live: 0 … max(5 s, letzte Zeit + 1 s).
- **Knöpfe unter „Geschwindigkeit“** (`SideBarContent`, Z. 399–428): ein `CurveToggle` je Kurve der Ansicht
  (`chartCurves`), Beschriftung aus `Curve.buttonLabel` („Z“ für v), 44 dp hoch. **„Z fest“:** Hat eine Ansicht genau eine
  Kurve (`fixed = curves.size == 1`), ist der Knopf immer an und reagiert nicht (`onToggle = null`). Bei zwei Kurven
  wären die Knöpfe automatisch schaltbar. Dann greifen `CurveVisibility` (mindestens eine Kurve je Ansicht bleibt sichtbar) und
  `DisplayStore` (gespeichert als `show_<key>`, Startwert über `FIRST_START`).
- **Ablese-Linie (Story 63):** Ein Tippen setzt `cursorS` (Zeit, auf einen Messwert eingerastet: `ChartCursor.index` =
  round(t · gemessene Rate)). Ziehen verschiebt die Linie, Tippen auf die Linie blendet sie aus. Die Werte fürs Kästchen kommen aus
  `SensorScreen.cursorRows` → `ChartCursor.rows(t, rec, rate, visible, view, jumps, names)`:
  - erste Zeile „t“ mit `%.3f s`,
  - dann **je sichtbare Kurve der Aufzeichnung** eine Zeile mit Farbpunkt, Name = Knopfbeschriftung („Z“) und Wert
    `ChartCursor.format(curve, recording.value(curve, i))`. Für v ist das `%+.2f m/s`, ohne „−0,00“.

  Eine neue Kurve bräuchte also einen eigenen Zweig in `format` (der `when` ist vollständig, der Compiler verlangt ihn). Live gibt es
  kein Kästchen. Gezeichnet wird es in `drawCursorBox` (weiß, Rahmen 1 dp, 13 sp, Werte monospace rechtsbündig).

**Tests:** `YAxisTest` 6, `ChartCursorTest` 8, `TimeViewportTest` 7, `NiceTicksTest` 5, `DecimatorTest` 7,
`CurveVisibilityTest` 4, `DisplayStoreTest` 6. Für das Zeichnen selbst (`AccelChart`) gibt es keinen Test.

---

## 3. Rechte Leiste im Hanteltraining (`SensorScreen.SideBar`, `ui/Components.kt`)

S20 quer: 2400 × 1080 px bei 480 dpi (3 px/dp), also **800 × 360 dp**. Die Leiste ist **200 dp breit** (`SIDE_BAR_WIDTH`, fest)
und reicht bis zur Unterkante. In den Screenshots ist sie ≈ 336 dp hoch (Oberkante ≈ 24 dp unter dem Bildschirmrand).
Innen: Abstand 8 dp links und rechts, 4 dp oben und unten, 3 dp zwischen den Elementen. Mindestgröße für Bedienelemente: 44 dp.
Hinweis: Passt der Inhalt nicht, scrollt die Leiste, und das Log meldet „UI side bar does not fit …“.

Von oben nach unten (Maße aus dem Code, im Screenshot nachgemessen):

| Element | Maß | Sichtbar |
|---|---|---|
| `StatusBlock` (Punkt 10 dp, Titel 15 sp/20 sp, Detail bodySmall, je 1 Zeile) | ≈ 36 dp hoch | immer |
| Zeile `PrimaryButton` „Start/Stopp“ + `ShareButton` | 44 dp hoch; Teilen 44 × 44 dp, Start = Rest (≈ 137 dp) | immer |
| `SecondaryButton` „Verbinden“/„Trennen“ | 40 dp hoch, volle Breite (184 dp) | **nur wenn nicht verbunden** (Nachtrag 1, Story 58) |
| freie Fläche (`Spacer(weight 1f)`) | **≈ 137 dp** (nicht verbunden, Screenshot); verbunden zusätzlich + 43 dp ≈ **180 dp** | – |
| `CurvesHeading` „Geschwindigkeit“ | 15 sp / 20 dp Zeilenhöhe | immer |
| `CurveToggle` „Z“ (fest) | 44 dp hoch, volle Breite | immer |

Gemessen im Screenshot: „Verbinden“ endet bei ≈ 153 dp, „Geschwindigkeit“ beginnt bei ≈ 290 dp. Die Lücke ist also ≈ 137 dp hoch und 184 dp breit.

**Zahleneingabe:** **gibt es nirgends in der App.** Kein `TextField`, kein `KeyboardOptions`, kein Slider (per Suche
im ganzen `app/src/main` geprüft). Auswahl geht heute nur über:
- `ChoiceToggle` (Abtastrate in „Rohwerte“: 5 Knöpfe in Reihen zu 3, je 44 dp, eine Auswahl),
- das Profil-Menü (`ProfileButton` mit `DropdownMenu`).

Die Tastaturregel aus `CLAUDE.md` (Story 60) betrifft heute also noch kein Feld der App.

---

## 4. Gespeicherte Einstellungen

Alles liegt in `SharedPreferences` (privat, je Thema eine Datei) und wird mit `commit()` synchron geschrieben. Geht das
Speichern schief, kommt eine Meldung („… Speichern fehlgeschlagen – gilt nur bis zum Schließen der App“). Alles **überlebt
einen Neustart**. Geladen wird beim Erzeugen des ViewModels.

| Was | Klasse | Datei / Schlüssel | Wert | Unbekannter Wert beim Laden |
|---|---|---|---|---|
| Profil (Ansicht) | `ViewStore` | `view` / `view` | `View.key` (`default`, `barbell`, `jump`, `raw`) | Log + `View.FIRST_START` (Default) |
| Abtastrate | `RateStore` | `sensor` / `rate` | `SampleRate.key` (`10`…`200`) | Log + `SampleRate.FIRST_START` (10 Hz) |
| sichtbare Kurven | `DisplayStore` | `display` / `show_<curve.key>` | Boolean je Kurve | Startwert `FIRST_START`, Reparatur je Ansicht |
| manuelles Trennen | `ConnectionStore` | `connection` / `manual_disconnect` | Boolean | – |
| Kalibrierung | `CalibrationStore` | `calibration` / `calibration_v1` | eine Textzeile (`AxisCalibration.encode`) | Meldung „ungültig“ |

- Muster für eine neue Einstellung: eine kleine `…Store`-Klasse mit `load…()`/`save()` und einem `WRONG_TYPE`-Schutz, im
  ViewModel `load…()` mit Logzeile beim Start.
- Bandbreite und Rate im **Sensor** werden nicht im Sensor gespeichert. Die App schreibt sie bei jedem Verbinden bzw. Profilwechsel
  neu (`SensorSettings.of(view, rate)`; Hanteltraining: gewählte Rate, 0x1F = 0x04).
- Tests: `DisplayStoreTest` 6 (nur die reine Funktion `resolve`), `SampleRateTest` 4, `ViewTest` 3, `SensorSettingsTest` 3,
  `AxisCalibrationCodecTest` 3. **Kein Test** für die Store-Klassen selbst (SharedPreferences).

---

## 5. `last_measurement.bin` (Story 62; `measurement/MeasurementFile.kt`, `LastMeasurementStore.kt`)

- **Ort:** `filesDir/last_measurement.bin`. Geschrieben wird über `last_measurement.tmp` + `fd.sync()` + Umbenennen, also ganz oder
  gar nicht. Das passiert im Hintergrund-Thread nach jedem Stopp mit Kurve (jeder Stopp-Grund).
- **Löschen:** beim Start einer neuen Messung und beim Profilwechsel mit verworfener Kurve.
- **Format** (big endian, `DataOutputStream`):
  1. Magic `"ACLM"` (`0x41434C4D`), **`VERSION = 1`** (Int).
  2. `ExportInfo`: App-Version, Startzeit (epochSecond, nano, Zone), Ansicht (`view.key`), Profilname, Rate gewählt (Hz),
     Rate-Text, Sensoradresse, 0x1F (Flag + Int), Kalibrierung (Flag + 3 Achsen + g + Zeit), Kurvenbeschriftungen, End-Text.
  3. Kurven: Anzahl + Schlüssel (Hanteltraining: genau `["v"]`), Anzahl der Werte.
  4. Je Wert: Empfangszeit (Long, ns), **die Kurvenwerte als double-Bits (Hanteltraining: v)**, die **9 Rohwerte** als float-Bits.
     Hanteltraining: 8 + 8 + 36 = **52 Bytes je Wert**.
  5. CRC32 über alles davor (Long).
- **Gespeichert:** Rohwerte **und** v (v so, wie es live berechnet wurde). **Nicht gespeichert:** a·u, g_Ruhe, Ruhen,
  Ereignisse, Lageurteil.
- **Laden:** Die `Recording` wird mit `Recording.add` in der Originalreihenfolge neu aufgebaut, bit-gleich. Nichts wird neu berechnet.
  Ausnahme Reaktivsprung: Dort laufen die Sprünge nach dem Laden neu (`recomputeJumps reason=restore`).
- **Formatänderung heute:** Alles, was nicht genau passt, ist `Unreadable`. Gründe: `unknown_version`, `bad_magic`, `crc_mismatch`,
  `truncated`, `labels_mismatch`, `curves_mismatch`, `length_mismatch`, `unknown_view`, `too_few_samples`, `no_rate`.
  Die Datei wird **gelöscht**, das Log zeigt Grund und Details, und der Bildschirm zeigt „Letzte Messung nicht lesbar – verworfen“.
  Es gibt **keine Umwandlung** alter Dateien.
  Beispiel aus der Geschichte: Story 51 hat die Hanteltraining-Kurven von `av, ah` auf `v` geändert, **ohne** `VERSION` zu
  erhöhen. Die alte Datei fiel über `labels_mismatch` heraus. Dafür gibt es den Test `barbellFileOfVersion55IsUnreadable`.
  Eine zusätzliche Kurve im Hanteltraining würde genauso abgewiesen (Kurvenanzahl/-schlüssel passen nicht), auch ohne neue `VERSION`.
- Liegt eine Datei eines anderen Profils vor, wird sie verworfen und gelöscht, mit der Meldung „Letzte Messung gehört zum Profil … –
  verworfen“.
- Tests: `MeasurementFileTest` 14 (u. a. bit-gleich für Default/Hanteltraining/Reaktivsprung, CSV aus gelesener = CSV aus
  Original, Größe, gekürzt, CRC, Magic, andere Version, Kurven passen nicht, Hanteltraining-Datei von Version 55),
  `LastMeasurementStoreTest` 7.

---

## 6. CSV-Ausgabe im Hanteltraining (`measurement/CsvExport.kt`)

UTF-8 **mit** BOM, `;`, Dezimalkomma, CRLF. Dateiname `accelerate_<yyyy-MM-dd_HH-mm-ss>_hanteltraining_<Rate gewählt>Hz.csv`.

**Kopf** (Schlüssel;Wert), in dieser Reihenfolge:
```
App;Accelerate 61 (Dev)
Start;2026-… +01:00 (Europe/Vienna)
Profil;Hanteltraining
Rate gewählt;100 Hz            (ggf. mit „– nicht bestätigt“ usw.)
Rate gemessen;99,328 Hz
Werte;8872
Dauer;89,310 s
Sensor;E3:17:5F:C3:71:CA
Bandbreite (Register 0x1F);0x04  (oder „nicht gelesen“)
Kalibrierung;nicht verwendet
Geschwindigkeit;v senkrecht = Summe (a·u − g_Ruhe) · 9,80665 m/s² · Δt mit Δt = 1/Rate gewählt, 0 in jeder Ruhe und vor der ersten Ruhe, 0 ab Drehrate ≥ 1990 °/s auf einer Achse bis zur nächsten Ruhe, u aus Roll/Pitch (Z-Y-X), Ruhe = |w| < 100 °/s und ||a| − 1 g| < 0,10 g für mindestens 0,25 s, g_Ruhe = Mittel von a·u über die letzte Ruhe
Ende;Stopp
```
Danach eine Leerzeile, dann die **Spalten**:
```
i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;v_m/s
```
- `t_s` = i / gemessene Rate (4 Stellen), `empfang_s` = Empfangszeit ab dem ersten Wert (4 Stellen).
- Rohwerte: Beschleunigung mit 5 Stellen, Winkel und Drehraten mit 3 Stellen.
- Kurvenspalten: alle mit 5 Stellen (`ACCEL_DECIMALS`, auch v). Nicht endliche Werte werden als „NaN“ geschrieben und gezählt.
- Die Kurvenspalten kommen aus `rec.curves.map { it.csvColumn }`. Eine neue Kurve käme also automatisch als letzte Spalte dazu.
  Die Nachkommastellen sind für alle Kurven gleich (5).
- Geprüft an der echten Datei `claude/daten/accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv` (App 56): Kopf und
  Spalten wie oben. Der Teilsatz zum Drehraten-Anschlag fehlt dort im Geschwindigkeitstext, er kam erst mit Version 57.
- Tests: `CsvExportTest` 14, darunter `barbellHeadColumnsAndLineCount`.

---

## 7. Tests, die diese Teile absichern

Stand Version 61: **29 Testklassen, 240 Tests**, alle grün (Lauf in Story 60). Davon betreffen Story 72:

| Teil | Testklassen (Anzahl Tests) |
|---|---|
| Rechnung v | `VelocityTrackerTest` (11), `AttitudeTest` (11) |
| Aufzeichnung | `RecordingTest` (17) |
| Diagramm | `YAxisTest` (6), `ChartCursorTest` (8), `TimeViewportTest` (7), `NiceTicksTest` (5), `DecimatorTest` (7) |
| Kurvenknöpfe / sichtbare Kurven | `CurveVisibilityTest` (4), `DisplayStoreTest` (6), `ViewTest` (3) |
| Einstellungen | `SampleRateTest` (4), `SensorSettingsTest` (3) |
| Letzte Messung | `MeasurementFileTest` (14), `LastMeasurementStoreTest` (7) |
| CSV | `CsvExportTest` (14) |

Zusammen 127 Tests in 16 Klassen. **Ohne Test:** das Zeichnen (`AccelChart`), die Leiste (`SensorScreen`), die
Store-Klassen mit SharedPreferences und der Ablauf im `SensorViewModel` (Start, Stopp, Laden).
Testdaten: `app/src/test/resources/jumps/` enthält 8 CSVs. Davon ist eine aus dem Hanteltraining
(`…_hanteltraining_200Hz.csv`), sie wird aber im Sprung-Test verwendet. **Für `VelocityTracker` gibt es keinen Test mit
aufgezeichneter CSV**, nur künstliche Werte.

---

## 8. Screenshots am S20

Vor den Bildern geprüft: Die App war im Vordergrund, und **Hanteltraining war schon gewählt**. Laut Log wurde um 17:06 am Gerät
von Hand von `default` auf `barbell` gewechselt, nicht von mir. Eine letzte Messung gibt es **nicht**: Sie wurde um 17:04 beim
Wechsel `jump → raw` verworfen (`discarded_curve=yes`). Beide Bilder zeigen daher das **leere** Hanteltraining. Der Sensor war nicht
erreichbar („Sensor nicht gefunden“), deshalb ist „Verbinden“ sichtbar. Ich habe nichts angetippt und das Profil nicht gewechselt.

- `claude/daten/story72/hanteltraining_1.png` (17:07)
- `claude/daten/story72/hanteltraining_2.png` (≈ 12 s später, gleicher Zustand)

Zu sehen: y-Achse −1,0 … 1,0 („v [m/s]“, Standardbereich ohne Daten), x 0 … 5 s (Live-Standard), rechts Status, Start und Teilen
(ausgegraut), „Verbinden“, freie Fläche, „Geschwindigkeit“ und der feste Knopf „Z“.

---

## Angesehen / bewusst weggelassen

**Angesehen:**
- `measurement/`: `VelocityTracker.kt`, `Recording.kt`, `MeasurementFile.kt`, `LastMeasurementStore.kt`, `CsvExport.kt`
  (`ExportInfo`), `View.kt` (Ausschnitt)
- `chart/`: `AccelChart.kt`, `YAxis.kt`, `ChartCursor.kt`, `TimeViewport.kt`
- `SensorScreen.kt` (ganz), `ui/Components.kt` (ganz), `ui/theme/Color.kt`
- `SensorViewModel.kt`, nur die Abschnitte: Felder/Stores (Z. 150–190), Start/Stopp/letzte Messung/Aufzeichnen/
  Geschwindigkeits-Ereignisse (Z. 540–905), Zoom/Ablese-Linie (Z. 920–994), Ansicht und Rate laden/speichern (Z. 995–1194),
  Texte (Z. 1438–1444)
- `DisplayStore.kt`, `ViewStore.kt`, `RateStore.kt`, `ConnectionStore.kt`, `CalibrationStore.kt`
- `sensor/SensorSettings.kt`, `sensor/SampleRate.kt`, `sensor/Attitude.kt` (`up`, `of`), `res/values/strings.xml` (Ausschnitte)
- Tests: Anzahl je Klasse, Testnamen von `VelocityTrackerTest`, `MeasurementFileTest`, `CsvExportTest`
- Kopf einer echten Hanteltraining-CSV aus `claude/daten/`; Log am S20 (`VIEW`, `LAST`, `status`), `wm size`/`wm density`

**Bewusst weggelassen:**
- BLE-Verbindung (`Wt901BleClient`, `ConnectRetry`, `ConnectionStatus`), Parser (`Wt901Parser`), Statistik
  (`SampleStatistics`): kein Bezug zur Rechnung im Hanteltraining
- Kalibrierung (`CalibrationProcedure`, `CalibrationCalculator`, `AxisCalibration`): im Hanteltraining „nicht verwendet“
- Raten-Setup im Sensor (`RateSetup`, `SensorCommand`): nur insoweit, wie `SensorSettings` die Rate und 0x1F je Profil festlegt
- Reaktivsprung (`JumpDetector`, `JumpTable`): nur als Vergleich, wo nach dem Stopp neu gerechnet wird
- Teilen-Ablauf im ViewModel (Datei schreiben, Intent) und `MainActivity`: Die CSV-Spalten kommen ganz aus `CsvExport`
- `Decimator`, `NiceTicks`, `DrawTiming` im Einzelnen: nur ihre Rolle beim Zeichnen
- Der Inhalt der Testmethoden (nur Namen und Anzahl), die Testdaten-CSVs (nur Namen)
- Tab A: nicht angeschlossen, nicht verwendet
