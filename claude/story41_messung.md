# Story 41 – Auswertung der Abnahmetests (CALIB-Log)

Stand 17.11.2026. Quelle: `logcat -s Accelerate` vom S20 nach Manfreds Abnahmetests (10:43–10:51 Uhr,
App-Prozess 28668). Danach eine eigene Prüfung um 10:52 (App neu gestartet, siehe Test 10).

## Zuordnung der Kalibrier-Läufe

Die Läufe sind in Log-Reihenfolge den Tests zugeordnet. Bei A und B ist die Zuordnung unsicher (siehe unten).

| Lauf | Zeit | Ergebnis | Kennzahlen | Test |
|---|---|---|---|---|
| A | 10:44:30 | Ablehnung `movement_weak` | Beginn 1,52 s, Fenster 3 Werte, waagrecht 0,021 g | 2 (Versuch) oder 9? |
| B | 10:44:42 | Ablehnung `movement_weak` | Beginn 1,01 s, Fenster 3, waagrecht 0,035 g | 2 (Versuch) oder 9? |
| C | 10:44:51 | **ok** | \|g\| 1,013, waagrecht 0,139 g, Fenster 4 | 2 flach |
| D | 10:46:40 | **ok** | waagrecht 0,371 g, Fenster 3 | 5 Abbremsen |
| E | 10:47:51 | **ok** | g = (−0,84; 0,15; 0,54), \|g\| 1,005, waagrecht 0,148 g | 6 schräg |
| F | 10:48:29 | Ablehnung `still_moved` | max. Abweichung 0,77 g | 7 Wackeln |
| G | 10:48:43 | Ablehnung `no_movement` | 50 Werte in der Bewegungsphase, kein Beginn | 8 keine Bewegung |
| – | 10:49:12 | Verbindung beendet (Hintergrund) | – | 10 „Zurück“ |
| – | 10:49:29 | `cleared stored_removed=true` | – | 11 Löschen |
| H | 10:49:51 | **ok** | waagrecht 0,118 g, Fenster 4 | 12 Vorbereitung |
| I | 10:50:16 | `abort reason=user` | nach 1,2 s | 12.1 Abbrechen |
| J | 10:50:28 | `abort reason=background` | nach 1,5 s, danach „Getrennt (App im Hintergrund)“ | 12.2 Home-Taste |

## Befunde je Test

- **2 Kalibrieren flach (C):** ✔ Schwerkraft 1,013 g. Z' = (−0,01; 0,04; 1,00): Der Sensor lag etwa 2° schief,
  das ist normal. Gespeichert (`saved ok=true`).
- **3 Ruhetest, 4 Achsentest:** stehen nicht im Log, nur auf dem Bildschirm. Ergebnis laut Manfred.
- **5 Abbremsen (D):** Kalibrierung angenommen, deutliches Anfahren (0,37 g im Fenster). Das Log zeigt nur das
  Anfahr-Fenster, nicht das Abstoppen. Dass ax danach positiv war, ist Manfreds Beobachtung am Bildschirm.
- **6 Schräg (E):** ✔ Sensor stark gekippt (etwa 57° gegen die Waagrechte), \|g\| 1,005 g. X' steht senkrecht
  auf Z' (Skalarprodukt ≈ 0,000). Die Richtung wurde also waagrecht bestimmt.
- **7 Wackeln (F):** ✔ abgelehnt mit 0,77 g Abweichung.
- **8 Keine Bewegung (G):** ✔ abgelehnt 5,04 s nach „Jetzt … anschieben“.
- **9 Nur senkrecht:** Nach Lauf G gibt es **keinen** weiteren Lauf mit `movement_weak`. Entweder wurde Test 9
  nicht gemacht, oder A/B waren Test 9 (dann in anderer Reihenfolge). **Bitte bestätigen.**
- **10 Merken:** „Zurück“ hat die Verbindung beendet. Der App-Prozess lief aber weiter (kein neues
  „App started“). Die Kalibrierung kam also aus dem Arbeitsspeicher, nicht vom Gerät gelesen. Deshalb eigene
  Prüfung um 10:52:
  - App beendet (`force-stop`) und neu gestartet
  - Log: `App started` und `CALIB load ok …` mit genau den Werten von Lauf H
  - Bildschirm: „Kalibriert am 17.11. um 10:49 (Schwerkraft 1,01 g)“, „Kalibrierung löschen“ aktiv
  - **Speichern und Laden funktionieren.** ✔
- **11 Löschen:** ✔ `stored_removed=true`. Der nächste Lauf H startet mit `previous=none`.
- **12 Abbruch:** ✔ „Abbrechen“ → `abort reason=user`, Home-Taste → `abort reason=background`. Danach weder
  `result` noch `saved`, die Kalibrierung von H blieb (beim Neustart 10:52 geladen). Der optionale Test
  „Trennen“ wurde nicht gemacht.

## Kennzahlen über alle Läufe

- **Stillphase** (bei 10 Hz): 29–30 Werte, Datenzeit 2,82–2,94 s, weit über 1,5 s. Vorlauf: 19–20 verworfene
  Werte, wie erwartet.
- **Ruhe-Abweichung bei ruhigem Sensor:** 0,0006–0,03 g. Die Schwelle 0,1 g hat genug Abstand, auch für die
  Lauf-Variante mit 0,03 g (H).
- **Schwerkraft:** flach 1,013–1,014 g, schräg 1,005 g. Der Sensor misst also etwa 1 % zu hoch. Für die
  Kalibrierung ist das egal, weil \|g\| auf der Hochachse abgezogen wird.
- **Reaktionszeit** bis zum Bewegungsbeginn: 0,9–1,5 s nach „Jetzt … anschieben“. 5 s Zeit reichen gut.
- **Fenster** 0,3 s: 3–4 Werte, wie im Plan erwartet.
- **Stärke des Anschiebens** (waagrechtes Mittel im Fenster):
  - angenommen: 0,118 / 0,139 / 0,148 / 0,371 g
  - abgelehnt: 0,021 / 0,035 g
  - Drei der vier erfolgreichen Läufe lagen nur knapp über der Schwelle 0,1 g. „Zügig“ anschieben ist also wirklich
    nötig. Ein normales, eher sanftes Schieben auf dem Tisch reicht knapp.
- **Verbindung:** 9,93 Hz, keine Lücken, keine verworfenen Blöcke. Die Statistik aus Story 40 ist unverändert.

## Rückmeldung Manfred (17.11.2026)

- Test 3 ok, Test 5 ok, Test 9 ok.
- Test 4 unsicher → Analyse im Claude-Chat, Angaben dazu in `claude/story41_bericht.md`, Abschnitt „Ergebnis der
  Abnahmetests“.
- Test 9: Im Log sind nur A/B (vor Test 2) als `movement_weak` zu finden; nach Test 8 gibt es keinen weiteren Lauf.
- Hinweis: Die Anschiebe-Stärke liegt oft nahe an 0,1 g. Falls im Training oft „Bewegung zu schwach“ kommt,
  könnte man die Schwelle für das Fenster-Mittel senken. Das wäre eine neue Entscheidung, jetzt keine Änderung.

Nicht committet.
