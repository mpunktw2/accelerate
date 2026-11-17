# Story 40 – [A] Sensor verbinden (BLE-Machbarkeit) – Vorab-Bericht

Stand 12.11.2026. V1–V6 nur gelesen, nichts am Code geändert. Coding erst nach Freigabe.

## Befunde V1–V6

**V1 Repo**
- HEAD `f4afc65` „38: Story A38 - Android-Grundgeruest“, Tag `v38` zeigt genau darauf.
- `git status`: keine geänderten Dateien, nur zwei neue, noch nicht versionierte Dateien:
  `claude/story40_briefing.md` (aus dem Design-Chat) und `claude/story40_referenz.md` (von mir in dieser Sitzung).
  Das ist erwartet, deshalb arbeite ich weiter.

**V2 Verbindungsweg – Entscheidung: Scan, dann Verbinden mit dem gefundenen Gerät**
- Ablauf: Scan starten (Modus „schnell“, ohne Hardware-Filter) → jedes Ergebnis mit der festen Adresse
  `E3:17:5F:C3:71:CA` vergleichen → beim ersten Treffer Scan stoppen und `connectGatt(autoConnect = false,
  TRANSPORT_LE)` mit genau diesem Gerät.
- Warum kein direktes Verbinden über die Adresse:
  - `E3…` ist sehr wahrscheinlich eine „random static“-Adresse. `getRemoteDevice(adresse)` nimmt eine öffentliche
    Adresse an. Kennt das Handy den Sensor noch nicht, kann der Verbindungsaufbau scheitern, typischerweise
    erst nach ca. 30 s mit dem allgemeinen Status 133.
  - `getRemoteLeDevice(adresse, Typ)` gibt es erst ab Android 13. Für Android 11/12 bräuchte es trotzdem den Scan.
  - Ist der Sensor aus, liefert das direkte Verbinden nur einen allgemeinen Timeout nach ca. 30 s. Mit dem Scan
    kann ich nach 10 s klar sagen: „Sensor nicht gefunden“.
  - Der Scan findet auch den Fall, dass der Sensor schon mit einem anderen Gerät verbunden ist (z. B. die
    Desktop-Bridge läuft noch). Dann sendet er nämlich nicht und taucht im Scan nicht auf.
- Warum ohne Hardware-Filter: Ein Adressfilter im Bluetooth-Chip geht von einer öffentlichen Adresse aus und kann
  eine „random“-Adresse übersehen. Im Vordergrund ist ein ungefilterter Scan erlaubt. Ich vergleiche die Adresse
  im Code; das ist auch eine Filterung, nur in Software (siehe D1).
- Zeitgrenzen (Konstanten):
  - Scan **10 s**. Danach: „Fehler (Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät
    verbunden)“. Im Log steht zusätzlich, wie viele andere Geräte der Scan gesehen hat. So erkennt man, ob der
    Scan überhaupt funktioniert hat.
  - Verbindungsaufbau bis „Verbunden“ **10 s** (Verbinden, Services suchen, Notifications einschalten).
    Danach: „Fehler (Verbindungsaufbau: Zeitüberschreitung)“, GATT wird geschlossen.
  - Ein Fehlerstatus beim Aufbau, z. B. 133, wird mit Nummer angezeigt. Es gibt keinen automatischen zweiten Versuch.
- Berechtigungen:

  | Android | Manifest | zur Laufzeit |
  |---|---|---|
  | 12+ (API 31+) | `BLUETOOTH_SCAN` mit `usesPermissionFlags="neverForLocation"`, `BLUETOOTH_CONNECT` | beide (ein Dialog „Geräte in der Nähe“) |
  | 11 (API 30) | `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION`, jeweils `maxSdkVersion="30"` | `ACCESS_FINE_LOCATION`; zusätzlich muss am Handy der Standort eingeschaltet sein, sonst liefert der Scan nichts. Das prüfe ich und zeige eine Meldung. |

- Bluetooth aus: Beim Tippen auf „Verbinden“ steht „Bluetooth ist aus“, und der System-Dialog zum Einschalten
  wird angezeigt. Das Ergebnis (eingeschaltet/abgelehnt) kommt ins Log und auf den Bildschirm.
- Wird Bluetooth während der Verbindung ausgeschaltet, steht „Verbindung verloren (Bluetooth ausgeschaltet)“.

**V3 Lebenszyklus**
- Die Verbindung lebt in einem **ViewModel** (`SensorViewModel`, mit dem Application-Context). Beim Drehen wird
  die Activity neu erzeugt, das ViewModel bleibt aber bestehen, damit auch die Verbindung.
- Hintergrund: In `MainActivity.onStop()` trenne ich nur, wenn `!isChangingConfigurations`. Beim Drehen ist
  `isChangingConfigurations` gesetzt, dann wird nicht getrennt. Trennen heißt: Scan stoppen bzw. CCCD `00 00`
  schreiben, auf die Bestätigung warten (max. 1 s), dann `disconnect()` und `close()`. Der Status ist danach
  „Getrennt (App im Hintergrund)“.
- Wird die App mit „Zurück“ beendet, läuft das gleiche Trennen. In `onCleared()` räume ich zur Sicherheit noch
  einmal auf.
- **Keine zusätzlichen Bibliotheken.**
  - `ViewModel`/`AndroidViewModel` und `ViewModelProvider` stammen aus `lifecycle-viewmodel` 2.9.4. Das ist über
    `activity-compose` 1.13.0 schon als API-Abhängigkeit drin (geprüft in der Modul-Metadatei im Gradle-Cache).
  - Erzeugt wird es mit `ViewModelProvider(this)[SensorViewModel::class.java]`. `lifecycle-viewmodel-compose` und
    `activity-ktx` brauche ich dafür nicht.
  - Der Anzeigestatus ist Compose-`mutableStateOf` (gehört zu Compose runtime).
  - Threads: Alle Bluetooth-Rückrufe werden auf den Main-Thread gelegt (`Handler`). Die Anzeige wird alle 100 ms
    per `Handler` erneuert. Dafür brauche ich keine Coroutines.
- Bildschirm an: Solange der Status „Verbunden“ oder „Verbinde …“ ist, setze ich `keepScreenOn` auf der View.
- Neue Test-Abhängigkeit: `junit:junit:4.13.2` (`testImplementation`, aktuelle JUnit-4-Version) für die
  Unit-Tests, siehe D2.

**V4 Paket-Auswertung** (reines Kotlin, Paket `at.wima.accelerate.sensor`, ohne Android-Klassen)
- `Wt901Parser.parse(bytes, timestampNanos)`:
  - zerlegt die Notification ab Byte 0 in 20-Byte-Blöcke.
  - Ein voller Block mit `55 61` wird zum Messwert. Byte 2/3, 4/5, 6/7 werden als Little Endian zu signed 16 Bit
    gelesen, dann `/ 32768.0 * 16` → ax, ay, az in g. `aRes = √(ax²+ay²+az²)`.
  - Verworfen wird mit Grund:
    - `INCOMPLETE`: Rest kürzer als 20 Byte.
    - `BAD_HEADER`: erstes Byte ≠ `55`.
    - `OTHER_FRAME`: `55`, aber zweites Byte ≠ `61`, z. B. `55 71`.
  - Alle Messwerte einer Notification bekommen deren Zeitstempel.
  - Hilfsfunktion für den Hexdump.
- `SampleStatistics` (pro Verbindung neu):
  - zählt Notifications nach Länge, Messwerte und verworfene Blöcke je Grund.
  - Rate der letzten Sekunde: Messwerte mit Zeitstempel > jetzt − 1 s.
  - Rate gesamt: (n − 1) / (letzter − erster Zeitstempel).
  - Abstände: kleinster, mittlerer und größter Abstand.
  - Lücken: Abstände > 3 × mittlerer Abstand der ganzen Verbindung. Dafür speichere ich alle Abstände; bei 10 Hz
    und 10 min sind das nur 6000 Werte.
  - erzeugt die `STATS`-Zeile (V6).
- Logging der verworfenen Blöcke: die ersten 20 je Verbindung mit Grund und Hexdump, danach nur gezählt.
- Unit-Tests:
  - `Wt901ParserTest`:
    1. Gültiger 20-Byte-Block ergibt einen Messwert mit richtigen Werten (z. B. `00 08` → +1,00 g,
       `00 F8` → −1,00 g).
    2. Grenzwerte: `FF 7F` → +15,9995 g, `00 80` → −16,0 g.
    3. Byte-Reihenfolge: Low-Byte zuerst.
    4. aRes, z. B. 0,6/0,8/0 → 1,0.
    5. 40 Byte mit zwei gültigen Blöcken ergeben 2 Messwerte mit gleichem Zeitstempel.
    6. 25 Byte ergeben 1 Messwert + 1 × `INCOMPLETE`.
    7. 10 Byte ergeben 1 × `INCOMPLETE`.
    8. `55 71 …` ergibt `OTHER_FRAME`.
    9. Erstes Byte ≠ 55 ergibt `BAD_HEADER`.
    10. Gemischt: `55 71`-Block + `55 61`-Block.
    11. Leere Notification ergibt nichts.
    12. Format des Hexdumps.
  - `SampleStatisticsTest`:
    13. Rate gesamt und Rate letzte Sekunde bei gleichmäßig 10 Hz.
    14. Kleinster, mittlerer und größter Abstand.
    15. Eine 500-ms-Lücke zwischen 100-ms-Abständen ergibt 1 Lücke.
    16. Zählung der Notification-Längen.
    17. Zählung der verworfenen Blöcke je Grund.
    18. `STATS`-Zeile exakt (fester Text).

**V5 Test ohne Sensor (heute am S20, per adb, Screenshots in den Scratch-Ordner)**
1. Unit-Tests am PC mit `gradlew test`.
2. Erster Start: Der Berechtigungsdialog „Geräte in der Nähe“ erscheint (Screenshot). Einmal ablehnen: Die Meldung
   „Berechtigung fehlt …“ steht da. Dann zulassen. Zum Wiederholen setze ich nur die App zurück
   (`pm clear at.wima.accelerate`).
3. Bluetooth aus (`adb shell cmd bluetooth_manager disable`), „Verbinden“ antippen (per `input tap`): Die Meldung
   und der System-Dialog erscheinen. Danach schalte ich Bluetooth wieder ein.
4. „Verbinden“ ohne Sensor: Nach etwa 10 s steht „Sensor nicht gefunden“. Im Log stehen Scan-Start, Anzahl
   gesehener Geräte und Timeout.
5. Home-Taste während „Verbinde …“: zurück in der App steht „Getrennt (App im Hintergrund)“, im Log „scan stopped
   (background)“.
6. Versionszeile „Accelerate 0.1 (40)“.
- Nicht ohne Sensor prüfbar: Verbindung, Werte, Rate, Drehen bei laufender Verbindung, Abbruch, Reichweite.
  Das Drehen ändere ich nicht per adb, weil das eine Geräteeinstellung wäre; das prüft Manfred.

**V6 Auswertung – `STATS`-Format**
- Ereigniszeilen (frei lesbar, mit `t=+…ms` seit dem Tippen auf „Verbinden“), z. B.:
  - `CONN 3 scan started`
  - `CONN 3 sensor found rssi=-58 t=+412ms`
  - `CONN 3 connected status=0`
  - `CONN 3 services: 0000ffe5… [ffe4 props=NOTIFY …] …`
  - `CONN 3 cccd enable status=0`
  - `CONN 3 connection priority HIGH requested=true`
  - `CONN 3 lost status=8 (connection timeout)`
  - `BT state OFF`
  - `PERMISSION BLUETOOTH_CONNECT granted=true`
  - `REJECT conn=3 n=1 reason=OTHER_FRAME len=20 hex=55 71 …`
- Statistikzeilen: eine Zeile, Schlüssel=Wert, feste Reihenfolge, Punkt als Dezimaltrenner:
  ```
  STATS kind=periodic conn=3 t_s=120.0 samples=1201 rate_1s_hz=10.0 rate_avg_hz=10.0 int_min_ms=62.5 int_mean_ms=100.0 int_max_ms=187.5 gaps=0 rejected=0 rej_incomplete=0 rej_bad_header=0 rej_other_frame=0 notifs=1201 notif_len=20:1201 disconnects=0
  ```
  - `kind=connected` einmal bei „Verbunden“, mit `setup_ms=…` (Zeit vom Tippen bis „Verbunden“).
  - `kind=periodic` alle 10 s.
  - `kind=summary` beim Trennen oder Abbruch, zusätzlich `end=user|lost|background|bt_off status=…`.
  - `conn` zählt die Verbindungen seit App-Start. So kann ich die Zeilen den Abnahmetests in Manfreds Reihenfolge
    zuordnen.
- Auslesen: `adb -s RF8NA2TFH2Y logcat -d -v time -s Accelerate` in den Scratch-Ordner. Dort filtere ich die Zeilen
  `STATS` und `CONN`, zerlege sie in Schlüssel=Wert, gruppiere nach `conn` und schreibe daraus
  `claude/story40_messung.md`.
- Risiko: Der Log-Puffer am Handy ist begrenzt. Über ca. 30–40 min Testsitzung können ältere Zeilen von anderen
  Apps verdrängt werden. Die `summary`-Zeile je Verbindung enthält deshalb alle Kennzahlen, aber auch sie kann
  verloren gehen. Siehe Frage 1.

---

## Dateiliste

| Datei | Änderung |
|---|---|
| `app/build.gradle.kts` | `versionCode = 40`, `versionName = "0.1 (40)"`, `testImplementation(libs.junit)` |
| `gradle/libs.versions.toml` | `junit = "4.13.2"` |
| `app/src/main/AndroidManifest.xml` | Berechtigungen laut V2 |
| `app/src/main/java/at/wima/accelerate/MainActivity.kt` | ViewModel holen, Berechtigungs- und Bluetooth-Einschalt-Dialog, `onStop` → Hintergrund-Trennen, Bildschirm-an |
| `…/sensor/Wt901Parser.kt` | neu, reines Kotlin: Zerlegen, Umrechnen, Verwerfen mit Grund, Hexdump |
| `…/sensor/SampleStatistics.kt` | neu, reines Kotlin: Zählung, Rate, Abstände, Lücken, `STATS`-Zeile |
| `…/sensor/Wt901BleClient.kt` | neu: Scan, GATT, CCCD, Priorität, Zeitgrenzen, Trennen |
| `…/SensorViewModel.kt` | neu: Status, Statistik, 10-s-Log, 100-ms-Anzeige, Bluetooth-Zustand, Abbruchzähler |
| `…/SensorScreen.kt` | neu: Compose-Anzeige (Status, Knöpfe, Werte, Statistik, Version) |
| `app/src/test/java/at/wima/accelerate/sensor/Wt901ParserTest.kt`, `SampleStatisticsTest.kt` | neu |
| `claude/story40_bericht_vorab.md`, `claude/story40_bericht.md` | Berichte |

`CLAUDE.md` bleibt unverändert. Build und Install ändern sich nicht. Die Texte in der App sind deutsch und stehen
direkt im Kotlin-Code, wie bisher (keine `strings.xml`-Erweiterung).

## Abweichungen (D…)
- **D1** Ich nutze einen Scan ohne Hardware-Filter und vergleiche die Adresse im Code. Das Briefing spricht von
  einem „Scan, der auf diese Adresse filtert“. Grund: Der Chip-Filter kann eine „random“-Adresse übersehen (V2).
  Fürs Verhalten ändert das nichts.
- **D2** Neue Test-Abhängigkeit JUnit 4.13.2. Ohne sie gibt es keine Unit-Tests.
- **D3** Der Status „Verbinde …“ bekommt einen kleinen Zusatz: „(suche Sensor)“ bzw. „(baue Verbindung auf)“.
  So sieht man bei Test 3/4, in welchem Schritt es hängt. Empfehlung: ja.

## Annahmen (A…)
- **A1** Ist der Sensor mit einem anderen Gerät verbunden, sendet er nicht und erscheint nicht im Scan. Die
  Meldung nennt diese Möglichkeit.
- **A2** Nach einem Abbruch (Sensor aus, Reichweite) meldet Android den Verlust erst nach der
  Überwachungszeit der Verbindung, je nach Handy ca. 5–20 s. Bis dahin bleibt „Verbunden“ stehen, aber die
  Rate der letzten Sekunde fällt auf 0. Eine eigene „keine Daten“-Erkennung baue ich nicht (nicht im Briefing).
- **A3** Für `requestConnectionPriority(HIGH)` gibt Android nur „angenommen ja/nein“ zurück. Das tatsächliche
  Verbindungsintervall meldet es öffentlich nicht. Geloggt wird der Rückgabewert.
- **A4** Liegen mehrere Messwerte in einer Notification, haben sie denselben Zeitstempel. Der kleinste Abstand ist
  dann 0 ms. Das ist so gewollt, denn es zeigt die Bündelung.
- **A5** Android blockiert still, wenn eine App öfter als 5-mal in 30 s einen Scan startet. Tippt man so oft auf
  „Verbinden“, kommt „Sensor nicht gefunden“. Im Log steht dazu ein Hinweis.
- **A6** Bluetooth-Status 133 beim ersten Aufbau wird als Fehler angezeigt, ohne automatischen zweiten Versuch.
  Der Nutzer tippt erneut auf „Verbinden“.
- **A7** Die Dauer zählt ab „Verbunden“ (Notifications eingeschaltet).

## Offene Fragen
1. **Log-Puffer:** Darf ich vor den Abnahmetests `adb logcat -G 16M` ausführen? Das vergrößert den Log-Puffer am
   Handy bis zum nächsten Neustart, damit keine `STATS`-Zeilen verloren gehen. Die Alternative: Manfred steckt das
   Handy nach jedem Test kurz an, und ich lese sofort aus.
2. D1, D2, D3 freigeben?

## Freigabe 12.11.2026
- D1, D2, D3: ja. Frage 1 (`adb logcat -G 16M` vor den Abnahmetests): ja; im Bericht erwähnen, dass es bis zum
  Neustart des Handys gilt. A1, A3–A7: ok.
- Ergänzung zu A2: Solange „Verbunden“ steht, zeigt die App „Letzter Messwert vor x,x s“. Die `summary`-Zeile
  enthält zusätzlich die längste Zeit ohne Messwert (`max_no_sample_ms`). Keine eigene Abbruch-Logik, kein
  Wiederverbinden.
- Ablage: Die Antwort auf ein Briefing steht ab jetzt in `claude/storyNN_plan.md` (ersetzt `_bericht_vorab.md`);
  `CLAUDE.md` wird entsprechend ergänzt.

---

## Umsetzung nach Freigabe
1. Code laut Dateiliste, Unit-Tests.
2. `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat test assembleDebug installDebug`
3. V5-Prüfungen am S20 ohne Sensor, Ergebnis mit Screenshots (im Scratch-Ordner, nicht im Repo) in den Bericht.
4. Nicht committen. `claude/story40_bericht.md` schreiben, auf Deutsch, mit der Anleitung für die Abnahmetests.
