# Story 61 – Absturz beim Zoomen – Bericht

Stand 24.11.2026. Grundlage: `story61_2_briefing.md`, Plan `story61_3_plan.md`, Freigabe vom 24.11.2026 (inkl.
Zusatztest und Version 54). Nicht committet.

## Ergebnis

Nach dem Stopp lässt sich die Kurve wieder zoomen und verschieben, in allen Profilen mit Kurve und bei 10, 100 und
200 Hz. Am S20 gab es in allen Abnahmeversuchen keinen Absturz.

## Änderungen

| Datei | Änderung |
|-------|----------|
| `app/src/main/java/at/wima/accelerate/chart/Decimator.kt` | Startwert `column = Int.MIN_VALUE` statt `-1` (+ Kommentar): Der erste Wert beginnt immer eine neue Spalte. Sonst unverändert. |
| `app/src/main/java/at/wima/accelerate/measurement/Recording.kt` | `value(curve, i)`: `require(i in 0 until size) { "sample index $i outside 0..${size - 1} (size $size)" }` |
| `app/src/test/.../chart/DecimatorTest.kt` | 3 neue Tests + 2 private Hilfsfunktionen (`checkedValue`, `assertTimesAscending`) |
| `app/src/test/.../measurement/RecordingTest.kt` | neuer Test `valueOutsideSizeIsRefused` (+ Imports `assertTrue`, `fail`) |
| `app/build.gradle.kts` | `versionCode = 54`, `versionName = "54"` |

`raw(i, k)` und `arrivalNanos(i)` sind wie freigegeben ungeprüft geblieben. Gesten, Zoomgrenzen, Achsen,
Darstellung und Logging sind unverändert.

Hinweis zur Version: `claude/how2deploy_android.md`, wie in der Freigabe genannt, gibt es im Repo nicht (laut
`git log --all` auch nie). Die Version ist deshalb nach der Regel in `CLAUDE.md` gesetzt. Das App-Log bestätigt
`App started, version 54 (Dev)`.

## Tests

### V1-Test zuerst rot

Ins Repo gekommen ist zuerst nur `DecimatorTest.decimationWithViewNotStartingAtZeroDoesNotTouchIndexMinusOne`
(6000 Werte, 100 Hz, Bereich 5–55 s, 800 px). Der Lauf gegen den **unveränderten** `Decimator`
(`gradlew testDebugUnitTest --tests …DecimatorTest`):

```
DecimatorTest > decimationWithViewNotStartingAtZeroDoesNotTouchIndexMinusOne FAILED
    java.lang.IllegalArgumentException: sample index -1 outside 0..5999
        at DecimatorTest.checkedValue$lambda$0(DecimatorTest.kt:61)
        at at.wima.accelerate.chart.Decimator.points(Decimator.kt:62)
5 tests completed, 1 failed
```

Das ist dieselbe Stelle (`Decimator.kt:62`, Index −1) wie bei den Abstürzen am Gerät (Auszug, Abschnitt 2).

### Nach der Korrektur

`gradlew test`: **177 Tests, 0 Fehler**. Davon sind 4 neu und alle grün:
- `DecimatorTest.decimationWithViewNotStartingAtZeroDoesNotTouchIndexMinusOne`: erster Punkt 4,99 s (Nachbar), letzter 55,01 s.
- `DecimatorTest.decimationAtRightEdgeReachesLastSample`: Bereich 30 s bis Messende 59,99 s, letzter Punkt = letzter Wert.
- `DecimatorTest.decimationKeepsMinAndMaxOfEveryColumnIncludingFirst`: Für jede Spalte (auch Spalte 0 mit einer
  Spitze) sind kleinster und größter Wert unter den gezeichneten Punkten.
- `RecordingTest.valueOutsideSizeIsRefused`: Index = `size` (innerhalb der Kapazität) und −1 → je
  `IllegalArgumentException` mit Index und Größe.

Die bestehenden Tests sind unverändert und grün.

### Bit-identisch für die Gesamtansicht ab 0 s

Gegenprobe außerhalb des Repos (Scratch-Programm). Dieselben 6 Fälle mit Ausdünnung und ohne (n = 31 … 13152,
Raten 10–199 Hz, Breiten 800–1500 px), jeweils Bereich 0 s bis Messende. Verglichen wurden der **alte** kompilierte
`Decimator` (Release-Klassen vom 22.11., Code seit Story 42 unverändert) und der neue. Punktzahlen und Prüfsumme
über alle Zeiten und Werte (Bitmuster) sind gleich (`hash=3580156662086612592` bei beiden).

## Abnahme am S20 (Version 54 Dev, Gesten durch Manfred)

logcat wurde vorher geleert und von 09:58 bis 10:09 durchgehend mitgeschrieben.

| # | Versuch | Messung (Log `MEAS stop`) | Ergebnis |
|---|---------|---------------------------|----------|
| 1 | Hanteltraining, 100 Hz: mehrfach hinein-/herauszoomen bis zur kleinsten Spanne | n=10860, 109,32 s, 99,33 Hz | kein Absturz, Kurve folgt |
| 2 | gezoomte Ansicht ganz nach links und rechts wischen | dieselbe Messung | kein Absturz. Screenshot am rechten Ende (Ansicht ca. 58–109 s, mit Ausdünnung): Kurve reicht an beide Ränder der Zeichenfläche |
| 3a | wie 1+2, Hanteltraining 200 Hz | n=14504, 72,99 s, 198,70 Hz | kein Absturz |
| 3b | wie 1+2, Default 200 Hz | n=12176, 61,26 s, 198,75 Hz | kein Absturz |
| 4 | Default 10 Hz, kurze Messung zoomen und verschieben | n=41, 4,02 s, 9,95 Hz | wie bisher, kein Absturz |
| 5 | logcat über alle Versuche | – | **0 × `FATAL EXCEPTION`** |

## Beobachtung außerhalb dieser Story: g-Verschiebung im Hanteltraining

Bei der Abnahme hat Manfred im Profil Hanteltraining eine Verschiebung der Kurve gesehen (Kurve Z, senkrecht):
- Abnahme 1 (100 Hz): zwischen etwa 10 und 30 s lag die Kurve bei etwa −0,5 g, danach wieder bei 0.
- Abnahme 3a (200 Hz): zwischen etwa 10 und 15 s lag sie bei etwa −1 g.

Mit dieser Story hat das nichts zu tun: Die Korrektur ändert nur, welche Punkte gezeichnet werden, nicht die Werte.
**Vermutung (nicht untersucht):** Die senkrechte Beschleunigung berechnet die App aus der Lage, die der Sensor meldet
(Roll/Pitch, `Attitude.of`). Liegt diese Lage zeitweise daneben (z. B. nach schneller Bewegung), verschiebt sich
der Wert. Ein Kandidat für eine eigene Story.

Daten: Die beiden Messungen mit der Verschiebung wurden beim Profilwechsel verworfen (`discarded_curve=yes`).
Danach gab es eine weitere Messung zum Teilen: Hanteltraining, 100 Hz, n=1364, 13,68 s, Start 10:08:52.
Die App hat dazu `accelerate_2026-11-24_10-08-52_hanteltraining_100Hz.csv` geschrieben (1378 Zeilen, 145899 Bytes,
`non_finite=0`). Das Teilen-Fenster wurde mit Zurück geschlossen, ohne Ziel. Laut Manfred war die Verschiebung in
dieser Messung **wesentlich geringer**. Dabei hat er **nicht abgewartet, bis sich der Sensor neu eingestellt hatte**
(„Re-Kalibrierung“ des Sensors). Das passt zur Vermutung, dass die vom Sensor gemeldete Lage zeitweise nicht stimmt.
Bestätigt ist das nicht, es zeigt nur die Richtung für eine eigene Story. **Ein Auszug fehlt noch:** Das Auslesen
der Datei aus dem App-Speicher (`adb exec-out run-as at.wima.accelerate cat cache/share/…`) hat die Rechteprüfung
abgelehnt, weil es `adb pull` gleichkommt, und das ist in `.claude/settings.json` verboten. Ob die Verschiebung in
dieser 13,7-s-Messung überhaupt vorkommt, ist noch offen.

## Offen

- Datenauszug zur g-Verschiebung (siehe oben), sobald die CSV-Datei auf einem erlaubten Weg vorliegt.
- Kein Commit (macht Manfred nach der Abnahme).
