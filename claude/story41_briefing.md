# Story 41 – [A] Kalibrierung – Briefing

Stand 17.11.2026. Etappe 0.1 (Stories 38–43). Grundlage: `claude/story41_referenz.md` (Desktop, Story 34).

## Ziel

Die App bestimmt aus dem Sensor, wie er am Körper sitzt, und rechnet die Messwerte in ein Koordinatensystem um,
das zur Bewegung passt: Bewegungsrichtung, seitlich, vertikal – ohne Schwerkraft. Prinzip wie im Desktop
(Stillhalten → Hochachse, kurze Bewegung → Bewegungsrichtung), aber geführt mit festen Zeiten, mit echtem
Ruhetest und mit einer Bewegungsrichtung, die nicht verkehrt herum herauskommen kann.

## Fachliche Ausgangslage (aus dem Referenzauszug)

- Desktop: `MyAxis.calibrate`. Hochachse Z' = Mittel der stillen Werte g, normiert (zeigt nach **oben**).
  Bewegungsrichtung X' = waagrechter Anteil von (a − g) am **stärksten Einzelwert**. Y' = Z' × X'
  (rechtshändig; bei X' vorne, Z' oben zeigt Y' nach **links**).
- Anwendung je Messwert: ax' = X'·a, ay' = Y'·a, az' = Z'·a − |g|. In Ruhe alle ≈ 0.
- Schwächen im Desktop (werden hier **nicht** übernommen): Dauer per OK-Klick, kein Ruhetest, Richtung aus einem
  Spitzenwert (Abbremsen kann die Richtung umdrehen), Grenzen in Anzahl Messwerten (setzt 10 Hz voraus),
  beide Aufnahmen werden zeitlich vermischt, Erfolgsmeldung vor der Berechnung, keine Speicherung.
- Der Desktop wird nicht verändert.

## Regeln

### Anzeige
- Die Bezeichnungen bleiben **ax, ay, az, aRes** (wie im Desktop). Ohne Kalibrierung: Rohwerte wie bisher
  (az ≈ +1 g bei flach liegendem Sensor). Mit Kalibrierung: umgerechnete Werte, **ohne Schwerkraft**
  (ax = Bewegungsrichtung, ay = seitlich, az = vertikal minus |g|), aRes = √(ax² + ay² + az²) der umgerechneten Werte.
- Keine Umschaltung auf Rohwerte.
- Statuszeile Kalibrierung: „Kalibrierung: keine" bzw. „Kalibriert am TT.MM. um HH:MM (Schwerkraft 1,00 g)".
- Knöpfe „Kalibrieren" (nur wenn verbunden) und „Kalibrierung löschen" (nur wenn kalibriert).
- Die Statistik aus Story 40 bleibt unverändert.

### Ablauf (geführt, ohne Klicks während des Ablaufs)
1. „Kalibrieren" → Hinweis „Sensor so anbringen, wie er verwendet wird. Gleich 3 Sekunden still halten."
   Kurzer Vorlauf (z. B. 2 s Countdown), dann **Phase Still**: 3 s Countdown „Still halten … 3 – 2 – 1".
2. Prüfung Still (siehe unten). Bei Fehler: Meldung mit Grund, Ablauf endet, alte Kalibrierung bleibt.
3. **Phase Bewegung:** „Jetzt in Bewegungsrichtung bewegen" (höchstens 5 s). Die App erkennt den
   Bewegungsbeginn selbst und nimmt das kurze Fenster danach.
4. Berechnung, dann Ergebnis: Erfolg mit „Schwerkraft x,xx g, Bewegungsrichtung erkannt" oder Fehler mit Grund.
   Erst nach erfolgreicher Berechnung wird die neue Kalibrierung aktiv und gespeichert.
- Abbruch mit Meldung, wenn während des Ablaufs die Verbindung abreißt oder die App in den Hintergrund geht.
  Die alte Kalibrierung bleibt dann unverändert.
- Ein Knopf „Abbrechen" während des Ablaufs.

### Algorithmus
- Rohwerte (ohne Transformation) beider Phasen **nacheinander** in einer Zeitachse; keine Vermischung.
- **Still:** g = Mittelwert aller Werte der 3 s. Ablehnung, wenn
  - zu wenige Werte (weniger als 1,5 s Daten bei der gemessenen Rate, als Zeit formuliert),
  - irgendein Wert mehr als 0,1 g von g abweicht („Zu viel Bewegung – bitte still halten"),
  - |g| außerhalb 0,8 … 1,2 g („Schwerkraft unplausibel (x,xx g)").
  Z' = g / |g|.
- **Bewegung:** Bewegungsbeginn = erster Wert mit |a − g| > 0,1 g. Kein Beginn innerhalb 5 s →
  „Keine Bewegung erkannt". Waagrechter Anteil o = d − (d·Z')·Z' mit d = a − g. Richtung = **Mittel von o über
  die ersten 0,3 s ab Bewegungsbeginn** (Anfahren). Mindestens 2 Werte im Fenster. |Mittel| < 0,1 g →
  „Bewegung zu schwach oder zu senkrecht – bitte waagrecht in Bewegungsrichtung bewegen".
  X' = Mittel / |Mittel|.
- Y' = Z' × X', normiert.
- Anwendung je Messwert wie im Desktop: ax = X'·a, ay = Y'·a, az = Z'·a − |g|.
- Alle Grenzen als Konstanten in **Sekunden bzw. g**, nicht in Anzahl Messwerten (eine spätere andere Rate,
  Story 47, darf nichts brechen): `STILL_DURATION_S = 3.0`, `STILL_MIN_DATA_S = 1.5`, `MOVEMENT_TIMEOUT_S = 5.0`,
  `ACCEL_WINDOW_S = 0.3`, `MOVEMENT_THRESHOLD_G = 0.1`, `GRAVITY_MIN_G = 0.8`, `GRAVITY_MAX_G = 1.2`.
- Kalibrierlogik als reines Kotlin ohne Android-Abhängigkeit (wie der Parser in Story 40), mit Unit-Tests.

### Speicherung der Kalibrierung
- Die Kalibrierung (X', Y', Z', |g|, Zeitpunkt) wird lokal gemerkt (z. B. `SharedPreferences`) und gilt nach
  Neustart der App weiter, bis neu kalibriert oder gelöscht wird. Keine Messdaten speichern.
- Beim Start mit gespeicherter Kalibrierung: Statuszeile zeigt sie an; Log-Zeile mit den Werten.
- Ungültige oder unlesbare gespeicherte Kalibrierung: nicht verwenden, Meldung und Log mit Grund (nicht still).

### Logging
`CALIB` mit Phase, Anzahl Werte, g, |g|, Abweichung max., Bewegungsbeginn, Fensterwerte, X'/Y'/Z', Ergebnis
oder Ablehnungsgrund. Beim Start: geladene Kalibrierung.

### Version
`versionCode = 41`, `versionName = "0.1 (41)"`.

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Repo:** Stand `v40`, `git status` sauber.
- **V2 Ablauf in der App:** Wo hängt sich die Kalibrierung ein (ViewModel, Zustände), wie wird die Rohwert-Folge
  beider Phasen gesammelt, wie läuft der Countdown, wie wird abgebrochen (Trennen, Hintergrund, „Abbrechen")?
- **V3 Speicherung:** Wie und wo wird die Kalibrierung gemerkt; Format; Verhalten bei unlesbaren Daten.
- **V4 Unit-Tests:** Liste mit synthetischen Daten, mindestens: flach liegend; schräg/gekippt montiert;
  Bewegung vorwärts mit **stärkerem Abbremsen als Anfahren** (Richtung muss vorwärts bleiben); Wackeln beim
  Stillhalten → Ablehnung; keine Bewegung → Ablehnung; nur senkrechte Bewegung → Ablehnung; |g| unplausibel;
  zu wenige Werte; Transformation in Ruhe ≈ 0; Ergebnis unabhängig davon, ob 10 Hz oder 100 Hz Daten
  (gleiche Zeitdauern).
- **V5 Rechtshändigkeit/Vorzeichen:** Bestätige mit einem Zahlenbeispiel: Sensor flach, Bewegung nach vorne
  → ax > 0 beim Anfahren; Bewegung nach links → ay > 0; nach oben → az > 0.

Plan nach `claude/story41_plan.md`. **Erst nach Freigabe weiter.**

## Umsetzung (nach Freigabe)

1. Code und Unit-Tests.
2. `gradlew test`, `installDebug` aufs S20.
3. Was ohne Bewegung prüfbar ist, am Gerät prüfen (Anzeige „Kalibrierung: keine", Knöpfe, Abbruch bei
   „Abbrechen"). Mit Sensor: Ablauf einmal selbst durchspielen ist nicht möglich – das macht Manfred.
4. Nicht committen. Bericht `claude/story41_bericht.md` mit der Anleitung für die Abnahmetests.

## Abnahmetests (Manfred, mit Sensor)

1. **Ohne Kalibrierung:** Verbinden. „Kalibrierung: keine". Sensor flach am Tisch: az ≈ +1,00, ax/ay ≈ 0
   (Rohwerte wie bisher).
2. **Kalibrieren flach:** Sensor flach am Tisch, „Kalibrieren". Still liegen lassen, bis „Jetzt bewegen" kommt,
   dann den Sensor zügig ein Stück **nach vorne** schieben. Erfolg mit Schwerkraft ≈ 1,00 g.
   Statuszeile „Kalibriert am … um …".
3. **Ruhetest:** Sensor liegt still: ax, ay, az ≈ 0,00, aRes ≈ 0,00.
4. **Achsentest:** Sensor nach vorne schieben → ax schlägt beim Anfahren positiv aus. Nach links → ay positiv.
   Anheben → az positiv.
5. **Abbremsen:** Neu kalibrieren, dabei langsam anfahren und hart abstoppen. Danach nach vorne schieben →
   ax beim Anfahren weiterhin **positiv** (Richtung nicht verkehrt).
6. **Schräg:** Sensor schräg oder hochkant halten bzw. hinlegen, kalibrieren (still, dann in die gewünschte
   Richtung bewegen). Ruhe ≈ 0, Bewegung in diese Richtung → ax positiv.
7. **Wackeln:** Während „Still halten" den Sensor bewegen → „Zu viel Bewegung – bitte still halten",
   die vorige Kalibrierung bleibt.
8. **Keine Bewegung:** Nach „Jetzt bewegen" nichts tun → nach 5 s „Keine Bewegung erkannt".
9. **Nur senkrecht:** Nach „Jetzt bewegen" nur anheben → „Bewegung zu schwach oder zu senkrecht …".
10. **Merken:** App mit „Zurück" schließen, neu öffnen, verbinden → Statuszeile zeigt die Kalibrierung weiter,
    Ruhe ≈ 0.
11. **Löschen:** „Kalibrierung löschen" → „Kalibrierung: keine", wieder Rohwerte (az ≈ +1).
12. **Abbruch:** Während der Kalibrierung „Abbrechen" bzw. Home-Taste → Meldung, vorige Kalibrierung bleibt.

Danach bitte Claude Code die `CALIB`-Zeilen aus `logcat` auswerten lassen (`claude/story41_messung.md`).

## Out of Scope

- Lagenachführung, wenn der Sensor nach der Kalibrierung kippt (Prinzip der Methode).
- Kalibrierbefehle an den Sensor (keine Befehle an den Sensor).
- Umschaltung Roh/kalibriert, neue Achsbezeichnungen, Kurve, Start/Stopp (Story 42), Messdaten speichern.
- Änderungen am Desktop.

## Entscheidungen

- 17.11.2026: Hochachse ohne Schwerkraft (wie Desktop); Ruhetest erwartet alle Achsen ≈ 0
  (ersetzt „Hochachse ≈ 1 g" im Backlog).
- 17.11.2026: Kalibrierung wird gemerkt (über Pausen und App-Neustart), mit Anzeige des Zeitpunkts und
  „Kalibrierung löschen".
- 17.11.2026: Geführter Ablauf mit Countdown statt OK-Klicks.
- 17.11.2026: Bewegungsrichtung aus dem Mittel der Anfahrphase (0,3 s), nicht aus dem Spitzenwert.
- 17.11.2026: Bezeichnungen ax, ay, az, aRes bleiben; nach Kalibrierung werden die umgerechneten Werte angezeigt.
  Keine Umschaltung auf Rohwerte.
- 17.11.2026: Zeitgrenzen in Sekunden (Rate-unabhängig, wegen Story 47).
