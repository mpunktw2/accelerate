# Story 72 – Leistung im Hanteltraining (Briefing)

Stand 17.12.2026. Grundlage: Auszug `claude/story72_1_auszug.md`, Prototyp im Design-Chat
(https://claude.ai/artifact/PSZvNAhnoHVb868MSVvdHf, Variante „Ziffernfeld“), `claude/richtung_analyseprofile.md`
Abschnitt „Leistung bei bewegter Last“ (im Projekt). Plan nach `claude/story72_3_plan.md`, erst nach Freigabe umsetzen.

## Ziel

Im Profil Hanteltraining kann der Trainer zwischen **Geschwindigkeit** und **Leistung** umschalten. Die Leistung ist
die Leistung, die der Athlet in die Hantel bringt: P = m · (a + g) · v. Dafür gibt er vor dem Satz das **Gewicht der
Hantel** ein. Höchstwerte liest er selbst ab (Ablese-Linie), es gibt keine Kennzahl.

## Fachliche Ausgangslage (aus dem Auszug)

- `VelocityTracker` rechnet v kausal je Wert; `a·u` und `g_Ruhe` sind intern und werden nicht herausgegeben.
- Gespeichert (`Recording`, `last_measurement.bin` Version 1, CSV) werden die 9 Rohwerte und v. Im Hanteltraining wird
  nach dem Stopp nichts neu gerechnet.
- Eine y-Achse, Mindestbreite 2 (g bzw. m/s). Keine Zahleneingabe in der App, kein `TextField`.
- Einstellungen in `SharedPreferences` über kleine `…Store`-Klassen, überleben einen Neustart.

## Entscheidungen Manfred (17.12.2026)

1. **Gewicht:** wird vor dem Satz eingestellt und gilt für alle Wiederholungen; es bleibt, bis jemand es ändert, auch
   über einen Neustart der App (wie die Scheiben auf der Stange). Erster Start: **40,0 kg** (Änderung Manfred 17.12.2026).
2. **Eingabe als Ziffernfeld der App** (Prototyp Variante C), nicht die Android-Tastatur: In der rechten Leiste unter
   Start/Teilen steht „Gewicht der Hantel“ und ein Knopf mit dem Wert („42,5 kg“, Monospace, Stift-Symbol, 44 dp hoch,
   volle Breite). Antippen öffnet über der Zeichenfläche ein Feld: Ziffern 7 8 9 / 4 5 6 / 1 2 3 / „,“ 0 ⌫ (je 44 dp),
   daneben Anzeige „… kg“, „Übernehmen“ (Hauptaktion orange) und „Abbrechen“ (normale Aktion). Höchstens 2
   Nachkommastellen; gültig > 0 und ≤ 300 kg. Ungültig: Meldung „Ungültiges Gewicht – …“ (Hinweis-Stil), Feld bleibt offen.
3. **Während einer Messung** ist das Gewicht gesperrt (Knopf deaktiviert). **Nach dem Stopp** darf es geändert werden:
   Die Leistung der letzten Messung wird sofort mit dem neuen Gewicht neu gerechnet und angezeigt, Meldung
   „Leistung neu berechnet mit 45,0 kg“. Auch die gespeicherte letzte Messung und die CSV verwenden dann das neue Gewicht.
4. **Umschalter v / P:** Die Knöpfe unter der Überschrift heißen **„v“** und **„P“** (statt „Z“). Genau einer ist
   gewählt; Antippen des anderen wechselt. Keine zweite y-Achse (bewusst, Aufwand lohnt nicht). Gewählt: v → Überschrift
   „Geschwindigkeit“, y „v [m/s]“; P → Überschrift „Leistung“, y „P [W]“. Die Wahl bleibt über einen Neustart erhalten;
   erster Start: v.
5. **Negative Leistung wird gezeigt** (Absenken, Bremsen) – erhöht Vertrauen und Erkennbarkeit.
6. **Farbe P = `#2B8A3E`**, als zentrale Konstante wie die übrigen Kurvenfarben (`ui/theme/Color.kt`, `Curve.color()`),
   leicht änderbar.
7. **CSV (Teilen):** im Kopf eine Zeile `Gewicht;42,5 kg` (nach „Kalibrierung“), dazu eine Zeile „Leistung“ mit der
   Formel (wie „Geschwindigkeit“); als letzte Spalte `P_W` mit **1** Nachkommastelle.
8. **Format der letzten Messung ändert sich;** eine beim Update noch gespeicherte Hanteltraining-Messung darf einmal mit
   „nicht lesbar – verworfen“ wegfallen.

## Regeln der Rechnung

- Spezifische Kraft je Wert, im selben Bezug wie v: **f = 9,80665 · (a·u − g_Ruhe + 1)** in m/s². Vor der ersten Ruhe
  gibt es kein g_Ruhe: dort f = 9,80665 · a·u (v ist dort ohnehin 0).
- **P = m · f · v** in W. Wo v = 0 gesetzt ist (vor der ersten Ruhe, in jeder Ruhe, nach dem Drehraten-Anschlag bis zur
  nächsten Ruhe), ist auch P = 0 – ohne Sonderregel, ergibt sich aus v.
- **v bleibt bit-identisch** zu heute (Werte, Ruheerkennung, Reset, Lageprüfung, Ereignisse, Meldungen).
- f wird live mitgerechnet und je Wert gespeichert (nicht nachträglich aus den float-Rohwerten), damit P nach einem
  Gewichtswechsel oder Neustart exakt neu berechnet werden kann. P selbst wird aus m · f · v gebildet.
- y-Achse für P: Mindestbreite **200 W** (statt 2), sonst dieselben Regeln (10 % Rand, symmetrisch erweitern, grow live).
- Ablese-Kästchen: Zeile „P“ mit Farbpunkt, Wert ganzzahlig mit Vorzeichen, z. B. „+1234 W“ (kein „−0“).

## Verifikationen (im Plan beantworten, vor jeder Änderung)

- **V1 f in der Aufzeichnung:** Wie trägst du f je Wert durch (Ausgang von `VelocityTracker.next`, `Recording`)? Als
  verborgene Kurve, als eigenes Feld, anders? Vorschlag mit Begründung; v-Pfad bleibt unverändert.
- **V2 Kurven im Hanteltraining:** Wie werden v und P als zwei Kurven mit genau einer sichtbaren abgebildet
  (`chartCurves`, `CurveVisibility`, `DisplayStore`), und wie bleibt die Regel „mindestens eine sichtbar“ der anderen
  Profile unberührt? Persistenz der Wahl (Schlüssel).
- **V3 `last_measurement.bin`:** Layout Version 2 (Gewicht, f), Verhalten bei Version-1-Dateien, Größe je Wert. Wird die
  Datei nach einer Gewichtsänderung neu geschrieben (gleicher Weg wie beim Stopp)?
- **V4 CSV:** genaue Kopfzeilen (Gewicht, Leistung) und Spalte `P_W`; Stellen je Spalte (heute für alle Kurven 5).
- **V5 Gewicht:** neue Store-Klasse (Muster der bestehenden), Laden beim Start mit Logzeile, Verhalten bei unlesbarem Wert.
- **V6 Ziffernfeld:** Wo und wie (Overlay über der Zeichenfläche)? Verträgt es sich mit Zoom, Schwenken und Ablese-Linie
  (Eingaben dürfen nicht ins Diagramm durchgehen)? Platz in der rechten Leiste am S20 (verbunden und nicht verbunden;
  Story 56: Leiste darf nicht scrollen).
- **V7 Neu rechnen nach Gewichtsänderung:** Ablauf im ViewModel; was passiert, wenn keine Messung da ist, und wenn das Feld
  während einer laufenden Messung irgendwie offen wäre (darf nicht vorkommen – wie verhindert)?
- **V8 Plausibilität mit echten Daten:** Rechne P für die vorhandene CSV
  `claude/daten/accelerate_2026-11-25_19-24-21_hanteltraining_100Hz.csv` (Reißen bzw. Stoßen, Gewicht laut Manfred:
  Reißen 42,5 kg, Stoßen 67,5 kg – falls der Satz nicht zuordenbar ist, melden statt raten) und nenne je Wiederholung
  die Spitze von v und P und den zeitlichen Abstand der beiden Spitzen. Nur Auswertung, als Abschnitt im Plan.
- **V9 Tests:** welche bestehenden Tests den „Nicht ändern“-Punkten zugeordnet sind, welche neuen Tests du vorschlägst.

## Umsetzung (nach Freigabe)

- Rechnung f und P als reine, testbare Funktionen; Gewicht-Eingabe (Parsen, Grenzen, Komma) als reine Funktion.
- Kurve P (Schlüssel z. B. `p`, Beschriftung „P“, Farbe P, Einheit W), Kurve v bekommt die Knopfbeschriftung „v“.
- Gewicht-Store, Anzeige in der Leiste, Ziffernfeld, Sperre während der Messung, Neu-Rechnen nach dem Stopp.
- `last_measurement.bin` Version 2; CSV wie oben.
- Strings in `strings.xml`, Kommentare und Logs Englisch, Logzeilen für Gewicht geladen/geändert und Neu-Rechnen.
- Version: +1 (62). Debug-Build, Tests, am S20 installieren und prüfen (Screenshots nach `claude/daten/story72/`,
  vorher/nachher).

## Tests (mindestens)

- f und P: Ruhe → P = 0; konstante Beschleunigung → P = m·f·v nachgerechnet; vor der ersten Ruhe → P = 0; Anschlag → P = 0.
- v bit-identisch zu heute (bestehende `VelocityTrackerTest` grün, dazu ein Vergleich über eine aufgezeichnete
  Hanteltraining-CSV als Testdatei unter den Test-Ressourcen: v vorher = v nachher).
- Gewicht-Parsen: „42,5“, „1,25“, „0“, „300,01“, „,5“, leer, mehr als 2 Nachkommastellen.
- `MeasurementFile` Version 2: bit-gleich hin und zurück inkl. Gewicht und f; Version-1-Hanteltraining-Datei → unlesbar.
- CSV: Kopf mit Gewicht und Leistung, Spalte `P_W` mit 1 Nachkommastelle.
- Umschalter: genau eine Kurve sichtbar, Wechsel, Persistenz-Auflösung (reine Funktion).
- `YAxis`: Mindestbreite 200 für P. `ChartCursor.format` für P.

## Abnahmetests (Manfred, am S20 – nur Funktion; fachlich später im Kraftraum)

1. Hanteltraining öffnen: unten „Geschwindigkeit“ mit den Knöpfen „v“ (gewählt) und „P“. Kurve und Achse wie bisher.
2. „Gewicht der Hantel“ zeigt beim ersten Start 40,0 kg. Antippen → Ziffernfeld über dem Diagramm. 42,5 eingeben,
   Übernehmen → Knopf zeigt „42,5 kg“. „Abbrechen“ lässt den Wert unverändert. „0“ oder „350“ → Meldung, Feld bleibt offen.
3. App schließen und neu starten → weiterhin 42,5 kg und dieselbe Wahl v/P.
4. Messung starten: Gewicht-Knopf ist grau und reagiert nicht. Ein paar Züge mit dem Sensor, Stopp.
5. „P“ antippen → Überschrift „Leistung“, y „P [W]“, grüne Kurve; in Ruhe 0 W, beim Anheben positiv, beim Absenken negativ.
   „v“ antippen → zurück zur Geschwindigkeit. „P“ nochmals antippen ändert nichts (bleibt gewählt).
6. In die Kurve tippen → Kästchen zeigt t und den Wert der sichtbaren Kurve (bei P z. B. „+850 W“).
7. Gewicht auf 85 ändern → Meldung „Leistung neu berechnet mit 85,0 kg“, die P-Kurve ist etwa doppelt so hoch, v unverändert.
8. App neu starten → letzte Messung mit 85 kg und gleicher P-Kurve. Teilen → CSV hat „Gewicht;85,0 kg“ und Spalte `P_W`.
9. Default, Reaktivsprung und Rohwerte sehen aus und verhalten sich wie vorher.

## Nicht ändern

- **v:** Rechnung, Ruheerkennung, Reset (Ruhe, Drehraten-Anschlag), Lageprüfung und ihre Meldungen, Ereignisse und Logs –
  Werte bit-identisch.
- **Andere Profile** Default, Reaktivsprung, Rohwerte: Kurven, Knöpfe und deren Regel „mindestens eine sichtbar“, Achsen,
  Sprungerkennung und -tabelle, Kalibrierung, deren CSV- und `last_measurement.bin`-Inhalt.
- **Ablese-Linie** (Setzen, Ziehen, Ausblenden, Kästchenposition), **Zoom/Schwenken/Doppeltippen**.
- **Lebenslauf der letzten Messung** (Story 62): Schreiben beim Stopp, Löschen bei Start und Profilwechsel, Meldungen.
- **Sensor-Einstellungen** je Profil (Rate, 0x1F), Verbinden/Trennen, Status, Start/Stopp, Teilen-Ablauf (Teilen-Ordner).
- Farben der bestehenden Kurven, Optik „Tartan“ im Übrigen.

Ist eine Änderung an einem dieser Punkte unvermeidlich: im Plan melden, nicht umsetzen. Der Plan nennt zu jedem Punkt
die absichernden Tests oder dass es keine gibt.

## Out of Scope

- Leistung im Reaktivsprung (Story 73), Kennzahlen, Spitzen-Erkennung, zweite y-Achse.
- Änderungen an der Geschwindigkeitsrechnung (auch keine „Verbesserungen“).
- Gewicht je Athlet, Gewicht in der Meldezeile während der Messung, Gewicht für andere Profile.
