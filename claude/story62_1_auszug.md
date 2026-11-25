# Story 62 – Letzte Messung bleibt nach einem Neustart erhalten – Auszug

Stand 24.11.2026, Code nach Story 61 (Version 54, nicht committet). Keine Codeänderung außer Punkt 1.

## 0. Punkt 1 erledigt

- Ordner `claude/daten/` angelegt (leer).
- `.gitignore` ergänzt: `# Story 62: CSV files fetched from the test device by the owner (not versioned)` +
  `/claude/daten/`. `git check-ignore -v claude/daten/x.csv` → `.gitignore:25:/claude/daten/`.
- Nicht committet.

## 1. Wo die Messung heute lebt

### `Recording` (`measurement/Recording.kt`)

Reines Kotlin-Objekt **im Arbeitsspeicher**, gehalten vom ViewModel (`SensorViewModel.recording`, `var … private set`).

| Feld | Inhalt |
|------|--------|
| `curves: List<Curve>` | Kurven des Profils: Default `AX, AY, AZ, ARES`; Hanteltraining `AV, AH` |
| `data: Array<DoubleArray>` | ein Array je Kurve, angezeigte Werte in g (Default: **schon kalibriert**; Hanteltraining: aus Roll/Pitch berechnet) |
| `arrival: LongArray` | Empfangszeit je Wert, `sample.timestampNanos` (Basis `elapsedRealtimeNanos`, also nur relativ, keine Uhrzeit) |
| `raw: FloatArray` | 9 Rohwerte je Wert (ax, ay, az g; wx, wy, wz °/s; roll, pitch, yaw °), unkalibriert, float (Story 50) |
| `min`, `max: DoubleArray` | laufendes Minimum und Maximum je Kurve (für die y-Achse) |
| `size` | Anzahl Werte |

- Kapazität: Start mit `INITIAL_CAPACITY = 1024`, `grow()` verdoppelt alle Arrays. Beispiel: 13152 Werte → 16384.
- Speicherbedarf je Wert: (Kurven × 8) + 8 + 9 × 4 Byte, also 76 Byte im Default und 60 Byte im Hanteltraining.
  200 Hz × 60 s mit Default ergibt etwa 0,9 MB, bezogen auf die Kapazität etwa 1,2 MB.
- Abgeleitet, nicht gespeichert: `rateHz()` = (n − 1) / (letzte − erste Empfangszeit); `durationS()` =
  (n − 1) / Rate; Zeit des Werts i = i / Rate.

### Was außer den Werten zur Messung gehört: `ExportInfo` (`measurement/CsvExport.kt`)

Getrennt von `Recording` gehalten (`SensorViewModel.exportInfo`, privat), angelegt in `newExportInfo()` beim Start:
`appVersion`, `start` (`ZonedDateTime`, Uhrzeit mit Zone), `view`, `profileName` (deutscher Anzeigename), `rateHz`
(gewählte Rate), `rateText` („Rate gewählt“ inkl. Zustand, z. B. „50 Hz – nicht bestätigt“), `sensorAddress` (die
feste Konstante `Wt901BleClient.SENSOR_ADDRESS`, nicht die tatsächlich verbundene Adresse), `bandwidthRegister`
(Register 0x1F beim Verbinden gelesen, sonst null), `calibration` (nur Default: die beim Start aktive
`AxisCalibration`), `curveLabels` („X“, „Y“, „Z“, „XYZ“ bzw. „Z“, „XY“), `endText` („läuft“, beim Stopp „Stopp“,
„Verbindung verloren“, „Bluetooth ausgeschaltet“, „App im Hintergrund“ oder „getrennt“).

Stoppzeit als Uhrzeit wird **nirgends** festgehalten, nur Start plus Dauer. Die Stoppursache steht in `endText` und
im Log `MEAS stop reason=…`.

### Wer die Messung anlegt, ersetzt, verwirft (`SensorViewModel.kt`)

| Ereignis | Methode | Wirkung auf `recording` / `exportInfo` | Log |
|----------|---------|----------------------------------------|-----|
| Start | `startMeasurement()` | **ersetzt**: `Recording(ui.view.curves)` neu, `exportInfo = newExportInfo()`. Die vorige Messung ist ohne Rückfrage weg. | `MEAS start conn=… view=… calibrated=…` |
| Wert empfangen | `onNotification` → `recordSample` | `rec.add(...)`, nur wenn `ui.measuring` | – |
| Stopp (Taste, Trennen, Verbindung verloren, BT aus, Hintergrund) | `stopMeasurement(reason)` | bleibt; `exportInfo.endText` gesetzt. **Bei n = 0: `recording = null`** | `MEAS stop reason=…` |
| Profilwechsel | `selectView(view)` | **verworfen**: `recording = null`, `exportInfo = null` | `VIEW change … discarded_curve=yes/no` |
| Trennen durch Nutzer | `disconnectByUser` → `stopConnection` → `endConnection` → `stopMeasurement("disconnect")` | bleibt (nur Stopp) | `MEAS stop reason=disconnect` |
| App in den Hintergrund | `MainActivity.onStop` → `onAppBackground` → `stopConnection("background")` | laufende Messung wird **gestoppt**, die Kurve bleibt im Speicher | `app went to background, ending connection` |
| ViewModel endet | `onCleared()` | mit dem ViewModel weg (kein Speichern) | – |
| Prozess endet (Absturz, Android beendet App im Hintergrund, „Alle schließen“) | – | **weg** | Absturz: `FATAL EXCEPTION`. Sonst nichts von der App |

Kalibrieren verändert die Messung nicht. Starten ist während einer Kalibrierung gesperrt.

## 2. Was nach dem Stopp angezeigt wird und was einen Neustart übersteht

Angezeigt wird aus `SensorViewModel.ui` (`UiState`, Compose-`mutableStateOf`) plus `viewModel.recording`
(`MainActivity.setContent` → `SensorScreen(ui, recording, …)` → `AccelChart`).

| Anzeige | Quelle | Übersteht Prozess-Tod / Neustart? |
|---------|--------|-----------------------------------|
| Kurve | `recording` | **nein** |
| Meldungszeile „n Werte · s · Hz“ | `ui.message` (gesetzt in `stopMeasurement`) | nein |
| Zeitbereich (Zoom/Pan) | `ui.viewport` (`TimeViewport.full(duration)` nach Stopp) | nein |
| y-Bereich | `ui.yRange` aus `YAxis.recompute(recording, sichtbare Kurven)` | nein (wird aus der Messung neu berechnet) |
| Teilen-Taste aktiv | `ui.shareAvailable` | nein |
| Gewähltes Profil | `ui.view` | **ja**: SharedPreferences `view` |
| Sichtbare Kurven | `ui.visible` | **ja**: SharedPreferences `display` |
| Gewählte Rate | `ui.rate` | **ja**: SharedPreferences `sensor` |
| Kalibrierung (Status) | `calibration` / `ui.calibrationStatus` | **ja**: SharedPreferences `calibration` |
| „Trennen“ gemerkt | `manualDisconnect` | **ja**: SharedPreferences `connection` |
| Statistik, letzter Rohwert, Verbindungsstatus | `ui.stats`, `ui.lastReading`, `ui.status` | nein |

- **SavedState:** Die App nutzt nichts davon: kein `rememberSaveable`, kein `SavedStateHandle`, kein
  `onSaveInstanceState`. `savedInstanceState` wird in `MainActivity.onCreate` nur gelesen, damit die
  Berechtigungsabfrage nicht wiederholt wird.
- **ViewModel:** übersteht nur Konfigurationswechsel. Die Ausrichtung ist im Manifest fest auf `landscape`, übrig
  bleiben andere Wechsel wie Dunkelmodus, Schriftgröße oder Sprache. Einen Prozess-Tod übersteht es nicht.
- **Zurück-Taste:** Auf Android 11 (Tab A) beendet sie die einzige Activity, das ViewModel wird gelöscht und die
  Kurve ist weg, obwohl der Prozess weiterläuft. Ab Android 12 (S20: 13) schiebt sie die Root-Activity nur in den
  Hintergrund. Das ist bekanntes Plattformverhalten und nicht am Gerät geprüft.

## 3. CSV-Export (Story 50)

- **Wann:** nur auf „Teilen“ (`shareMeasurement`), nur nach Stopp mit ≥ 2 Werten. Geschrieben wird im Hintergrund
  (`shareExecutor`), danach öffnet die Activity das Teilen-Fenster.
- **Wohin:** `cacheDir/share/<Name>` (`SHARE_DIR = "share"`, `res/xml/file_paths.xml` gibt über den FileProvider
  nur diesen Ordner frei). Vor jedem Schreiben wird der Ordner geleert (`SHARE cleanup … deleted=…`), es liegt also
  höchstens eine Datei dort. Name: `accelerate_<yyyy-MM-dd_HH-mm-ss>_<default|hanteltraining>_<rate>Hz.csv`.
- **Format:** `;`-getrennt, Dezimalkomma, UTF-8 mit BOM, `\r\n`. Kopfzeilen `Schlüssel;Wert`, Leerzeile,
  Spaltenzeile, eine Zeile je Wert.
- **Kopf:** `App`, `Start` (Uhrzeit mit Offset und Zone), `Profil` (deutscher Name), `Rate gewählt` (Text), `Rate
  gemessen` (3 Dezimalen), `Werte`, `Dauer`, `Sensor`, `Bandbreite (Register 0x1F)`. Im Default `Kalibrierung` (Datum,
  Schwerkraft) + `Kalibrierung X'/Y'/Z'` (je 3 Zahlen, 4 Dezimalen) oder „keine (Rohachsen)“. Im Hanteltraining
  `Kalibrierung;nicht verwendet` + `Lageformel`. Am Ende `Ende`.
- **Spalten:** `i; t_s` (i / Rate, 4 Dez.); `empfang_s` (Empfang relativ zum ersten Wert, 4 Dez.); 9 Rohwerte
  (Beschleunigung 5 Dez., Winkel und Drehrate 3 Dez.); je Kurve `<Label>_g` (5 Dez.). Nicht endliche Werte als `NaN`.
- Größe: etwa 110–150 Byte je Zeile. Beispiele vom S20: 1364 Werte ergeben 145899 Byte, Schreiben dauerte 28 ms
  (Story 61, Hanteltraining 100 Hz).

**Als Ablageformat (nur Einschätzung):**
- Dafür spricht: Es gibt die Datei schon. Sie enthält alle Werte samt Kopf, ist für Menschen lesbar und getestet
  (`CsvExportTest`). Aus `empfang_s` lassen sich Rate und Dauer neu berechnen, die Kurvenwerte liegen schon
  kalibriert bzw. berechnet vor.
- Dagegen spricht:
  - Sie ist **verlustbehaftet**: Die Werte sind gerundet, die Empfangszeit auf 0,1 ms. Rate und `t_s` wären nach
    dem Laden nicht mehr bit-gleich, mit derselben Messung im Speicher könnten sich die Anzeigen leicht
    unterscheiden.
  - Der Kopf ist auf Deutsch und für Excel gedacht (z. B. `Rate gewählt` als Anzeigetext, Profil als Anzeigename).
    Zum Einlesen braucht es einen eigenen Parser, der an diese Texte gebunden ist. Der Dateiname hat dagegen einen
    festen Profilschlüssel.
  - `cacheDir` darf Android jederzeit leeren, und der Ordner wird bei jedem Teilen geleert. Als dauerhafte Ablage
    taugt er also nicht.
  - Die Datei wird heute nur beim Teilen geschrieben, nicht beim Stopp.
  - Zeitaufwand: Bei 200 Hz × 60 s (≈ 12000 Zeilen) dürfte das Schreiben deutlich länger dauern als 28 ms.
    Gemessen ist das nicht.

## 4. Vorhandene Persistenz

Nur **SharedPreferences** (jeweils `commit()`, Rückgabewert geloggt) und die eine Teilen-Datei im Cache. Kein
DataStore, keine Datenbank, nichts in `filesDir`.

| Datei (`shared_prefs/`) | Klasse | Schlüssel | Inhalt |
|-------------------------|--------|-----------|--------|
| `calibration.xml` | `CalibrationStore` | `calibration_v1` | eine Textzeile `AxisCalibration.encode()` |
| `connection.xml` | `ConnectionStore` | `manual_disconnect` | Boolean |
| `display.xml` | `DisplayStore` | `show_ax`, `show_ay`, `show_az`, `show_ares`, `show_av`, `show_ah` | Boolean je Kurve |
| `sensor.xml` | `RateStore` | `rate` | Schlüssel `"10"`…`"200"` |
| `view.xml` | `ViewStore` | `view` | `"default"`, `"barbell"`, `"raw"` |

Stand auf dem S20 (`run-as at.wima.accelerate ls -lR`, nur Dateinamen, Inhalte nicht gelesen): die fünf Dateien
oben. `files/profileInstalled` (24 Byte, legt AndroidX ProfileInstaller an, nicht die App).
`cache/share/accelerate_2026-11-24_10-19-29_hanteltraining_100Hz.csv` (201719 Byte, letzte geteilte Messung).

`android:allowBackup` ist im Manifest nicht gesetzt, es gilt also der Standard (Auto-Backup an). Das ist für die
Story nur am Rand von Bedeutung.

## 5. Lebenszyklus beim Start

1. `MainActivity.onCreate`: Startlog einmal je Prozess (`App started, version …`). `ViewModelProvider` liefert das
   vorhandene ViewModel oder legt ein neues an.
2. Neues ViewModel → `init`: Bluetooth-Empfänger registrieren, dann `loadCalibration()`, `loadDisplay()`,
   `loadView()`, `loadRate()` (alle aus SharedPreferences, geloggt `CALIB load …`, `DISPLAY load …`,
   `VIEW load …`, `RATE load …`). `manualDisconnect` aus `ConnectionStore`. `recording = null`, `exportInfo =
   null`, `ui` mit Grundwerten (Viewport live 0–5 s, y-Achse −1…+1 g, keine Meldung).
3. Nur wenn `savedInstanceState == null`: fehlende Berechtigungen sofort abfragen.
4. `setContent` → `SensorScreen`.
5. `onStart` → `autoConnect()`: übersprungen bei `phase != IDLE` oder offener Berechtigungsabfrage, sonst
   `connectWithChecks(AUTO)`: übersprungen (mit Log und Hinweis) bei manuellem Trennen, fehlender Berechtigung,
   Bluetooth aus oder (Android 11) Standort aus. Sonst `viewModel.connect(auto = true)`.
6. `onStop` (nicht bei Konfigurationswechsel) → `onAppBackground()`: Verbindung trennen, laufende Messung
   stoppen (`reason=background`).

Nach einem Prozess-Tod im Hintergrund stellt Android die Activity mit `savedInstanceState != null` wieder her. Das
ViewModel ist neu, Profil, Kurven, Rate und Kalibrierung kommen aus den Einstellungen, die Kurve ist leer.
Automatisches Verbinden läuft wie bei jedem Start.

## 6. Berührte Tests

Unit-Tests gibt es nur für die reinen Kotlin-Teile. `SensorViewModel`, `MainActivity` und die `*Store`-Klassen
(Android-Kontext) haben keine. Betroffen wären bei einer Ablage voraussichtlich:
- `measurement/RecordingTest.kt` (Aufbau, Wachsen, Rate/Dauer, Rohwerte; Story 61: Indexprüfung)
- `measurement/CsvExportTest.kt` (Kopf, Spalten, Rundung, Dateiname, Betreff), falls CSV als Format dient
- `DisplayStoreTest.kt` (nur `resolve`, reine Funktion) als Muster für das Laden mit Ersatzwerten
- `chart/YAxisTest.kt`, `chart/TimeViewportTest.kt` (Anzeige nach dem Laden: `recompute`, `full`)
- `measurement/TestReadings.kt` (Hilfsfunktionen für Test-Messwerte)

## 7. Angesehen / bewusst weggelassen

Angesehen:
- `MainActivity.kt` (vollständig), `SensorViewModel.kt` (vollständig: Zustand, Verbindung, Messung, Profil, Rate,
  Teilen, `onCleared`)
- `measurement/Recording.kt`, `measurement/CsvExport.kt`, `measurement/View.kt`, `sensor/SampleRate.kt`
- `CalibrationStore.kt`, `ConnectionStore.kt`, `DisplayStore.kt`, `RateStore.kt`, `ViewStore.kt`
- `AndroidManifest.xml`, `res/xml/file_paths.xml`
- Suche nach `rememberSaveable`, `SavedStateHandle`, `onSaveInstanceState`, `DataStore`, `openFileOutput`,
  `filesDir`: keine Treffer
- Liste der Testdateien, Testnamen von `CsvExportTest` und `DisplayStoreTest`
- Dateinamen im App-Speicher am S20 (`run-as … ls -lR`)

Bewusst weggelassen:
- Inhalte der SharedPreferences und der CSV-Datei am Gerät: Das Auslesen über `run-as … cat` wurde in Story 61 als
  `adb pull`-Ersatz abgelehnt. Was dort steht, ist aus dem Code beschrieben.
- BLE-Teil (`Wt901BleClient`, `RateSetup`, Parser), Kalibrierablauf, Statistik: nicht beteiligt, nur die
  Schnittstellen zur Messung.
- UI-Aufbau (`SensorScreen`, `Components`) über die Übergabe von `ui` und `recording` hinaus.
- Keine Lösungsvorschläge über die Einschätzung zum CSV hinaus (Auszug, kein Plan).
- Kein Versuch am Gerät (z. B. App im Hintergrund beenden lassen): nicht beauftragt. Das Verhalten ergibt sich aus
  dem Code (kein SavedState, keine Ablage).
