# Story 40 – [A] Sensor verbinden – Messung

Abnahmetests am 16.11.2026, 15:55–16:32, Galaxy S20 FE (Android 13), Version 0.1 (40), Sensor `E3:17:5F:C3:71:CA`.
Quelle: `logcat -s Accelerate`, in vier Teilen ausgelesen (nach Test 6, 9, 12 und 3). Der Log-Speicher hat beim
letzten Auslesen erst ab 16:12 gereicht; die früheren Teile waren schon gesichert, es fehlt also nichts.
Die Rohlogs liegen nur im Scratch-Ordner, nicht im Repo.

Alle Tests liefen in einem App-Prozess (`pid 2351`). Die Verbindungsnummern `CONN 1–7` sind deshalb eindeutig.

## Zuordnung Test → Verbindung

| Test | Verbindung | Ergebnis |
|---|---|---|
| 1 Erster Start | – | Berechtigungen fehlten beim Start, erteilt (`granted=true`). ✔ |
| 2 Bluetooth aus | – | „Fehler (Bluetooth ist aus)“, Einschalten zugelassen, „Getrennt (Bluetooth eingeschaltet …)“. ✔ |
| 3 Sensor nicht gefunden | 6, 7 | Am Schluss nachgeholt, siehe unten. ✔ |
| 4 Verbinden | 1 | Gefunden nach 0,4 s (RSSI −52), „Verbunden“ nach 2,2 s. Kein Status 133. ✔ |
| 5 Ruhetest, 6 Klopftest | 1 | Nur am Bildschirm geprüft (Werte stehen nicht im Log). ✔ laut Manfred |
| 7 Rate | 1 | 9,93 Hz im Mittel. ✔ |
| 8 Drehen | 1 | Vier Neuaufbauten des Bildschirms (16:08:50–16:09:24), Verbindung und Dauer liefen durch. ✔ |
| 9 Dauertest | 2 | 401 s (6,7 min statt 10 min), fehlerfrei. ✔ |
| 10 Reichweite | 3 (erster Teil) | Bis ca. 12 m, anderes Stockwerk, Holzzwischendecke: Verbindung hielt, 0 Lücken (auch am Bildschirm). ✔ |
| 11 Abbruch | 3 (Ende), 4 | Sensor in Blechdose und Geschirrspüler → „Verbindung verloren (Status 0)“, Abbrüche +1. Wiederverbinden ✔ |
| 12 Hintergrund | 4, 5 | Home-Taste → „Getrennt (App im Hintergrund)“, danach „Verbinden“ wieder ✔ |

Test 3 und 11 konnten nicht wie in der Anleitung gemacht werden, weil sich der Sensor nicht ausschalten lässt (er
geht erst nach einer Zeit in den Ruhezustand). Stattdessen: Sensor in Blechdose bzw. Geschirrspüler.

## Werte je Verbindung (`summary`-Zeile)

| Conn | Test | Dauer | Messwerte | Rate Ø | Abstand min / Ø / max | Längste Zeit ohne Wert | Lücken | Verworfen | Ende | Aufbau |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 4–8 | 296,6 s | 2945 | 9,93 Hz | 29,9 / 100,7 / 153,5 ms | 153 ms | 0 | 0 | Trennen | 2221 ms |
| 2 | 9 | 401,3 s | 3985 | 9,93 Hz | 27,4 / 100,7 / 154,3 ms | 154 ms | 0 | 0 | Trennen | 4928 ms |
| 3 | 10, 11 | 225,6 s | 2200 | 9,93 Hz | 0,2 / 100,7 / 242,3 ms | 4030 ms | 0 | 0 | verloren, Status 0 | 1976 ms |
| 4 | 12 | 39,2 s | 389 | 9,94 Hz | 46,0 / 100,6 / 135,8 ms | 135 ms | 0 | 0 | Hintergrund | 2341 ms |
| 5 | 12 | 231,5 s | 2299 | 9,93 Hz | 27,4 / 100,7 / 179,0 ms | 179 ms | 0 | 0 | Trennen | 1928 ms |
| 6 | 3 (1. Versuch) | 5,3 s | 51 | 9,87 Hz | 0,3 / 101,3 / 180,1 ms | 199 ms | 0 | 0 | Trennen | 2143 ms |
| 7 | 3 | – | – | – | – | – | – | – | Sensor nicht gefunden nach 10,0 s | – |

Für alle Verbindungen gilt:
- **Notifications:** Jede Notification hat 20 Byte und enthält genau einen Messwert (`notif_len=20:n`,
  `notifs = samples`).
- **Verworfene Blöcke:** 0 (keine unvollständigen, keine mit falschem Kopf, keine anderen Pakettypen).
- **Verbindungsabbrüche:** insgesamt 1 seit App-Start (Test 11).
- **Priorität „hoch“:** jedes Mal angenommen.

Gefundene Dienste (alle Verbindungen gleich): `ffe5` mit `ffe9` (schreiben) und `ffe4` (notify). Die Adresse aus
der Desktop-Konfiguration wird direkt gefunden; die Suche dauert 0,1–1,1 s.

## Beobachtungen

1. **Rate:** Die Rate ist über alle Verbindungen sehr stabil bei 9,93 Hz. Daraus folgt ein Abstand von 100,7 ms
   statt 100 ms; der Sensor-Takt liegt also etwa 0,7 % unter 10 Hz. In der letzten Sekunde zeigt die App 9, 10
   oder 11, je nachdem, wie die Werte in das Sekundenfenster fallen.
2. **Abstände bei guter Verbindung:** zwischen 27 und 154 ms, keine Lücken. Ein einzelner Wert kommt also bis zu
   etwa 50 ms zu früh oder zu spät; im Mittel stimmt der Takt.
3. **Reichweite (Test 10):** Ab etwa 16:18:40, beim Weggehen, kamen die Werte in Schüben: Abstand min. 0,3 ms und
   max. 211 ms. Das Handy hat Werte gesammelt und gebündelt geliefert. Es ging kein einziger Wert verloren.
4. **Abbruch (Test 11):** Nach 4,0 s ohne Messwert meldete Android den Verlust, mit **Status 0** („ohne Fehler
   beendet“) statt z. B. 8 („Zeitüberschreitung“). Am Bildschirm steht deshalb nur „Verbindung verloren
   (Status 0)“, ohne Erklärung.
5. **Test 3, erster Versuch (Conn 6):** Das Handy hat den Sensor trotz Abschirmung noch gefunden (RSSI −99, sehr
   schwach) und sich verbunden. Erst beim zweiten Versuch (Conn 7) kam nach 10,0 s „Fehler (Sensor nicht gefunden
   – …)“.
6. **Log-Text „App started“:** Die Zeile erscheint bei jedem Neuaufbau des Bildschirms (Drehen), nicht nur beim
   echten Start der App. Einen echten Neustart erkennt man an der neuen Prozessnummer.

## Offene Punkte für den Design-Chat

- Punkt 4: Soll „Status 0“ bei einem Verbindungsverlust einen erklärenden Text bekommen?
- Punkt 6: Soll der Log-Text korrigiert werden (z. B. Start nur einmal je Prozess loggen)?
- Punkt 3: Spielen die Schübe bei großer Entfernung für spätere Stories eine Rolle (Zeitstempel je Messwert)?
- Der Dauertest lief 6,7 statt 10 Minuten. Ohne jede Lücke über insgesamt etwa 15 Minuten Verbindung (Conn 1, 2, 5)
  halte ich das für ausreichend. Entscheidung bei Manfred.
