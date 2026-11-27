# Story 63 – Plan 3: Werte an einer Stelle der Kurve ablesen

Stand 26.11.2026 · Antwort auf `claude/story63_2_briefing.md` · noch kein Code geändert · Version 60

## Kurzfassung

- Machbar wie im Briefing, mit einer Abweichung (A1: Phasenzeiten an den Rändern um höchstens einen Abtastwert,
  ≈ 5 ms, neben der Dauer) und einem Hinweis (H1: Linie in derselben Farbe wie die Kurve XYZ).
- Gesten: Tipp und Doppeltipp bleiben bei `detectTapGestures`; Zoom und Ziehen bekommen eine eigene, kleine
  Gestenschleife statt `detectTransformGestures`, damit der Startpunkt des Ziehens bekannt ist (Linie oder Zeitachse).
- Zustand der Linie im ViewModel (`UiState.cursorS`), reine Logik in einer neuen Datei `chart/ChartCursor.kt` und
  `JumpDetector.phaseAt`.
- Kästchen passt am S20 (Default ≈ 130 × 95 dp, Reaktivsprung ≈ 215 × 65 dp bei einer Zeichenfläche von
  ≈ 485 × 265 dp).

## V1 Gestenerkennung

Heute (`AccelChart`): zwei `pointerInput` hintereinander, zuerst `detectTransformGestures` (Zoom, Verschieben), dann
`detectTapGestures(onDoubleTap)`. Das funktioniert, weil die Transform-Erkennung Bewegungen ab der Touch-Slop
„verbraucht“ (consume); die Tipp-Erkennung bricht dann ab. Ein Ziehen wird so nie zum Tipp.

Plan:

1. **Tipp und Doppeltipp:** `detectTapGestures(onTap = …, onDoubleTap = { onReset() })`. Mit `onDoubleTap` meldet
   Compose `onTap` erst, wenn innerhalb der Doppeltipp-Zeit (≈ 300 ms) kein zweiter Tipp kommt; der erste Tipp eines
   Doppeltipps löst `onTap` **nicht** aus (Regel 3 erfüllt ohne eigene Logik). In `onTap`: Abstand zur Linie
   ≤ 24 dp → ausblenden, sonst setzen.
2. **Ziehen und Zoom:** statt `detectTransformGestures` eine eigene Schleife (`awaitEachGesture`, nachgebaut wie
   `detectTransformGestures`, mit den öffentlichen Funktionen `calculateZoom`, `calculatePan`, `calculateCentroid`
   und der Touch-Slop aus `viewConfiguration`):
   - Beim ersten Finger (`awaitFirstDown`) wird festgehalten, ob er ≤ 24 dp neben der Linie liegt (Linie gesetzt
     und sichtbar).
   - Sobald ein zweiter Finger da ist: Zoom (und Verschieben mit zwei Fingern) wie heute, bis zum Ende der Geste.
     Ein angefangenes Linien-Ziehen wird dann beendet.
   - Ein Finger, über die Touch-Slop bewegt: Start nahe der Linie → Linie verschieben (Fingerposition → Zeit), sonst
     Zeitachse verschieben wie heute.
   - Bewegungen ab der Slop werden verbraucht → die Tipp-Erkennung bricht ab (wie heute).
   - Ende des Linien-Ziehens (Finger hoch) → `onCursorDragEnd` (Logzeile, Regel 9).
3. Reihenfolge der `pointerInput` wie heute (Ziehen/Zoom zuerst, dann Tipp). Beide nur, wenn `gesturesEnabled`
   (Regel 1); während der Messung gibt es keinen `pointerInput`. Das ViewModel lehnt zusätzlich ab (Log
   `CURSOR ignored reason=measuring`), falls ein verzögerter Tipp nach dem Start doch ankommt.

Risiken:
- Ein Ziehen unter der Touch-Slop (≈ 8 dp) zählt als Tipp und setzt die Linie dorthin – gewollt, so arbeitet Compose
  überall.
- Doppeltipp auf die Linie: kein Ausblenden (der erste Tipp zählt nicht), ganze Messung – wie Regel 3.
- Zoom, der mit einem Finger an der Linie beginnt: kurz verschiebt sich die Linie, bis der zweite Finger kommt
  (≤ Slop + die Bewegung bis dahin). Gering; am Gerät prüfen.
- Der verzögerte Tipp (≈ 300 ms) ist sichtbar, laut Briefing in Ordnung.

## V2 Zustand der Linie

**Vorschlag: im ViewModel, `UiState.cursorS: Double?`** (Zeit in s, schon eingerastet auf `i / rate`; `null` = keine
Linie).

Begründung:
- Regel 4 hängt an Zeit, nicht an Pixeln – wie `ui.viewport`, das schon im UiState liegt. Zoom/Verschieben ändern nur
  den Viewport; die Linie bleibt.
- Löschen bei Start einer Messung und Profilwechsel geschieht im ViewModel (`startMeasurement`, `selectView`) an
  derselben Stelle, an der heute Viewport und Sprungliste zurückgesetzt werden. App-Neustart: UiState beginnt neu,
  die Linie wird nicht gespeichert (`MeasurementFile` bleibt unverändert).
- Einrasten (`round(t · rate)`) braucht Aufnahme und Rate – beides im ViewModel.
- Logzeilen (Regel 9) mit dem Tag `Accelerate` wie alle anderen.
- Compose-Zustand (`remember`) würde einen Profilwechsel überleben und müsste dafür eigens zurückgesetzt werden.

ViewModel-Funktionen (über `ScreenActions`):
- `setCursor(t)` → einrasten, Log `CURSOR set t=12.345 i=2457`
- `moveCursor(t)` (während des Ziehens, ohne Log)
- `endCursorDrag()` → Log `CURSOR move t=… i=…`
- `hideCursor()` → Log `CURSOR hide t=…`
- `cursorS = null` in `startMeasurement` und `selectView` (Log nur, wenn eine Linie gesetzt war:
  `CURSOR clear reason=start|view`).

## V3 Reine Logik (testbar)

Neue Datei `chart/ChartCursor.kt` (reines Kotlin, `object ChartCursor`):

| Funktion | Inhalt |
|---|---|
| `timeAt(x, left, plotW, viewport)` | x → t, auf den sichtbaren Bereich begrenzt; ersetzt die gleiche Rechnung in der Zoom-Geste |
| `index(t, rateHz, size)` | `round(t · rate)`, begrenzt auf 0 … size − 1 |
| `snap(t, rateHz, size)` | `index / rate` |
| `isNear(x, lineX, tolerancePx)` | waagrechter Abstand ≤ Toleranz (`CURSOR_TOUCH_DP = 24`) |
| `boxLeft(lineX, boxW, left, right, gap)` | rechts neben der Linie, sonst links; passt beides nicht, an den Rand der Fläche geklemmt |
| `boxTop(boxLeft, top, titleRight, titleHeight)` | oben in der Fläche; überlappt das Kästchen waagrecht den y-Titel, eine Zeile tiefer |
| `lines(view, recording, index, visible, jumps, t)` | Textzeilen des Kästchens (siehe Regel 6): Zeit, je sichtbarer Kurve Name/Wert/Einheit/Farbe, in Reaktivsprung die Phase; Formate mit deutschem Komma |

In `measurement/JumpDetector.kt` (companion):

| Funktion | Inhalt |
|---|---|
| `phaseAt(jumps, t)` | `Drop(jump)` für `landing1S − Fallzeit ≤ t < landing1S`; `Contact(jump, sinceS, durationS)` für `landing1S ≤ t < takeoffS`; `Flight(jump, sinceS, durationS)` für `takeoffS ≤ t ≤ landing2S`; sonst `null`. Fallzeit aus `JUMP_DROP_HEIGHT_CM` (wie `dropPhase`) |

Zeilen in Reaktivsprung: „Sprung 2 · Kontakt 120 / 216 ms“, „Sprung 2 · Flug 180 / 430 ms“, „Sprung 2 · Niedersprung“;
in der Down-Phase „Z –“.

Zeichnen in `AccelChart` (neuer Parameter `cursor`: Zeit + fertige Zeilen, nur Darstellung): Linie 1 dp `Anthracite`
über die Zeichenfläche, Kästchen weiß, Rand 1 dp `ToggleOffBorder` (#DDD0C7), Radius 8 dp, Innenabstand 6 dp,
13 sp; Farbpunkt 9 dp; Namen `TextSecondary` (#52606D), Werte Monospace rechtsbündig in Anthrazit. Text mit dem
vorhandenen `textMeasurer`. Linie außerhalb des Viewports → nichts gezeichnet (Regel 4).

## V4 Platz am S20 quer

Gerechnet (Dichte ≈ 2,81, 13 sp ≈ 16 dp Zeilenhöhe, Monospace ≈ 7,8 dp je Zeichen, normale Schrift ≈ 6,5 dp):
- Zeichenfläche ≈ 485 dp breit, ≈ 265 dp hoch (Screenshot Nachtrag 5: Fläche ≈ 1360 × 745 px).
- Default, 4 Kurven: 5 Zeilen („t 12,345 s“, „● XYZ  +0,99 g“ …) → ≈ 130 dp breit, ≈ 95 dp hoch = ≈ 27 % der Breite,
  ≈ 36 % der Höhe, nur im oberen Teil neben der Linie.
- Reaktivsprung: 3 Zeilen; die Phasenzeile „Sprung 2 · Kontakt 120 / 216 ms“ hat 31 Zeichen. Ganz in Monospace wären
  das ≈ 255 dp – dann gäbe es bei einer Linie in der Mitte (≈ 242 dp Platz je Seite) keine Seite, auf die das
  Kästchen passt. Deshalb wie im Briefing nur die **Zahlen** in Monospace, Wörter in normaler Schrift → ≈ 215 dp
  breit, ≈ 65 dp hoch; rechts oder links der Linie ist dann immer Platz (215 + Abstand < 485 / 2). Passt es auf
  einem anderen Gerät trotzdem nicht, wird das Kästchen an den Rand geklemmt (überdeckt dann die Linie oben).
- „Nicht dauerhaft verdecken“: Das Kästchen wandert mit der Linie und verschwindet mit ihr (Tipp auf die Linie). Es
  liegt oben; Default-Kurven liegen meist um die Mitte (y-Bereich symmetrisch), Spitzen oben können kurzzeitig
  darunter liegen. Wird am Gerät per Screenshot geprüft.

## Abweichung und Hinweis (bitte freigeben)

- **A1 Phasenzeiten an den Rändern:** Die Linie rastet auf Abtastzeitpunkte ein (Regel 5). Absprung liegt auf einem
  Abtastwert (Nachtrag 5), erste und zweite Landung sind interpoliert und liegen zwischen zwei Werten. Daher:
  - Anfang Flug: „Flug 0 / 430 ms“ – genau.
  - Ende Flug: letzter Wert vor der Landung, z. B. „Flug 427 / 430 ms“ (bis ≈ 5 ms zu wenig); der Wert danach ist
    schon außerhalb des Sprungs.
  - Anfang Kontakt: z. B. „Kontakt 3 / 216 ms“ (bis ≈ 5 ms); Ende Kontakt (Wert vor dem Absprung): „Kontakt 211 / 216 ms“.
  „430 / 430 ms“ wie in Abnahme 5 ginge nur, wenn die Linie zusätzlich an Phasengrenzen einrastet (gegen Regel 5).
  **Vorschlag:** so lassen; die Dauer hinter dem „/“ ist immer genau der Tabellenwert. Abnahme 5 entsprechend
  „Flug ≈ 430 / 430 ms (± 5 ms)“.
- **H1 Farbe:** Die Linie (#1F2933) hat dieselbe Farbe wie die Kurve XYZ in Default. Sie ist senkrecht und dünner
  (1 dp statt 1,5 dp), daher unterscheidbar. Keine Änderung vorgeschlagen; am Gerät ansehen.

## Änderungen (geplant)

| Datei | Änderung |
|---|---|
| `chart/ChartCursor.kt` (neu) | reine Logik aus V3, Konstanten `CURSOR_TOUCH_DP = 24`, Formate |
| `chart/AccelChart.kt` | Gestenschleife (V1), `onTap`, Parameter `cursor`, `onCursorSet/Move/DragEnd/Hide`; Zeichnen von Linie und Kästchen |
| `measurement/JumpDetector.kt` | `phaseAt(jumps, t)` + Phase-Klassen |
| `SensorViewModel.kt` | `UiState.cursorS`, `setCursor/moveCursor/endCursorDrag/hideCursor`, Löschen bei Start und Profilwechsel, Logzeilen |
| `SensorScreen.kt`, `MainActivity.kt` | `ScreenActions` um die vier Aktionen; Zeilen des Kästchens aus `ChartCursor.lines` an `AccelChart` |
| `app/build.gradle.kts` | Version 60 |

Unverändert: Erkennung, Tabelle, CSV, Speichern der letzten Messung.

## Tests (Unit)

- `ChartCursorTest` (neu): x → t (linker/rechter Rand, außerhalb begrenzt, gezoomter Viewport); t → Index (Runden
  bei .5, unter 0, über size − 1); Werte je sichtbarer Kurve (Default 4 / 2 sichtbar, Hanteltraining, Reaktivsprung)
  mit Formaten „X +0,12 g“, „XYZ 0,99 g“, „Z +1,95 m/s“, „Z 18,0 cm“, „t 12,345 s“; Down-Phase „Z –“; Kästchen
  rechts / links / am Rand geklemmt; unter dem y-Titel.
- `JumpDetectorTest`: `phaseAt` mit Tim 18-51-18: vor dem ersten Sprung, Down-Phase, Kontakt (Anfang, Mitte), Flug
  (Absprung = 0 ms, Mitte), nach dem Sprung, zwischen zwei Sprüngen.

## Prüfung am S20 (Claude Code, vor der Abnahme)

Installieren, letzte Messung bzw. eine kurze Messung; mit `adb shell input tap/swipe` in der App: Tipp setzt Linie,
Ziehen an der Linie, Ziehen daneben, Tipp auf die Linie, Doppeltipp; Screenshots von Default (4 Kurven) und
Reaktivsprung (Kontakt, Flug, Down-Phase); Logzeilen `CURSOR …`. Zwei-Finger-Zoom lässt sich per adb nicht auslösen
→ Abnahme 4 bleibt für Manfred.
