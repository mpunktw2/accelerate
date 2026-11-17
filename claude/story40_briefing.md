# Story 40 – [A] Sensor verbinden (BLE-Machbarkeit) – Briefing

Stand 12.11.2026. Etappe 0.1 (Stories 38–43). Grundlage: `claude/story40_referenz.md`.

## Ziel

Die App verbindet sich nativ über Android-Bluetooth mit dem WT901BLE, ohne C#-Bridge, und zeigt die
Beschleunigung live als Zahlen an. Dazu misst sie, was der Sensor tatsächlich liefert: Rate, Abstände
zwischen den Paketen, Lücken, Verbindungsabbrüche. Das ist die Machbarkeitsfrage der Etappe: Kommen die
Daten stabil und schnell genug am Handy an?

## Fachliche Ausgangslage (aus dem Referenzauszug)

- Sensor: WitMotion WT901BLE, Adresse `E3:17:5F:C3:71:CA`. Es gibt derzeit nur diesen einen Sensor.
- Service `0000ffe5-0000-1000-8000-00805f9a34fb`, Notify-Characteristic `0000ffe4-0000-1000-8000-00805f9a34fb`
  (im Service FFE5). Notifications über den CCCD (`0x2902`) mit `01 00` einschalten, beim Trennen `00 00`.
- Die Bridge schreibt **keine Befehle** an den Sensor. Der Sensor liefert mit der Rate, die in ihm gespeichert
  ist (Werkszustand laut Doku 10 Hz; welche Rate wirklich eingestellt ist, ist unbekannt).
- Datenpaket: 20 Byte, `55 61`, dann ax, ay, az, wx, wy, wz, Roll, Pitch, Yaw, je signed 16 Bit Little Endian.
  Beschleunigung: Wert / 32768 × 16 → g. Kein Zeitstempel, keine Prüfsumme im Paket.
  Genutzt werden nur ax, ay, az.
- Laut Doku passt ein Paket in eine Notification. Ob der Sensor mehrere Pakete in eine Notification packt
  oder Pakete aufteilt, ist nicht belegt – das wird gemessen.
- Zeitstempel kommen vom Empfänger (Handy), nicht vom Sensor.
- Der ältere Sensor BWT61CL (Bluetooth 2.0) ist ausgeschieden und spielt keine Rolle.

## Regeln

### Verbindung
- Nur Android-Plattform-API (`BluetoothGatt`), keine BLE-Bibliothek von Drittanbietern. Abweichung nur mit
  Begründung im Vorab-Bericht.
- Sensor über die feste Adresse ansprechen (Konstante). Ob direkt über die Adresse verbunden wird oder über einen
  Scan, der auf diese Adresse filtert, entscheidet Claude Code nach V2 (die Adresse beginnt mit `E3` und ist
  damit vermutlich eine „random static"-Adresse). Kein Geräte-Auswahldialog.
- Verbindung nur auf Knopfdruck „Verbinden", Abbau mit „Trennen". **Kein automatisches Wiederverbinden.**
  Reißt die Verbindung ab, zeigt die App das deutlich an (mit Grund bzw. Statuscode).
- Verbindungspriorität „hoch" beim Handy anfordern (`requestConnectionPriority(HIGH)`); das Ergebnis wird geloggt.
  MTU nicht ändern.
- **Keine Befehle an den Sensor** (keine Rate, kein Save, kein Unlock, keine Kalibrierung, keine Write-Characteristic).
  Einzige Schreiboperation ist der CCCD.
- Verlässt die App den Vordergrund, wird die Verbindung sauber beendet (CCCD aus, GATT schließen); der Status zeigt
  danach „Getrennt (App im Hintergrund)". Kein Foreground-Service, kein Hintergrundbetrieb.
- Drehen des Handys darf die Verbindung **nicht** trennen.
- Solange verbunden ist, bleibt der Bildschirm an.

### Berechtigungen und Bluetooth
- Berechtigungen für Android 11 **und** 12+ deklarieren und zur Laufzeit anfordern
  (12+: `BLUETOOTH_CONNECT`, ggf. `BLUETOOTH_SCAN` mit `neverForLocation`; 11: `BLUETOOTH`, `BLUETOOTH_ADMIN`,
  ggf. `ACCESS_FINE_LOCATION`, jeweils mit `maxSdkVersion`). Getestet wird in dieser Story nur am S20 (Android 13).
- Verweigerte Berechtigung oder ausgeschaltetes Bluetooth: verständliche Meldung auf dem Bildschirm, bei
  ausgeschaltetem Bluetooth die System-Abfrage zum Einschalten anbieten. Nichts still.

### Pakete auswerten
- Jede Notification wird in 20-Byte-Blöcke zerlegt. Ein Block zählt als Messwert, wenn er vollständig ist und mit
  `55 61` beginnt. Alles andere (Rest kürzer als 20 Byte, anderer Kopf, anderes Paket wie `55 71`) wird
  **verworfen und gezählt**, mit Grund. Die ersten 20 verworfenen Blöcke werden mit Grund und Hexdump geloggt,
  danach nur noch gezählt.
- Die Längen der Notifications werden gezählt (wie oft 20 Byte, wie oft etwas anderes).
- Zeitstempel je Notification: `SystemClock.elapsedRealtimeNanos()` beim Empfang.
- Umrechnung: `/ 32768.0 * 16` → g. Resultierende `aRes = √(ax² + ay² + az²)`.
- Rohachsen, keine Transformation (Kalibrierung kommt in Story 41).
- Das Zerlegen und Umrechnen ist reines Kotlin ohne Android-Abhängigkeit (testbar, später wiederverwendbar).

### Anzeige (einfach, nur Zahlen)
- Status: Getrennt / Verbinde … / Verbunden / Verbindung verloren (Grund) / Fehler (Grund).
- Knöpfe „Verbinden" und „Trennen".
- Live: ax, ay, az, aRes in g mit 2 Nachkommastellen.
- Statistik seit dem Verbinden: Dauer, Anzahl Messwerte, Rate in Hz (über die letzte Sekunde und über die
  ganze Verbindung), Abstand zwischen Messwerten in ms (kleinster, mittlerer, größter), Anzahl Lücken
  (Abstand > 3 × mittlerer Abstand), Anzahl verworfene Blöcke, Anzahl Verbindungsabbrüche seit App-Start.
- Anzeige höchstens 10-mal pro Sekunde aktualisieren. Keine Kurve (Story 42).
- Version unten klein: „Accelerate 0.1 (40)".

### Logging (`logcat`, Tag `Accelerate`)
- Verbindungsablauf mit Zeit: Bluetooth an/aus, Berechtigungen, Verbindungsaufbau, gefundene Services,
  CCCD-Ergebnis, Priorität, Abbruch mit Statuscode.
- Alle 10 s eine Statistikzeile, beim Trennen bzw. Abbruch eine Zusammenfassung. Festes, maschinenlesbares
  Format (z. B. `STATS key=value …`), damit Claude Code die Messung nachher aus `logcat` auswerten kann.
- Keine Zeile pro Messwert.

### Version
`versionCode = 40`, `versionName = "0.1 (40)"`.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Repo:** Stand `v38`, `git status` sauber? Wenn nicht: anhalten und berichten.
- **V2 Verbindungsweg:** Direkt über die Adresse (`getRemoteDevice` bzw. ab API 33 `getRemoteLeDevice` mit
  Adresstyp) oder gefilterter Scan? Welche Berechtigungen braucht der gewählte Weg auf Android 11 und 12+?
  Entscheidung mit Begründung; wie verhält sich der Weg, wenn der Sensor aus ist (Timeout, Meldung)?
- **V3 Lebenszyklus:** Wo lebt die Verbindung, damit Drehen sie nicht trennt und der Hintergrund sie sauber
  beendet? Welche zusätzlichen Bibliotheken (z. B. `lifecycle-viewmodel-compose`) braucht das, mit Version?
- **V4 Paket-Auswertung:** Plan für das Zerlegen in 20-Byte-Blöcke und die Zählung; Liste der Unit-Tests.
- **V5 Test ohne Sensor:** Der Sensor ist erst am Abend da. Was lässt sich vorher am S20 prüfen
  (Berechtigungsdialog, Bluetooth-aus-Meldung, „Sensor nicht gefunden" mit Timeout)?
- **V6 Auswertung:** Beschreibe das `STATS`-Format und wie du die Messung später aus `logcat` liest.

Vorab-Bericht nach `claude/story40_bericht_vorab.md` (im Plan-Modus ggf. in die Plan-Datei; dann nach Freigabe
nach `claude/` kopieren): Befunde V1–V6, Dateiliste, Abweichungen (D…), Annahmen (A…), offene Fragen.
**Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. Code laut Regeln, Unit-Tests für die Paket-Auswertung.
2. `gradlew test`, `assembleDebug`, `installDebug` aufs S20 (JDK wie in `CLAUDE.md`).
3. Ohne Sensor prüfen, was V5 ergeben hat; Ergebnis in den Bericht.
4. `CLAUDE.md` nur ergänzen, wenn sich an Build/Install etwas geändert hat.
5. Nicht committen. Bericht `claude/story40_bericht.md`.

## Abnahmetests (Manfred, mit Sensor)

0. **Vorher:** Desktop-App kurz mit dem Sensor messen (Sensor und Akku sind in Ordnung), dann Desktop-App
   schließen. Im Task-Manager darf kein `Wt901BleBridge.exe` mehr laufen – der Sensor nimmt nur eine Verbindung an.
1. **Erster Start:** Die App fragt nach der Bluetooth-Berechtigung. Ich lasse zu.
2. **Bluetooth aus:** Ich schalte Bluetooth am Handy aus und tippe „Verbinden". Die App sagt, dass Bluetooth aus
   ist, und bietet an, es einzuschalten.
3. **Sensor aus:** Sensor ausgeschaltet, „Verbinden". Nach einigen Sekunden steht da, dass der Sensor nicht
   gefunden wurde.
4. **Verbinden:** Sensor ein, „Verbinden". Innerhalb von etwa 10 Sekunden steht „Verbunden", die Zahlen laufen.
5. **Ruhetest:** Sensor liegt flach am Tisch. aRes zeigt etwa 1,00 g, eine Achse etwa ±1, die anderen etwa 0.
6. **Klopftest:** Ich klopfe auf den Tisch neben dem Sensor bzw. bewege ihn ruckartig. Die Werte springen sofort.
7. **Rate:** Ich notiere die angezeigte Rate in Hz.
8. **Drehen:** Handy quer und wieder hoch. Die Verbindung bleibt, die Zahlen laufen weiter.
9. **Dauertest:** 10 Minuten verbunden, Handy 1–2 m vom Sensor. Danach notiere ich Lücken, verworfene Blöcke,
   Abbrüche, dann „Trennen".
10. **Reichweite:** Sensor bleibt liegen, ich gehe mit dem Handy langsam weg (5 m, 10 m, 20 m, wenn möglich ins
    Freie oder in einen langen Gang). Ich notiere, ab wann Lücken kommen bzw. die Verbindung abreißt.
11. **Abbruch:** Während der Verbindung schalte ich den Sensor aus. Die App zeigt „Verbindung verloren". Sensor
    wieder ein, „Verbinden" – es läuft wieder.
12. **Hintergrund:** Während der Verbindung drücke ich die Home-Taste und gehe zurück in die App. Dort steht
    „Getrennt (App im Hintergrund)"; „Verbinden" funktioniert wieder.

Danach bitte ich Claude Code, die `STATS`-Zeilen aus `logcat` auszuwerten und nach `claude/story40_messung.md`
zu schreiben (Rate, Abstände, Lücken, Notification-Längen, verworfene Blöcke, Abbrüche je Test). Die Datei und
meine Notizen zu Test 7, 9 und 10 bringe ich in den Design-Chat.

## Out of Scope

- Befehle an den Sensor, Ändern der Rate (eigene spätere Entscheidung – betrifft auch Helis Desktop).
- Kalibrierung (Story 41), Kurve, Start/Stopp einer Messung, Zoom (Story 42), Speicherung.
- Automatisches Wiederverbinden, Hintergrundbetrieb, Foreground-Service.
- Sensorauswahl, Scan-Liste, mehrere Sensoren, BWT61CL.
- Tab A (kommt später als eigener kurzer Test), Helis Handy (vor Story 43).
- Eigenes Icon oder Theme, Einstellungsseite.
- Keine Änderungen an Desktop, Bridge oder globalen Einstellungen.

## Entscheidungen

- 12.11.2026: Keine Befehle an den Sensor in Story 40; eine höhere Rate ist eine spätere, eigene Entscheidung.
- 12.11.2026: Feste Sensoradresse als Konstante; es gibt nur einen Sensor. BWT61CL ist ausgeschieden.
- 12.11.2026: Kein automatisches Wiederverbinden, zumindest in der Prototypphase.
- 12.11.2026: Verzögerung wird über die Paketabstände und einen Klopftest beurteilt, nicht exakt gemessen.
- 12.11.2026: Test nur am S20; Helis Tablet (Android 8.1) wird nicht unterstützt.
