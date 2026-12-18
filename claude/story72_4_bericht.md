# Story 72 – Leistung im Hanteltraining: Bericht

Umsetzung nach Freigabe vom 17.12.2026 (Plan `claude/story72_3_plan.md`). Modus: auto, unbeaufsichtigt. Version **62**.
Es gibt keinen Commit, das macht Manfred.

**Kurz:**
- Die Tests sind grün: **274 Tests in 32 Klassen**, vorher 240 in 29.
- Der Golden-Test bestätigt, dass **v bit-identisch** bleibt.
- Der Debug-Build ist gebaut und auf dem S20 installiert.
- **Die Prüfung am S20 ist nicht gelaufen.** Der Bildschirm war aus und gesperrt (Sperrbildschirm). Entsperren wäre eine
  Eingabe außerhalb der App und ist nach CLAUDE.md nicht erlaubt. Darum gibt es keine Screenshots von Version 62 und keine Messung mit dem Sensor,
  siehe „Am Gerät“.

---

## 1. Änderungen

**Reihenfolge wie freigegeben:** Den Golden-Test habe ich **zuerst** geschrieben, gegen den unveränderten Code. Danach
kamen die Schritte 1–12.

| Bereich | Datei | Was |
|---|---|---|
| Rechnung | `measurement/Power.kt` (neu) | `specificForce(au, g_Ruhe)` = 9,80665 · (a·u − g_Ruhe + 1), vor der ersten Ruhe 9,80665 · a·u; `of(m, f, v)` = m·f·v |
| v-Tracker | `measurement/VelocityTracker.kt` | `Step` bekommt zusätzlich `f`, das ist die einzige Änderung. Der v-Pfad ist unberührt (Golden-Test). f nimmt dasselbe g_Ruhe, das v für diesen Wert genommen hat |
| Kurven | `measurement/Recording.kt` | Neu `F` („f“, `f_m/s2`, nicht gezeichnet) und `P` („P“, `P_W`, 1 Nachkommastelle, y-Mindestbreite 200 W). Der Knopf von `V` heißt jetzt „v“. Neu `Recording.withValues(curve, values)` baut eine neue Aufzeichnung mit ersetzter Kurve; die alte bleibt unverändert |
| Auswahl v / P | `measurement/View.kt`, `measurement/CurveVisibility.kt`, `DisplayStore.kt` | `View.exclusiveCurves` (nur Hanteltraining). `CurveVisibility.select` (Wechsel oder „schon gewählt“). Beim Laden: Sind in einer exklusiven Ansicht mehrere Kurven sichtbar, bleibt die erste (v); das wird gespeichert und geloggt. `toggle` und die Reparatur „keine sichtbar“ sind unverändert |
| y-Achse | `chart/YAxis.kt` | P-Regel F6: oben wie bisher (Daten + 10 % der Spanne), unten = max(unten nach bisheriger Regel, −oben), mindestens 200 W. Live gilt dieselbe Regel (nur wachsen). Ohne Daten −500 … +2000 W (F9). Für v und alle anderen Kurven bleibt es wie bisher (2 g bzw. 2 m/s) |
| Ablese-Linie | `chart/ChartCursor.kt` | `format(P)` → „+1234 W“ (ganze Watt, Vorzeichen, kein „−0“); `F` ist der Vollständigkeit halber dabei (wird nie angezeigt) |
| Gewicht | `measurement/Weight.kt` (neu), `WeightStore.kt` (neu) | `Weight` in ganzen 1/100 kg (0,01 … 300 kg). `WeightEntry` ist die Tastenlogik des Ziffernfelds (im Plan hieß sie `WeightInput`). Der Store hat die Datei `barbell` und den Schlüssel `weight_hundredths_kg` |
| ViewModel | `SensorViewModel.kt` | Laden beim Start (zuletzt, damit die Meldung bei unbrauchbarem Wert sichtbar bleibt), Öffnen, Tasten, Übernehmen, Abbrechen. Neu-Rechnen nach dem Stopp: P aus f und v, neue Aufzeichnung, y-Achse, Meldung, `last_measurement.bin` neu schreiben. Start und Profilwechsel schließen ein offenes Ziffernfeld. Umschalten v/P mit eigener Logzeile |
| Oberfläche | `SensorScreen.kt`, `ui/Components.kt`, `MainActivity.kt`, `res/drawable/ic_edit.xml` (neu) | Gewichtsblock in der Leiste (nur Hanteltraining, mittig in der freien Fläche). Ziffernfeld über der Diagrammfläche: Abdeckung, die alles schluckt (F4); Zurück-Taste = Abbrechen (F5, `BackHandler`). Solange es offen ist: `gesturesEnabled = false`. Überschrift und y-Titel richten sich nach der gewählten Kurve. Neue Bausteine `WeightButton`, `NumberPadKey` (im Plan `KeypadKey`), Stift-Symbol |
| Farben | `ui/theme/Color.kt` | Neu `PowerGreen` (#2B8A3E) für P und `Scrim` (Anthrazit, 28 %) (F10). Die bestehenden Farben sind unverändert |
| Datei | `measurement/MeasurementFile.kt` | Version 2: nach dem Endetext das Gewicht (Flag + Int in 1/100 kg). Der Leser nimmt Version 1 und 2 (F2 a). Hanteltraining-Dateien der Version 1 fallen über `labels_mismatch` weg. Neue Gründe: `no_weight`, `bad_weight` |
| CSV | `measurement/CsvExport.kt` | `ExportInfo.weight`. Kopf „Gewicht;42,5 kg“ nach „Kalibrierung“ und „Leistung;…“ nach „Geschwindigkeit“ (F3). Spalten `v_m/s;f_m/s2;P_W` (F1), Stellen je Kurve (P: 1, sonst 5) |
| Texte | `res/values/strings.xml` | `curve_v/p/f`, `curves_heading_power`, `axis_power`, `weight_*`, `button_apply`, Tasten-Texte |
| Version | `app/build.gradle.kts` | `versionCode = 62`, `versionName = "62"` |

**Clipping-Prüfung zu F6:** `AccelChart` schneidet die Kurven heute schon an der Zeichenfläche ab
(`clipRect(left, top, right, bottom)` um Kurven und Hinweislinien). Werte unter der Achse laufen also unten aus dem Bild
und malen nicht in Beschriftung oder Ränder. **`AccelChart` ist darum nicht geändert.** Die freigegebene
Clipping-Änderung war nicht nötig.

**Logzeilen (Tag `Accelerate`):**
- `WEIGHT load 40.00 kg (first start)` / `WEIGHT load 42.50 kg` / `WEIGHT load invalid value=… -> 40.00 kg`
- `WEIGHT entry open weight_kg=…`, `WEIGHT entry closed reason=cancel|back|start|view_change`
- `WEIGHT entry ignored reason=measuring|start_pending|view_…`, `WEIGHT key ignored key=… reason=max_decimals|max_length|…`
- `WEIGHT entry invalid text="…" reason=…`, `WEIGHT unchanged …`, `WEIGHT set 45.00 kg saved ok=true`
- `WEIGHT recompute n=… weight_kg=… p_min_w=… p_max_w=…`, `WEIGHT recompute skipped reason=no_measurement`
- `WEIGHT measurement weight_kg=…` beim Start
- `DISPLAY select curve=p visible=…`, `DISPLAY select ignored curve=… reason=already_selected`
- `DISPLAY load view=barbell had several visible curves stored -> first one kept`

**Meldungen auf dem Bildschirm:**
- „Ungültiges Gewicht – Zahl eingeben / größer als 0 kg eingeben / höchstens 300 kg / höchstens 2 Nachkommastellen“
- „Leistung neu berechnet mit 45,0 kg“
- „Gespeichertes Gewicht ungültig – 40,0 kg gesetzt“
- „Gewicht übernommen, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App“

---

## 2. Testlauf

`gradlew testDebugUnitTest assembleDebug` (JBR), Ergebnis aus den XML-Berichten:
**32 Klassen, 274 Tests, 0 Fehler** (vorher 29 Klassen, 240 Tests).

**Neue Testklassen:**
- `VelocityGoldenTest` (1)
- `PowerTest` (6): Ruhe, vor der ersten Ruhe, konstante Beschleunigung mit P = m·f·v nachgerechnet, Anschlag → P = 0 bis zur
  nächsten Ruhe, −0
- `WeightTest` (7): Parsen „42,5“, „1,25“, „,5“, „0“, „300,01“, leer, „1,255“; Anzeige 42,5 / 1,25 / 85,0 / 300,0; F7, F8,
  höchstens 6 Zeichen

**Ergänzt:**
- `YAxisTest` (+6):
  - F6: Daten −7000 … +1700 → −2570 … +2570
  - −100 … 1700 behält den Rand
  - 0 … 50 W → −75 … 125, v weiterhin 2 m/s
  - nur negative Daten
  - F9: ohne Daten −500 … +2000, v ohne Daten weiter −1 … +1
  - live nur wachsen mit derselben Regel
- `CurveVisibilityTest` (+4): Wechsel v ↔ P, „schon gewählt“, Reparatur nur bei exklusiver Ansicht (Default mit mehreren
  sichtbaren bleibt), nur Hanteltraining ist exklusiv
- `DisplayStoreTest` (+2): beide gespeichert → v; P gespeichert → P
- `MeasurementFileTest` (+4):
  - Hanteltraining Version 2 bit-gleich inkl. Gewicht, f, P
  - Default und Reaktivsprung der Version 1 werden weiter gelesen (bit-gleich)
  - Hanteltraining der Version 1 → `labels_mismatch`
  - fehlendes oder unbrauchbares Gewicht → `no_weight` / `bad_weight`
  - `otherVersionIsUnreadable` prüft zusätzlich Version 0
- `RecordingTest` (+2): `withValues` ersetzt nur P, min/max genau neu (auch kleiner), alles andere bit-gleich, Original
  unverändert; falsche Länge → abgewiesen
- `ChartCursorTest` (+2): „+1234 W“, „+0 W“ (−0,4 und −0), „-851 W“; Kästchen im Hanteltraining zeigt nur die gewählte Kurve
- `CsvExportTest`: Kopf mit „Gewicht;42,5 kg“ und „Leistung;…“ an der richtigen Stelle, Spalten `v_m/s;f_m/s2;P_W`, P mit
  1 Stelle, v weiterhin 5

**Angepasste Erwartungen** (freigegeben, nur Hanteltraining bzw. neue Kurven-Einträge):
- `RecordingTest`, `CsvExportTest`, `LastMeasurementStoreTest`: Hanteltraining hat 3 Werte je Zeile statt 1, Beschriftungen
  „v“, „f“, „P“, Gewicht in `ExportInfo`
- `MeasurementFileTest`:
  - Hilfsfunktionen für Hanteltraining
  - Datei-Baukasten mit dem Layout von Version 2; die Version-55-Datei bleibt bei `labels_mismatch`
  - `curvesNotMatchingTheViewAreUnreadable` mit 3 Beschriftungen, damit weiter `curves_mismatch` geprüft wird
- `ChartCursorTest`: Name von v ist „v“ statt „Z“
- `DisplayStoreTest`: `notStored` = `[F, P, AABS, S]`. **Zusätzlich** (nicht in der Planliste, gleiche Art): In
  `storedValuesAreKept` stehen F und P mit im gespeicherten Satz, sonst wären sie „nicht gespeichert“. Die Prüfungen selbst
  sind unverändert.

---

## 3. Golden-Test (v bit-identisch)

- Testdaten: `app/src/test/resources/barbell/accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv` (Stoßen 67,5 kg,
  2 Wiederholungen, 8872 Werte, mit Ruhen und zwei Drehraten-Anschlägen).
- Die erwartete v-Folge habe ich **vor jeder Code-Änderung** mit dem unveränderten `VelocityTracker` (Version 61)
  erzeugt: 8872 Werte als double-Bits in Hex in `…_v_expected.txt`. Plausibel: an Wert 1900 ≈ 1,76 m/s. Den einmaligen
  Erzeuger habe ich danach gelöscht; im Produktionscode gibt es keinen Testhaken.
- `VelocityGoldenTest` vergleicht Wert für Wert **bit-genau**. Ergebnis:
  - grün vor der Änderung (Gegenprobe des Tests selbst),
  - **grün nach allen Änderungen**.

---

## 4. Am Gerät (S20)

- Nur das S20 war angeschlossen. `installDebug` ist erfolgreich, und die App startet als „62 (Dev)“.
- Logcat beim Start zeigt die neuen Zeilen wie erwartet:
  ```
  DISPLAY load visible=ay,v,s (first start: f,p)
  VIEW load barbell
  WEIGHT load 40.00 kg (first start)
  ```
  Bestehende Geräte bekommen also v gewählt, und das Gewicht steht beim ersten Start auf 40,0 kg.
- **Nicht durchgeführt:** Der Bildschirm des S20 war aus (Doze), der Sperrbildschirm aktiv (`isKeyguardShowing=true`). Die
  App ging sofort in den Hintergrund. Zum Entsperren müsste ich den Sperrbildschirm bedienen. Das ist eine Eingabe außerhalb
  der App und nach CLAUDE.md nicht erlaubt. Darum fehlen:
  - die Screenshots von Version 62 (Hanteltraining mit Sensor aus und an, Ziffernfeld offen, P gewählt, die anderen Profile
    zum Vergleich). Die „Vorher“-Bilder aus dem Auszug liegen in `claude/daten/story72/hanteltraining_1.png` und `_2.png`.
  - die Kontrolle „keine Zeile `UI side bar does not fit`“ mit dem Gewichtsblock.
  - die Messung mit dem Sensor. Ob der Sensor erreichbar gewesen wäre, ist nicht geprüft.
- **Was Manfred tun muss:** S20 entsperren, die App öffnen (sie ist installiert) und die Abnahmetests aus dem Briefing
  durchgehen. Oder: entsperren und mir die Prüfung nach Schritt 12 erneut auftragen.

---

## 5. „Nicht ändern“: Bestätigung je Punkt

| Punkt | Eingehalten | Absichernde Tests (alle grün) | Ohne Test |
|---|---|---|---|
| **v:** Rechnung, Ruhe, Reset, Lage, Meldungen, Ereignisse, Logs, bit-identisch | ja. Im Tracker ist nur `f` als zusätzliches Feld am Ende dazugekommen | `VelocityTrackerTest` (11, unverändert), `AttitudeTest` (11), **`VelocityGoldenTest`** (8872 Werte bit-genau) | Meldungen und Logzeilen im ViewModel: unverändert im Code, am Gerät nicht geprüft (Gerät gesperrt) |
| **Andere Profile:** Kurven, Knöpfe, „mindestens eine sichtbar“ | ja. `toggle` und die Reparatur „keine sichtbar“ sind unverändert; die neue Regel greift nur bei `exclusiveCurves` (Hanteltraining) | `CurveVisibilityTest` (4 alte unverändert), `DisplayStoreTest` (6 alte, Erwartung `notStored` freigegeben angepasst) | Knöpfe in der Leiste: kein Test, keine Screenshots (Gerät gesperrt) |
| Andere Profile: Achsen | ja. Für Kurven ohne P gilt dieselbe Rechnung wie bisher (Mindestbreite 2, Standard −1 … +1) | `YAxisTest` (6 alte unverändert), `NiceTicksTest` (5) | – |
| Andere Profile: Sprungerkennung und -tabelle | ja, nicht angefasst | `JumpDetectorTest` (11), `JumpTableTest` (3) | – |
| Andere Profile: Kalibrierung | ja, nicht angefasst | `CalibrationCalculatorTest` (20), `CalibrationProcedureTest` (6), `AxisCalibrationCodecTest` (3) | – |
| Andere Profile: CSV- und `last_measurement.bin`-Inhalt | ja. Die CSV von Default und Reaktivsprung ist unverändert (Stellen weiter 5). Die Datei hat jetzt Version 2 mit 5 Bytes mehr (Gewicht-Feld leer). Inhalt und Lesbarkeit bleiben; alte Dateien (Version 1) werden weiter gelesen | `CsvExportTest` (Default/Sprung unverändert), `MeasurementFileTest` (Default/Sprung bit-gleich, neu: Version 1 bleibt lesbar), `RecordingTest` | – |
| **Ablese-Linie** | ja, nur `format` um P und F erweitert | `ChartCursorTest` (8 alte, Name „v“ angepasst) | Gesten: kein Test |
| **Zoom/Schwenken/Doppeltippen** | ja. `AccelChart` ist unverändert, nur `gesturesEnabled` ist bei offenem Ziffernfeld false | `TimeViewportTest` (7), `DecimatorTest` (7) | Gesten: kein Test |
| **Lebenslauf letzte Messung** | ja. Schreiben beim Stopp, Löschen bei Start und Profilwechsel und die Meldungen sind unverändert. Neu ist nur das zusätzliche Schreiben nach einer Gewichtsänderung (Entscheidung 3, auf demselben Weg) | `LastMeasurementStoreTest` (7), `MeasurementFileTest` | Ablauf im ViewModel: kein Test, am Gerät nicht geprüft |
| **Sensor-Einstellungen, Verbinden/Trennen, Status, Start/Stopp, Teilen** | ja. Einzige freigegebene Ergänzung: Start und Profilwechsel schließen ein offenes Ziffernfeld (V7) | `SensorSettingsTest` (3), `RateSetupTest` (13), `SampleRateTest` (4), `SensorCommandTest` (9), `ConnectRetryTest` (8), `ConnectionStatusTest` (7), `CsvExportTest` (Dateiname, Betreff) | Abläufe: kein Test |
| **Farben, Optik „Tartan“** | ja. Die bestehenden Farben sind unverändert, neu sind nur `PowerGreen` und `Scrim` | – | kein Test; Screenshots fehlen (Gerät gesperrt) |

---

## 6. Abweichungen und Hinweise

1. **`AccelChart` ist nicht geändert:** Das Clipping war schon da (siehe 1.), die freigegebene Änderung war unnötig.
2. **Rand oben bei P:** „oben wie bisher (+10 %)“ habe ich wie die bisherige Regel umgesetzt: 10 % **der Datenspanne**.
   - Bei −7000 … +1700 W ergibt das oben 2570 W und unten −2570 W.
   - Bei Sätzen mit starkem Absetzen ist oben also deutlich Luft.
   - Soll der Rand nur aus dem positiven Teil kommen (z. B. 1700 + 170), wäre das eine kleine Änderung in `YAxis.forPower`.
     Bitte entscheiden, falls gewünscht.
3. **Tests zu f/P am Tracker** liegen in der neuen `PowerTest`, nicht als Erweiterung von `VelocityTrackerTest`. So
   bleibt `VelocityTrackerTest` als Absicherung von v völlig unverändert.
4. **Namen:** Die Eingabelogik heißt `WeightEntry` (Plan: `WeightInput`), der Tastenbaustein `NumberPadKey` (Plan:
   `KeypadKey`). Das Verhalten ist wie geplant.
5. **`DisplayStoreTest.storedValuesAreKept`:** zusätzlich angepasst (F und P im gespeicherten Satz), siehe 2.
6. **Neue Gründe für unlesbare Dateien:** `no_weight` (Hanteltraining ohne Gewicht) und `bad_weight` (Wert außerhalb
   0,01 … 300 kg). Beides kann aus der App heraus nicht entstehen. Es ist die übliche Prüfung „keine stillen Ersatzwerte“.
7. **g_Ruhe während der ersten Ruhe:** Der Tracker kennt g_Ruhe erst, wenn die Ruhe endet. Während der allerersten Ruhe ist
   f darum 9,80665 · a·u (Formel „vor der ersten Ruhe“). P ist dort ohnehin 0, weil v = 0.
8. **Am Gerät nicht geprüft** (Sperrbildschirm), siehe 4.

**Fund nebenbei (nicht behoben):** Schlägt das Speichern des Gewichts fehl und wird danach die letzte Messung wieder
geladen, rechnet P mit dem Gewicht aus der Datei. Der Knopf zeigt dann das zuletzt eingegebene Gewicht. Das kommt nur bei
einem Speicherfehler vor, und es gibt dazu eine Meldung.

---

## 7. Dateien

**Geändert:**
- `app/build.gradle.kts`
- `DisplayStore.kt`, `MainActivity.kt`, `SensorScreen.kt`, `SensorViewModel.kt`
- `chart/ChartCursor.kt`, `chart/YAxis.kt`
- `measurement/CsvExport.kt`, `CurveVisibility.kt`, `MeasurementFile.kt`, `Recording.kt`, `VelocityTracker.kt`, `View.kt`
- `ui/Components.kt`, `ui/theme/Color.kt`, `res/values/strings.xml`
- Tests: `DisplayStoreTest`, `ChartCursorTest`, `YAxisTest`, `CsvExportTest`, `CurveVisibilityTest`,
  `LastMeasurementStoreTest`, `MeasurementFileTest`, `RecordingTest`

**Neu:**
- `WeightStore.kt`, `measurement/Power.kt`, `measurement/Weight.kt`, `res/drawable/ic_edit.xml`
- Tests: `BarbellCsv.kt`, `PowerTest`, `VelocityGoldenTest`, `WeightTest`, `app/src/test/resources/barbell/` (CSV und
  erwartete v-Folge)
- `claude/story72_4_bericht.md`

---

## Nachtrag 1 – oberer Rand der P-Achse nur aus dem positiven Teil (18.12.2026)

Freigabe Manfred, 18.12.2026 (zu 6.2).

**Neue Regel (nur P):**
- oben = Datenmaximum + 10 % des Datenmaximums
- unten = max(Datenminimum − 10 % der Spanne, −oben), wie bisher
- unter 200 W Breite: gleichmäßig nach oben und unten auf 200 W erweitert, wie bisher
- leerer Bereich −500 … +2000 W und Live-Regel (nur wachsen) unverändert
- ist das Datenmaximum ≤ 0, gilt die normale Regel wie für jede Kurve (wie bisher)

**Beispiele:**
| Daten | vorher | jetzt |
|---|---|---|
| −7000 … +1700 W | −2570 … +2570 | **−1870 … +1870** |
| −100 … +1700 W | −280 … +1880 | −280 … +1870 |
| 0 … 50 W | −75 … +125 | −100 … +100 |
| −3000 … +10 W | −311 … +311 | −100 … +100 |
| live 0 … 1000, dann −7000 … 1000 | −1800 … +1800 | −1100 … +1100 |

**Geändert:**
- `chart/YAxis.kt`: nur `forPower`.
- `chart/YAxisTest.kt`: die Erwartungen der fünf P-Tests an die neue Regel angepasst. Neue Tests gibt es nicht. Die Tests
  zu v, zu den anderen Kurven und zum leeren Bereich sind unverändert.

v und alle anderen Kurven und Profile sind nicht betroffen: `forData` ist unverändert.

**Version** bleibt 62.

**Testlauf:** 32 Klassen, **274 Tests, 0 Fehler** (die Zahl bleibt gleich, weil nur Erwartungen geändert wurden).

### Fehler am Gerät gefunden und behoben: leere P-Achse nach App-Neustart

- **Fehler:** Beim Neustart der App mit gewähltem P und ohne gespeicherte Messung zeigte die Achse −1 … +1 statt
  −500 … +2000 W (Screenshot `12_neustart.png`).
- **Ursache:** Beim Start wurde die y-Achse nie auf den leeren Bereich der sichtbaren Kurve gesetzt. Beim Wechsel der Kurve
  und des Profils funktionierte es.
- **Behebung:** `SensorViewModel.kt`, `init`: Nach dem Laden von Anzeige und Profil wird die Achse auf den leeren Bereich
  der gezeigten Kurven gesetzt. Eine danach geladene letzte Messung überschreibt ihn wie bisher. Die Änderung umfasst
  4 Zeilen.
- **Folge für die anderen Profile:** keine, denn ihr leerer Bereich ist −1 … +1, also derselbe Wert wie vorher.
- **Unit-Test:** Für die Startreihenfolge im ViewModel gibt es keinen. Am Gerät geprüft (`13_neustart_fix.png`, Log
  `DISPLAY y axis default -500.0..2000.0 (power, no data)`).
- **Bewertung:** Das ist ein Fehler in der Umsetzung von F9 in dieser Story, kein neuer Umfang.

---

## Am Gerät (nachgeholt) – S20, 18.12.2026

Version 62 (Dev) mit Nachtrag 1 installiert. Das S20 war entsperrt; alle Eingaben gingen nur an Accelerate im
Vordergrund (vor jedem Schritt geprüft: `mCurrentFocus` = `at.wima.accelerate`). Screenshots in
`claude/daten/story72/` (git-ignoriert).

| Bild | Was zu sehen ist | Ergebnis |
|---|---|---|
| `01_start.png` | erster Start mit 62: Hanteltraining, „Gewicht der Hantel 40,0 kg“ mit Stift, v gewählt, Kopf „Geschwindigkeit“ | wie geplant |
| `02_sensor_aus.png` | Sensor nicht gefunden; Gewichtsblock und v/P passen in die Seitenleiste | wie geplant |
| `03_ziffernfeld.png` | Ziffernfeld offen: abgedunkeltes Diagramm, Tasten 0–9, „,“, ⌫, Feld „40,0 kg“, Übernehmen/Abbrechen | wie geplant |
| `04_eingabe_67_5.png` | Eingabe 6, 7, „,“, 5: Feld zeigt „67,5 kg“ (erste Ziffer ersetzt den Wert, F8); der Knopf rechts zeigt noch 40,0 | wie geplant |
| `05_P_gewaehlt.png` | nach Übernehmen: Knopf „67,5 kg“; P gewählt: Kopf „Leistung“, Achse „P [W]“ −500 … 2000 (F9) | wie geplant |
| `06_nach_zurueck.png` | Ziffernfeld offen, „9“ getippt, Zurück-Taste: Feld zu, Gewicht bleibt 67,5 (F5, Log `reason=back`) | wie geplant |
| `07_profilmenue.png` | Profilmenü über dem Diagramm | wie geplant |
| `08_default.png`, `09_reaktivsprung.png`, `10_rohwerte.png` | die anderen Profile zum Vergleich: kein Gewichtsblock, Aufbau wie bisher | unverändert |
| `11_zurueck_hantel.png` | zurück zu Hanteltraining: P weiter gewählt, 67,5 kg | wie geplant |
| `12_neustart.png` | App-Neustart: 67,5 kg und P gespeichert, **aber Achse −1 … 1** | Fehler, siehe Nachtrag 1 |
| `13_neustart_fix.png` | nach der Behebung: Neustart zeigt −500 … 2000 W | behoben |
| `14_messung_live.png` | Messung läuft: P live, Profilwahl und Gewichtsknopf gesperrt (grau) | wie geplant |
| `15_stift_waehrend_messung.png` | Tippen auf das Gewicht während der Messung: kein Ziffernfeld | wie geplant |
| `16_gestoppt_P.png` | gestoppt: 1584 Werte · 7,9 s · 199,2 Hz; P = 0 W, Achse −100 … 100 (Mindestbreite 200 W) | wie geplant |
| `17_gestoppt_v.png` | Gewicht auf 80 und zurück auf 67,5 geändert: Meldung „Leistung neu berechnet mit 67,5 kg“; v gewählt | wie geplant |

**Messung mit dem Sensor:**
- **Erreichbarkeit:** Zuerst war der Sensor nicht erreichbar (nicht gefunden; einmal gefunden mit rssi −94, dann zweimal
  Status 133). Nach dem App-Neustart war er erreichbar (rssi −74) und verband sich.
- **Messung:** 7,95 s bei 199 Hz. Der Sensor lag still, darum v = 0 und P = 0 (Log
  `WEIGHT recompute n=1584 weight_kg=80.00 p_min_w=0.0 p_max_w=0.0`).
- **Nicht geprüft:** eine Messung mit Bewegung, also ein echter P-Verlauf, die Achse bei Absetzen und das Ablesen. Das
  muss Manfred mit der Hantel machen.

**Logcat (gesamte Sitzung):**
- keine Fehlerzeile (E/F) des App-Prozesses
- kein `AndroidRuntime`
- **keine Zeile „UI side bar does not fit“**
- Die Zeilen `E BtGatt.GattService: [GSIM LOG] … SCAN_START/STOP` stammen vom Bluetooth-Dienst des Systems und sind
  Samsung-Protokollzeilen, keine Fehler der App.

**Stand am Ende:** Hanteltraining, v gewählt, Gewicht 67,5 kg, eine gestoppte Ruhemessung liegt als letzte Messung vor,
Sensor verbunden.

**Für Manfred:**
- Mit der Hantel einen Satz messen und prüfen:
  - Die P-Kurve ist grün.
  - Beim Absetzen läuft die Kurve unten aus dem Bild, die Achse reicht unten höchstens so tief wie oben.
  - Die Ablese-Linie zeigt den echten Wert in W.
- Danach teilen und in der CSV die Kopfzeilen „Gewicht“ und „Leistung“ sowie die Spalten `f_m/s2` und `P_W` ansehen.
