# Story 42 – Beschleunigungsverlauf Start bis Stopp – Bericht

Stand 17.11.2026. Umgesetzt laut `claude/story42_3_plan.md` mit der Freigabe vom 17.11. (F1–F6 ja).
**Abgenommen und abgeschlossen 17.11.2026. Nicht committet** (Manfred committet). Version 0.1 (42).

## Was gemacht wurde

- **Namensregel** `storyNN_<n>_<dokumentart>.md` in `CLAUDE.md` („Files under claude/“) eingetragen.
- **Neu, reine Logik (mit Unit-Tests):**
  - `measurement/Recording.kt`:
    - Messwerte einer Messung, kalibriert wie angezeigt, mit Empfangszeit
    - Rate f = (n − 1) / (letzte − erste Empfangszeit)
    - t_i = i / f
    - `max_index_vs_arrival_ms`
    - laufende Min/Max je Kurve
  - `chart/YAxis.kt`:
    - 10 % Rand
    - mindestens 2 g (symmetrisch)
    - live nur vergrößern, beim Umschalten und bei Stopp neu bestimmen
    - ohne sichtbare Kurve −1…+1 g mit Log-Hinweis
  - `chart/TimeViewport.kt`:
    - live 0…max(5 s, t + 1 s)
    - nach Stopp ganze Messung
    - Zoom um die Fingermitte, Verschieben, Grenzen [0, Dauer], kleinster Ausschnitt 0,2 s
  - `chart/Decimator.kt`: nur sichtbarer Ausschnitt. Bei mehr Werten als Pixeln je Spalte Min und Max, Spitzen
    bleiben sichtbar.
  - `chart/NiceTicks.kt`: Gitter in Schritten 1–2–5 × 10ⁿ
- **Neu, Oberfläche:**
  - `chart/AccelChart.kt`:
    - eigene Zeichnung mit Compose `Canvas`, keine Bibliothek
    - Gitter, Zahlen, „t [s]“, „a [g]“
    - nur Linien
    - Gesten nur nach Stopp
  - `DisplayStore.kt`: Häkchen gemerkt in `SharedPreferences` „display“
- **Geändert:**
  - `SensorViewModel.kt`:
    - Messung Start/Stopp und Ende ohne Stopp
    - „Start“ ohne Verbindung
    - Häkchen, Zoom
    - Meldungszeile statt eigener Kalibrier-Meldung
    - Sperren
  - `SensorScreen.kt`: neues Querformat-Layout mit Leiste rechts, Details-Tafel und Kalibrier-Karte über dem
    Diagramm, Meldungszeile oben
  - `MainActivity.kt`:
    - automatisch verbinden in `onStart`
    - gemeinsame Prüfung für Verbinden/Start/Auto, Systemdialoge nur bei Tippen
    - „Start“-Knopf
  - `AndroidManifest.xml`: `screenOrientation="landscape"`
  - `app/build.gradle.kts`: 42 / „0.1 (42)“
- **Vorübergehend (TEMP), nach der Abnahme entfernt:** `SAMPLE`-Zeile je Messwert **während einer Messung**:
  `SAMPLE idx=… t_idx_ms=… t_arr_ms=… raw=(…) cal=(…) ares=…` (`logSampleTemp` in `SensorViewModel.kt`).

## Abweichungen und Hinweise

- **Version in der Ecke:** Die Version steht oben rechts über dem Diagramm, nicht in der Leiste. In der Leiste
  wäre „Details“ sonst im Querformat unter den Rand gerutscht. Die Häkchen sind dafür etwas kompakter
  (Tippfläche 36 dp statt 48 dp).
- **Bluetooth-Dialog bei „Start“:** Wird Bluetooth im Systemdialog eingeschaltet, verbindet die App gleich weiter
  und startet die Messung. Bei „Verbinden“ bleibt es wie bisher („bitte „Verbinden“ tippen“).
- **Berechtigungs-Dialog beim allerersten Start:** Nach dem Erlauben verbindet die App automatisch. Bisher stand
  danach nur „Getrennt“.
- **`t_idx_ms` in der SAMPLE-Zeile** ist mit der Rate **zu diesem Zeitpunkt** gerechnet. Für die Auswertung
  rechne ich mit der endgültigen Rate aus `MEAS stop` nach.
- **1 Messwert:** Meldung „Nur ein Messwert empfangen – keine Kurve“. Eine Rate wird nicht erfunden.

## Prüfungen

- `gradlew test`: **77 Tests, 0 Fehler**. Neu: Recording 7, YAxis 6, TimeViewport 7, Decimator 4, NiceTicks 5.
  Bestehend: 48.
- `installDebug` aufs S20: erfolgreich.
- **Am S20 (Sensor an, ohne Tippen):**
  - App-Start im **Querformat**, Diagramm mit Gitter 0–5 s und −1…+1 g
  - Leiste: „Verbunden“, Kalibrierstatus, Start, Trennen, Kalibrieren, Kalibrierung löschen, ax/ay/az/aRes
    farbig, Details
  - Version oben rechts
  - **Automatisch verbunden:** Log `CONN 1 connect auto`, verbunden nach etwa 3 s
  - **Häkchen beim ersten Start:** nur aRes, Log `DISPLAY load visible=ares (first start)`
- **Nicht am Gerät geprüft:** alles, wofür man tippen muss (Start/Stopp, Kurve live, Zoom, Details, Trennen,
  Home-Taste und zurück). Tippen per adb ist in `CLAUDE.md` nicht als erlaubt aufgeführt. Das ist Teil der
  Abnahmetests.

---

## Anleitung für die Abnahmetests (Manfred, mit Sensor)

Handy am USB lassen oder danach anstecken, damit ich das Log auswerten kann.

**1. Automatisch verbinden:**
1. App öffnen: Sie verbindet sich ohne Tippen, oben in der Leiste steht nach wenigen Sekunden „Verbunden“.
2. Home-Taste, dann zurück in die App: Sie verbindet sich wieder.
3. „Trennen“: Sie bleibt getrennt.
4. App kurz verlassen (Home) und zurück: Sie bleibt getrennt. Seit dem Nachtrag N1 gilt: von Hand getrennt bleibt
   getrennt, siehe Abschnitt „Nachtrag N1/N2“.

**2. Sensor nicht da / Bluetooth aus:**
- Sensor aus und App öffnen: einmal „Fehler (Sensor nicht gefunden …)“, danach kein ständiges Neuversuchen.
- Bluetooth aus und App öffnen: nur der Hinweis „Bluetooth ist aus – „Verbinden“ tippen“, **keine**
  Systemabfrage. Erst „Verbinden“ (oder „Start“) fragt, ob Bluetooth eingeschaltet werden soll.
- Bluetooth danach wieder einschalten.

**3. Kurve live:**
1. Flach kalibrieren, dann „Start“. Der Knopf heißt jetzt „Stopp“.
2. Sensor bewegen: Die schwarze aRes-Kurve läuft live mit, die Zeitachse wächst ab 5 s mit.
3. Häkchen ax/ay/az dazuschalten: rote, grüne und blaue Kurve erscheinen.

**4. Ruhe:** Sensor liegt während der Messung still: Alle Kurven liegen nahe 0. Die y-Achse zeigt dann −1…+1 g.

**5. Stopp und Zoom:**
1. „Stopp“: Die Kurve bleibt stehen. Oben steht „Messung beendet: … Messwerte, … s, … Hz“.
2. Mit zwei Fingern in der Zeit zoomen, mit einem Finger verschieben. Die y-Achse bleibt dabei fest.
3. Doppeltippen: wieder die ganze Messung.

**6. Neuer Start:** „Start“: Die alte Kurve ist weg, eine neue beginnt.

**7. Merken:** Häkchen z. B. aRes + ax setzen, App mit „Zurück“ schließen. Zum Neustart die App über die
Taste „Letzte Apps“ wegwischen, dann öffnen: dieselben Häkchen.

**8. Falltest (Gegenprobe):**
1. Sensor flach kalibrieren. Fallhöhe messen (z. B. Tischkante ca. 75 cm), Kissen auf den Boden.
2. „Start“, Sensor fallen lassen, „Stopp“.
3. Häkchen az und aRes setzen.
4. Erwartet:
   - während des Falls az ≈ −1 g und aRes ≈ 1 g
   - Dauer ≈ √(2·h / 9,81) s, bei 0,75 m ≈ 0,39 s, also etwa 4 Messwerte
   - danach der Aufprall
5. Dreimal wiederholen.
6. ~~Danach dieselbe Prüfung mit dem Desktop (dort ebenfalls flach kalibrieren) und Form, Werte und Dauer
   vergleichen.~~ Entfällt (Entscheidung 17.11.2026).
7. Ich werte die `SAMPLE`-Zeilen aus: Dauer der Phase um −1 g, Mittelwert, Index-Zeit gegen Empfangszeit.

**9. Längere Messung:** 2 Minuten messen, dabei ab und zu bewegen: Die Kurve bleibt flüssig, nichts ruckelt.

**10. Abbruch:**
1. Während einer Messung Home-Taste, dann zurück.
2. Oben steht „Messung beendet (App im Hintergrund): …“, die Kurve ist noch da.
3. Die Verbindung wird automatisch wieder aufgebaut.

**11. Gesperrt:**
- Während der Messung sind „Kalibrieren“ und „Kalibrierung löschen“ grau.
- Während einer Kalibrierung ist „Start“ grau.

**12. Details:** „Details“ zeigt links oben über dem Diagramm die Zahlenwerte, „Letzter Messwert vor …“ und die
Statistik (Rate, Lücken usw.). Der Knopf heißt dann „Details aus“, nochmal tippen blendet aus.

Optional:
- „Trennen“ während einer Messung: „Messung beendet (getrennt): …“
- „Start“, während die App nicht verbunden ist: Der Knopf zeigt „Start … (verbinde)“, die Messung beginnt, sobald
  verbunden.

Danach Handy anstecken und mir Bescheid geben.

## Log-Zeilen (Tag `Accelerate`)

```
CONN n connect auto | CONN n connect tapped | CONN auto skipped: phase=…|permission dialog open|permissions missing|bluetooth off|manual disconnect
CONN manual disconnect stored ok=… | CONN manual disconnect cleared by=connect|start ok=…
DISPLAY load visible=… [(first start)] | DISPLAY save visible=… ok=true | DISPLAY y axis default -1..+1 g (…)
MEAS start pending_connect phase=… | MEAS start cancelled, not connected: …
MEAS start conn=n calibrated=yes|no
MEAS stop reason=user|disconnect|lost|bt_off|background n=… dur_s=… rate_hz=… max_index_vs_arrival_ms=…
SAMPLE idx=… t_idx_ms=… t_arr_ms=… raw=(…) cal=(…) ares=…      (TEMP, nur während der Abnahme, inzwischen entfernt)
```

---

## Auswertungen nach den Abnahmetests

### Achsentest (erster Durchgang)

Stand 17.11.2026. Grundlage: `logcat -d -s Accelerate` vom S20, `SAMPLE`-Zeilen (TEMP) der Messungen nach dem
Kalibrieren. Am Code wurde nichts geändert. Schwelle für „Ausschlag“: |Wert| > 0,1 g.

#### Kurz

- **Die Rechnung stimmt.** Die kalibrierten Werte im Log lassen sich aus den Rohwerten und der aktiven Kalibrierung
  exakt nachrechnen (ax = X'·a, ay = Y'·a, az = Z'·a − |g|).
- **az beim Anheben: richtig.** Beim Anheben geht az zuerst nach **oben** (+0,47 / +0,57 g), beim Abbremsen oben
  nach unten (−0,62 g), beim Absetzen wieder kurz nach oben. Genau so muss es sein.
- **ax/ay „nach unten“: kein Vorzeichenfehler nachweisbar, aber auch kein sicherer Beweis für richtig.** Der Sensor
  liefert nur **10 Messwerte pro Sekunde**. Ein kurzer Schub mit der Hand dauert 0,1–0,3 s und besteht im Log aus
  **1–3 Messwerten**. Ob der erste Messwert das Anschieben (+) oder schon das Abbremsen (−) trifft, ist Zufall.
  Das Abbremsen mit der Hand ist meist ruckartiger und ergibt den größeren Ausschlag, deshalb sieht die Kurve oft
  „nach unten“ aus.
  - Messung 3 zeigt den Normalfall: zuerst +0,21 g (Anschieben), dann −0,32 g (Abbremsen). Der größte Ausschlag ist
    trotzdem negativ.
  - In Messung 4 und 5 ist der erste Messwert negativ, der Messwert davor ist 0,00. Ein Anschieben ist dort nicht
    zu sehen: Entweder lag es ganz zwischen zwei Messwerten (unter 0,1 s) oder es wurde in die Gegenrichtung
    geschoben. Mit 10 Hz lässt sich das nicht unterscheiden.

#### Aktive Kalibrierung (aus `CALIB`)

| | Kalibrierung A (13:03:20) | Kalibrierung B (13:06:54) |
|---|---|---|
| X' (Schubrichtung) | (−0,280; 0,960; 0,022) | (−0,424; 0,906; 0,014) |
| Y' = Z' × X' (links) | (−0,960; −0,280; −0,011) | (−0,906; −0,424; −0,013) |
| Z' (oben) | (−0,005; −0,024; 1,000) | (−0,006; −0,018; 1,000) |
| Schub beim Kalibrieren | mean_abs 0,149 g, vertikal 0,001 g | mean_abs 0,103 g, vertikal −0,058 g |
| gilt für Messung | 2, 3, 4 | 5, 6, 7 |

- Vorzeichen-Regel: **+ax = in Richtung des Kalibrier-Schubs (vorne)**, **+ay = links** davon, **+az = oben**.
  Beim Schieben nach vorne muss also zuerst ax **positiv** sein, dann negativ (Abbremsen). Beim Schieben nach links
  gilt dasselbe für ay.
- X' liegt bei beiden Kalibrierungen fast in Roh-y-Richtung des Sensors. Zwischen A und B ist X' um etwa **9°**
  gedreht. Bei B war der Kalibrier-Schub schwach (0,10 g) und hatte einen deutlichen vertikalen Anteil (−0,06 g).
  Die Regel N1 hat ihn trotzdem angenommen, weil der waagrechte Anteil größer war. Die Richtung von B ist daher
  weniger sicher bestimmt als bei A.
- Messung 1 (13:01:47, vor dem App-Neustart) lief mit einer älteren Kalibrierung, die im Log nicht mehr steht.
  In Ruhe zeigte sie ay = +0,04 g, der Sensor lag also etwas anders als beim Kalibrieren. Messung 1 und 2 haben
  keinen Ausschlag über 0,1 g.

#### Je Messung (Werte kalibriert, in g)

Folge = aufeinanderfolgende Messwerte (ax, ay, az), 0,1 s Abstand.

**Messung 3 (Kal. A)**
- t = 2,7 s: zuerst **ax +0,21**, Folge (+0,21 −0,04 0) → (−0,32 +0,07 0) → (−0,09 −0,03 0) → (+0,19 −0,06 0)
- Spitzen ax +0,21 / −0,32, ay +0,07 / −0,06
- Deutung: **Schub nach vorne**, Anschieben +, Abbremsen −, kurzes Nachschwingen
- t = 4,3 s: ein einzelner Wert az −0,13 (kleiner Stoß, keine Schiebebewegung)

**Messung 4 (Kal. A)**
- t = 1,7 s: zuerst **ax −0,30**, Folge (−0,30 +0,09 0) → (−0,09 +0,05 −0,02) → (+0,32 −0,03 0)
- Spitzen ax +0,32 / −0,30, ay +0,09 / −0,04
- Deutung: Bewegung entlang X'. Kein Anschieben vor dem −0,30 sichtbar. Entweder ein Schub nach vorne, dessen
  Anschieben verpasst wurde, oder ein Schub nach hinten.

**Messung 5 (Kal. B)**
- t = 1,6 s: zuerst **ax −0,20 und ay +0,16** gleichzeitig, Folge (−0,20 +0,16 0) → (+0,01 −0,03 0) →
  (+0,14 −0,10 0)
- Spitzen ax +0,14 / −0,20, ay +0,16 / −0,10
- Deutung: schräge Richtung (hinten-links, bzw. umgekehrt). Bei einem Schub nach links müsste ay deutlich größer
  als ax sein, das ist nicht der Fall.
- t = 4,6 s: ein einzelner Wert ax −0,20

**Messung 6 (Kal. B)**
- t = 3,2 s: zuerst **ax −0,13 und ay −0,13**, Folge (−0,13 −0,13 0) → (+0,02 −0,15 0) → (−0,03 +0,11 0) →
  (+0,09 +0,16 0)
- Spitzen ay +0,16 / −0,15, ax +0,09 / −0,13
- Deutung: überwiegend ay. Zuerst ay **negativ** (rechts), dann positiv. Bei einem Schub nach links wäre das
  Anschieben verpasst oder die Richtung war rechts.

**Messung 7 (Kal. B), Anheben**
- t = 1,6 s: zuerst **az +0,47**, Folge az +0,47 → +0,57 → −0,62 → −0,58 → −0,35
- Spitzen az +0,57 / −0,62, ax +0,30 / −0,26, ay +0,21 / −0,25
- Deutung: Anheben richtig. Während der Sensor in der Hand gehalten wird (etwa 1,5 s), bleibt ay bei −0,15 bis
  −0,25 g. Der Sensor war dabei um etwa 10° gekippt, und dieser Anteil der Erdanziehung erscheint in ay. Das ist
  keine Beschleunigung und erwartet, weil die Kalibrierung nur für die flache Lage gilt.
- t = 6,4 s: zweites Anheben, gleiches Bild: zuerst az +0,32 / +0,45, dann −0,51.

#### Bewertung

- Die Achsenzuordnung und die Vorzeichen der Rechnung sind in sich stimmig (Nachrechnung, az beim Anheben,
  Messung 3).
- Für ax und ay lässt sich mit 10 Hz und kurzen Schüben nicht sicher sagen, welche Richtung geschoben wurde. Der
  größte Ausschlag ist oft das Abbremsen, also negativ. Das erklärt den Eindruck „schlägt nach unten aus“.
- Vorschlag für eine eindeutige Wiederholung (kein Code nötig): Den Sensor **langsamer und länger** schieben, etwa
  1 s gleichmäßig anschieben und dann sanft auslaufen lassen, statt ihn kurz anzustoßen. Dann liegen mehrere
  Messwerte im Anschieben, und der erste Ausschlag muss bei „vorne“ in ax und bei „links“ in ay **positiv** sein.
  Für die Wiederholung besser mit einem kräftigen, rein waagrechten Kalibrier-Schub kalibrieren (wie bei A).

### Achsentest (Wiederholung)

Stand 17.11.2026. Wiederholung des ersten Durchgangs (oben): kräftig und waagrecht kalibriert,
langsamer geschoben. Grundlage: `logcat -d -s Accelerate` vom S20 mit den `SAMPLE`-Zeilen (TEMP). Am Code wurde
nichts geändert.

#### Ergebnis

**Achsen und Vorzeichen stimmen.** Bei jeder Bewegung zeigt der erste Ausschlag in die Schubrichtung: nach vorne
ax +, nach links ay +. Danach folgt das Abbremsen mit umgekehrtem Vorzeichen. Die Unsicherheit aus dem ersten
Test kam von den wenigen Messwerten (10 pro Sekunde) bei kurzen Stößen.

#### Kalibrierung (13:15:32)

- X' = (−0,166; 0,986; 0,022), Y' = (−0,986; −0,166; −0,011), Z' = (−0,007; −0,024; 1,000)
- Schub beim Kalibrieren: 0,29 g waagrecht, nur −0,014 g senkrecht. Diese Kalibrierung ist deutlich sauberer als
  B aus dem ersten Test (0,10 g, senkrecht −0,06 g).

#### Messung (13:15:52–13:16:26)

- 336 Messwerte, 33,75 s, 9,93 Hz
- `max_index_vs_arrival_ms` = 54,8

Werte kalibriert in g, Abstand 0,1 s.

**Schieben entlang ax (bis etwa 17 s, ay bleibt meist unter 0,1 g):**

| t [s] | Folge ax | Deutung |
|---|---|---|
| 1,6 | **+0,34**, +0,14 … −0,16, −0,10 | vorne ✓ |
| 3,3 | **+0,34**, −0,31, −0,19 | vorne ✓ |
| 4,3 | **+0,05**, +0,11, … | vorne, schwach ✓ |
| 10,1 | **−0,08**, −0,17, −0,14 … +0,44, +0,13 | zurück (Gegenrichtung) ✓ |
| 12,1 | **−0,09**, −0,05, −0,07 … +0,05 | zurück, schwach ✓ |
| 13,6 | **+0,10**, +0,12 … −0,06, −0,10, −0,10 | vorne ✓ |
| 15,2 | **−0,09**, −0,36, −0,27, −0,15 … +0,18 | zurück ✓ |
| 16,8 | **+0,79**, −0,43 / −0,52 (ay −0,58) | kräftiger Stoß nach vorne, mit Anschlag |

**Schieben entlang ay (ab etwa 22 s, ax bleibt bis auf einzelne Werte unter 0,13 g):**

| t [s] | Folge ay | Deutung |
|---|---|---|
| 22,7 | **+0,21**, +0,50, −0,30, −0,07 | links ✓ |
| 24,2 | **−0,24**, −0,49, +0,39, +0,53 | rechts (zurück) ✓ |
| 26,8 | **+0,06**, +0,08 … −0,06 | links, schwach ✓ |
| 29,1 | **+0,15**, +0,10 … −0,39 | links ✓ |
| 31,4 | **−0,31**, −0,20, −0,06, +0,35, +0,39 | rechts (zurück) ✓ |

- Spitzen: ax +0,79 / −0,52; ay +0,53 / −0,58; az +0,14 / −0,10 (nur beim kräftigen Stoß bei 15–16 s).
- Übersprechen: Beim Schieben entlang ax bleibt ay klein und umgekehrt. Größere Querwerte gibt es nur beim
  kräftigen Stoß bei 16,8 s.
- az wurde diesmal nicht angehoben. az war bereits im ersten Test richtig (erster Durchgang, Messung 7).

#### Bewertung

- Achsentest **bestanden**: Vorzeichen ax (vorne +), ay (links +) und az (oben +) passen zur Kalibrierung.
- Hinweis für später: Mit 10 Messwerten pro Sekunde werden kurze Stöße nur mit 1–3 Werten erfasst. Spitzen und
  der genaue Verlauf solcher Stöße sind dann zufällig. Das betrifft auch den Falltest (0,39 s ≈ 4 Messwerte).

### Falltest (Abnahmetest 8)

Stand 17.11.2026. Grundlage: `logcat -d -s Accelerate` vom S20, `SAMPLE`-Zeilen (TEMP). Am Code wurde nichts
geändert.

- **Fallhöhe** 73 cm. Erwartete Falldauer √(2 · 0,73 / 9,81) = **0,386 s**, also 3,9 Messwert-Abstände bei 9,93 Hz.
  In der Fallphase sind daher **3 oder 4 Messwerte** zu erwarten.
- **Kalibrierung** vom 13:32:18:
  - X' = (−0,333; 0,943; 0,021), Z' = (−0,002; −0,023; 1,000), |g| = 1,0138
  - sauberer Schub 0,27 g, senkrecht −0,01 g
- **Kriterium Fallphase:** |a_roh| < 0,3 g. Fall 1 ist zusätzlich mit < 0,4 g ausgewertet, siehe dort.
- **Index-Zeit gegen Empfangszeit:** t_idx = idx / f mit der endgültigen Rate aus `MEAS stop`.

#### Ergebnis

| | Fall 1 (13:39:51) | Fall 2 (13:40:48) | Fall 3 (13:40:58) |
|---|---|---|---|
| Messwerte in der Fallphase | 1 (< 0,3 g), **4** (< 0,4 g) | **3** | **3** |
| Übergangswerte davor | – | 1 (0,77 g) | 2 (0,84 / 0,75 g) |
| Dauer aus Index (n / f) | 0,40 s (4 Werte) | 0,30 s | 0,30 s |
| Spanne Empfangszeit erster bis letzter Fallwert | 333 ms | 210 ms | 209 ms |
| \|a_roh\| in der Phase | 0,29–0,39 g | 0,18–0,22 g | 0,08–0,17 g |
| Mittel az | −1,12 g | −1,06 g | **−1,02 g** |
| Mittel aRes | 1,17 g | 1,08 g | **1,03 g** |
| Spitze beim Aufprall \|a_roh\| | 1,75 g | 2,94 g (zweiter Stoß 2,20 g) | **5,02 g** |
| größte Einzelachse | 1,57 g | 2,29 g | 4,50 g |
| an 16 g angestoßen | nein | nein | nein |
| Index-Zeit − Empfangszeit in der Phase | +9 / −12 / 0 / −22 ms | +21 / +2 / +14 ms | −36 / −26 / −43 ms |
| `max_index_vs_arrival_ms` der Messung | 30,1 | 37,4 | 46,7 |
| Lage danach | auf dem Kopf (roh z −0,96) | schräg | auf der Seite (roh x −0,99) |

#### Bewertung

- **Fallphase erkannt, Dauer passt.** Fall 2 und 3 haben je 3 Werte sicher im freien Fall und davor einen bzw.
  zwei Übergangswerte. Bei 0,1 s Abstand heißt das: Der Fall dauerte zwischen 0,3 und 0,4 s. Erwartet sind
  0,386 s. Genauer geht es mit 10 Messwerten pro Sekunde nicht.
- **az ≈ −1 g und aRes ≈ 1 g im Fall: ja.**
  - Fall 3 ist am saubersten: az −1,02 g, aRes 1,03 g.
  - Fall 2 liegt bei −1,06 / 1,08 g.
  - Im freien Fall sollte der Sensor 0 g messen, er zeigt aber 0,1–0,2 g. Das ergibt die kleine Abweichung.
    Mögliche Ursachen sind das Drehen des Sensors im Fall und die Glättung im Sensor selbst. Die Übergangswerte
    (0,77 g / 0,75 g) deuten auf Glättung hin.
- **Fall 1 ist unsauberer.**
  - Der Sensor hat sich im Fall gedreht: roh z wechselt von +1,0 auf −0,15, er landet auf dem Kopf.
  - Die Werte im Fall liegen deshalb bei 0,3–0,4 g statt nahe 0.
  - Mit dem Kriterium 0,3 g bleibt nur 1 Wert übrig, mit 0,4 g sind es 4 Werte (0,40 s). Auch das passt zur
    Erwartung.
- **Nach dem Aufprall ist die Kalibrierung nicht mehr gültig.** Wenn der Sensor anders liegen bleibt, zeigen die
  Kurven einen festen Versatz, obwohl er ruht:
  - Fall 1, auf dem Kopf: az −1,98 g, aRes 1,99 g
  - Fall 3, auf der Seite: aRes 1,30 g

  Die Kalibrierung gilt nur für die flache Lage, das ist erwartet. Für die Auswertung zählt nur der Teil bis zum
  Aufprall.
- **Aufprall:** Die Spitzen liegen bei 1,75 bis 5,02 g, weit weg von der Messgrenze 16 g. Das liegt am Kissen.
  Bei 10 Hz ist die Spitze außerdem Zufall: Der eigentliche Stoß dauert nur wenige Millisekunden und liegt
  meistens zwischen zwei Messwerten.
- **Zeitachse:**
  - Die Index-Zeit weicht in den Fallphasen um höchstens 43 ms von der Empfangszeit ab.
  - Die Empfangszeiten selbst schwanken um ±30 ms: Die Abstände betragen 60–120 ms statt gleichmäßig 100 ms,
    weil Bluetooth die Messwerte gebündelt liefert.
  - Die Index-Zeit ist daher die gleichmäßigere Zeitachse, die Abweichung ist das Bluetooth-Zittern und kein
    Fehler.
  - Die Spanne von drei Fallwerten nach Empfangszeit (209 / 210 ms) stimmt mit der Index-Spanne (201 ms) gut
    überein.
- **Nicht ausgewertet:**
  - Die Messung um 13:42:24 (39 s) mit kurzen Phasen ohne Schwerkraft. Davor ist az +1,2 g, der Sensor wurde
    also hochgeworfen oder aus der Hand fallen gelassen. Das ist kein Falltest von der Tischkante.
  - Der Vergleich mit dem Desktop (Schritt 6) entfällt (Entscheidung 17.11.2026).

**Falltest bestanden:** Die Fallphase ist mit az ≈ −1 g und aRes ≈ 1 g klar zu sehen. Die Dauer liegt mit
3–4 Messwerten bei 0,3–0,4 s und passt zur Erwartung von 0,386 s.

**Abnahme Test 8: bestanden** mit der Auswertung am Handy (Entscheidung Design-Chat 17.11.2026). Der Vergleich mit dem Desktop entfällt.

---

## Nachtrag N1/N2 (Entscheidungen Design-Chat 17.11.2026)

Umgesetzt laut Abschnitt „Nachtrag“ in `claude/story42_3_plan.md` mit der Freigabe vom 17.11. Version bleibt
0.1 (42). **Nicht committet.**

### Was gemacht wurde

- **N1 Von Hand getrennt bleibt getrennt:**
  - Neu `ConnectionStore.kt`: `SharedPreferences` „connection“, Wert `manual_disconnect`.
  - „Trennen“ setzt den Merker. Das gilt auch während des Verbindungsaufbaus und während einer Messung.
    - Status: „Getrennt (von Hand) – „Verbinden“ tippen“
    - Log: `CONN manual disconnect stored ok=…`
  - Beim Sichtbarwerden der App wird dann nicht verbunden.
    - Log: `CONN auto skipped: manual disconnect`
    - Status wie oben, auch nach einem Neustart
  - Tippen auf „Verbinden“ oder „Start“ löscht den Merker. Log: `CONN manual disconnect cleared by=connect|start ok=…`
  - Home-Taste, Verbindungsverlust und Bluetooth aus zählen nicht als „von Hand“.
- **N2:** Lässt du nach „Verbinden“ Bluetooth im Systemdialog zu, verbindet die App sofort weiter, wie schon bei
  „Start“.
- **Geändert:** `SensorViewModel.kt` (Merker), `MainActivity.kt` (Prüfung bei „automatisch“, Löschen bei
  Verbinden/Start, Bluetooth-Dialog).
- **Dateien unter `claude/`:**
  - Neue Regel in `CLAUDE.md`: Auswertungen und Nachträge kommen als Abschnitt in den Bericht.
  - `story42_5/6/7` stehen jetzt oben unter „Auswertungen nach den Abnahmetests“, die Einzeldateien sind
    gelöscht.

### Prüfungen

- `gradlew test`: 77 Tests, 0 Fehler. Keine neuen Tests, weil der Nachtrag keine Rechenlogik hat.
- `installDebug` aufs S20: erfolgreich.
- **Am S20 ohne Tippen:** App-Start ohne Merker verbindet wie bisher automatisch (`CONN 1 connect auto`, verbunden
  nach etwa 2,7 s).
- **Nicht am Gerät geprüft:** Trennen, Neustart mit Merker, Bluetooth-Dialog. Dafür muss man tippen, das ist
  Teil der Abnahmetests unten.

### Abnahmetests Nachtrag (Manfred, mit Sensor)

**N1-1 Getrennt bleibt getrennt:**
1. App offen und verbunden, „Trennen“ tippen: Oben steht „Getrennt (von Hand) – „Verbinden“ tippen“.
2. Home-Taste, dann zurück in die App: Sie bleibt getrennt, gleicher Text.

**N1-2 Auch nach Neustart:**
1. Nach N1-1 die App über „Letzte Apps“ wegwischen und neu öffnen.
2. Sie bleibt getrennt, gleicher Text.

**N1-3 „Verbinden“ hebt es auf:**
1. „Verbinden“ tippen: Die App verbindet sich.
2. Home und zurück: Sie verbindet sich wieder von selbst.

**N1-4 „Start“ hebt es auf:**
1. „Trennen“, dann „Start“: Die App verbindet sich und die Messung beginnt.
2. „Stopp“, dann Home und zurück: Sie verbindet sich wieder von selbst.

**N1-5 Nur von Hand zählt:**
1. Verbunden, Sensor in den Geschirrspüler, bis „Verbindung verloren“ dasteht, dann wieder herausnehmen.
2. Home und zurück: Die App verbindet sich von selbst.

**N1-6 „Trennen“ während einer Messung:**
1. „Start“, dann „Trennen“: „Messung beendet (getrennt): …“, Status „Getrennt (von Hand) …“.
2. Home und zurück: Sie bleibt getrennt.

**N2-1 Bluetooth über „Verbinden“:**
1. Bluetooth in den Schnelleinstellungen ausschalten, App öffnen: Hinweis „Bluetooth ist aus – „Verbinden“
   tippen“.
2. „Verbinden“, im Systemdialog „Zulassen“: Die App verbindet sich sofort, ohne nochmal zu tippen.

**N2-2 Ablehnen:**
1. Bluetooth wieder aus, „Verbinden“, im Systemdialog „Ablehnen“: „Fehler (Bluetooth ist aus – Einschalten
   abgelehnt)“.
2. Bluetooth danach wieder einschalten.

Danach Handy anstecken, ich werte die `CONN`-Zeilen aus. Nach der Abnahme entferne ich die TEMP-`SAMPLE`-Zeile,
vor dem Commit.

### Abnahme Nachtrag

- **Nachtrag N1/N2: abgenommen** (Manfred, 17.11.2026).
- **N1-4:** Beim ersten Versuch ist der Verbindungsaufbau mit **Status 133** gescheitert, beim zweiten Versuch
  ging es. Keine Änderung.
  - Log 14:12:20: `CONN manual disconnect cleared by=start`, dann `CONN 3 … DISCONNECTED status=133 (GATT_ERROR)`
    und `MEAS start cancelled, not connected: …`.
  - 14:12:57 erneut „Start“: verbunden, die Messung lief.
  - Der Merker war schon beim ersten Versuch gelöscht. Das ist richtig so, weil „Start“ getippt wurde.
- **Zum Vermerk, ebenfalls ohne Änderung:** Bei N2-1 kam nach dem Einschalten von Bluetooth noch zweimal
  Status 133. Die App hat dabei sofort weiterverbunden, wie in N2 vorgesehen. Erst der dritte Versuch um 14:18:47
  war erfolgreich.
  - 14:17:50 `CONN 1`, etwa 1 s nach „BT state ON“
  - 14:17:59 `CONN 2`
  - Status 133 ist ein allgemeiner Bluetooth-Fehler von Android. Er tritt kurz nach dem Einschalten von Bluetooth
    häufiger auf. Die App zeigt ihn als Fehler an und versucht nicht von selbst erneut, wie bisher.

## Abschluss

- **TEMP-`SAMPLE`-Zeile entfernt:** `logSampleTemp` und der Aufruf in `recordSample` (`SensorViewModel.kt`).
- `gradlew test`: 77 Tests, 0 Fehler.
- `installDebug` aufs S20: erfolgreich.
- **Am S20 ohne Tippen:** App-Start verbindet automatisch (`CONN 1 connect auto`).
- **Abnahme:**
  - **Abnahmetests 1–12: alle bestanden** (Manfred, 17.11.2026)
  - Achsentest (Wiederholung) bestanden
  - Falltest (Test 8) bestanden mit der Auswertung am Handy, Desktop-Vergleich entfällt
  - Nachtrag N1/N2 abgenommen
- **Nicht committet.**
