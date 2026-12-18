# Story 72 – Leistung im Hanteltraining (Plan)

Stand 17.12.2026, Modus auto. Antwort auf `claude/story72_2_briefing.md`. **Es ist nichts umgesetzt.** Ich habe nur gelesen
und gerechnet: V8 lief als Python-Auswertung im Scratchpad, das Repo blieb unberührt. Geschrieben habe ich nur diese Datei.
Code-Stand: `1a77e2d 61: Story A60 - Prozess-Nachzug aus der Stopwatch`. Neu und unversioniert sind nur `story72_1_auszug.md`
und `story72_2_briefing.md`.

Zusätzlich gelesen: Prototyp „Ziffernfeld“ (Canvas-Artefakt, `project/Main.dc.html`), `CurveVisibility.kt`, `UiMessage.kt`,
`newExportInfo` im ViewModel, `claude/daten/messprotokoll20261125.md`, die Tests, die Hanteltraining oder Kurvenlisten
berühren. Pfade unten relativ zu `app/src/main/java/at/wima/accelerate/`, sofern nicht anders angegeben.

---

## V1 f in der Aufzeichnung

**Vorschlag: f als verborgene Kurve `F` (`inChart = false`), wie `AABS` im Reaktivsprung.** P wird als eigene, sichtbare
Kurve `P` abgelegt.

- `Curve`: neue Einträge direkt nach `V`, in der Reihenfolge `V, F, P`:
  - `F("f", R.string.curve_f, View.BARBELL, "f_m/s2", inChart = false)`
  - `P("p", R.string.curve_p, View.BARBELL, "P_W")`

  Damit gilt `View.BARBELL.curves = [V, F, P]` und `chartCurves = [V, P]`.
- `VelocityTracker.next` gibt zusätzlich f heraus: `Step(v, f, events)`. Gerechnet wird f in der neuen reinen Funktion
  `Power.specificForce(au, gravity)`:
  - `9,80665 · (au − g + 1)`, wenn g bekannt ist,
  - sonst `9,80665 · au`.

  Der Tracker übergibt dafür nur `au` und `gravity`, die er ohnehin schon hat. **Der v-Pfad bleibt Zeile für Zeile
  unverändert**: gleiche Reihenfolge der Rechenschritte, keine neue Rundung, keine neue Verzweigung vor `v`.
- `P = Power.of(massKg, f, v) = m · f · v`, ebenfalls eine reine Funktion.
- `recordSample` (Hanteltraining) schreibt `doubleArrayOf(step.v, step.f, Power.of(m, step.f, step.v))`.

**Begründung:**
- Das Muster ist erprobt (`AABS`): Die Kurve wird aufgezeichnet und gespeichert, aber nicht gezeichnet, hat keinen Knopf
  und erscheint nicht im Ablese-Kästchen (`ChartCursor.rows` überspringt `!inChart`).
- `Recording`, `MeasurementFile` und `CsvExport` brauchen für f **keinen Sonderweg**, weil sie über `curves` laufen.
- Ein eigenes Feld in `Recording` müsste in Datei, CSV und Tests einzeln nachgezogen werden.

**Folge für die CSV:** f erscheint automatisch als Spalte `f_m/s2` vor `P_W`, so wie `AABS` heute als Spalte erscheint.
Das Briefing nennt nur `P_W`, deshalb **D1 / F1**.

**Neu rechnen mit anderem Gewicht:** P liegt als Kurvenwert vor. `Recording.setValue` macht min/max aber nur größer
(Kommentar Story 53). Bei kleinerem Gewicht wäre die y-Achse dann zu groß. Dazu kommt: Die gestoppte Aufzeichnung wird im
Hintergrund gespeichert (`saveLastMeasurement`), eventuell auch gerade geteilt (`shareExecutor`). Sie darf auf dem
Haupt-Thread nicht verändert werden.

Deshalb **neue Methode `Recording.withValues(curve, values): Recording`**. Sie baut eine **neue** Aufzeichnung über
`add()` in der Originalreihenfolge (wie `MeasurementFile.read`), ersetzt nur die Werte von `curve` und bestimmt min/max
genau. Die alte Aufzeichnung bleibt unverändert. Für Default und Reaktivsprung ändert sich nichts.

---

## V2 Kurven im Hanteltraining (v / P, genau eine sichtbar)

- **Knöpfe:** `chartCurves(BARBELL) = [V, P]`. Damit fällt „fest“ (`curves.size == 1`) für das Hanteltraining von selbst
  weg. Der Reaktivsprung (`[S]`) bleibt fest, Default unverändert.
  - Neue Beschriftung von V: `R.string.curve_v = "v"` statt `curve_z`. P: `R.string.curve_p = "P"`. F bekommt `curve_f = "f"`.
    Das wird nur in Datei und Log verwendet (`curveLabels`).
- **Auswahl:** `View` bekommt die Eigenschaft `exclusiveCurves` (nur `BARBELL = true`). Neue reine Funktion
  `CurveVisibility.select(visible, curve)`:
  - Ergebnis `Changed(visible − andere Kurven der Ansicht + curve)` oder `AlreadySelected`.
  - In `SensorViewModel.toggleCurve`: Für eine exklusive Ansicht wird `select` aufgerufen. `AlreadySelected` erzeugt nur
    eine Logzeile, keine Meldung („Antippen des gewählten ändert nichts“).
  - **Für alle anderen Ansichten läuft der bisherige Weg `CurveVisibility.toggle` unverändert**, samt Meldung
    „Mindestens eine Kurve muss sichtbar sein“.
- **Persistenz:** wie heute in `DisplayStore`, Datei `display`, Schlüssel `show_v` und neu `show_p` (dazu `show_f`, immer
  false, weil `save` alle `Curve.entries` schreibt).
  - Erster Start: `FIRST_START` enthält V, nicht P. Damit ist v gewählt.
  - Bestehende Geräte haben `show_v = true` gespeichert und `show_p` fehlt. Ergebnis: v.
- **Reparatur beim Laden** (`DisplayStore.resolve` → `CurveVisibility.repair`): Die bestehende Regel „keine sichtbar →
  Startkurven“ bleibt für alle Ansichten. **Neu, nur für exklusive Ansichten:** Sind mehrere sichtbar, bleibt die erste
  sichtbare in der Reihenfolge von `Curve` (also v). Das wird gespeichert und geloggt, wie die bestehende Reparatur.
- **Überschrift und y-Titel** im Hanteltraining richten sich nach der sichtbaren Kurve:
  - V: `curves_heading_velocity` / `axis_velocity`
  - P: neu `curves_heading_power = "Leistung"` / `axis_power = "P [W]"`
- **Während der Messung** sind die Knöpfe heute in Default schaltbar. Im Hanteltraining bleibt das so: Umschalten v/P geht
  auch live, und P wird live mitgezeichnet (siehe A3).
- **Andere Profile unberührt:** `toggle` und `repair` (Teil „keine sichtbar“) bleiben im Code unverändert. Die neue
  Mehrfach-Regel greift nur bei `exclusiveCurves`. `CurveVisibilityTest` und `DisplayStoreTest` bleiben grün. Eine Erwartung
  ändert sich nur wegen der neuen Kurven-Einträge, siehe V9.

---

## V3 `last_measurement.bin` Version 2

**Layout Version 2:** gleich wie Version 1, mit zwei Unterschieden:
1. `VERSION = 2`.
2. Direkt nach `endText` steht das **Gewicht**: `writeBoolean(weight != null)`, dann `writeInt(hundredthsKg)` (0, wenn null).
   Gespeichert wird als ganze Zahl in 1/100 kg, also genau, ohne Rundungsfrage (siehe V5).
   `ExportInfo` bekommt dafür `weight: Weight?` (nur im Hanteltraining gesetzt).

Kurven je Wert: Hanteltraining `v, f, P` als double-Bits, sonst unverändert. Größe je Wert im Hanteltraining:
8 (Zeit) + 3 · 8 (v, f, P) + 9 · 4 (Rohwerte) = **68 Bytes** (heute 52). Bei 8872 Werten (89 s, 100 Hz) sind das ≈ 603 kB statt 461 kB.
Default (4 Kurven) und Reaktivsprung (2 Kurven) bleiben bei 76 bzw. 60 Bytes je Wert.

**Version-1-Dateien:** Zwei Wege, ich entscheide nicht selbst → **F2**:
- **(a) Empfehlung:** Der Leser nimmt Version 1 **und** 2 an. Version 1 hat kein Gewichtsfeld. Eine Hanteltraining-Datei der
  Version 1 fällt trotzdem heraus, weil ihre Kurven `[v]` nicht zu `[v, f, p]` passen (`labels_mismatch`). Das ist genau die
  Entscheidung 8 des Briefings, mit der Meldung „Letzte Messung nicht lesbar – verworfen“. Eine gespeicherte **Default- oder
  Reaktivsprung-Messung bleibt beim Update erhalten** (Story 62, „Nicht ändern“).
- **(b)** Nur Version 2 annehmen. Dann fällt beim Update auch eine gespeicherte Default- oder Reaktivsprung-Messung einmal weg
  (`unknown_version`). Das berührt den „Lebenslauf der letzten Messung“ der anderen Profile.

**Nach einer Gewichtsänderung** wird die Datei neu geschrieben, **auf demselben Weg wie beim Stopp**:
`saveLastMeasurement(neueAufzeichnung, neueInfo)` im selben Hintergrund-Thread (`lastExecutor`), mit `.tmp`, sync und
Umbenennen. Die Logzeile ist dieselbe: `LAST save ok …`.

Weil eine **neue** Aufzeichnung entsteht (V1), kann ein noch laufendes Speichern der alten nicht gestört werden. Die
Reihenfolge stimmt, denn `lastExecutor` arbeitet Aufträge nacheinander ab: Das neue Speichern überschreibt das alte.

---

## V4 CSV

**Kopf im Hanteltraining** (neu sind die Zeilen 11 und 13):
```
 1 App;Accelerate 62 (Dev)
 2 Start;…
 3 Profil;Hanteltraining
 4 Rate gewählt;100 Hz
 5 Rate gemessen;99,328 Hz
 6 Werte;8872
 7 Dauer;89,310 s
 8 Sensor;E3:17:5F:C3:71:CA
 9 Bandbreite (Register 0x1F);0x04
10 Kalibrierung;nicht verwendet
11 Gewicht;42,5 kg
12 Geschwindigkeit;v senkrecht = …            (unverändert)
13 Leistung;P = m · f · v mit m = Gewicht, f = 9,80665 m/s² · (a·u − g_Ruhe + 1), vor der ersten Ruhe f = 9,80665 m/s² · a·u; P = 0, wo v = 0
14 Ende;Stopp
```
- Gewicht mit mindestens 1 und höchstens 2 Nachkommastellen: „42,5 kg“, „1,25 kg“, „85,0 kg“. So zeigt es auch der Prototyp.
- Den Wortlaut der Zeile „Leistung“ schlage ich vor (**F3**). Er enthält kein `;`, wie „Geschwindigkeit“.

**Spalten:**
```
i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;v_m/s;f_m/s2;P_W
```
`f_m/s2` nur, wenn D1/F1 freigegeben wird. Sonst wird f in der CSV ausgelassen (über ein Merkmal an der Kurve, z. B. `csvColumn = null`).

**Stellen:** Heute haben alle Kurvenspalten 5 Stellen (`ACCEL_DECIMALS`). Neu bekommt `Curve` das Feld
`csvDecimals` (Vorgabe 5): **P 1 Stelle**, f 5 Stellen (wie die anderen). v, Default- und Reaktivsprung-Spalten bleiben bei 5,
ihr Inhalt ist unverändert. Andere Spalten wie bisher: `t_s` und `empfang_s` 4, Beschleunigung 5, Drehrate und Winkel 3.

---

## V5 Gewicht

- **Reine Klasse `measurement/Weight.kt`:**
  - `Weight(hundredthsKg: Int)`, gültig 1 … 30 000 (0,01 … 300,00 kg).
  - `kg: Double` für die Rechnung, `text()` → „42,5“ bzw. „1,25“ (mindestens 1, höchstens 2 Stellen, Dezimalkomma).
  - `FIRST_START = Weight(4000)` (40,0 kg).
- **Reine Eingabelogik `WeightInput`:**
  - Tasten: Ziffer, Komma, ⌫.
  - `parse(text)` → `Ok(Weight)` oder `Invalid(reasonDe)` mit diesen Gründen:
    - leer → „Zahl eingeben“
    - 0 → „größer als 0 kg eingeben“
    - über 300 → „höchstens 300 kg“
    - mehr als 2 Nachkommastellen → „höchstens 2 Nachkommastellen“

    Meldung: „Ungültiges Gewicht – <Grund>“, als Hinweis (`UiMessage.error`, das ist der dunkle Stil „Fehler oder Hinweis“).
- **Store `WeightStore`** nach dem Muster von `RateStore`/`ViewStore`: Datei `barbell`, Schlüssel `weight_hundredths_kg` (Int),
  `commit()`, `WRONG_TYPE`-Schutz.
- **Laden beim Start** in `SensorViewModel.init` (wie `loadRate`):
  - nichts gespeichert → `WEIGHT load 40.00 kg (first start)`
  - gültig → `WEIGHT load 42.50 kg`
  - unlesbar (falscher Typ oder außerhalb 1 … 30 000) → `WEIGHT load invalid value=… -> 40.00 kg` und auf dem Bildschirm
    „Gespeichertes Gewicht ungültig – 40,0 kg gesetzt“. Das folgt der Regel „keine stillen Ersatzwerte“. `RateStore` loggt in
    diesem Fall heute nur, deshalb **A4**.
- **Speichern:** bei „Übernehmen“. Logzeile `WEIGHT set 42.50 kg saved ok=true`. Schlägt das Speichern fehl, kommt die Meldung
  „Gewicht übernommen, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App“ (Wortlaut wie bei Rate und Ansicht).

---

## V6 Ziffernfeld

**Ort:** über der Zeichenfläche, im selben `Box` wie heute die Kalibrier-Karte (`SensorScreen`, Z. 162–229). Aufbau:
- Eine **Abdeckung** über die ganze Diagrammfläche (unter der Kopfzeile), halbtransparent anthrazit wie im Prototyp
  (`rgba(31,41,51,0.28)`).
- Darin mittig eine weiße Karte, ≈ 300 dp breit, Ecken 14 dp.
  - Links ein 3×4-Raster: 7 8 9 / 4 5 6 / 1 2 3 / „,“ 0 ⌫, je 44 dp hoch, 3 dp Abstand.
  - Rechts „Gewicht der Hantel“ (13 sp, grau), die Anzeige „… kg“ (Monospace, 2 dp Rahmen, 44 dp), freier Platz, dann
    `PrimaryButton` „Übernehmen“ und `SecondaryButton` „Abbrechen“.
  - Höhe ≈ 4 · 44 + 3 · 3 + 2 · 10 ≈ **205 dp**. Die Diagrammfläche am S20 ist ≈ 276 × 507 dp, das passt.
- Zustand im ViewModel (`ui.weightEntry`: null oder der Eingabetext), nicht im Composable. So bleibt er bei einer Neuzusammensetzung
  erhalten, und das ViewModel kann das Feld schließen.

**Zoom, Schwenken, Ablese-Linie:** Eingaben dürfen nicht ins Diagramm gelangen. Dafür zwei Sicherungen:
1. Die Abdeckung liegt über dem `Canvas` und nimmt **alle** Zeigerereignisse selbst an. Ein eigenes `pointerInput`
   verbraucht jedes Ereignis; ein Tippen auf die Abdeckung neben der Karte bewirkt nichts (**F4**).
2. Solange das Feld offen ist, bekommt `AccelChart` `gesturesEnabled = false`. Damit sind Zoom, Schwenken, Doppeltippen und die
   Ablese-Linie aus, auch wenn ein Ereignis doch durchkäme. **`AccelChart` selbst wird nicht geändert.** Es wird nur der
   bestehende Parameter anders belegt.

Eine gesetzte Ablese-Linie bleibt stehen. Sie wird unter der Abdeckung weiter gezeichnet und zeigt nach „Übernehmen“ den neuen
P-Wert.

**Rechte Leiste am S20** (200 dp breit, ≈ 336 dp hoch, aus dem Auszug):
- Neu unter Start/Teilen: „Gewicht der Hantel“ (13 sp ≈ 18 dp) + 5 dp + Knopf 44 dp ≈ **67 dp**, mit Abständen ≈ **73 dp**.
- Freie Fläche heute: ≈ 137 dp (nicht verbunden), ≈ 180 dp (verbunden, „Verbinden“ fällt weg).
- Danach bleiben ≈ **64 dp** bzw. ≈ **107 dp** frei. **Die Leiste scrollt nicht** (Story 56). Die bestehende Logzeile
  „UI side bar does not fit …“ bleibt die Kontrolle. Am Gerät prüfe ich beide Fälle (Sensor aus und an) und mache Screenshots.
- Platz wie im Prototyp: Der Gewichtsblock sitzt **mittig in der freien Fläche** (`Spacer(weight)` darüber und darunter).
  Überschrift und Knöpfe bleiben unten.
- Der Gewicht-Knopf ist ein neuer Baustein `WeightButton` in `ui/Components.kt`, im Stil des `SecondaryButton`:
  - weiß, 2 dp anthrazit, 12 dp Ecken, 44 dp hoch, volle Breite,
  - Wert in Monospace fett ≈ 19 sp links, Stift-Symbol 18 dp rechts. Das Stift-Symbol ist eine neue Vektorgrafik `ic_edit`
    wie `ic_share`.
  - Gesperrt: grau wie die anderen deaktivierten Knöpfe.
- Der Gewichtsblock erscheint **nur im Hanteltraining**.

---

## V7 Neu rechnen nach einer Gewichtsänderung

Ablauf `SensorViewModel.confirmWeight()` bei „Übernehmen“:
1. `WeightInput.parse(text)` liefert `Invalid` → Meldung „Ungültiges Gewicht – …“, das Feld bleibt offen, Log `WEIGHT entry invalid reason=…`.
2. Gültig → Feld schließen. Ist das Gewicht gleich dem alten: nur Log `WEIGHT unchanged`, keine Meldung, nichts neu rechnen (**A5**).
3. Neues Gewicht speichern (V5) und in `ui.weight` setzen.
4. Gibt es eine gestoppte Aufzeichnung des Hanteltrainings (`recording != null`, `!measuring`):
   - `P[i] = Power.of(m, f[i], v[i])` für alle i aus den gespeicherten f und v
   - `recording = rec.withValues(Curve.P, P)`
   - `exportInfo = info.copy(weight = neu)`
   - `yAxis.recompute(...)`, `chartVersion + 1`
   - Meldung „Leistung neu berechnet mit 45,0 kg“
   - Log `WEIGHT recompute n=… weight_kg=45.00 p_max_w=… p_min_w=…`
   - `saveLastMeasurement(...)` (V3)

   Teilen bleibt verfügbar und nimmt danach die neue Aufzeichnung.
5. Keine Messung da → nur gespeichert. Der Knopf zeigt den neuen Wert, keine Meldung. Log `WEIGHT recompute skipped reason=no_measurement`.

**Feld während einer Messung verhindern** (darf nicht vorkommen):
- Der Gewicht-Knopf ist gesperrt bei `measuring` oder `startPending` (wie das Profil-Menü).
- `openWeightEntry()` im ViewModel prüft dasselbe noch einmal. Abgelehnt wird mit Log `WEIGHT entry ignored reason=measuring`.
- **Start schließt ein offenes Feld.** `startMeasurement` setzt `weightEntry = null`, bevor die Messung beginnt. Log
  `WEIGHT entry closed reason=start`. Das macht auch der Prototyp so. Der Start-Knopf in der Leiste liegt nicht unter der Abdeckung.
- Auch ein **Profilwechsel** schließt das Feld (Log `reason=view_change`).
- `confirmWeight()` und jede Taste werden bei `measuring` abgelehnt, mit Logzeile. Das ist doppelt gesichert, falls es doch einmal vorkommt.
- Zurück-Taste von Android bei offenem Feld: siehe **F5**.

---

## V8 Plausibilität mit echten Daten

**Datei:** `claude/daten/accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv`. Laut `messprotokoll20261125.md` ist das
**Stoßen, 67,5 kg, 2 Wiederholungen**. Der Satz ist also eindeutig zuzuordnen.

**Vorgehen:** Python im Scratchpad. Die Regel des heutigen `VelocityTracker` wird über die Rohspalten nachgespielt
(Ruhe, g_Ruhe, Drehraten-Anschlag, Δt = 1/100). Dazu kommen f nach Briefing und P = 67,5 · f · v.
- **Gegenprobe:** Das nachgespielte v weicht bis zum ersten Anschlag höchstens **1,2·10⁻⁵ m/s** von der Spalte `v_m/s` der CSV
  ab. Grund: Rundung der CSV auf 5 Stellen. Die Datei stammt aus Version 56, also vor der Anschlag-Regel. Nach dem Anschlag
  rechnet die heutige Regel mit v = 0, die CSV läuft weg.
- **Zeiten:** in s als `i / gemessene Rate` (99,328 Hz), so wie die App sie im Diagramm zeigt.

| Phase (Stoßen = Umsetzen + Ausstoß) | Zeitraum [s] | v-Spitze | t(v) | P-Spitze bis zur v-Spitze | t(P) | Abstand P − v |
|---|---|---|---|---|---|---|
| Wdh. 1 Umsetzen | 18,28–20,37 | 1,80 m/s | 19,09 | **1645 W** | 19,01 | **−0,08 s** |
| Wdh. 1 Aufstehen aus der Hocke | 20,90–22,65 | 0,73 m/s | 21,21 | 576 W | 21,17 | −0,04 s |
| Wdh. 1 Ausstoß | 26,17–28,76 | 1,71 m/s | 26,95 | **1669 W** | 26,89 | **−0,06 s** |
| Wdh. 2 Umsetzen | 72,40–74,70 | 1,74 m/s | 73,29 | **1460 W** | 73,21 | **−0,08 s** |
| Wdh. 2 Aufstehen aus der Hocke | 74,85–76,80 | 0,82 m/s | 75,29 | 656 W | 75,26 | −0,03 s |
| Wdh. 2 Ausstoß | 80,07–81,45 | 1,74 m/s | 80,85 | **1721 W** | 80,79 | **−0,06 s** |

„Aufstehen aus der Hocke“ ist meine Deutung der dritten Aufwärtsphase (v 0,7–0,8 m/s zwischen Umsetzen und Ausstoß), nicht
aus dem Protokoll.

**Bewertung:**
- Die P-Spitze liegt immer **30–80 ms vor** der v-Spitze. Das ist physikalisch richtig: Am v-Maximum ist die Beschleunigung 0,
  also f ≈ g, und die Leistung fällt schon.
- Größenordnung 1,5–1,7 kW bei 67,5 kg und ≈ 1,75 m/s ist plausibel (m · g · v ≈ 1,16 kW plus Beschleunigungsanteil).

**Auffälligkeiten (nur gemeldet, nichts entschieden):**
- **N1 Spitze beim Umfassen:** Im Umsetzen von Wdh. 1 gibt es **nach** der v-Spitze einen kurzen Ausschlag
  auf **1791 W bei 19,28 s** (f ≈ 17 m/s² für ≈ 20 ms bei v ≈ 1,3 m/s). Gemeint ist der Moment, in dem die Stange auf den
  Schultern aufgefangen wird. Er ist größer als die „echte“ Zugspitze (1645 W). Wer nur das Maximum der Kurve abliest, liest dann
  diesen Ausschlag. Mit der Ablese-Linie sieht man es (keine Kennzahl, Briefing).
- **N2 Absetzen dominiert die Achse:** Beim Absenken bzw. Ablegen nach dem Ausstoß, vor dem Drehraten-Anschlag, wird P
  stark negativ: bis **≈ −7030 W (30,8 s)** und **≈ −7060 W (84,7 s)**, bei v bis −2,7 … −3,0 m/s.
  Die y-Achse für P reicht dann von ≈ −7700 bis +2000 W, und die positiven Zugspitzen nehmen nur ≈ ein Fünftel der Höhe ein.
  Zoom geht nur in der Zeit. Negative Leistung zu zeigen ist entschieden (Entscheidung 5). Ob die Achse dafür eine Regel braucht,
  ist **F6**. Ich schlage nichts vor, was die Entscheidung umgeht.
- **N3 Zeitbasis:** v und f rechnen mit Δt = 1/gewählte Rate (100 Hz), die Zeitachse mit der gemessenen (99,33 Hz). Das ist
  0,7 %, wie heute bei v. Für P ändert sich dadurch nichts.

Das Skript bleibt im Scratchpad (`…\scratchpad\s72\power.py`) und kommt nicht ins Repo.

---

## V9 Tests

### Bestehende Tests je „Nicht ändern“-Punkt

| Punkt | Absichernde Tests | Lücke |
|---|---|---|
| **v** bit-identisch (Rechnung, Ruhe, Reset, Lage, Ereignisse) | `VelocityTrackerTest` (11), `AttitudeTest` (11); **neu:** Vergleich über aufgezeichnete CSV (unten) | Meldungen und Logzeilen im ViewModel: **kein Test**, Prüfung am Gerät |
| **Andere Profile**: Kurven, Knöpfe, „mindestens eine sichtbar“ | `CurveVisibilityTest` (4), `DisplayStoreTest` (6) | Knöpfe in der Leiste: **kein Test** |
| Andere Profile: Achsen | `YAxisTest` (6), `NiceTicksTest` (5) | – |
| Andere Profile: Sprungerkennung und -tabelle | `JumpDetectorTest` (11), `JumpTableTest` (3) | – |
| Andere Profile: Kalibrierung | `CalibrationCalculatorTest` (20), `CalibrationProcedureTest` (6), `AxisCalibrationCodecTest` (3) | – |
| Andere Profile: CSV- und Datei-Inhalt | `CsvExportTest` (Default-/Sprung-Fälle), `MeasurementFileTest` (Default/Sprung bit-gleich, CSV aus gelesener Datei), `RecordingTest` (17) | – |
| **Ablese-Linie** | `ChartCursorTest` (8) | Gesten (Setzen/Ziehen/Ausblenden): **kein Test** |
| **Zoom/Schwenken/Doppeltippen** | `TimeViewportTest` (7), `DecimatorTest` (7) | Gesten: **kein Test** |
| **Lebenslauf letzte Messung** | `LastMeasurementStoreTest` (7), `MeasurementFileTest` (14) | Ablauf im ViewModel (Löschen bei Start/Profilwechsel, Meldungen): **kein Test**, Prüfung am Gerät |
| **Sensor-Einstellungen** je Profil | `SensorSettingsTest` (3), `RateSetupTest` (13), `SampleRateTest` (4), `SensorCommandTest` (9) | – |
| Verbinden/Trennen, Status | `ConnectRetryTest` (8), `ConnectionStatusTest` (7) | Ablauf: **kein Test** |
| Start/Stopp, Teilen-Ablauf | `CsvExportTest` (Dateiname, Betreff) | Ablauf und Teilen-Ordner: **kein Test** |
| Farben, Optik „Tartan“ | **kein Test** | Screenshots vorher/nachher |

### Bestehende Tests, die angepasst werden müssen (nur Hanteltraining oder neue Kurven-Einträge)

Keiner davon prüft etwas, das unter „Nicht ändern“ steht. Ihre Erwartung hängt aber an „Hanteltraining = 1 Kurve, Beschriftung Z“
oder an der Liste aller Kurven:
- `RecordingTest`: Z. 88–94, 126, 143–156, 175. Hanteltraining hat 3 statt 1 Kurve (Werte-Arrays mit 3 Einträgen).
- `CsvExportTest`: Hilfsfunktionen `barbell(...)`, Beschriftung `listOf("Z")` und `barbellHeadColumnsAndLineCount`
  (2 neue Kopfzeilen, neue Spalten).
- `MeasurementFileTest`:
  - Hilfsfunktionen für Hanteltraining,
  - `otherVersionIsUnreadable` (je nach F2),
  - der Datei-Baukasten Z. 220–235 (Version-55-Datei) bekommt das Version-2-Layout. Die Erwartung `labels_mismatch` bleibt.
- `LastMeasurementStoreTest`: Hilfsfunktion `rec(n)` mit 3 Werten.
- `ChartCursorTest`: Namenstabelle `Curve.V to "Z"` → `"v"`, die Zeile im Hanteltraining-Fall heißt „v“ (Briefing, Entscheidung 4).
- `DisplayStoreTest` Z. 57: `notStored` wird `[F, P, AABS, S]` statt `[AABS, S]`, weil die neuen Kurven keinen gespeicherten
  Wert haben. Das ist **eine Erwartung in einem Test, der „mindestens eine sichtbar“ absichert**. Das Verhalten für Default
  und Reaktivsprung ändert sich nicht, nur die Liste wird länger. Ich melde es hier wie verlangt.

### Neue Tests (Vorschlag)

- **`PowerTest`:**
  - f mit g_Ruhe, f vor der ersten Ruhe, P = m·f·v nachgerechnet, v = 0 → P = 0 (auch bei negativem f: kein „−0“-Problem in
    Anzeige und CSV, Wert 0 oder −0 dokumentiert).
- **`VelocityTrackerTest`, Erweiterungen:**
  - Ruhe → f = 9,80665 · (a·u − g + 1) ≈ 9,81 bei a·u = g und P = 0
  - konstante Beschleunigung → f konstant, P(i) = m · f · v(i)
  - vor der ersten Ruhe → P = 0
  - Anschlag → P = 0 bis zur nächsten Ruhe
- **`VelocityGoldenTest` (v bit-identisch über echte Daten):**
  - `accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv` kommt nach `app/src/test/resources/barbell/` (≈ 1 MB, mit Ruhen,
    zwei Wiederholungen, zwei Anschlägen).
  - **Vor** der ersten Änderung am Tracker erzeuge ich mit dem unveränderten Code die erwartete v-Folge und lege sie als
    Testressource ab (`…_v_expected.txt`, je Wert die double-Bits als Hex). Das geschieht einmalig über einen Testlauf, der danach
    entfernt wird; im Produktionscode ist kein Testhaken nötig.
  - Der Test vergleicht danach Wert für Wert **bit-genau**. Die CSV-Spalte `v_m/s` selbst eignet sich nicht als Vergleich
    (Version 56, ohne Anschlag-Regel, auf 5 Stellen gerundet).
- **`WeightTest` / `WeightInputTest`:**
  - parse „42,5“, „1,25“ (gültig), „0“, „300,01“ (ungültig), „,5“ (siehe F7), leer, „1,255“ (mehr als 2 Stellen)
  - `text()`: 42,5 / 1,25 / 85,0 / 300,0
  - Tastenlogik: Komma nur einmal, „0“ + Ziffer ersetzt die 0, ⌫, Längengrenze (siehe F8)
- **`MeasurementFileTest`:**
  - Hanteltraining Version 2 bit-gleich hin und zurück inklusive Gewicht und f, P
  - Version-1-Hanteltraining-Datei → unlesbar (`labels_mismatch`)
  - je nach F2: Version-1-Default/Sprung-Datei → lesbar (a) oder unlesbar (b)
- **`CsvExportTest`:** Kopf mit „Gewicht;42,5 kg“ und „Leistung;…“ an der richtigen Stelle. Spalte `P_W` mit 1 Stelle,
  `v_m/s` weiterhin 5 Stellen. Default- und Sprung-Kopf unverändert (bestehende Tests).
- **`CurveVisibilityTest`:** `select` (Wechsel v → P, P → v, gewählte nochmals → `AlreadySelected`). Reparatur bei exklusiver
  Ansicht mit zwei sichtbaren → v. Default mit mehreren sichtbaren bleibt unverändert.
- **`DisplayStoreTest`:** erster Start → v sichtbar, P nicht. Gespeichert P → P. Beide gespeichert → v.
- **`YAxisTest`:** Mindestbreite 200 für P (z. B. Daten 0 … 50 W → −75 … 125). v weiterhin 2.
- **`ChartCursorTest`:** `format(P, 1234.4)` → „+1234 W“, `format(P, −0.4)` → „+0 W“, `format(P, −850.6)` → „−851 W“.
- **`RecordingTest`:** `withValues` ersetzt nur die eine Kurve, min/max werden genau neu bestimmt (auch kleiner), andere Kurven
  und Rohwerte sind bit-gleich, die alte Aufzeichnung bleibt unverändert.

---

## Abweichungen vom Briefing (D…)

- **D1 f-Spalte in der CSV:** f liegt als verborgene Kurve vor (V1). Ohne Sonderregel erscheint es als Spalte `f_m/s2` vor
  `P_W`. Mit der Spalte kann man P in Excel nachrechnen (P = Gewicht · f · v). Das Briefing nennt nur `P_W` → **F1**.
- **D2 Gewicht als ganze 1/100 kg** in Store und Datei statt als Kommazahl (genaue Speicherung, siehe V5).
- **D3 `Recording.withValues`:** eine neue, zusätzliche Methode an einer gemeinsam genutzten Klasse (V1). Sie wird nur im
  Hanteltraining aufgerufen. `add`, `setValue` und alles Bestehende bleiben unverändert.

## Annahmen (A…)

- **A1** Kurvenschlüssel `f`, `p`. Beschriftungen „f“, „P“, „v“. y-Titel „P [W]“, Überschrift „Leistung“.
- **A2** Die Überschrift im Hanteltraining folgt der gewählten Kurve (Entscheidung 4).
- **A3** Umschalten v/P geht auch während der Messung (wie die Kurvenknöpfe im Default heute). P wird live mit dem gesperrten
  Gewicht gerechnet und gezeichnet.
- **A4** Unlesbares gespeichertes Gewicht: Logzeile **und** Meldung, Wert 40,0 kg (keine stillen Ersatzwerte).
- **A5** Übernehmen mit unverändertem Gewicht: Das Feld schließt, nichts wird neu gerechnet, keine Meldung.
- **A6** Das Gewicht ist auch bei `startPending` gesperrt (die Messung „beginnt“ schon).
- **A7** Ohne Daten bleibt die y-Achse auch für P beim Standard −1 … +1 (wie heute). Siehe F9.
- **A8** Das Feld öffnet mit dem aktuellen Wert in der Anzeige, wie im Prototyp. Wie die erste Taste wirkt, ist F8.

## Offene Fragen (F…). Ich habe keine davon selbst entschieden

- **F1 f in der CSV:** Spalte `f_m/s2` (5 Stellen) vor `P_W` mitgeben (D1), oder f in der CSV weglassen?
- **F2 Version-1-Dateien:** (a) Leser nimmt Version 1 weiter an, gespeicherte Default/Reaktivsprung-Messungen bleiben beim Update
  erhalten, Hanteltraining fällt einmal weg (Empfehlung). Oder (b) nur Version 2, dann fällt beim Update jede gespeicherte
  Messung einmal weg?
- **F3 Wortlaut der Kopfzeile „Leistung“** (V4) passt?
- **F4 Tippen neben das Ziffernfeld** (auf die Abdeckung): nichts tun (Vorschlag) oder wie „Abbrechen“?
- **F5 Zurück-Taste von Android bei offenem Ziffernfeld:** wie „Abbrechen“ (Vorschlag, braucht einen `BackHandler`) oder
  wie heute (die App geht in den Hintergrund; das Feld ist beim Zurückkommen noch offen)?
- **F6 Achse bei stark negativer Leistung** (N2: −7000 W beim Absetzen gegen +1700 W im Zug): so lassen wie entschieden, oder
  braucht es eine Regel? Wenn ja, welche? Nicht Teil dieses Plans.
- **F7 „,5“:** als 0,5 kg gültig (Vorschlag; die Taste „,“ setzt bei leerer Anzeige „0,“ davor, wie im Prototyp) oder ungültig?
- **F8 Eingabe im Feld:**
  - Erste Ziffer nach dem Öffnen: an den angezeigten Wert anhängen (wie der Prototyp, dann muss man zuerst ⌫ drücken) oder den
    Wert ersetzen (Vorschlag)?
  - Eine dritte Nachkommastelle: Taste wirkungslos (Vorschlag) oder erst beim Übernehmen als ungültig melden?
  - Höchstlänge 6 Zeichen wie im Prototyp?
- **F9 Leere P-Achse:** ohne Daten −1 … +1 W (wie heute für v, A7) oder −100 … +100 W (wie im Prototyp)?
- **F10 Farbe der Abdeckung:** Anthrazit mit 28 % Deckkraft wie im Prototyp. Als neue Farbkonstante in `Color.kt`
  (`Scrim`) in Ordnung?

## Funde nebenbei (gemeldet, nicht behoben)

- N1–N3 siehe V8.
- **N4** Der Prototyp hat zwei Kurven gleichzeitig und eine zweite Achse („Kurven“). Das Briefing hat das bewusst verworfen. Ich
  setze das Briefing um, nicht den Prototyp.
- **N5** `onVelocityEvent` rechnet die Zeiten im Log mit `ui.rate.hz`, der Tracker mit `effectiveRate().hz`. Im Hanteltraining
  ist das dasselbe. Nur zur Info, nicht ändern (v-Logs stehen unter „Nicht ändern“).

---

## Geplante Änderungen (erst nach Freigabe)

1. **Rechnung:**
   - `measurement/Power.kt` (neu): `specificForce`, `of`.
   - `VelocityTracker`: `Step` bekommt `f`; in `next` am Ende `f = Power.specificForce(au, gravity)`. Der v-Pfad bleibt.
2. **Kurven:**
   - `Curve` bekommt `F`, `P` und das Feld `csvDecimals`. V bekommt die Beschriftung `curve_v`.
   - `Color.kt`: `PowerGreen = Color(0xFF2B8A3E)`; `Curve.P → PowerGreen`, `F` (nicht gezeichnet) wie `AABS`.
   - Neues Feld `Curve.minYRange` (2.0 / P 200.0).
3. **Sichtbarkeit:**
   - `View.exclusiveCurves`.
   - `CurveVisibility.select` und die Reparatur „mehrere sichtbar“ nur für exklusive Ansichten.
   - `toggleCurve`: Weiche für exklusive Ansichten.
4. **Achse:** `YAxis.required` nimmt die Mindestbreite aus den sichtbaren Kurven (Maximum von `minYRange`).
   `forData(min, max, minRange = MIN_RANGE)`; der bestehende Aufruf im Reaktivsprung bleibt unverändert.
5. **Ablese-Kästchen:** `ChartCursor.format` bekommt den Zweig `P → "%+d W"` (gerundet, ohne „−0“) und den Zweig `F` (wird nie
   gezeigt, der Compiler verlangt ihn).
6. **Gewicht:**
   - `measurement/Weight.kt` (Weight, WeightInput), `WeightStore.kt`.
   - ViewModel: `loadWeight`, `openWeightEntry`, `weightKey`, `confirmWeight`, `cancelWeightEntry`, Neu-Rechnen (V7), Schließen bei
     Start und Profilwechsel.
   - `UiState`: `weight`, `weightEntry`.
7. **Oberfläche:**
   - `SensorScreen`: Gewichtsblock in der Leiste (nur Hanteltraining), Ziffernfeld über dem Diagramm, Überschrift und y-Titel nach
     der gewählten Kurve, `gesturesEnabled` false bei offenem Feld.
   - `ui/Components.kt`: `WeightButton`, `KeypadKey`.
   - `res/drawable/ic_edit.xml`.
   - `MainActivity`: neue Aktionen in `ScreenActions`.
8. **Datei und CSV:**
   - `ExportInfo.weight`.
   - `MeasurementFile` Version 2 (V3, F2).
   - `CsvExport`: Kopfzeilen Gewicht und Leistung, Stellen je Kurve (V4, F1).
   - `newExportInfo` setzt das Gewicht.
9. **Strings** (`strings.xml`): `curve_v`, `curve_p`, `curve_f`, `curves_heading_power`, `axis_power`, `weight_heading`
   („Gewicht der Hantel“), `weight_value` („%s kg“), `button_apply` („Übernehmen“), Beschriftungen der Tasten und des Rück-Pfeils.
   Meldungstexte als Konstanten im ViewModel, wie die bestehenden.
10. **Tests:** wie in V9. Den Golden-Test zuerst, **vor** Schritt 1.
11. **Version 62** (`versionCode = 62`, `versionName = "62"`).
12. **Prüfen:**
    - `.\gradlew.bat test` (Anzahl), `assembleDebug`, Installation am S20.
    - Screenshots vorher/nachher nach `claude/daten/story72/`: Hanteltraining mit Sensor aus und an, Ziffernfeld offen, P gewählt.
    - Default, Reaktivsprung und Rohwerte zum Vergleich.
    - Logcat ohne Fehler, keine Zeile „UI side bar does not fit“.
    - Messung mit dem Sensor nur, wenn er erreichbar ist, sonst melden.

## Nicht ändern: wie jeder Punkt abgesichert ist

Siehe Tabelle in V9. Kurz:
- **v:** `VelocityTrackerTest` + neuer Golden-Test (bit-genau über 8872 echte Werte).
- **Andere Profile:** `CurveVisibilityTest`, `DisplayStoreTest`, `YAxisTest`, `JumpDetectorTest`, `JumpTableTest`,
  Kalibrier-Tests, Default-/Sprung-Fälle in `CsvExportTest` und `MeasurementFileTest`. Eine Erwartung in `DisplayStoreTest` ändert
  sich nur wegen der neuen Kurven-Einträge (V9).
- **Ablese-Linie, Zoom:** `ChartCursorTest`, `TimeViewportTest`. **Gesten: kein Test**, `AccelChart` wird nicht geändert.
- **Lebenslauf letzte Messung:** `LastMeasurementStoreTest`, `MeasurementFileTest`. **Ablauf: kein Test**, Prüfung am Gerät.
  F2 entscheidet, ob andere Profile das Update überstehen.
- **Sensor-Einstellungen, Verbinden, Status, Start/Stopp, Teilen:** bestehende Tests; **Ablauf: kein Test**. Diese Teile werden
  nicht angefasst, außer: Start und Profilwechsel schließen zusätzlich ein offenes Ziffernfeld (V7).
- **Farben und Optik:** **kein Test**, Screenshots vorher/nachher. Bestehende Farben bleiben, neu ist nur `PowerGreen` (und F10).

Eine Änderung an einem gelisteten Punkt scheint nicht unvermeidlich. Die Punkte, die daran rühren (F2, die Erwartung in
`DisplayStoreTest`, Start und Profilwechsel schließen das Feld), sind oben einzeln genannt.

---

**STOPP.** Kein Code geändert. Weiter erst nach Freigabe und Antwort auf F1–F10.
