# Story 48 – Wiederholversuch bei Bluetooth-Fehler 133 – Bericht

Stand 17.11.2026. Umgesetzt laut `claude/story48_2_plan.md` mit der Freigabe vom 17.11. (F1–F4 ja).
**Nicht committet.** Version 0.1 (48).

## Was gemacht wurde

- **Neu `sensor/ConnectRetry.kt`:** Die Entscheidung über den Wiederholversuch, reines Kotlin mit Unit-Tests.
  - Status 133 im ersten Versuch → einmal wiederholen.
  - Jeder andere Fehler und jeder Fehler im zweiten Versuch → Fehler. Nach einem Wiederholversuch bekommt der
    Text den Zusatz „(nach 2 Versuchen)“.
  - Ein Abbruch während der Pause verwirft den Wiederholversuch.
  - Konstanten: `RETRY_STATUS = 133`, `RETRY_DELAY_S = 1.0`
- **`sensor/Wt901BleClient.kt`:**
  - Status 133 an allen vier Stellen vor „Verbunden“ führt zum Wiederholversuch (F1): Verbindungszustand getrennt,
    verbunden mit Fehler, Service-Suche, CCCD.
  - Ablauf: altes GATT schließen, 1 s Pause, dann neues `connectGatt` mit dem Gerät aus dem Scan. Es gibt keinen
    neuen Scan (F2) und wieder 10 s Zeitgrenze.
  - Während der Pause ist der Client in einem eigenen Wartezustand. „Trennen“, Hintergrund und Bluetooth aus
    löschen den geplanten Versuch über das bestehende Schließen.
  - Die laufende Nummer `CONN n` bleibt für den zweiten Versuch gleich.
- **`SensorViewModel.kt`:** Während der Pause und des zweiten Versuchs steht oben „Verbinde … (zweiter Versuch)“.
- **Keine Wartezeit nach dem Einschalten von Bluetooth** (F4).
- **`app/build.gradle.kts`:** 48 / „0.1 (48)“

## Prüfungen

- `gradlew test`: **85 Tests, 0 Fehler**. Neu: `ConnectRetryTest` mit 8 Tests:
  1. 133 → wiederholen
  2. anderer Status → Fehler
  3. kein Status → Fehler
  4. zweimal 133 → Fehler mit Zusatz
  5. anderer Fehler im zweiten Versuch → Zusatz
  6. Abbruch in der Pause → kein Versuch
  7. neue Auslösung → wieder ein Versuch möglich
  8. höchstens ein Wiederholversuch
- `installDebug` aufs S20: erfolgreich.
- **Am S20 ohne Tippen:** App-Start verbindet wie bisher automatisch und ohne Verzögerung. Log
  `CONN 1 connect auto`, Sensor nach 0,4 s gefunden, verbunden nach 2,2 s. Kein Wiederholversuch, weil kein 133
  auftrat.
- **Nicht am Gerät geprüft:** der Wiederholversuch selbst. 133 lässt sich nicht gezielt auslösen. Er ist Teil
  der Abnahmetests 1 und 2.

## Anleitung für die Abnahmetests (Manfred, mit Sensor)

Handy am USB lassen oder danach anstecken, damit ich das Log auswerten kann.

**1. Bluetooth aus/ein:**
1. Bluetooth in den Schnelleinstellungen ausschalten.
2. In der App „Verbinden“, im Systemdialog „Zulassen“.
3. 5-mal wiederholen.
4. Erwartet: Die App verbindet sich jedes Mal ohne weiteres Tippen. War ein zweiter Versuch nötig, stand kurz
   „Verbinde … (zweiter Versuch)“ da.

**2. Trennen und gleich Start:**
1. „Trennen“, sofort danach „Start“.
2. „Stopp“, dann 5-mal wiederholen.
3. Erwartet: Die Messung beginnt jedes Mal ohne weiteres Tippen.

**3. Normal verbinden:** App öffnen. Sie verbindet sich wie bisher von selbst, ohne Verzögerung.

**4. Sensor nicht da:**
1. Sensor in den Geschirrspüler, „Verbinden“ tippen.
2. Erwartet: Nach 10 s steht „Fehler (Sensor nicht gefunden – …)“. **Kein** „(zweiter Versuch)“.

**5. Abbruch während des zweiten Versuchs** (nur, falls es sich ergibt): „Trennen“ tippen, während „(zweiter
Versuch)“ dasteht. Erwartet: Die App bleibt getrennt, „Getrennt (von Hand) – „Verbinden“ tippen“.

Danach Handy anstecken und mir Bescheid geben. Ich werte die `CONN`-Zeilen aus: wie oft 133 kam und wie oft der
zweite Versuch geholfen hat.

## Abnahmetests 18.11.2026 – Auswertung Log

Manfred: Tests 1, 2, 3 positiv; Tests 4 und 5 nicht gemacht. Bei Test 2 einmal Bluetooth vor „Stopp“
ausgeschaltet.

**Test 1 (Bluetooth aus/ein, „Verbinden“), 14:48–14:49, CONN 2–6:** 6 Durchgänge.
- 5-mal sofort verbunden (Aufbau 1,8–2,8 s).
- **CONN 5: Fehler 133, Wiederholversuch ebenfalls 133.** Der Ablauf war: Bluetooth ein um 16,350, Verbinden um
  17,416, 133 um 18,666. Der Wiederholversuch startete um 19,681 (1 s Pause wie geplant), wieder 133 um 20,685. Am
  Schirm stand „Fehler (Verbindungsaufbau fehlgeschlagen (Status 133: …) (nach 2 Versuchen))“. Danach mit
  Bluetooth aus/ein (CONN 6) sofort verbunden.

**Test 2, 14:49–14:50, CONN 7–11:** Laut Log Bluetooth aus und dann „Start“ (trigger=START). Kein „Trennen“ wie in
der Anleitung, aber derselbe Ablauf „Start löst Verbinden aus“.
- 5-mal verbunden, Messung gestartet (`MEAS start conn=n`). Kein 133.
- CONN 9: Bluetooth 0,15 s nach Messbeginn aus → `MEAS stop reason=bt_off`, „Verbindung verloren (Bluetooth
  ausgeschaltet)“. Danach Bluetooth von Hand ein, „Start“ → CONN 10 verbunden und gemessen.

**Test 3 (App neu öffnen), 14:52, CONN 1:** automatisch verbunden nach 2,8 s.

**Zahlen:** 12 Verbindungsaufbauten, einmal 133 (CONN 5). Ein Wiederholversuch, er hat **nicht** geholfen (0 von 1).
Mit einem einzigen Fall lässt sich nicht sagen, ob 1 s Pause zu kurz ist.

**Ergebnis:** Manfred hat die Fehlermeldung bei CONN 5 am Schirm gesehen. Story 48 ist am 18.11.2026 **abgenommen**,
so wie umgesetzt (1 s Pause, ein Wiederholversuch).

## Log-Zeilen (Tag `Accelerate`)

```
CONN n setup failed: disconnected during setup, status=133 t=+…ms
CONN n retry reason=133 delay_s=1.0
CONN n retry connecting t=+…ms
CONN n retry result=ok                       (zweiter Versuch verbunden)
CONN n retry result=failed status=…|na       (zweiter Versuch gescheitert, Text mit „(nach 2 Versuchen)“)
CONN n setup aborted (user|background) in state RETRY_WAIT   (Abbruch in der Pause)
```
