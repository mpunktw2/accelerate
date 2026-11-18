# Story 48 – Wiederholversuch bei Bluetooth-Fehler 133 – Plan (Antwort auf das Briefing)

Stand 17.11.2026. Grundlage: `claude/story48_1_briefing.md`, Bericht Story 42 (Abschnitt „Abnahme Nachtrag“),
Code-Stand `v42`, Log vom S20 (17.11., 14:12 und 14:17). Nur gelesen, nichts geändert.

## V1 Repo

- `HEAD` = `01e18eb` „42: Story A42 - Beschleunigungsverlauf“, Tag **`v42`** zeigt darauf.
- `git status`: sauber bis auf das neue `claude/story48_1_briefing.md` (unversioniert, kommt mit dem Commit
  von Story 48).

## V2 Ablauf: wo kommt 133 an, was wird wiederholt, wie lange Pause

**Wo 133 ankam.** Alle drei Fälle vom 17.11. kamen gleich an: Scan erfolgreich (Sensor gefunden), `connectGatt`
gestartet, dann `onConnectionStateChange` mit **`DISCONNECTED status=133`**. Das Handy war jeweils noch beim
Aufbauen, Service-Suche und CCCD waren noch nicht erreicht.

| Fall | Sensor gefunden | 133 nach dem Start von `connectGatt` |
|---|---|---|
| N1-4, `CONN 3` 14:12:21 | ja (0,7 s) | 1,25 s |
| N2-1, `CONN 1` 14:17:49 | ja (0,3 s) | 1,28 s |
| N2-1, `CONN 2` 14:17:55 | ja (0,9 s) | 4,29 s |

Im Code kann der Aufbau an vier Stellen mit einem Status scheitern (`Wt901BleClient.kt`):
1. Verbindungszustand `DISCONNECTED` während des Aufbaus. Nur hier wurde 133 beobachtet.
2. Verbindungszustand `CONNECTED`, aber mit Fehlerstatus.
3. Service-Suche mit Fehlerstatus.
4. CCCD-Schreiben mit Fehlerstatus.

**Vorschlag:** Der Wiederholversuch gilt für **Status 133 an allen vier Stellen**. Alle liegen vor „Verbunden“,
so verlangt es die Regel im Briefing. „Sensor nicht gefunden“, Zeitüberschreitung, andere Statuscodes und
Verbindungsverlust nach „Verbunden“ lösen keinen Wiederholversuch aus.

**Was wiederholt wird: nur `connectGatt`, ohne neuen Scan.** Begründung:
- Der Scan war in allen Fällen erfolgreich. Gescheitert ist erst der Aufbau.
- Ein zweiter Scan bringt keine neue Information: Es gibt nur einen Sensor mit fester Adresse, das
  `BluetoothDevice` aus dem Scan bleibt gültig.
- Android drosselt den Scan, wenn er mehr als 5-mal in 30 s gestartet wird. Abnahmetest 1 (5-mal Bluetooth
  aus/ein) und Test 2 (5-mal Trennen/Start) starten schnell hintereinander Scans. Zusätzliche Scans für den
  Wiederholversuch würden die Drosselung wahrscheinlicher machen, dann käme „Sensor nicht gefunden“ ohne Grund.
- Ablauf:
  1. Altes GATT schließen (`disconnect()` + `close()`, wie bisher in `closeNow`).
  2. Pause.
  3. Neues `connectGatt` mit demselben Gerät, neue Zeitgrenze 10 s für den Aufbau.

**Pause: `RETRY_DELAY_S = 1.0`.** Begründung:
- 133 ist ein allgemeiner Fehler ohne einzelne Ursache. Übliche Abhilfe: das GATT-Objekt schließen, kurz warten
  und neu aufbauen, mit wenigen Versuchen. Genannt werden Pausen von etwa 100 ms bis zu einigen Sekunden.
- Mit 1 s hat der Bluetooth-Teil von Android Zeit, die alte Verbindung freizugeben, und der Benutzer merkt kaum
  eine Verzögerung.
- Die Quellen sind überwiegend Forenbeiträge und betreffen ältere Android-Versionen. Ob 1 s am S20 reicht, zeigt
  die Abnahme. Die Auswertung der `CONN`-Zeilen gibt die Grundlage, die Konstante später anzupassen.

**Laufende Nummer:** Der Wiederholversuch behält die Nummer `CONN n`, er gehört zur selben Auslösung. Die
Zeitangabe `t=+…ms` zählt weiter ab dem Tippen bzw. dem automatischen Start.

## V3 Bluetooth eingeschaltet: Wartezeit vor dem ersten Versuch?

Abstände im Log vom 17.11. (N2-1):

| Ereignis | Zeit | Abstand zu „BT state ON“ |
|---|---|---|
| `BT state ON` | 14:17:48.945 | 0 |
| `CONN 1` Start (Scan) | 14:17:49.001 | 0,06 s |
| `CONN 1` → 133 | 14:17:50.561 | 1,6 s |
| `CONN 2` Start (getippt) | 14:17:54.403 | 5,5 s |
| `CONN 2` → 133 | 14:17:59.605 | 10,7 s |
| `CONN 3` Start, erfolgreich | 14:18:47.347 | 58 s |

**Vorschlag: keine eigene Wartezeit nach dem Einschalten.** Begründung:
- `CONN 2` startete erst 5,5 s nach dem Einschalten und scheiterte trotzdem. Eine kurze Wartezeit von 1–2 s hätte
  diesen Fall nicht verhindert. Eine lange Wartezeit (> 10 s) würde jedes Einschalten spürbar verzögern.
- Der dritte Fall (N1-4) hatte mit dem Einschalten nichts zu tun: 133 kam 7 s nach einem sauberen „Trennen“, bei
  längst eingeschaltetem Bluetooth.
- Der Wiederholversuch mit 1 s Pause greift in allen drei Fällen, auch direkt nach dem Einschalten. Eine zweite
  Wartezeit wäre doppelt und widerspräche KISS.
- Sollte die Abnahme zeigen, dass nach dem Einschalten auch der zweite Versuch oft scheitert, wäre die Wartezeit
  der nächste Schritt (eigene Entscheidung).

Die Log-Zeile `CONN n bt_on settle delay_s=…` entfällt damit.

## V4 Abbruchwege

Während der Pause und des zweiten Versuchs bleibt die App im Zustand „verbinde“ (`Phase.CONNECTING`). Der Knopf
zeigt „Trennen“, der Status „Verbinde … (zweiter Versuch)“. Im Sensor-Client kommt ein neuer Zustand „wartet auf
zweiten Versuch“ dazu.

| Ereignis während Pause oder zweitem Versuch | Ablauf | Ergebnis |
|---|---|---|
| **„Trennen“** | `disconnectByUser` → Merker „von Hand“ wird gesetzt (Story 42 N1) → Client `disconnect` → `closeNow`. `closeNow` löscht den geplanten Wiederholversuch. | Kein zweiter Versuch. „Getrennt (von Hand) – „Verbinden“ tippen“, ein wartender „Start“ wird wie bisher abgebrochen. |
| **Hintergrund (Home)** | `onAppBackground` → `stopConnection("background")` → `closeNow` | Kein zweiter Versuch. „Getrennt (App im Hintergrund)“, beim Zurückkommen wie bisher automatisch verbinden. |
| **Bluetooth aus** | Empfänger für den Bluetooth-Zustand, Phase CONNECTING → `client.closeNow` | Kein zweiter Versuch. „Fehler (Bluetooth wurde ausgeschaltet)“ wie bisher. |
| **Laufender „Start“** | Der erste 133 meldet keinen Fehler an die Oberfläche, `startPending` bleibt gesetzt. | Gelingt der zweite Versuch, beginnt die Messung wie bisher in `onConnected`. Scheitert er, „Messung nicht gestartet: … (nach 2 Versuchen)“. |
| **„Start“ während der Pause** | Phase CONNECTING → `requestStartAfterConnect` (wie bisher) | Die Messung beginnt, wenn der zweite Versuch gelingt. |
| **Automatisch verbinden** (z. B. Drehen) | `autoConnect`: Phase ≠ IDLE, wird übersprungen (wie bisher) | Kein zweiter Ablauf parallel. |

Ein Abbruch ist kein Fehlversuch, also gibt es auch keine Zeile `retry result`. Die bisherigen Zeilen
(`setup aborted …`, `gatt closed …`) zeigen ihn.

## V5 Tests

Die Entscheidung kommt als reines Kotlin in eine kleine neue Klasse `sensor/ConnectRetry.kt` (ohne Android).
Der Client fragt sie und führt dann nur aus.

- `start()`: neue Auslösung, Versuch 1
- `onSetupFailed(status: Int?)`: Antwort „wiederholen“ oder „Fehler“. Beim Fehler sagt sie, ob der Zusatz
  „(nach 2 Versuchen)“ an den Text kommt. `status` ist `null` bei Fehlern ohne Statuscode (Zeitüberschreitung,
  Sensor nicht gefunden).
- `abort()`: Trennen, Hintergrund oder Bluetooth aus
- `retryDue()`: Pause vorbei. Liefert „jetzt verbinden“ nur, wenn der Wiederholversuch noch geplant ist.
- `RETRY_STATUS = 133`, `RETRY_DELAY_S = 1.0`

Unit-Tests `ConnectRetryTest`:
1. Status 133 im ersten Versuch → wiederholen.
2. Anderer Status (z. B. 8, 62, 147) → Fehler ohne Zusatz.
3. Kein Status (Zeitüberschreitung, Sensor nicht gefunden) → Fehler ohne Zusatz.
4. 133 auch im zweiten Versuch → Fehler mit „(nach 2 Versuchen)“.
5. Anderer Fehler im zweiten Versuch (z. B. Zeitüberschreitung) → Fehler mit „(nach 2 Versuchen)“.
6. Abbruch während der Pause → `retryDue()` liefert „nicht verbinden“.
7. Neue Auslösung nach einem verbrauchten Wiederholversuch → wieder ein Wiederholversuch möglich (genau einer je
   Auslösung).
8. Höchstens einer: Nach `retryDue()` und erneutem 133 kein dritter Versuch (deckt sich mit 4, ausdrücklich
   geprüft).

Am Gerät (Abnahme): Bluetooth aus/ein, Trennen und gleich Start, normal verbinden, Sensor nicht da. Siehe
Briefing.

## Umsetzung nach Freigabe

1. **Neu `sensor/ConnectRetry.kt`** mit Tests `ConnectRetryTest` (Punkte wie in V5).
2. **`sensor/Wt901BleClient.kt`:**
   - neuer Zustand `RETRY_WAIT`
   - Gerät aus dem Scan merken
   - `fail(...)` bekommt den Status mit: an den vier Stellen aus V2 den GATT-Status, sonst `null`
   - Bei „wiederholen“:
     1. `closeNow`-Teil für das GATT ausführen
     2. Log `CONN n retry reason=133 delay_s=1.0`
     3. `onSetupStep(RETRYING)`
     4. nach der Pause `startGatt(device)` mit neuer Zeitgrenze
   - `closeNow` und `disconnect` im Zustand `RETRY_WAIT` löschen den geplanten Versuch.
   - Nach einem Wiederholversuch:
     - bei Erfolg in `onDescriptorWrite`: Log `CONN n retry result=ok`
     - bei Fehler: Log `CONN n retry result=failed status=…|na`, Text mit „(nach 2 Versuchen)“
3. **`SensorViewModel.kt`:** `SetupStep.RETRYING` → Status „Verbinde … (zweiter Versuch)“. Sonst keine Änderung,
   die Abbruchwege laufen über die bestehenden `stopConnection`/`closeNow`.
4. **`app/build.gradle.kts`:** `versionCode = 48`, `versionName = "0.1 (48)"`.
5. `gradlew test` (bestehende 77 + neue Tests), `installDebug`. Ohne Tippen prüfen: App-Start verbindet wie
   bisher automatisch, ohne Verzögerung.
6. Nicht committen. Bericht `claude/story48_3_bericht.md` mit Anleitung für die Abnahmetests, Auswertungen später
   als Abschnitte darin.

## Offene Punkte zur Entscheidung

- **F1** Wiederholversuch bei 133 an **allen vier Stellen** vor „Verbunden“ (beobachtet nur beim
  Verbindungszustand): ja?
- **F2** Nur `connectGatt` wiederholen, **ohne neuen Scan**: ja?
- **F3** Pause **`RETRY_DELAY_S = 1.0`**: ja?
- **F4** **Keine** zusätzliche Wartezeit nach dem Einschalten von Bluetooth (V3): ja?

## Quellen (Android-Verhalten bei 133)

- [Nordic DevZone: How to reduce errors for frequent BLE GATT connections](https://devzone.nordicsemi.com/f/nordic-q-a/98988/how-to-reduce-errors-for-frequent-ble-gatt-connections)
- [Nordic DevZone: GATT error 133 only after returning from flight mode](https://devzone.nordicsemi.com/f/nordic-q-a/60017/android---error-133-0x85-gatt-error---only-after-returning-from-flight-mode/245783)
- [Lessons for First-Time Android Bluetooth LE developers](https://android.jlelse.eu/lessons-for-first-time-android-bluetooth-le-developers-i-learned-the-hard-way-fee07646624)
- [RxAndroidBle: establishConnection fails sometimes with status 133](https://lightrun.com/answers/dariuszseweryn-rxandroidble-establishconnection-fails-sometimes-with-status-133-gatt_error)
- [TI E2E: GATT error 133 on Android](https://e2e.ti.com/support/wireless-connectivity/bluetooth-group/bluetooth/f/bluetooth-forum/534737/gatt-error-133-on-android)

**Erst nach Freigabe weiter.**
