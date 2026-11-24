# Story 61 – Absturz beim Zoomen – Plan

Stand 24.11.2026. Antwort auf `claude/story61_2_briefing.md`. Noch keine Codeänderung.

## Verifikationen

### V1 – Ursache bestätigt (rot vor der Korrektur)

Ohne Änderung am Repo geprüft (Planungsmodus): Ein kleines Java-Programm im Scratch-Ordner ruft den **kompilierten,
unveränderten** `Decimator` aus dem heutigen Dev-Build auf
(`app/build/intermediates/built_in_kotlinc/debug/.../Decimator.class`, Kotlin-Stdlib 2.4.21), mit den Werten aus dem
Briefing:

| Aufruf | Ergebnis |
|--------|----------|
| `points(6000, 100.0, value, 5.0, 55.0, 800)` | `ArrayIndexOutOfBoundsException: index=-1` |
| `points(6000, 100.0, value, 0.0, 59.99, 800)` (Gegenprobe ab 0 s) | kein Fehler, 1601 Punkte |

Die Ursache aus dem Auszug ist damit bestätigt: Der Fehler tritt nur bei Ausdünnung **und** Start > 0 auf.

Der Unit-Test kommt als erster Umsetzungsschritt ins Repo und läuft **vor** der Korrektur einmal rot (Ergebnis kommt in
den Bericht):
`DecimatorTest.decimationWithViewNotStartingAtZeroDoesNotTouchIndexMinusOne`. Er ruft dieselben Werte (6000 Werte,
100 Hz, 5–55 s, 800 px) mit einer `value`-Funktion auf, die einen Index außerhalb von 0..5999 meldet (Exception wie
bei `Recording`), und prüft danach: Ergebnis nicht leer, Zeiten aufsteigend, erster Punkt = Nachbarwert 4,99 s,
letzter Punkt = 55,01 s.

### V2 – NaN-Centroid in `detectTransformGestures`: nicht möglich für unseren Zoom

Quelle geprüft: `foundation-android-1.12.1-sources.jar` (Compose BOM 2026.09.00 → foundation 1.12.1),
`commonMain/androidx/compose/foundation/gestures/TransformGestureDetector.kt`.

- `onGesture(centroid, …)` bekommt `event.calculateCentroid(useCurrent = false)`. Das ist `Offset.Unspecified`
  (NaN) nur, wenn kein Finger „jetzt und vorher gedrückt“ ist.
- `calculateZoom()` teilt die aktuelle durch die vorherige Centroid-Größe und liefert `1f`, sobald eine davon 0 ist.
  Die vorherige Größe verwendet **denselben** Centroid (`useCurrent = false`, gleiche Bedingung „pressed &&
  previousPressed“) und ist 0, wenn er unspezifiziert ist.
- Unser Code nutzt `centroid` nur bei `zoom != 1f` (`AccelChart.kt:63–66`). `zoom != 1f` setzt eine vorherige
  Centroid-Größe ≠ 0 voraus, also einen spezifizierten Centroid. Für das Verschieben wird der Centroid nicht
  verwendet, und `calculatePan()` liefert ohne Centroid `Offset.Zero`.

Ergebnis: Auf diesem Weg kann kein NaN in den Viewport gelangen. Daher gibt es **keine Änderung** an Gesten oder an
`NiceTicks`.

### V3 – Aufrufer von `Recording.value`

| Aufrufer | Indizes | Ändert die Prüfung etwas? |
|----------|---------|---------------------------|
| `AccelChart.kt:131` über `Decimator.points(rec.size, …)` | `first..last`, begrenzt auf `0..n−1` mit `n = rec.size`; nach der Korrektur nie −1 | nein. Den heutigen Fehler würde die Prüfung mit klarer Meldung statt AIOOBE melden |
| `CsvExport.kt:166` (Export, Story 50) | `0 until rec.size` | nein |
| `RecordingTest` (Zeilen 81, 90–91, 106, 141–142, 154–155) | alle innerhalb `size`; Z. 106 erwartet die `IllegalArgumentException` der falschen Kurve (Index 0 bei size 2 ist gültig) | nein |

Andere Teile (Statistik `SampleStatistics`, `YAxis`) verwenden `Recording.value` nicht. `YAxis` liest
`rec.min`/`rec.max`.

## Umsetzung

1. **`chart/Decimator.kt`**: Startwert von `column` auf einen Wert setzen, den keine echte Spalte annehmen kann:
   `var column = Int.MIN_VALUE` (echte Spalten liegen in `−1..widthPx`), mit kurzem Kommentar. Sonst keine Änderung.
   Damit beginnt der erste Wert immer eine neue Spalte (`flush()` tut bei `minI < 0` nichts, dann `minI = maxI = i`).
   - Bit-identisch für die Gesamtansicht ab 0 s: Dort ist der erste Wert in Spalte 0 ≠ −1. Er begann schon bisher eine
     neue Spalte, der Ablauf ist also unverändert.
   - Bei Start > 0 bildet der linke Nachbarwert (Spalte −1) eine eigene Spalte mit einem Punkt, so wie es die
     Beschreibung von `Decimator` vorsieht („plus one neighbour on each side“).
2. **`measurement/Recording.kt`, `value(curve, i)`**: Indexprüfung gegen `size`, im Stil der Klasse (`require`, wie bei
   `raw` und `index`):
   `require(i in 0 until size) { "sample index $i outside 0..${size - 1} (size $size)" }`. Wirft damit eine
   `IllegalArgumentException` mit Index und Größe statt stiller 0,0 bzw. AIOOBE.
   `raw(i, k)` und `arrivalNanos(i)` prüfen `i` weiterhin nicht. Das Briefing nennt nur `value`, ich lasse sie wie
   sie sind.
3. **Tests** (`DecimatorTest`, `RecordingTest`; bestehende Tests unverändert):
   - V1-Test (siehe oben): zuerst rot, nach Schritt 1 grün.
   - `decimationAtRightEdgeReachesLastSample`: 6000 Werte, 100 Hz, Bereich 30 s bis Messdauer (59,99 s), 800 px. Kein
     Fehler, letzter Punkt = letzter Wert (59,99 s), erster = Nachbarwert 29,99 s.
   - `decimationKeepsMinAndMaxOfEveryColumnIncludingFirst`: Ausdünnung mit Start > 0, Werte mit eingestreuten Spitzen.
     Der Test bildet die Spalten pro Pixel selbst (gleiche Formel) und prüft je Spalte, dass ihr kleinster und
     größter Wert unter den gelieferten Punkten sind. Eine Spitze liegt ausdrücklich in Spalte 0.
   - `RecordingTest.valueOutsideSizeIsRefused`: Index = `size` (innerhalb der Kapazität) und −1 → je
     `IllegalArgumentException`. Das ist ein kleiner Zusatz zu Regel 2 (laut Scheitern), über die drei Tests des
     Briefings hinaus. Ich nehme ihn auf, weil Logik mit Unit-Tests abgesichert wird.
4. `.\gradlew.bat test`, dann `installDebug` auf dem S20.

Keine Änderung an Version, Gesten, Zoomgrenzen, Achsen, Darstellung oder Logging (Out of Scope).

## Abnahmetests (S20, Gesten durch Manfred)

Wie im Briefing, Punkte 1–5, logcat vorher geleert und durchgehend mitgeschrieben. Bei Punkt 2 prüfe ich zusätzlich
per Screenshot, dass die Kurve beide Ränder der Zeichenfläche erreicht. Ergebnis je Versuch kommt in
`claude/story61_4_bericht.md`.

## Abweichungen zur Freigabe

- Keine im Code. Einziger Zusatz: der vierte Test `RecordingTest.valueOutsideSizeIsRefused` (siehe Umsetzung, 3).
