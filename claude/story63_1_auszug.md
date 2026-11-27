# Story 63 – Auszug 1: Werte an einer Stelle der Kurve ablesen

Stand 26.11.2026 · main, Version 59 · nur gelesen, kein Code geändert

Ziel (Backlog 63): Nach dem Stopp an einer beliebigen Stelle der Kurve die genauen Werte ablesen. Tippen blendet
eine senkrechte Linie ein, die Werte der Kurven an dieser Stelle werden angezeigt, die Linie lässt sich
verschieben, Tippen daneben blendet sie aus. Für Default, Hanteltraining und Reaktivsprung.

## 1. Diagramm-Komponenten

| Datei | Inhalt |
|---|---|
| `chart/AccelChart.kt` | `@Composable AccelChart(recording, version, visible, viewport, yRange, yTitle, xTitle, gesturesEnabled, onZoom, onPan, onReset, modifier, hints)`: ein `Canvas`, zeichnet alles selbst. Dazu `class HintLine(curve, points)` (Story 53, Nachtrag 5) |
| `chart/Decimator.kt` | `Decimator.points(n, rateHz, value, start, end, widthPx)` → `PlotPoints(times, values)`: Ausdünnung je Pixelspalte |
| `chart/TimeViewport.kt` | `data class TimeViewport(start, end)`: sichtbarer Zeitbereich; `zoom`, `pan`, `live`, `full`; `MIN_VIEW_SPAN_S = 0.2` |
| `chart/YAxis.kt` | `YRange(min, max)`, `YAxis.grow/recompute/forData`: 10 % Rand, mindestens Spanne 2 |
| `chart/NiceTicks.kt` | Teilstriche und Nachkommastellen der Achsbeschriftung |
| `chart/DrawTiming.kt` | Zeichenzeit je Bild, Zusammenfassung im Log beim Stopp (Story 47) |

Aufruf in `SensorScreen.kt` (`SensorScreen`, Zweig `View.DEFAULT, View.BARBELL, View.JUMP`): Diagramm links in
einer `Column` unter dem `Header`, `fillMaxSize`, Innenabstand 8/4/8/8 dp. Rohwerte zeigen kein Diagramm.

Zeichnen (`AccelChart`, alles in einem `Canvas`, Reihenfolge):
1. Ränder (dp): links 44 (y-Beschriftung), rechts 8, oben 8, unten 20 (x-Beschriftung). Zeichenfläche
   `left … right`, `top … bottom`.
2. y-Raster: `NiceTicks.ticks(yRange, 6)`, Linie `ChartGrid`, bei Wert 0 `ChartZeroLine` (= Nulllinie, keine eigene
   Funktion), Beschriftung links mit `NiceTicks.decimals` Nachkommastellen, deutsches Komma.
3. x-Raster: Anzahl aus Breite / 70 dp, gleiche Logik.
4. Achsen (linke und untere Linie), Achsentitel: y oben links in der Fläche („a [g]“, „v [m/s]“, „s [cm]“),
   x unten rechts („t [s]“).
5. Kurven: für jede Kurve der Aufnahme, die in `visible` ist: `Decimator.points(…)`, `Path` mit `lineTo`, Farbe
   `curve.color()`, Strich 1,5 dp, beschnitten auf die Zeichenfläche (`clipRect`).
6. Andeutungslinien (`hints`): wie Kurven, aber aus fertigen Punkten (t, Wert), Farbe der Kurve mit 40 %
   Deckkraft. Heute nur die Down-Phase in Reaktivsprung (aus `JumpDetector.dropPhase(landing1S)`, in
   `SensorScreen` je Sprung erzeugt).

Umrechnung (lokale Funktionen im `Canvas`):
- `xOf(t) = left + (t − vp.start) / vp.span · plotW`
- `yOf(v) = bottom − (v − yRange.min) / (yRange.max − yRange.min) · plotH`
- Umkehrung x → t gibt es schon in der Zoom-Geste: `vp.start + (x − left) / plotW · vp.span` (auf 0…1
  begrenzt). Für y → Wert gibt es keine Umkehrung (wird für die Linie nicht gebraucht).
- Zeit eines Werts: Index i → `i / rate`, `rate = recording.rateHz()` (aus den Empfangszeiten).

Ausdünnung (`Decimator`):
- Nur Werte im sichtbaren Bereich (plus je einer daneben). Sind es höchstens so viele wie Pixelspalten, werden alle
  gezeichnet. Sonst liefert jede Spalte ihren kleinsten und größten Wert (in Zeitreihenfolge), Spitzen bleiben
  sichtbar.
- Für die Linie heißt das: Eine Pixelspalte hat bei vielen Werten **keinen einzelnen Wert**, sondern einen Bereich
  min…max. Der abgelesene Wert sollte deshalb nicht aus `PlotPoints` kommen, sondern aus der Aufnahme am Index
  `round(t · rate)` (genauer Abtastwert). Der Decimator braucht dafür keine Änderung.
- Größenordnung S20 quer: Zeichenfläche ≈ 1550 px breit (2400 px − 200 dp rechte Spalte − Ränder, Dichte ≈ 2,8).
  60 s bei 200 Hz = 12 000 Werte → ≈ 8 Werte (≈ 40 ms) je Pixel; ein Finger (≈ 48 dp ≈ 135 px) deckt dann ≈ 5 s ab.
  Genaues Ablesen geht also nur mit Zoom oder durch Feinverschieben der Linie. Bei der kleinsten Spanne (0,2 s =
  40 Werte) liegen ≈ 39 px zwischen zwei Werten.

## 2. Gesten heute

- Ort: nur in `AccelChart`, `Modifier.pointerInput` auf dem `Canvas`:
  - `detectTransformGestures { centroid, pan, zoom, _ -> … }`: Zwei Finger = Zoom in der Zeit (um den
    Mittelpunkt), ein Finger = Verschieben in der Zeit (`pan.x`). Rückmeldung `onZoom(faktor, fokus_s)`,
    `onPan(delta_s)`.
  - `detectTapGestures(onDoubleTap = { onReset() })`: Doppeltipp = ganze Messung.
  - Ausgewertet in `SensorViewModel.zoom/pan/resetView` → neuer `ui.viewport`, `chartVersion + 1`.
- Gesperrt: `gesturesEnabled = !ui.measuring && recording?.durationS() != null` (SensorScreen); ohne Freigabe hat
  der `Canvas` gar keinen `pointerInput`. Zusätzlich lehnt das ViewModel ab (`stoppedDuration()` = null während der
  Messung). Während der Messung läuft die Ansicht mit (`TimeViewport.live`: 0 … max(5 s, letzte Zeit + 1 s)).
- Nach dem Stopp und nach dem Wiederherstellen: ganze Messung (`TimeViewport.full`), Gesten frei.
- Es gibt **keinen einfachen Tipp-Handler** im Diagramm. Tipp-Handler gibt es nur außerhalb: Logo (`InfoTooltip`)
  und Meldezeile (`CutText`, Tooltip nur wenn der Text abgeschnitten ist), beide im `Header` über dem Diagramm,
  beide mit `detectTapGestures(onTap, onLongPress)` und einem `Popup` (schließt beim Tippen daneben). Kein Konflikt
  mit dem Diagramm, weil getrennte Flächen.
- Kollisionen:
  - **Ziehen**: Ein Finger verschiebt heute die Zeitachse. Das Verschieben der Linie braucht dieselbe Geste.
    Unterscheidung nötig, z. B. Ziehen, das nahe an der Linie beginnt = Linie verschieben, sonst Zeitachse; oder
    Linie nur per langem Druck/Tippen setzen. Entscheidung für den Design-Chat.
  - **Tippen**: Kommt ein `onTap` zu `detectTapGestures` mit `onDoubleTap` dazu, meldet Compose den einfachen Tipp
    erst nach der Doppeltipp-Wartezeit (≈ 300 ms). Doppeltipp = ganze Messung würde zuerst auch als „Tippen“
    gelten, wenn man das nicht abfängt.
  - **Zwei Finger** (Zoom) kollidieren nicht mit Tippen.
  - „Tippen daneben blendet aus“: „daneben“ muss definiert werden (Abstand zur Linie in dp), weil ein Tipp auch eine
    neue Stelle bedeuten kann.

## 3. Zugriff auf die Werte

- `Recording` (`measurement/Recording.kt`): `size`, `value(curve, i)`, `rateHz()`, `durationS()`, `curves`.
  Zeit von Index i = `i / rateHz()`, `rateHz()` = (n − 1) / (letzte − erste Empfangszeit).
  - Nach dem Stopp und nach dem Wiederherstellen ist das genau `t_s` der CSV (`CsvExport`: `i / rate`, 4
    Nachkommastellen).
  - Während der Messung ändert sich `rateHz()` mit jedem Wert (die Linie ist aber nur nach dem Stopp gewünscht).
  - Wert zu einer Zeit t: `i = round(t · rate)`, auf `0 … size − 1` begrenzt, dann `value(curve, i)` – keine
    Interpolation nötig. Eine solche Funktion gibt es noch nicht (wäre reine Logik, testbar).
- Sichtbare Kurven je Profil (`View.chartCurves`, `ui.visible`, nur die der aktuellen Ansicht werden gezeichnet):

| Profil | Kurven im Diagramm | Einheit | Anzeige heute |
|---|---|---|---|
| Default | X, Y, Z, XYZ (`AX, AY, AZ, ARES`), 1–4 sichtbar, Knöpfe | g | y-Achse nach `NiceTicks`; Rohwerte-Ansicht `%+.2f g`; CSV 5 Nachkommastellen |
| Hanteltraining | v (`V`), ein fester Knopf „Z“ | m/s | y-Achse; CSV `v_m/s` |
| Reaktivsprung | s (`S`), fester Knopf „Z“; `AABS` (|a|) aufgezeichnet, aber nicht gezeichnet | cm | Tabelle Höhe 1 Nachkommastelle; Kontakt/Flug in ms ganzzahlig; CSV `s_cm` |

  Einzelwerte einer Kurve an einer Stelle werden heute nirgends angezeigt. Nachkommastellen für das Kästchen sind
  festzulegen (Vorschlag zur Diskussion: g 2, m/s 2, cm 1, t in s 3).
- Farben: `curve.color()` (`ui/theme/Color.kt`), damit ließen sich die Werte im Kästchen den Kurven zuordnen.

## 4. Reaktivsprung: Sprünge im Zustand

- `UiState.jumps: List<JumpDetector.Jump>` (in Reihenfolge), je Sprung `number`, `landing1S`, `takeoffS`,
  `landing2S`, abgeleitet `contactS`, `flightS`, `heightCm`. Nach dem Stopp/Wiederherstellen mit der gemessenen
  Rate neu gerechnet, also auf derselben Zeitachse wie das Diagramm.
- Phase zu einer Zeit t lässt sich einfach bestimmen (Liste durchgehen, höchstens einige Dutzend Sprünge):
  - Down-Phase: `landing1S − sqrt(2·h0/g) ≤ t < landing1S` (nur gezeichnet, Konstante `JUMP_DROP_HEIGHT_CM`)
  - Kontakt: `landing1S ≤ t < takeoffS`
  - Flug: `takeoffS ≤ t ≤ landing2S`
  - sonst kein Sprung.
  Eine solche Funktion gibt es noch nicht; sie gehört als reine Logik zu `JumpDetector` (testbar).
- Der Wert von s in der Down-Phase steht **nicht** in der Aufnahme (dort 0); ein abgelesener Wert dort wäre 0 cm,
  obwohl die helle Linie höher liegt. Entscheidung für den Design-Chat (Down-Phase nur als Phase nennen, keinen
  Wert, oder den gezeichneten Wert).
- Bemerkung: Live werden die Sprünge mit 1/200 s gerechnet, das Diagramm zeichnet mit der laufend gemessenen Rate.
  Die Down-Phase (und alles, was später aus `jumps` gezeichnet wird) kann live daher um einige ms bis
  Zehntelsekunden versetzt liegen; nach dem Stopp stimmt es. Für die Linie (nur nach dem Stopp) ohne Belang.

## 5. Platz für ein Werte-Kästchen

Aufteilung S20 quer: links Diagramm (Rest der Breite), rechts `SideBar` mit fester Breite 200 dp.

- **Im Diagramm** (Overlay im `Canvas` oder als `Box` darüber): am natürlichsten, wie Garmin, nahe an der Linie
  (oben, links oder rechts der Linie, je nach Platz). Verletzt Story 56 nicht (betrifft nur die rechte Spalte).
  Muss y-Titel oben links und Kurven nicht dauerhaft verdecken; Text mit `textMeasurer` wie die Achsbeschriftung
  zeichenbar. Default mit 4 Kurven + Zeit = 5 Zeilen à ≈ 16 sp ≈ 90 dp hoch – passt in die Fläche (≈ 300 dp hoch).
- **Meldezeile** (`Header`, eine Zeile, ≈ 65 Zeichen, abgeschnitten mit „…“): passt für Hanteltraining und
  Reaktivsprung („t 24,121 s · s 0,0 cm · Kontakt Sprung 2“), für Default mit 4 Kurven knapp
  („t 12,345 s · X +0,12 · Y −0,98 · Z +0,05 · XYZ 0,99 g“ ≈ 55 Zeichen). Überschreibt aber die Stopp-Meldung
  bzw. „Letzte Messung …“ und Fehlermeldungen.
- **Rechte Spalte**: Story 56 – die Spalte muss ohne Scrollen passen. Default: Status, Kalibrierstatus, Start/
  Teilen, Kalibrieren, unten Kurvenknöpfe in zwei Reihen – wenig frei. Reaktivsprung: die Sprungtabelle belegt
  den freien Raum (5 Zeilen + Kopf). Hanteltraining: frei. Als einheitlicher Ort für alle drei Profile
  ungeeignet.
- Empfehlung zur Diskussion: Kästchen im Diagramm.

## 6. Letzte Messung und Ansicht

- `MeasurementFile`/`LastMeasurementStore` speichern Aufnahme und Kopfdaten, **keinen** Zoom. Nach Neustart
  (`restoreLastMeasurement`) wie nach dem Stopp: ganze Messung (`TimeViewport.full`), y-Bereich neu.
- Die Linie läge im `UiState` (oder nur im Compose-Zustand des Diagramms) und wäre nach Neustart, Profilwechsel und
  neuer Messung weg. Das passt zum heutigen Verhalten des Zooms. Zu klären: Linie bei Zoom/Verschieben behalten
  (Zeit bleibt, x wandert mit) – technisch einfach, wenn die Linie als Zeit gespeichert wird, nicht als Pixel.

## 7. Bestehende Tests

- `chart/DecimatorTest` (7), `chart/TimeViewportTest` (7), `chart/NiceTicksTest` (5), `chart/YAxisTest` (6).
- `measurement/RecordingTest` (Werte, Rate, Dauer), `measurement/JumpDetectorTest` (Sprünge, Down-Phase, Distanz),
  `measurement/CurveVisibilityTest`, `DisplayStoreTest`.
- Keine UI-Tests (kein `androidTest`), Gesten und Zeichnen sind nur am Gerät prüfbar. Neue reine Logik (Zeit →
  Index → Werte, x → t, Phase eines Sprungs) ließe sich mit Unit-Tests abdecken.

## Angesehen / bewusst weggelassen

Angesehen:
- `chart/AccelChart.kt`, `chart/Decimator.kt`, `chart/TimeViewport.kt`, `chart/YAxis.kt`, Funktionsliste von
  `chart/NiceTicks.kt` und `chart/DrawTiming.kt`.
- `SensorScreen.kt`: Aufruf des Diagramms, `Header`, `SideBar`/`SideBarContent` (Story 56), `JumpList`, Konstanten.
- `ui/Components.kt`: `CutText`, `InfoTooltip`, `TooltipHost`.
- `SensorViewModel.kt`: `stopMeasurement`, `restoreLastMeasurement`, `recordSample`, `updateLiveChart`,
  `zoom`/`pan`/`resetView`, `jumpText`.
- `measurement/Recording.kt` (Kurven, `value`, `rateHz`, `durationS`), `View.chartCurves`,
  `measurement/JumpDetector.kt`, `measurement/CsvExport.kt` (Zeitspalte, Zahlenformat).
- `claude/story53_4_briefing.md`, `claude/story53_5_plan.md` (Story 56, Platz der rechten Spalte).
- Liste der Tests unter `app/src/test`.

Bewusst weggelassen:
- Inhalt von `MeasurementFile`/`LastMeasurementStore` im Detail (nur: kein Zoom gespeichert, aus dem
  Wiederherstellungsweg ersichtlich).
- `VelocityTracker`, Kalibrierung, BLE/Sensor-Code, CSV-Kopf – für das Ablesen ohne Belang.
- Rohwerte-Ansicht (kein Diagramm).
- Keine Messung am Gerät, keine Screenshots (reiner Code-Auszug). Die Pixelbreiten in Punkt 1 und 5 sind
  gerechnet, nicht gemessen.
- Tab A (anderes Seitenverhältnis) nicht betrachtet.
