# Story 47 – Abtastrate einstellbar – Stand-Auszug

Stand 21.11.2026, App-Version 51 (Commit `07483f7`, Tag `v51`). Nur gelesen, kein Code geändert, nichts am Gerät
ausprobiert. Punkt 7 (Desktop-App) entfällt auf Wunsch.

Kurzfassung:
- **Befehl für die Rate:** `FF AA 03 <RATE> 00` an FFE9. 10 Hz = `06` (Werkszustand), 20 = `07`, 50 = `08`,
  100 = `09`. **Bei 200 Hz widersprechen sich die Quellen:** `0A` laut Protokollseite, `0B` laut WitMotion-SDK.
- **Unlock und Speichern:** Die Quellen widersprechen sich auch hier. Ob die Rate ohne Speichern sofort wirkt und wie
  lange, steht **nirgends**. Das muss ein Versuch am Gerät klären.
- **Bandbreite:** Register `0x1F`. Die Werte je Index sind in den Quellen unterschiedlich. Eine Zuordnung
  „Bandbreite passt zu Rate“ gibt WitMotion **nicht** an.
- **Schreiben an den Sensor:** Die App schreibt heute nichts an den Sensor (nur den CCCD). Laut Log bietet FFE9
  „Schreiben mit und ohne Antwort“ an (props `0x0c`).
- **Datenfluss:** Nichts im Code hängt fest an 10 Hz. Alle Grenzen sind in Sekunden oder g angegeben.
  - Bei hohen Raten wachsen drei Dinge mit: der Rechenaufwand beim Zeichnen (die Live-Ansicht zeigt immer die ganze
    Messung), die Statistik (sie speichert alle Abstände der Verbindung) und der Speicher.
  - Die Lückenerkennung der Statistik kann bei gebündelt ankommenden Werten falsch anschlagen.
- **Kalibrierung:** Die Zeiten sind von der Rate unabhängig, das ist mit 10 und 100 Hz getestet.
  - Bei mehr Werten steigt aber die Wahrscheinlichkeit, dass das Rauschen die Schwelle 0,1 g überschreitet.
    Betroffen sind die Prüfung „still“ (Maximum über alle Werte) und der Bewegungsbeginn (ein einzelner Wert
    genügt).
  - Wie stark das ist, hängt von der Bandbreite ab und ist ungetestet.

---

## 1. WitMotion-Protokoll

### Quellen
- [Q1] BLE-5.0-Protokoll:
  https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/bluetooth-5.0-communication-protocol
- [Q2] Allgemeines Wit-Protokoll (seriell):
  https://wit-motion.gitbook.io/witmotion-sdk/wit-standard-protocol/wit-standard-communication-protocol
- [Q3] Beispiel-App-Code auf der Doku-Seite:
  https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/sdk/mobile-app-data-analysisa-and-command-sending
- [Q4] Offizielles Android-SDK für BWT901BLE5.0, `DeviceModel.java`:
  https://raw.githubusercontent.com/WITMOTION/WitBluetooth_BWT901BLE5_0/main/Android_Java/wit-example-ble5/WitSDK/src/main/java/com/wit/witsdk/Device/DeviceModel.java
- Ein Handbuch zum WT9011DCL bzw. WT901BLECL habe ich auf den WitMotion-Seiten nicht gefunden. Die Produktseiten
  (AliExpress) habe ich nicht geöffnet.

Die Seiten hat ein Hilfsagent für mich gelesen und Zitate mit Fundstelle geliefert. Die Kernaussagen stehen unten
mit Quelle. Wo die Quellen sich widersprechen, ist das vermerkt.

### Rate (Register 0x03 „RRATE“)

| Rate | [Q1] Protokollseite | [Q3]/[Q4] SDK |
|---|---|---|
| 0,1 Hz | `01` | – |
| 0,2 Hz | – | `01` ([Q3]) |
| 0,5 Hz | `02` | `02` ([Q3]) |
| 1 Hz | `03` | `03` |
| 2 Hz | `04` | – |
| 5 Hz | `05` | `05` |
| **10 Hz (Werkszustand)** | `06` | `06` |
| 20 Hz | `07` | – ([Q4] kennt 20 Hz nicht) |
| 50 Hz | `08` | `08` |
| 100 Hz | `09` | `09` |
| 125 Hz | – | `0A` ([Q3]) |
| **200 Hz** | **`0A`** | **`0B`** ([Q3] Kommentar `11:"200Hz"`, [Q4] `case 200: value = 11;`) |

- Befehl: `FF AA 03 <RATE> 00` ([Q1] „set return rate“, [Q4] `0xff, 0xaa, 0x03, value, 0`).
- **Offen:** 200 Hz als `0A` oder `0B`. Für 10, 50 und 100 Hz stimmen alle Quellen überein. 20 Hz steht nur in
  [Q1].
- **Vorschlag zur Klärung:** Am Gerät schreiben und dann zurücklesen bzw. die gemessene Rate prüfen. Bisher nicht
  gemacht.

### Bandbreite / Filter (Register 0x1F)
- [Q1] erwähnt die Bandbreite nicht.
- [Q2]: Register `0x1F` „BANDWIDTH“, R/W, ohne Wertetabelle im wörtlichen Text.
- Die Werte je Index weichen voneinander ab:
  - [Q3] (Kommentar): 0 = 256 Hz, 1 = 184, 2 = 94, 3 = 42, 4 = 21, 5 = 10, 6 = 5 Hz.
  - [Q4] (`SetBandwidth`): 188 Hz → `2`, 98 → `3`, 42 → `4`, 20 → `5`, 10 → `6`, 5 → `7`. Befehl
    `FF AA 1F <wert> 00`.
- **Nicht belegt:** welche Bandbreite zu welcher Rate passt. Faustregel aus der Signaltheorie, keine WitMotion-Angabe:
  Die Bandbreite sollte unter der halben Rate liegen (Nyquist), z. B. 10 Hz Rate → ≤ 5 Hz, 50 Hz → ≤ 20 Hz.
  Welche Bandbreite der Sensor heute eingestellt hat, ist unbekannt (nie gelesen).

### Unlock
- [Q2]: „Enter the unlock command (0XFF 0XAA 0X69 0X88 0XB5)“, dann den Befehl, dann Speichern. Nach 10 s ohne
  Befehl sperrt sich der Sensor wieder.
- [Q1]: Unlock wird nicht erwähnt.
- [Q3] (`writeAndSaveReg`): Unlock vor jedem Schreiben.
- [Q4]: **kein** Unlock vor dem Schreiben der Rate.
- **Offen:** ob der BLE-Sensor den Unlock braucht. Unschädlich wäre, ihn immer zu senden.

### Speichern und Wirkung
- [Q1]: `FF AA 00 SAVE 00` mit SAVE 0 = aktuelle Einstellung speichern, 1 = Werkseinstellung wiederherstellen und
  speichern.
- [Q4] sendet nach der Rate 100 ms später `FF AA 00 00 00` (Speichern). Für den Reset sendet es `FF AA 00 01 00`.
- **Nicht belegt:**
  - ob die Rate ohne Speichern sofort wirkt,
  - ob sie ohne Speichern bis zum Trennen oder bis zum Ausschalten gilt,
  - ob sie mit Speichern ein Aus- und Einschalten übersteht.

  Alle Beispiele speichern immer. Das muss ein Versuch am Gerät klären.
- Folge für die Story: Wird **gespeichert**, behält der Sensor die Rate auch für andere Programme. Wird **nicht
  gespeichert**, muss die App sie bei jedem Verbinden neu schreiben. Das sieht der Briefing-Entwurf ohnehin vor.

### Lesen und Antwort
- Lesebefehl: `FF AA 27 <reg> 00` ([Q1]).
- Antwort laut [Q1]: ein 20-Byte-Paket `55 71`, dann Startregister (2 Byte), dann 8 Register zu je 2 Byte,
  „low byte first“. Beispiel aus [Q1]: `55 71 3A 00 68 01 69 00 …`.
- Rate zurücklesen (abgeleitet, kein Beispiel in den Quellen): `FF AA 27 03 00` → Antwort `55 71 03 00 <RRATE lo>
  <RRATE hi> …`. Das enthält die Register 0x03 bis 0x0A.
- Bandbreite zurücklesen analog mit `FF AA 27 1F 00`.
- [Q4] erkennt Antworten an `55 71`. [Q3] wertet dagegen `0x5F` aus, so wie [Q2] (serielles Protokoll). Für den
  BLE-Sensor sprechen [Q1] und [Q4] für `55 71`.
- Auf einen **Schreib**befehl antwortet der Sensor laut den Quellen **nicht**. Eine Bestätigung bekommt man nur durch
  Zurücklesen.
- Heute verwirft der Parser `55 71`-Pakete als `OTHER_FRAME`, zählt sie und schreibt die ersten 20 als `REJECT` ins
  Log (`Wt901Parser`, Test `registerReplyIsOtherFrame`).

### Weitere Angaben
- [Q1]: höchstens 20 Byte je Übertragung. Ein Datenpaket `55 61` ist genau 20 Byte lang.
- Mehrere Pakete je Notification: nicht belegt. Die App fordert keine größere MTU an. Bei der Standard-MTU passen
  ohnehin nur 20 Byte in eine Notification. Bisher kamen nur Notifications mit 20 Byte (`notif_len=20:…` in den
  STATS-Zeilen).
- Höchste zuverlässige Rate über BLE: nicht belegt. [Q2] nennt 500/1000 Hz nur für andere Sensoren (HWT906, WT931).
- [Q3] schickt Befehle im Abstand von 100 ms. [Q4] speichert 100 ms nach dem Schreiben und wartet 500 ms zwischen
  Lesebefehlen.

---

## 2. Schreiben über GATT (nur beschrieben)

Heute ist der einzige Schreibvorgang der CCCD (`writeCccd`, `01 00` beim Verbinden, `00 00` beim Trennen).
`Wt901BleClient` sagt im Klassenkommentar: „no commands are written to the sensor“.

- **Characteristic:** FFE9 im Dienst FFE5. Belegt durch [Q4] (`WRITE_UUID = "0000ffe9-…"`) und durch das Log der App
  (`ffe9 props=0xc` = WRITE_NO_RESPONSE | WRITE).
- **Reihenfolge:**
  1. Nach `onDescriptorWrite` des CCCD mit Status 0 wird nicht gleich `onConnected` gemeldet. Erst kommt ein
     Zwischenschritt „Rate einstellen“.
  2. Optional Unlock `FF AA 69 88 B5`.
  3. Rate `FF AA 03 <RATE> 00`.
  4. Optional Bandbreite `FF AA 1F <wert> 00`.
  5. Optional Speichern `FF AA 00 00 00`.
  6. Optional Zurücklesen `FF AA 27 03 00` und auf die `55 71`-Antwort warten.
  7. Dann `state = CONNECTED` und `onConnected`.
- **Nur eine GATT-Operation gleichzeitig.** Android erlaubt keine zweite, solange die vorige läuft, dann kommt
  `ERROR_GATT_WRITE_REQUEST_BUSY` bzw. `false`. Die Schritte brauchen deshalb eine kleine Warteschlange.
- **Write-Typ:**
  - Mit Antwort (`WRITE_TYPE_DEFAULT`): `onCharacteristicWrite` meldet je Befehl Erfolg oder Status. Das passt zur
    Regel „keine stillen Wege“, weil jeder Schritt einen Status fürs Log liefert.
  - Ohne Antwort: schneller, aber nur der lokale Versand ist bestätigt.
  - [Q4] setzt keinen Typ (also Standard = mit Antwort) und wartet trotzdem nicht auf `onCharacteristicWrite`.
  - Die Bestätigung durch den GATT-Layer heißt nur „angekommen“. Ob der Sensor den Wert übernommen hat, zeigt erst
    das Zurücklesen oder die gemessene Rate.
- **API:**
  - Ab API 33: `gatt.writeCharacteristic(c, bytes, writeType)` gibt einen Statuscode zurück.
  - Darunter: das veraltete `c.value = …; c.writeType = …; gatt.writeCharacteristic(c)`. Das ist dasselbe Muster wie
    heute bei `writeCccd`.
- **Abstand:** Die Quellen arbeiten mit 100 ms zwischen Befehlen. Ob er bei Warten auf `onCharacteristicWrite` nötig
  ist, ist nicht belegt.
- **Fehlerfälle** (je mit Log und Status):
  - FFE9 fehlt (wie heute FFE4 → eigener Status)
  - `writeCharacteristic` nicht gestartet (false oder Code ≠ SUCCESS)
  - `onCharacteristicWrite` mit Status ≠ 0
  - keine Antwort auf das Zurücklesen innerhalb einer Frist
  - zurückgelesener Wert ≠ geschriebener Wert
  - Verbindungsabbruch mitten im Schreiben

  Zu entscheiden ist, ob ein solcher Fehler den Verbindungsaufbau scheitern lässt oder die App mit Meldung und der
  tatsächlichen Rate weitermacht. Der Setup-Timeout (`SETUP_TIMEOUT_MS` = 10 s) läuft heute bis zum CCCD und müsste
  den Zwischenschritt mit abdecken.
- **Antwort `55 71`:**
  - Sie kommt über FFE4, also über denselben Weg wie die Messdaten.
  - Während des Zwischenschritts zählt `onNotificationOnMain` heute nur `notificationsBeforeSetupComplete` (state
    CONNECTING). Ein Zurücklesen bräuchte dort eine Auswertung.
  - Im Betrieb landet `55 71` im Parser als `OTHER_FRAME`.
- **Datenpakete während des Umschaltens:** Nach dem CCCD laufen schon Daten mit der alten Rate. Sie werden heute als
  „before setup complete“ gezählt und nicht ausgewertet. Das bleibt so, solange der Zwischenschritt im Zustand
  CONNECTING liegt.

---

## 3. Höhere Raten im Datenfluss

| Stelle | Heute | Bei 50–200 Hz |
|---|---|---|
| **Empfang** (`Wt901BleClient`) | Jede Notification wird mit Empfangszeit auf den Main-Thread gepostet | Bis zu 200 Posts/s, unkritisch. Bei Standard-MTU eine Notification je Paket |
| **Parser** | Zerlegt in 20-Byte-Blöcke; mehrere Blöcke in einer Notification teilen den Zeitstempel (Test `twoBlocksInOneNotificationShareTimestamp`) | Unverändert brauchbar. Antworten `55 71` = `OTHER_FRAME` |
| **Zeitstempel** | Empfangszeit des Handys, keine Sensorzeit. Schwankt um ±50 ms, kommt teils gebündelt | Bei 200 Hz (5 ms Abstand) sind die Schwankungen größer als der Abstand. Einzelne Zeitstempel taugen nicht mehr als Zeitachse |
| **Recording** | Index-Zeit t = i / f, f aus (n−1) / (letzte − erste Empfangszeit) | Gleicht Bündelung aus, das passt weiter. **Verlorene Werte** stauchen die Zeitachse unbemerkt; das Risiko steigt mit der Rate. `maxIndexVsArrivalMs` im Log zeigt es nur indirekt |
| **Speicher Recording** | je Wert 8 Byte × Kurven + 8 Byte Zeit: Default 40 B, Hanteltraining 24 B; Arrays verdoppeln sich ab 1024 | 200 Hz Default: 10 min = 120 000 Werte ≈ 4,8 MB; 1 h = 720 000 Werte ≈ 29 MB, Kapazität 1 048 576 ≈ 42 MB, beim Vergrößern kurz ≈ 63 MB. Heap-Grenze am S20 nicht gemessen (üblich 256 MB ohne `largeHeap`) |
| **SampleStatistics** | Speichert **alle** Abstände der Verbindung (`LongArray`) und durchläuft sie bei jedem `snapshot`, also alle 100 ms | 200 Hz, 1 h Verbindung: 720 000 Abstände ≈ 6–8 MB, ≈ 7 Mio. Durchläufe je Sekunde. Wächst mit der Verbindungsdauer, nicht mit der Messung |
| **Lücken** | Lücke = Abstand > 3 × Mittel (`GAP_FACTOR`) | Bei gebündelt ankommenden Werten (Abstände ≈ 0 und dann ≈ Verbindungsintervall) liegt das Mittel bei 5 ms. Jede Bündelpause > 15 ms zählt als Lücke, also **Fehlalarme** wahrscheinlich |
| **„Rate letzte Sekunde“** | Zählt die Werte mit Zeitstempel in der letzten Sekunde | Rate-unabhängig richtig, schwankt bei Bündelung um einige Werte |
| **Decimator / Diagramm** | Mehr Werte als Pixelspalten → je Spalte Min und Max | Darstellung bleibt richtig. Aber die Live-Ansicht zeigt **immer 0 … Ende der Messung** (`TimeViewport.live`), so dass jedes Neuzeichnen (alle 100 ms) über alle Werte der Messung läuft: 200 Hz, 10 min, 4 Kurven ≈ 480 000 Werte je Bild. Bei langen Messungen kann das ruckeln (nicht gemessen) |
| **y-Achse** | Min/Max laufend in `Recording` | O(1), unkritisch |
| **UI-Takt** | `DISPLAY_INTERVAL_MS` = 100 ms: Rohwerte, Statistik und Live-Kurve 10-mal je Sekunde | Unabhängig von der Rate. Die Rohwerte zeigen den letzten Wert, Zwischenwerte sind nicht zu sehen (gewollt) |
| **Log** | `STATS` alle 10 s, erste 20 `REJECT` | Unabhängig von der Rate |
| **Kleinster Zoom** | `MIN_VIEW_SPAN_S` = 0,2 s (bei 10 Hz 2 Werte) | Bei 200 Hz 40 Werte, gut |

**Was hängt fest an 10 Hz?** Keine Konstante im Code (Suche über alle `const val`). Alle Zeiten sind in s oder ms
angegeben:
- Kalibrierung: `PREPARE_S`, `STILL_DURATION_S`, `STILL_MIN_DATA_S` = 1,5 s, `ACCEL_WINDOW_S` = 0,3 s,
  `MOVEMENT_TIMEOUT_S`
- Ansicht: `MIN_VIEW_SPAN_S`, `LIVE_MIN_END_S`

Nur zwei Annahmen hängen indirekt an der Rate:
- Der Kommentar „Story 40: no losses“ in `Recording`, also die Index-Zeit ohne Lückenbehandlung. Bisher nur bei
  10 Hz belegt.
- `Recording.INITIAL_CAPACITY` = 1024 (bei 10 Hz ≈ 100 s, bei 200 Hz ≈ 5 s bis zum ersten Vergrößern). Das ist
  nur Leistung, keine Logik.

Die Messmeldung „… Hz“ und die Rohwerte-Statistik zeigen die gemessene Rate schon heute. Die Messmeldung hat
eine Nachkommastelle („9,9 Hz“).

---

## 4. Kalibrierung bei 50, 100, 200 Hz

- Alle Zeiten sind in Sekunden angegeben, die einzige Mindestzahl ist `MIN_SAMPLES` = 2. Das steht auch so im
  Klassenkommentar von `CalibrationCalculator`.
- Test `sameResultAt10HzAnd100Hz`: gleiche Achsen und gleiche Ablehnung bei 10 und 100 Hz. Für 50 und 200 Hz gibt
  es keinen Test. Die Testdaten (`CalibrationTestData.run`) können jede Rate.
- Anzahl Werte je Phase:

| Phase | 10 Hz | 50 Hz | 100 Hz | 200 Hz |
|---|---|---|---|---|
| Still (3 s) | ≈ 30 | ≈ 150 | ≈ 300 | ≈ 600 |
| Fenster Anschieben (0,3 s) | ≈ 3 | ≈ 15 | ≈ 30 | ≈ 60 |

- **Auswirkungen auf die Schwellen** (abgeleitet, nicht gemessen):
  - **Still:** `maxDev` ist die **größte** Abweichung aller Werte vom Mittel, Grenze 0,1 g. Bei mehr Werten und
    höherer Bandbreite (mehr Rauschen) wird ein Ausreißer über 0,1 g wahrscheinlicher. Folge: häufiger „Zu viel
    Bewegung – bitte still halten“. Die Testdaten haben festes Rauschen ±0,01 g, das deckt das nicht ab.
  - **Bewegungsbeginn:** `isMovement` genügt **ein** Wert mit Abweichung > 0,1 g. Bei hoher Rate und Bandbreite
    kann ein einzelner Rauschwert den Beginn zu früh auslösen. Das Fenster liegt dann vor der eigentlichen Bewegung,
    und die Folge wäre „Bewegung zu schwach …“.
  - **Mittelwerte** (Schwerkraft, Richtung) werden mit mehr Werten genauer.
  - **Zeitstempel:** Die Phasen- und Fenstergrenzen hängen an den Empfangszeiten. Bei Bündelung fallen Werte als
    Block in oder aus dem 0,3-s-Fenster. Bei hohen Raten ist das prozentual weniger schlimm als bei 10 Hz.
- Wie stark das Rauschen bei welcher Bandbreite ist, ist unbekannt. Messbar wäre es mit einer Ruhe-Aufzeichnung je
  Rate und Bandbreite (Statistik der Abweichung).

---

## 5. Anzeige der Rate und Platz für eine Auswahl

**Heute angezeigt (gemessene Rate):**
- Messmeldung nach Stopp: „41 Werte · 4,0 s · 9,9 Hz“ (`Recording.rateHz`).
- Rohwerte, Spalte Statistik: „Rate letzte Sekunde“ (Werte der letzten Sekunde) und „Rate gesamt“ (über die
  Verbindung), dazu die Abstände min / Mittel / max und die Lücken.
- Log: `STATS rate_1s_hz=… rate_avg_hz=…`, `MEAS stop … rate_hz=…`.
- Eine **gewählte** Rate gibt es noch nicht.

**Platz in der rechten Spalte** (S20 quer, innen ≈ 328 dp, Stand Nachtrag 4):

| Profil | Inhalt | belegt | frei |
|---|---|---|---|
| Default, nicht verbunden (ungünstigster Fall) | Status, Kalibrierinfo, Start, Verbinden, Kalibrieren, Überschrift, 2 Reihen Umschalter | ≈ 310 dp | ≈ 18 dp |
| Default, verbunden | ohne Verbinden | ≈ 267 dp | ≈ 60 dp |
| Hanteltraining, nicht verbunden | Status, Start, Verbinden, Überschrift, 1 Reihe Umschalter | ≈ 200 dp | ≈ 128 dp |
| Hanteltraining, verbunden | ohne Verbinden | ≈ 157 dp | ≈ 170 dp |
| Rohwerte | Status, Verbinden/Trennen | ≈ 80 dp | ≈ 248 dp |

**Möglichkeiten für die Auswahl** (nicht entschieden):
1. **Rohwerte, rechte Spalte** unter „Verbinden/Trennen“: Dort ist am meisten Platz, und die gemessene Rate steht
   gleich daneben in der Statistik. Rohwerte ist ohnehin das „technische“ Profil.
2. **Rechte Spalte in Default/Hanteltraining:** In Default ist kein Platz (18 dp). In Hanteltraining wäre er
   vorhanden, die Auswahl gälte dann aber für alle Profile. Das ist verwirrend, wenn sie nur dort steht.
3. **Eigener Eintrag im Profilmenü** (z. B. „Einstellungen …“) oder ein eigener Dialog: kostet keinen Platz in der
   Spalte, ist aber ein neues Bedienelement.
4. **Antippen der Rate** (z. B. in der Rohwerte-Statistik) öffnet eine Auswahl.

Wichtig für jede Variante: Eine Änderung braucht einen Neuaufbau bzw. einen Schreibvorgang, während die Verbindung
steht. Während einer Messung muss die Auswahl gesperrt sein, so wie heute die Profilauswahl.

**Anzeige „gewählt / gemessen“:**
- Möglich in der Rohwerte-Statistik (eine Zeile „Rate gewählt“ neben „Rate gesamt“).
- Ebenso möglich im Tooltip des Logos oder in der Messmeldung, etwa „… · 49,8 Hz (gewählt 50)“. Die Meldezeile
  hat in Default ≈ 65–70 Zeichen Platz (Info).

---

## 6. Speichern der Einstellung

Muster wie `ConnectionStore` bzw. `ViewStore`:
- eigene SharedPreferences, z. B. `"sensor"`, Schlüssel z. B. `"rate_hz"`
- `load` gibt einen Schlüssel bzw. Wert zurück oder null (Erststart) bzw. einen Marker bei falschem Typ (wie
  `ViewStore.WRONG_TYPE`)
- `save(…)` gibt `commit()` als Boolean zurück
- unbekannte Werte meldet der Aufrufer im Log und ersetzt sie durch den Erststart-Wert, wie `loadView` bei
  `View.fromKey`

Die Liste der Raten würde wie `View` als enum mit `key` (Log, Speicher), Registerwert und Anzeige (`strings.xml`)
passen. Ein `fromKey` liefert null für unbekannte Werte, das lässt sich als reine Funktion testen
(Muster `ViewTest`, `DisplayStoreTest.resolve`).

---

## 7. Desktop-App

Entfällt (Wunsch vom 21.11.2026).

---

## 8. Betroffene Tests

| Test | Bezug zur Rate | Heute |
|---|---|---|
| `Wt901ParserTest` (15) | `registerReplyIsOtherFrame`, `twoBlocksInOneNotificationShareTimestamp`, `mixedOtherFrameAndValidBlock` | Wäre zu ändern, wenn `55 71` ausgewertet statt verworfen wird |
| `SampleStatisticsTest` (9) | `ratesAtTenHertz`, `oneLongIntervalIsOneGap`, `statsLineFormat` | Nur 10 Hz. Lücken bei Bündelung sind nicht getestet |
| `RecordingTest` (11) | `rateFromEvenArrivals`, `rateWithJitterIsAboutTen`, `bundledArrivalsDoNotChangeIndexTimes` | Nur 10 Hz. Die Logik ist rate-unabhängig, höhere Raten wären einfach zu ergänzen |
| `DecimatorTest` (4) | 10 Hz, bis 100 Werte | Die Ausdünnung bei vielen Werten ist getestet (`manySamplesGiveAtMostTwoPerColumnAndKeepPeak`) |
| `CalibrationCalculatorTest` (18) | `sameResultAt10HzAnd100Hz`, sonst 10 Hz | 50/200 Hz und realistisches Rauschen fehlen |
| `CalibrationProcedureTest` (6) | Zeiten in s | rate-unabhängig |
| `TimeViewportTest` (7), `YAxisTest` (6) | – | nicht betroffen |
| `ConnectionStatusTest` (7) | – | betroffen nur, wenn neue Statustexte für das Einstellen der Rate dazukommen |

Für den Zwischenschritt „Rate schreiben“ im BLE-Client gibt es heute keine Tests (Android-Klasse). Eine reine
Funktion für Befehlsbytes (Rate → `FF AA 03 xx 00`) und für das Auswerten der `55 71`-Antwort wäre testbar.

---

## Angesehen / bewusst weggelassen

Angesehen:
- Code: `sensor/Wt901BleClient.kt`, `sensor/Wt901Parser.kt`, `sensor/SampleStatistics.kt`,
  `sensor/CalibrationProcedure.kt`, `sensor/CalibrationCalculator.kt`, `measurement/Recording.kt`,
  `chart/Decimator.kt`, `chart/TimeViewport.kt`, `chart/YAxis.kt`, `SensorViewModel.kt` (Tick, `recordSample`,
  `updateLiveChart`, Messmeldung), `ConnectionStore.kt`, `ViewStore.kt`, `DisplayStore.kt`.
- Alle `const val` im Code.
- Testdateien: Namen und Raten der Tests, `CalibrationTestData.run`.
- `claude/story49_1_auszug.md` Abschnitt 4 (frühere Hinweise zu FFE9 und zur Rate).
- Das Log von heute: Dienst-Liste mit `ffe9 props=0xc`, `ffe4 props=0x10`.
- Web (über einen Hilfsagenten, Zitate mit Quelle): [Q1]–[Q4] wie oben, dazu die Verzeichnisse des Repos
  `WITMOTION/WitBluetooth_BWT901BLE5_0`.

Bewusst weggelassen:
- Desktop-App und Bridge (Punkt 7 entfällt).
- Kein Versuch am Sensor. Das Schreiben, Zurücklesen, Speichern sowie `0A` gegen `0B` und Unlock ja/nein sind offen.
- Keine Messung von Speicher, Heap-Grenze oder Zeichendauer am S20. Die Zahlen in Abschnitt 3 sind gerechnet.
- Weitere WitMotion-Dateien im SDK (`Device/Interface/`, Beispiel-App) und die AliExpress-Produktseiten habe ich
  nicht geöffnet.
- Ob die App eine größere MTU anfordern sollte, ist nicht untersucht. Heute fordert sie keine an.
