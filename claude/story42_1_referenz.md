# Story 42 – Referenzauszug: Messung Start/Stopp und Beschleunigungsverlauf (Desktop)

Quelle: Desktop-Repo `S:\accelerate\0pgm\src\accelerate` (Java 8, JavaFX, eingefroren, nur gelesen), Stand
Commit `52bdabf 39 (clean)`. Alles stammt aus dem Code, es gibt keine Story-Unterlagen dazu im Repo.

Beteiligte Dateien:
- `viewController/AccelerateC.java`, `resources/fxml/accelerateV.fxml`: Hauptfenster, Start/Stopp, Diagramm
- `resources/fxml/chartstyle.css`: Farben, Peak-Markierung
- `business/measurement/MeasurementService.java`, `ReaderAbstract.java`, `ReaderFake.java`: Aufnahme
- `business/peakdetection/PeakDetectionService.java`, `PeakDetectionConfig.java`,
  `viewController/PeakDetectionConfigC.java`, `peakdetectionconfigV.fxml`: Glättung und Spitzen
- `model/Series.java`, `model/Measure.java`, `facade/BaseFacade.java`: Speicherung

---

## 1. Ablauf aus Sicht des Anwenders

Hauptfenster „ALCelerate“, von oben nach unten:
- Menü (Administration: Athlete, Exercise; Analysis: Peaks)
- Auswahl Athlete / Exercise / Series mit Knöpfen Edit, Show, Delete, Vergleichsreihe + Compare
- Diagramm
- Checkboxen ax / ay / az / aRes
- Knopfgruppen „Sensor“ (Find, Calibrate, Clear Cal.), „Measurement“ (Start/Stop, Discard), „Peaks“ (Peaks),
  „Clear“ (Measure, All)

**Vor dem Start:**
- Athlete und Exercise wählen. Beim Wählen der Exercise wird die Kombination Athlet/Übung sofort in der
  Datenbank angelegt.
- „Start“ ist nur aktiv, wenn Athlete und Exercise gewählt sind **und keine Series ausgewählt** ist. Nach einer
  Messung muss man deshalb erst „Clear → Measure“ drücken.
- „Find“ (Sensor koppeln) ist optional. `record()` öffnet den Sensor selbst, wenn er noch nicht offen ist.

**Start:**
- Diagramm leeren, neue Kurven anlegen
- Zeitachse fest auf 0–5 s
- Knopf wird zu „Stop“
- Über dem Diagramm dreht sich ein Fortschritts-Kreis (`ProgressIndicator`), solange die Aufnahme läuft

**Während der Messung:**
- Jeder Messwert wird sofort als Punkt an die Kurven angehängt (live).
- Die Zeitachse wächst mit: Obergrenze = max(bisher, t + 1 s).
- Die Checkboxen blenden Kurven ein und aus. Die y-Achse passt sich bei jedem Messwert an (siehe 2).
- Sonst gibt es keine Anzeige: keine Zahlenwerte, keine Dauer, keine Rate.

**Stop:**
- „Stop“ beendet die Leseschleife.
- Danach ist der Service fertig (`onSucceeded`):
  - **Keine Messwerte** → Fehlerdialog „Keine Messdaten empfangen! Zu kurz? Standby?“
  - Sonst wird die Reihe mit allen Messwerten **sofort in der Datenbank gespeichert**, in der Series-Auswahl
    ergänzt und ausgewählt.
  - Die Zeitachse geht auf automatisch, „Discard“ wird aktiv.
- Das Diagramm wird nicht neu gezeichnet. Es bleibt die live gezeichnete Kurve.

**Ende ohne Stop:**
- Es gibt **keine maximale Dauer** und kein automatisches Ende nach Zeit.
- Die Aufnahme endet auch:
  - bei Ende des Datenstroms (Sensor/Bridge getrennt): bisherige Daten werden verwendet, wie bei Stop
  - nach 5 kaputten Frames in Folge
  - bei einem Lesefehler: Fehlerdialog, Reihe verworfen

**Danach:**
- **Discard:** löscht die eben gespeicherte Reihe aus der Datenbank und leert das Diagramm.
- **Clear → Measure:** hebt die Series-Auswahl auf und leert das Diagramm. Die Daten bleiben gespeichert.
- **Clear → All:** setzt zusätzlich Athlete und Exercise zurück.
- **Show / Delete:** gespeicherte Reihe anzeigen bzw. löschen.
- **Compare:** eine zweite Reihe derselben Athlet/Übung blass darüberlegen.
- **Peaks:** Spitzenerkennung, siehe 4.

## 2. Diagramm

JavaFX `LineChart<Number, Number>`, mindestens 600 × 400 px, **Legende ausgeblendet**
(`legendVisible="false"`).

| Kurve | Wert | Farbe | Vergleichsreihe |
|---|---|---|---|
| ax | `Measure.ax` | rot | #FF9999 |
| ay | `Measure.ay` | grün | #99CC99 |
| az | `Measure.az` | blau | #9999FF |
| aRes | √(ax² + ay² + az²) | schwarz | #999999 |
| Peaks | geglätteter Wert an der Spitze | Linie unsichtbar, orangefarbenes Dreieck #FF8C00 (Hover #CC6600) mit Tooltip „Peak / Smoothed: x.xx g / Time: x.xx s“ | #FFCCAA |

**Kurven und Darstellung:**
- Datenpunkt-Symbole sind per CSS ausgeblendet, nur Linien. Ausnahme: Peak-Markierungen.
- Die **Farben der Checkbox-Texte** ersetzen die Legende (ax rot, ay grün, az blau, aRes schwarz).
- Werte sind die bei der Aufnahme bereits **umgerechneten** Werte (Kalibrierung `MyAxis`, siehe Story 41).
  Ohne Kalibrierung sind es Rohwerte, mit az ≈ +1 g.
- **Ungeglättet.** Die Glättung wird nicht als Kurve gezeigt (siehe 3).
- **Sichtbar beim Start:** nur aRes. `init()` setzt ax/ay/az auf aus, aRes auf an. In der FXML stehen alle auf
  `selected="true"`, das wird überschrieben.

**Achsen:**
- x: Beschriftung „time [s]“
- y: Beschriftung „ax, ay, az [g]“. Gilt auch für aRes.

**Zeitachse:**
- `t = Measure.measuredAt / 1e9` in s.
- `measuredAt = System.nanoTime() − startTime`, genommen in dem Moment, in dem der PC den Frame aus dem Strom
  liest (beim WT901 nach dem Umweg über die C#-Bridge und TCP).
- Startpunkt 0 = Beginn von `record()`, nach dem Öffnen des Sensors und dem Leeren alter Daten (`drain()`).
  Nicht der erste Messwert.
- Kein Sensor-Zeitstempel.

**Skalierung:**
- **x live:** fest, untere Grenze 0, obere Grenze startet bei 5 s und wird je Messwert auf max(obere, t + 1 s)
  erhöht.
- **x nach Stop und bei Show/Compare:** automatisch.
- **y:** `updateYAxisRange()` bei jeder Sichtbarkeitsänderung, live also bei jedem Messwert:
  - Minimum und Maximum über alle **sichtbaren** Kurven (Haupt- und Vergleichsreihe)
  - dazu 10 % Rand
  - ist der Bereich kleiner als 2,0 g, wird er symmetrisch auf 2,0 g erweitert
  - ohne sichtbare Daten: automatisch
- **Zoom/Verschieben:** keines.

## 3. Glättung

- **Nur in der Spitzenerkennung**, nicht in der Anzeige. Angezeigt wird nur der geglättete Wert an der
  Peak-Markierung (y-Position und Tooltip). Gespeichert wird er als `Measure.peakSmoothed`.
- **Verfahren:** zentrierter gleitender Mittelwert über `smoothWin_no` Messwerte, also **Anzahl, nicht Zeit**.
  - Fenster ungerade (gerade Eingaben werden +1).
  - Am Rand wird das Fenster kürzer (nur vorhandene Werte).
  - Geglättet wird genau eine gewählte Größe: ax, ay, az oder aRes. Genau eine Checkbox muss an sein.

## 4. Spitzenerkennung (nur zum Einordnen, nicht Teil von Story 42)

**Bedienung:**
- Knopf „Peaks“ ist aktiv, wenn eine Series ausgewählt ist.
- Genau eine der Checkboxen ax/ay/az/aRes muss an sein, sonst „Pls choose exactly one of ax, ay, az or aRes!“.
- Dialog „Peak Detection Parms“:
  - Threshold [g], Min. Distance [s], Smoothing Window [pt]
  - „Use as Exercise Defaults“
  - Knöpfe Cancel / Go

**Verfahren:**
1. Messwerte nach Zeit sortieren und glätten (3).
2. Rate schätzen aus den ersten 100 Abständen.
3. Mindestabstand in Werten = Min. Distance × Rate.
4. Spitze = lokales Maximum der geglätteten Werte (größer als beide Nachbarn), ≥ Threshold, mit Abstand zur
   letzten Spitze ≥ Mindestabstand.

**Ergebnis:**
- `Measure.peak = true`, `peakSmoothed` gesetzt, Reihe gespeichert, Diagramm mit Dreiecken neu gezeichnet.
- Keine Spitze → „No peaks found!“.

**Startwerte:**
- Im Dialog die Werte der Übung (`Exercise.pdThreshold_g`, `pdMinDist_s`, `pdSmoothWin_no`). Leere Felder →
  „All values must must be set!“.
- Der Default-Konstruktor (10,0 g, 0,2 s, 7 Werte) wird im Dialog nicht verwendet.

**Auswertung über Reihen:** Menü Analysis → Peaks (`AnalyseC`, Tabelle u. a. `peakMax`, Liste der Spitzen).

## 5. Was mit der Messung danach passiert

**Speichern:**
- Automatisch bei Stop: `SeriesFacade.save(series)`, die Messwerte über Cascade. Datenbank HSQLDB (Datei,
  `accelerate.properties`).
- `Series.startedAt = LocalDateTime.now()` beim Anlegen in `record()`. Das ist auch der Name in der Auswahl:
  `yyyy-MM-dd HH:mm:ss`.
- Gespeichert je Messwert: `measuredAt` (ns ab Aufnahmebeginn), ax, ay, az (umgerechnet), `peak`,
  `peakSmoothed`. Nicht gespeichert: Rohwerte, Kalibrierung, Rate, Sensor-Zeit.

**Verwerfen:**
- „Discard“ (nur direkt nach einer Messung) löscht die Reihe.
- „Delete“ löscht die ausgewählte gespeicherte Reihe.
- Es gibt keine Rückfrage.

**Reihen-Struktur:** Athlete → AthleteExercise → Series (viele) → Measure (viele).

## 6. Konstanten

| Wert | Einheit / Art | Wo | Bedeutung |
|---|---|---|---|
| 5 | s | `AccelerateC.startStop` | Anfangsbereich der Zeitachse live |
| 1 | s | `liveaddMeasureToBaseChart` | Vorlauf der Zeitachse über dem letzten Messwert |
| 10 % | Anteil | `updateYAxisRange` | Rand oben/unten |
| 2,0 | g | `updateYAxisRange` | Mindestbereich der y-Achse |
| 1e9 | ns → s | Diagramm | Zeitumrechnung |
| 600 × 400 | px | FXML | Mindestgröße Diagramm |
| 16 | g | `ReaderAbstract` | Messbereich: Rohwert / 32768 × 16 |
| 11 | Byte | `ReaderAbstract` | gelesene Frame-Länge ab 0x55 |
| 5 | Frames in Folge | `ReaderAbstract` | kaputte Frames bis zum Abbruch der Aufnahme |
| 100 | ms | `ReaderFake` | Takt der Simulation (Zufallswerte 0…1 g) |
| 10,0 / 0,2 / 7 | g / s / Werte | `PeakDetectionConfig()` | Default-Parameter Spitzen (im Dialog ungenutzt) |
| 100 | Hz | `PeakDetectionService` | Ersatz-Rate bei weniger als 2 Messwerten |
| 100 | Abstände | `PeakDetectionService` | Grundlage der Raten-Schätzung |
| 15 | „m/s²“ laut Text, Werte sind g | `Measure.fillAndKill` | Plausibilitätsgrenze je Achse und aRes |
| 1705881600000 … 2337004800000 | ms Epoch | `Measure.fillAndKill` | erlaubter Bereich für `measuredAt` |
| `yyyy-MM-dd HH:mm:ss` | Format | `Series` | Name der Reihe |

**Nicht vorhanden:** maximale Messdauer, Mindestdauer, Mindestanzahl Messwerte (außer „mindestens einer“).

## 7. Auffälligkeiten und Schwächen

1. **Live-Zeichnen wird mit der Dauer immer langsamer.**
   - Je Messwert: ein `Platform.runLater`.
   - Dazu viermal `toggleSeriesVisible`, das jedes Mal **alle** Punkte der Kurve durchläuft und danach
     `updateYAxisRange` aufruft, das wieder alle Punkte aller Kurven durchläuft.
   - Der Aufwand wächst quadratisch mit der Messdauer.
2. **Zeit = Empfangszeit am PC** (nach Bridge und TCP), nicht Sensorzeit. Die Abstände schwanken (vgl.
   Story 40: 29–151 ms am Handy).
3. **Keine Höchstdauer, kein automatisches Ende.** Speicher und Diagramm wachsen unbegrenzt.
4. **Start gesperrt, solange eine Reihe ausgewählt ist.** Nach jeder Messung zuerst „Clear → Measure“.
5. **Leere Messung:** `SeriesFacade.delete(series)` wird auf eine nie gespeicherte (oder `null`) Reihe
   aufgerufen.
6. **y-Achse:** Das Maximum startet mit `Double.MIN_VALUE` (kleinste **positive** Zahl, nicht die negativste).
   Sind alle sichtbaren Werte negativ, bleibt das Maximum ≈ 0.
7. **Namen und Kommentare vertauscht:**
   - `seriesAz.setName("a")` überschreibt „az“, aRes hat keinen Namen. Ohne Wirkung, weil die Legende aus ist.
   - CSS-Kommentar „az“ bei `series3`, das ist aber aRes.
8. **Plausibilitätsprüfung praktisch tot und widersprüchlich.**
   - `Measure.fillAndKill` läuft beim Speichern über Cascade nicht.
   - Sie würde relative ns-Zeiten als ungültig ablehnen (verlangt Epoch-ms).
   - Text „15 m/s2“, die Werte sind aber g.
9. **Spitzen:**
   - Das Glättungsfenster ist eine Anzahl Werte (hängt von der Rate ab), der Mindestabstand dagegen in s.
   - Default 10 g ist für kalibrierte Werte ohne Schwerkraft sehr hoch.
   - Die Ergebnisliste `peaks` ist `static` und wird nicht zurückgesetzt. Nach „Cancel“ bzw. Schließen des
     Dialogs liefert sie das Ergebnis des letzten Laufs.
   - „Cancel“ setzt nur die Felder zurück und schließt den Dialog nicht.
   - Default-Konstruktor-Kommentar „m/s²“ statt g.
10. **Gespeicherte Werte sind bereits umgerechnet.** Ob und wie kalibriert war, ist später nicht erkennbar
    (siehe Story 41).
11. **Nach Stop kein Neuzeichnen aus den gespeicherten Daten.** Die Live-Kurve bleibt stehen. Nur die x-Achse
    wechselt auf automatisch.

---

## 8. Was angesehen und was weggelassen wurde

**Vollständig gelesen:**
- `AccelerateC.java`, `accelerateV.fxml`, `chartstyle.css`
- `PeakDetectionService.java`, `PeakDetectionConfig.java`, `PeakDetectionConfigC.java`,
  `peakdetectionconfigV.fxml`
- `MeasurementService.java`, `ReaderAbstract.java` (bei Story 41)
- `accelerate.properties`

**Teilweise gelesen:**
- `ReaderFake.java` (`record`)
- `Series.java` (Felder, Name, Cascade)
- `Measure.java` (Felder, `fillAndKill`)
- `BaseFacade.save`
- `Exercise.java` (Peak-Felder)
- `AnalyseC.java` (nur Spalten zu Peaks)

**Bewusst weggelassen:**
- `ReaderWt901Ble`, `ReaderBwt61cl`, `LengthPrefixedTcpInputStream`, C#-Bridge: Übertragung und Frame-Format,
  Thema von Story 40
- Kalibrierung (`MyAxis`, `CalibrationC`): Story 41
- Stammdaten-Dialoge (`AthleteC`, `ExerciseC`), Datenbank-Fassaden im Detail, `Jpa`
- Analyse-Fenster (`AnalyseC`, `analyseV.fxml`) über die Peak-Spalten hinaus
- Formatierungs-Helfer unter `viewController/util`
- Startklassen `TheMain*`

Keine Datei im Desktop-Repo wurde geändert. Alle Zugriffe waren lesend (Read, Grep, `cat`/`sed`/`find` in der
Shell).
