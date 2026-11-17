# Story 41 – Referenzauszug: Kalibrierung der Sensorachsen (Desktop, Story 34)

Quelle: Desktop-Repo `S:\accelerate\0pgm\src\accelerate` (Java 8, eingefroren, nur gelesen), Stand Commit
`52bdabf 39 (clean)`. Im Repo gibt es keine Unterlagen zu Story 34 (kein `claude/story34_*`). Die Git-Historie
beginnt erst mit Story 39 („Ausgangsversion (eingefroren)“). Alles hier stammt aus dem Code.

Beteiligte Dateien:
- `model/MyAxis.java`: Algorithmus, Konstanten, Transformation
- `viewController/CalibrationC.java`: Ablauf und Dialoge
- `resources/fxml/calibrationV.fxml`: Startfenster der Kalibrierung
- `viewController/AccelerateC.java`: Knöpfe „Calibrate“ und „Clear Cal.“, Ergebnis im Speicher halten
- `business/measurement/MeasurementService.java`, `ReaderAbstract.java`: Anwendung bei der Messung
- `main/TheMainCalibration.java`: eigener Startpunkt, öffnet nur den Kalibrierdialog (Entwicklerhilfe)

---

## 1. Ablauf aus Sicht des Anwenders

Hauptfenster, Bereich „Sensor“: Knöpfe **Find**, **Calibrate**, **Clear Cal.**

1. **Calibrate** öffnet das Fenster „Sensor Calibration“ (modal) mit:
   - „Sensor calibration starts after pressing Go.“
   - „Please make sure that the sensor is mounted in that way you want to use it.“
   - Knöpfe **Cancel** und **Go**
2. **Go** → Hinweisdialog, Überschrift „Calibrate Z-Direction“:
   „Let's calibrate the z-direction first. Don't move the device for 3 seconds after pressing OK.“
3. **OK** → Aufnahme 1 (Stillhalten) startet sofort. Dialog „Calibrate Z-Direction“:
   „Ok, z-calibration is running. Don't move the device NOW for at least 3 seconds. Press OK when finished.“
4. **OK** → Aufnahme 1 wird beendet. Dialog „Calibrate X-Direction“:
   „Ok, Z-calibration done. Let's calibrate the x-direction now. Move the device in x-direction after pressing OK.“
5. **OK** → Aufnahme 2 (Bewegung) startet. Dialog (Überschrift fälschlich „Calibrate Z-Direction“):
   „Ok, x-calibration is running. Press OK when moving completed.“
6. **OK** → Aufnahme 2 wird beendet. Dialog „Ok, sensor calibrated!“. Er kommt **vor** der Berechnung.
7. Nach **OK** wird gerechnet:
   - Erfolg: Fenster schließt sich, das Ergebnis gilt ab der nächsten Messung. Sonst gibt es keine Anzeige, nur
     `System.out`: „Calibration result: MyAxis{g=(…) |g|=…, X'=(…), Y'=(…), Z'=(…)}“.
   - Fehler: Fehlerdialog (Titel „Fehler“, Text = Meldung, siehe Abschnitt 4). Das Fenster bleibt offen, das
     Ergebnis bleibt „neutral“ (keine Kalibrierung).

Wann gemessen wird: Die Dauer jeder Aufnahme bestimmt allein der Anwender mit OK. Es gibt keinen Timer und keine
Mindestdauer, die die Oberfläche durchsetzt. Die Methode `pause(Duration)` für einen automatischen Stopp gibt es,
sie wird aber nicht aufgerufen.

**Cancel** setzt das Ergebnis auf „neutral“, schließt das Fenster aber nicht. Schließen geht nur mit dem
Fenster-X. Dabei werden die ursprünglichen Einstellungen des Messdienstes wiederhergestellt.

**Clear Cal.** setzt die Kalibrierung auf „neutral“ zurück und zeigt „Sensor calibration cleared!“.

---

## 2. Algorithmus in Worten (`MyAxis.calibrate(measuresZ, measuresX)`)

Eingang: zwei Listen von Messwerten (ax, ay, az in g), beide **ohne** Transformation aufgenommen (neutrale
Achsen, siehe 5.).

**Schritt 0: Zusammenführen.** Beide Listen werden zu einer verbunden und nach `measuredAt` sortiert.
`measuredAt` ist die Zeit seit Beginn der jeweiligen Aufnahme in ns. Beide Aufnahmen beginnen also bei 0 (siehe 7.1).

**Schritt 1: Hochachse aus dem Stillhalten.**
- Vorläufiger Schwerkraftvektor g = Mittelwert der ersten 5 Messwerte (`MIN_Z_SAMPLES`).
- Ab Messwert 6: Für jeden Wert wird die Abweichung vom aktuellen Mittel berechnet,
  |a − g| = √((ax−gx)² + (ay−gy)² + (az−gz)²).
  - Liegt sie **über 0,1 g** (`MOVEMENT_THRESHOLD`), ist hier der **Bewegungsbeginn**. Die Suche endet.
  - Sonst zählt der Wert als „still“ und wird in den Mittelwert aufgenommen (laufendes Mittel über alle stillen
    Werte).
- Endgültiger Schwerkraftvektor g = (gx, gy, gz) = Mittel aller stillen Werte. Betrag |g|.
- **Z' = g / |g|** (Einheitsvektor). Ein ruhender Beschleunigungssensor misst +1 g nach **oben** (Gegenkraft
  zur Schwerkraft). Z' zeigt also nach oben, obwohl der Kommentar „gravity direction“ sagt.

**Schritt 2: Bewegungsrichtung aus der kurzen Bewegung.**
- Für jeden Messwert ab Bewegungsbeginn bis zum Ende:
  - dynamischer Anteil d = a − g
  - Anteil entlang Z' entfernen: o = d − (d·Z')·Z' (nur der waagrechte Anteil bleibt)
- Es zählt der **eine Messwert mit dem größten |o|**. Es gibt keine Mittelung und keine Glättung.
- **X' = o / |o|** dieses Werts.

**Schritt 3: Seitenachse.**
- **Y' = Z' × X'**, danach normiert. Weil X' senkrecht auf Z' steht, ist |Y'| = 1. Das Normieren ändert nur
  Rundungsfehler.
- Ergebnis: rechtshändiges System X' (Bewegung), Y' (seitlich; bei X' = vorne und Z' = oben zeigt Y' nach
  **links**), Z' (oben).

**Schwerkraft:**
- X' und Y' stehen senkrecht auf der Schwerkraft. Bei unveränderter Lage des Sensors sind sie daher
  schwerkraftfrei (in Ruhe ≈ 0).
- Auf Z' wird |g| aus der Kalibrierung abgezogen (`myZ`). In Ruhe ist das ≈ 0.
- Kippt der Sensor nach der Kalibrierung, wird nicht nachgeführt. Dann gelangt Schwerkraft in X'/Y'/Z'.

---

## 3. Konstanten und Schwellen

| Name | Wert | Einheit / Art | Verwendung |
|---|---|---|---|
| `MOVEMENT_THRESHOLD` | 0,1 | g, Betrag eines Vektors (Messwert) | Bewegungsbeginn: \|a − g\| > 0,1 g. Mindeststärke der Bewegung: \|o\| ≥ 0,1 g |
| `MIN_Z_SAMPLES` | 5 | Anzahl Messwerte | Erstes Schwerkraftmittel. Mindestlänge der Reihe = 5 + 1 = 6 |
| `MIN_X_SAMPLES` | 5 | Anzahl Messwerte | nur für `MIN_X_SECONDS`, sonst **nirgends verwendet** |
| `TYPICAL_SAMPLING_RATE_HZ` | 10 | Hz (Annahme, nicht gemessen) | Umrechnung Anzahl → Sekunden |
| `MIN_Z_SECONDS` | 5 / 10 = 0,5 | s (abgeleitet) | nur Anzeige: `round(0,5 × 6)` = **3 s** im Dialog |
| `MIN_X_SECONDS` | 0,5 | s (abgeleitet) | nicht verwendet |
| Mindestbetrag Schwerkraft | 0,5 | g | \|g\| < 0,5 → Fehler |
| `SENSOR_ACCELERATION_RANGE_G` (`ReaderAbstract`) | 16 | g | Rohwert → g: `int16 / 32768 × 16` |

Alle Prüfungen arbeiten mit **Anzahl Messwerten**, keine mit Zeit. Die 3 s im Dialog sind nur ein Hinweis. Den
Faktor 6 erklärt der Code nicht. Die Programmlogik verlangt rechnerisch nur 5 stille Werte (0,5 s bei 10 Hz).

---

## 4. Prüfungen und Ablehnungsgründe

In `MyAxis.calibrate` (als `AccException`, Text erscheint im Fehlerdialog):

| Bedingung | Meldung |
|---|---|
| Reihe (Z + X zusammen) < 6 Werte | „Calibration series too short! Need at least 6 samples.“ |
| Kein Wert mit \|a − g\| > 0,1 g | „No movement detected in calibration series! Please move the sensor briefly in the desired X direction.“ |
| Bewegungsbeginn < 5 | „Still phase too short! Hold the sensor still for at least 5 samples before moving.“ (**kann nie eintreten**: die Suche beginnt erst bei Index 5) |
| \|g\| < 0,5 g | „Gravity magnitude too low (x.xxx g). Sensor defective (or in free fall ... or testing on the moon)?“ |
| größtes \|o\| < 0,1 g | „Calibration movement too weak or too parallel to gravity! Please move horizontally (orthogonal to gravity).“ |

In `CalibrationC`:
- Aufnahme ergibt keine Werte → Fehlerdialog „No measures recorded.“ (aus dem Erfolgs-Handler des Dienstes).
  Der Ablauf läuft trotzdem weiter.
- Aufnahme schlägt fehl (z. B. Lesefehler) → Fehlerdialog mit der Meldung. Die Reihe ist dann `null`, danach
  folgt eine `NullPointerException` (siehe 7.4).

Es gibt **keine** Prüfung auf „zu viel Bewegung beim Stillhalten“. Eine Bewegung im Stillhalten wird als
Bewegungsbeginn gewertet, nicht abgelehnt. Es gibt auch keine Prüfung auf Streuung/Rauschen, auf |g| zu groß
(z. B. ≫ 1 g) oder auf eine Mindestdauer der Bewegung.

---

## 5. Speicherung und Anwendung bei der Messung

**Speicherung:** nur im Arbeitsspeicher. Das Feld `axisTransform` in `AccelerateC` startet mit
`MyAxis.identity()`. Kein Schreiben in die Datenbank oder in eine Datei, nichts am `Series`-Objekt. Nach einem
Neustart des Programms ist die Kalibrierung weg.

Die beiden Kalibrier-Aufnahmen laufen mit `MyAxis.identity()`, also mit Rohachsen. Sie werden nicht in der
Datenbank gespeichert. Danach stellt `CalibrationC` die vorherige Konfiguration des Messdienstes wieder her.

**Anwendung:**
- Bei jeder Messung (`AccelerateC.startStop`) wird `axisTransform` an den Messdienst gegeben. `ReaderAbstract`
  wendet es auf **jeden** Rohwert an, bevor der `Measure` angelegt wird:
  ```
  raw = int16 / 32768 × 16          (g, für ax, ay, az)
  Measure.ax = X'·raw = X'x·ax + X'y·ay + X'z·az
  Measure.ay = Y'·raw
  Measure.az = Z'·raw − |g|
  ```
  Die Matrix R hat als Zeilen X', Y', Z'. Es gilt a' = R · a_roh − (0, 0, |g|).
- Die Kalibrier-Offsets (gx, gy, gz) werden gespeichert, aber **nicht** bei der Messung abgezogen. Sie wirken nur
  indirekt über Z' und |g|.
- In der Datenbank stehen danach nur die transformierten Werte. Die Rohwerte und die verwendete Kalibrierung
  werden nicht gespeichert. Ob eine Reihe kalibriert war, lässt sich später nicht feststellen.
- Neutrale Kalibrierung `identity()`: X' = (1,0,0), Y' = (0,1,0), Z' = (0,0,1), |g| = 0. Die Werte gehen also
  unverändert durch, az enthält die Schwerkraft (≈ +1 g bei flach liegendem Sensor).

Weitere Methoden in `MyAxis`: `myZWithG` (ohne Abzug), `myResDyn` = √(X'² + Y'² + (Z' − |g|)²),
`getRotationMatrix`, Getter für g. Außerhalb von `MyAxis` werden sie nicht benutzt. Die Klassenbeschreibung
nennt `myZClean` und `calibrate(series)` mit einem Parameter. Die gibt es so nicht mehr (Doku veraltet).

---

## 6. Vorhandene Tests

Keine. `src/test/java` ist leer. Weder `MyAxis` noch `CalibrationC` haben Tests.

---

## 7. Auffälligkeiten und mögliche Schwächen

1. **Zeitachsen werden vermischt.** Beide Aufnahmen zählen `measuredAt` ab 0. Beim Sortieren werden Still- und
   Bewegungswerte daher nach ihrer Zeit **seit Aufnahmebeginn** verzahnt, nicht hintereinandergereiht. Das erste
   Schwerkraftmittel besteht etwa aus den ersten ~0,25 s beider Aufnahmen. Der Bewegungsbeginn ist meist der
   erste bewegte Wert der X-Aufnahme. Stillwerte der Z-Aufnahme nach diesem Zeitpunkt fließen nicht mehr in g
   ein. Es funktioniert, solange der Anwender am Anfang der X-Aufnahme noch kurz stillhält. Die Z-Aufnahme bringt
   aber wenig: Eine lange Stillphase verbessert g nicht.
2. **X' aus einem einzigen Spitzenwert.** Der stärkste Einzelwert bestimmt die Richtung. Ist das Abbremsen am
   Ende stärker als das Anfahren, zeigt X' **rückwärts** (Vorzeichen falsch). Ein Ausreißer oder Stoß bestimmt
   die Richtung allein. Keine Mittelung über die Beschleunigungsphase.
3. **Kein echter Ruhetest.** Die Prüfung „Still phase too short“ ist toter Code. Bewegung während des
   Stillhaltens führt nicht zu einer Ablehnung. Die Bewegungserkennung beginnt dann früher, im schlimmsten Fall
   mit einem verfälschten g aus nur 5 Werten. Streuung wird nicht geprüft.
4. **Fehlerbehandlung im Dialog.**
   - „Ok, sensor calibrated!“ erscheint vor der Berechnung, also auch, wenn sie danach scheitert.
   - Die Ergebnisse der Aufnahmen kommen asynchron über `onSucceeded`. Der Ablauf verlässt sich darauf, dass sie
     während des nächsten Dialogs eintreffen. Drückt der Anwender schnell OK, oder ist die Aufnahme beim
     `restart()` noch nicht fertig (`restart` bricht eine laufende Aufgabe ab, dann kommt kein `onSucceeded`),
     kann die Reihe veraltet oder `null` sein.
   - Ist eine Reihe `null` (Aufnahme fehlgeschlagen), kommt eine `NullPointerException`. Gefangen wird nur
     `AccException`.
   - „No measures recorded.“ bricht den Ablauf nicht ab.
5. **Cancel** schließt das Fenster nicht. Die Felder `tfThreashold`, `tfMinDistanceSeconds`, `tfSmoothingWindow`
   und `cbUseAsExerciseDefaults` sind deklariert, stehen aber nicht in der FXML-Datei (Überbleibsel, immer
   `null`).
6. **Texte.**
   - Der Dialog „x-calibration is running“ trägt die Überschrift „Calibrate Z-Direction“.
   - Die angezeigten 3 s passen nicht zu den 5 Werten im Code (Faktor 6 ohne Erklärung).
   - Der Dialog sagt „z-direction“ und „x-direction“, gemeint sind Hochachse und Bewegungsrichtung, nicht die
     Sensorachsen z/x.
7. **Abtastrate angenommen.** 10 Hz sind fest eingetragen (`TYPICAL_SAMPLING_RATE_HZ`). Sie werden nur für die
   Anzeige verwendet. Bei anderer Rate stimmen Sekunden und Werte nicht überein.
8. **Keine Speicherung** der Kalibrierung und keine Kennzeichnung kalibrierter Reihen (siehe 5.). Die Offsets
   gx/gy/gz bleiben ungenutzt.
9. **Keine Lagenachführung.** Ändert sich die Lage des Sensors am Körper nach der Kalibrierung (z. B. Neigung
   beim Sprint), gelangt Schwerkraft in X'/Z'. Das ist Prinzip der Methode, nicht Fehler. Für die Android-Umsetzung
   ist es aber zu bedenken.
10. **Randnotiz `Measure`:** Die Plausibilitätsprüfung meldet „lower than 15 m/s2“, die Werte sind aber in g.
    Nebenbefund, betrifft die Kalibrierung nicht direkt.

---

## 8. Was angesehen und was weggelassen wurde

**Angesehen (vollständig gelesen):** `MyAxis.java`, `CalibrationC.java`, `calibrationV.fxml`,
`TheMainCalibration.java`, `MeasurementService.java`, `ReaderAbstract.java`.
**Teilweise:** `AccelerateC.java` (Knöpfe, `calibrateSensor`, `clearCalibration`, `startStop`),
`accelerateV.fxml` (Bereich „Sensor“), `Measure.java` (Felder, Konstruktor, Plausibilitätsprüfung),
`Series.java` (ob Kalibrierung gespeichert wird: nein), `ReaderFake.java` (ignoriert die Transformation).
Suche nach `calibrat`, `MyAxis`, `axisTransform`, `myX/myY/myZ` im ganzen `src`. Git-Log des Desktop-Repos.

**Bewusst weggelassen:**
- `ReaderWt901Ble`, `ReaderBwt61cl` und die C#-Bridge: Übertragung und Frame-Format, schon Thema von Story 40
- Diagramme, Spitzenerkennung, Glättung und Datenbank-Fassaden in `AccelerateC`: nutzen nur die transformierten
  Werte, keine Kalibrierlogik
- `TheMainBleBridgeTestMeasurement`: ruft nur `identity()` auf

Keine Datei im Desktop-Repo wurde geändert. Alle Zugriffe waren lesend (Read, Grep, `git log`, `git show --stat`).
