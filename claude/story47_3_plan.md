# Story 47 – Abtastrate einstellbar – Plan (Antwort auf das Briefing)

Stand 21.11.2026. Grundlage: `claude/story47_2_briefing.md`, `claude/story47_1_auszug.md`, Code im Stand `v51`
(Commit `07483f7`). Nur gelesen, kein Code geändert, nichts am Gerät ausprobiert. Version dieser Story: **N = 52**.

---

## Kurzfassung

- **Ablauf beim Verbinden (V1):** Nach dem CCCD folgt ein neuer Zustand **CONFIGURING**:
  1. Rate schreiben, mit Unlock und Speichern nur, falls der Versuch es verlangt.
  2. Rate zurücklesen.
  3. Bandbreite zurücklesen.
  4. Dann erst „Verbunden“.

  Dabei läuft immer nur ein GATT-Vorgang auf einmal. Geschrieben wird mit Antwort. Jeder Schritt hat eine Frist von
  1 s, der ganze Schritt dauert also höchstens etwa 3 s. Ein Fehler endet mit Meldung, aber immer mit „Verbunden“
  (R5).
- **Ablauf als reine Funktion:** Die Abfolge steckt in einer reinen Kotlin-Klasse, so wie `ConnectRetry`. Sie ist
  damit ohne Gerät testbar. Der BLE-Client führt nur aus.
- **Änderung bei bestehender Verbindung (V2):** Dieselbe Abfolge ohne Bandbreite. Die Messwerte laufen weiter. Die
  Auswahl ist gesperrt, solange die Änderung läuft.
- **Bauteile (V3):**
  - enum `SampleRate`
  - `SensorCommand` mit Befehlsbytes und der Auswertung von `55 71`
  - `RateSetup` für die Abfolge
  - `RateStore`
  - `SampleStatistics` mit Laufwerten statt aller Abstände
  - Lückenregel „wie heute, aber mindestens 250 ms“
- **Auswahl (V4):** In Rohwerte rechts unter Verbinden/Trennen. Überschrift „Abtastrate“, darunter Umschalter
  „10 Hz · 20 Hz · 50 Hz“ und „100 Hz · 200 Hz“. Sie brauchen ≈ 197 von 328 dp.
- **Versuch (V5):** Jede Rate einzeln. Für 200 Hz zuerst `0B`. Zuerst ohne Unlock und ohne Speichern. Erfolgskriterien
  nach R2, dazu ein Maß für verlorene Pakete (A4).
- **Abweichungen D1–D3** und **offene Fragen F1–F3** stehen unten.

---

## V1 – Ablauf im BLE-Client

### Zustände

Bisher: `IDLE → SCANNING → CONNECTING → (RETRY_WAIT) → CONNECTED → DISCONNECTING`.

Neu: Zwischen CONNECTING und CONNECTED liegt **`CONFIGURING`**.

| Ereignis in CONFIGURING | Verhalten |
|---|---|
| CCCD bestätigt (Status 0) | wie heute `setupTimeout` entfernen, Priorität HIGH anfordern, dann `state = CONFIGURING` und erster Schritt |
| Schritt fertig oder Frist abgelaufen | nächster Schritt; nach dem letzten `state = CONNECTED`, `listener.onConnected(result)` |
| Verbindung weg (`STATE_DISCONNECTED`) | wie in CONNECTING: Setup gescheitert, `fail(...)` mit Status. Die Wiederholregel 133 (Story 48) gilt auch hier |
| „Trennen“ / App im Hintergrund | wie in CONNECTING: `closeNow`, ohne CCCD-Abschalten. Die Verbindung wird ohnehin geschlossen |
| Bluetooth aus | wie heute (`closeNow` aus dem ViewModel) |
| Notification `55 61` (Messdaten) | wie heute in CONNECTING: nur zählen (`notificationsBeforeSetupComplete`), nicht auswerten. Die Zählung steht nach dem Aufbau im Log |
| Notification mit `55 71` | wird vom Client auf die erwartete Antwort geprüft (siehe unten) |

### Schritte beim Verbinden

| # | Schritt | Bytes an FFE9 | Ende | Frist |
|---|---|---|---|---|
| 0 | (nur wenn `RATE_UNLOCK = true`) Unlock | `FF AA 69 88 B5` | `onCharacteristicWrite` | 1 s |
| 1 | Rate schreiben | `FF AA 03 <reg> 00` | `onCharacteristicWrite` | 1 s |
| 2 | (nur wenn `RATE_SAVE = true`) Speichern | `FF AA 00 00 00` | `onCharacteristicWrite` | 1 s |
| 3 | Rate zurücklesen | `FF AA 27 03 00` | `onCharacteristicWrite`, dann Antwort `55 71 03 00 …` über FFE4 | 1 s je Teil |
| 4 | Bandbreite zurücklesen (R4) | `FF AA 27 1F 00` | Antwort `55 71 1F 00 …` | 1 s je Teil |

- **FFE9 fehlt:** Das prüfe ich schon bei der Dienstsuche. Statt eines Abbruchs merkt sich der Client „nicht
  einstellbar“. Nach dem CCCD geht er dann gleich zu CONNECTED, mit Ergebnis „nicht übernommen – FFE9 fehlt“ (R5).
- **Write-Typ:** **mit Antwort** (`WRITE_TYPE_DEFAULT`). FFE9 bietet laut Log beide Typen an (`props=0x0c`).
  `onCharacteristicWrite` liefert je Befehl einen Status fürs Log, und das Warten darauf ist zugleich die
  Warteschlange (eine Operation zur Zeit).
- **API:**
  - Ab API 33: `gatt.writeCharacteristic(c, bytes, WRITE_TYPE_DEFAULT)` liefert einen Statuscode.
  - Darunter (Tab A, Android 11): der veraltete Weg mit `c.value`.
  - Das ist dasselbe Muster wie `writeCccd`.
- **Abstand zwischen Befehlen:** Kein fester Abstand. Der nächste Befehl geht erst nach `onCharacteristicWrite` bzw.
  nach der Antwort. Wenn der Versuch Probleme zeigt, kommt ein Abstand von 100 ms dazu, wie in den
  WitMotion-Beispielen (A5).
- **Fristen:**
  - je Schritt `CONFIG_STEP_TIMEOUT_MS = 1000`
  - Quellen: Die WitMotion-Beispiele warten 200 bzw. 500 ms auf eine Antwort.
  - Ohne Unlock und ohne Speichern sind es 3 Schritte, also höchstens ≈ 3–5 s. Typisch erwarte ich deutlich unter
    0,5 s (nicht gemessen).
- **Fehlerfälle** (R5): Jeder Fall erzeugt eine Logzeile `CONN n rate …` mit Grund. Das Ergebnis geht an das
  ViewModel.

  | Fall | Wie erkannt |
  |---|---|
  | FFE9 fehlt | Dienstsuche |
  | Schreiben nicht gestartet | `false` bzw. Code ≠ SUCCESS |
  | Schreiben abgelehnt | `onCharacteristicWrite` Status ≠ 0 |
  | keine Bestätigung | Frist abgelaufen |
  | keine Antwort auf das Zurücklesen | Frist abgelaufen |
  | Antwort mit falschem Register oder zu kurz | Auswertung von `55 71` |
  | zurückgelesener Wert ≠ geschriebener Wert | Vergleich |

  Ein fehlgeschlagener Schritt beendet nur die Rate-Abfolge. Die Bandbreite wird trotzdem gelesen, sie ist nur fürs
  Log. Danach kommt immer „Verbunden“.
- **Antworten `55 71`:**
  - Erwartet der Client gerade eine Antwort mit diesem Startregister, nimmt er sie, schreibt sie ins Log und gibt
    diese Notification **nicht** an den Parser.
  - Jede andere `55 71` geht wie heute an den Parser und wird `OTHER_FRAME` mit `REJECT`-Logzeile (R8, A3).
  - Eine Notification hat bei der Standard-MTU 20 Byte. Die Auswertung prüft trotzdem jeden 20-Byte-Block.

### Setup-Timeout (D1)

Heute endet `setupTimeout` (10 s) mit dem CCCD und bricht den Aufbau ab. R5 verbietet einen Abbruch wegen der Rate.
Deshalb bleibt der Setup-Timeout bis zum CCCD so, wie er ist. Die Rate-Abfolge hat **eigene Fristen** je Schritt und
endet damit spätestens nach ≈ 5 s, immer mit „Verbunden“. So hängt der neue Schritt nie fest. Ein Abbruch ist dort
nicht vorgesehen.

### Status während des Schritts

Neuer Statuseintrag #34 in `ConnectionStatus`: Art „unterwegs“, „Verbinde …“ / „stelle Abtastrate ein“. Der Test
wird ergänzt.

### Neue Listener-Aufrufe

- `onConnected(rate: RateResult)` statt `onConnected()`.
- `onRateChanged(result: RateResult)` für die Änderung bei bestehender Verbindung.

`RateResult`:
- `Confirmed(rate)`
- `NotConfirmed(requested, reason, sensorRegister: Int?)`, wobei `reason` einer dieser Fälle ist:
  - FFE9 fehlt
  - Schreiben abgelehnt
  - keine Antwort
  - anderer Wert

Die Bandbreite steht nur im Log: `CONN n bandwidth reg=0x1F value=0x0004`.

---

## V2 – Änderung bei bestehender Verbindung

- **Auslöser:** Tipp auf eine andere Rate in Rohwerte.
- **ViewModel:**
  1. `selectRate(rate)` speichert sofort im `RateStore`.
  2. Ist der Sensor getrennt, gilt die Rate erst beim nächsten Verbinden. Es gibt keine Meldung, nur eine Logzeile.
  3. Ist er verbunden, folgt `client.changeRate(rate)`.
- **Client:** Nur im Zustand CONNECTED und ohne laufende Änderung. Er führt die Schritte 0–3 aus, ohne Bandbreite.
  Der Zustand bleibt CONNECTED, ein Merker „Änderung läuft“ sperrt eine zweite Änderung. Die Messdaten laufen
  ununterbrochen weiter an das ViewModel.
- **Sperren** (Auswahl ausgegraut, Logzeile `RATE change ignored … reason=…`):
  - Messung läuft (R1).
  - Kalibrierung läuft.
  - Wartender Start.
  - Verbindungsaufbau (Phase CONNECTING inklusive CONFIGURING).
  - Änderung läuft.

  Praktisch kommen in Rohwerte nur die letzten beiden vor, weil man während Messung und Kalibrierung das Profil nicht
  wechseln kann. Die Regel gilt trotzdem.
- **Laufende Anzeige:**
  - Die Rohwerte zeigen den jeweils letzten Wert weiter.
  - In Rohwerte gibt es keine Messung (Start fehlt dort), also auch keine Kurve, die sich ändert.
- **Statistik:** Nach einem Wechsel mischen sich alte und neue Rate in „Rate gesamt“ und in der Lückenreferenz.
  - **Vorschlag (F1):** Nach einem **bestätigten** Wechsel die Statistik neu beginnen. Vorher kommt eine
    `STATS kind=summary … end=rate_change`-Logzeile.
  - Die Überschrift „Statistik seit dem Verbinden“ stimmt dann nicht mehr genau, ich würde sie trotzdem lassen.
  - „Verbindungsabbrüche“ zählt das ViewModel, die bleiben erhalten.
  - Alternative: Die Statistik nicht zurücksetzen. Dann nähert sich „Rate gesamt“ nur langsam der neuen Rate.

---

## V3 – Bauteile

| Bauteil | Datei | Inhalt | Test |
|---|---|---|---|
| **`SampleRate`** (enum) | `sensor/SampleRate.kt` | `key` ("10", "20", "50", "100", "200"), `hz`, `register` (06, 07, 08, 09, `REGISTER_200_HZ`), `fromKey`, `fromRegister`. `FIRST_START = HZ_10` | `SampleRateTest`: fromKey/fromRegister, unbekannt → null |
| **`SensorCommand`** (object) | `sensor/SensorCommand.kt` | `setRate(rate)`, `readRegister(reg)`, `UNLOCK`, `SAVE`; `parseRegisterReply(bytes, expectedReg)` → `Value(reg, words)` / `WrongRegister(reg)` / `TooShort` / `NoReply` (kein `55 71`-Block) | `SensorCommandTest`: Bytes je Rate; Antwort gültig, falsches Register, zu kurz, gemischt mit `55 61` |
| **`RateSetup`** (Abfolge) | `sensor/RateSetup.kt` | Rein in Kotlin, Muster `ConnectRetry`: liefert den nächsten Befehl, nimmt Bestätigung, Antwort oder Fristablauf an und gibt am Ende ein `RateResult` | `RateSetupTest`: Erfolg; Schreiben abgelehnt; keine Antwort; falscher Wert; mit/ohne Unlock/Speichern; Bandbreite nach Fehler trotzdem gelesen |
| **`RateStore`** | `RateStore.kt` | Muster `ViewStore`: Prefs `"sensor"`, Schlüssel `"rate"`, `loadKey()` (null = Erststart, `WRONG_TYPE`), `save(rate)` | Laden als reine Funktion wie `DisplayStore.resolve`: unbekannter Schlüssel → Erststart + Logzeile (`RATE load unknown value=…`), wie bei `View` |
| **Statistik** | `sensor/SampleStatistics.kt` | siehe unten | `SampleStatisticsTest` erweitern |
| **Lückenregel** | ebenda | siehe unten | ebenda |

**Konstanten für den Versuch** (in `SampleRate` bzw. `RateSetup`, als `const val`, kein Schalter, CLAUDE.md):
- `RATE_UNLOCK = false`
- `RATE_SAVE = false`
- `REGISTER_200_HZ = 0x0B`

Der Versuch stellt sie fest. Zwischen den Versuchsläufen werden sie im Code geändert und neu gebaut. Der Endstand
steht im Bericht.

### Statistik (R7)

Heute: `intervals` (alle Abstände), bei jedem `snapshot` durchlaufen.

Neu:
- **Laufwerte** über die ganze Verbindung, O(1):
  - Anzahl, erste und letzte Zeit (daraus wie heute `rateAverage` und Mittelwert = Dauer / (n − 1))
  - Minimum, Maximum
  - Lückenzähler

  Damit bleiben die Anzeige („Abstand min / Mittel / max“, „Lücken“) und die `STATS`-Zeile inhaltlich gleich, über
  die ganze Verbindung.
- **Gleitendes Fenster** nur für die Lückenreferenz: Zeitstempel der letzten `GAP_WINDOW_S = 10 s` (bei 200 Hz
  ≤ 2000 Einträge).
- `lastSecond` bleibt wie heute.
- Speicher und Aufwand wachsen damit nicht mehr mit der Verbindungsdauer.

### Lückenregel (R7)

Eine Lücke ist ein Abstand größer als **max(`GAP_FACTOR` × mittlerer Abstand im Fenster, `GAP_MIN_MS`)**, mit
`GAP_FACTOR` = 3 wie heute und **`GAP_MIN_MS` = 250**.

- Gezählt wird beim Eintreffen des Werts, nicht wie heute rückwirkend beim `snapshot`.
- Der mittlere Abstand im Fenster wird aus Anzahl und Dauer gerechnet. Er ist deshalb unempfindlich gegen Bündelung.
- **10 Hz:** 3 × 100,7 ms ≈ 302 ms > 250 ms. Die Regel ist dieselbe wie heute. Einziger Unterschied: Bezug sind die
  letzten 10 s statt der ganzen Verbindung, also gleiches Ergebnis bei gleichmäßiger Rate.
- **200 Hz:** Die Schwelle ist 250 ms statt 15 ms. Gebündelte Werte (Pausen bis zu einem Verbindungsintervall, bisher
  ≤ 154 ms beobachtet) zählen nicht mehr als Lücke.
- **Grenze:** Verluste unter 250 ms Dauer erkennt diese Regel nicht. Dafür gibt es im Versuch ein zweites Maß (A4).
- Erst ab 2 Werten im Fenster wird gezählt. Davor gibt es keine Referenz. Ein Abstand am Anfang wird dann gegen
  `GAP_MIN_MS` geprüft (A6).

---

## V4 – Auswahl in Rohwerte

**Platz** (S20 quer, innen ≈ 328 dp):

| Element | dp |
|---|---|
| Statusblock | 37 |
| Verbinden/Trennen | 40 |
| Überschrift „Abtastrate“ (15 sp, halbfett, Anthrazit, wie „Beschleunigung“) | 20 |
| Reihe 1: 10 Hz · 20 Hz · 50 Hz | 44 |
| Reihe 2: 100 Hz · 200 Hz | 44 |
| Abstände 5 × 3 dp (+ 8 dp Luft vor der Überschrift) | 23 |
| **Summe** | **≈ 208 von 328** |

**Darstellung** (Vorschlag): Umschalter-Reihe im Stil der Kurven-Umschalter (`CurveToggle`), aber als
**Einzelauswahl** und ohne Farbpunkt:
- Gewählt: Anthrazit gefüllt, weiße Schrift.
- Nicht gewählt: weiß mit Rand `#DDD0C7`, graue Schrift.
- Gesperrt: Hintergrund `#F5EFEB`, Schrift `#A39185`.
- Höhe 44 dp, Breite 3 je Reihe ≈ 59 dp, „200 Hz“ bei 13 sp passt.

Warum Umschalter und nicht das Profil-Dropdown:
- Alle Raten sind auf einen Blick sichtbar.
- Ein Tipp genügt.
- Das passt zum bestehenden Umschalter-Baustein.
- Der Platz ist da.

Die Umschalter stehen **direkt unter** Verbinden/Trennen (R1), nicht am unteren Rand wie die Kurven.

**Nur bestätigte Raten** (R2): Fehlt z. B. 20 Hz, rückt der Rest auf. Die Reihen verteilen sich zu je höchstens 3.

**Anzeige** (R6), Rohwerte, Spalte Statistik, neue Zeile **über** „Rate letzte Sekunde“:

| Zustand | Anzeige „Rate gewählt“ |
|---|---|
| getrennt | „50 Hz“ |
| Verbindungsaufbau / Änderung läuft | „50 Hz …“ |
| bestätigt | „50 Hz“ |
| nicht übernommen, Sensor liefert anderen Registerwert | „50 Hz – Sensor 10 Hz“ (bzw. „Sensor Reg. 0x0C“, wenn der Wert keiner Rate entspricht) |
| nicht bestätigt (keine Antwort, FFE9 fehlt, abgelehnt) | „50 Hz – nicht bestätigt“ |

Die Zeile steht auch ohne Verbindung da, weil die gewählte Rate immer bekannt ist.

**Meldungen** (R5, Art Fehler, Texte im Code wie alle Logik-Texte bis Story 60):
- „Rate 100 Hz nicht übernommen – Sensor liefert 10 Hz“
- „Rate 100 Hz nicht bestätigt – keine Antwort vom Sensor“
- „Rate 100 Hz nicht bestätigt – Schreiben abgelehnt (Status n)“
- „Rate nicht einstellbar – Sensor ohne Schreibzugang (FFE9)“

Bei Erfolg gibt es keine Meldung, nur Logzeilen (A2).

**Neue Oberflächentexte in `strings.xml`:**
- „Abtastrate“
- „Rate gewählt“
- Format „%1$d Hz“
- „nicht bestätigt“
- Format „Sensor %1$d Hz“

---

## V5 – Versuchsplan (nach der Freigabe am S20 mit Sensor)

Voraussetzung: Der Sensor ist eingeschaltet. Ist er nicht erreichbar, halte ich an und melde mich.

Bedienung über adb-Eingaben nur in der App, Auswertung über logcat. Screenshots nur zur Kontrolle, nicht ins Repo.

**Reihenfolge**

1. **Build A** (`RATE_UNLOCK = false`, `RATE_SAVE = false`, `REGISTER_200_HZ = 0x0B`).
2. Je Rate in dieser Reihenfolge: **10 → 20 → 50 → 100 → 200 → 10 Hz**.
   1. In Rohwerte wählen. Log: Write-Status, zurückgelesener Wert.
   2. 2 s warten.
   3. In Hanteltraining **20 s messen** (Start/Stopp). Logzeile `MEAS stop … rate_hz … max_index_vs_arrival_ms`.
   4. STATS-Zeilen: `gaps`, `rejected`, `rate_1s_hz`.
   5. Zurück nach Rohwerte.
3. **Unlock:** Stimmt der zurückgelesene Wert bei einer Rate nicht, kommt **Build B** mit `RATE_UNLOCK = true` und
   nur diese Rate(n) wiederholen.
4. **200 Hz:** Klappt `0B` nicht (Rückgabe ≠ `0B` oder Rate ≠ 200 ± 5 %), kommt Build mit `REGISTER_200_HZ = 0x0A`
   und 200 Hz wiederholen.
5. **Speichern:** Stimmt der zurückgelesene Wert, die gemessene Rate aber nicht (die Rate wirkt ohne Speichern
   nicht), kommt Build mit `RATE_SAVE = true` und alle Raten wiederholen.
6. **Neu verbinden:** Trennen und wieder verbinden mit 50 Hz gewählt. Das Log zeigt, dass beim Verbinden geschrieben
   und bestätigt wird.
7. **Nach dem Versuch:** Den Sensor auf 10 Hz zurückstellen. Hat ein Build gespeichert, zusätzlich mit Speichern auf
   10 Hz, damit der Werkszustand für andere Programme bleibt (A7).

**Erfolgskriterien je Rate (R2)**

| Kriterium | Grenze |
|---|---|
| zurückgelesener Registerwert | = geschriebener |
| gemessene Rate (`MEAS stop rate_hz`) über ≥ 20 s | gewählte ± 5 % |
| Lücken (`gaps`, neue Regel) | 0 |
| verworfene Blöcke (`rejected`) | 0 |
| verlorene Pakete (A4) | `max_index_vs_arrival_ms` < 100 ms |

**Geloggt wird:**
- `CONN n rate write bytes=… status=…`
- `CONN n rate readback reg=0x03 value=0x0008 (50 Hz) ok|mismatch`
- `CONN n bandwidth reg=0x1F value=…`
- Fehlerzeilen
- `RATE select …`
- `MEAS stop …`
- `STATS …`

**Ergebnistabelle im Bericht:** Rate | Register | Unlock | Speichern | zurückgelesen | gemessen | Abweichung % |
Lücken | verworfen | max_index_vs_arrival | bestätigt ja/nein.

Danach lege ich die Liste nach R2 fest. Nicht bestätigte Raten entfernt der Code aus dem enum, mit Begründung im
Bericht.

**Live-Kurve (R7):** Bei der höchsten bestätigten Rate in Hanteltraining 5 min messen. Gemessen wird die
**Zeichendauer**: Das Zeichnen im `AccelChart` wird mit `System.nanoTime()` gemessen und in einem kleinen Zähler
gesammelt (Anzahl, Mittel, Maximum). Beim Stopp kommt eine Logzeile `DRAW frames=… mean_ms=… max_ms=…`.
- Mittel < 8 ms gilt als flüssig.
- Ruckelt es (Mittel > 16 ms oder sichtbar), kommt ein Vorschlag im Bericht. Ich optimiere nicht vorab.

---

## Abweichungen (D…)

- **D1 Setup-Timeout:** Er bleibt bis zum CCCD wie heute. Die Rate-Schritte haben eigene Fristen von je 1 s und
  enden immer mit „Verbunden“. Grund: R5 verbietet einen Abbruch, der 10-s-Timeout würde abbrechen.
- **D2 Neuer Status #34** „Verbinde …“ / „stelle Abtastrate ein“ in der Statustabelle von Story 58.
- **D3 Zeichendauer-Logzeile** `DRAW …` beim Stopp. Sie ist neu und bleibt dauerhaft im Code als Diagnose, wie die
  STATS-Zeilen. Sie wird nicht nur für den Versuch eingebaut.

## Annahmen (A…)

- **A1** Write mit Antwort (`WRITE_TYPE_DEFAULT`). Ein Wechsel auf „ohne Antwort“ kommt nur, wenn der Versuch
  Probleme zeigt.
- **A2** Bei Erfolg (Rate bestätigt) gibt es keine Meldung, nur das Log und die Anzeige „Rate gewählt“.
- **A3** `55 71`-Antworten, die der Client gerade erwartet, verbraucht er selbst mit eigener Logzeile, statt sie als
  `OTHER_FRAME` zu zählen. Unerwartete gehen wie heute an den Parser (R8).
- **A4** „Ohne verlorene Pakete“ prüfe ich über `gaps` = 0 (Lücken ≥ 250 ms) **und** `max_index_vs_arrival_ms`
  < 100 ms. Ein Verlust von k Werten verschiebt alle späteren Empfangszeiten um k / f gegen die Index-Zeit. Bei
  200 Hz zeigen sich so Verluste ab etwa 20 Werten. Einzelne verlorene Werte sind ohne Sensorzeit nicht sicher
  nachweisbar.
- **A5** Zwischen den Befehlen gibt es keine feste Pause, nur das Warten auf die Bestätigung bzw. Antwort. Eine
  Pause von 100 ms kommt nur, wenn der Versuch sie braucht.
- **A6** Die Lückenregel zählt erst ab 2 Werten im Fenster. Davor gilt nur `GAP_MIN_MS`.
- **A7** Nach dem Versuch stelle ich den Sensor wieder auf 10 Hz. Falls gespeichert wurde, auch gespeichert.
- **A8** Kalibrierung und Rohwerte bleiben bei jeder Rate wie sie sind (Kalibrier-Schwellen sind Story 59).

## Offene Fragen (F…)

- **F1** Statistik nach einem bestätigten Ratenwechsel neu beginnen (meine Empfehlung), oder durchlaufen lassen?
- **F2** Beim Verbinden **vor** dem Schreiben die aktuelle Rate einmal lesen und ins Log schreiben
  (`rate before write …`)? Das kostet etwa 0,2 s. Es zeigt, ob eine ungespeicherte Rate ein Trennen bzw. Ausschalten
  übersteht. Damit beantwortet es die Frage „bis wann wirkt sie“ aus dem Auszug, und bei Fremdprogrammen weiß man,
  womit der Sensor ankommt. Empfehlung: ja, nur Log.
- **F3** Darstellung der Auswahl: Umschalter in zwei Reihen (meine Empfehlung), oder ein Dropdown im Stil des
  Profil-Knopfs (spart ≈ 50 dp, braucht zwei Tipps)?

---

## Umsetzungsplan

1. `SampleRate`, `SensorCommand`, `RateSetup`, `RateStore` plus Tests (`SampleRateTest`, `SensorCommandTest`,
   `RateSetupTest`, Laden des Stores).
2. **BLE-Client** (`sensor/Wt901BleClient.kt`):
   - FFE9 bei der Dienstsuche merken.
   - Zustand CONFIGURING.
   - `onCharacteristicWrite` im Callback (auf den Main-Thread gepostet wie die anderen).
   - Schreiben für API 33+ und darunter.
   - Fristen, Auswertung von `55 71` in `onNotificationOnMain`.
   - `changeRate(rate)`, neue Listener-Aufrufe.
   - Disconnect und Verbindungsverlust in CONFIGURING wie in CONNECTING.
   - Status #34 in `ConnectionStatus` und `ConnectionStatusTest`.
3. **ViewModel** (`SensorViewModel.kt`):
   - Rate aus `RateStore` laden (Logzeile `RATE load …`).
   - `UiState.rate` und `UiState.rateState`.
   - `selectRate` mit Sperren und Logzeilen.
   - Ergebnisse von `onConnected(rate)` und `onRateChanged`.
   - Meldungen (R5).
   - Statistik-Neubeginn nach F1.
4. **Oberfläche** (`SensorScreen.kt`, `ui/Components.kt`):
   - Überschrift und Umschalter in Rohwerte, eventuell als Variante von `CurveToggle`.
   - Zeile „Rate gewählt“.
   - `strings.xml`.
5. **Statistik** (`sensor/SampleStatistics.kt`): Laufwerte, Fenster, Lückenregel. `SampleStatisticsTest` erweitern:
   - Raten bei 10/50/200 Hz
   - gebündelte Ankunft ohne Fehl-Lücken
   - echte Lücke wird erkannt
   - 10 Hz wie bisher
6. **Zeichendauer** in `chart/AccelChart.kt`, Logzeile beim Stopp (D3).
7. **Tests** `RecordingTest` und `CalibrationCalculatorTest` zusätzlich mit 50 und 200 Hz, wo das mit
   `CalibrationTestData.run(rate)` einfach geht. Alle 126 bestehenden Tests bleiben grün. Angepasst werden nur
   `SampleStatisticsTest` (falls sich interne Werte ändern) und `ConnectionStatusTest` (#34).
8. **Versuch am S20** (V5), Liste nach R2 festlegen, Konstanten setzen.
9. **Live-Kurve** 5 min bei höchster Rate (R7).
10. **Abschluss:** Version 52, `gradlew test`, Build, Installation, Selbstprüfung (Abnahmetests 1–6, 7 mit
    Kalibrierung bei 50 Hz), Bericht `claude/story47_4_bericht.md` mit Versuchstabelle.

**Geänderte Dateien (Hauptteil):** `sensor/Wt901BleClient.kt`, `SensorViewModel.kt`, `SensorScreen.kt`,
`ui/Components.kt`, `sensor/SampleStatistics.kt`, `chart/AccelChart.kt`, `ConnectionStatus.kt`,
`res/values/strings.xml`, `app/build.gradle.kts`.

**Neu:** `sensor/SampleRate.kt`, `sensor/SensorCommand.kt`, `sensor/RateSetup.kt`, `RateStore.kt`, dazu Tests.
