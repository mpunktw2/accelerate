# Story 48 – [A] Wiederholversuch bei Bluetooth-Fehler 133 – Briefing

Stand 17.11.2026. Wird vor Story 43 (Auslieferung an Heli) umgesetzt. Kein Referenzauszug nötig (nur Android).

## Ziel

Scheitert der Verbindungsaufbau mit dem allgemeinen Android-Fehler 133 (`GATT_ERROR`), versucht die App es nach
kurzer Pause **einmal** automatisch erneut, bevor sie den Fehler anzeigt. Heli soll am Platz nicht mehrfach
„Verbinden" tippen müssen.

## Ausgangslage

- Am 17.11.2026 trat Status 133 dreimal auf (Bericht Story 42, Abschnitt „Abnahme Nachtrag"):
  - N1-4: „Start" direkt nach „Trennen" → 133, zweiter Versuch (von Hand) ok.
  - N2-1: nach Einschalten von Bluetooth `CONN 1` etwa 1 s nach „BT state ON" → 133, `CONN 2` rund 9 s später
    → wieder 133, erst `CONN 3` (14:18:47) erfolgreich.
- Bisher: kein automatischer Wiederholversuch (Entscheidung Story 40), Fehler wird mit Nummer angezeigt.
- Es gibt **einen** Sensor, die Verbindung entsteht über Scan → `connectGatt` (Story 40).

## Regeln

- Nur bei **Status 133 während des Verbindungsaufbaus** (vor „Verbunden"). Nicht bei anderen Statuscodes, nicht
  bei „Sensor nicht gefunden", nicht bei Verbindungsverlust nach „Verbunden".
- **Genau ein** automatischer Wiederholversuch je Verbindungsauslösung (automatisch, „Verbinden", „Start").
  Scheitert er, Fehler wie bisher, Text ergänzt um „(nach 2 Versuchen)".
- Vor dem Wiederholversuch das alte GATT sauber schließen, dann eine Pause (Konstante). Ob der zweite Versuch
  nur `connectGatt` wiederholt oder den ganzen Ablauf mit Scan, entscheidet Claude Code in V2 mit Begründung.
- Status während der Pause bzw. des zweiten Versuchs: „Verbinde … (zweiter Versuch)".
- „Trennen", App in den Hintergrund oder Bluetooth aus während der Pause → kein Wiederholversuch, Verhalten wie
  bisher bei diesen Ereignissen.
- Ein laufender „Start" (Messung beginnt nach dem Verbinden) bleibt erhalten, wenn der zweite Versuch gelingt.
- Prüfen (V3), ob zusätzlich eine kurze Wartezeit nach „Bluetooth eingeschaltet" vor dem ersten Versuch sinnvoll
  ist, weil zwei der drei Fälle kurz nach dem Einschalten auftraten. Wenn ja: als Konstante, mit Begründung.
- Konstanten in Sekunden, `const val`. Logik möglichst als reines Kotlin mit Unit-Tests.
- Logging: `CONN n retry reason=133 delay_s=…`, `CONN n retry result=ok|failed status=…`, ggf.
  `CONN n bt_on settle delay_s=…`.
- Version: `versionCode = 48`, `versionName = "0.1 (48)"`.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Repo:** Stand `v42`, `git status` sauber.
- **V2 Ablauf:** Wo genau kommt 133 an (Verbindungszustand, Service-Suche, CCCD)? Was wird wiederholt (nur
  `connectGatt` oder mit Scan)? Pause wie lang? Begründung, gern mit Quellen zum bekannten Android-Verhalten.
- **V3 Bluetooth eingeschaltet:** Aus den Logs der beiden Fälle nach „BT state ON": Abstand bis zum Versuch.
  Vorschlag für eine Wartezeit nach dem Einschalten, oder Begründung, warum nicht nötig.
- **V4 Abbruchwege:** Zusammenspiel mit „Trennen" (Merker von Hand), Hintergrund, Bluetooth aus, laufendem „Start".
- **V5 Tests:** Liste der Unit-Tests (z. B. Retry-Entscheidung: 133 → ja, einmal; anderer Status → nein; zweiter
  133 → Fehler; Abbruch während Pause → kein Retry).

Plan als nächste Datei (`claude/story48_2_plan.md`). **Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. Code und Unit-Tests, bestehende 77 Tests bleiben grün.
2. `gradlew test`, `installDebug` aufs S20.
3. Ohne Tippen prüfen, was geht (automatisches Verbinden beim Start unverändert).
4. Nicht committen. Bericht als nächste Datei, Auswertungen als Abschnitte darin.

## Abnahmetests (Manfred, mit Sensor)

1. **Bluetooth aus/ein:** Bluetooth ausschalten, „Verbinden", im Systemdialog „Zulassen". 5-mal wiederholen.
   Erwartet: Die App verbindet sich jedes Mal ohne weiteres Tippen; wenn ein zweiter Versuch nötig war, war kurz
   „(zweiter Versuch)" zu sehen.
2. **Trennen und gleich Start:** „Trennen", sofort „Start". 5-mal wiederholen. Erwartet: Messung beginnt jedes
   Mal ohne weiteres Tippen.
3. **Normal verbinden:** App öffnen → verbindet wie bisher, ohne Verzögerung.
4. **Sensor nicht da:** Sensor im Geschirrspüler, „Verbinden" → nach 10 s „Sensor nicht gefunden", **kein**
   zweiter Versuch.
5. **Abbruch während des zweiten Versuchs:** schwer gezielt auslösbar – nur falls es sich ergibt: „Trennen"
   während „(zweiter Versuch)" → bleibt getrennt.

Danach Handy anstecken; Claude Code wertet die `CONN`-Zeilen aus (wie oft 133, wie oft der zweite Versuch
geholfen hat) und schreibt das als Abschnitt in den Bericht.

## Out of Scope

- Mehr als ein Wiederholversuch, Wiederholen bei anderen Fehlern, automatisches Wiederverbinden nach
  Verbindungsverlust.
- Änderungen an Messung, Kalibrierung, Anzeige.

## Entscheidungen

- 17.11.2026: Story 48 vor Story 43. Genau ein automatischer Wiederholversuch bei Status 133 im
  Verbindungsaufbau.
