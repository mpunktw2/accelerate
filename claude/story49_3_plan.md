# Story 49 – Ansichten und Lage aus dem Sensor – Plan

Stand 19.11.2026, Antwort auf `claude/story49_2_briefing.md`. Grundlage: Code auf Commit `f3eb3c4` (Version 49),
`claude/story49_1_auszug.md`, `story41_achsentest.md` aus der Git-Historie, WitMotion-Seite „Bluetooth 5.0
communication protocol“. Noch kein Code geändert.

Kurzfassung:
- **u = (−sin θ, sin φ · cos θ, cos φ · cos θ)**, mit φ = Roll und θ = Pitch. Yaw fällt heraus.
- u bleibt bei Pitch ±90° stetig, auch wenn die Winkel des Sensors dort springen.
- Unsicher sind nur die Vorzeichen von Roll und Pitch (A2). Abnahmetest 3 prüft beide getrennt.
- Erweiterung mit kleinster Änderung:
  - neues enum `View`,
  - zwei neue Einträge in `Curve` mit Zuordnung zur Ansicht,
  - `Recording` hält die Reihen der Ansicht, für die es angelegt wurde.
- Die Auswahl sitzt in der schon vorhandenen Zeile über der Kurve, ohne neue Inset-Probleme.
- Die Statistik ist von der Ansicht unabhängig.

---

## V1 – Formel für u aus Roll und Pitch

### Herleitung
Laut Doku gilt die Drehreihenfolge Z-Y-X: „first rotate around the Z axis, then around the Y axis, and then around
the X axis“. Roll φ ist die Drehung um X, Pitch θ um Y und Yaw ψ um Z. Die Lage des Sensors im Raum ist damit

  R = Rz(ψ) · Ry(θ) · Rx(φ)

R bildet Sensorkoordinaten auf Raumkoordinaten ab (A1). Die Raumachse „oben“ ist e_z = (0, 0, 1) (A3).
In Sensorkoordinaten ist „oben“ deshalb u = Rᵀ · e_z, also die **dritte Zeile von R**:

```
Rx(φ) = | 1    0      0    |   Ry(θ) = |  cos θ  0  sin θ |   Rz(ψ) = | cos ψ  −sin ψ  0 |
        | 0  cos φ  −sin φ |           |    0    1    0   |           | sin ψ   cos ψ  0 |
        | 0  sin φ   cos φ |           | −sin θ  0  cos θ |           |   0       0    1 |
```

Die dritte Zeile von Rz hat den Wert (0, 0, 1), also ist die dritte Zeile von R gleich der dritten Zeile von
Ry(θ) · Rx(φ):

  (−sin θ,  cos θ · sin φ,  cos θ · cos φ)

### Formel
```
u_x = −sin(Pitch)
u_y =  sin(Roll) · cos(Pitch)
u_z =  cos(Roll) · cos(Pitch)
```
- |u| = sin²θ + cos²θ · (sin²φ + cos²φ) = 1, für alle Winkel exakt.
- **Yaw kommt nicht vor.** Das passt zu R3 und folgt direkt aus der Reihenfolge Z-Y-X: Die Drehung um die
  senkrechte Achse kommt zuerst und ändert „oben“ nicht.

Damit, wie im Briefing (a in g, Sensorkoordinaten):
- a_vertikal = a·u − G, mit `G = 1.0`
- a_horizontal = |a − (a·u)·u|

### Annahmen
- **A1 Richtung von R:** R beschreibt die Lage des Sensors gegenüber dem Raum, bildet also Sensor- auf
  Raumkoordinaten ab, und nicht umgekehrt. Die Doku sagt das nicht ausdrücklich. Bei der Gegenrichtung wäre u die
  dritte Spalte von Rᵀ. Das ergibt eine andere Formel, die Abnahmetest 3 sofort aufdecken würde.
- **A2 Vorzeichen der Drehungen:** Positive Winkel drehen rechtshändig um die positive Achse; die Doku sagt dazu
  nichts. Mit A2 gilt:
  - Kippen um +X (Daumen der rechten Hand in +X): Die +Y-Achse geht nach oben, Roll wird positiv, und
    u_y = +sin φ > 0.
  - Kippen um +Y: Die +X-Achse geht nach unten, Pitch wird positiv, und u_x = −sin θ < 0.

  Wäre ein Vorzeichen andersherum, kehrt sich in der Formel das Vorzeichen des betreffenden Winkels um. Die
  Korrektur wäre dann eine einzige Stelle.
- **A3 Bezugssystem:** Die Raum-Z-Achse ist „oben“. Die Doku nennt „northeast sky coordinate system“ und
  „up for the Z axis“, das passt. Welche Raumachse nach Nord bzw. Ost zeigt, spielt keine Rolle, weil Yaw
  herausfällt.
- **A4 Ruhewert:** Der Beschleunigungssensor zeigt in Ruhe +1 g Richtung „oben“, also a ≈ u. Das ist **belegt**:
  - Im Achsentest von Story 41 lag der Sensor flach, und das Stillmittel war Z' = (−0,01; 0,04; 1,00).
  - Flach ist also az ≈ +1 g.
  - Damit ergibt Ruhe a·u ≈ +1 und a_vertikal ≈ 0.
- **A5 Konstante:** „`public static final`“ aus dem Briefing setze ich in Kotlin als `const val G = 1.0` in einem
  `object` um. Das ist dasselbe.

### Was Abnahmetest 3 (Ruhe in sechs Lagen) prüft
| Lage | Winkel (erwartet) | u bei richtiger Formel | Falls das Vorzeichen falsch ist |
|---|---|---|---|
| flach | φ = 0, θ = 0 | (0, 0, 1) | – (stimmt bei jeder Konvention) |
| auf dem Kopf | φ = ±180°, θ = 0 | (0, 0, −1) | – (stimmt bei jedem Vorzeichen von φ) |
| auf der Seite, +Y oben | φ = +90° (A2) | (0, 1, 0) | a_vertikal ≈ −2 g, a_horizontal ≈ 0 → Vorzeichen Roll |
| auf der Seite, −Y oben | φ = −90° | (0, −1, 0) | wie oben |
| auf der Kante, +X oben | θ = −90° (A2) | (1, 0, 0) | a_vertikal ≈ −2 g → Vorzeichen Pitch |
| auf der Kante, −X oben | θ = +90° | (−1, 0, 0) | wie oben |

Die vier Seitenlagen prüfen Roll und Pitch getrennt; die angezeigten Winkel zeigen, welches Vorzeichen falsch ist.
Hinweis zur Prüfung: Die Abweichung zeigt sich als etwa −2 g bei a_vertikal, nicht als kleiner Fehler. Ein
Fehler in A1 würde in den Seitenlagen ebenfalls auffallen, als u mit falscher Komponente und a_horizontal ≈ 1,4 g.

---

## V2 – Pitch nahe ±90°

**Ergebnis: u bleibt stetig. Ein Sprung ist nicht zu erwarten, solange der Sensor sich so verhält, wie die Doku
es beschreibt.**

1. Bei θ → ±90° gilt cos θ → 0. Dann geht u → (∓1, 0, 0), **egal welchen Wert Roll hat**.
   - Gerade dort ist Roll unbestimmt und laut Doku sprunghaft („the angle of the X axis will also change greatly“).
   - Roll wird dort aber mit cos θ ≈ 0 multipliziert und wirkt sich auf u kaum aus.
2. Laut Doku springt Pitch über 90° zurück auf unter 90° („after exceeding 90 degrees, it will be changed to less
   than 90 degrees“). Roll springt dabei um 180°. Beide Darstellungen ergeben dasselbe u:
   - u(φ + 180°, 180° − θ) = (−sin θ, (−sin φ)(−cos θ), (−cos φ)(−cos θ)) = u(φ, θ).
   - Der Sprung der Winkel erscheint also **nicht** in u, a_vertikal und a_horizontal.
3. Jeder Messwert wird für sich berechnet, ohne Gedächtnis und ohne Filter. Ein Winkelsprung zwischen zwei
   Paketen kann deshalb nichts „verschleppen“.

Restrisiko, nur am Gerät prüfbar:
- Würde der Sensor Pitch über 90° hinaus **ohne** den 180°-Sprung von Roll ausgeben, wäre u dort falsch, und
  zwar mit gespiegelter z-Komponente.
- Die Doku beschreibt den Sprung, eine Messung dazu gibt es noch nicht. Abnahmetest 3 legt den Sensor genau auf
  90° und prüft den Übergang nicht. Siehe F3.

Weiteres Restrisiko, außerhalb von V2: Roll und Pitch kommen aus der Lageberechnung im Sensor, einem Filter aus
Kreisel und Beschleunigung. Ob diese Winkel bei starken, schnellen Beschleunigungen wie beim Reißen genau bleiben,
ist nicht dokumentiert. Das zeigt erst Abnahmetest 5. Ein Ausweichen auf Quaternionen oder eine eigene Fusion
plane ich nicht (Out of Scope).

---

## V3 – Reihen je Ansicht, ohne Default zu verändern

### Befund heute
- Die Reihen stehen fest im enum `Curve`.
- `Recording` hat vier Arrays fest verdrahtet und berechnet aRes in `add(arrivalNanos, Sample)` selbst.
- `AccelChart` zeichnet `Curve.entries`, gefiltert nach `visible`.
- `YAxis` rechnet über `visible`.
- `DisplayStore` läuft über `Curve.entries`.
- Die Häkchen in `SideBar` sind von Hand gesetzt.

### Plan (kleinste Änderung, kein Profil-Framework)
1. **Neues enum `View`** (`DEFAULT`, `BARBELL`, `RAW`) mit `key` für Store und Log und `label` für die Auswahl
   („Default“, „Hanteltraining“, „Rohwerte“). Dazu `View.fromKey(key): View?` (rein, testbar).
2. **`Curve` bekommt die Zuordnung zur Ansicht:** `Curve(key, label, view)`.
   - AX, AY, AZ, ARES gehören zu `View.DEFAULT`.
   - Neu: `AV("av", "a vertikal", View.BARBELL)` und `AH("ah", "a horizontal", View.BARBELL)`.
   - Dazu `View.curves` = alle `Curve.entries`, deren `view` diese Ansicht ist.
3. **`Recording(curves: List<Curve> = View.DEFAULT.curves)`:**
   - Ein `DoubleArray` je Reihe der Aufnahme statt vier fester Felder.
   - `add(arrivalNanos, values: DoubleArray)` nimmt die Werte in der Reihenfolge von `curves`.
   - Das bisherige `add(arrivalNanos, s: Sample)` bleibt für Default. Es liefert genau dieselben vier Werte mit
     derselben Formel `sqrt(ax*ax + ay*ay + az*az)` und ist damit **bitgleich**.
   - Die bestehenden Tests in `RecordingTest` und `YAxisTest` laufen deshalb ohne Änderung.
   - `value()`, `min()` und `max()` für eine Reihe, die nicht zur Aufnahme gehört, sind ein Programmierfehler und
     brechen mit klarer Meldung ab (`require`). Sie werden nicht still durch 0 ersetzt.
4. **Sichtbare Reihen der Ansicht:** Das ViewModel reicht an `AccelChart` und `YAxis` nur
   `ui.visible ∩ view.curves` weiter, statt wie bisher `ui.visible`.
   - In Default ist das genau die heutige Menge.
   - `AccelChart` selbst bleibt unverändert, bis auf die zwei Farben in `Curve.color()` (F1).
5. **Häkchen:** Die `SideBar` von Default bleibt wie heute (2 × 2). Hanteltraining bekommt zwei Häkchen
   untereinander, weil die Beschriftungen länger sind.
6. **`DisplayStore` (D3):** Ist ein Schlüssel noch nicht gespeichert, gilt künftig je Reihe der Erststart-Wert.
   - Bisher gab es nur „gar nichts gespeichert“.
   - Ohne diese Änderung wären nach dem Update von Version 49 beide neuen Kurven ausgeschaltet, denn die vier
     alten Schlüssel existieren schon und ein fehlender Schlüssel zählt als „aus“.
   - `FIRST_START` = {ARES, AV, AH} (A6). Für die Default-Reihen ändert sich nichts, weil ihre vier Schlüssel
     immer gemeinsam geschrieben werden.
   - Log: `DISPLAY load … (first start: av,ah)` nennt die Reihen ohne gespeicherten Wert.
7. **Berechnung** als reine Funktionen in `sensor/Attitude.kt`: `const val G = 1.0`, `up(rollDeg, pitchDeg): Vec3`,
   `vertical(a, u)`, `horizontal(a, u)`. Wiederverwendet wird `Vec3` aus `AxisCalibration.kt` (dot, minus, times,
   length).

### Parser und Sample (R5)
- `Sample` (Zeit, ax, ay, az) bleibt **unverändert**.
- Neu ist `SensorReading(sample: Sample, wx, wy, wz, roll, pitch, yaw)`, als „Nachfolger“ im Sinne von R5 (A7).
- `ParseResult` liefert `readings`. `samples` bleibt als abgeleitete Liste erhalten, damit die bestehenden
  Parser-Tests unverändert laufen.
- Warum nicht sechs neue Felder in `Sample`?
  - `AxisCalibration.apply`, `CalibrationProcedure` und etwa 40 Testaufrufe erzeugen `Sample` mit drei Werten.
  - Neue Felder bräuchten dort Ersatzwerte, also stille Fallbacks.
  - Kalibrierte Winkel gäbe es außerdem nicht.
  - Default rechnet so nachweislich nur mit ax, ay und az weiter.
- Umrechnung: Gyro /32768 · 2000 °/s, Winkel /32768 · 180 °, gleiche Byte-Logik wie `toG`. Die Konstanten
  `GYRO_RANGE_DPS = 2000.0` und `ANGLE_RANGE_DEG = 180.0` kommen als `const val` dazu.

### Datenfluss je Ansicht (`SensorViewModel.onNotification`)
- Statistik, `lastReading` und Kalibrierablauf laufen wie heute, für alle Ansichten.
- `recordSample` während einer Messung:
  - **Default:** `calibration?.apply(raw) ?: raw`, dann `Recording.add(t, Sample)`. Das ist unverändert.
  - **Hanteltraining:** u aus dem Roll und Pitch des Rohwerts, dann `Recording.add(t, [a_v, a_h])`. Die
    Kalibrierung wird nicht verwendet und nicht verändert.
  - **Rohwerte:** keine Messung möglich, weil es keinen Start-Knopf gibt.

---

## V4 – Auswahl oben

### Befund
- Der linke Bereich beginnt schon heute mit einer Zeile: links die Meldung (`ui.message`, höchstens 2 Zeilen),
  rechts „Accelerate 49 (Dev)“. Darunter liegt die Kurve mit `fillMaxSize`.
- Der ganze Screen hat `windowInsetsPadding(WindowInsets.safeDrawing)`. Statusleiste, Navigationsleiste und
  Kameraloch (im Querformat seitlich) sind damit für **alle** Inhalte schon freigehalten, auch für Android 15+
  (edge-to-edge).

### Plan
- Die Auswahl kommt **links in diese Zeile**, vor die Meldung: ein kompakter `OutlinedButton` „Default ▾“ mit
  `DropdownMenu`, etwa 32 dp hoch.
  - Das Material-`ExposedDropdownMenuBox` mit Textfeld wäre 56 dp hoch, deshalb nehme ich es nicht.
- Die Zeile liegt über der Kurve bzw. über dem Inhalt von Rohwerte und neben, nicht in der rechten Leiste. Sie
  sieht in allen drei Ansichten gleich aus.
- **Neue Insets gibt es nicht**, weil der Bereich schon innerhalb von `safeDrawing` liegt.
- **Wirkung auf die Kurvenfläche:**
  - Die Zeile wächst von etwa 20 dp (eine Textzeile) auf etwa 32–36 dp.
  - Die Kurve wird also etwa 12–16 dp niedriger, bei rund 380 dp nutzbarer Höhe des S20 im Querformat (≈ 4 %).
  - Bei einer zweizeiligen Meldung bleibt die Höhe wie heute (etwa 40 dp).
  - Das ist eine kleine, unvermeidliche Änderung an Default (D4).
- Gesperrt (R1): `enabled = false`, also sichtbar, aber ausgegraut, solange eine Messung läuft (siehe D1).

---

## V5 – Statistik unabhängig von der Ansicht?

**Ja.**
- `SampleStatistics` wird in `onConnected` angelegt und in `onNotification` für **jede** Notification gefüttert,
  egal ob eine Messung läuft und egal welche Ansicht gewählt ist.
- Der Takt `tick` (100 ms) aktualisiert `ui.stats` immer, solange die Verbindung besteht.
- Die periodische `STATS`-Logzeile und die `summary`-Zeile am Ende bleiben ebenfalls unabhängig.
- Rohwerte zeigt damit auch ohne Messung die vollständige Statistik.

Dabei gefunden:
- `DetailsPanel` zeigt heute `ui.lastSample`, und das ist der **kalibrierte** letzte Wert (`displayedSample()`).
- Rohwerte soll laut R4 Rohwerte zeigen und bekommt deshalb ein neues Feld `ui.lastReading` (roh, alle neun
  Größen), ebenfalls im Takt 100 ms.
- Folge: Der kalibrierte letzte Wert wird nirgends mehr angezeigt (D2).
- `ui.lastSample`, `displayedSample()` und `showDetails`/`toggleDetails` fallen dann weg. Das ist reiner Abbau ohne
  sichtbare Wirkung in Default.

---

## Abweichungen (bitte freigeben)

- **D1 Sperre der Auswahl:**
  - Die Auswahl ist nicht nur während der Messung gesperrt, sondern auch während einer laufenden Kalibrierung
    und solange „Start … (verbinde)“ ansteht.
  - Grund: Beides gibt es nur in Default. Ein Wechsel würde die Kalibrier-Anweisung ausblenden bzw. in einer
    anderen Ansicht eine Default-Messung starten.
- **D2 Kalibrierter Wert:** Rohwerte zeigt die rohen ax, ay und az. Die kalibrierten Werte, die „Details“ heute
  zeigt, entfallen ersatzlos.
- **D3 DisplayStore:** Erststart-Wert je Reihe, wie in V3 Punkt 6 beschrieben. Für Default ändert sich nichts.
- **D4 Default nicht pixelgleich:**
  - Die Kurve wird durch die Auswahl etwa 12–16 dp niedriger (V4).
  - Die Logzeile `DISPLAY save visible=…` nennt künftig auch `av`/`ah`, wenn sie eingeschaltet sind.
  - Sonst bleibt Default bitgleich.

## Annahmen

- A1–A5: siehe V1.
- **A6:** Beim ersten Start sind „a vertikal“ und „a horizontal“ beide eingeschaltet.
- **A7:** `SensorReading` als Hülle um das unveränderte `Sample` gilt als „Nachfolger“ im Sinne von R5.
- **A8:**
  - Ein Wechsel der Ansicht löscht auch die Meldezeile (sie gehört zur alten Kurve) und setzt y-Achse und
    Zeitausschnitt zurück.
  - Logzeile: `VIEW change from=default to=barbell discarded_curve=yes|no ok=…`.
  - Ein unbekannter gespeicherter Wert ergibt Default mit Logzeile
    `VIEW load unknown value="…" -> default`. Es gibt keinen stillen Ersatz.
- **A9:**
  - Hanteltraining zeigt in der rechten Leiste keinen Kalibrierstatus. Die Statuszeile mit der Verbindung bleibt.
  - Rohwerte zeigt ebenfalls keinen Kalibrierstatus.
- **A10:**
  - Ein Wechsel während des Verbindungsaufbaus ist erlaubt; die Verbindung läuft weiter (R1).
  - Startet eine Messung in Hanteltraining, gilt die Index-Zeit / Rate wie in Default.

## Offene Fragen

- **F1 Farben** der neuen Kurven: Mein Vorschlag ist a vertikal blau (wie az) und a horizontal rot (wie ax).
  Beide sind nie zugleich mit den Default-Kurven zu sehen. Passt das?
- **F2:** Sind D1–D4 freigegeben?
- **F3 Zusatzprüfung Pitch-Übergang** (zu V2), bei der Zwischenabnahme in Rohwerte: den Sensor langsam über
  „X-Achse senkrecht“ hinaus kippen. a_vertikal soll dabei durchgehend etwa 0 bleiben, auch wenn Roll springt.
  Soll ich das als Abnahmetest 3b aufnehmen? Es ist ein zusätzlicher Test, deshalb frage ich.

---

## Umsetzungsplan (nach Freigabe)

1. **Parser:**
   - `SensorReading`, `ParseResult.readings`, Konstanten für Gyro und Winkel.
   - Den Test-Helfer `block(...)` um die Bytes 8–19 erweitern.
   - Neue Tests: Werte, Grenzen ±2000 °/s und ±180°, Vorzeichen, Low-Byte zuerst für jedes Feld.
2. **`sensor/Attitude.kt`** (`G`, `up`, `vertical`, `horizontal`), Tests:
   - flach, auf dem Kopf, ±90° um X, ±90° um Y, Pitch 89,9°/90°/−90° (|u| = 1, u ≈ (∓1, 0, 0)),
   - Gleichheit u(φ + 180°, 180° − θ) = u(φ, θ),
   - Ruhe in mehreren Lagen ergibt 0/0,
   - reine Aufwärts- bzw. Seitbeschleunigung landet nur in vertikal bzw. nur in horizontal.
3. **Ansicht „Rohwerte“, Auswahl oben, Store:**
   - `View` und `ViewStore` (SharedPreferences `view`, Schlüssel `view`), Test für `View.fromKey`.
   - `SensorViewModel`: `ui.view`, `ui.lastReading`, `selectView()` mit Sperre (D1) und Verwerfen der Kurve.
   - `SensorScreen`: Auswahl in der Kopfzeile, Inhalt von Rohwerte, rechte Leiste je Ansicht.
   - Version auf 50 setzen (`versionCode = 50`, `versionName = "50"`).
4. **Zwischenabnahme (Stopp):**
   - Installation auf dem S20, Manfred prüft Abnahmetest 3 (und gegebenenfalls 3b) in Rohwerte.
   - Ich werte bei Bedarf `logcat` aus.
   - Stimmen Vorzeichen nicht, korrigiere ich die Formel in `Attitude.up` samt Tests, bevor ich weiterbaue.
     Das Ergebnis kommt als Abschnitt in den Bericht.
5. **Ansicht „Hanteltraining“:**
   - `Curve.AV`/`AH`, `Recording(curves)` und `add(t, values)`.
   - Filter `visible ∩ view.curves` für Chart und y-Achse, Farben, rechte Leiste ohne Kalibrierung.
   - `recordSample` je Ansicht, `DisplayStore` je Reihe (D3).
6. **Default:** „Details“ und `DetailsPanel` entfernen, sonst nichts.
7. `gradlew test`: neue Tests und die bestehenden 88. Dann Build, Installation und Bericht
   `claude/story49_4_bericht.md`.

Betroffene Dateien:
- `sensor/Wt901Parser.kt`, neu `sensor/Attitude.kt`
- `measurement/Recording.kt` (`Curve`, `View`)
- `chart/AccelChart.kt` (nur Farben)
- `DisplayStore.kt`, neu `ViewStore.kt`
- `SensorViewModel.kt`, `SensorScreen.kt`, `MainActivity.kt` (Aktion `onSelectView`)
- `app/build.gradle.kts`
- Tests: `Wt901ParserTest`, neu `AttitudeTest` und `ViewTest`

Unverändert bleiben `AxisCalibration`, `CalibrationCalculator`, `CalibrationProcedure`, `CalibrationStore`,
`SampleStatistics`, `YAxis`, `Decimator`, `TimeViewport` und `Wt901BleClient`.
