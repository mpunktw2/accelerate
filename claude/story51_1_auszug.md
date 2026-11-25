# Story 51 – Geschwindigkeit der Hantelstange (Hanteltraining) – Auszug

Stand 25.11.2026. Grundlage ist der Code nach Story 62 (Version 55, nicht committet). Es gibt **keine
Codeänderung**. Zeilennummern beziehen sich auf diesen Stand.

## 1. Datenweg im Hanteltraining: vom BLE-Paket bis zur Kurve

### Aufrufkette und Thread

| # | Wo | Was | Thread |
|---|----|-----|--------|
| 1 | `Wt901BleClient.onCharacteristicChanged` (`sensor/Wt901BleClient.kt:334` ab API 33, `:346` für API 30–32) | Empfangszeit `t = SystemClock.elapsedRealtimeNanos()`, Kopie der Bytes, `handler.post { onNotificationOnMain(…) }` | Binder-Thread von Android → Main |
| 2 | `Wt901BleClient.onNotificationOnMain` (`:449`) | Prüft GATT und Characteristic. Eine erwartete Registerantwort (0x55 0x71) wird herausgenommen, der Rest geht weiter. Nur im Zustand `CONNECTED` → `listener.onNotification(bytes, t)`. In `CONNECTING`/`CONFIGURING` wird nur gezählt (`notificationsBeforeSetupComplete`). | Main |
| 3 | `SensorViewModel.onNotification` (`SensorViewModel.kt:338`) | `Wt901Parser.parse(bytes, t)`. Je Reading: `stats.onSample`, `lastRawReading`, **`if (ui.measuring) recordSample(reading)`**, Kalibrierschritt. Verworfene Blöcke: `stats.onRejected`, Log `REJECT …` (höchstens 20 je Verbindung) | Main |
| 4 | `Wt901Parser.parse` (`sensor/Wt901Parser.kt:64`) | Zerlegt die Notification in 20-Byte-Blöcke. Nur `0x55 0x61` wird zu `SensorReading`, andere Blöcke werden mit `RejectReason` (`incomplete`, `bad_header`, `other_frame`) verworfen. **Alle Blöcke einer Notification bekommen dieselbe Zeit `t`.** | Main |
| 5 | `SensorViewModel.recordSample` (`:726`) | `View.BARBELL` → `Attitude.of(reading)` → `rec.add(reading, doubleArrayOf(vertical, horizontal))` | Main |
| 6 | `Attitude.of` (`sensor/Attitude.kt`) | `u = up(roll, pitch)`, `a = Vec3.of(sample)`, gibt `vertical(a,u)` und `horizontal(a,u)` zurück | Main |
| 7 | `Recording.add(reading, values)` (`measurement/Recording.kt:227`) | schreibt den Wert je Kurve in `data[k][size]`, führt `min[k]`/`max[k]` laufend mit, speichert `arrival[size]` und die 9 Rohwerte als Float | Main |
| 8 | `tick` alle 100 ms (`:173`, `DISPLAY_INTERVAL_MS = 100`) → `updateLiveChart` (`:742`) | `yAxis.grow`, `viewport = TimeViewport.live(…)`, `chartVersion + 1` | Main |
| 9 | `AccelChart` (`chart/AccelChart.kt`) | Compose zeichnet neu, weil sich `ui` ändert. Je sichtbarer Kurve `Decimator.points(…)` → `Path` | Main (Compose) |

Das ganze ViewModel läuft auf dem Main-Thread (Kommentar `:115`). Andere Threads gibt es nur für das Schreiben der
CSV (`shareExecutor`) und der letzten Messung (`lastExecutor`, Story 62). Beide lesen die **gestoppte** Messung.

### Parser (`Wt901Parser`)

- Block: `55 61` + ax, ay, az, wx, wy, wz, roll, pitch, yaw, je signed 16 bit Little Endian.
- Skalierung: Beschleunigung `/32768 × 16 g`, Drehrate `× 2000 °/s`, Winkel `× 180 °`. Auflösung der
  Beschleunigung damit 16/32768 g ≈ 0,49 mg.
- Der Block hat **keinen Zähler und keinen Zeitstempel des Sensors**. Die einzige Zeit ist die Empfangszeit am
  Handy.

### `SensorReading` / `Sample` (`sensor/Wt901Parser.kt:6`, `:32`)

- `Sample(timestampNanos, ax, ay, az)` in g, Rohachsen des Sensors. Dazu die Eigenschaft `aRes`.
- `SensorReading(sample, wx, wy, wz, roll, pitch, yaw)`. Die Winkel berechnet der Sensor selbst.

### Lageformel (`Attitude`, Story 49)

- `u = (−sin θ, sin φ·cos θ, cos φ·cos θ)` aus Roll φ und Pitch θ (Reihenfolge Z-Y-X, Yaw fällt heraus).
- `a_v = a·u − G` mit **`G = 1.0` g** (`const val G`, fest). Positiv bedeutet Beschleunigung nach oben.
- `a_h = |a − (a·u)·u|`, immer ≥ 0.
- Die Kalibrierung (Default) wird hier **nicht** verwendet: `recordSample` nimmt `reading` roh.
- `Attitude.of` wird an genau zwei Stellen aufgerufen: `recordSample` (Kurve) und `SensorScreen.CalculatedLines`
  (Ansicht „Rohwerte“, Zeile „a vertikal“/„a horizontal“). Die CSV schreibt in den Kopf nur den Text der Formel
  (`CsvExport.kt:137`).

### Kurven AV/AH

- `Curve.AV("av", R.string.curve_z, View.BARBELL)`, `Curve.AH("ah", R.string.curve_xy, View.BARBELL)`
  (`measurement/Recording.kt`, enum `Curve`).
- `View.curves` = alle `Curve.entries` mit `view == this`, in der Reihenfolge des Enums. Für das Hanteltraining also
  `[AV, AH]`.
- `Recording(ui.view.curves)` wird in `startMeasurement` (`:542`) angelegt. Die Kurvenliste steht damit für die
  ganze Messung fest.

## 2. Wo die Kurven je Profil festgelegt sind, und wo „g“ fest steht

| Stelle | Datei | Inhalt | profilabhängig? |
|--------|-------|--------|-----------------|
| Profile | `measurement/View.kt` | `DEFAULT`, `BARBELL`, `RAW`; `key` für Log und Preferences, `label` → strings.xml („Default“, „Hanteltraining“, „Rohwerte“) | – |
| Kurven | `enum Curve` in `measurement/Recording.kt` | `key`, `buttonLabel`, `view`. Es gibt **kein Feld für Einheit, Größe oder Achsentitel**. | je Kurve |
| Beschriftung der Umschalter | `strings.xml` `curve_z` „Z“, `curve_xy` „XY“ (AV teilt sich „Z“ mit AZ) | Story 58, R11: ein Buchstabe = Achse | je Kurve |
| Überschrift der Umschalter | `SensorScreen.kt:353` `CurvesHeading(R.string.curves_heading_acceleration)` = **„Beschleunigung“** | für alle Profile gleich | nein |
| Anordnung der Umschalter | `SensorScreen.kt:355` | Default in zwei Reihen, Hanteltraining eine Reihe | ja (`if DEFAULT`) |
| Farben | `ui/theme/Color.kt:29` `Curve.color()` | AV blau `0xFF1D4ED8` (= AZ), AH orange `0xFFC2410C` (= AX). Kommentar: Farben laut Designrichtlinie Story 58, „used nowhere else“ | je Kurve |
| y-Achsentitel | `SensorScreen.kt:162` `yTitle = stringResource(R.string.axis_acceleration)` = **„a [g]“** | für Default und Hanteltraining gleich | nein |
| x-Achsentitel | `R.string.axis_time` „t [s]“ | – | nein |
| Diagramm-Doku | `AccelChart.kt:176` Kommentar „y = a [g]“ | – | – |
| y-Achse | `YAxis`: `MIN_RANGE_G = 2.0`, `DEFAULT = YRange(-1.0, 1.0)`, Klasse `YRange` dokumentiert als „in g“ | für alle gleich | nein |
| Achsbeschriftung | `AccelChart.kt:241` `NiceTicks` mit `"%.${dec}f"`, **ohne Einheit** an den Zahlen | – | – |
| Log | `logDefaultY` (`:789`) „DISPLAY y axis default -1..+1 g“ | – | nein |
| Meldungen | Stoppmeldung `"%d Werte · %.1f s · %.1f Hz"` (`:595`) und „Letzte Messung …“ (Story 62) **ohne Einheit der Kurve**. `LAST_CURVE_TEXT` „Mindestens eine Kurve muss sichtbar sein“ ohne Einheit. „g“ steht nur in den Kalibriermeldungen (Default) | – | – |
| Ansicht „Rohwerte“ | `SensorScreen.kt:266–277` | „a vertikal“ `%+.2f g`, „a horizontal“ `%.2f g`, „aRes“ in g. Live aus `Attitude.of(lastReading)` | nur Ansicht RAW |
| CSV-Spalten | `CsvExport.kt:146` `info.curveLabels.map { "${it}_g" }` → Hanteltraining **`Z_g;XY_g`** (Test `CsvExportTest.kt:88`) | „_g“ fest für alle Kurven | nein |
| CSV-Dezimalstellen | `CsvExport.kt:168` `ACCEL_DECIMALS = 5` für alle Kurvenwerte | – | nein |
| CSV-Kopf | `CsvExport.kt:135–141` `else`-Zweig (= Hanteltraining): „Kalibrierung; nicht verwendet“, „Lageformel; … G = 1,0 g“ | ja (`when (info.view)`) | |
| CSV-Dateiname | `CsvExport.fileKey` → „hanteltraining“ | ja | |
| `ExportInfo.curveLabels` | `newExportInfo` (`:1023`) = `getString(curve.buttonLabel)` | je Kurve | |
| DisplayStore | `DisplayStore.kt:367` Schlüssel `show_<curve.key>`, also `show_av`, `show_ah`. `FIRST_START = {ARES, AV, AH}` | je Kurve | |
| Sichtbarkeit | `CurveVisibility.toggle/repair`: mindestens eine Kurve je Profil sichtbar | über `View.curves` | |
| MeasurementFile | `curve.key` je Kurve gespeichert und beim Laden mit `view.curves` verglichen (siehe 7.) | | |

Zusammengefasst: Größe und Einheit einer Kurve gibt es im Code nicht als Eigenschaft. Dass es um eine
Beschleunigung in g geht, steht fest im y-Titel, in der Überschrift der Umschalter, in den CSV-Spaltennamen
(`_g`), in `YAxis` (Mindestspanne 2 g, Standardbereich ±1 g) und in Kommentaren und Logs.

## 3. y-Achse (`chart/YAxis.kt`)

- `forData(min, max)`: Ist die Spanne kleiner als `MIN_RANGE_G = 2.0`, wird der Bereich symmetrisch auf genau 2 g
  erweitert. Sonst gibt es 10 % Rand (`MARGIN_FRACTION`).
- `required(rec, visible)`: min und max über die **sichtbaren** Kurven aus `rec.min(c)`/`rec.max(c)`, also aus dem
  laufenden Minimum/Maximum der `Recording`. Die Werte werden **nicht** durchlaufen.
- Ohne Daten oder ohne sichtbare Kurve: `DEFAULT = −1 … +1`, `isDefault = true` (Log `DISPLAY y axis default`).
- **Live** (`updateLiveChart`, alle 100 ms): `yAxis.grow` → Der Bereich wird nur größer (`union`), nie kleiner.
- **Neu berechnet** (`recompute`, kann auch kleiner werden): bei Stopp (`stopMeasurement:597`), beim Umschalten einer
  Kurve (`toggleCurve:765`) und beim Laden der letzten Messung (`restoreLastMeasurement:708`).
- **Zurückgesetzt** (`reset`): beim Start (`:544`) und beim Profilwechsel (`:830`).
- `shownCurves(visible)` filtert auf die Kurven des aktuellen Profils.
- Die y-Achse ist nur in der Mindestspanne (2 g) und im Standardbereich (±1 g) auf g zugeschnitten. Die Rechnung
  selbst kennt keine Einheit.

## 4. Zeitbasis

- **Index-Zeit:** `t_i = i / rate`, mit `rate = (n − 1) / (letzte − erste Empfangszeit)` über die ganze Messung
  (`Recording.rateHz`). `durationS = (n − 1) / rate`. Diese Zeit verwenden das Diagramm (`Decimator`: Index aus der
  Zeit), `TimeViewport`, die CSV-Spalte `t_s` und die Meldungen.
- **Empfangszeit:** `arrival[i]` (Basis `elapsedRealtimeNanos`). Sie wird nur in der CSV-Spalte `empfang_s`, in
  `rateHz` (erste und letzte) und in `maxIndexVsArrivalMs` (Log `MEAS stop … max_index_vs_arrival_ms`) verwendet.
- **Gebündelte Pakete:** Eine Notification enthält mehrere Blöcke, die alle dieselbe Empfangszeit bekommen. Laut
  Log vom 25.11.2026 (Story-62-Abnahme): 100 Hz `notif_len=80` (4 Werte je Notification), 200 Hz `notif_len=160`
  (8 Werte), `int_min_ms=0.0`. Die Empfangszeit ist daher stufig. Die Index-Zeit glättet das. Gemessene
  Abweichung Index- zu Empfangszeit: 55–74 ms (`max_index_vs_arrival_ms`, Story-62-Abnahme).
- **Lücken:** Ein fehlender Wert lässt sich aus den Daten **nicht** erkennen, weil der Block keinen Zähler hat. Fehlt
  ein Wert, rutschen alle späteren Werte in der Index-Zeit um 1/rate nach vorne. Die Rate fällt etwas niedriger aus,
  weil n kleiner wird und die Zeitspanne gleich bleibt.
- **Garantiert lückenlos?** Nein, nicht im Code abgesichert. Es gilt:
  - BLE-Notifications werden auf der Verbindungsebene bestätigt. Solange die Verbindung steht, gehen sie nicht
    verloren (Annahme aus Story 40: „no losses“, Kommentar in `Recording`).
  - Verworfene Blöcke (`incomplete`, `bad_header`, `other_frame`) während einer Messung fehlen in der `Recording`.
    Gezählt werden sie in `SampleStatistics` (je Verbindung, nicht je Messung), geloggt höchstens 20 Mal. Ein
    Bezug zur Messung oder eine Meldung auf dem Bildschirm fehlt.
  - Erkennung von Lücken nur über die Empfangszeit in `SampleStatistics.isGap`: Intervall > 3 × Mittel des
    10-s-Fensters **und** ≥ 250 ms. Das gilt je Verbindung, landet in den `STATS`-Zeilen und in der Ansicht
    „Rohwerte“, aber nicht in der Messung.
  - Am 25.11.2026: `gaps=0 rejected=0` in allen Verbindungen der Abnahme.
- Ende einer Verbindung: In `DISCONNECTING` werden Notifications nicht mehr ausgewertet. Vor jedem Ende wird die
  Messung gestoppt.

## 5. Live-Anzeige während der Messung

- **Neu gezeichnet** wird alle **100 ms** (`tick`, nur in `Phase.CONNECTED`). `updateLiveChart` erhöht
  `chartVersion`, Compose zeichnet `AccelChart` neu. Neue Werte allein lösen kein Neuzeichnen aus (`recording` ist
  kein Compose-State). Es zählt nur der Tick.
- `TimeViewport.live`: 0 … max(5 s, letzte Zeit + 1 s), das Ende wird nur größer. Die ganze bisherige Messung ist
  im Bild. Zoomen und Verschieben sind gesperrt (`gesturesEnabled = !ui.measuring …`, `stoppedDuration`).
- Jedes Bild: `Decimator.points` über den sichtbaren Zeitbereich je Kurve, bei mehr Werten als Pixelspalten Min und
  Max je Spalte. Die Werte werden **bei jedem Bild neu** über `rec.value(curve, i)` gelesen, nichts ist
  zwischengespeichert. Die Zeichendauer wird in `DrawTiming` erfasst (Log `DRAW …` beim Stopp).
- **Was ein Wert bedeuten würde, der sich nachträglich ändert** (z. B. Korrektur zurück bis zur letzten Ruhe), beim
  heutigen Stand:
  - `Recording` hat **keine Methode, um einen Wert zu ändern**. Es gibt nur `add`. `data` ist privat.
  - `min`/`max` werden nur in `add` fortgeschrieben und nie neu berechnet. Wäre ein Wert geändert, blieben
    min/max auf dem alten Stand: Ein altes Extrem bliebe stehen, und ein neues Extrem durch die Korrektur würde
    nicht erfasst.
  - `YAxis.grow` (live) und `recompute` (bei Stopp oder Umschalten) stützen sich allein auf diese min/max. Die
    y-Achse würde dann auch nach dem Stopp nicht zu den korrigierten Werten passen.
  - `Decimator` und Zeichnen: Ein geänderter Wert erscheint beim nächsten Tick (≤ 100 ms) automatisch, weil jedes
    Bild neu liest. Live liegt die ganze Messung im Bild, also wäre auch ein Wert weiter hinten sofort sichtbar.
  - CSV und `MeasurementFile` lesen `value(curve, i)` beim Stopp bzw. Teilen. Sie bekämen den Stand zu diesem
    Zeitpunkt.
  - `MeasurementFile.read` baut die Messung über `add` neu auf und berechnet min/max aus den gespeicherten Werten.
    Wären min/max im Speicher veraltet, wäre die geladene Messung in min/max **nicht** mehr gleich dem Stand im
    Speicher (Story 62, Regel 7, verlangt bit-gleich).

## 6. Wo heute schon „Ruhe“ oder „still“ erkannt wird

| Wo | Was | Schwellen |
|----|-----|-----------|
| `CalibrationCalculator.evaluateStill` (`sensor/CalibrationCalculator.kt:75`) | Stillhalte-Phase der Kalibrierung (3 s): Mittelwert g aller Samples, `maxDev = max |a_i − g|` | `MOVEMENT_THRESHOLD_G = 0.1` g (über 0,1 g → „Zu viel Bewegung“); mindestens `STILL_MIN_DATA_S = 1.5` s Daten und `MIN_SAMPLES = 2`; `|g|` zwischen `GRAVITY_MIN_G = 0.8` und `GRAVITY_MAX_G = 1.2` |
| `CalibrationCalculator.isMovement` (`:105`) | Beginn einer Bewegung nach dem Stillhalten | `|a − g| > 0.1` g |
| `CalibrationProcedure` | Ablauf: Vorbereitung 2 s (verworfen) → still 3 s → Bewegung (Zeitlimit 5 s), Fenster 0,3 s ab Beginn | `PREPARE_S`, `STILL_DURATION_S`, `MOVEMENT_TIMEOUT_S`, `ACCEL_WINDOW_S` |
| `SampleStatistics.isGap` | **keine** Ruhe, nur Lücken in der Empfangszeit | 3 × Mittel und ≥ 250 ms |

Feststellungen (ohne Bewertung):
- Die Kalibrierung prüft Ruhe **im Nachhinein über ein festes Zeitfenster** (alle Samples der 3 s). Der Maßstab ist
  der Mittelwert dieses Fensters, nicht `Attitude`, nicht `a_v` und nicht die Drehrate.
- `isMovement` ist eine reine Funktion (`Vec3`, `Sample`) mit einer Bezugsgröße g aus der Stillphase. Sie arbeitet
  mit den Rohachsen in g.
- Die Drehraten wx/wy/wz werden nirgends zur Erkennung verwendet. Sie stehen nur in `Recording.raw`, in der CSV
  und in der Ansicht „Rohwerte“.
- Im Hanteltraining läuft heute keine Ruheerkennung. Kalibrieren ist dort nicht angeboten (Button nur bei
  `View.DEFAULT`, `SensorScreen.kt:340`).
- Alle Schwellen sind `const val` in `CalibrationCalculator` und gelten nur für die Kalibrierung.

## 7. `MeasurementFile` (Story 62) und `CsvExport`: was sich ändern müsste

Hier ist nur festgehalten, was betroffen wäre, wenn eine Kurve des Hanteltrainings andere Werte oder eine andere
Einheit hat.

### `MeasurementFile` (`measurement/MeasurementFile.kt`)

- Die Kurvenwerte werden als Double-Rohbits gespeichert. Das Format **kennt keine Einheit**. Andere Zahlen
  würden ohne Formatänderung gespeichert.
- Je Kurve wird `curve.key` gespeichert. Beim Laden muss die Liste genau `view.curves.map { key }` sein, sonst
  `curves_mismatch` → „Letzte Messung nicht lesbar – verworfen“. Ebenso muss die Zahl der `curveLabels` gleich
  `view.curves.size` sein (`labels_mismatch`).
- Daraus folgt:
  - **Neue Kurve oder geänderte Kurvenliste** im Hanteltraining: Eine alte Datei wird beim ersten Start erkannt
    und verworfen, mit Meldung. Am Code ist dafür nichts zu ändern.
  - **Gleiche Kurve (`av`) mit neuer Bedeutung** (z. B. Geschwindigkeit statt Beschleunigung): Eine alte Datei
    würde **ohne Fehler** geladen, und ihre g-Werte würden als neue Größe angezeigt. Verhindern ließe sich das nur
    über eine neue `VERSION` (alte Dateien → `unknown_version`, verworfen) oder einen neuen `curve.key`.
  - Wird der Wert erst beim Stopp oder Laden berechnet statt bei `add` gespeichert, gilt die Annahme „Aufbau über
    `add` ergibt bit-gleiche min/max“ nur, wenn die gespeicherten Werte genau die angezeigten sind.
- Der Kopf speichert nur die `ExportInfo`-Felder. Eine Größe „Lageformel“ oder „G“ gibt es dort nicht. Die CSV
  schreibt sie aus der Konstanten `Attitude.G` beim Teilen.

### `CsvExport` (`measurement/CsvExport.kt`)

- Spaltennamen `"${label}_g"` für alle Kurven (`:146`). Für eine Kurve in anderer Einheit stünde z. B. `Z_g` falsch
  in der Datei.
- `ACCEL_DECIMALS = 5` für alle Kurvenwerte (`:168`).
- Kopfzeile „Lageformel“ (`:137–140`) beschreibt `a_v`, `a_h` und `G` als Text. Sie gilt für jedes Profil außer
  Default.
- Die Rohwerte (`ax_g … yaw_deg`) hängen nicht von den Kurven ab.
- Die Spaltenzahl folgt `rec.curves`. Eine zusätzliche Kurve ergibt automatisch eine zusätzliche Spalte (Prüfung
  `curveLabels.size == rec.curves.size`).
- Das CSV-Format wird von der Story-62-Abnahme (Byte-Vergleich vor/nach Neustart) nicht berührt. Es zählt nur,
  dass beide Seiten dieselbe Funktion verwenden.

## 8. Berührte Tests

Diese Tests prüfen Dinge, die eine Änderung im Hanteltraining treffen kann:

| Test | Was dort vom Hanteltraining abhängt |
|------|-------------------------------------|
| `sensor/AttitudeTest.kt` (11) | Lageformel, `G = 1.0`, `vertical`/`horizontal` |
| `measurement/RecordingTest.kt` (17) | `Recording(View.BARBELL.curves)`, `add` mit 2 Werten, min/max, Rate, `maxIndexVsArrivalMs` |
| `measurement/ViewTest.kt` (3) | `View.curves`, Reihenfolge, Schlüssel |
| `measurement/CurveVisibilityTest.kt` (4) | AV/AH: letzte sichtbare Kurve, `repair` |
| `DisplayStoreTest.kt` (4) | `FIRST_START` mit AV/AH, `show_<key>` |
| `chart/YAxisTest.kt` (6) | Mindestspanne 2 g, ±1 g Standard, `grow`/`recompute` |
| `chart/DecimatorTest.kt` (7) | Zeit = Index/Rate (hängt nicht vom Profil ab) |
| `chart/TimeViewportTest.kt` (7) | Live-Bereich, Zoom (hängt nicht vom Profil ab) |
| `measurement/CsvExportTest.kt` (13) | Hanteltraining-Kopf mit „Lageformel“, Spaltenzeile `…;yaw_deg;Z_g;XY_g` (`:88`), Dateiname „hanteltraining“ |
| `measurement/MeasurementFileTest.kt` (12) | Hin- und Rückweg Hanteltraining, `curves_mismatch` |
| `measurement/LastMeasurementStoreTest.kt` (7) | verwendet eine Hanteltraining-Messung |
| `measurement/TestReadings.kt` | Hilfsfunktion für `SensorReading` |

Die Kalibriertests (`CalibrationCalculatorTest`, `CalibrationProcedureTest`) berühren das Hanteltraining nicht.
Betroffen wären sie nur, wenn deren Ruheerkennung wiederverwendet wird.

## 9. Angesehen / bewusst weggelassen

**Angesehen:**
- `sensor/Wt901Parser.kt`, `Attitude.kt`, `CalibrationProcedure.kt` (ganz), `CalibrationCalculator.kt`
  (`evaluateStill`, `isMovement`, Konstanten), `SampleStatistics.kt` (Lücken, Konstanten)
- `sensor/Wt901BleClient.kt`: Notification-Pfad (`onCharacteristicChanged`, `onNotificationOnMain`)
- `measurement/View.kt`, `Recording.kt` (mit `Curve`), `CurveVisibility.kt`, `CsvExport.kt`, `MeasurementFile.kt`
- `chart/YAxis.kt`, `Decimator.kt`, `AccelChart.kt`, `TimeViewport.kt`
- `SensorViewModel.kt`: `UiState`, `tick`, `onNotification`, `startMeasurement`, `stopMeasurement`,
  `recordSample`, `updateLiveChart`, `toggleCurve`, Zoom/Pan, `selectView`, `newExportInfo`
- `SensorScreen.kt`: Diagrammaufruf, Ansicht „Rohwerte“, Umschalter
- `DisplayStore.kt`, `ui/theme/Color.kt`, `res/values/strings.xml` (Kurven, Achsen, Rohwerte)
- Liste der Testklassen und Testnamen, Suche nach `BARBELL`/`AV`/`AH`/`_g` in den Tests
- Log der Story-62-Abnahme vom 25.11.2026 (Bündelung, `max_index_vs_arrival_ms`, `gaps`, `rejected`)

**Bewusst weggelassen:**
- Verbindungsaufbau, Wiederholungen, Ratensetup (`RateSetup`, `SensorCommand`, `ConnectRetry`) außer dem Herausnehmen
  von Registerantworten
- `MainActivity` (Berechtigungen, Teilen-Intent), `Components.kt`, `ConnectionStatus`, `UiMessage`
- Kalibrierberechnung der Achsen (`evaluateMovement`, `AxisCalibration`), sie betrifft nur Default
- `LastMeasurementStore` (Dateiablage) über das in 7. Gesagte hinaus
- Auswertung des Kraftraum-Tests vom 23.11.2026 (kommt laut Auftrag ins Briefing). Die Daten in `claude/daten/`
  habe ich nicht angesehen.
- Fachliche Bewertung, wie die Geschwindigkeit berechnet oder korrigiert werden soll
