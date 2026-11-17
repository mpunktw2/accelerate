# Story 42 – [A] Beschleunigungsverlauf Start bis Stopp – Briefing

Stand 17.11.2026. Etappe 0.1 (Stories 38–43). Grundlage: `claude/story42_1_referenz.md` (Desktop).

## Ziel

Mit Start und Stopp wird eine Bewegung aufgezeichnet. Der Verlauf von ax, ay, az und aRes (kalibriert, wie in
Story 41) wird live im Querformat gezeichnet. Nach Stopp bleibt die Kurve stehen und lässt sich in der Zeit
zoomen und verschieben. Es wird nichts gespeichert; ein neuer Start verwirft die alte Kurve. Dazu verbindet sich
die App automatisch mit dem Sensor, sobald sie sichtbar wird.

## Fachliche Ausgangslage

- Desktop (Referenzauszug): Kurven live und ungeglättet, Farben ax rot, ay grün, az blau, aRes schwarz,
  Häkchen statt Legende, beim Start nur aRes sichtbar. x live 0–5 s, wächst auf max(bisher, t + 1 s);
  y automatisch mit 10 % Rand und mindestens 2 g Bereich. Kein Zoom, keine Höchstdauer. Zeit = Empfangszeit.
  Schwächen: Zeichenaufwand wächst quadratisch, Zeit aus Empfangszeit.
- Story 40: Rate stabil 9,93 Hz, jede Notification = ein Messwert, keine Verluste; Empfangszeiten schwanken
  ±50 ms, bei großer Entfernung gebündelt.
- Story 41: Anzeige ax/ay/az/aRes umgerechnet ohne Schwerkraft, sofern kalibriert; sonst Rohwerte.
- Glättung und Spitzenerkennung des Desktops sind **nicht** Teil dieser Story.

## Regeln

### Bildschirm
- App **fest im Querformat**. Das Diagramm nimmt fast den ganzen Platz ein.
- Schmale Leiste mit: Verbindungsstatus, Kalibrierstatus, Knöpfe **Start/Stopp**, **Verbinden/Trennen**,
  **Kalibrieren**, **Kalibrierung löschen**, Häkchen **ax, ay, az, aRes** (Text in der Kurvenfarbe, ersetzt die
  Legende), Knopf **Details**.
- **Details** blendet die Diagnose aus Story 40 ein (Rate, Abstände, Lücken, verworfene Blöcke, Abbrüche,
  „Letzter Messwert vor …") und die aktuellen Zahlenwerte ax/ay/az/aRes. Standard: ausgeblendet.
- Der Kalibrier-Ablauf aus Story 41 (Schritt-Texte, Countdown, Meldungen) muss gut lesbar bleiben (z. B. als
  Einblendung über dem Diagramm). Ablauf und Logik der Kalibrierung bleiben unverändert.
- Häkchen-Zustand wird gemerkt und beim nächsten Start der App wiederhergestellt; beim allerersten Start nur aRes.
- Version klein in einer Ecke: „Accelerate 0.1 (42)".

### Automatisch verbinden (aus Story 41 hierher verschoben)
- Wird die App sichtbar (Start oder Rückkehr aus dem Hintergrund) und besteht keine Verbindung, verbindet sie
  sich von selbst.
- Sensor nicht gefunden: Meldung, **kein** automatischer Wiederholversuch. Neuer Versuch mit „Verbinden",
  „Start" oder beim nächsten Sichtbarwerden.
- Nach „Trennen" durch den Nutzer kein automatisches Verbinden, bis die App das nächste Mal sichtbar wird.
- Bluetooth aus: nur Statushinweis, keine Systemabfrage; die kommt erst bei „Verbinden" bzw. „Start".
- Fehlende Berechtigung: wie bisher.
- Log `CONN n auto` bzw. Grund, warum nicht automatisch verbunden wird.

### Messung
- **Start:** Ist keine Verbindung da, verbindet die App zuerst (wie „Verbinden") und beginnt die Messung, sobald
  verbunden. Scheitert das: Meldung, keine Messung.
- Start verwirft die vorige Kurve. Es wird die aktuelle Kalibrierung verwendet (oder Rohwerte, wenn keine).
- Während der Messung: „Kalibrieren" und „Kalibrierung löschen" gesperrt; „Start" wird zu „Stopp".
- **Keine Höchstdauer** (Entscheidung 17.11.2026). Die Messung läuft, bis „Stopp" getippt wird.
- **Stopp:** Kurve bleibt stehen.
- **Ende ohne Stopp:** Verbindung verloren, Bluetooth aus, App in den Hintergrund → Messung endet mit Meldung
  und Grund, die bisherige Kurve bleibt stehen (solange die App läuft).
- Leere Messung (kein Messwert): Meldung „Keine Messwerte empfangen", keine Kurve.
- Nichts wird gespeichert (weder Kurve noch Messwerte).

### Zeitachse
- t = 0 beim **ersten Messwert** nach Start.
- Zeit eines Messwerts **aus der laufenden Nummer und der Rate**, nicht aus der Empfangszeit: t_i = i / f.
  f = gemessene Rate dieser Messung (aus den Empfangszeiten über die ganze Messung, live laufend aktualisiert);
  nach Stopp mit der endgültigen Rate neu berechnet. Begründung: Story 40 – keine Verluste, aber Empfangszeiten
  schwanken und kommen gebündelt.
- Prüfgröße im Log: größte Abweichung zwischen Index-Zeit und Empfangszeit (ms), damit Verluste oder Drift
  auffallen.

### Achsen und Skalierung
- x live: 0 bis 5 s, wächst auf max(bisher, t + 1 s) (wie Desktop).
- y live: automatisch, **nur vergrößern, nie verkleinern**, über alle **sichtbaren** Kurven, 10 % Rand,
  mindestens 2 g Bereich (symmetrisch erweitert). Beim Ein-/Ausblenden einer Kurve neu bestimmen.
- Nach Stopp: x zeigt die ganze Messung; **y wird fixiert** (Bereich wie am Ende der Messung über die sichtbaren
  Kurven). Zoom und Verschieben **nur in der Zeit** (zwei Finger zoomen, ein Finger verschieben), Doppeltippen
  zeigt wieder alles. Ein-/Ausblenden einer Kurve nach Stopp bestimmt y einmal neu und fixiert wieder.
- Achsenbeschriftung: x „t [s]", y „a [g]", mit Gitterlinien und Zahlen.
- Nur Linien, keine Punkte. Ungeglättet.

### Zeichnen
- Aufwand pro Bild darf nicht mit der Messdauer quadratisch wachsen; bei langen Messungen dürfen Punkte zum
  Zeichnen ausgedünnt werden (die Daten selbst nicht). Flüssig auch nach mehreren Minuten.
- Ob eigene Zeichnung (Compose `Canvas`) oder Bibliothek: Entscheidung von Claude Code in V2 mit Begründung
  (KISS, möglichst keine schwere Abhängigkeit).

### Logging
- `MEAS start conn=n calibrated=yes|no`, `MEAS stop reason=user|lost|bt_off|background n=… dur_s=… rate_hz=…
  max_index_vs_arrival_ms=…`.

### Version
`versionCode = 42`, `versionName = "0.1 (42)"`.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Repo:** Stand `v41`, `git status` sauber.
- **V2 Diagramm:** eigene Zeichnung oder Bibliothek (welche, Version, Größe, Lizenz)? Wie werden Zoom/Verschieben
  nur in x umgesetzt, wie die Ausdünnung beim Zeichnen?
- **V3 Zeitachse:** Wie wird f laufend und am Ende bestimmt; wie werden t_i neu berechnet; was passiert bei sehr
  kurzen Messungen (weniger als 2 Werte)?
- **V4 Automatisch verbinden:** Wo im Lebenszyklus (Sichtbarwerden vs. Drehen – Drehen entfällt durch festes
  Querformat), Zusammenspiel mit „Trennen", Bluetooth aus, Berechtigungen.
- **V5 Layout:** Skizze der Leiste und der Details-Ansicht; wie bleibt der Kalibrier-Ablauf lesbar?
- **V6 Tests:** Unit-Tests für reine Logik (Zeitachse, y-Skalierung nur vergrößern / fixieren, Ausdünnung,
  Zoom-Grenzen); Liste.

Plan nach `claude/story42_3_plan.md`. **Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. Code und Unit-Tests. Bestehende Tests bleiben grün.
2. `gradlew test`, `installDebug` aufs S20.
3. Ohne Bewegung am Gerät prüfen, was geht (Querformat, Leiste, Details, Auto-Verbinden, Start/Stopp mit
   ruhendem Sensor).
4. Für Abnahmetest 8 (Falltest) **vorübergehend** die `SAMPLE`-Logzeile je Messwert aus Story 41 wieder einbauen
   (TEMP markiert, vor dem Commit entfernen) und die Index-Zeit mitloggen.
5. Nicht committen. Bericht als nächste Datei (`claude/story42_<n>_bericht.md`) mit Anleitung für die
   Abnahmetests.

## Abnahmetests (Manfred, mit Sensor)

1. **Automatisch verbinden:** App öffnen → verbindet sich ohne Tippen. Home-Taste, zurück → verbindet sich wieder.
   „Trennen" → bleibt getrennt; App kurz verlassen und zurück → verbindet wieder.
2. **Sensor nicht da / Bluetooth aus:** Sensor aus Reichweite bzw. Bluetooth aus → einmal Meldung, kein
   ständiges Neuversuchen; bei Bluetooth aus keine Systemabfrage, erst bei „Verbinden".
3. **Kurve live:** Flach kalibrieren, „Start", Sensor bewegen → aRes-Kurve läuft live mit, Zeitachse wächst.
   Häkchen ax/ay/az zuschalten → Kurven in rot/grün/blau erscheinen.
4. **Ruhe:** Sensor liegt still während der Messung → alle Kurven nahe 0.
5. **Stopp und Zoom:** „Stopp" → Kurve bleibt. Mit zwei Fingern in der Zeit zoomen, mit einem Finger verschieben;
   y bleibt dabei fest. Doppeltippen → alles.
6. **Neuer Start:** „Start" → alte Kurve weg, neue beginnt.
7. **Merken:** Häkchen z. B. aRes + ax setzen, App schließen und neu öffnen → dieselben Häkchen.
8. **Falltest (Gegenprobe):** Sensor flach kalibrieren. Fallhöhe messen (z. B. Tischkante ca. 75 cm), Kissen auf
   den Boden. „Start", Sensor fallen lassen, „Stopp". Erwartet: während des Falls az ≈ −1 g und aRes ≈ 1 g
   (im freien Fall misst der Sensor ≈ 0, nach Abzug der Schwerkraft bleibt −1 g), Dauer ≈ √(2·h / 9,81) s
   (bei 0,75 m ≈ 0,39 s, also etwa 4 Messwerte), danach der Aufprall. Dreimal wiederholen.
   Danach dieselbe Prüfung mit dem Desktop (dort ebenfalls flach kalibrieren) und Form/Werte/Dauer vergleichen.
   Claude Code wertet die `SAMPLE`-Zeilen aus (Dauer der Phase um −1 g, Mittelwert, Index-Zeit vs. Empfangszeit).
9. **Längere Messung:** 2 Minuten messen, dabei ab und zu bewegen → Kurve bleibt flüssig, nichts ruckelt.
10. **Abbruch:** Während einer Messung Home-Taste → Messung endet mit Meldung, Kurve bleibt (nach Rückkehr
    sichtbar, sofern die App nicht beendet wurde); Verbindung wird automatisch wieder aufgebaut.
11. **Gesperrt:** Während der Messung sind „Kalibrieren" und „Kalibrierung löschen" grau.
12. **Details:** „Details" zeigt Rate, Lücken usw. und die Zahlenwerte; nochmal tippen blendet aus.

## Out of Scope

- Speichern von Messungen, Athlet/Übung/Serie, Vergleich, Glättung, Spitzenerkennung.
- Höchstdauer der Messung (bei der Speicherung neu bewerten).
- Zoom in y, freie Achsen-Einstellungen.
- Hochformat.
- Änderungen an Kalibrier-Logik, Verbindungs-Logik (außer automatischem Verbinden), Desktop.

## Entscheidungen

- 17.11.2026: Sichtbare Kurven beim Start = Einstellung vom letzten Mal; beim ersten Mal nur aRes.
- 17.11.2026: Keine Höchstdauer; beim späteren Speichern neu bewerten.
- 17.11.2026: Querformat, Diagramm groß, schmale Leiste, Diagnose hinter „Details".
- 17.11.2026: y live automatisch (nur vergrößern), nach Stopp fixiert; Zoom/Verschieben nur in der Zeit.
- 17.11.2026: Zeitachse aus laufender Nummer und gemessener Rate (Erkenntnis Story 40).
- 17.11.2026: Automatisches Verbinden beim Sichtbarwerden gehört in diese Story.
- 17.11.2026: Gegenprobe per Falltest aufs Kissen, Handy und Desktop nacheinander.
