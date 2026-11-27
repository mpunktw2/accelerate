# Story 63 – Bericht 4: Werte an einer Stelle der Kurve ablesen (Version 60)

Stand 26.11.2026 · main · nicht committet · Grundlage: Briefing `story63_2_briefing.md`, Plan `story63_3_plan.md`
(Freigabe Design-Chat 26.11.2026: V1–V4, A1, H1)

## Kurzfassung

- Nach dem Stopp und nach dem Wiederherstellen: Tipp ins Diagramm setzt eine senkrechte Linie (Anthrazit, 1 dp) mit
  Werte-Kästchen; Ziehen an der Linie (≤ 24 dp) verschiebt sie, Ziehen daneben verschiebt die Zeitachse; Tipp auf die
  Linie blendet sie aus; Zwei-Finger-Zoom und Doppeltipp wie bisher.
- Linie hängt an der Zeit (eingerastet auf `i / rate`); gelöscht bei Start einer Messung, Profilwechsel, Neustart.
- Kästchen: Zeit, je sichtbarer Kurve Farbpunkt + Name + Wert, in Reaktivsprung die Phase des Sprungs.
- Version 60. Unit-Tests: 240, 0 Fehler.

## Änderungen

| Datei | Änderung |
|---|---|
| `chart/ChartCursor.kt` (neu) | Reine Logik: `timeAt` (x → t, begrenzt), `xOf`, `index` (round(t · rate), 0 … size − 1), `isNear` (`CURSOR_TOUCH_DP = 24`), `boxLeft` (rechts der Linie, sonst links, sonst an den Rand geklemmt), `boxTop` (eine Titelzeile tiefer, wenn das Kästchen den y-Titel überdecken würde), `rows` (Zeilen des Kästchens), `format` (X/Y/Z `%+.2f g`, XYZ `%.2f g`, v `%+.2f m/s`, s `%.1f cm`, kein „-0,00“) |
| `chart/AccelChart.kt` | Gesten (V1): eigene Schleife `awaitEachGesture` statt `detectTransformGestures` – ein Finger über die Touch-Slop: Start ≤ 24 dp neben der Linie → Linie ziehen, sonst Zeitachse; zwei Finger → Zoom (+ Verschieben) wie bisher. `detectTapGestures(onTap, onDoubleTap)`: Tipp auf die Linie → ausblenden, sonst setzen; der erste Tipp eines Doppeltipps löst nichts aus. Zeichnen: Linie 1 dp `#1F2933` über die Zeichenfläche, Kästchen weiß, Rand 1 dp `#DDD0C7`, Radius 8 dp, Innenabstand 6 dp, 13 sp; Farbpunkt 9 dp; Namen normale Schrift `#52606D`, Werte Monospace rechtsbündig Anthrazit. Linie außerhalb des sichtbaren Bereichs → nicht gezeichnet, bleibt gesetzt |
| `measurement/JumpDetector.kt` | `Phase` (`Drop`, `Contact(sinceS)`, `Flight(sinceS)`; Dauer = Tabellenwert), `phaseAt(jumps, t)`, `dropFallS()` (auch von `dropPhase` verwendet) |
| `SensorViewModel.kt` | `UiState.cursorS` (V2); `setCursor`, `moveCursor`, `endCursorDrag`, `hideCursor`; Löschen in `startMeasurement` und `selectView`. Log: `CURSOR set t=… i=…`, `CURSOR move t=… i=…` (Ende des Ziehens), `CURSOR hide t=…`, `CURSOR clear reason=start|view_change`, `CURSOR … ignored reason=measuring|no_curve` |
| `SensorScreen.kt`, `MainActivity.kt` | `ScreenActions` um die vier Aktionen; Zeilen des Kästchens aus `ChartCursor.rows` mit den Namen der Kurvenknöpfe |
| `app/build.gradle.kts` | Version 60 |

Unverändert: Erkennung, Tabelle, CSV, Speichern der letzten Messung (die Linie wird nicht gespeichert).

Zeilen in Reaktivsprung: „Sprung 2 · Kontakt 120 / 216 ms“, „Sprung 2 · Flug 180 / 430 ms“, „Sprung 2 · Niedersprung“
(ohne Zeiten); in der Down-Phase „Z –“; außerhalb eines Sprungs keine Phasenzeile. Wie freigegeben (A1): Die Linie
rastet nur auf Abtastwerte ein; die Zahl hinter dem „/“ ist der Tabellenwert, an den Phasenrändern kann die Zahl
davor bis ≈ 5 ms davon abweichen.

## Tests

`gradlew testDebugUnitTest`: 240 Tests, 0 Fehler. Neu:
- `ChartCursorTest` (8): x → t (Ränder, außerhalb, gezoomt); t → Index (Runden, < 0, > size − 1); Nähe zur Linie
  (24 dp-Grenze); Kästchen rechts / links / geklemmt / breiter als die Fläche; unter dem y-Titel nur bei Überlappung;
  Default 4 und 2 sichtbare Kurven („X +0,12 g“, „Y -0,98 g“, „Z +0,00 g“ statt „-0,00“, „XYZ 0,99 g“);
  Hanteltraining „Z +1,95 m/s“; Reaktivsprung „Z 18,0 cm“ ohne |a|-Zeile; Down-Phase „Z –“ + „Niedersprung“;
  Kontakt „120 / 200 ms“, Flug „0 / 400 ms“ und „400 / 400 ms“; nach dem Sprung keine Phasenzeile.
- `JumpDetectorTest.phaseOfAJumpAtATime` (Tim 18-51-18): vor dem ersten Sprung, vor der Down-Phase, Down-Phase,
  Kontakt Anfang (0) und Mitte, Flug ab dem Absprung (0), Ende Flug = Dauer, nach dem Sprung, zwischen zwei Sprüngen,
  Flug von Sprung 2.

## Prüfung am S20

26.11.2026, 19:58–20:02, Version 60 (Dev), Bedienung per `adb shell input` in der App, Screenshots.

| Abnahme | Ergebnis |
|---|---|
| 1 Setzen | Reaktivsprung, letzte Messung (19:31, 1 Sprung): Tipp bei ≈ 15 s → Linie, Kästchen „t 14,999 s / ● Z 0,0 cm“, Log `CURSOR set t=14.999 i=2981` – **bestanden** |
| 2 Verschieben | Ziehen ab der Linie → Linie auf 19,512 s, Log `CURSOR move t=19.512 i=3878`. Ziehen daneben: Linie bleibt (kein `CURSOR`-Log); die Zeitachse bewegt sich in der ganzen Ansicht nicht (nichts zu verschieben) – Verschieben der Zeitachse im Zoom **nicht geprüft** (braucht Zoom) |
| 3 Neu setzen, ausblenden | Tipp anderswo → Linie springt (`CURSOR set`); Tipp auf die Linie → weg (`CURSOR hide t=…`) – **bestanden**. Hinweis: In der ganzen Ansicht (31 s) sind 24 dp ≈ 1,5 s; ein zweiter Tipp näher als das blendet aus statt neu zu setzen (wie Regel 2) |
| 4 Zoom, Doppeltipp | Doppeltipp neben der Linie: keine neue Linie, kein `CURSOR`-Log, Linie bleibt – bestanden. **Zwei-Finger-Zoom nicht geprüft** (per adb nicht möglich) – Manfred |
| 5 Profile | Reaktivsprung (Linie per Tipp bzw. Ziehen in den Sprung): Down-Phase „t 4,030 s / ● Z – / Sprung 1 · Niedersprung“; Kontakt „t 4,191 s / Z 0,0 cm / Sprung 1 · Kontakt 110 / 150 ms“; Flug „t 4,372 s / Z 6,8 cm / Sprung 1 · Flug 141 / 239 ms“ (Tabelle 150 / 239 ms, 7,0 cm). Default (kurze Messung, Sensor ruhig, kalibriert), X Y Z XYZ sichtbar → vier Wertezeilen „X -0,01 g, Y +0,00 g, Z +0,00 g, XYZ 0,01 g“; X ausgeschaltet → Zeile weg. Kästchen rechts der Linie, bei einer Linie am rechten Rand links davon. Hanteltraining: „● Z +0,00 m/s“ – **bestanden**. Anfang/Ende der Phasen (0 / … und … / … ms) in der ganzen Ansicht nicht genau anfahrbar (1 px ≈ 23 ms) – braucht Zoom, Manfred |
| 6 Messung, Profilwechsel | Tipp während der Messung: keine Linie, kein Log (Gesten aus). Start einer Messung: `CURSOR clear reason=start`; Profilwechsel: `CURSOR clear reason=view_change` – **bestanden** |

Weitere Beobachtungen:
- Kästchen am S20: Default mit 4 Kurven ≈ 117 × 80 dp; Reaktivsprung mit Phasenzeile ≈ 225 × 55 dp. Liegt oben, die
  Default-Kurven (um 0 g) bleiben frei. In der Down-Phase ist das Kästchen so breit wie die Zeile „Sprung 1 ·
  Niedersprung“, das „–“ steht rechtsbündig am rechten Rand.
- Die Linie (Anthrazit, 1 dp) war in Default neben der Kurve XYZ (Anthrazit, 1,5 dp, waagrecht) gut zu erkennen;
  die Beurteilung (H1) bleibt bei Manfred.
- Keine Abstürze (`logcat -b crash` leer).
- Für den Test in Default und Hanteltraining habe ich das Profil gewechselt; dabei hat die App die letzte Messung
  (Manfreds Sprung von 19:31) wie vorgesehen gelöscht (Story 62). Vorher gesichert:
  `claude/daten/last_measurement_2026-11-26_19-31-reaktivsprung.bin` (372 638 Bytes, Format `MeasurementFile`).
- Ausgangszustand wiederhergestellt: Default zeigt wieder nur Y, Profil Reaktivsprung (ohne Messung).

### Offen für Manfred

- Zwei-Finger-Zoom mit gesetzter Linie (Abnahme 4); Zeitachse ziehen im Zoom neben der Linie (Abnahme 2).
- Phasengrenzen im Zoom: „Flug 0 / … ms“ am Absprung, Ende „≈ … / … ms“ (±5 ms, A1).
- H1: Linie gegen XYZ in Default.
