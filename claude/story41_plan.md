# Story 41 – Kalibrierung – Plan (Antwort auf das Briefing)

Stand 17.11.2026. Nur gelesen, nichts geändert. Grundlage: `claude/story41_briefing.md`,
`claude/story41_referenz.md`, Code Stand `v40`.

---

## V1 Repo

- `HEAD` = `4f1aae6 40: Story A40 - Sensor verbinden`, Tag `v40` zeigt darauf (`git describe` → `v40`).
- `git status`: keine geänderten Dateien. Unversioniert sind nur die beiden neuen Story-41-Dateien
  `claude/story41_briefing.md` und `claude/story41_referenz.md`. Dazu kommt jetzt dieser Plan.
- Version jetzt `versionCode = 40`, `versionName = "0.1 (40)"` → wird 41 / „0.1 (41)“.

## V2 Ablauf in der App

### Ausgangslage (Story 40)
- `SensorViewModel` (lebt über das Drehen hinweg) hält die Verbindung. Zustände `Phase` = IDLE / CONNECTING /
  CONNECTED. Alles läuft auf dem Main-Thread.
- Jede Notification kommt mit Empfangszeit (`SystemClock.elapsedRealtimeNanos()`) in `onNotification` an.
  `Wt901Parser` macht daraus `Sample` (ax, ay, az in g, Rohachsen).
- Ein Takt `tick` läuft alle 100 ms, solange verbunden (Anzeige und Statistik).
- Verbindungsende läuft immer über `endConnection(...)` (Trennen, Verlust, Bluetooth aus, Hintergrund) oder bei
  CONNECTING über `setStatus(IDLE, …)`.

### Einhängen
- **Reine Kotlin-Logik** in `sensor/` (ohne Android, wie der Parser), drei Teile:
  - `AxisCalibration`: Ergebnis X', Y', Z', |g|, Zeitpunkt. Dazu `apply(sample)` → umgerechnetes `Sample`
    (ax = X'·a, ay = Y'·a, az = Z'·a − |g|, gleicher Zeitstempel). Dazu Text-Format für die Speicherung, siehe V3.
  - `CalibrationCalculator`: `evaluateStill(samples)` und `evaluateMovement(g, samples)` mit allen Konstanten aus
    dem Briefing (Sekunden bzw. g). Gibt Ergebnis oder Ablehnung mit Grund und Kennzahlen fürs Log zurück.
  - `CalibrationProcedure`: der geführte Ablauf als Zustandsmaschine. Sie bekommt nur `onSample(rawSample)` und
    `onTime(nowNanos)` und liefert den aktuellen Schritt (Text, Countdown) bzw. das Ende (Erfolg, Ablehnung).
    Die Zeit kommt von außen, damit Unit-Tests ohne Warten laufen.
- **ViewModel:**
  - Neue Aktionen `startCalibration()`, `cancelCalibration()`, `clearCalibration()`.
  - Feld `procedure: CalibrationProcedure?`, solange der Ablauf läuft.
  - `UiState` bekommt die Kalibrier-Statuszeile, den Text des laufenden Schritts und die letzte Meldung
    (Erfolg, Fehler, Abbruch).
- **Bildschirm:** neuer Block unter den Werten.
  - Statuszeile „Kalibrierung: keine“ bzw. „Kalibriert am TT.MM. um HH:MM (Schwerkraft 1,00 g)“.
  - Während des Ablaufs groß der Schritt-Text.
  - Danach die Ergebnis-Meldung.
  - Knöpfe:
    - „Kalibrieren“: aktiv nur wenn verbunden und kein Ablauf läuft
    - „Abbrechen“: aktiv nur während des Ablaufs
    - „Kalibrierung löschen“: aktiv nur wenn kalibriert und kein Ablauf läuft
  - Muster wie bei Verbinden/Trennen: Knöpfe immer sichtbar, aktiv oder grau.

### Rohwerte sammeln
- In `onNotification` gehen die **Rohwerte** jedes geparsten Samples an `procedure.onSample(...)`, sofern ein
  Ablauf läuft. Die Statistik bleibt unverändert, sie sieht nur Zeitstempel.
- Die Anzeige bekommt die **umgerechneten** Werte. Das ViewModel merkt sich den letzten Rohwert und rechnet ihn bei
  jeder Anzeige mit der aktiven Kalibrierung um. Dadurch wirkt „Kalibrierung löschen“ oder eine neue Kalibrierung
  sofort auch auf den stehenden Wert. Während des Ablaufs zeigt die Anzeige weiter mit der alten Kalibrierung.
- In der Prozedur liegen beide Phasen auf **einer** Zeitachse (`elapsedRealtimeNanos`), nacheinander. Jeder Wert
  wird nach seinem Zeitstempel genau einer Phase zugeordnet. Werte aus dem Vorlauf werden verworfen, mit
  Log-Zählung.

### Countdown und Zeiten
Der bestehende 100-ms-Takt ruft zusätzlich `procedure.onTime(now)` auf. Kalibrieren geht nur im verbundenen
Zustand, dann läuft der Takt sowieso. Ablauf:

1. **Vorlauf 2 s** (`PREPARE_S = 2.0`, neue Konstante): „Sensor so anbringen, wie er verwendet wird. Gleich
   3 Sekunden still halten.“ mit „… 2 – 1“.
2. **Still 3 s** (`STILL_DURATION_S`): „Still halten … 3 – 2 – 1“. Es zählen die Werte mit Zeitstempel in
   [Beginn, Beginn + 3 s).
3. Bei Ablauf der 3 s: Prüfung Still.
   - Ablehnung: Ende, Meldung mit Grund, alte Kalibrierung bleibt.
   - Erfolg: weiter mit 4.
4. **Bewegung**: „Jetzt in Bewegungsrichtung bewegen (noch 5 s)“. Jeder neue Wert wird auf Bewegungsbeginn geprüft.
   - Nach dem Beginn wird gewartet, bis die Zeit Beginn + 0,3 s erreicht ist. Dann folgt die Berechnung mit den
     Werten im Fenster [Beginn, Beginn + 0,3 s].
   - Kein Beginn innerhalb 5 s ab Phasenbeginn (`MOVEMENT_TIMEOUT_S`) → „Keine Bewegung erkannt“. Das greift auch,
     wenn gar keine Werte mehr kommen, weil der Takt die Zeit liefert.
5. **Ergebnis**:
   - Erfolg: „Kalibriert – Schwerkraft 1,00 g, Bewegungsrichtung erkannt“. **Erst jetzt** wird die neue
     Kalibrierung aktiv und gespeichert.
   - Fehler: Meldung mit Grund, alte Kalibrierung bleibt.

### Abbrechen
Alle Wege beenden den Ablauf. Es wird nichts gespeichert und die alte Kalibrierung bleibt:

- **„Abbrechen“** → „Kalibrierung abgebrochen“.
- **Verbindungsende** in jeder Form (Trennen, Verbindung verloren, Bluetooth aus) → in `endConnection` wird ein
  laufender Ablauf beendet: „Kalibrierung abgebrochen (Verbindung beendet) – vorige Kalibrierung bleibt“. Die
  Verbindungs-Statuszeile zeigt wie bisher den Grund des Verbindungsendes.
- **Hintergrund**: `onAppBackground` trennt schon jetzt die Verbindung, das läuft über denselben Weg. Die Meldung
  sagt hier zusätzlich „(App im Hintergrund)“.
- **Drehen**: das ViewModel bleibt erhalten, der Ablauf läuft weiter. Kein Abbruch.

## V3 Speicherung

- **Wo:** `SharedPreferences` der App, Datei `calibration`, ein einziger Schlüssel `calibration_v1` (Text).
  Ein kleiner Android-Teil `CalibrationStore` liest und schreibt. Kodieren und Prüfen ist reine Logik in
  `AxisCalibration` und hat Unit-Tests.
- **Format:** eine Zeile, Strichpunkt-getrennt, Zahlen mit Punkt (`Locale.ROOT`):
  `1;xx;xy;xz;yx;yy;yz;zx;zy;zz;g;epochMillis`. Erstes Feld = Formatversion. Der Zeitpunkt ist Wanduhr
  (`System.currentTimeMillis()`) für die Anzeige „am TT.MM. um HH:MM“ (Zeitzone des Handys).
- **Schreiben:** nur nach erfolgreicher Berechnung (`commit()` mit Prüfung des Rückgabewerts; Fehler → Meldung und
  Log). **Löschen:** Schlüssel entfernen. Messdaten werden nicht gespeichert.
- **Lesen beim Start (Erzeugen des ViewModels):**
  - kein Eintrag → „Kalibrierung: keine“, Log `CALIB load none`
  - gültig → Statuszeile mit Zeitpunkt, Log `CALIB load ok` mit allen Werten
  - ungültig → **nicht verwenden**. Statuszeile „Kalibrierung: keine (gespeicherte Kalibrierung unlesbar: Grund)“,
    Log `CALIB load invalid reason=…`. Prüfungen und Gründe:
    - falsche Formatversion
    - nicht 12 Felder
    - Zahl nicht lesbar oder nicht endlich
    - Achse nicht Länge 1 (Toleranz 1e-3)
    - Achsen nicht senkrecht zueinander (|Skalarprodukt| > 1e-3)
    - nicht rechtshändig (Y' ≠ Z' × X')
    - |g| außerhalb 0,8 … 1,2 g
    - Zeitpunkt ≤ 0
  - Der ungültige Eintrag bleibt stehen. Er wird durch die nächste Kalibrierung überschrieben, die Meldung
    erscheint bis dahin bei jedem Start. Gelöscht wird ohne Rückfrage nichts.

## V4 Unit-Tests (synthetische Daten, `gradlew test`)

Hilfsfunktion: erzeugt Werte mit fester Rate (10 Hz oder 100 Hz) aus einer Beschleunigungsfunktion a(t), dazu
optional ein kleines, festes Rauschmuster (± 0,01 g).

`CalibrationCalculatorTest`:
1. **Flach liegend**, g = (0, 0, 1). Bewegung +x → Z' = (0,0,1), X' = (1,0,0), Y' = (0,1,0), |g| = 1,00.
2. **Schräg montiert**: g um 30° um x und 45° um z gedreht. Bewegung waagrecht in eine gedrehte Richtung →
   Z' = g/|g|, X' = diese Richtung (waagrecht), alle Achsen senkrecht und Länge 1.
3. **Abbremsen stärker als Anfahren**: 0,4 s mit +0,3 g, dann 0,2 s mit −0,8 g → X' zeigt **vorwärts** (+x).
   Zum Vergleich: Der Spitzenwert-Ansatz des Desktops würde hier −x liefern.
4. **Wackeln beim Stillhalten**: ein Wert mit 0,15 g Abweichung → Ablehnung „Zu viel Bewegung – bitte still
   halten“. Gegenprobe: 0,09 g → angenommen.
5. **Keine Bewegung**: nur Ruhewerte → „Keine Bewegung erkannt“.
6. **Nur senkrecht**: Bewegung nur entlang g (±0,5 g) → „Bewegung zu schwach oder zu senkrecht …“.
7. **|g| unplausibel**: 0,7 g und 1,3 g → „Schwerkraft unplausibel (0,70 g)“ bzw. „(1,30 g)“. 0,8 und 1,2 g als
   Grenzen → angenommen.
8. **Zu wenige Werte**: Still-Daten nur über 1,0 s → Ablehnung. Ebenso: keine Werte.
9. **Weniger als 2 Werte im Fenster** (z. B. eine Lücke direkt nach dem Bewegungsbeginn) → Ablehnung mit Grund.
10. **Transformation in Ruhe ≈ 0**: Ruhewert nach `apply` → ax, ay, az, aRes < 0,01 g (flach und schräg).
11. **10 Hz und 100 Hz**: gleiche a(t), gleiche Dauern → gleiche Achsen (Toleranz 0,02) und gleiche
    Annahme/Ablehnung.
12. **Vorzeichen** (V5): Zahlenbeispiele unten als Test.

`CalibrationProcedureTest` (Zeit von außen):
- Ablauf komplett: Vorlauf → Still → Bewegung → Erfolg. Die Schritt-Texte und Countdown-Zahlen kommen zur
  richtigen Zeit.
- Werte im Vorlauf zählen nicht zur Stillphase.
- Keine Werte mehr nach „Jetzt bewegen“: Nach 5 s endet der Ablauf allein durch `onTime` mit „Keine Bewegung
  erkannt“.
- Abbruch → Ende ohne Ergebnis.

`AxisCalibrationCodecTest`:
- Kodieren und wieder Lesen ergibt dieselben Werte.
- Jeder Ungültig-Grund aus V3 wird mit seinem Grund erkannt: Version, Feldanzahl, „abc“, NaN, Achse nicht
  normiert, nicht senkrecht, linkshändig, |g| = 1,5, Zeitpunkt 0.

## V5 Rechtshändigkeit und Vorzeichen (Zahlenbeispiel)

Sensor flach, ruhig: a = (0; 0; +1,00) g → g = (0; 0; 1), |g| = 1, **Z' = (0; 0; 1)** (oben).

Kalibrierbewegung nach vorne. „Vorne“ sei die Sensor-+x-Richtung. Im Fenster z. B. a = (0,30; 0; 1,00):
d = a − g = (0,30; 0; 0), d·Z' = 0, o = (0,30; 0; 0) → **X' = (1; 0; 0)**.
Y' = Z' × X' = (0·0 − 1·0; 1·1 − 0·0; 0·0 − 0·1) = **(0; 1; 0)**. Bei x vorne und z oben zeigt das nach **links**.

Anwendung (ax = X'·a, ay = Y'·a, az = Z'·a − 1):

| Bewegung | Rohwert a | ax | ay | az |
|---|---|---|---|---|
| Ruhe | (0; 0; 1,00) | 0 | 0 | 0 |
| Anfahren nach vorne | (0,30; 0; 1,00) | **+0,30** | 0 | 0 |
| Abbremsen nach vorne | (−0,80; 0; 1,00) | −0,80 | 0 | 0 |
| Anfahren nach links | (0; 0,30; 1,00) | 0 | **+0,30** | 0 |
| Anfahren nach oben | (0; 0; 1,30) | 0 | 0 | **+0,30** |

Bestätigt: vorne → ax > 0, links → ay > 0, oben → az > 0. Das gilt unabhängig davon, wie der Sensor eingebaut
ist. X' wird aus der Kalibrierbewegung gelernt, Z' aus der Ruhe.

---

## Offene Punkte zur Entscheidung

**F1 „zu wenige Werte“ (`STILL_MIN_DATA_S = 1,5`) als Zeit.** Vorschlag (KISS): „Datenzeit“ = Zeitspanne vom
ersten bis zum letzten Wert der Stillphase, mindestens 1,5 s, dazu mindestens 2 Werte. Schwäche: Zwei Werte
1,6 s auseinander würden reichen. Alternative: Summe der Abstände, wobei Lücken über z. B. 0,5 s nicht zählen.
Das wäre eine neue Konstante, also eine Abweichung vom Briefing. Ich setze den Vorschlag um, wenn nichts anderes
kommt.

**F2 Neue Konstante `PREPARE_S = 2.0`** für den Vorlauf. Das Briefing nennt „z. B. 2 s“.

**Hinweis 1, langsames Anfahren:** Der Bewegungsbeginn ist der erste Wert über 0,1 g. Bleibt das Anfahren
unter 0,1 g und nur das Abstoppen geht darüber, ist der „Beginn“ das Abstoppen. Dann zeigt X' **rückwärts**.
Das Fenster-Mittel schützt nur, wenn das Anfahren selbst die Schwelle überschreitet. Vorschlag für Abnahmetest 5:
„langsam, aber spürbar anfahren, dann hart abstoppen“. Keine Code-Änderung dafür.

**Hinweis 2, Fenster bei 10 Hz:** 0,3 s enthalten etwa 3–4 Werte. Die Empfangszeiten schwanken (Story 40:
Abstand 29–151 ms), deshalb auch einmal 2 oder 5. Dauert das Anfahren kürzer als 0,3 s, kommt Abbremsen ins
Mittel. Bei einem zügigen Schub (Anfahren ≥ 0,3 s) ist das kein Problem.

**Hinweis 3 zu Abnahmetest 6 „Schräg“ (geänderte Fassung: halten oder hinlegen statt am Arm befestigen).**
Für Code und Tests ändert das nichts. V4 Test 2 deckt die schräge Lage schon ab. Für die Durchführung gilt:
- **Hinlegen** (z. B. an ein Buch gelehnt) ist für „Ruhe ≈ 0“ die sichere Variante. Die App führt die Lage nicht
  nach (Out of Scope). Jede Neigung gegenüber der Kalibrierung erscheint als Schwerkraftanteil:
  1° ≈ 0,02 g, 3° ≈ 0,05 g, 5° ≈ 0,09 g. Wer den Sensor **in der Hand** hält, sieht in der Ruhe daher
  eher ±0,05 g statt 0,00.
- Beim Stillhalten in der Hand muss jeder Wert innerhalb 0,1 g bleiben. Ruhiges Halten schafft das in der Regel.
  Eine Ablehnung „Zu viel Bewegung“ ist hier aber möglich und kein Fehler.
- „Bewegung in die gewünschte Richtung“: Es zählt nur der **waagrechte** Anteil. Hat die Richtung einen
  Anteil nach oben oder unten, wird nur der waagrechte Teil zur Bewegungsrichtung. ax ist bei Bewegung in diese
  Richtung trotzdem positiv. Ist der waagrechte Anteil zu klein (unter 0,1 g im Mittel), kommt „Bewegung zu
  schwach oder zu senkrecht“.

## Umsetzung nach Freigabe

1. Neu:
   - `sensor/AxisCalibration.kt`
   - `sensor/CalibrationCalculator.kt`
   - `sensor/CalibrationProcedure.kt`
   - `CalibrationStore.kt`
   - drei Testklassen unter `app/src/test/.../sensor/`
2. Geändert:
   - `SensorViewModel.kt`: Ablauf, Abbruch in `endConnection`, Anzeige umgerechnet, Laden beim Start
   - `SensorScreen.kt`: Block Kalibrierung, 3 Knöpfe
   - `MainActivity.kt`: Callbacks durchreichen
   - `app/build.gradle.kts`: 41 / „0.1 (41)“
3. Logging Tag `Accelerate`, Präfix `CALIB`. Zeilen:
   - `start`
   - `prepare_dropped n=`
   - `still n= span_s= g=(…) g_abs= max_dev= result=ok|reject reason=`
   - `move onset_s= window_n= mean_o=(…) mean_abs= result=…`
   - `result ok X'=(…) Y'=(…) Z'=(…) g_abs=`
   - `abort reason=user|connection|background`
   - `saved`, `cleared`
   - `load none|ok …|invalid reason=…`
4. `gradlew test`, `installDebug` aufs S20. Ohne Sensor am Gerät prüfen:
   - „Kalibrierung: keine“
   - Knöpfe grau bzw. aktiv
   - Mit Sensor (falls er da ist) nur Start und „Abbrechen“. Den Ablauf selbst macht Manfred.
5. Nicht committen. Bericht `claude/story41_bericht.md` mit Anleitung für die Abnahmetests.

---

## Nachtrag (17.11.2026, Entscheidung Design-Chat) – N1 Ablehnung „zu senkrecht“

Version bleibt 0.1 (41). Nicht committen.

### Was sich ändert
- `CalibrationCalculator.evaluateMovement` berechnet im Anschiebe-Fenster zusätzlich das **senkrechte Mittel**
  v̄ = Mittel von (d·Z') mit d = a − g. Das ist derselbe Anteil, der für den waagrechten Teil o = d − (d·Z')·Z'
  schon abgezogen wird.
- Reihenfolge der Prüfungen im Fenster:
  1. weniger als 2 Werte → `window_too_few` (wie bisher)
  2. |waagrechtes Mittel| < 0,1 g → `movement_weak` (wie bisher)
  3. **neu:** |v̄| > |waagrechtes Mittel| → `movement_vertical`, Text „Bewegung zu senkrecht – bitte waagrecht in
     Bewegungsrichtung anschieben“
  4. sonst Erfolg
- Prüfung 3 kommt nach 2: Eine schwache, rein senkrechte Bewegung bekommt weiterhin „zu schwach oder zu senkrecht“.
  Die neue Meldung kommt nur, wenn waagrecht genug da ist, aber senkrecht mehr.
- Keine neue Konstante: Es wird nur verglichen.
- **Log:** Die Zeile `CALIB move …` bekommt `mean_v=` (vorzeichenbehaftet, g) neben `mean_abs=` (waagrecht), bei
  Erfolg und bei Ablehnung.
- Anzeige am Bildschirm: „Kalibrierung nicht übernommen: Bewegung zu senkrecht – bitte waagrecht in
  Bewegungsrichtung anschieben – vorige Kalibrierung bleibt“.

### Prüfung an den echten Daten vom Achsentest (SAMPLE-Zeilen, nachgerechnet)

| Lauf | waagrecht | senkrecht | neu |
|---|---|---|---|
| a) Kalibrierung, nach vorne geschoben | 0,210 g | +0,033 g | angenommen (wie bisher) |
| g) Test 9, mit der Hand angehoben | 0,190 g | +0,227 g | **abgelehnt** `movement_vertical` |

Für die Kalibrierungen der Abnahme (Läufe C, D, E, H) gibt es keine Rohwerte im Log. Bei flachem Schieben auf
dem Tisch ist der senkrechte Anteil klein (siehe a), dort ist keine Änderung zu erwarten.

### Unit-Tests
- **Neu:** Anheben mit leichtem waagrechtem Anteil, Werte wie im Achsentest (waagrecht 0,19 g, senkrecht 0,23 g
  im Fenster) → `movement_vertical`.
- **Neu:** Zügiges waagrechtes Schieben mit kleinem senkrechtem Anteil (z. B. 0,3 g waagrecht, 0,05 g senkrecht)
  → angenommen.
- **Neu:** Grenzfall waagrecht 0,20 g, senkrecht 0,19 g → angenommen. Gleich große Werte sind erlaubt, abgelehnt
  wird nur bei „größer“.
- **Neu (Ablauf):** Die Log-Zeile `CALIB move` enthält `mean_v=`.
- **Bestehende Tests bleiben grün.** „Nur senkrecht“ (`onlyVerticalMovementIsRejected`) bleibt bei
  `movement_weak`, weil der waagrechte Anteil dort fast 0 ist.

### Danach
`gradlew test`, `installDebug`, Bericht ergänzen (Abschnitt „Nachtrag N1“). Am Gerät ohne Bewegung ist nichts
Neues zu sehen. Die Prüfung mit Sensor macht Manfred.

### Abnahmetests N1 (Manfred, mit Sensor, Handy am USB)

1. **Neu kalibrieren, flach nach vorne:** Sensor flach am Tisch, „Kalibrieren“, still liegen lassen, bei
   „Jetzt zügig … anschieben“ zügig nach vorne schieben.
   Erwartet: „Kalibriert – Schwerkraft 1,0x g, Bewegungsrichtung erkannt“ wie bisher.
2. **Mit der Hand anheben (Test 9 neu):** „Kalibrieren“, still liegen lassen, bei „Jetzt zügig … anschieben“ den
   Sensor mit der Hand zügig anheben, so wie beim Achsentest.
   Erwartet: „Kalibrierung nicht übernommen: Bewegung zu senkrecht – bitte waagrecht in Bewegungsrichtung
   anschieben – vorige Kalibrierung bleibt“. Die Statuszeile zeigt weiter die Kalibrierung aus Test 1 (gleiche
   Uhrzeit).
   - Kommt stattdessen „Bewegung zu schwach oder zu senkrecht …“, war das Anheben sehr sauber senkrecht. Das ist
     auch richtig.
3. **Schräg nach vorne-oben schieben:** „Kalibrieren“, bei „Jetzt …“ den Sensor nach vorne schieben und dabei
   deutlich anheben (etwa wie eine Rampe hinauf).
   Erwartet je nach Bewegung entweder angenommen (mehr nach vorne als nach oben) oder „Bewegung zu senkrecht“
   (mehr nach oben). Hier ist nur wichtig: keine Fehlermeldung ohne Grund. Ich lese im Log `mean_abs` und
   `mean_v` und prüfe, ob die Entscheidung zu den Zahlen passt.
4. Am Ende Handy anstecken und mir Bescheid geben. Ich werte die `CALIB move`-Zeilen aus (waagrecht und
   senkrecht je Lauf).

**Erst nach Freigabe weiter.**
