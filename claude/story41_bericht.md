# Story 41 – Kalibrierung – Bericht

**Abgenommen von Manfred am 17.11.2026** (inkl. Nachtrag N1). Nicht committet.

Stand 17.11.2026. Umgesetzt laut `claude/story41_plan.md` mit der Freigabe vom 17.11.: F1 ja, F2 ja, Text der
Bewegungsphase „Jetzt zügig in Bewegungsrichtung anschieben (noch x s)“. **Nicht committet.** Version 0.1 (41).

## Was gemacht wurde

**Neu:**
- `sensor/AxisCalibration.kt`: Ergebnis (X', Y', Z', |g|, Zeitpunkt), Umrechnung je Messwert, Speicherformat, Prüfung
- `sensor/CalibrationCalculator.kt`: Stillprüfung, Bewegungsbeginn, Richtung aus dem Anfahr-Fenster, alle Konstanten
- `sensor/CalibrationProcedure.kt`: geführter Ablauf (Vorlauf 2 s → Still 3 s → Bewegung max. 5 s), Zeit von außen
- `CalibrationStore.kt`: Speichern, Laden, Löschen in den App-Einstellungen (`SharedPreferences`)
- Tests:
  - `CalibrationCalculatorTest` (15)
  - `CalibrationProcedureTest` (6)
  - `AxisCalibrationCodecTest` (3)
  - Testdaten `CalibrationTestData`

**Geändert:**
- `SensorViewModel.kt`: Ablauf, Abbruch, Anzeige umgerechnet, Laden beim Start
- `SensorScreen.kt`: Block Kalibrierung mit Statuszeile, Schritt-Text, Meldung, drei Knöpfen
- `MainActivity.kt`: Knöpfe angebunden
- `app/build.gradle.kts`: 41 / „0.1 (41)“

Konstanten: `PREPARE_S = 2.0`, `STILL_DURATION_S = 3.0`, `STILL_MIN_DATA_S = 1.5`, `MOVEMENT_TIMEOUT_S = 5.0`,
`ACCEL_WINDOW_S = 0.3`, `MOVEMENT_THRESHOLD_G = 0.1`, `GRAVITY_MIN_G = 0.8`, `GRAVITY_MAX_G = 1.2`,
`MIN_SAMPLES = 2` (mindestens 2 Werte in der Stillphase und im Fenster, laut Briefing bzw. F1).

## Abweichungen und Hinweise

- **Test „Wackeln, Gegenprobe“:** Im Plan stand 0,09 g Abweichung. Im Test sind es 0,08 g, weil das künstliche
  Rauschen (±0,01 g je Achse) dazukommt. Mit 0,09 g läge der Wert knapp an der Grenze.
- **Test „|g| an den Grenzen“:** mit 0,801 und 1,199 g statt genau 0,8 / 1,2 g. Beim Mitteln vieler gleicher
  Werte entstehen winzige Rundungsfehler, ein Test genau auf der Grenze wäre Zufall.
- **„Abbruch“ ohne eigenen Unit-Test:** Ein Abbruch verwirft den Ablauf im ViewModel, dort gibt es keine
  Rechenlogik. Geprüft wird das in Abnahmetest 12.
- **Meldungen:** Bei Ablehnung und Abbruch steht hinten „– vorige Kalibrierung bleibt“. War noch keine da, steht
  „– weiterhin keine Kalibrierung“.
- **Zu wenige Werte im Anfahr-Fenster:** neuer Ablehnungsgrund „Zu wenige Messwerte beim Anschieben (n,
  mindestens 2) – bitte nochmal“. Im Briefing stand nur die Regel „mindestens 2 Werte“, nicht der Text.
- **Speichern fehlgeschlagen** (sollte nicht vorkommen): Die Kalibrierung gilt trotzdem. Die Meldung sagt dann
  „(Speichern fehlgeschlagen – gilt nur bis zum Schließen der App)“.

## Prüfungen

- `gradlew test`: **45 Tests, 0 Fehler**. Davon neu: Kalibrierung 15, Ablauf 6, Speicherformat 3. Bestehend:
  Parser 12, Statistik 9.
- `installDebug` aufs S20: erfolgreich.
- **Am S20 ohne Sensor** (Screenshot 10:31):
  - Version 0.1 (41)
  - „Kalibrierung: keine“
  - „Kalibrieren“, „Abbrechen“ und „Kalibrierung löschen“ grau (nicht verbunden, nicht kalibriert)
  - Log: `App started, version 0.1 (41)`, `CALIB load none`
- **Nicht am Gerät geprüft:**
  - „Abbrechen“ während des Ablaufs: braucht einen verbundenen Sensor und Tippen am Handy. Tippen per adb ist
    für das Testgerät in `CLAUDE.md` nicht als erlaubt aufgeführt, deshalb nicht gemacht. Das ist Abnahmetest 12.
  - Laden einer unlesbaren gespeicherten Kalibrierung: nur per Unit-Test (alle Gründe), nicht am Gerät.

---

## Anleitung für die Abnahmetests (Manfred, mit Sensor)

Vorbereitung: Handy am USB lassen oder nach den Tests anstecken, damit ich das Log auswerten kann. Sensor ein,
App öffnen, „Verbinden“.

Der Kalibrier-Ablauf am Bildschirm:
1. „Sensor so anbringen, wie er verwendet wird. Gleich 3 Sekunden still halten … 2 – 1“ (Vorlauf, noch nichts
   gemessen)
2. „Still halten … 3 – 2 – 1“ → jetzt **nicht bewegen**
3. „Jetzt zügig in Bewegungsrichtung anschieben (noch 5 s)“ → **jetzt** schieben
4. Ergebnis-Meldung unter der Kalibrier-Zeile

**1. Ohne Kalibrierung:** Verbinden. Unter den Werten steht „Kalibrierung: keine“. Sensor flach am Tisch:
az ≈ +1,00, ax und ay ≈ 0 (Rohwerte wie bisher). „Kalibrierung löschen“ ist grau.

**2. Kalibrieren flach:** Sensor flach am Tisch, „Kalibrieren“. Liegen lassen, bis „Jetzt zügig … anschieben“
kommt, dann den Sensor zügig ein Stück **nach vorne** schieben.
Erwartet:
- Meldung „Kalibriert – Schwerkraft 1,00 g, Bewegungsrichtung erkannt“ (± ein paar Hundertstel)
- Statuszeile „Kalibriert am 17.11. um HH:MM (Schwerkraft 1,00 g)“
- „Kalibrierung löschen“ ist jetzt aktiv

**3. Ruhetest:** Sensor liegt still: ax, ay, az ≈ 0,00, aRes ≈ 0,00 (wenige Hundertstel sind normal).

**4. Achsentest:**
- Sensor nach vorne schieben → ax schlägt beim Anfahren **positiv** aus
- nach links → ay positiv
- anheben → az positiv

**5. Abbremsen:** Neu kalibrieren, dabei **zügig anfahren, dann noch härter abstoppen**. Danach nach vorne
schieben → ax beim Anfahren weiterhin **positiv**, die Richtung ist also nicht verkehrt.
(Wichtig: Das Anfahren muss selbst schon spürbar sein. Ist es zu sanft, zählt erst das Abstoppen als Beginn.)

**6. Schräg:** Sensor schräg oder hochkant **hinlegen** (z. B. an ein Buch gelehnt) oder so halten.
Kalibrieren: still, dann in die gewünschte Richtung schieben.
Erwartet:
- Ruhe ≈ 0
- Bewegung in diese Richtung → ax positiv

Hinweise:
- **In der Hand gehalten sind in Ruhe etwa ±0,05 g normal.** Schon 3° andere Neigung als beim Kalibrieren
  ergeben so viel.
- In der Hand kann auch „Zu viel Bewegung“ kommen. Das ist kein Fehler, einfach nochmal.
- Hat die gewünschte Richtung einen Anteil nach oben oder unten, zählt nur der waagrechte Teil.

**7. Wackeln:** „Kalibrieren“, während „Still halten“ den Sensor bewegen → „Kalibrierung nicht übernommen:
Zu viel Bewegung – bitte still halten – vorige Kalibrierung bleibt“. Statuszeile unverändert.

**8. Keine Bewegung:** Nach „Jetzt zügig … anschieben“ nichts tun → nach 5 s „Kalibrierung nicht übernommen:
Keine Bewegung erkannt – vorige Kalibrierung bleibt“.

**9. Nur senkrecht:** Nach „Jetzt zügig … anschieben“ den Sensor nur gerade anheben → „Kalibrierung nicht
übernommen: Bewegung zu schwach oder zu senkrecht – bitte waagrecht in Bewegungsrichtung bewegen – …“.

**10. Merken:**
1. App mit „Zurück“ schließen und neu öffnen. Die Statuszeile zeigt die Kalibrierung mit Datum und Uhrzeit
   weiter, schon vor dem Verbinden.
2. Verbinden: Ruhe ≈ 0.

**11. Löschen:** „Kalibrierung löschen“ → Meldung „Kalibrierung gelöscht – Rohwerte“, Statuszeile
„Kalibrierung: keine“, wieder Rohwerte (az ≈ +1).

**12. Abbruch** (vorher einmal erfolgreich kalibrieren):
1. „Kalibrieren“, während des Ablaufs „Abbrechen“ → „Kalibrierung abgebrochen – vorige Kalibrierung bleibt“.
2. „Kalibrieren“, während des Ablaufs Home-Taste, dann zurück in die App → „Getrennt (App im Hintergrund)“ und
   „Kalibrierung abgebrochen (App im Hintergrund) – vorige Kalibrierung bleibt“.
3. Optional: während des Ablaufs „Trennen“ → „Kalibrierung abgebrochen (Verbindung beendet) – …“.

Bei allen drei bleibt die Statuszeile auf der vorigen Kalibrierung.

Danach Handy anstecken und mir Bescheid geben. Ich werte die `CALIB`-Zeilen aus und schreibe
`claude/story41_messung.md`.

## Log-Zeilen (`logcat`, Tag `Accelerate`)

```
CALIB load none | load ok X'=(…) Y'=(…) Z'=(…) g_abs=… at_ms=… | load invalid reason=… stored=…
CALIB start conn=N previous=none|calibrated
CALIB prepare done dropped_samples=N
CALIB still n=… span_s=… g=(…) g_abs=… max_dev=… result=ok|reject reason=…
CALIB move samples=… onset_s=… window_n=… mean_o=(…) mean_abs=… result=ok|reject reason=…
CALIB result ok X'=(…) Y'=(…) Z'=(…) g_abs=… at_ms=… | result reject reason=…
CALIB saved ok=true
CALIB abort reason=user|connection|background, previous calibration kept
CALIB cleared stored_removed=true
```

`onset_s` = Bewegungsbeginn in Sekunden ab „Jetzt zügig … anschieben“.

Gründe (`reason`):
- `still_too_few_data`
- `still_moved`
- `gravity_implausible`
- `no_movement`
- `window_too_few`
- `movement_weak`

---

## Ergebnis der Abnahmetests (17.11.2026, Manfred, Log-Auswertung in `claude/story41_messung.md`)

| Test | Ergebnis | Grundlage |
|---|---|---|
| 1 Ohne Kalibrierung | ok | Bildschirm (Manfred) |
| 2 Kalibrieren flach | ✔ | Log Lauf C: Schwerkraft 1,013 g, gespeichert |
| 3 Ruhetest | ok | Manfred, Bildschirm |
| 4 Achsentest | ✔ (kontrollierter Achsentest) | `claude/story41_achsentest.md`; siehe unten |
| 5 Abbremsen | ok | Manfred, Bildschirm; Log Lauf D angenommen (Anfahren 0,37 g) |
| 6 Schräg | ✔ | Log Lauf E: stark gekippt, Richtung waagrecht bestimmt |
| 7 Wackeln | ✔ | Log Lauf F: `still_moved`, 0,77 g |
| 8 Keine Bewegung | ✔ | Log Lauf G: `no_movement` nach 5,04 s |
| 9 Nur senkrecht | ✔ nach Nachtrag N1 (vorher: wurde angenommen) | Achsentest Schritt g, Abnahme N1 Test 2 |
| 10 Merken | ✔ | „Zurück“ ließ den Prozess weiterlaufen, daher eigene Prüfung 10:52: App beendet, neu gestartet → `CALIB load ok`, Statuszeile „Kalibriert am 17.11. um 10:49 (Schwerkraft 1,01 g)“ |
| 11 Löschen | ✔ | Log `cleared stored_removed=true` |
| 12 Abbruch | ✔ | Log `abort reason=user` und `abort reason=background`, vorige Kalibrierung blieb; „Trennen“ (optional) nicht gemacht |

**Test 4 (Achsentest):** Bei der Abnahme war das Ergebnis unsicher. Deshalb gab es einen kontrollierten
Achsentest mit einer Log-Zeile je Messwert (Entscheidung Design-Chat 17.11.). Auswertung in
`claude/story41_achsentest.md`:
- vorne → ax zuerst positiv (3 von 3)
- anheben → az zuerst positiv (3 von 3)
- seitlich: Manfred hat nach rechts geschoben → ay zuerst negativ (3 von 3). Das ist korrekt, Y' zeigt nach links.
- Ruhe nach dem Kalibrieren ≈ 0 (aRes 0,02 g). Nach Lageänderung des Sensors (7,5° schiefer abgelegt) etwa
  0,12 g, wie erwartet ohne Lagenachführung.

**Vorzeichen bestätigt.**

**Test 9 (nur senkrecht) – Befund, gelöst durch Nachtrag N1 (siehe unten).**
- Im Achsentest (Schritt g) wurde ein Anheben mit der Hand als Kalibrierung **angenommen**:
  - waagrechter Anteil im Fenster 0,19 g, über der Schwelle 0,1 g
  - senkrechter Anteil etwa 0,23 g
- Bei der Abnahme (Läufe A/B) waren zwei schwächere Versuche abgelehnt worden.
- Ob abgelehnt wird, hängt also davon ab, wie „sauber“ senkrecht die Hand hebt.
- Vorschlag (nicht umgesetzt): zusätzlich ablehnen, wenn der senkrechte Anteil im Fenster größer ist als der
  waagrechte (hier 0,23 > 0,19 → abgelehnt).
- Achtung: Die zuletzt gespeicherte Kalibrierung am S20 stammt aus diesem Anheben. Vor weiterem Gebrauch
  neu kalibrieren oder löschen.

## Abschluss

- Die vorübergehende `SAMPLE`-Logzeile des Achsentests ist wieder entfernt. Im Code gibt es keinen `TEMP`-Rest.
- `gradlew test`: 45 Tests, 0 Fehler. `installDebug` aufs S20: erfolgreich (Stand ohne `SAMPLE`-Zeile).
- Test 9: gelöst durch Nachtrag N1.
- Dateien unter `claude/`:
  - `story41_briefing.md`
  - `story41_referenz.md`
  - `story41_plan.md`
  - `story41_bericht.md`
  - `story41_messung.md`
  - `story41_achsentest.md`

## Nachtrag N1 (17.11.2026, Freigabe Manfred) – Ablehnung „zu senkrecht“

- **Hinweis:** Der erste Testversuch um 11:15/11:16 lief noch mit der Version ohne N1. N1 war da noch nicht
  umgesetzt; der Plan wartete auf Freigabe. Erkennbar daran, dass in `CALIB move` noch kein `mean_v=` steht.
  Test 2 wurde deshalb angenommen. Ab jetzt ist N1 installiert.
- **Umsetzung** (`CalibrationCalculator.evaluateMovement`): Im Anschiebe-Fenster wird zusätzlich das senkrechte
  Mittel (Anteil entlang Z') berechnet. Ablehnung `movement_vertical`, wenn |senkrecht| > |waagrecht|. Text:
  „Bewegung zu senkrecht – bitte waagrecht in Bewegungsrichtung anschieben“. Die Prüfung kommt nach
  `movement_weak`. Log `CALIB move … mean_abs=… mean_v=…`.
- **Tests:** 48 Tests, 0 Fehler. Neu:
  - Anheben mit den echten Werten aus dem Achsentest (waagrecht 0,19 g, senkrecht 0,23 g) → abgelehnt
  - zügiges waagrechtes Schieben mit kleinem senkrechtem Anteil → angenommen
  - Grenzfall waagrecht 0,20 g, senkrecht 0,19 g → angenommen
  - Log enthält `mean_v=`
- `installDebug` aufs S20: erfolgreich.
- Abnahmetests N1: siehe `claude/story41_plan.md`, Abschnitt „Nachtrag“.

### Abnahme N1 (17.11.2026, 11:20–11:21, App mit N1, erkennbar an `mean_v=`)

| Test | Ergebnis | waagrecht | senkrecht | Bewertung |
|---|---|---|---|---|
| 1 flach nach vorne | angenommen | 0,104 g | −0,075 g | ✔ |
| 2 mit der Hand anheben | **abgelehnt** `movement_vertical` | 0,290 g | +0,654 g | ✔ |
| 3 schräg nach vorne-oben | angenommen | 0,498 g | +0,224 g | ✔ mehr nach vorne als nach oben |

Alle drei Entscheidungen passen zu den Zahlen.

Hinweise:
- **Test 1:** Waagrecht 0,104 g lag nur knapp über der Schwelle 0,1 g. Senkrecht lag mit 72 % des waagrechten
  Werts unter der neuen Grenze.
  - Das senkrechte −0,075 g kommt vermutlich vom Abheben bzw. Andrücken der Hand beim Schieben.
  - Ein noch etwas zögerlicheres Schieben hätte „zu schwach“ ergeben.
  - Für die Praxis: zügig schieben.
- **Test 3:**
  - Beim Stillhalten wich ein Wert um 0,067 g ab, unter der Grenze von 0,1 g. Vermutlich wurde der Sensor kurz
    berührt.
  - Gespeichert ist jetzt die Kalibrierung aus Test 3 (Richtung schräg vorne, waagrecht gemessen). Für weitere
    Tests flach neu kalibrieren.

## Endstand

- **Abnahme:** Story 41 von Manfred am 17.11.2026 abgenommen, Tests 1–12 und N1 1–3.
- **Version:** 0.1 (41), versionCode 41.
- `gradlew test`: 48 Tests, 0 Fehler. Aufteilung:
  - Kalibrierung 18
  - Ablauf 6
  - Speicherformat 3
  - Parser 12
  - Statistik 9
- Kein `TEMP`-Code mehr (`SAMPLE`-Zeile entfernt).
- **Am S20 gespeichert:** die Kalibrierung aus N1-Test 3 (schräg vorne). Vor dem nächsten Einsatz flach neu
  kalibrieren.
- **Hinweise für spätere Stories:**
  - Anschiebe-Stärke oft knapp über 0,1 g (Schwelle ggf. neu bewerten).
  - Keine Lagenachführung: Schon wenige Grad Lageänderung ergeben 0,05–0,1 g (Out of Scope).
- **Geänderte und neue Dateien:**
  - Code: `SensorViewModel.kt`, `SensorScreen.kt`, `MainActivity.kt`, `app/build.gradle.kts`, neu
    `CalibrationStore.kt`, `sensor/AxisCalibration.kt`, `sensor/CalibrationCalculator.kt`,
    `sensor/CalibrationProcedure.kt`
  - Tests: 4 Testdateien unter `app/src/test/.../sensor/`
  - Unterlagen: `claude/story41_*.md`

Nicht committet.
