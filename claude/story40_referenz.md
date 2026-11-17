# Story 40 – Referenzauszug: WT901BLE-Anbindung in Bridge und Desktop

Quellen (nur gelesen, nichts geschrieben):
- Bridge `S:\accelerate\0pgm\src\Wt901BleBridge\Program.cs` (C#, WinRT-BLE)
- Desktop `S:\accelerate\0pgm\src\accelerate` (Java 8): `ReaderWt901Ble`, `ReaderAbstract`,
  `LengthPrefixedTcpInputStream`, `MeasurementService`, `Utils`, `Measure`, `MyAxis`, `PeakDetectionService`,
  `AccelerateC` (Diagramm), `accelerate.properties`
- WitMotion-Dokumentation (Quellen siehe Abschnitt 4)

Gesamtbild: Die Bridge ist ein reiner **Durchreicher**. Sie verbindet sich per MAC mit dem Sensor, schaltet
Notifications ein und schickt jede Notification unverändert (mit 2-Byte-Längenpräfix) per TCP an die Java-App.
Das Parsen der Pakete passiert ausschließlich im Desktop (`ReaderAbstract.record`).

---

## 1. Bridge (Program.cs)

### 1.1 Sensor finden und verbinden
- **Kein Scan.** Der Sensor wird direkt über seine MAC-Adresse angesprochen:
  `BluetoothLEDevice.FromBluetoothAddressAsync(bleAddr)`. Die MAC kommt als Argument `--mac`
  (z. B. `E3:17:5F:C3:71:CA`), `:` und `-` werden entfernt, Rest als Hex → `ulong`.
- **Name** wird nicht geprüft, nur geloggt (`Device: name='…', connStatus=…`).
- Ist das Gerät `null`: Log „not found/accessible. Is it paired? Is another app connected?“, 800 ms warten,
  nächster Versuch.
- `RequestAccessAsync()` wird aufgerufen, eine Exception dabei wird ignoriert (nur geloggt).
- Eine explizite „Connect“-Operation gibt es unter WinRT nicht; die Verbindung entsteht implizit beim
  GATT-Zugriff.
- **Einzelinstanz**: globaler Mutex `Global\Wt901BleBridge_Mutex`, zweite Instanz beendet sich mit
  `ERROR: Another instance…`.

### 1.2 UUIDs und Notifications
| Zweck | UUID |
|---|---|
| Service | `0000ffe5-0000-1000-8000-00805f9a34fb` (FFE5) |
| Characteristic (Notify) | `0000ffe4-0000-1000-8000-00805f9a34fb` (FFE4), wird **im Service FFE5** gesucht |

- Service- und Characteristic-Suche: zuerst `BluetoothCacheMode.Cached`, dann `Uncached`. Schlägt die
  Characteristic-Suche fehl, werden zur Diagnose alle Characteristics des Service mit Properties geloggt.
- Notifications einschalten: `WriteClientCharacteristicConfigurationDescriptorAsync(Notify)` – das ist
  das Schreiben des CCCD (Descriptor `0x2902`) mit dem Wert Notify (`01 00`).
  Erfolg = `GattCommunicationStatus.Success` → Verbindung gilt als bestätigt.
- Beim Aufräumen wird der CCCD auf `None` (`00 00`) gesetzt, danach Service und Device freigegeben.

### 1.3 Befehle an den Sensor
**Die Bridge schreibt keinerlei Befehle an den Sensor** – kein Unlock, keine Ausgaberate, kein Save, keine
Kalibrierung. Die einzige Schreiboperation ist der CCCD (Notify ein/aus). Eine Write-Characteristic (FFE9)
kommt im Code nicht vor. Der Sensor liefert also mit der Rate und dem Inhalt, die in ihm gespeichert sind.

### 1.4 Filter
- Argument `--filter` (Default `61`, leerer String = kein Filter), Hex-Byte.
- Eine Notification wird nur weitergeleitet, wenn **irgendwo** in ihr die Bytefolge `0x55 <frameId>`
  vorkommt (`ContainsFrame`). Leere Notifications werden verworfen. Verworfenes wird **nicht** geloggt.

### 1.5 Pakete zusammensetzen/trennen
- Die Bridge setzt **nichts zusammen und trennt nichts**. Jede Notification wird 1:1 weitergegeben.
- TCP-Format pro Notification: `uint16 Länge (Little Endian)` + Payload-Bytes.
- TCP-Server nur auf `127.0.0.1:<port>` (Default 5555), `NoDelay = true`, genau ein Client; ein neuer Client
  ersetzt den alten. Ist kein Client verbunden, werden Notifications verworfen (ohne Log).
- Schreibfehler am Socket → Client wird geschlossen (ohne Log).

### 1.6 Ablauf, Wiederholversuche, Fehler
1. Mutex prüfen, Argumente lesen, Konfiguration loggen.
2. BLE-Verbindungsschleife: max. **10 Versuche**. Vor jedem Versuch `CleanupBle()`.
   Wartezeiten: Gerät null 800 ms, Service/Characteristic fehlt 600 ms, CCCD nicht Success 800 ms,
   Exception 800 ms (Exception-Typ und Text geloggt).
   Nach 10 Fehlversuchen: `ERROR: Could not enable BLE notifications…` und Programmende.
3. **Erst nach bestätigtem BLE** startet der TCP-Listener (dadurch kann Java nur verbinden, wenn der Sensor
   wirklich liefert).
4. Streaming bis ENTER auf der Konsole; dann Cancel, CCCD aus, TCP schließen.
- **Kein Reconnect** bei Verbindungsverlust während des Streamings: es gibt keinen Handler für
  `ConnectionStatusChanged`; es kommen dann einfach keine Daten mehr.
- Der Fehlschlag-Zweig nach CCCD (`_chr.ValueChanged -= null`) ist ein No-op; der alte Handler bleibt formal
  registriert, wird aber durch `CleanupBle()` beim nächsten Versuch mit neuem Objekt ersetzt.

### 1.7 Zeitstempel
Die Bridge erzeugt **keine Zeitstempel** und leitet keine weiter.

---

## 2. Desktop (Java)

### 2.1 Konfiguration (`src/main/resources/property/accelerate.properties`)
```
sensortype=WT901BLE            # SIMULATION, BWT61CL, WT901BLE
wt901ble.address=E3:17:5F:C3:71:CA
wt901ble.host=127.0.0.1
wt901ble.port=5555
wt901ble.filterFrameIdHex=61
```
`MeasurementService` wählt anhand von `sensortype` den Reader (`ReaderWt901Ble`).

### 2.2 Öffnen/Schließen (`ReaderWt901Ble`)
- `open()` (einmal beim Programmstart): Bridge-Exe aus Ressource `/tool/Wt901BleBridge/cs/Wt901BleBridge.exe`
  in eine Temp-Datei kopieren, starten mit `--mac --port --filter`, stdout als `[BRIDGE] …` ausgeben.
- Danach TCP-Verbindung: Versuch alle **250 ms**, Connect-Timeout **1500 ms**, insgesamt bis ca. **5000 ms**.
  Scheitert das: `AccException("Sensor WT901BLE coupling failed (2): …")`.
- `close()` (Programmende): Socket schließen, Bridge-Prozess `destroy()` (der CCCD-Abbau der Bridge läuft
  dabei vermutlich nicht mehr; nicht geprüft).

### 2.3 Lesen und Parsen (`ReaderAbstract.record`, `LengthPrefixedTcpInputStream`)
- Vor jeder Messung `drain()`: alle schon gepufferten vollständigen Blöcke werden verworfen, damit die Messung
  mit frischen Daten beginnt.
- `LengthPrefixedTcpInputStream` entfernt die Längenpräfixe und liefert die Payloads als **durchgehenden
  Bytestrom** (Länge ≤ 0 oder > 4096 → `IOException("Invalid block length")`).
- Synchronisation auf Byte `0x55`; dann werden **10 weitere Bytes** gelesen (Puffer 11 Byte, Layout des
  älteren 11-Byte-Protokolls). Ist Byte 1 = `0x61`, werden Bytes 2..7 ausgewertet.
- Die restlichen 9 Bytes des 20-Byte-Pakets (Bytes 11..19) werden **nicht gezielt übersprungen**, sondern
  durch die Suche nach dem nächsten `0x55` überlesen. Folgen daraus:
  - Kommt `0x55` als Datenbyte vor, wird ab dort fälschlich ein Paket angenommen; ist das Folgebyte nicht
    `0x61`, werden 10 Bytes verworfen – dabei kann der Kopf des nächsten echten Pakets verschluckt werden
    (Messwert geht verloren, ohne Log).
  - Zufällige Folge `0x55 0x61` in Daten würde einen falschen Messwert erzeugen. Das 0x61-Paket hat laut Doku
    keine Prüfsumme, es gibt also keine Absicherung.
- Fehler: EOF → Schleife endet, bisherige Daten werden wie normal verwendet. 5 aufeinanderfolgende
  **unvollständige** Lesevorgänge (< 10 Bytes) → Stopp. `IOException` während laufender Messung →
  `AccException("Read error: …")`.
- Kommentar im Code „Beschleunigungsdaten 0x51“ stammt vom BWT61CL; geprüft wird tatsächlich `0x61`.

### 2.4 Genutzte Felder, Einheiten
- Nur **ax, ay, az** (Bytes 2/3, 4/5, 6/7). Winkelgeschwindigkeit und Winkel werden ignoriert.
- Umrechnung: `Utils.toSignedShort(low, high)` = `(short)((high & 0xFF) << 8 | (low & 0xFF))`,
  dann `/ 32768.0 * 16` (`SENSOR_ACCELERATION_RANGE_G = 16`) → Einheit **g** (nicht m/s²).
- Vor dem Speichern wird mit `MyAxis` transformiert: gespeichert werden `myX`, `myY`, `myZ`
  (bei Kalibrierung: Bewegungsrichtung, seitlich, vertikal ohne Schwerkraft; ohne Kalibrierung `identity()`
  = Rohwerte). `Measure` enthält also bereits transformierte Werte.
- Weiterverarbeitung: Resultierende `aRes = √(ax²+ay²+az²)`, Glättung (gleitender Mittelwert) und
  Peak-Erkennung mit Schwelle in g (`PeakDetectionService`), Diagramm in g über Zeit in s.
- Hinweis: `Measure.checkAcceleration` meldet „lower than 15 m/s2“, die Werte sind aber g. Diese Prüfung
  (wie auch die Zeitstempelprüfung in `Measure.fillAndKill`, die Epoch-Millisekunden erwartet) greift beim
  Speichern über die Series (Cascade) nicht; nicht weiter verfolgt.

### 2.5 Zeitstempel
- **Vom Rechner, nicht vom Sensor**: `measuredAt = System.nanoTime() - startTime`, also Nanosekunden relativ
  zum Start der Messung, genommen beim Parsen in Java (nach BLE → Windows → TCP → Puffer). BLE-Verbindungs-
  intervall und Pufferung erzeugen daher Jitter; mehrere Pakete einer Übertragung bekommen fast gleiche Zeiten.
- Anzeige: `measuredAt / 1e9` = Sekunden.

### 2.6 Abtastrate
- Wird **nirgends eingestellt** (siehe 1.3). Erwartet bzw. angenommen:
  - `MyAxis.TYPICAL_SAMPLING_RATE_HZ = 10` (für Mindestdauern der Kalibrierung: 5 Samples = 0,5 s).
  - `PeakDetectionService.estimateSampleRate` schätzt die Rate aus den ersten 100 Zeitstempeln
    (Fallback 100 Hz bei < 2 Messwerten).
- Laut Doku ist der Werkszustand 10 Hz. Welche Rate im konkreten Sensor gespeichert ist, ist aus dem Code
  nicht ersichtlich.

---

## 3. Datenpaket 0x55 0x61 (Abgleich Code ↔ Doku)

20 Bytes, alle Werte signed 16 Bit, **Little Endian** (Low-Byte zuerst):

| Offset | Feld | Umrechnung (Doku) | Desktop nutzt |
|---|---|---|---|
| 0 | `0x55` Header | – | ja (Sync) |
| 1 | `0x61` Flag | – | ja (Prüfung) |
| 2–3 | ax | /32768 × 16 g | ja |
| 4–5 | ay | /32768 × 16 g | ja |
| 6–7 | az | /32768 × 16 g | ja |
| 8–9 | wx | /32768 × 2000 °/s | nein |
| 10–11 | wy | /32768 × 2000 °/s | nein |
| 12–13 | wz | /32768 × 2000 °/s | nein |
| 14–15 | Roll | /32768 × 180 ° | nein |
| 16–17 | Pitch | /32768 × 180 ° | nein |
| 18–19 | Yaw | /32768 × 180 ° | nein |

- Kein Zeitstempel, keine Prüfsumme im Paket.
- Ein Paket passt laut Doku in eine Übertragung („up to 20Byte each time“); eine Aufteilung über mehrere
  Notifications ist dort nicht beschrieben. Der Desktop-Code ist trotzdem robust gegen Aufteilung, weil er
  einen durchgehenden Bytestrom parst.
- **Ergebnis Abgleich:** Byte-Order, Offsets der Beschleunigung und Umrechnung (/32768 × 16 g) im Desktop
  stimmen mit der Doku überein.

### Befehle laut Doku (von Bridge/Desktop **nicht** verwendet)
| Befehl | Bytes | Zweck | Quelle |
|---|---|---|---|
| Ausgaberate | `FF AA 03 RATE 00` | RATE: 01=0,1 Hz, 02=0,5, 03=1, 04=2, 05=5, **06=10 (Default)**, 07=20, 08=50, 09=100, 0A=200 Hz | BLE-5.0-Protokoll |
| Speichern | `FF AA 00 00 00` | aktuelle Konfiguration speichern (`FF AA 00 01 00` = Werkseinstellung + speichern) | BLE-5.0-Protokoll |
| Register lesen | `FF AA 27 XX 00` | Antwort `55 71 XX 00` + 16 Byte (8 Register), z. B. 3A Magnetfeld, 40 Temperatur, 64 Akku | BLE-5.0-Protokoll |
| Kalibrierung | `FF AA 01 01 00` | Beschleunigung kalibrieren (weitere Varianten 05/06/07/00) | BLE-5.0-Protokoll |
| Unlock | `FF AA 69 88 B5` | Entsperren vor Konfiguration, verfällt nach 10 s | nur im allgemeinen „Wit standard communication protocol“, **nicht** auf der BLE-5.0-Seite |

Ob der WT901BLE vor `FF AA 03 …` ein Unlock braucht, ist in der BLE-5.0-Doku nicht angegeben.
Ob eine Ratenänderung ohne Save den Neustart überdauert, ist dort ebenfalls nicht angegeben.

### UUIDs
Die offizielle BLE-5.0-Protokollseite nennt **keine UUIDs**. Ein Drittanbieter-Beispiel (Zenn-Artikel zum
WT901BLECL) nutzt Notify `0000ffe4-…` und Write `0000ffe9-…`; das passt zur Bridge (FFE4 im Service FFE5).
Für Befehle wäre demnach FFE9 die Write-Characteristic – das ist nicht offiziell belegt und im Referenzsystem
nie benutzt worden.

---

## 4. Quellen Doku
- WitMotion SDK, „Bluetooth 5.0 communication protocol“ (offiziell):
  https://wit-motion.gitbook.io/witmotion-sdk/ble-5.0-protocol/bluetooth-5.0-communication-protocol
  – Paketlayout 0x61, Umrechnungen, Rate-Tabelle, Save, Register lesen, Kalibrierung.
- WitMotion „Wit standard communication protocol“ (PDF, RobotShop-CDN):
  https://cdn.robotshop.com/rbm/f83835f4-5e29-4ee0-9cc2-e49300031503/2/2a20d87c-f24d-4c9e-a4ab-8c916e0239bc/8f36c722_wit-standard-communication-protocol.pdf
  – Unlock `FF AA 69 88 B5`, 10-s-Sperre (allgemeines Protokoll, nicht BLE-spezifisch; nur über
  Suchergebnis-Zusammenfassung gesehen, PDF selbst nicht gelesen).
- Zenn-Artikel „wt901blecl change settings“ (Drittanbieter): https://zenn.dev/fastriver/articles/wt901blecl_change_settings
  – UUIDs FFE4/FFE9, Beispiel `FF AA 03 03 00`; nur über Suchergebnis-Zusammenfassung gesehen.
- Nicht gelesen: WT901BLE-Handbücher auf manualslib/manuals.plus.

---

## 5. Angesehen / bewusst weggelassen
**Angesehen:** Bridge `Program.cs`, `CLAUDE.md`, `HOW2_BUILD_BRIDGE.md`; Desktop `ReaderWt901Ble`,
`ReaderAbstract`, `LengthPrefixedTcpInputStream`, `MeasurementReader`, `MeasurementService`, `Utils`
(`readNBytes`, `toSignedShort`), `Measure`, `MyAxis`, `Series` (Ausschnitt), `PeakDetectionService`,
`AccelerateC` (Diagramm-Ausschnitt), `BaseFacade.save` (Ausschnitt), `TheMainBleBridgeTestMeasurement`,
`accelerate.properties`; offizielle WitMotion-BLE-5.0-Protokollseite.

**Bewusst weggelassen:**
- `ReaderBwt61cl` und `ReaderFake` (anderer Sensor bzw. Simulation).
- Bridge-Build (`.csproj`, `obj/`, `bin/`) und Einbettung der Exe ins JAR – für Android irrelevant.
- Datenbank/JPA, UI außer der Zeitachse, Peak-Konfiguration im Detail.
- Magnetfeld, Quaternion, Temperatur, Akku, Zeitregister (0x30–0x33) des Sensors – vom Referenzsystem nicht
  genutzt.
- Die PDF-Handbücher und der Zenn-Artikel wurden nicht vollständig gelesen (nur Suchergebnisse).
