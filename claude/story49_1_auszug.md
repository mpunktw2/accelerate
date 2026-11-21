# Story 49 – Stand-Auszug für das Epic „Hanteltraining“

Stand 19.11.2026, Commit `f3eb3c4` (App-Version 49). Nur gelesen, kein Code geändert.
Grundlage: Quellcode unter `app/src`, die Story-Dateien 40–42 aus der Git-Historie (der Ordner `claude/` wurde
in `f3eb3c4` geleert, ich habe sie mit `git show f3eb3c4~1:claude/…` gelesen) und die offizielle
WitMotion-Seite „Bluetooth 5.0 communication protocol“
(https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/bluetooth-5.0-communication-protocol).

Kurzfassung:
- Jedes 0x61-Paket enthält schon **Beschleunigung, Winkelgeschwindigkeit und Lagewinkel (Roll, Pitch, Yaw)**.
  Die App liest nur die Beschleunigung und wirft den Rest weg. Für den neuen Ansatz muss nichts zusätzlich
  angefordert werden.
- Der Zeitstempel ist die **Empfangszeit am Handy**. Im Paket gibt es keine Sensorzeit. Die Kurve rechnet mit
  der Zeit „Index / Rate“.
- An den Sensor wird **nichts geschrieben** (nur der CCCD, also die Benachrichtigungen ein und aus). Die Rate
  bleibt also die im Sensor gespeicherte, gemessen 9,93 Hz.
- Die Aufnahme speichert nur die **kalibrierten** Werte, nicht die Rohwerte. Eine Rohdaten-Ausgabe gibt es nicht.
- Es gibt **einen** Screen ohne Navigation. Einstellungen liegen in drei SharedPreferences, DataStore wird nicht
  verwendet.

---

## 1. BLE-Paket 0x55 0x61

### Wo geparst
- `sensor/Wt901Parser.kt`, `Wt901Parser.parse(bytes, timestampNanos)`.
- Aufgerufen von `SensorViewModel.onNotification`, das seine Daten von `Wt901BleClient.onNotificationOnMain`
  bekommt.
- Eine Notification wird ab Byte 0 in feste 20-Byte-Blöcke zerlegt. Es gibt keine Suche nach `0x55` und keinen
  Bytestrom über mehrere Notifications hinweg.
- Ein Block wird verworfen und mit Grund gezählt, wenn er
  - kürzer als 20 Byte ist (`INCOMPLETE`),
  - nicht mit `0x55` beginnt (`BAD_HEADER`) oder
  - als zweites Byte nicht `0x61` hat (`OTHER_FRAME`, z. B. eine Register-Antwort `0x71`).
- Gemessen (Story 40): Jede Notification hat genau 20 Byte und genau einen Messwert. Verworfen wurde nie etwas.

### Byte-Layout (Code und Doku stimmen überein)
Alle Werte sind signed 16 Bit, Low-Byte zuerst (Little Endian). Doku: „Data=((short)DataH<<8)|DataL“.
Das Paket hat weder Zeitstempel noch Prüfsumme.

| Byte | Feld | Umrechnung laut Doku | Einheit | Wertet die App aus? |
|---|---|---|---|---|
| 0 | Header `0x55` | – | – | ja (Prüfung) |
| 1 | Flag `0x61` | – | – | ja (Prüfung) |
| 2–3 | ax | /32768 × 16 | g | **ja** (`Wt901Parser.toG`) |
| 4–5 | ay | /32768 × 16 | g | **ja** |
| 6–7 | az | /32768 × 16 | g | **ja** |
| 8–9 | wx | /32768 × 2000 | °/s | nein, wird ignoriert |
| 10–11 | wy | /32768 × 2000 | °/s | nein |
| 12–13 | wz | /32768 × 2000 | °/s | nein |
| 14–15 | Roll (Winkel um X) | /32768 × 180 | ° | nein |
| 16–17 | Pitch (Winkel um Y) | /32768 × 180 | ° | nein |
| 18–19 | Yaw (Winkel um Z) | /32768 × 180 | ° | nein |

- Messbereiche: ±16 g, ±2000 °/s und ±180 °. Im Code ist nur `ACCELERATION_RANGE_G = 16.0` als Konstante
  vorhanden.
- Vorzeichen: Das Vorzeichen kommt aus dem signed short. Welche Drehrichtung positiv ist (Rechte-Hand-Regel?),
  sagt die Doku **nicht**.
- Ein Fehler in der Doku: In der Byte-Tabelle stehen Roll, Pitch und Yaw als „angle velocity“. Text und Formeln
  behandeln sie als Winkel.
- **Ja, Winkelgeschwindigkeit und Lagewinkel sind in jedem Paket enthalten.**
  `Sample` (`timestampNanos`, `ax`, `ay`, `az`) hat aber keine Felder dafür.

### Winkel-Konvention laut Doku
Zitate von der WitMotion-Seite:
- Bezugssystem: „The coordinate system used in the settlement of the attitude angle is the northeast sky
  coordinate system“, also Ost-Nord-oben. Dazu: „Left is shown for the X axis, forward for the Y axis, and up for
  the Z axis.“
  - Welche Sensorachse nach Ost bzw. Nord zeigt, steht dort nicht ausdrücklich. Das Zuordnen zu ENU ist meine
    Deutung.
- Drehreihenfolge: „It is defined as Z-Y-X, that is, first rotate around the Z axis, then around the Y axis, and
  then around the X axis.“
  - Gemeint ist die übliche Folge Yaw → Pitch → Roll, also R = Rz(Yaw) · Ry(Pitch) · Rx(Roll). Das ist meine
    Lesart und am Gerät noch zu prüfen.
- Bereiche: Roll ±180°, Pitch **nur ±90°**. Für Yaw nennt die Doku keinen Bereich; laut Formel sind es ±180°.
- Pitch nahe ±90°: Über 90° „wird es wieder kleiner als 90°“, und der Roll-Winkel „ändert sich stark“. Die Doku
  nennt das nicht so, es ist aber die übliche Singularität (Gimbal Lock).
  - **Das ist für Stoßen/Reißen wichtig**, weil das Handgelenk dabei stark kippt.
- Den Bezug von Yaw zu Nord (Magnetometer) und eine mögliche Drift beschreibt die Doku nicht.
  - Für die Aufteilung in vertikal und horizontal ist Yaw nicht nötig: Die vertikale Achse ergibt sich aus Roll
    und Pitch allein.
  - Für die Richtung der horizontalen Bewegung (vor/zurück) bräuchte man Yaw.

---

## 2. Kalibrierung (Story 41): Bestimmung und Anwendung

### Bestimmung
Der Ablauf ist eine Zustandsmaschine (`sensor/CalibrationProcedure.kt`): Vorbereiten 2 s → Stillhalten 3 s →
Anschieben (höchstens 5 s) → Ergebnis. Die Rechnung steckt in `sensor/CalibrationCalculator.kt`:

1. `evaluateStill`: Der Mittelwert aller Still-Messwerte ist der Schwerkraftvektor **g** in Sensorkoordinaten.
   - Abgelehnt wird bei weniger als 1,5 s Daten, bei mehr als 0,1 g Abweichung eines Werts vom Mittel, oder wenn
     |g| außerhalb von 0,8 bis 1,2 g liegt.
2. Bewegungsbeginn (`isMovement`): Der erste Messwert, der mehr als 0,1 g von g abweicht.
   - Danach wird ein Fenster von 0,3 s gesammelt.
3. `evaluateMovement`, mit Z' = g / |g|:
   - Je Messwert d = a − g. Der waagrechte Anteil ist o = d − (d·Z')·Z'.
   - X' = Mittel(o) / |Mittel(o)|, und Y' = Z' × X'.
   - Abgelehnt wird, wenn |Mittel(o)| < 0,1 g ist oder der senkrechte Anteil größer als der waagrechte.
4. `Outcome.Success.calibration()` ergibt `AxisCalibration(xAxis, yAxis, zAxis, gravityG, calibratedAtMillis)`.
   Die drei Achsen sind die Zeilen einer Rotationsmatrix vom Sensor- ins Bewegungssystem.
   - `validate()` prüft Länge 1, Orthogonalität, Rechtshändigkeit und den Bereich von g.

### Anwendung
`AxisCalibration.apply(raw)` rechnet ax' = X'·a, ay' = Y'·a und az' = Z'·a − |g|. Der Zeitstempel bleibt gleich.
Die Matrix ist **fest**: Sie stimmt nur, solange der Sensor seine Lage gegenüber dem Raum nicht ändert. Genau
das ist beim Hanteltraining nicht der Fall.

### Speicherung
`CalibrationStore` (SharedPreferences `calibration`, Schlüssel `calibration_v1`) speichert eine Textzeile
`1;xx;xy;xz;yx;yy;yz;zx;zy;zz;g;epochMillis` (`AxisCalibration.encode/decode`).

### Datenfluss vom Paket bis zur Kurve
```
BluetoothGattCallback.onCharacteristicChanged        (Binder-Thread: t = SystemClock.elapsedRealtimeNanos(), Kopie der Bytes)
 └─ handler.post → Wt901BleClient.onNotificationOnMain   (nur im Zustand CONNECTED weiter)
     └─ Listener.onNotification(bytes, t) = SensorViewModel.onNotification
         ├─ SampleStatistics.onNotification / onSample / onRejected      (Statistik, REJECT-Log)
         ├─ Wt901Parser.parse(bytes, t) → List<Sample> (roh, g)
         ├─ lastRawSample = sample                                       (Anzeige „Details“ über displayedSample())
         ├─ wenn measuring: recordSample(sample)
         │     shown = calibration?.apply(raw) ?: raw
         │     Recording.add(raw.timestampNanos, shown)                  (speichert ax, ay, az, aRes, Empfangszeit)
         └─ wenn Kalibrierung läuft: CalibrationProcedure.onSample(raw)  (immer Rohwerte)
tick (alle 100 ms, DISPLAY_INTERVAL_MS)
 └─ updateLiveChart → YAxis.grow, TimeViewport.live, chartVersion++
SensorScreen → AccelChart(recording, …) → Decimator.points(…) je sichtbarer Curve → Canvas
```

---

## 3. Zeitbasis

- **Zeitstempel je Messwert = Empfangszeit am Handy.**
  - `SystemClock.elapsedRealtimeNanos()` wird im GATT-Callback auf dem Binder-Thread genommen, bevor die Arbeit
    an den Main-Thread geht.
  - Mehrere Blöcke in einer Notification bekämen denselben Zeitstempel. Getestet ist das in
    `twoBlocksInOneNotificationShareTimestamp`; vorgekommen ist es bisher nicht.
  - Eine Sensorzeit gibt es nicht: Das Paket enthält keine, und die Zeitregister des Sensors werden nicht gelesen.
- **Zeitachse der Kurve:** Sie verwendet die Empfangszeit nicht direkt (`Recording`, seit Story 42).
  - Messwert i liegt bei t = i / f, mit f = (n − 1) / (letzte − erste Empfangszeit) über die ganze Messung
    (`Recording.rateHz`, `durationS`).
  - Grund: Die Empfangszeiten schwanken um bis zu etwa 50 ms und kommen bei schlechter Verbindung gebündelt.
  - Als Kontrolle wird `maxIndexVsArrivalMs` beim Stopp ins Log geschrieben, bisher gemessen 30 bis 55 ms.
- **Gemessene Rate** (Story 40 und 42): stabil **9,93 Hz**.
  - Das entspricht einem Abstand von 100,7 ms, der Sensortakt liegt also etwa 0,7 % unter 10 Hz.
  - Einzelne Abstände liegen zwischen 27 und 154 ms. In der Nähe der Reichweitengrenze kamen die Werte in
    Schüben (Abstände 0,3 bis 242 ms), es ging aber nichts verloren.
- **Lücken:**
  - `SampleStatistics` zählt Abstände über dem 3-Fachen des Mittels als Lücke. Das erscheint nur in „Details“
    und in den `STATS`-Zeilen im Log.
  - `Recording` behandelt Lücken **nicht**: Die Index-Zeit setzt voraus, dass kein Wert fehlt. Ein verlorener Wert
    würde die Zeitachse dahinter unbemerkt stauchen.
  - Bisher ist nie ein Wert verloren gegangen. Für eine Integration (Geschwindigkeit) wird das aber wichtig.
- **Verworfene Pakete:**
  - Sie werden je Grund gezählt; die ersten 20 kommen mit Hex-Dump als `REJECT`-Zeile ins Log, danach wird nur
    noch gezählt.
  - Notifications, die vor dem Ende des Verbindungsaufbaus kommen, werden gezählt und als Logzeile gemeldet.
  - Notifications nach „Trennen“ (Zustand DISCONNECTING) werden bewusst nicht ausgewertet. Das ist nur ein
    Code-Kommentar, eine Logzeile gibt es dafür nicht.

---

## 4. Schreiben an den Sensor (FFE9)

**Nein.** `Wt901BleClient` sagt schon im Klassenkommentar: „CCCD only, no commands are written to the sensor“.

- Die einzige Schreiboperation ist `writeCccd` auf den Deskriptor `0x2902` der Notify-Characteristic FFE4
  (Service FFE5): beim Verbinden `01 00`, beim Trennen `00 00`.
- FFE9 kommt im Code nicht vor. Laut Log von Story 40 bietet der Sensor sie an (ffe5 mit ffe9 zum Schreiben und
  ffe4 zum Benachrichtigen).
- Hinweise für eine einstellbare Rate, nur beschrieben:
  - Befehl laut Doku: `FF AA 03 RATE 00` mit 06 = 10 Hz (Werkszustand), 07 = 20, 08 = 50, 09 = 100, 0A = 200 Hz.
    Speichern geht mit `FF AA 00 00 00`.
  - Ob vorher ein Unlock (`FF AA 69 88 B5`, aus dem allgemeinen Wit-Protokoll) nötig ist und ob die Rate ohne
    Speichern einen Neustart übersteht, steht auf der BLE-5.0-Seite nicht.
  - Dass FFE9 die Schreib-Characteristic ist, ist nur durch ein Drittanbieter-Beispiel und den Dienst-Log belegt.
  - Antworten auf Register-Lesebefehle (`0x55 0x71`) würde der Parser heute als `OTHER_FRAME` verwerfen und
    zählen.
  - Bei 100 oder 200 Hz ist zu prüfen, ob mehrere Pakete in einer Notification ankommen. Der Parser kann das,
    aber dann teilen sich mehrere Messwerte einen Empfangszeitstempel. Die Index-Zeit von `Recording` fängt das
    auf.

---

## 5. Kurvenanzeige: wie Reihen festgelegt und gewählt werden

- Die Reihen sind fest im enum `measurement/Curve` hinterlegt: `AX`, `AY`, `AZ`, `ARES` (`key` für Log und
  Einstellungen, `label` für die Anzeige).
- An diesen Stellen wäre eine neue Reihe (z. B. `V_VERTICAL`, `V_HORIZONTAL`) nachzutragen:
  1. `Curve`: neuer Eintrag.
  2. `Recording`:
     - je Reihe ein eigenes `DoubleArray` (`ax`, `ay`, `az`, `ares`),
     - `add()` füllt die Arrays und berechnet aRes,
     - `value(curve, i)` ist ein `when`,
     - `grow()` kopiert jedes Array.
     - Min/Max je Reihe laufen schon allgemein über `Curve.entries`.
  3. `chart/AccelChart.kt`: Farbe in `Curve.color()` (`when`).
  4. `SensorScreen.SideBar`: Die Häkchen sind von Hand in zwei Zeilen zu je zwei gesetzt (`CurveCheck`).
  5. Ohne Änderung laufen mit:
     - `DisplayStore` (Schlüssel `show_<key>`, läuft über `Curve.entries`; eine neue Reihe ist zunächst aus),
     - `YAxis.required` (über die sichtbaren Reihen),
     - `Decimator`,
     - die Zeichenschleife in `AccelChart` (`for (curve in Curve.entries)`).
- **Einschränkung Einheit:** Die Kurve hat **eine** y-Achse, deren Titel fest „a [g]“ ist. `YAxis` hat ein
  Mindestintervall von 2 g, `YAxis.DEFAULT` ist −1 bis +1 g. Geschwindigkeiten in m/s auf derselben Achse
  bräuchten eine Entscheidung: eigene Achse, eigenes Diagramm, oder je Profil nur eine Einheit.
- Die Reihen werden zum Zeitpunkt der Aufnahme berechnet (beim Messwert in `Recording.add`), nicht erst beim
  Zeichnen.

---

## 6. Vorhandene Unit-Tests zu diesen Teilen

Mit `gradlew test` laufen 88 Tests in 12 Dateien unter `app/src/test`. Für dieses Epic sind diese relevant:

| Datei | Tests | Was |
|---|---|---|
| `sensor/Wt901ParserTest` | 12 | Werte, Grenzen ±16 g, Low-Byte zuerst, aRes, zwei Blöcke je Notification, unvollständig, falscher Kopf, `0x71` als anderes Paket, gemischt, leer, Hex-Dump. **Byte 8–19 werden nicht geprüft** (der Test-Helfer `block(ax, ay, az)` lässt sie 0). |
| `sensor/CalibrationCalculatorTest` (+ `CalibrationTestData`) | 18 | flach und gekippt, Bremsen, Wackeln, keine Bewegung, senkrecht, Schwerkraftgrenzen, zu wenige Daten, Ergebnis bei 10 Hz und 100 Hz gleich, Vorzeichen vorne/links/oben, Transformation in Ruhe = 0 |
| `sensor/CalibrationProcedureTest` | 6 | Schritte und Countdown, voller Ablauf, Vorbereitung verwirft, Ende nur nach Zeit, zu wenige Werte im Fenster, Werte nach dem Ende ignoriert |
| `sensor/AxisCalibrationCodecTest` | 3 | Speicherformat hin und zurück, ungültige Einträge mit Grund |
| `sensor/SampleStatisticsTest` | 9 | Raten, Abstände, Lücken, Zeit ohne Wert, Notification-Längen, Verworfene, Format der STATS-Zeile |
| `measurement/RecordingTest` | 7 | Rate aus Empfangszeiten, Schwankung, Bündel ändern die Index-Zeit nicht, ein verspäteter Wert, < 2 Werte, Min/Max, Wachsen |
| `chart/YAxisTest`, `DecimatorTest`, `TimeViewportTest`, `NiceTicksTest` | 6 / 4 / 7 / 5 | y-Achse, Ausdünnen, Zoom/Pan, Achsenteilung |

Nicht relevant: `ConnectRetryTest` (8, Verbindungsaufbau) und `AppVersionTest` (3).

---

## 7. Aufbau der Oberfläche und gespeicherte Einstellungen

- **Eine Activity** (`MainActivity`) und **ein Screen** (`SensorScreen`). Es gibt keine Navigation und keinen
  Screen-Wechsel. Die Activity ist fest auf Querformat gestellt (Manifest).
- Aufbau von `SensorScreen`:
  - Links das große Feld, darin
    - die Meldezeile (`ui.message`) und die Version,
    - das Diagramm `AccelChart`,
    - darüber eingeblendet `DetailsPanel` (letzte Werte, Statistik) über „Details“,
    - und während der Kalibrierung eine `Card` mit Anweisung und „Abbrechen“.
  - Rechts `SideBar` (200 dp, scrollbar), von oben nach unten:
    - Status, Kalibrierstatus,
    - **Start/Stopp**, **Verbinden/Trennen** (wechselt je nach Phase), **Kalibrieren**, **Kalibrierung löschen**,
    - die vier Häkchen für die Reihen, „Details“.
- Die Aktionen kommen über `ScreenActions`. `MainActivity` verdrahtet sie:
  - Start/Stopp und Verbinden laufen über `connectWithChecks` (Berechtigungen, Bluetooth, Standort unter
    Android 11).
  - Der Rest geht direkt an `SensorViewModel`.
  - Beim Sichtbarwerden verbindet sich die App automatisch (`onStart` → `autoConnect`), außer nach einem
    „Trennen“ von Hand.
- Der Zustand liegt in `SensorViewModel.ui` (`UiState`, Compose `mutableStateOf`). Die Aufnahme liegt in
  `SensorViewModel.recording`.
- **Gespeicherte Einstellungen:** ja, mit **SharedPreferences** (synchron mit `commit()`, das Ergebnis wird
  geloggt). DataStore wird nicht verwendet.
  - `calibration` / `calibration_v1`: die Kalibrierung (`CalibrationStore`)
  - `display` / `show_ax`, `show_ay`, `show_az`, `show_ares`: welche Reihen sichtbar sind (`DisplayStore`;
    beim ersten Start nur aRes)
  - `connection` / `manual_disconnect`: ob von Hand getrennt wurde (`ConnectionStore`)
  - Ein Profil oder eine Rate wird noch nicht gespeichert. Das gleiche Muster (kleine Store-Klasse je Thema)
    würde passen.

---

## 8. Ausgabe der Rohdaten

**Es gibt keine.** Weder Datei noch CSV noch Teilen.

- Ins Log gehen nur Zusammenfassungen: `STATS` (alle 10 s und am Ende), `MEAS start/stop` (n, Dauer, Rate,
  `max_index_vs_arrival_ms`), `REJECT` (höchstens 20 Hex-Dumps) und `CALIB …`.
- Die `SAMPLE`-Zeilen je Messwert aus Story 42 waren nur zeitweise eingebaut und sind nicht mehr im Code.
- Wichtig: `Recording` speichert **nur die kalibrierten Werte** und die Empfangszeit. Rohwerte und die heute
  ignorierten Bytes 8–19 (Winkelgeschwindigkeit, Winkel) werden nirgends aufbewahrt.

Naheliegende Stellen, nur beschrieben:
- **Woher die Daten kommen:** `SensorViewModel.onNotification`, bzw. `recordSample` während einer Messung.
  - Dort liegen die rohen Bytes und die Empfangszeit vor.
  - Für eine Ausgabe müsste die Aufnahme zusätzlich die Rohwerte halten: entweder die 20 Rohbytes je Messwert
    oder alle neun Größen. Das kann in `Recording` geschehen oder in einer eigenen Rohliste neben `Recording`.
- **Wann:** am Ende von `SensorViewModel.stopMeasurement`, wenn die Messung abgeschlossen ist und die
  endgültige Rate feststeht (n, f und Index-Zeit liegen dann vor).
  - Oder über einen eigenen Knopf „Exportieren“ in der `SideBar` für die zuletzt gestoppte Messung.
- **Wohin:** Das Manifest hat heute weder `FileProvider` noch Speicherberechtigungen. Ohne Berechtigung gingen:
  - eine Datei im App-eigenen Ordner (`getExternalFilesDir`, per `adb` lesbar; laut `CLAUDE.md` ist dort aber nur
    `adb pull` gesperrt),
  - der Teilen-Dialog (`ACTION_SEND` mit `FileProvider`),
  - oder „Speichern unter“ über `ACTION_CREATE_DOCUMENT`.
  - Welcher Weg passt, ist offen. Es hängt davon ab, wer die Datei wo auswerten will.

---

## Nebenbefunde (nicht gefragt)

- `app/build.gradle.kts` hat `versionName = "49"`, `CLAUDE.md` schrieb noch `"0.1 (NN)"` vor. `CLAUDE.md` ist
  inzwischen korrigiert (19.11.2026): Die Versionsnummer N ist fortlaufend und unabhängig von den Story-Nummern,
  mit `versionCode = N` und `versionName = "N"`.
- Der Ordner `claude/` war im Arbeitsstand leer, weil er in `f3eb3c4` geleert wurde. Diese Datei ist darin die
  erste.

## Angesehen / bewusst weggelassen

**Angesehen:**
- Quellcode in `app/src/main`:
  - `Wt901Parser`, `Wt901BleClient`, `SensorViewModel`, `MainActivity`, `SensorScreen`
  - `AxisCalibration`, `CalibrationCalculator`, `CalibrationProcedure`, `CalibrationStore`
  - `SampleStatistics`, `Recording`
  - `AccelChart`, `YAxis`, `Decimator`
  - `DisplayStore`, `ConnectionStore`
  - `AndroidManifest.xml`
- Testdateien: alle Testnamen; den Inhalt nur, soweit er für die Tabelle in Abschnitt 6 nötig war.
- Aus der Git-Historie: `story40_referenz.md` (Paketlayout, Befehle), `story40_messung.md` (Rate, Abstände,
  Dienste), `story42_4_bericht.md` (Ausschnitte zu Rate und Index-Zeit), `story41_referenz.md` (nur nach
  Winkeln durchsucht, nichts gefunden).
- Die offizielle WitMotion-Seite „Bluetooth 5.0 communication protocol“ (Paket, Winkel-Konvention, Rate,
  Register).

**Bewusst weggelassen:**
- `ConnectRetry`, Berechtigungen und Bluetooth-Ablauf im Detail (für das Epic nicht betroffen).
- `TimeViewport`, `NiceTicks`, `AppVersion` (nur über die Testnamen erfasst).
- Gradle-Dateien außer `versionName`/`versionCode`.
- Das Desktop-Programm und die Bridge (keine Winkelauswertung dort, laut Story-40-Referenz).
- Das allgemeine Wit-Protokoll (PDF) und die WT901-Handbücher. Die BLE-5.0-Seite beantwortet die Drehreihenfolge
  schon.
- Nicht belegt sind deshalb:
  - das Vorzeichen der Drehrichtungen,
  - der Bezug von Yaw (Magnetometer/Drift),
  - ob für eine Ratenänderung Unlock bzw. Speichern nötig ist.
- Nichts am Gerät ausprobiert: kein Build, kein Start, kein logcat.
