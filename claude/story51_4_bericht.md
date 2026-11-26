# Story 51 – Geschwindigkeit der Hantelstange – Bericht

Stand 26.11.2026, 08:15. Version 57 (Dev) ist auf dem S20 installiert. Kein Commit (macht Manfred).

## Zusammenfassung

- Umsetzung fertig, alle Unit-Tests grün. Mess-Test gegen Tabelle V1 stimmt.
- Nachtrag 1 (Ruheschwelle 0,12 g): nachgerechnet, Bedingungen nicht erfüllt → bleibt 0,1 g.
- Nachtrag 2 (Versionsanzeige ohne „(Rel)“): umgesetzt.
- Nachtrag 4 (Drehraten-Anschlag → v = 0 bis zur Ruhe): nachgerechnet, Bedingungen erfüllt, eingebaut in
  Version 57. Funktionstest am S20 bestanden (2. Versuch).
- Gerätefreigabe zum Holen von Dateien (S20, Tab A → `claude/daten/`): umgesetzt per Hook, geht mit dem Commit.
- Abnahme am S20: **1–8 bestanden** (3 und 4 als Funktionstest; Vorgehen geändert, siehe unten).
- Die fachliche Abnahme folgt im Kraftraum. Offene Punkte dafür: siehe „Offen für den Kraftraum“.

## Änderungen (Version 56)

- **Neu `measurement/VelocityTracker.kt`:** Berechnet die senkrechte Geschwindigkeit v je Wert, kausal
  (nichts wird nachträglich korrigiert). Erkennt Ruhe bei |w| < 100 °/s und ||a| − 1| < 0,1 g für mindestens
  0,25 s. g_Ruhe ist das Mittel von a·u über die ganze Ruhe. Die Lage wird gleitend über die letzten 0,25 s
  geprüft, Grenze 10°. Δt = 1/gewählte Rate.
- **`SensorViewModel`:** Startet den Tracker beim Messbeginn im Hanteltraining. Loggt Ruhe-Start/-Ende und die
  Lageprüfung (`VEL …`). Ist die Lage unsicher, erscheint die Meldung „Lage des Sensors unsicher – kurz ganz
  ruhig ablegen“; sie verschwindet, wenn die Lage wieder stimmt. Gab es in einer Messung keine Ruhe, bekommt die
  Stoppmeldung den Zusatz „keine Ruhe erkannt – vor dem Zug kurz ruhig halten“.
- **Kurven:** AV/AH entfernt, neu `V` (Button „Z“, blau, CSV-Spalte `v_m/s`). `Curve.csvColumn` ist neu.
- **Seitenleiste Hanteltraining:** Überschrift „Geschwindigkeit“ und Z-Button. Der Button ist fest ausgewählt und
  reagiert nicht auf Antippen. XY fällt weg.
- **y-Achse** im Hanteltraining: „v [m/s]“.
- **CSV:** Kopfzeile „Geschwindigkeit“ mit der Formel und den Schwellen. Die Kopfzeile „Lageformel“ entfällt.
- `DisplayStore`: Beim ersten Start sind ARES und V sichtbar.
- `YAxis`/`AccelChart`: nur Kommentare und Log-Text ohne „g“.
- Version 56, `CLAUDE.md` um den Abschnitt „Workflow“ ergänzt.

## Tests

- Neu `VelocityTrackerTest` (10 Tests): Ruhe ergibt 0; vor der ersten Ruhe ist v = 0; lineare Geschwindigkeit;
  kein Drift bei g ≠ 1; 24 Werte sind keine Ruhe, 25 schon; Werte vor der Bestätigung bleiben integriert; eine
  kurze Ruhe setzt zurück; Felder von RestEnd; Lage 5° ist ok, 20° unsicher; die Lage fängt sich in einer
  laufenden Ruhe.
- Neu `VelocityEvaluation` (Mess-Test, `@Ignore`, nur auf Anforderung). Schreibt
  `claude/daten/story51_auswertung.csv`.
- Angepasst: `DisplayStoreTest`, `CurveVisibilityTest`, `RecordingTest`, `CsvExportTest`,
  `LastMeasurementStoreTest`, `MeasurementFileTest`. Neu darin: Eine Hanteldatei aus v55 ist unlesbar.
- `gradlew test`: alles grün.

## Mess-Test gegen Tabelle V1

Der Kotlin-Tracker liefert dieselben Spitzen wie die Python-Nachrechnung im Plan, alle innerhalb ±0,01 m/s.
Beispiele: 17-02 ergibt 2,04 / 2,07 / 2,25 / 2,11 / 1,97, und 17-07 ergibt 3,26 / 2,91 / 2,86. Auch die
Lagemeldungen sind gleich: In 17-18 ist die Lage ab 6,51 s unsicher und ab 7,99 s wieder ok. In 10-19 ist sie ab
3,61 s unsicher und ab 17,59 s wieder ok.

Ein Unterschied: Der Mess-Test zählt eine Ruhe, die am Dateiende noch läuft, nicht mit. Deshalb steht je Datei
eine Ruhe weniger als in der Plan-Tabelle. Die Spitzen sind davon nicht betroffen.

## Erster Ausstoß fehlt in 17-02 und 17-04

Laut Auswertung im Design-Chat fehlt in 17-02 der Ausstoß mit 1,95 m/s (bei ≈ 13 s). Der Grund: Die Ruhe in
Schulterlage wird mit den freigegebenen Schwellen nicht erkannt.

- **17-02:** Ruhig sind höchstens **0,20 s am Stück** (12,44–12,67 s), nötig wären 0,25 s. Unterbrochen wird es
  durch das Abfangen der Stange: |a| = 1,111 g, knapp über der Grenze von 1,1 g. Ohne Ruhe läuft v weiter und
  steht beim Beginn des Ausstoßes bei −0,46 m/s statt bei 0. Der Buckel kommt nur auf **1,60 m/s** (statt ≈ 1,95)
  und taucht deshalb nicht in der Liste (> 1,2 ab Ruhe-Ende) auf.
- **17-04 (≈ 13–14 s):** Nach dem Fangen dreht sich die Stange noch mit 100–200 °/s. Ruhig sind höchstens
  **0,12 s am Stück**. v steht beim Start bei −0,38 m/s, und die Spitze erreicht nur **1,40 m/s**.
- **Mit anderen Schwellen** (nur nachgerechnet, nicht eingebaut):
  - 0,12 g statt 0,1 g: 17-02 wird erkannt (Ruhe 0,33 s, Spitze 1,97 m/s).
  - 17-04 bräuchte 0,15 g **und** 0,15 s (Spitze 2,06 m/s).
  - Lockerere Schwellen machen aber falsche Ruhen wahrscheinlicher (siehe V2 im Plan).
- **Schwellen nicht geändert.** Manfred hat dazu Nachtrag 1 gegeben (siehe unten).

## Nachtrag 1: Ruheschwelle 0,12 g (Manfred, 25.11.) – nicht übernommen

Auftrag: 0,12 g statt 0,1 g nur, wenn die Nachrechnung mit `VelocityEvaluation` über alle Trainingsdateien
(ohne 17-21 und 17-24) zeigt: keine zusätzliche falsche Ruhe, alle Spitzen der Hauptzüge unverändert
(±0,02 m/s), 17-02 erster Ausstoß erkannt. Sonst bei 0,1 g bleiben.

Nachgerechnet mit dem Kotlin-Tracker, einmal mit 0,1 g und einmal mit 0,12 g (sonst alles gleich):

- **17-02 erster Ausstoß:** wird erkannt (Ruhe ab 12,44 s, 0,33 s lang; Spitze 1,99 m/s bei 13,38 s). ✔
- **Ruhen:** 123 statt 109, also 14 mehr. Mindestens eine davon ist falsch: 17-18 bei 19,80 s (0,25 s,
  g_Ruhe 0,946, Lage 5,6°). Sie erzeugt einen neuen Buckel mit 1,22 m/s, den es vorher nicht gab. ✘
- **Spitzen,** die sich um mehr als 0,02 m/s ändern (m/s, 0,1 g → 0,12 g):

  | Datei | Spitze bei | 0,1 g | 0,12 g | Δ |
  |---|---|---|---|---|
  | 17-14 | 14,26 s | 2,91 | 2,99 | +0,08 |
  | 17-14 | 42,82 s | 2,07 | 2,01 | −0,06 |
  | 17-18 | 7,98 s | 1,45 | 1,38 | −0,07 |
  | 17-18 | 15,48 s | 2,25 | 2,31 | +0,06 |
  | 17-18 | 28,86 s | 2,18 | 2,24 | +0,06 |
  | 17-18 | 32,62 s | 2,21 | 2,16 | −0,05 |
  | 17-18 | 45,38 s | 2,29 | 2,26 | −0,03 |
  | 17-18 | 53,54 s | 1,64 | 1,69 | +0,05 |

  In 17-02 ändern sich zwei Spitzen um genau 0,02 (Rundung). 17-04, 17-07, 17-11, 10-08 und 10-19 bleiben
  gleich (höchstens 0,01). ✘

  Grund: Mit 0,12 g beginnen Ruhen etwas früher und enden etwas später, z. B. 17-14 Ruhe bis 13,61 s statt
  13,50 s. Damit ändern sich g_Ruhe und der Startpunkt der Integration.
- **Ergebnis:** Bedingungen nicht erfüllt. `REST_ACCEL_G` bleibt **0,1 g**, die CSV-Kopfzeile nennt
  weiterhin 0,10 g. 17-04 bleibt wie es ist (wie beauftragt).
- Die Auswertung `claude/daten/story51_auswertung.csv` ist wieder die mit 0,1 g. `@Ignore` ist wieder gesetzt.

## Nachtrag 2: Versionsanzeige ohne „(Rel)“ (Manfred, 25.11.)

- Release-Builds zeigen nur die Nummer, Dev-Builds „56 (Dev)“. Es gibt jetzt eine einzige Stelle dafür
  (`versionLabel`), die überall verwendet wird:
  - Logo-Tooltip: „WiMa Accelerate, Version 56“ bzw. „WiMa Accelerate, Version 56 (Dev)“. Vorher stand dort
    „…, Version 56, Dev“. Die Schreibweise der Dev-Variante ist jetzt gleich wie im Log und in der CSV.
  - Log beim Start: `App started, version 56 (Dev)` bzw. `version 56`.
  - CSV-Kopf „App“: „Accelerate 56 (Dev)“ bzw. „Accelerate 56“.
- `versionVariant` ist weggefallen (nicht mehr gebraucht). `AppVersionTest` angepasst.
- `CLAUDE.md`: Die Versionsregel nennt jetzt „Accelerate N“ (Release) bzw. „Accelerate N (Dev)“.
- `gradlew test`: alles grün. Auf dem S20 ist ein Debug-Build installiert; geprüft: Log zeigt
  `version 56 (Dev)`. Einen Release-Build hat Claude Code nicht gebaut (die Signatur ist Manfreds Sache).

## Falsche Ruhe beim gleichmäßigen Absenken (Abnahme 3, 1. Versuch)

Manfred, 25.11.: Beim ersten Versuch von Abnahme 3 wurde **langsam und gleichmäßig abgesenkt**. „Das Nullsetzen
scheint nicht ideal zu sein.“ Manfred will das mit dem Design-Chat durchdiskutieren. Danach geändertes
Vorgehen (siehe unten): fachliche Prüfung im Kraftraum; der Code bleibt unverändert.

Befund (Details unter „Abnahme 3, Ablauf“):
- Bei gleichmäßiger Bewegung misst der Sensor dasselbe wie in Ruhe (|a| ≈ 1 g, |w| klein). Die Ruheerkennung
  greift (hier 0,38 s und 0,40 s, über der Mindestdauer 0,25 s) und setzt v = 0, obwohl die Stange noch
  abwärts läuft.
- Das Abbremsen am Ende wird danach als Geschwindigkeit nach oben integriert: zweiter Buckel +0,7 bis
  +1,4 m/s nach jedem Zug, bis die echte Ruhe v wieder auf 0 setzt.
- Zusätzlich wird g_Ruhe aus der falschen Ruhe genommen (0,976 statt 1,013), was v weiter verfälscht
  (≈ 0,36 m/s²).

Mögliche Ansätze, nur als Stichworte für die Diskussion (nicht nachgerechnet, nicht eingebaut):
- Eine Ruhe nur gelten lassen, wenn g_Ruhe nahe am bekannten Wert liegt (hier 1,013 aus den echten Ruhen bzw.
  der Kalibrierung).
- Längere Mindestdauer der Ruhe (Nachteil: kurze echte Ruhen wie die Schulterlage in 17-02 gehen verloren,
  siehe Nachtrag 1).
- Nicht kausal: v im Nachhinein zwischen zwei Ruhen korrigieren (z. B. Restfehler linear verteilen) statt
  hart auf 0 zu springen.
Jeder Ansatz müsste vorher mit `VelocityEvaluation` über die Trainingsdateien nachgerechnet werden.

## Änderung des Vorgehens (Manfred, 25.11.)

Am S20 nur noch reine Funktionstests (3, 4, 5, 7, 8). Die fachliche Abnahme (Geschwindigkeit, Ruheerkennung,
falsche Ruhe beim Absenken) erfolgt im Kraftraum mit einem Testprotokoll. Kein Nachtrag 3, keine
Schwellenänderung.

## Einordnung der Befunde nach Sensorort (laut `claude/daten/messprotokoll20261123.md`)

Nur eingeordnet, nicht neu gerechnet. Maßgeblich ist die Stange; das Handgelenk ist nur Vergleich.

| Befund | Datei / Test | Sensor | Übung |
|---|---|---|---|
| Falsche Ruhe aus V2 (6,3 s, Lage 19,7°, Scheinbuckel 1,45 m/s) | 17-18 | **Handgelenk** | Stoßen |
| Nachtrag 1: neue falsche Ruhe bei 19,8 s (Buckel 1,22 m/s) | 17-18 | **Handgelenk** | Stoßen |
| Nachtrag 1: Spitzen ändern sich um 0,05–0,07 m/s | 17-18 | **Handgelenk** | Stoßen |
| Nachtrag 1: Spitzen ändern sich um +0,08 / −0,06 m/s | 17-14 | **Handgelenk** | Reißen |
| Verpasste Ruhe in Schulterlage (erster Ausstoß fehlt) | 17-02, 17-04 | **Stange** | Stoßen |
| Falsche Ruhe bei gleichmäßigem Absenken (Abnahme 3, 1. Versuch) | S20-Test | **in der Hand** | Anheben |

Folgerungen:
- **Alle bisher gefundenen falschen Ruhen stammen nicht von der Stange** (Handgelenk oder Hand).
- **Nachtrag 1, nur die Stangendateien** (17-02, 17-04, 17-07, 17-11) aus derselben Rechnung: Keine Spitze ändert
  sich um mehr als 0,02 m/s, kein neuer Buckel; in 17-02 wird der erste Ausstoß erkannt. Mit 0,12 g kommen
  dort aber auch zusätzliche kurze Ruhen dazu (17-02 bei 27,90 s; 17-04 bei 16,81 s; 17-07 bei 34,00 s;
  17-11 bei 11,54 / 30,29 / 40,95 s), drei davon mit auffällig kleinem g_Ruhe (0,955–0,976). Sie haben in
  diesen Daten keine Spitze verändert; ob sie echt sind, ist nicht geprüft. Die Schwelle bleibt 0,1 g
  (Entscheidung Manfred).
- **Das Problem an der Stange ist die verpasste Ruhe in Schulterlage** (17-02, 17-04), nicht die falsche Ruhe.

## Offen für den Kraftraum

Fachliche Prüfung mit Testprotokoll, Sensor an der **Stange** (maßgeblich).

1. **Falsche Ruhe bei gleichmäßiger Bewegung.** Bisher nur mit Sensor am Handgelenk (17-14, 17-18: V2 und
   Nachtrag 1) und in der Hand (Abnahme 3, 1. Versuch) gesehen, **an der Stange noch nie**. Zu prüfen: Tritt sie
   an der Stange auf, z. B. beim langsamen, gleichmäßigen Absenken oder Ablegen nach dem Zug? Erkennbar am
   zweiten Buckel nach oben nach dem Zug bzw. im Log an einer kurzen Ruhe mitten in der Bewegung mit g_Ruhe
   deutlich unter dem Wert der echten Ruhen. Mögliche Ansätze stehen im Abschnitt „Falsche Ruhe beim
   gleichmäßigen Absenken“.
2. **Verpasste Ruhe in Schulterlage beim Stoßen.** Gesehen **an der Stange** (17-02, 17-04): Der erste Ausstoß
   fehlt bzw. ist zu niedrig, weil die Ruhe in Schulterlage kürzer als 0,25 s ist (17-02) oder die Stange sich
   noch dreht (17-04). Zu prüfen: Wie oft passiert das, und reicht eine kurze bewusste Pause in Schulterlage?
   Nachtrag 1 (0,12 g) hätte 17-02 gelöst, bringt aber an der Stange zusätzliche kurze Ruhen (ungeprüft) und
   am Handgelenk geänderte Spitzen und eine falsche Ruhe.
3. **Lage-Meldung verschwindet** nach dem Ablegen (Abnahme 4): Auf dem Gerät nicht gesehen, nur per Unit-Test
   und Mess-Test 10-19. Bei Gelegenheit beobachten, falls die Meldung im Training erscheint.

## Änderung Gerätefreigabe (Manfred, 25.11.) – geht mit dem Commit von Version 56

S20 (RF8NA2TFH2Y) und Tab A (R52N9002ZVV) sind Inselgeräte ohne private Daten. Von diesen beiden darf Claude Code
Dateien holen (`adb -s <serial> pull`, `adb -s <serial> exec-out run-as at.wima.accelerate cat …`), Ziel nur
`claude/daten/`. Für alle anderen Geräte bleibt Holen verboten.

- **Abweichung (von Manfred freigegeben):** Die allgemeine Deny-Regel lässt sich nicht verengen, weil die
  Muster kein „außer“ kennen und Deny vor Allow geht. Deshalb: Die Deny-Regeln `*adb* pull*` (Bash und
  PowerShell) sind entfernt. Neu ist der PreToolUse-Hook `.claude/hooks/adb_fetch_guard.py` (Bash und
  PowerShell). Er blockiert jeden Befehlsteil mit `pull` oder `run-as` (außer `git …`), wenn
  - kein `-s` oder ein anderes Gerät als die beiden genannt ist,
  - bei `pull` das Ziel (letztes Argument) nicht unter `claude/daten/` liegt oder `..` enthält,
  - `run-as` nicht genau `run-as at.wima.accelerate cat …` mit Umleitung `>` nach `claude/daten/` ist.
  Kann der Hook nicht laufen oder die Eingabe nicht lesen, sperrt er (fail closed, `|| exit 2`).
- Die übrigen Deny-Regeln (`push`, `rm` in `adb shell`, `settings put`, `reboot`) bleiben.
- Vorab getestet mit 18 Fällen (erlaubt; kein `-s`; fremdes Gerät; zwei `-s`; falsches Ziel; `..`; kein Ziel;
  `run-as` ohne Umleitung; `run-as … ls`; fremde App; Befehlskette; `git pull`; unlesbare Eingabe): alle wie
  erwartet.
- Im Betrieb bestätigt: Der Hook war sofort aktiv. Er sperrt auch Befehle, die „pull“ oder „run-as“ nur als
  Text enthalten (z. B. ein Skript, das diesen Bericht bearbeitet). Das ist ein harmloser Fehlalarm in die
  sichere Richtung; solche Textänderungen macht Claude Code mit dem Edit-Werkzeug.
- `CLAUDE.md`: Abschnitte „Device“ und „Workflow“ angepasst.

## Korrektur zum Plan

- **23.11. 17-21:** laut Protokoll „Stange rotieren“, nicht „Schütteln oder Werfen“, wie der Plan vermutet hat.
  Die Drehrate erreicht den Anschlag von 2000 °/s. Kein Hantelzug, wird nicht ausgewertet.

## Abnahme (S20, Version 56)

| Nr | Test | Ergebnis |
|---|---|---|
| 1 | 10 s ruhig auf dem Tisch | **bestanden** |
| 2 | Anheben ×1 | **bestanden** |
| 3 | Anheben ×3 | **bestanden als Funktionstest** (Wiederholung 14:27); falsche Ruhe beim gleichmäßigen Absenken → „Offen für den Kraftraum“ |
| 4 | Schütteln → Lage-Meldung, ablegen → weg | **bestanden als Funktionstest** (Manfred), siehe Ablauf |
| 5 | Messung ohne Ruhe → „keine Ruhe erkannt“ | **bestanden** |
| 6 | Update mit Hanteldatei aus v55 | **bestanden** |
| 7 | Teilen: Spalte `v_m/s` und Kopfzeile; Default unverändert | **bestanden** |
| 8 | logcat nachvollziehbar, kein FATAL | **bestanden** |

**Abnahme 1, Ablauf (25.11., 14:20, 200 Hz):** Sensor ruhig auf dem Tisch, 13,8 s gemessen (2760 Werte).
Log: `VEL rest start t_s=0.00 n=1` (Ruhe bestätigt nach 0,25 s, gilt ab Beginn), `VEL summary rests=1
attitude_uncertain=false`. Keine Lage-Meldung, kein Zusatz „keine Ruhe erkannt“. Bildschirm: V liegt die ganze
Messung bei 0,0 m/s.

**Abnahme 2, Ablauf (25.11., 14:23, 200 Hz):** Ein Vorversuch um 14:22:57 lief mit falsch liegendem Sensor
(Lagewinkel 101°, g_Ruhe −0,21). Die Meldung „Lage des Sensors unsicher“ kam richtig, die Messung wurde verworfen.
Gültige Messung 14:23:33, 6,4 s: Ruhen bei 0–0,89 s, 0,93–2,76 s und ab 3,87 s, Lage 0,7–1,4°, keine
Lage-Meldung. Bildschirm: ein Buckel mit Spitze ≈ 5,6 m/s bei ≈ 3,2 s. Danach fällt v auf ≈ −2 m/s, bleibt bis
zur Ruhe bei ≈ −1 m/s und springt bei der Ruhe (≈ 4,1 s, bestätigt nach 0,25 s) auf 0. Das ist so gewollt
(kausal, keine Korrektur im Nachhinein). Kleine Delle −0,15 m/s bei ≈ 1 s (kurze Unterbrechung der Ruhe).
Manfred: Spitze realistisch.

**Abnahme 3, Ablauf (25.11., 200 Hz, Sensor in der Hand):**
- **1. Versuch 14:24:55, 19,9 s – von Manfred nicht bestanden.** Spitzen ≈ 3,1 / 4,7 / 4,3 m/s. Nach jedem Zug
  ein zweiter Buckel nach oben (+1,2 / +1,4 / +0,7 m/s), dann Sprung auf 0 bei der Ruhe. Log: 10 Ruhen, davon
  mehrere kurze mitten in der Bewegung, z. B. nach Zug 1: 2,55–2,93 s (g_Ruhe 1,002) und 3,22–3,62 s
  (g_Ruhe **0,976**). Die echten Ruhen haben g_Ruhe 1,013–1,014.
  Erklärung: Bewegt sich der Sensor gleichmäßig (z. B. langsames Absenken), misst er dasselbe wie in Ruhe
  (|a| ≈ 1 g, kaum Drehung). Die App erkennt dann eine Ruhe, setzt v = 0, obwohl die Stange noch abwärts
  läuft. Das Abbremsen unten wird danach als Geschwindigkeit nach oben integriert → zweiter Buckel. Dazu kommt
  das zu kleine g_Ruhe (0,976 statt 1,013, ≈ 0,36 m/s² Fehler). Das ist die „falsche Ruhe“ aus V2 im Plan.
- **Wiederholung 14:27:04, 10,8 s – plausibel.** Spitzen ≈ 2,6 / 4,5 / 4,4 m/s, beim Absenken negativ
  (≈ −1,4 / −3,2 / −3,3 m/s), Rest −0,1 bis −0,5 m/s, dann 0 bei der Ruhe. Log: 4 Ruhen, alle echt
  (g_Ruhe 1,013), keine Ruhe in der Bewegung, Lage ≤ 0,7°.

**Abnahme 4, Ablauf (25.11., 200 Hz):** Die Lageprüfung meldet nicht „Sensor schräg“, sondern „Sensor
verrechnet sich bei seiner Lage“ (u aus roll/pitch passt nicht zur Richtung von a). Die erste Anleitung (schräg
halten) war deshalb falsch: 14:39:41, 14:40:03, 14:40:16 schräg gehalten, Lagewinkel 0,1–1,1°, zu Recht keine
Meldung. 14:41:45 rund 6 s wild geschüttelt: danach 0,5°, zu Recht keine Meldung. Der Fehlzustand lässt sich von
Hand nicht verlässlich erzeugen.
- **Erscheinen:** auf dem S20 gesehen beim Vorversuch zu Abnahme 2 (14:22:57): `VEL attitude uncertain
  t_s=0.25 angle_deg=101.5`, Meldung „Lage des Sensors unsicher – kurz ganz ruhig ablegen“.
- **Verschwinden:** nur per Unit-Test („Lage fängt sich in einer laufenden Ruhe“) und Mess-Test 10-19
  (unsicher ab 3,61 s, ok ab 17,59 s). Auf dem Gerät nicht gesehen → „Offen für den Kraftraum“.
- Manfred: als Funktionstest bestanden.

**Abnahme 5, Ablauf (25.11., 200 Hz):** Erster Versuch 14:43:56: gegen Ende doch kurz ruhig (Ruhe ab 6,10 s),
daher normale Stoppmeldung – richtig. Zweiter Versuch 14:44:19, 3,1 s ständig bewegt: `VEL summary rests=0`,
Meldung `[error] 624 Werte · 3,1 s · 199,6 Hz – keine Ruhe erkannt – vor dem Zug kurz ruhig halten`. Auf dem
Bildschirm (eine Zeile, mit „…“ gekürzt) „… – keine Ruhe erka…“, V die ganze Zeit 0.

**Abnahme 7a, Hanteltraining (25.11., 14:51, 200 Hz):** 4,0 s gemessen (ruhig, anheben, ruhig), geteilt.
Log: `SHARE file name=accelerate_2026-11-25_14-51-29_hanteltraining_200Hz.csv rows=806 bytes=74054 non_finite=0`.
Datei von Claude Code selbst geholt (erstmals mit der neuen Gerätefreigabe, 74 054 Bytes, gleich wie im Log):
- Kopf: `App;Accelerate 56 (Dev)` (Nachtrag 2), `Kalibrierung;nicht verwendet`, Zeile `Geschwindigkeit` mit
  Formel und Schwellen „100 °/s … 0,10 g … 0,25 s“ (Nachtrag 1: tatsächlicher Wert 0,10 g), keine Zeile
  „Lageformel“.
- Letzte Spalte `v_m/s`, 792 Zeilen. v = 0 bis 1,58 s (erste Ruhe endet bei Index 317 = 1,585 s, im Log
  gerundet 1,59), Spitze 1,15 m/s bei 1,79 s, Minimum −0,21 m/s bei 2,08 s, ab Bestätigung der zweiten Ruhe
  (2,30 + 0,25 s) wieder 0.

**Abnahme 7b, Default (25.11., 14:52, 200 Hz):** Profil Default gewählt (`VIEW change from=barbell
to=default`), 5,0 s gemessen, geteilt, Datei `accelerate_2026-11-25_14-52-40_default_200Hz.csv` selbst geholt
(119 847 Bytes, gleich wie im Log). Kopf wie vor Story 51: Kalibrierung mit Datum, Schwerkraft und X'/Y'/Z',
keine Zeile „Geschwindigkeit“. Spalten `…;yaw_deg;X_g;Y_g;Z_g;XYZ_g` wie bisher (vgl. `CsvExportTest` in v55),
keine Spalte `v_m/s`. Einzige Änderung: `App;Accelerate 56 (Dev)` (Nachtrag 2).

**Abnahme 8 (25.11., 14:19–14:53):** logcat wurde bei der Installation um 14:19 geleert.
- Kein `FATAL EXCEPTION`; der Absturzspeicher (`logcat -b crash`) ist leer.
- Die App lief die ganze Abnahme im selben Prozess (PID 6629 von 14:19:24 bis zum Schluss), also kein
  Neustart.
- Keine Warnungen oder Fehler unter dem Tag `Accelerate`.
- `VEL`-Zeilen sind vorhanden und nachvollziehbar (start, rest start/end mit Dauer, g_Ruhe und Lage, attitude
  uncertain, summary). Sie passen zu den Abläufen von Abnahme 1–5 und 7 oben.
- Hinweis: Der Log-Speicher des Geräts ist während der Abnahme übergelaufen (älteste Zeile zuletzt 14:36). Die
  Zeilen davor wurden aber laufend bei jeder Abnahme gelesen und sind oben zitiert.

**Abnahme 6, Ablauf:** Manfred hat mit v55 im Hanteltraining 5,3 s gemessen (1056 Werte); die Datei
`last_measurement.bin` war mit 63 520 Bytes gespeichert. Danach v56 installiert und gestartet. Ergebnisse:
- Log: `LAST load unreadable reason=labels_mismatch detail=labels=2 curves=1 view=barbell … deleted=true`.
- Meldung auf dem Bildschirm: „Letzte Messung nicht lesbar – verworfen“.
- Die Datei ist gelöscht.
- `DISPLAY load visible=ares,v (first start: v)`.

## Nachtrag 4: Drehraten-Anschlag → v = 0 bis zur Ruhe (Manfred, 26.11.)

### Schritt 1: Nachrechnung (Tracker unverändert, Regel von außen angelegt)

Regel: Erreicht eine Achse der Drehrate |w| ≥ 1990 °/s, ist v = 0 ab diesem Wert bis zur nächsten bestätigten
Ruhe. Gerechnet über alle 17 Dateien in `claude/daten/` (vorübergehender Test, danach gelöscht).

**Bedingung 1 – alle Spitzen der Aufwärtsphasen unverändert (±0,01 m/s): erfüllt.** Alle Spitzen über 1,2 m/s
in allen Hantel-, Sprung- und Schüttel-Dateien sind gleich geblieben (Abweichung 0,000). Einzige Ausnahme ist
23.11. 17-21 („Stange rotieren“, kein Hantelzug, wird nicht ausgewertet). Dort fällt ein Buckel von 2,01 auf
0,08 m/s, weil die Drehrate schon vor der Spitze am Anschlag ist.

Größte Werte bis zur Spitze in den Kraftraum-Dateien (Stange): Drehrate je Achse höchstens 731 °/s (23.11.)
bzw. 685 °/s (25.11.), |a| höchstens 3,2 g (23.11.) bzw. 2,3 g (25.11.). Abstand zur Schwelle 1990 °/s also
mehr als 1250 °/s.

**Bedingung 2 – kein v < −5 m/s mehr in den Dateien vom 25.11.: erfüllt.**

| Datei 25.11. | Übung | Anschlag (Beginn–Ruhe, s) | Minimum v vorher | Minimum v nachher |
|---|---|---|---|---|
| 19-03-10 | Reißen | – | −2,13 | −2,13 |
| 19-09-56 | Stoßen | 67,84–71,55; 119,71–122,51 | −11,57 | −2,88 |
| 19-17-40 | Stoßen | 31,69–33,92; 75,07–75,94; 86,23–89,60; 135,53–137,37 | −17,30 | −2,94 |
| 19-24-21 | Stoßen | 30,81–32,27; 84,73–87,00 | −16,23 | −2,97 |

(14-51 und 14-52 vom 25.11. sind Abnahme-Dateien vom Tisch: kein Anschlag, Minimum −0,21 bzw. −0,70.)

Auffällig: In 19-17-40 gibt es vier Anschläge bei drei Wiederholungen. Der bei 75,07 s liegt **nach dem Umsetzen**
(Spitze 1,75 m/s bei 74,8 s, also vorher und unverändert), nicht beim Abwerfen. Bis zum Ausstoß (Spitze 1,83 m/s
bei 82,2 s) kommt eine Ruhe, der Ausstoß ist daher nicht betroffen. In 19-09-56 gibt es nur zwei Anschläge bei drei
Wiederholungen; das Minimum ohne Anschlag liegt dort bei −2,88 m/s.

Weitere Dateien: 24.11. 10-19 (geschüttelt) 2 Anschläge, Minimum −25,49 → −5,03; 10-08 kein Anschlag
(höchstens 1339 °/s), Minimum bleibt −21,30 (wildes Schütteln ohne Anschlag, nicht Gegenstand der Regel).

Ergebnis: beide Bedingungen erfüllt → eingebaut (Schritt 2).

### Schritt 2: Einbau (Version 57)

- **`VelocityTracker`:** Neue Konstante `SATURATION_DPS = 1990.0`. Erreicht eine Achse |wx|, |wy| oder |wz| diesen
  Wert, ist v = 0 ab diesem Wert und es wird nicht integriert, bis die nächste Ruhe bestätigt ist. Ruhe-Erkennung,
  g_Ruhe und Lageprüfung laufen dabei unverändert weiter. Neue Ereignisse `Saturated` (erster Wert am Anschlag)
  und `Resumed` (Wert, mit dem die Ruhe bestätigt wird).
- **`SensorViewModel`:** Log `VEL saturated t_s=… w_dps=… limit_dps=1990 (v = 0 until the next rest)` und
  `VEL resume t_s=… (rest confirmed)`. Nur im Log, nicht auf dem Bildschirm (Briefing).
- **CSV-Kopfzeile „Geschwindigkeit“:** ergänzt um „0 ab Drehrate ≥ 1990 °/s auf einer Achse bis zur nächsten Ruhe“.
- `VelocityEvaluation` listet zusätzlich je Datei das Minimum von v und die Anschlag-Abschnitte.
- Version 57.

**Tests:** Neu `VelocityTrackerTest.saturationGivesZeroUntilTheNextRestThenNormal`: 1989 °/s wird noch
integriert. Bei −1990 °/s (negativ zählt auch) ist v = 0, und es gibt genau ein `Saturated`. Danach bleibt v ohne
Ruhe 0, ohne weitere Ereignisse. Bei der Bestätigung der Ruhe kommt `Resumed`, danach wird wieder normal
integriert. `CsvExportTest` an die neue Kopfzeile angepasst. `gradlew test`: 208 Tests, alle grün.

**Mess-Test mit dem eingebauten Tracker:** Die Anschlag-Abschnitte und die Minima stimmen genau mit Schritt 1
überein. `story51_auswertung.csv` ist gegenüber Version 56 unverändert, bis auf den weggefallenen Buckel in
17-21 („Stange rotieren“). Die Dateien vom 25.11. sind neu hinzugekommen.

**Beobachtung (nicht geändert):** In den Stoß-Dateien vom 25.11. meldet die Lageprüfung direkt nach jedem
Anschlag für 0,9–3,6 s „Lage unsicher“ (z. B. 19-09-56: 71,55–73,20 s; in 19-17-40 ab 137,37 s bis zum
Dateiende). Die Meldung erscheint dann auf dem
Bildschirm. Dabei sind auch Ruhen mit falschem g_Ruhe (19-17-40: 89,36 s mit 0,81 g und 32,9°, 137,13 s mit
0,24 g und 76°). Bis zum nächsten Zug folgte in diesen Dateien immer noch eine Ruhe mit richtiger Lage, daher
sind die Spitzen davon nicht betroffen.

### Schritt 3: Funktionstest am S20 (mit Manfred)

Version 57 (Dev) ist installiert (26.11., 08:09). Funktionstest steht aus.

**1. Versuch 08:11:38, 200 Hz, 13,2 s – Anschlag nicht erreicht.** Ruhe 0–3,48 s, dann geschüttelt, Ruhe ab
8,32 s. Log: kein `VEL saturated`, `VEL summary rests=2 attitude_uncertain=false`, kein Absturz (Crash-Puffer
leer). Bildschirm: v schwingt beim Schütteln zwischen ≈ +3,8 und −6 m/s, danach ≈ −1,2 m/s bis zur Ruhe, dann 0.
Das ist das bisherige Verhalten ohne Anschlag. Das Schütteln war vor allem eine Hin-und-her-Bewegung und kaum
eine Drehung; die Regel greift erst ab 1990 °/s. Wiederholung mit schnellem Drehen nötig.

**2. Versuch 08:12:59, 200 Hz, 7,9 s – bestanden.** Ruhig gehalten, schnell gedreht, abgelegt. Log:
- `VEL rest start t_s=1.73`, `VEL rest end t_s=2.12` (Beginn der Bewegung),
- `VEL saturated t_s=2.25 w_dps=1995 limit_dps=1990 (v = 0 until the next rest)`,
- `VEL rest start t_s=7.49 n=2`, `VEL resume t_s=7.74 (rest confirmed)` (Bestätigung nach 0,25 s),
- `VEL summary rests=2 attitude_uncertain=true`; kein Absturz (Crash-Puffer leer).

Bildschirm: v = 0 bis 2,12 s, dann bis zum Anschlag (0,13 s) ein kleiner Ausschlag +0,07 / −0,28 m/s, ab 2,25 s
flach 0 bis zum Ende. Kein Weglaufen nach unten.

Wie in den Daten vom 25.11.: Beim Ablegen meldet die Lageprüfung `VEL attitude uncertain t_s=7.74
angle_deg=144.4`, die Meldung „Lage des Sensors unsicher – kurz ganz ruhig ablegen“ erschien kurz und wurde von
der Stoppmeldung (0,14 s später) ersetzt. Die Lage aus Roll/Pitch braucht nach dem Anschlag offenbar eine Weile,
bis sie wieder stimmt.
