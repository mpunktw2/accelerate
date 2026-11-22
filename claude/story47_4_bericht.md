# Story 47 – Abtastrate einstellbar – Bericht

Stand 21.11.2026, Version **52** (Dev). Grundlage: `claude/story47_2_briefing.md`, Plan `claude/story47_3_plan.md`,
Freigabe vom 21.11.2026 (D1–D3, A1–A8, F1 ja, F2 ja, F3 Umschalter). Kein Commit.

## Kurzfassung

- **Alle fünf Raten bestätigt:** 10, 20, 50, 100, 200 Hz.
  - Bei jeder Rate stimmt der zurückgelesene Registerwert mit dem geschriebenen überein.
  - Die gemessene Rate liegt höchstens 0,7 % unter der gewählten.
  - In 20 s gab es keine Lücke und keinen verworfenen Block. Die Abweichung zwischen Index- und Empfangszeit lag
    unter 100 ms.
- **200 Hz ist Registerwert `0B`** (wie im WitMotion-SDK, nicht `0A` wie auf der Protokollseite).
- **Kein Unlock und kein Speichern nötig:** Die Rate wirkt sofort und bleibt über Trennen und Neuverbinden erhalten
  (zurückgelesen vor dem Schreiben). Im Sensor wird deshalb **nicht** gespeichert (R3).
- **Neuer Befund:** Der Sensor packt bei höheren Raten mehrere Pakete in eine Notification: 50 Hz 2, 100 Hz 4,
  200 Hz 8. Die Antwort `55 71` kommt zusammen mit Datenblöcken in einer Notification. Der Client nimmt nur den
  Antwortblock heraus, die Datenblöcke gehen normal weiter.
- **Live-Kurve bei 200 Hz, 5 min:**
  - Die Zeichendauer liegt im Mittel bei **19,8 ms**, maximal bei 35,8 ms, und wächst mit der Messdauer. Zum
    Vergleich: 20 s bei 200 Hz waren 7,6 ms.
  - Laut Plan ist das „deutlich“ (> 16 ms). Ein Vorschlag steht unten. Optimiert habe ich nichts (R7).
- `gradlew test`: **155 Tests, alle grün** (126 bisherige + 29 neue).

## Was umgesetzt ist

**Bauteile (rein in Kotlin, getestet)**

| Datei | Inhalt |
|---|---|
| `sensor/SampleRate.kt` | enum 10/20/50/100/200 Hz mit `key`, `hz`, `register`; `fromKey`, `fromRegister`; `REGISTER_200_HZ = 0x0B`; Erststart 10 Hz |
| `sensor/SensorCommand.kt` | Befehlsbytes (Rate, Lesen, Unlock, Speichern); Auswertung `55 71` (gültig / anderes Register / zu kurz / keine Antwort); `withoutReplies` nimmt Antwortblöcke aus einer Notification |
| `sensor/RateSetup.kt` | Abfolge als Zustandsmaschine, Muster `ConnectRetry`. Beim Verbinden: vorher lesen (F2) → schreiben → zurücklesen → Bandbreite lesen. Beim Ändern: schreiben → zurücklesen. Unlock und Speichern über `RATE_UNLOCK` bzw. `RATE_SAVE` (beide `false`). Eine Antwort darf vor der Schreibbestätigung kommen |
| `RateStore.kt` | Prefs `"sensor"`, Schlüssel `"rate"`, Muster `ViewStore` |
| `chart/DrawTiming.kt` | Zeichendauer je Bild, Logzeile `DRAW frames=… mean_ms=… max_ms=…` beim Stopp (D3) |

**BLE-Client** (`sensor/Wt901BleClient.kt`)
- Zustand `CONFIGURING` nach dem CCCD, Status #34 „Verbinde …“ / „stelle Abtastrate ein“ (D2).
- Schreiben an FFE9 mit Antwort, immer nur eine GATT-Operation auf einmal, Frist je Schritt 1 s (D1).
- Erwartete `55 71`-Antworten nimmt der Client heraus und schreibt sie ins Log. Nicht erwartete bleiben im Parser
  `OTHER_FRAME` (R8, A3).
- `changeRate(rate)` ändert die Rate bei bestehender Verbindung.
- Fehlt FFE9, wird das geloggt. Die Verbindung bleibt dann bestehen, Ergebnis „nicht bestätigt“ (R5).
- Trennen bzw. Verbindungsverlust während `CONFIGURING` wird behandelt wie in `CONNECTING`.

**ViewModel / Oberfläche**
- Die Rate wird beim Start geladen (`RATE load …`, unbekannter Wert → Erststart mit Logzeile).
- `selectRate` speichert sofort und schreibt bei bestehender Verbindung sofort.
- Gesperrt (mit Logzeile) während Messung, Kalibrierung, wartendem Start, Verbindungsaufbau und laufender Änderung.
- Nach einer bestätigten Änderung beginnt die Statistik neu, vorher kommt
  `STATS kind=summary … end=rate_change` (F1).
- Ist die Rate nicht bestätigt, erscheint eine Meldung der Art Fehler (R5), z. B. „Rate 100 Hz nicht übernommen –
  Sensor liefert 10 Hz“.
- **Rohwerte, rechte Spalte:** Überschrift „Abtastrate“, darunter Umschalter in zwei Reihen („10 Hz · 20 Hz · 50 Hz“
  / „100 Hz · 200 Hz“). Gesperrt sind sie grau.
- **Rohwerte, Statistik:** neue Zeile „Rate gewählt“ (R6):
  - „50 Hz“
  - „50 Hz …“, solange sie geschrieben wird
  - „50 Hz – Sensor 10 Hz“
  - „50 Hz – nicht bestätigt“
- Neue Texte in `strings.xml`.

**Statistik** (`sensor/SampleStatistics.kt`, R7)
- Laufwerte statt aller Abstände: Anzahl, erste und letzte Zeit, Minimum, Maximum, Lücken. Die Anzeige und die
  `STATS`-Zeile sind inhaltlich gleich.
- Lückenregel: Abstand > max(3 × mittlerer Abstand der letzten 10 s, 250 ms). Bei 10 Hz bleibt sie wie bisher. Bei
  gebündelten Werten gibt es keine Fehlalarme. Im Versuch war `gaps=0` bei allen Raten, obwohl `int_min_ms=0.0`.

**Version** 52.

## Versuch am S20 (21.11.2026, Sensor WT901BLE `E3:17:5F:C3:71:CA`)

Build A: `RATE_UNLOCK = false`, `RATE_SAVE = false`, `REGISTER_200_HZ = 0x0B`. Weitere Builds (mit Unlock, mit
Speichern, `0A`) waren nicht nötig.

Ablauf je Rate:
1. In Rohwerte wählen (Schreiben und Zurücklesen bei bestehender Verbindung).
2. In Hanteltraining 21 s messen.

Werte aus `MEAS stop` und `STATS`.

| Rate | Register | Unlock | Speichern | zurückgelesen | gemessen | Abweichung | Pakete je Notification | Lücken | verworfen | max Index ↔ Empfang | bestätigt |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 10 Hz | `06` | nein | nein | `06` | 9,933 Hz | −0,7 % | 1 (20 B) | 0 | 0 | 34,0 ms | **ja** |
| 20 Hz | `07` | nein | nein | `07` | 19,896 Hz | −0,5 % | 1 (20 B) | 0 | 0 | 52,2 ms | **ja** |
| 50 Hz | `08` | nein | nein | `08` | 49,737 Hz | −0,5 % | 2 (40 B) | 0 | 0 | 47,0 ms | **ja** |
| 100 Hz | `09` | nein | nein | `09` | 99,433 Hz | −0,6 % | 4 (80 B) | 0 | 0 | 45,6 ms | **ja** |
| 200 Hz | `0B` | nein | nein | `0B` | 199,097 Hz | −0,5 % | 8 (160 B) | 0 | 0 | 62,6 ms | **ja** |

Weitere Ergebnisse:
- **Liste nach R2:** alle fünf Raten. Das enum bleibt vollständig.
- **Ohne Speichern:** Die Rate wirkt sofort, die Messung danach hat die neue Rate. Nach Trennen und Neuverbinden
  liest die App vor dem Schreiben `0x08` (50 Hz) zurück: Die nicht gespeicherte Rate bleibt also im Sensor, bis er
  ausgeschaltet wird.
- **Nicht geprüft:** Gilt die Rate auch nach Aus- und Einschalten des Sensors? Den Sensor konnte ich nicht selbst
  ausschalten. Für die App ist das egal, sie schreibt bei jedem Verbinden.
- **Ein Fremdprogramm** (z. B. die Desktop-Bridge) bekommt nach einer App-Sitzung bis zum Ausschalten die zuletzt
  gewählte Rate. Deshalb habe ich am Ende 10 Hz eingestellt (A7). Gespeichert wurde nie.
- **Bandbreite** (R4, nur gelesen): Register `0x1F` = `0x04` bei jeder Verbindung. Je nach Quelle bedeutet das
  42 Hz (SDK) bzw. 21 Hz (Doku-Beispiel).
- **Ablauf beim Verbinden:** etwa 0,35–0,4 s zusätzlich. Die Zeit bis „Verbunden“ betrug 2,6–5,2 s, je nachdem wie
  schnell der Sensor gefunden wurde.
- **Umstellen bei bestehender Verbindung:** etwa 0,2–0,3 s. Die Messwerte liefen ununterbrochen weiter.

### Live-Kurve (R7)

| Messung | Rate | Dauer | Bilder | Zeichnen Mittel | Zeichnen max |
|---|---|---|---|---|---|
| Hanteltraining | 10 Hz | 21 s | 209 | 7,6 ms | 11,6 ms |
| Hanteltraining | 200 Hz | 21 s | 211 | 7,6 ms | 15,1 ms |
| **Hanteltraining** | **200 Hz** | **301 s** | **2974** | **19,8 ms** | **35,8 ms** |

- Bei 5 min mit 200 Hz: 59 840 Werte, 198,6 Hz, keine Lücke, max. Abweichung Index ↔ Empfang 87,5 ms.
- Die Kurve wird 10-mal je Sekunde neu gezeichnet. 20 ms je Bild sind also etwa 20 % der Zeit des Main-Threads.
- Ob man das Ruckeln sieht, konnte ich am Screenshot nicht beurteilen. Bitte bei der Abnahme (Test 5) darauf achten.
- **Ursache:** Die Live-Ansicht zeigt immer die ganze Messung ab 0 s, so dass jedes Bild über alle Werte läuft.
- **Vorschlag** (nicht umgesetzt, eigene Story oder Nachtrag):
  - Variante A: Während der Messung nur die letzten z. B. 10 s zeigen (gleitendes Fenster). Nach dem Stopp bleibt
    alles wie bisher.
  - Variante B: Für die Ausdünnung Minimum und Maximum je Block vorab berechnen.

  A ist einfacher und hält die Zeichendauer konstant.

### Kalibrierung bei höheren Raten (Hinweis für Story 59)

Der Sensor lag ruhig. Die Kalibrierung habe ich gestartet und ohne Anschieben laufen lassen.

| Rate | Werte Stillphase | max. Abweichung | Ergebnis |
|---|---|---|---|
| 10 Hz | 30 | 0,0008 g | still ok, dann „Keine Bewegung erkannt“ (erwartet) |
| 50 Hz | 148 | 0,0009 g | still ok, dann „Keine Bewegung erkannt“ (erwartet) |
| 200 Hz | 592 | 0,0011 g | still ok, dann „Keine Bewegung erkannt“ (erwartet) |

Das Rauschen liegt bei der eingestellten Bandbreite weit unter der Schwelle von 0,1 g. Die befürchtete häufigere
Ablehnung „Zu viel Bewegung“ zeigt sich in Ruhe nicht. Eine Kalibrierung mit Anschieben bei 50 Hz bleibt für die
Abnahme (Test 7).

## Selbstprüfung am S20

| Prüfung | Ergebnis |
|---|---|
| Auswahl nur in Rohwerte, unter Verbinden/Trennen | ok (Screenshot). In Default und Hanteltraining gibt es keine |
| Umstellen 10 → 20 → 50 → 100 → 200 → 50 → 10 Hz | ok, je „confirmed“ im Log. „Rate gewählt“ und „Rate letzte Sekunde“ passen (z. B. 50 Hz / 50,0 Hz) |
| Neustart der App | Die gespeicherte Rate wird geladen (`RATE load …`) und beim Verbinden geschrieben |
| Trennen und neu verbinden mit 50 Hz | ok: vorher gelesen 50 Hz, geschrieben, bestätigt |
| Messmeldung | unverändert, z. B. „4224 Werte · 21,2 s · 199,1 Hz“ |
| Statistik nach Wechsel | ok: `STATS kind=summary … end=rate_change`, danach neue Werte |
| Fehlerwege (keine Antwort, falscher Wert, FFE9 fehlt) | am Gerät nicht auslösbar. Abgedeckt durch `RateSetupTest` und `SensorCommandTest` |
| Sperre während einer Messung | In Rohwerte gibt es keine Messung. Die Regel steht im Code (`RATE select … ignored reason=…`), am Gerät habe ich sie nicht eigens ausgelöst |

**Befund Rohwerte:** Mit der neuen Zeile „Rate gewählt“ reicht die Statistik-Spalte bei bestehender Verbindung eine
Zeile über den unteren Rand („Verbindungsabbrüche … 0“). Der Bereich lässt sich wie bisher scrollen. Ändern würde
ich das nur auf Wunsch.

## Tests

- **Neu:**
  - `SampleRateTest` (4)
  - `SensorCommandTest` (9, auch Daten und Antwort in einer Notification)
  - `RateSetupTest` (9)
  - `SampleStatisticsTest` +5 (50/200 Hz, gebündelt ohne Fehl-Lücken, echte Lücke bei 200 Hz, kurze Pause unter
    250 ms, 10-Hz-Regel)
  - `RecordingTest` +1 (50/200 Hz)
  - `CalibrationCalculatorTest` +1 (gleiches Ergebnis bei 50/200 Hz)
- **Geändert:**
  - `ConnectionStatusTest`: #34 ergänzt.
  - `CalibrationCalculatorTest.sameResultAt10HzAnd100Hz`: Die Ablehnung wird jetzt auch bei 50 und 200 Hz geprüft.
- Alle 126 bisherigen Tests sind grün.

## Abweichungen vom Plan

- **Notification mit Daten und Antwort:** Laut Auszug sollte eine Notification bei der Standard-MTU höchstens 20 Byte
  haben. Tatsächlich hat der Sensor bzw. das Handy eine größere MTU, und der Sensor bündelt. Dafür gibt es neu
  `SensorCommand.withoutReplies`. Sonst wären beim Umstellen während einer Verbindung einzelne Datenblöcke verloren
  gegangen. Das habe ich beim ersten Verbinden im Log gesehen und vor dem Versuch behoben.
- Sonst keine.

## Geänderte und neue Dateien

- Geändert: `sensor/Wt901BleClient.kt`, `sensor/SampleStatistics.kt`, `SensorViewModel.kt`, `SensorScreen.kt`,
  `MainActivity.kt`, `ConnectionStatus.kt`, `ui/Components.kt`, `chart/AccelChart.kt`, `res/values/strings.xml`,
  `app/build.gradle.kts`, Tests wie oben.
- Neu: `sensor/SampleRate.kt`, `sensor/SensorCommand.kt`, `sensor/RateSetup.kt`, `RateStore.kt`,
  `chart/DrawTiming.kt`, `SampleRateTest.kt`, `SensorCommandTest.kt`, `RateSetupTest.kt`.

Commit (macht Manfred): `52: Story A47 - Abtastrate einstellbar`, Tag `v52`.

---

## Nachtrag 1 (22.11.2026)

Grundlage: Nachtrag 1 von Manfred vom 22.11.2026. Abnahme sonst ok. Version bleibt **52** (gleicher Story-Commit).
Kein Commit.

### Kurzfassung

1. **Meldungstext:** „Kalibrierung nicht übernommen: …“ heißt jetzt **„Kalibrierung nicht ok: …“**. Das gilt für alle
   Gründe und auch für „interner Fehler“. Die Logzeile `message:` zeigt denselben Text. Am S20 geprüft.
2. **Rohwerte:** Die Zeilen stehen in allen drei Spalten enger, die Schrift bleibt gleich groß. Die Statistik-Spalte
   passt am S20 bei bestehender Verbindung jetzt ganz auf den Schirm, mit etwa zwei Zeilen Reserve. Beim Wischen
   bewegt sich nichts.
3. **Kalibrierung „Bewegung zu schwach“:** **Das kommt nicht von Story 47.** Die Kalibrierung bekommt bei 10 Hz
   dieselben Werte mit denselben Zeitstempeln wie in Version 51. Die Logs zeigen das bekannte Schwellenproblem: Der
   Beginn der Bewegung wird erkannt, aber der Mittelwert über das 0,3-s-Fenster bleibt unter 0,1 g. **Nur Befund,
   keine Änderung.** Die Lösung kommt mit Story 59.
- `gradlew test`: 155 Tests, alle grün.

### 1. Meldungstext

- `SensorViewModel.finishCalibration`: Beide Texte (Ablehnung mit Grund, interner Fehler) beginnen jetzt mit
  „Kalibrierung nicht ok: “. Die Logzeile `message: [error] …` gibt den Meldungstext wieder und hat sich damit
  mitgeändert. Die Logzeile `CALIB result reject reason=…` bleibt gleich.
- Geprüft am S20 (Default, Kalibrieren, Sensor nicht bewegt):
  `message: [error] Kalibrierung nicht ok: Keine Bewegung erkannt – vorige Kalibrierung bleibt`, genauso auf dem
  Schirm.
- Ältere Berichte (z. B. `story58_5_bericht.md`) nennen noch den alten Text. Die habe ich nicht geändert.

### 2. Rohwerte ohne Scrollen

- Vorher (Screenshot S20, verbunden): In der Statistik-Spalte war die letzte Zeile („… 0“ bei
  Verbindungsabbrüche) abgeschnitten, es fehlte etwa eine Zeile.
- Änderung in `SensorScreen.kt`, wirkt nur in der Ansicht Rohwerte und gleich in allen drei Spalten:
  - Zeilenhöhe der Rohwerte-Schrift von 16 auf 14 sp. Die Schriftgröße bleibt 12 sp.
  - Der zusätzliche Abstand von 2 dp zwischen den Zeilen fällt weg.
- **Warum beides:** Die kleinere Zeilenhöhe allein hat nur die umgebrochenen Zeilen enger gemacht (z. B. „Abstand
  min / Mittel / max“). Einzeilige Zeilen sind so hoch wie die Schrift selbst, das sind bei dieser Schrift etwa 14 sp.
  Bei ihnen änderte sich nichts, und es fehlte immer noch fast eine Zeile. Ohne den 2-dp-Abstand haben jetzt alle
  Zeilen denselben Abstand von 14 sp, egal ob einzeilig oder umgebrochen. Das ist etwa ⅛ enger als vorher.
- Ergebnis am S20 (verbunden, 10 Hz): Die ganze Statistik ist sichtbar, unten bleibt Platz für etwa zwei Zeilen.
  Beim Wischen nach oben bewegt sich nichts (Screenshot vorher und nachher gleich). Die Zeilen sind gut lesbar, die
  Punktlinien und Werte sind sauber getrennt.
- Die Reserve reicht z. B. für „Rate gewählt … 50 Hz – nicht bestätigt“, falls das umbricht. Das Scrollen bleibt als
  Sicherheitsnetz erhalten.

### 3. Kalibrierung „Bewegung zu schwach“ – Analyse

**Logcat vom 22.11.2026** (Sensor flach, Z nach oben; gespeicherte Kalibrierung vom 21.11. 15:23 in derselben Lage):

| Zeit | Rate | Still: n / max. Abweichung | Beginn nach | Werte im Fenster | mittl. waagrecht | mittl. senkrecht | Ergebnis |
|---|---|---|---|---|---|---|---|
| 09:21:46 | 50 Hz | 148 / 0,0009 g | 0,63 s | 13 | 0,088 g | −0,004 g | zu schwach |
| 09:21:56 | 50 Hz | 150 / **3,35 g** | – | – | – | – | Zu viel Bewegung (Stoß in der Stillphase) |
| 09:22:07 | 50 Hz | 150 / 0,0010 g | – | – | – | – | abgebrochen |
| 09:22:14 | 50 Hz | 150 / 0,0010 g | 0,71 s | 16 | 0,018 g | −0,007 g | zu schwach |
| 09:22:23 | 50 Hz | 150 / 0,037 g | 0,43 s | 14 | 0,078 g | −0,001 g | zu schwach |
| 09:22:31 | 50 Hz | 148 / 0,046 g | 0,69 s | 18 | 0,037 g | +0,032 g | zu schwach |
| 09:26:57 | 10 Hz | 30 / 0,0015 g | 1,37 s | 4 | 0,062 g | +0,014 g | zu schwach |
| 09:27:05 | 10 Hz | 30 / 0,0013 g | 0,68 s | 4 | 0,084 g | −0,036 g | zu schwach |
| 09:27:13 | 10 Hz | 30 / 0,0007 g | 0,77 s | 3 | 0,076 g | −0,017 g | zu schwach |
| 09:27:22 | 10 Hz | 30 / 0,052 g | 0,89 s | 4 | 0,092 g | −0,109 g | zu schwach |

(Beginn nach = Zeit vom Ende der Stillphase bis zum ersten Wert mit Abweichung über 0,1 g. Die einzelnen Werte im
Fenster stehen nicht im Log, nur ihre Mittelwerte.)

**Was die Logs zeigen**
- Die Stillphase ist bei allen Versuchen in Ordnung, nur einer hatte einen Stoß. Die Schwerkraft liegt stabil bei
  1,013 g. Es fehlen keine Werte: bei 10 Hz 30 je 3 s, bei 50 Hz 148–150.
- Der Beginn der Bewegung wird jedes Mal erkannt. Mindestens ein Wert liegt also über 0,1 g.
- Über das 0,3-s-Fenster ab diesem Wert bleibt der Mittelwert der waagrechten Beschleunigung aber unter 0,1 g:
  0,02–0,09 g, vier Versuche knapp darunter (0,08–0,09 g).
- Der Schub ist also kurz. Nur die ersten Werte liegen über 0,1 g, danach fällt die Beschleunigung ab oder kehrt sich
  ins Bremsen um. Damit sinkt der Mittelwert.
- Beim letzten 10-Hz-Versuch war außerdem der senkrechte Anteil (0,109 g) größer als der waagrechte.
- Das ist das Schwellenproblem, das im Auszug (Abschnitt 4, „Auswirkungen auf die Schwellen“) und als Hinweis für
  Story 59 beschrieben ist.

**Hat Story 47 die Kalibrierung verändert?** Nein. Geprüft habe ich:

| Stelle | Befund |
|---|---|
| `CalibrationCalculator.kt`, `CalibrationProcedure.kt`, `AxisCalibration.kt` | gegenüber v51 unverändert (`git diff` leer), letzte Änderung Story 41 |
| `Wt901Parser.kt` (Zerlegen, Zeitstempel) | unverändert. Jeder Wert bekommt die Empfangszeit seiner Notification, wie bisher |
| Datenfluss ViewModel `onNotification` → `procedure.onSample` | unverändert. Der Diff von `SensorViewModel.kt` betrifft nur die Rate, die Statistik, `DrawTiming` und den Meldungstext |
| `withoutReplies` / Herausnehmen von Antworten im Client | greift nur, solange ein Rate-Schritt auf eine Antwort wartet (`RateSetup.onReply` → `null`, wenn nichts erwartet wird). Während der Kalibrierung ist der Ratenwechsel gesperrt (`RATE select … ignored reason=calibrating`), es wartet also nichts. Alle Notifications gehen unverändert weiter |
| Gebündelte Pakete | bei 10 Hz keine Bündelung: Laut `STATS` `notif_len=20:1094`, eine Notification je Wert, `rejected=0`. Bei 50 Hz zwei Werte je Notification mit gleicher Zeit. Das verschiebt die Fenstergrenze um höchstens 20 ms und ändert den Mittelwert nicht wesentlich |
| Rate beim Start der Kalibrierung | bei den 10-Hz-Versuchen bestätigt (`rate change result confirmed 10 Hz`, Register `0x06`). Das ist derselbe Wert, den der Sensor vor Story 47 von sich aus hatte (vor dem Schreiben gelesen: `0x06`). Die Bandbreite `0x04` wird nie geschrieben, nur gelesen |

**Vergleich mit v51:** Die betroffenen Stellen (Rechnung, Ablauf, Parser, Datenweg) sind Byte für Byte gleich. Bei
10 Hz kommen bei der Kalibrierung also dieselben Werte mit denselben Zeiten an wie mit Version 51. Eine
Vergleichsmessung mit installierter v51 habe ich nicht gemacht. Sie würde die App-Daten überschreiben (Kalibrierung,
Rate), und der Code-Vergleich ist eindeutig.

**Warum es mit 50/51 ging und heute nicht:** Am Code liegt es nicht. Wahrscheinlich liegt es an der Art des
Anschiebens: Ein kurzer, harter Schub erzeugt einen hohen Spitzenwert, der Mittelwert über 0,3 s bleibt aber unter
0,1 g. Die erfolgreiche Kalibrierung vom 21.11. 15:23 war in derselben Lage (flach). Mit welcher Version sie gemacht
wurde, steht nicht mehr im Log.

**Ergebnis:** keine Rückwirkung von Story 47 → nur Befund, keine Änderung. Für Story 59 sind diese Logs ein gutes
Beispiel:
- Der Schub ist kürzer als das 0,3-s-Fenster.
- Die Spitze liegt über 0,1 g, der Mittelwert darunter.

### Selbstprüfung am S20 (22.11.2026)

| Prüfung | Ergebnis |
|---|---|
| Rohwerte, verbunden, 10 Hz: Statistik vollständig sichtbar | ok, etwa zwei Zeilen Reserve (Screenshot) |
| Wischen in Rohwerte | Es bewegt sich nichts |
| Lesbarkeit der Zeilen | gut, Schriftgröße unverändert |
| Kalibrierung ohne Bewegung | Meldung „Kalibrierung nicht ok: Keine Bewegung erkannt – vorige Kalibrierung bleibt“, Log gleich |
| Verbinden mit Rate | ok, `rate result confirmed 10 Hz` |
| Ansicht am Ende | wieder Rohwerte, Rate 10 Hz |

### Geänderte Dateien (Nachtrag 1)

- `SensorViewModel.kt` (Meldungstext)
- `SensorScreen.kt` (Zeilenhöhe der Rohwerte-Schrift, kein zusätzlicher Abstand in den drei Spalten)

---

## Nachtrag 2 (22.11.2026)

Grundlage: Nachtrag 2 von Manfred vom 22.11.2026. Zügiges Schieben über etwa 30 cm klappt (50 Hz), kurzes Anstoßen
nicht. Version bleibt **52**. Kein Commit.

### Kurzfassung

- **Anweisung in der Kalibrier-Karte** (Bewegungsphase), gewählter Text:
  **„Jetzt zügig mindestens 30 cm in Bewegungsrichtung schieben – flach, nicht anstoßen (noch 4 s)“**
  - Am S20 passt der Text ohne Kürzung in die Karte, er bricht auf drei Zeilen um.
  - „flach“ steht für „flach halten, nicht anheben“. Das war das kürzeste Wort, das noch hineinpasst.
- **Meldung bei „Bewegung zu schwach“:** Der Hinweis „– zügig mindestens 30 cm schieben“ ist angehängt.
  **Aber:** Auf dem S20 ist er in der einzeiligen Meldungszeile **nicht sichtbar**, weil der Text vorher mit „…“
  gekürzt wird. Er steht nur im Log. Ein Vorschlag steht unten.
- Schwellen, Fenster und Ablauf sind unverändert (Story 59).
- `gradlew test`: 155 Tests, alle grün.

### Änderungen

| Stelle | vorher | jetzt |
|---|---|---|
| Karte, Bewegungsphase (`SensorViewModel.handleStep`) | „Jetzt zügig in Bewegungsrichtung anschieben (noch 5 s)“ | „Jetzt zügig mindestens 30 cm in Bewegungsrichtung schieben – flach, nicht anstoßen (noch 5 s)“ |
| Ablehnung `movement_weak` (`CalibrationCalculator`) | „Bewegung zu schwach oder zu senkrecht – bitte waagrecht in Bewegungsrichtung bewegen“ | dasselbe + „ – zügig mindestens 30 cm schieben“ |

Die ganze Meldung lautet damit: „Kalibrierung nicht ok: Bewegung zu schwach oder zu senkrecht – bitte waagrecht in
Bewegungsrichtung bewegen – zügig mindestens 30 cm schieben – vorige Kalibrierung bleibt“.

Die Ablehnung „Bewegung zu senkrecht – bitte waagrecht in Bewegungsrichtung anschieben“ (`movement_vertical`) habe
ich nicht geändert. Der Nachtrag nennt nur „zu schwach“, obwohl auch dort „anschieben“ steht.

### Prüfung am S20

- **Karte:** Kalibrieren in Default, Screenshot in der Bewegungsphase. Der Text steht vollständig auf drei Zeilen,
  darunter „Abbrechen“. Nichts ist abgeschnitten, und die Karte deckt die Kurve nicht weiter ab als vorher die
  Vorbereitungs-Anweisung.
- **Meldung „zu schwach“:** Die konnte ich nicht auslösen, weil ich den Sensor nicht bewegen kann. Ohne Bewegung
  kommt „Keine Bewegung erkannt“, das ist geprüft und unverändert.
- **Sichtbarkeit in der Meldungszeile:** Am S20 zeigt die Zeile etwa 52 Zeichen, z. B. „Kalibrierung nicht ok:
  Keine Bewegung erkannt – vorig…“. Bei „zu schwach“ endet sie also etwa bei „Kalibrierung nicht ok: Bewegung zu
  schwach oder zu se…“. Der neue Hinweis ist am Schirm nicht zu sehen.
- Ohne Absicht bemerkt: Um 09:36 gab es eine erfolgreiche Kalibrierung (Status „Kalibriert am 22.11. um 09:36“) bei
  50 Hz. Meine Prüfung ohne Bewegung hat sie nicht verändert („vorige Kalibrierung bleibt“). Die Rate (50 Hz) habe
  ich so gelassen.

### Vorschlag (nicht umgesetzt, bitte entscheiden)

Damit der Hinweis bei „zu schwach“ auch am Schirm zu sehen ist, sollte er am Anfang stehen, z. B.:

**„Kalibrierung nicht ok: zügig mindestens 30 cm schieben (Bewegung zu schwach) – vorige Kalibrierung bleibt“**

Bis „(Bewegung zu schwach)“ sind das etwa 54 Zeichen, das passt am S20 gerade noch in die Zeile. Der Teil „oder zu
senkrecht – bitte waagrecht …“ fiele dann weg. Das Anheben deckt schon „flach“ in der Karte ab.

### Geänderte Dateien (Nachtrag 2)

- `SensorViewModel.kt` (Anweisung Bewegungsphase)
- `sensor/CalibrationCalculator.kt` (Text der Ablehnung `movement_weak`)

---

## Nachtrag 3 (22.11.2026)

Grundlage: Nachtrag 3 von Manfred vom 22.11.2026. Die gewünschten Texte waren mit 67 bzw. 76 Zeichen zu lang für die
Meldungszeile (am S20 etwa 52 Zeichen). Auf Rückfrage hat Manfred die kürzere Variante ohne „nicht ok“ freigegeben.
Version bleibt **52**. Kein Commit.

### Kurzfassung

| Grund | sichtbarer Anfang der Meldung | Zeichen |
|---|---|---|
| `movement_weak` | **„Kalibrierung: zu schwach – zügig ≥ 30 cm schieben“** | 49 |
| `movement_vertical` | **„Kalibrierung: zu senkrecht – flach schieben“** | 43 |

- Danach folgt wie bisher „ – vorige Kalibrierung bleibt“ bzw. „ – weiterhin keine Kalibrierung“. Das wird am S20
  meist mit „…“ gekürzt und ist dann im Tooltip (Antippen der Meldung) und im Log ganz zu sehen.
- Alle anderen Gründe bleiben bei „Kalibrierung nicht ok: …“, auch „interner Fehler“.
- „nicht anheben“ fällt weg, „flach“ sagt dasselbe. Beim schwachen Schub fällt der frühere Zusatz „oder zu senkrecht“
  weg.
- Schwellen und Ablauf sind unverändert.
- `gradlew test`: **156 Tests, alle grün** (1 neuer).

### Umsetzung

- `sensor/CalibrationCalculator.kt`:
  - `Rejection` hat jetzt einen Vorspann und `messageDe` = Vorspann + Text.
  - Vorspann ist normalerweise „Kalibrierung nicht ok: “, für die beiden Bewegungsgründe „Kalibrierung: “.
  - Die Texte der beiden Bewegungsgründe sind neu.
- `SensorViewModel.kt`: Die Meldung ist `messageDe` + Zusatz „vorige Kalibrierung bleibt“ bzw. „weiterhin keine
  Kalibrierung“. „interner Fehler“ bleibt bei „Kalibrierung nicht ok: “.
- `CalibrationCalculatorTest`:
  - Die beiden Textprüfungen sind angepasst.
  - Neu ist `movementMessagesFitTheMessageLine`. Beide Meldungen haben bis „schieben“ höchstens 52 Zeichen und enden
    dort.

### Prüfung

- **Am S20 nicht auslösbar:** Beide Meldungen brauchen eine echte Bewegung des Sensors, und den kann ich nicht bewegen.
  Stattdessen prüft der Unit-Test die Länge (≤ 52 Zeichen).
- **Grundlage für die 52:** Screenshot von Nachtrag 1. Die Zeile zeigte „Kalibrierung nicht ok: Keine Bewegung erkannt
  – vorig…“, das sind 53 Zeichen vor dem „…“.
  - Die neuen Anfänge haben 49 bzw. 43 Zeichen, also 3 bzw. 9 Zeichen Reserve.
  - Die Schrift ist nicht gleich breit. Eine kleine Unsicherheit bleibt deshalb bei „zu schwach – zügig ≥ 30 cm
    schieben“. Die 49 Zeichen enthalten aber viele schmale Zeichen, verglichen mit dem gemessenen Text.
- Installiert am S20. Die App startet, verbindet mit 50 Hz und lädt die Kalibrierung von heute (gemacht von Manfred).
- **Bitte bei der Abnahme:** einmal kurz anstoßen. Es sollte „Kalibrierung: zu schwach – zügig ≥ 30 cm schieben“
  erscheinen, ohne „…“ vor „schieben“.

### Geänderte Dateien (Nachtrag 3)

- `sensor/CalibrationCalculator.kt`, `SensorViewModel.kt`, `CalibrationCalculatorTest.kt`
