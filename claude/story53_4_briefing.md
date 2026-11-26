# Story 53 – Briefing 4: Profil „Reaktivsprung“ (Version 58)

Stand 26.11.2026 · Epic „Reaktivsprung“ · Android-Repo, **main** · Antwort in `claude/story53_5_plan.md`

## Ziel

Version 58 mit einem neuen Profil **„Reaktivsprung“**, am **30.11.2026** als Release auf Manfreds S24 im Kraftraum im
Einsatz (dort auch letzte Prüfung Hanteltraining). Dazu eigene Sensor-Einstellungen je Profil.

- **Teil A (Pflicht):** Profil mit Beschleunigungskurve, Sensor-Einstellungen je Profil, CSV.
- **Teil B (nur wenn es sich ausgeht):** Sprünge erkennen, je Sprung Kontaktzeit, Flugzeit und Höhe anzeigen.
  Manfred entscheidet bei der Freigabe des Plans, ob B in Version 58 kommt.
- **Zeitrahmen:** Release-APK spätestens am 29.11.2026 auf dem S24.

## Fachliche Ausgangslage

- Anforderung (Heli, 26.11.2026): Niedersprung von einer Kiste (Manfred 22 cm, andere bis etwa 50 cm), danach möglichst
  reaktiver Hochsprung aus den Fußgelenken mit möglichst kurzer Bodenkontaktzeit. Sensor oberhalb des Sprunggelenks.
  Ein Satz = mehrere Wiederholungen, dazwischen etwa 30 s, in denen der Athlet geht (keine Ruhe).
- **Bandbreite (Messung 26.11.2026, Bericht `story53_3_bericht.md`):** Mit `0x04` (≈ 20 Hz, Werkszustand) werden
  Landungsspitzen etwa halbiert (7–10 statt 13–18 g) und Kanten über 10–15 ms verschmiert; mit `0x00` (≈ 256 Hz) ist
  die Landung innerhalb einer Abtastung (5 ms) sichtbar, Rauschen in Ruhe nicht höher. Schreiben von 0x1F
  (`FF AA 1F <code> 00`) wirkt ohne Unlock und ohne Speichern; der Sensor behält den Wert, **bis er überschrieben
  wird** (kein Ausschalter). Umsetzung zum Abschauen auf Branch `mess-0x1f` (Commit `c82a933`, TEMP – nicht mergen).
- **Entscheidung Manfred (26.11.2026), Variante (a):** Jedes Profil bekommt die für sich optimalen Sensor-Einstellungen;
  kein Kompromiss für alle. Weitere Profile folgen.
- Messbereich: Mit `0x00` erreichte eine Achse 14,6 g (Grenze 16 g). Bei höheren Kisten ist Abschneiden möglich –
  nur beobachten, nichts ändern.

## Teil A – Profil und Sensor-Einstellungen

1. **Profilmenü:** neuer Eintrag „Reaktivsprung“ (Reihenfolge: Default, Hanteltraining, Reaktivsprung, Rohwerte).
2. **Sensor-Einstellungen je Profil** (Konstanten, keine Einstellung in der Oberfläche):
   | Profil | Rate | 0x1F |
   |---|---|---|
   | Reaktivsprung | **200 Hz fest** | **`0x00`** |
   | Default, Hanteltraining, Rohwerte | wie bisher die in Rohwerte gewählte Rate | `0x04` |
   - Die App schreibt Rate und Bandbreite **beim Verbinden** und **beim Profilwechsel** (wenn verbunden) und liest beide
     zurück. Nie speichern. Weicht ein gelesener Wert ab: Meldung (Fehler) wie bei der Rate.
   - Die Ratenauswahl in Rohwerte bleibt; sie gilt für Default, Hanteltraining und Rohwerte. In Reaktivsprung gilt
     200 Hz unabhängig davon.
   - Rohwerte zeigt den zurückgelesenen Wert von 0x1F (nur Anzeige, z. B. „Bandbreite 0x1F … 0x04“).
   - Für Hanteltraining ändert sich fachlich nichts (es schreibt nun ausdrücklich `0x04`, den Wert, mit dem es geprüft ist).
3. **Anzeige Reaktivsprung:** eine Kurve **|a|** = Betrag der drei Rohbeschleunigungen (ohne Kalibrierung, ohne
   Lage), Überschrift „Beschleunigung“, y-Achse „|a| [g]“, ein Umschalter „XYZ“ fest gewählt (Designrichtlinie:
   Profil mit genau einer Kurve). Live, Zoomen und Verschieben wie in Default. Keine Kalibrierung in diesem Profil.
4. **CSV und letzte Messung** wie in den anderen Profilen: Profil „Reaktivsprung“, Kopf mit Rate und 0x1F, alle neun
   Rohwerte, dazu die Spalte der Kurve.
5. **Version 58** (`versionCode`/`versionName`).

## Teil B – Sprünge erkennen (optional)

Regeln, gegen die Daten vom 23. und 26.11. am Schreibtisch entwickelt (Design-Chat). Alle Schwellen als Konstanten.
Eingang ist |a| je Wert; Zeitpunkte linear zwischen zwei Werten interpoliert.

- **Landung:** |a| steigt über **3,0 g**, und innerhalb der nächsten 30 ms wird **4,0 g** erreicht.
- **Ablauf je Sprung:** Landung von der Kiste → Bodenkontakt → Absprung → Flug → Landung.
  - Im Kontakt merkt sich die Erkennung den letzten Wert mit |a| ≥ **2,0 g**. **Absprung** = erstes Unterschreiten von
    **1,0 g** danach. Steigt |a| vor der nächsten Landung wieder auf ≥ 2,0 g, gilt der Absprung nicht, und es wird ein
    neuer gesucht.
  - **Gültiger Sprung:** Die nächste Landung folgt **0,10–0,80 s** nach dem Absprung.
  - Kein gültiger Sprung binnen 1,8 s nach der ersten Landung → verwerfen (Gehen, Abspringen von der Kiste ohne
    Sprung). Nach einem gültigen Sprung **1,0 s** Sperre für eine neue erste Landung.
  - Kontaktzeit = Absprung − erste Landung; Flugzeit = zweite Landung − Absprung; **Höhe = g · Flugzeit² / 8**
    (g = 9,81 m/s²).
- **Anzeige:** Nach jedem erkannten Sprung in der Meldezeile „Sprung 3: Kontakt 0,32 s · Flug 0,28 s · 9,3 cm“ und
  in der rechten Spalte eine kleine Liste der letzten Sprünge (neuester oben, so viele, wie ohne Scrollen passen):
  Nr · Kontakt · Flug · Höhe. Nach dem Stopp und nach einem App-Neustart (letzte Messung) aus den Daten neu berechnet.
- **Testdaten** (unter den Test-Ressourcen, versioniert; Quelle `claude\daten\`):
  - `accelerate_2026-11-26_11-23-52_default_200Hz.csv` (`0x00`, 3 Sprünge) – Sollwerte (±5 ms):

    | Sprung | Landung | Absprung | Landung | Kontakt | Flug | Höhe |
    |---|---|---|---|---|---|---|
    | 1 | 4,783 s | 5,063 s | 5,316 s | 0,280 s | 0,254 s | 7,9 cm |
    | 2 | 29,447 s | 29,733 s | 30,017 s | 0,285 s | 0,285 s | 9,9 cm |
    | 3 | 53,774 s | 54,090 s | 54,364 s | 0,316 s | 0,275 s | 9,3 cm |
  - `…_11-23-08_…` (Ruhe) und `…_11-23-26_…` (Klopfen), beide `0x00`: **kein** Sprung.
  - `…_11-21-37_…` (`0x04`): höchstens 3 Sprünge, keine Fehlerkennung zwischen den Sprüngen (gefilterte Daten; dass
    nicht alle erkannt werden, ist bekannt und in Ordnung).

## Verifikationen vor dem Coding (Plan-Modus)

- **V1** Wie sind Profile heute aufgebaut (Profilmenü, Kurven je Profil, CSV-Spalten, letzte Messung)? Was braucht ein
  viertes Profil, ohne ein Profil-Framework einzuführen?
- **V2** Verbindungsablauf (`RateSetup`) und Profilwechsel: Wo kommen Schreiben/Rücklesen von Rate und 0x1F je Profil
  hinein? Was passiert, wenn das Profil während des Verbindens oder während einer laufenden Änderung wechselt?
  Ist der Profilwechsel während einer Messung heute gesperrt?
- **V3** Teil B: Aufwand und Risiko bis zum 29.11. einschätzen (Erkennung, Liste in der rechten Spalte, Tests mit den
  CSVs). Vorschlag, ob B in Version 58 kommt.
- **V4** Passen Liste und Meldung in die rechte Spalte des S20 quer, ohne Bedienelemente zu verdrängen (Story 56)?

## Abnahme (Manfred)

Am S20 (Funktionstest):
1. Das Profilmenü zeigt „Reaktivsprung“. Die Kurve heißt „Beschleunigung“, y-Achse „|a| [g]“, Knopf „XYZ“ fest.
2. Sensor ruhig in verschiedenen Lagen: Die Kurve zeigt jeweils etwa 1 g.
3. Kurze Messung, Teilen: CSV-Kopf Profil „Reaktivsprung“, Rate 200 Hz, „Bandbreite (Register 0x1F);0x00“.
4. Wechsel zu Hanteltraining, kurze Messung, Teilen: CSV-Kopf mit der gewählten Rate und `0x04`.
5. Nur mit Teil B: Sensor oberhalb des Sprunggelenks, drei Niedersprünge von der 22-cm-Kiste → drei Zeilen mit
   plausiblen Werten (Kontakt etwa 0,25–0,35 s, Flug etwa 0,2–0,3 s). Gehen und Klopfen ergeben keine Zeile.

Am S24 (Release): Installation über die APK-Datei, Logo zeigt „WiMa Accelerate, Version 58“, Verbinden, eine Messung
in Reaktivsprung und eine in Hanteltraining, Tag `v58-rel` (Test). Die eigentliche Prüfung ist der Kraftraum am 30.11.

## Out of Scope

Pausen herausschneiden (52), Werte an einer Stelle ablesen (63), Höhe-über-Zeit-Kurve (Helis Wunsch, später),
Kalibrierung in Reaktivsprung, Messbereich ändern, Video, Speichern mehrerer Messungen, Einstellungen je Profil in
der Oberfläche, Änderungen an der Geschwindigkeit im Hanteltraining.

## Danach

Bericht `claude/story53_<n>_bericht.md`. Designrichtlinie und Projekt-Notizen zieht der Design-Chat nach.
