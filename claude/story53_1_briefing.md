# Story 53 – Briefing 1: Messung Bandbreite (Register 0x1F) bei Sprüngen

Stand 26.11.2026 · Epic „Reaktivsprung“ · Android-Repo · **nur Messung, kein Feature**

## Ziel

Klären, ob das Bandbreiten-Register 0x1F des WT901BLE die Messung von Sprüngen verfälscht, und welche Einstellung
für das spätere Profil „Reaktivsprung“ (Story 53) taugt. Dafür einen **Mess-Build auf einem eigenen Branch** bauen,
mit dem Manfred zu Hause am S20 mit verschiedenen Bandbreiten misst. main bleibt unberührt.

## Fachliche Ausgangslage

- Anforderung (Heli, 26.11.2026): Niedersprung aus etwa 30 cm, danach möglichst reaktiver Hochsprung aus den
  Fußgelenken mit möglichst kurzer Bodenkontaktzeit. Live je Sprung **Kontaktzeit und Flugzeit**, möglichst die Höhe.
  Sensor oberhalb des Sprunggelenks. Ein Satz = mehrere Wiederholungen, dazwischen etwa 30 s Pause.
- Entscheidend sind die **Zeitpunkte** von Landung und Absprung. Ein Fehler von 20 ms entspricht bei 0,2 s
  Kontaktzeit 10 % und bei 0,5 s Flugzeit etwa 2,5 cm Höhe.
- Story 47 (Version 52): Rate 200 Hz über Register `0x03` = `0x0B`; Bandbreite `0x1F` gelesen = `0x04`; die nicht
  gespeicherte Rate gilt bis zum Ausschalten des Sensors. Der CSV-Kopf enthält „Bandbreite (Register 0x1F)“.
- Auswertung der Sprungmessung vom 23.11.2026 (Version 53, 200 Hz, `0x04`): Spitzen bis 10,9 g; Anstiege von 3,7 auf
  5,8 g innerhalb einer Abtastung (5 ms); trotzdem liegen nur etwa 1 % der Signalenergie über 40 Hz. Ob 0x04 filtert
  und wie stark, ist aus diesen Daten nicht zu entscheiden → messen.

## Verifikationen vor dem Coding (Plan-Modus, Antwort in `claude/story53_2_plan.md`)

- **V1** Wo und wann schreibt bzw. liest die App 0x1F heute? Wird es geschrieben oder nur gelesen? Woher kommt der
  Wert im CSV-Kopf (gelesener Registerwert oder Konstante)?
- **V2** Werte-Tabelle für 0x1F aus der WitMotion-Dokumentation (Handbücher, wie in Story 47): Code → Bandbreite in Hz.
  Hinweise des Herstellers zum Zusammenhang Bandbreite/Abtastrate (doppelte Werte?) zitieren.
- **V3** Schreibweg wie bei der Rate in Story 47: ohne Unlock? ohne Speichern? Bestätigen, dass **nicht** gespeichert
  wird. Der Sensor hat **keinen Ausschalter** (Manfred, 26.11.2026): Wie kommt er nachweislich wieder auf den
  bisherigen Wert? Zurückschreiben von `0x04` mit Rücklesen, oder laut Handbuch ein Neustart-Befehl, der nicht
  gespeicherte Einstellungen verwirft? Schreibt die main-Version 0x1F beim Verbinden selbst (dann stellt sie den
  Wert ohnehin wieder her)?
- **V4** Wie lange darf eine Messung höchstens dauern (Grenze in der App)? Ein Satz mit 3 Sprüngen und 30 s Pausen
  dauert etwa 1,5 min (200 Hz ≈ 18 000 Werte). Reicht das? Hält `last_measurement.bin` das aus?
- **V5** In welchen Profilen lässt sich eine Messung als CSV teilen bzw. holen? Welches Profil eignet sich für die
  Messung (Vorschlag: Rohwerte oder Default, Auswertung ohnehin aus den Rohwerten)?

## Umsetzung (nur auf dem Branch `mess-0x1f`)

1. Manfred legt den Branch an, bevor Claude Code ändert: `git switch -c mess-0x1f`.
2. **Auswahl der Bandbreite** (TEMP, nur für diese Messung): in der rechten Spalte des gewählten Profils eine einfache
   Auswahl der 0x1F-Codes laut V2 (mindestens `0x00` und `0x04`). Die App schreibt den Wert beim Verbinden und
   bei jeder Änderung an den Sensor, **ohne Speichern**, liest ihn zurück und zeigt den gelesenen Wert an.
   Optik zweitrangig, kein Eintrag in der Designrichtlinie.
3. Der **CSV-Kopf** enthält den beim Start der Messung **zurückgelesenen** Wert von 0x1F (falls heute nicht so).
4. Rate 200 Hz wie bisher wählbar. Sonst nichts ändern.
5. Unit-Tests grün, Dev-Build auf dem S20 (`-s RF8NA2TFH2Y`) installieren, Funktion per Screenshot prüfen.
6. Manfred committet auf dem Branch: `git add .`, `git commit -m "mess: 0x1F-Auswahl (TEMP)"`, danach `git switch main`.
   Kein Tag, keine neue Versionsnummer. Der Branch bleibt bis zum Abschluss von Story 53 und wird dann gelöscht.
   Die Story-Dateien unter `claude/` gehören nicht in den Branch-Commit (sie gehen später mit Story 53 auf main).

## Messprogramm (Manfred, zu Hause, S20, 200 Hz)

Sensor oberhalb des Sprunggelenks wie im Training, für alle Messungen gleich montiert. Je Bandbreite
(`0x04` = heute, `0x00` = breiteste) eine eigene Messung je Zeile. Zwischenstufen werden nicht gemessen: Ein
schmalerer Filter lässt sich aus den `0x00`-Daten nachträglich nachrechnen, umgekehrt nicht.

| Nr. | Was | Dauer |
|---|---|---|
| M1 | Ruhe: Sensor liegt am Tisch, nicht berühren | 10 s |
| M2 | Klopfen: 5× kurz mit dem Fingerknöchel auf den liegenden Sensor, etwa 1 s Abstand | 10 s |
| M3 | Satz: 3× Niedersprung aus etwa 30 cm mit reaktivem Hochsprung, dazwischen etwa 30 s ruhig stehen | ≈ 1,5 min |

- Zum Abgleich mit Video (optional, empfohlen bei `0x00`): einen Sprung mit dem S24 in Zeitlupe seitlich filmen;
  vor dem Sprung einmal kräftig auf den Sensor klopfen (Marke in Video und Kurve).
- Nach der letzten Messung den Sensor auf den bisherigen Wert zurückstellen (Weg laut V3, Rücklesen zeigt `0x04`)
  und am S20 wieder die main-Version installieren.

## Daten

- Claude Code holt die CSVs vom S20 nach `claude\daten\` (erlaubt seit Version 56) und trägt sie in
  `claude\daten\messprotokoll.md` ein (Datei → Nr., Bandbreite, Bemerkung von Manfred).
- Bericht `claude/story53_<n>_bericht.md`: Liste der Dateien mit Kopfdaten (Rate gemessen, Werte, 0x1F gelesen),
  Auffälligkeiten (doppelte Werte, Lücken). **Keine fachliche Auswertung** – die macht der Design-Chat.

## Abnahme (Manfred, am S20)

1. Die App zeigt die Bandbreiten-Auswahl; nach dem Wechsel steht der neue Wert als gelesener Wert da.
2. Eine kurze Messung mit `0x00` zeigt im CSV-Kopf „Bandbreite (Register 0x1F);0x00“.
3. Nach dem Zurückstellen (Weg laut V3) zeigt die main-Version im CSV-Kopf wieder `0x04`.

## Out of Scope

Kein Profil „Reaktivsprung“, keine Erkennung von Sprüngen, keine Kontakt- oder Flugzeit, kein Speichern im Sensor,
keine Änderung auf main, keine neue Versionsnummer, keine Designrichtlinie.
