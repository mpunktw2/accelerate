# Story 49 – [A] Ansichten und Lage aus dem Sensor – Briefing

Stand 19.11.2026. Grundlage: `claude/story49_1_auszug.md` (Commit `f3eb3c4`, Version 49).
Epic „Hanteltraining“: 49 → 47 → 50 → 51. Diese Story ist die erste; Auslieferung an Heli erst nach 51.

## Ziel

Die App bekommt drei Ansichten, wählbar über eine Auswahl oben am Bildschirm:

- **Default:** die bisherige Ansicht, unverändert (außer: der Knopf „Details“ entfällt).
- **Hanteltraining:** neu. Die Messwerte werden über die Lagewinkel des Sensors laufend ins Raumsystem umgerechnet,
  ohne Kalibrieren. Kurven: Beschleunigung vertikal und horizontal.
- **Rohwerte:** die umgestaltete bisherige Einblendung „Details“, als eigene Ansicht über den ganzen Screen.

Eine Ansicht gestaltet den **gesamten** Screen (Kurven, rechte Leiste, Inhalt). Die Auswahl ist unabhängig davon.

## Fachliche Ausgangslage (aus dem Auszug)

- Jedes 0x61-Paket enthält bereits ax/ay/az (Bytes 2–7, /32768·16 g), wx/wy/wz (8–13, /32768·2000 °/s) und
  Roll/Pitch/Yaw (14–19, /32768·180 °). Der Parser liest nur die Beschleunigung, `Sample` hat nur ax/ay/az.
- Winkel laut WitMotion: Drehreihenfolge Z-Y-X, Roll ±180°, Pitch nur ±90° (Singularität nahe ±90°).
  Vorzeichen der Drehrichtungen sind nicht dokumentiert.
- Ein Screen (`SensorScreen`), keine Navigation, Querformat fest. Einstellungen in SharedPreferences, je Thema eine
  kleine Store-Klasse.
- Kurven fest im enum `Curve` (AX, AY, AZ, ARES), eine y-Achse in g. `Recording` speichert die beim Empfang
  berechneten Reihen.
- `DetailsPanel` zeigt heute letzte Werte und Statistik als Einblendung.

## Regeln

**R1 Ansichtsauswahl**
- Auswahl (z. B. Dropdown) **oben** am Screen, unabhängig von der rechten Leiste. Einträge in dieser Reihenfolge:
  „Default“, „Hanteltraining“, „Rohwerte“.
- Während einer laufenden Messung ist die Auswahl gesperrt (sichtbar, nicht bedienbar).
- Ein Wechsel der Ansicht verwirft eine gestoppte Kurve (es wird ohnehin nichts gespeichert; gleiche Logik wie „neuer
  Start verwirft die alte Kurve“).
- Die gewählte Ansicht bleibt nach einem Neustart erhalten (eigene kleine Store-Klasse, SharedPreferences).
  Beim ersten Start: „Default“.
- Verbindung zum Sensor bleibt beim Wechsel bestehen.

**R2 Default**
- Verhalten und Darstellung bleiben **bit-identisch** zu Version 49, mit einer Ausnahme: der Knopf „Details“ und die
  Einblendung `DetailsPanel` entfallen (Inhalt wandert nach „Rohwerte“).
- Kalibrierung, die vier Häkchen, Kurven, Speicherung der Kalibrierung: unverändert.

**R3 Hanteltraining**
- Je Messwert wird aus Roll und Pitch die Richtung „oben“ (Gegenrichtung der Schwerkraft) in Sensorkoordinaten
  bestimmt: Einheitsvektor **u**. **Yaw wird nicht verwendet** (Magnetometer, im Kraftraum störanfällig; für
  vertikal/horizontal nicht nötig).
- Mit der Beschleunigung **a** (Sensor, in g):
  - **a_vertikal** = a·u − G, mit `G = 1.0` g als `public static final` Konstante
  - **a_horizontal** = |a − (a·u)·u| (Betrag, immer ≥ 0)
- Kurven: „a vertikal“ und „a horizontal“, je mit Häkchen zum Ein-/Ausschalten (Sichtbarkeit gespeichert wie
  heute je Kurve). Einheit g, bestehende y-Achse.
- Rechte Leiste: Status, Start/Stopp, Verbinden/Trennen, die zwei Häkchen. **Kein** Kalibrieren und kein
  „Kalibrierung löschen“ – ausgeblendet, nicht ausgegraut. Die gespeicherte Kalibrierung wird hier nicht verwendet
  und nicht verändert.
- Start/Stopp, Live-Kurve, Zoom nach Stopp: wie in Default.

**R4 Rohwerte**
- Ganzer Screen (ohne Kurve), laufend aktualisiert im Anzeigetakt (100 ms):
  - letzte Rohwerte: ax, ay, az (g), wx, wy, wz (°/s), Roll, Pitch, Yaw (°)
  - in einem eigenen, deutlich als „berechnet“ beschrifteten Block: a_vertikal und a_horizontal (wie in R3) sowie
    a_res = √(ax² + ay² + az²) (g)
  - die bisherige Statistik aus `DetailsPanel` (Rate, Abstände, Lücken, Verworfene …)
- Rechte Leiste: Status, Verbinden/Trennen. Kein Start/Stopp, keine Kalibrierung.
- Zweck: Lage und Vorzeichen am Gerät prüfen; später Tests neuer Bewegungen.

**R5 Parser**
- `Sample` (oder ein Nachfolger) bekommt die sechs zusätzlichen Größen. Default rechnet weiterhin nur mit ax/ay/az.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Formel für u:** Aus der WitMotion-Doku (Z-Y-X, Roll um X, Pitch um Y) die Formel für u aus Roll/Pitch
  herleiten und im Plan hinschreiben. Annahmen zu Vorzeichen ausdrücklich als A… kennzeichnen. Bestätigung erfolgt
  am Gerät (siehe Zwischenabnahme), nicht durch Mutmaßung.
- **V2 Pitch nahe ±90°:** Darlegen, ob u aus Roll/Pitch an der Singularität stetig bleibt (cos Pitch → 0) oder ob
  dort ein Sprung zu erwarten ist. Kein Ausweichen auf Quaternionen o. Ä. ohne Freigabe.
- **V3 Reihen je Ansicht:** Wie `Curve`, `Recording` und `AccelChart` erweitert werden, ohne Default zu verändern.
  Bevorzugt: kleinste Änderung (z. B. zusätzliche Einträge in `Curve` mit Zuordnung zur Ansicht). Kein
  allgemeines Profil-Framework.
- **V4 Auswahl oben:** Platz im Querformat inkl. Insets (Android 15+), Wirkung auf die Kurvenfläche.
- **V5 Statistik:** Bleibt `SampleStatistics` unabhängig von der Ansicht vollständig (auch in Rohwerte ohne Messung)?

Ergebnis in `claude/story49_3_plan.md`: Findings, Abweichungen D…, Annahmen A…, offene Fragen F…. Erst nach Freigabe
Code ändern.

## Umsetzung

1. Parser/Sample erweitern, Tests.
2. Berechnung u, a_vertikal, a_horizontal als reine Funktion, Tests.
3. Ansicht „Rohwerte“ + Auswahl oben + Store.
4. **Zwischenabnahme (Stopp):** App aufs S20, Manfred prüft Abnahmetest 3 (Ruhe in sechs Lagen) in „Rohwerte“.
   Claude Code wertet bei Bedarf `logcat` aus. Stimmen die Vorzeichen nicht, wird die Formel korrigiert, bevor
   Hanteltraining gebaut wird. Ergebnis als Abschnitt in den Bericht.
5. Ansicht „Hanteltraining“ (Kurven, rechte Leiste).
6. Default: „Details“ entfernen, sonst nichts.

## Tests (Unit)

- Parser: alle Bytes 8–19 (Werte, Grenzen, Vorzeichen, Low-Byte zuerst) – der Test-Helfer bekommt die neuen Felder.
- u aus Roll/Pitch: flach, auf dem Kopf, je 90° gekippt um X und um Y, Pitch nahe ±90°; |u| = 1.
- a_vertikal/a_horizontal: Ruhe in mehreren Lagen ergibt ≈ 0/≈ 0; reine Aufwärtsbeschleunigung landet nur in
  vertikal; seitliche nur in horizontal.
- Store der Ansicht: hin und zurück, unbekannter Wert → Default mit Logzeile (kein stiller Ersatz).
- Bestehende 88 Tests bleiben grün.

## Abnahmetests (Manfred am S20, mit Sensor)

1. **Auswahl:** Oben steht die Auswahl mit Default, Hanteltraining, Rohwerte. Jede Ansicht lässt sich wählen.
   App schließen und neu starten: die zuletzt gewählte Ansicht ist wieder da.
2. **Default:** sieht aus und funktioniert wie bisher (verbinden, kalibrieren, messen, zoomen), nur ohne „Details“.
3. **Rohwerte – Ruhe in sechs Lagen:** Sensor nacheinander flach, auf dem Kopf, auf jede der vier Seiten ruhig
   hinlegen. In jeder Lage zeigt a_vertikal etwa 0 (Größenordnung ±0,05 g), a_horizontal etwa 0 und a_res etwa 1.
   Die Winkel ändern sich dabei plausibel.
4. **Rohwerte – Anheben:** Sensor zügig anheben: a_vertikal schlägt positiv aus, beim Abbremsen negativ.
   Sensor seitlich schieben: a_horizontal schlägt aus, a_vertikal kaum.
5. **Hanteltraining – Messung:** Start, Sensor in der Hand einige Male heben und senken, dabei das Handgelenk
   drehen und kippen, Stopp. Die vertikale Kurve zeigt das Heben und Senken, unabhängig davon, wie der Sensor
   gerade gedreht war. Kalibrieren gibt es hier nicht zu sehen. Beide Häkchen schalten die Kurven ein und aus.
6. **Sperre:** Während einer Messung lässt sich die Ansicht nicht wechseln.
7. **Wechsel:** Nach Stopp auf eine andere Ansicht wechseln: die Verbindung bleibt, die alte Kurve ist weg.

## Out of Scope

- Geschwindigkeit, Integration, Driftkorrektur (Story 51)
- Abtastrate (Story 47), CSV/Rohdaten-Ausgabe (Story 50), Speichern der Rohwerte in `Recording`
- Verwendung von Yaw; Quaternionen; eigene Fusion aus Gyro/Beschleunigung
- Profil-Framework, Konfiguration je Ansicht, weitere Ansichten
- Jede Änderung an Default außer dem Entfernen von „Details“
- Pausen erkennen/herausschneiden (Story 52), Kennzahlen
- Tab A

## Konventionen

- `CLAUDE.md` gilt (Versionsregel am 19.11.2026 korrigiert, geht mit diesem Commit mit).
- Version dieser Story: **N = 50** (`versionCode` 50, `versionName` "50").
- Commit (macht Manfred): `50: Story A49 - Ansichten und Lage aus dem Sensor`, Tag `v50`.
- Bericht nach der Umsetzung: `claude/story49_<n>_bericht.md` (nächste freie Nummer), Zwischenabnahme als Abschnitt.
