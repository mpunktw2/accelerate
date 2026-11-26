# Story 53 – Plan 2: Antwort auf Briefing 1 (Messung Bandbreite 0x1F)

Stand 26.11.2026, App-Version 57 (main, Commit `d040e64`). Nur gelesen, kein Code geändert, nichts am Gerät
ausprobiert. Quellen zu Story 47 aus der Git-Historie (`claude/story47_1_auszug.md`, `story47_4_bericht.md`), die
WitMotion-Seiten hat ein Hilfsagent heute neu gelesen (Zitate unten).

Kurzfassung:
- **V1:** 0x1F wird heute **nur gelesen**, einmal beim Verbinden, nie geschrieben. Der CSV-Kopf zeigt diesen
  gelesenen Wert (keine Konstante).
- **V2:** Laut WitMotion-Protokoll 0x00 = 256 Hz … 0x04 = 20 Hz … 0x06 = 5 Hz. Die Quellen widersprechen sich bei
  einzelnen Werten. Zum Zusammenhang Bandbreite/Rate sagt WitMotion **nichts**.
- **V3:** Schreiben wie die Rate: `FF AA 1F <code> 00`, ohne Unlock, **ohne Speichern**, danach zurücklesen. Die
  main-Version schreibt 0x1F **nicht** und stellt den Wert also nicht wieder her. Zurückstellen: im Mess-Build `0x04`
  wählen, das Rücklesen zeigt `0x04`; die main-Version bestätigt es im CSV-Kopf.
- **V4:** Keine Grenze für die Messdauer. 1,5 min bei 200 Hz (≈ 18 000 Werte) sind unkritisch, auch für
  `last_measurement.bin` (≈ 1,4 MB).
- **V5:** Teilen geht nur in Default und Hanteltraining (in Rohwerte gibt es keine Messung). Vorschlag: messen in
  **Default**. Die Rohwerte stehen in jeder CSV.
- **Zwei Abweichungen** vom Briefing (A1 Ort der Auswahl, A2 Zeitpunkt des Rücklesens) und **eine Frage** zum Holen
  der Dateien (F1), siehe unten.

---

## V1 – 0x1F heute

- `sensor/RateSetup.kt`: beim Verbinden der Ablauf „Rate vorher lesen → Rate schreiben → Rate zurücklesen →
  **Bandbreite lesen**“ (`Step.READ_BANDWIDTH`, Befehl `FF AA 27 1F 00`). Beim Ändern der Rate während der
  Verbindung wird die Bandbreite **nicht** gelesen.
- Geschrieben wird 0x1F nirgends (kein Befehl `FF AA 1F …` im Code). Story 47: „Die Bandbreite `0x04` wird nie
  geschrieben, nur gelesen“.
- Weg des Werts: `Wt901BleClient.finishConfiguring` → `onConnected(rate, bandwidthRegister)` →
  `SensorViewModel.bandwidthRegister` → beim Start der Messung in `ExportInfo.bandwidthRegister` (`newExportInfo`) →
  CSV-Kopf „Bandbreite (Register 0x1F);0x04“ bzw. „nicht gelesen“, ebenso in `last_measurement.bin`.
- Der CSV-Wert ist also der **beim Verbinden gelesene** Registerwert, keine Konstante. Bisher immer `0x04`.

## V2 – Werte von 0x1F laut WitMotion

Quellen (wie Story 47):
- [WT] Wit-Standardprotokoll: https://wit-motion.gitbook.io/witmotion-sdk/wit-standard-protocol/wit-standard-communication-protocol
- [BLE] BLE-5.0-Protokoll: https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/bluetooth-5.0-communication-protocol
- [APP] Beispiel-App-Code: https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/sdk/mobile-app-data-analysisa-and-command-sending
- [JAVA] Android-SDK `DeviceModel.java` (Repo `WITMOTION/WitBluetooth_BWT901BLE5_0`)

| Code | [WT] Registerbeschreibung | [APP] Kommentar | [JAVA] `SetBandwidth` |
|---|---|---|---|
| `0x00` | 256 Hz | 256 Hz | – |
| `0x01` | 188 Hz | 184 Hz | – |
| `0x02` | 98 Hz | 94 Hz | 188 Hz |
| `0x03` | 42 Hz | 42 Hz | 98 Hz |
| **`0x04`** (heute) | **20 Hz** | **21 Hz** | **42 Hz** |
| `0x05` | 10 Hz | 10 Hz | 20 Hz |
| `0x06` | 5 Hz | 5 Hz | 10 Hz |
| `0x07` | – | – (Bereich 0–6) | 5 Hz |

- [WT] wörtlich: „0000(0x00): 256Hz“ … „0110(0x06): 5Hz“, Standardwert „0x0004“, Beispiel
  „FF AA 1F 01 00 (set the bandwidth to 188Hz)“. [APP]: `//0:"256HZ", 1:"184HZ", 2:"94HZ", 3:"42HZ", 4:"21HZ",
  5:"10HZ", 6:"5HZ"`, Prüfung `checkRange(index,0,6)`. [JAVA]: `case 188: value = 2;` … `case 5: value = 7;`.
- [WT] und [APP] stimmen bis auf Rundung überein (typische Filterstufen 256/188/98/42/20/10/5 Hz). [JAVA] ist um
  eins verschoben. Welche Zuordnung der Sensor wirklich hat, sagen die Seiten nicht; die Messung (Klopfen M2) wird
  es zeigen. **`0x00` ist in allen Quellen die breiteste Einstellung** (bzw. bei [JAVA] nicht belegt).
- **Bandbreite und Rate:** In keiner der vier Quellen steht etwas dazu, auch nichts zu doppelten Werten oder einer
  internen Abtastrate. [WT] nennt bei der Rate nur „HWT906, WT931 can output 500Hz, 1000Hz“.

## V3 – Schreiben, nicht speichern, zurückstellen

- **Schreibweg wie die Rate (Story 47):** `FF AA 1F <code> 00` an FFE9, Schreiben mit Antwort, dann zurücklesen
  `FF AA 27 1F 00` (Antwort `55 71 1F 00 <lo> <hi> …`). **Ohne Unlock** (`RATE_UNLOCK = false`), **ohne Speichern**
  (`RATE_SAVE = false`). Der Speicherbefehl `FF AA 00 00 00` wird für die Bandbreite gar nicht eingebaut.
- Belege: Story 47 zeigte bei der Rate, dass sie ohne Unlock und ohne Speichern sofort wirkt und über Trennen und
  Neuverbinden bis zum Ausschalten bleibt. [WT] verlangt zwar Unlock + Speichern für alle Einstellungen, [BLE]
  erwähnt keinen Unlock, [JAVA] schreibt die Bandbreite ohne Unlock (speichert aber danach). Für 0x1F ist „ohne
  Unlock“ **nicht belegt**. Das Rücklesen zeigt es sofort: Kommt der alte Wert zurück, steht das am Schirm
  („nicht übernommen“). Dann braucht es einen zweiten Build mit Unlock (nur Unlock, weiterhin ohne Speichern).
- **Nicht gespeichert:** Der Mess-Build sendet nie `FF AA 00 00 00`. Prüfbar im logcat (jede Schreibzeile wird mit
  ihren Bytes geloggt).
- **Zurückstellen ohne Ausschalter:**
  - Die **main-Version schreibt 0x1F nicht**, sie liest nur. Sie stellt also nichts wieder her, zeigt aber den Wert
    im CSV-Kopf.
  - Empfohlen: **im Mess-Build `0x04` wählen**; die App schreibt es und zeigt den zurückgelesenen Wert `0x04`. Danach
    main installieren, verbinden, kurze Messung, Teilen: CSV-Kopf „Bandbreite (Register 0x1F);0x04“ (Abnahme 3).
  - Zusätzlich gilt: Der Mess-Build schreibt beim Verbinden immer die gewählte Bandbreite, und nach einem
    App-Neustart ist `0x04` gewählt (siehe Umsetzung). Ein Neustart des Mess-Builds stellt also auch zurück.
  - Neustart-Befehl: Nur [WT] nennt „Restart: 0x00FF“, „FF AA 00 FF 00 (Restart)“. [BLE] kennt nur 0 und 1 für
    Register 0x00. Dass ein Neustart ungespeicherte Werte verwirft, steht **nirgends**; der Sensor würde dabei die
    Verbindung verlieren. **Nicht verwenden.** (`FF AA 00 01 00` = Werkseinstellung **und speichern**: auf keinen
    Fall.)
  - Die Bridge (Desktop) schreibt nichts an den Sensor (keine `FF AA`-Befehle im Code), sie speichert also auch
    keinen fremden Wert.

## V4 – Länge der Messung

- Die App hat **keine Grenze** für die Messdauer (keine Konstante, kein Abbruch nach Zeit). Eine Messung endet nur
  mit Stopp, Trennen, Verbindungsverlust, Bluetooth aus oder App im Hintergrund.
- 1,5 min bei 200 Hz ≈ 18 000 Werte (gerechnet, nicht gemessen):
  - Speicher in der App (Default): je Wert 4 Kurven × 8 B + Zeit 8 B + 9 Rohwerte × 4 B = 76 B → ≈ 1,4 MB
    (Puffer wächst auf 32 768 Werte ≈ 2,5 MB). Unkritisch.
  - `last_measurement.bin`: gleiche 76 B je Wert → **≈ 1,4 MB** (Hanteltraining 52 B → ≈ 0,9 MB). Geschrieben im
    Hintergrund, gelesen beim App-Start; logcat zeigt `LAST save ok n=… bytes=… ms=…`.
  - CSV: ≈ 18 000 Zeilen à etwa 110 Zeichen ≈ 2 MB.
  - Live-Kurve: zeigt die ganze Messung, ausgedünnt auf die Pixelspalten; 18 000 × 4 Werte je Bild sind wenig
    (Story 47 rechnete mit 480 000).
- **Reicht.** Die Messung M3 zeigt die echten Zahlen im logcat.

## V5 – Profil für die Messung

- Start/Stopp und **Teilen** gibt es nur in **Default** und **Hanteltraining**. In **Rohwerte** gibt es keine
  Messung (Start abgelehnt, `CsvExport` kennt Rohwerte nicht).
- Die CSV enthält in beiden Profilen alle neun **Rohwerte** (`ax_g … yaw_deg`, unkalibriert) plus die Spalten des
  Profils (Default: X/Y/Z/XYZ, mit Kalibrierung falls vorhanden; Hanteltraining: `v_m/s`).
- **Vorschlag: Default.** Hanteltraining würde nebenbei die Geschwindigkeit rechnen und z. B. „keine Ruhe erkannt“
  melden, was hier nur stört. Eine Kalibrierung ist nicht nötig (Auswertung aus den Rohwerten).
- Die **Rate 200 Hz** wird wie bisher in Rohwerte gewählt; sie bleibt in der App gespeichert.

---

## Umsetzung (nur auf Branch `mess-0x1f`, nach Freigabe)

1. **Befehl:** `SensorCommand.setBandwidth(code)` = `FF AA 1F <code> 00`.
2. **Ablauf** (`RateSetup`): neuer Schritt `WRITE_BANDWIDTH` vor dem vorhandenen `READ_BANDWIDTH`.
   - Beim Verbinden: Rate vorher lesen → Rate schreiben → Rate zurücklesen → **Bandbreite schreiben → Bandbreite
     zurücklesen**.
   - Ändern während der Verbindung: nur **Bandbreite schreiben → zurücklesen** (Rate bleibt unberührt).
   - Ein Fehler beim Bandbreiten-Schreiben wird geloggt, das Zurücklesen folgt trotzdem (zeigt den echten Wert).
3. **Client** (`Wt901BleClient`): `changeBandwidth(code)` wie `changeRate`; gesperrt mit Logzeile, solange ein
   anderer Schreibablauf läuft. Meldung an das ViewModel mit dem zurückgelesenen Wert (oder „nicht gelesen“).
4. **ViewModel:** gewählter Code (Start `0x04` = bisheriger Wert, `const val`, **nicht** gespeichert, Logzeile beim
   Start); `bandwidthRegister` wird nach jedem Rücklesen aktualisiert. Auswahl gesperrt wie die Rate (Messung,
   Kalibrierung, Verbindungsaufbau, laufende Änderung). Weicht der gelesene vom gewählten Wert ab: Fehlermeldung am
   Schirm („Bandbreite 0x00 nicht übernommen – Sensor liefert 0x04“), ebenso „nicht gelesen“.
5. **Anzeige** (TEMP, siehe A1): in Rohwerte unter „Rate“ die Überschrift „Bandbreite 0x1F (TEMP)“, Umschalter
   `0x00` … `0x06` (3 je Zeile) und darunter „gelesen: 0x04“ bzw. „gelesen: –“ / „nicht gelesen“.
6. **CSV-Kopf:** unverändert „Bandbreite (Register 0x1F);0x..“, jetzt mit dem zuletzt zurückgelesenen Wert (A2).
7. **Tests:** `SensorCommandTest` (Bytes), `RateSetupTest` (Verbinden mit Schreiben der Bandbreite; nur Bandbreite
   ändern; falscher Wert zurück; Schreiben abgelehnt → trotzdem lesen). Bestehende Tests angepasst, wo der
   Verbindungsablauf einen Schritt mehr hat.
8. Dev-Build auf dem S20 (`-s RF8NA2TFH2Y`), Prüfung per Screenshot und logcat: Auswahl sichtbar, Wechsel
   `0x04 → 0x00 → 0x04` je mit Rücklesen; kurze Messung in Default mit `0x00`, Teilen, CSV-Kopf prüfen; am Ende
   `0x04` zurückgestellt.
9. Keine neue Versionsnummer (App zeigt weiter „Accelerate 57 (Dev)“), keine Designrichtlinie, kein Commit.
   `claude/` kommt nicht in den Branch-Commit (Manfred committet).

## Abweichungen vom Briefing (bitte freigeben)

- **A1 – Ort der Auswahl: Rohwerte statt „rechte Spalte des gewählten Profils“.**
  Gemessen wird in Default (V5). Dort ist in der rechten Spalte kaum Platz (Story 47: nicht verbunden ≈ 18 dp,
  verbunden ≈ 60 dp frei). Die Auswahl muss aber schon **vor** dem Verbinden gehen. In Rohwerte ist Platz, und die
  Rate wird dort ohnehin gewählt. Ablauf für Manfred: in Rohwerte Rate und Bandbreite wählen, „gelesen“ prüfen, dann
  zu Default wechseln und messen. Die Verbindung bleibt dabei bestehen, der Sensor behält den Wert.
  *Alternative ohne Abweichung:* nur `0x00` und `0x04` als eine Zeile in Default. Das ist enger, nicht verbunden
  passt es kaum.
- **A2 – Rücklesen nicht genau beim Start der Messung.**
  Der CSV-Kopf bekommt den **zuletzt zurückgelesenen** Wert: beim Verbinden oder nach der letzten Änderung. Während
  der Messung ist die Auswahl gesperrt, und nur die App schreibt den Wert. Ein eigenes Rücklesen beim Druck auf
  „Start“ bräuchte einen Schreib-/Lesevorgang vor dem Start (Verzögerung, neuer Fehlerweg) und bringt keinen anderen
  Wert.

## Frage

- **F1 – Wie kommen die CSVs nach `claude\daten\`?** Die App legt beim Teilen nur **eine** Datei im App-Cache ab
  (`cache/share/`, vor jedem Teilen geleert); `last_measurement.bin` enthält nur die letzte Messung. Für 6 Messungen
  gibt es zwei Wege ohne Codeänderung:
  1. Manfred teilt jede Messung an sich selbst (z. B. Mail) und legt die Dateien in `claude\daten\` ab.
  2. Nach jeder Messung „Teilen“, den Dialog mit Zurück schließen, S20 am PC: Claude Code holt die Datei sofort
     (`exec-out run-as … cat` nach `claude\daten\`), dann die nächste Messung.
  Ein dritter Weg (Teilen-Ordner nicht mehr leeren) wäre eine Codeänderung außerhalb des Briefings, daher nicht
  vorgeschlagen.

---

## Angesehen / bewusst weggelassen

Angesehen: `sensor/RateSetup.kt`, `sensor/SensorCommand.kt`, `sensor/Wt901BleClient.kt` (Konfiguration, Antworten,
Rate ändern), `SensorViewModel.kt` (Verbinden, Rate, Start/Stopp, letzte Messung, Teilen, ExportInfo),
`SensorScreen.kt` (rechte Spalte, `RateSelection`), `measurement/CsvExport.kt`, `measurement/Recording.kt`,
`measurement/MeasurementFile.kt`, alle `const val`; Story-47-Auszug und -Bericht sowie Story-51-Bericht (Holen von
Dateien) aus der Git-Historie; die vier WitMotion-Quellen [WT], [BLE], [APP], [JAVA] (Hilfsagent, Zitate);
Bridge-Code auf Schreibbefehle (`FF AA`, `0xAA`, Save).

Bewusst weggelassen: kein Versuch am Sensor (Unlock nötig oder nicht, echte Zuordnung der Codes); keine Messung von
Speicher und Dateigrößen am S20 (gerechnet); Neustart-Befehl nicht weiter untersucht (nicht verwenden);
AliExpress-/Produktseiten nicht geöffnet.
