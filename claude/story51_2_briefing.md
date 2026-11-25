# Story 51 – Geschwindigkeit der Hantelstange (Hanteltraining) – Briefing

Stand 25.11.2026. Grundlage: `claude/story51_1_auszug.md`, Auswertung des Kraftraum-Tests vom 23.11.2026 (Design-Chat).

## Ziel

Im Profil Hanteltraining zeigt die App statt der Beschleunigung (Z, XY) **eine** Kurve: die senkrechte Geschwindigkeit
der Hantel in m/s. Der Trainer sieht je Zug (Reißen, Umsetzen, Ausstoß) einen Buckel mit ablesbarer Spitze.

## Fachliche Ausgangslage (aus der Auswertung, 30 kg, Sensor an der Stange bzw. am Handgelenk)

- Integriert man a vertikal ab einer Ruhe, ergeben sich plausible Spitzen: Umsetzen 1,95–2,32 m/s, Ausstoß
  1,95–2,27 m/s, Reißen 2,68–3,28 m/s; Steighöhen 0,85 m bzw. 1,2–1,6 m. Bis zur Spitze (≈ 1 s) Fehler ±0,1–0,2 m/s.
- Danach wächst der Fehler um etwa 0,15 m/s je Sekunde Bewegung (bis 1,7 m/s nach 8–10 s). Deshalb wird v in jeder
  Ruhe auf 0 gesetzt; nur die Aufwärtsphasen sind aussagekräftig.
- Ruhe gibt es vor jedem Zug: am Boden (0,4–2 s), in Schulterlage vor dem Ausstoß (nur 0,2–0,6 s, durch Atmung
  unruhig) und über Kopf.
- Die Schwerkraft misst der Sensor je nach Lage mit 0,990–1,017 g; mit festem 1,0 g entstünden bis 0,15 m/s Fehler
  je Sekunde. Sie wird daher in jeder Ruhe neu gemessen.
- Nach wildem Schütteln (Drehrate am Anschlag) meldet der Sensor eine um 100–128° falsche Lage, auch ruhig in der
  Hand; erst völlig still abgelegt fängt er sich binnen ~1 s. Im echten Training (23.11.) nicht aufgetreten.

## Fachliche Regeln

1. **Kurve:** Hanteltraining hat nur noch eine Kurve „v“ (senkrechte Geschwindigkeit, m/s, positiv = nach oben),
   neuer Kurvenschlüssel (nicht `av`). AV und AH entfallen im Hanteltraining. Farbe wie bisher AV (blau).
2. **Ruhe:** gilt, wenn über mindestens 0,25 s **jeder** Wert erfüllt: |Drehrate| < 100 °/s und
   ||a| − 1 g| < 0,1 g (Startwerte, siehe V2). Ruhe endet mit dem ersten Wert, der das nicht erfüllt.
3. **In Ruhe:** v = 0. Die Schwerkraft g_Ruhe = Mittel von a·u über die laufende Ruhe.
4. **Außerhalb der Ruhe:** v(i) = v(i−1) + (a·u − g_Ruhe) · 9,80665 m/s² · Δt, mit Δt = 1/Rate (Index-Zeit),
   g_Ruhe aus der letzten Ruhe.
5. **Kausal:** Ein Wert wird beim Eintreffen einmal berechnet und danach nicht mehr geändert (keine Korrektur
   rückwärts). Die Werte innerhalb der ersten 0,25 s einer Ruhe behalten ihren integrierten Wert; ab Bestätigung
   der Ruhe gilt v = 0. `Recording` bleibt ohne Änderungsfunktion.
6. **Vor der ersten Ruhe** einer Messung ist v = 0. Endet eine Messung ohne jede erkannte Ruhe, sagt die
   Stoppmeldung das („… keine Ruhe erkannt – vor dem Zug kurz ruhig halten“).
7. **Lageprüfung:** In jeder Ruhe wird der Winkel zwischen u (Lage des Sensors) und der Richtung von a (gemittelt
   über die Ruhe) bestimmt. Über 10° (Startwert, siehe V3): Meldung „Lage des Sensors unsicher – kurz ganz ruhig
   ablegen“ und Log. Die Kurve wird weiter berechnet. Die Meldung verschwindet bei der nächsten Ruhe mit passender
   Lage. Keine automatische Korrektur der Lage.
8. **Anzeige:** y-Titel „v [m/s]“; Überschrift statt „Beschleunigung“ „Geschwindigkeit“; mit nur einer Kurve
   entfällt im Hanteltraining der Umschalter. y-Achse: Mindestspanne und Standardbereich zahlenmäßig wie bisher
   (2 bzw. ±1), nur in m/s.
9. **CSV:** Kurvenspalte `v_m/s` statt `Z_g;XY_g`, Kopfzeile „Lageformel“ durch eine Zeile ersetzt, die die
   Berechnung von v in einem Satz beschreibt (inkl. Ruheschwellen). Rohwerte unverändert.
10. **Letzte Messung (62):** Eine abgelegte Hanteltraining-Messung aus Version 55 wird beim ersten Start über die
    geänderte Kurvenliste als nicht lesbar erkannt und verworfen (mit Meldung). Keine Formatänderung.
11. **Default und Rohwerte** bleiben unverändert (auch „a vertikal/horizontal“ in Rohwerte).

## Verifikationen vor dem Coding (V1–V4)

Manfred legt dafür die Messungen nach `claude/daten/`: die neun CSVs vom 23.11.2026 und die zwei Schüttel-Messungen
vom 24.11.2026.

- **V1 Nachrechnung:** Die Berechnung als reine Kotlin-Klasse (z. B. `VelocityTracker`) entwerfen und über die
  Rohwerte der neun CSVs laufen lassen (Mess-Test `@Disabled("Nur auf Anforderung")`, liest `claude/daten/`, schreibt
  eine CSV-Zusammenfassung nach `claude/daten/`). Je Wiederholung: Zeit des Zugbeginns, Spitze v, Zeitpunkt der
  Spitze; dazu je Datei die erkannten Ruhephasen (Beginn, Dauer, g_Ruhe, Lagewinkel). Erwartung: Spitzen wie oben
  (±0,1 m/s), Ruhe vor jedem Zug und in Schulterlage erkannt. Ergebnis als Tabelle in den Plan.
- **V2 Ruheschwellen:** Mit derselben Auswertung prüfen, ob die Startwerte aus Regel 2 Ruhe mitten in einem Zug
  melden (falsche Ruhe → Spitze abgeschnitten) oder Ruhe am Boden/in Schulterlage verpassen. Abweichende Schwellen
  nur mit Begründung aus den Daten.
- **V3 Lageschwelle:** Größter Lagewinkel in Ruhe in den neun CSVs (Training) und in den zwei Schüttel-Messungen.
  Die Schwelle aus Regel 7 muss dazwischen liegen; Vorschlag mit Zahlen.
- **V4 Einbau:** Wo die Berechnung sitzt (Zustand je Messung, Reset bei Start), wie die Kurve je Profil Einheit und
  Titel bekommt (Auszug 2.: heute nirgends als Eigenschaft) – mit möglichst wenig neuen Konzepten. Welche Tests sich
  ändern.

## Tests

- Unit-Tests der Berechnung mit künstlichen Daten: Ruhe → v = 0; konstante Beschleunigung → v linear;
  Schwerkraft ≠ 1 g in Ruhe → kein Drift; Ruhe kürzer als 0,25 s → keine Ruhe; kurze Ruhe zwischen zwei Bewegungen →
  Reset; keine Ruhe → v = 0 und Hinweis; Lagewinkel über/unter Schwelle.
- Angepasste Tests für Kurven, Anzeige, CSV und letzte Messung. Default unverändert grün.

## Abnahmetests (S20, Claude Code mit Manfred)

1. Sensor 10 s ruhig auf dem Tisch messen: Kurve liegt bei 0, kein Weglaufen.
2. Sensor ruhig, dann zügig etwa 50 cm anheben, oben 2 s ruhig halten, langsam ablegen, ruhig: ein positiver
   Buckel beim Anheben, oben wieder 0, beim Ablegen ein negativer, am Ende 0.
3. Wie 2, dreimal hintereinander: drei ähnliche Buckel.
4. Sensor wild schütteln, ruhig in der Hand halten: Meldung „Lage des Sensors unsicher …“; dann auf den Tisch legen:
   Meldung verschwindet.
5. Messung ohne Ruhe (Sensor die ganze Zeit in Bewegung): Stoppmeldung mit „keine Ruhe erkannt“.
6. Erster Start nach dem Update mit einer abgelegten Hanteltraining-Messung aus Version 55: „Letzte Messung nicht
   lesbar – verworfen“.
7. Teilen: CSV hat die Spalte `v_m/s` und die neue Kopfzeile. Default unverändert (Kurz-Messung, Teilen).
8. logcat: Ruhephasen und Lageprüfung nachvollziehbar, kein `FATAL EXCEPTION`.

Der eigentliche Praxistest folgt mit Heli im Kraftraum nach dem Release.

## Out of Scope

- Waagrechte Geschwindigkeit, Kennzahlen, Weg/Höhe, Korrektur rückwärts.
- Automatische Korrektur einer falschen Sensorlage.
- Änderungen an Default, Rohwerte, Kalibrierung, Ablageformat der letzten Messung.

## Konventionen

Nach `CLAUDE.md`. Version 56. Plan in `claude/story51_3_plan.md`, Bericht in `claude/story51_4_bericht.md`.
Designrichtlinie passt der Design-Chat nach der Abnahme an.
