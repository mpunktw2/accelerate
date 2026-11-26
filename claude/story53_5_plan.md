# Story 53 – Plan 5: Antwort auf Briefing 4 (Profil „Reaktivsprung“, Version 58)

Stand 26.11.2026, main (`d040e64` + Branch-Commit `c82a933` nur auf `mess-0x1f`). Nur gelesen, kein Code geändert.
Die Regeln aus Teil B habe ich als kleines Python-Skript (nur lesend, nicht im Repo) gegen die CSVs in
`claude\daten\` laufen lassen.

Kurzfassung:
- **V1:** Ein Profil ist heute ein Eintrag im enum `View` plus `when`-Zweige an einigen Stellen. Ein viertes
  Profil braucht kein Framework: neuer enum-Eintrag, eine neue Kurve, die Zweige ergänzen.
- **V2:** Rate und 0x1F gehören in den vorhandenen Ablauf `RateSetup` (wie auf dem Mess-Branch). Ein Profilwechsel
  während einer Messung ist heute schon gesperrt. Wechsel während des Verbindens oder einer laufenden Änderung:
  Abgleich danach („gewünscht ≠ geschrieben → neu schreiben“).
- **V3:** Teil B ist in der Zeit machbar (≈ 1 Tag nach Teil A). **Aber:** Mit den Regeln wie im Briefing ergibt die
  Klopf-Datei `…_11-23-26_…` **einen Sprung** statt keinen (F1). Die drei Sprünge der Satz-Datei treffen die Sollwerte
  genau. Vorschlag: B in Version 58 nur, wenn der Design-Chat die Regel bis 27.11. nachschärft; A zuerst und
  unabhängig fertig.
- **V4:** In Reaktivsprung ist in der rechten Spalte Platz für 5 Zeilen Liste, ohne etwas zu verdrängen. Die Meldung
  passt in die Meldezeile.

---

## V1 – Profile heute

| Stelle | Inhalt je Profil |
|---|---|
| `measurement/View.kt` | enum `DEFAULT`, `BARBELL`, `RAW` mit `key` (Log, Speicher) und Name (`strings.xml`). Reihenfolge = Reihenfolge im Profilmenü (`ProfileButton` geht über `View.entries`) |
| `measurement/Recording.kt` | enum `Curve` mit Profil, Knopftext und CSV-Spalte; `View.curves` = Kurven des Profils |
| `DisplayStore.kt` | sichtbare Kurven, `FIRST_START = {ARES, V}`; eine Kurve ohne gespeicherten Wert bekommt den Erststart-Wert |
| `SensorScreen.kt` | Diagramm für DEFAULT/BARBELL (y-Titel je Profil), Rohwerte-Ansicht für RAW; rechte Spalte: Kalibrierung nur DEFAULT, Start/Teilen außer RAW, Überschrift Kurven, Knöpfe; eine einzige Kurve ist fest gewählt (Story 51) |
| `SensorViewModel.kt` | `recordSample` (DEFAULT kalibriert, BARBELL Geschwindigkeit, RAW nichts), `startCalibration` nur DEFAULT, `newExportInfo` |
| `measurement/CsvExport.kt` | Dateiname (`default`, `hanteltraining`), Kopfzeilen je Profil (Kalibrierung / Geschwindigkeit) |
| `measurement/MeasurementFile.kt` | speichert den `key` des Profils und prüft die Kurven-Keys gegen `View.curves` – generisch, keine Änderung nötig |

**Viertes Profil:** `View.JUMP("jump", „Reaktivsprung“)` zwischen BARBELL und RAW; Kurve
`Curve.AABS("aabs", Knopf „XYZ“, JUMP, CSV-Spalte „XYZ_g“)`, Wert `reading.sample.aRes` (gibt es schon, Rohwerte
zeigt ihn als „aRes“); `DisplayStore.FIRST_START` um `AABS` ergänzt (bei bestehenden Installationen greift die
Regel „ohne gespeicherten Wert → Erststart“); die `when`-Zweige oben ergänzen. Neuer Text für die y-Achse
„|a| [g]“; Überschrift „Beschleunigung“ gibt es schon.

## V2 – Rate und 0x1F je Profil

**Heute (main):** Beim Verbinden `RateSetup`: Rate vorher lesen → schreiben → zurücklesen → 0x1F **nur lesen**. Beim
Tippen auf eine Rate in Rohwerte: schreiben → zurücklesen. 0x1F wird nie geschrieben.

**Neu:**
- Reine Funktion `sensorSettings(view, gewählteRate)` → (Rate, 0x1F): JUMP → (200 Hz, `0x00`), sonst
  (gewählte Rate, `0x04`). Konstanten `JUMP_RATE`, `JUMP_BANDWIDTH = 0x00`, `DEFAULT_BANDWIDTH = 0x04`.
- `RateSetup` bekommt das Schreiben von 0x1F wie auf dem Mess-Branch (`WRITE_BANDWIDTH` vor `READ_BANDWIDTH`,
  Rücklesen verglichen, nie speichern, kein Unlock). Ablauf beim Verbinden **und** bei jeder Änderung:
  Rate schreiben → zurücklesen → 0x1F schreiben → zurücklesen.
- **Wann geschrieben wird:** nach dem Verbinden, beim Profilwechsel und beim Tippen auf eine Rate – jeweils nur,
  wenn verbunden, keine Änderung läuft und die gewünschten Werte von den zuletzt geschriebenen abweichen
  (Default ↔ Hanteltraining schreibt also nichts).
- **Profilwechsel während des Verbindens:** Das Profil ist dabei heute nicht gesperrt. Das Verbinden schreibt die
  Werte vom Beginn des Verbindens; nach `onConnected` wird verglichen und bei Bedarf gleich nachgeschrieben.
- **Profilwechsel während einer laufenden Änderung:** Am Ende der Änderung wird wieder verglichen und bei Bedarf
  nachgeschrieben (kein zweiter Ablauf gleichzeitig, `RateSetup` lässt ohnehin nur einen zu).
- **Während einer Messung:** Profilwechsel ist heute gesperrt (`viewLocked`: Messung, Kalibrierung, wartender
  Start; Profilknopf ausgegraut). Die Ratenauswahl ebenfalls. Bleibt so.
- **Abweichung beim Rücklesen:** Fehlermeldung wie bei der Rate („Rate 200 Hz nicht übernommen – …“ bzw.
  „Bandbreite 0x00 nicht übernommen – Sensor liefert 0x04“). Kein automatisches Wiederholen (sonst Endlosschleife);
  erneut geschrieben wird beim nächsten Profilwechsel, Tippen auf die Rate oder Verbinden.
- **Anzeigen:** Rohwerte bekommt in der Statistik die Zeile „Bandbreite 0x1F …… 0x04“ (zurückgelesener Wert,
  „–“ vor dem ersten Lesen). „Rate gewählt“ und der CSV-Kopf zeigen in Reaktivsprung 200 Hz (die wirksame Rate,
  nicht die Rohwerte-Auswahl). Der CSV-Kopf bekommt den zuletzt zurückgelesenen 0x1F-Wert.
- Hanteltraining: rechnet weiter mit Δt = 1/gewählte Rate; schreibt jetzt ausdrücklich `0x04`.

## V3 – Teil B: Aufwand, Risiko, Vorschlag

**Probe gegen die Daten** (Regeln wörtlich wie im Briefing, Zeitachse `t_s`, Schwellen linear interpoliert):

| Datei | Erwartet | Ergebnis |
|---|---|---|
| `…_11-23-52_…` (0x00, Satz) | 3 Sprünge | **3**: 4,783 / 5,063 / 5,316 s → 0,280 · 0,254 · 7,9 cm; 29,447 / 29,733 / 30,017 → 0,285 · 0,285 · 9,9 cm; 53,774 / 54,090 / 54,364 → 0,316 · 0,275 · 9,3 cm – **genau die Sollwerte** |
| `…_11-23-08_…` (0x00, Ruhe) | 0 | 0 |
| `…_11-23-26_…` (0x00, Klopfen) | 0 | **1** (Landung 1,697, Absprung 1,747, Landung 2,096 s: Kontakt 0,05 s, Flug 0,35 s) ✗ |
| `…_11-21-37_…` (0x04, Satz) | ≤ 3, keine Fehlerkennung | 1 (4,690 / 5,021 / 5,269 s) |
| alle übrigen CSVs in `claude\daten\` (Hanteltraining 23.–25.11.) | – | 0–1 je Datei (nicht geprüft, ob plausibel) |

**Warum das Klopfen als Sprung zählt:** Manfred hat etwa alle 0,4 s geklopft (nicht 1 s). Nach jedem Schlag
schwingt |a| mehrmals unter 1,0 g (bis 0,54 g); das erfüllt „Absprung“, und der nächste Schlag 0,35–0,41 s später
erfüllt „Landung“ und „Flug 0,10–0,80 s“. Eine Mindest-Kontaktzeit allein hilft nicht (dann zählt Schlag 1 →
Schlag 3). **Unterschied in den Daten:** Im echten Flug liegt |a| im Median bei 0,37–0,52 g, zwischen zwei Schlägen
bei 1,02 g. → **F1** (Regel ist Sache des Design-Chats).

**Aufwand** (nach Teil A, geschätzt):
- `JumpDetector` als reines Kotlin, Werte einzeln (live) mit 30 ms Vorlauf für die Landungsregel; nach dem Stopp und
  nach dem App-Start über die ganze Aufzeichnung neu (gleiche Klasse). ≈ 0,5 Tag mit Tests.
- Tests mit den 4 CSVs (≈ 3 MB) unter `app/src/test/resources/`, kleiner CSV-Leser im Testcode. ≈ 2 h.
- Meldezeile und Liste in der rechten Spalte. ≈ 2–3 h.
- **Zeitachse:** live mit 1/200 s je Wert (wie Hanteltraining), nach dem Stopp mit der gemessenen Rate (= `t_s` der
  CSV). Die Zahlen können sich beim Stopp in der letzten Stelle ändern (Rate 198,7–200,2 Hz → ≤ 1 %, ≤ 3 ms).

**Risiko:** gering im Code, hoch in der Regel: Ein Sprungtest am Gerät (Abnahme 5) geht nur mit Manfred an der
Kiste; bis 29.11. bleibt dafür etwa ein Termin. Geht B schief, darf A nicht mitgerissen werden.

**Vorschlag:**
1. Teil A zuerst, fertig und am S20 geprüft (Ziel 27.11.).
2. Teil B nur, wenn F1 bis 27.11. entschieden ist; dann als zweiter Schritt darauf (Ziel 28.11. Sprungtest).
   Sonst Version 58 nur mit A, B in einer Folgeversion.

## V4 – Platz in der rechten Spalte (S20 quer)

Reaktivsprung hat dieselbe Spalte wie Hanteltraining: Status, Start + Teilen, (Verbinden nur getrennt), unten
Überschrift „Beschleunigung“ und ein Knopf „XYZ“. Laut Screenshot Hanteltraining verbunden (26.11.) ist zwischen
Start und Überschrift ≈ 190 dp frei, getrennt (mit Verbinden) ≈ 140 dp.
- Liste: Kopf „Nr · Kontakt · Flug · Höhe“ + je Sprung eine Zeile in der Monospace-Schrift der Rohwerte (14 sp
  Zeilenhöhe ≈ 18 dp), z. B. „3  0,32  0,28  9,3“. **5 Zeilen + Kopf ≈ 110 dp** passen in beiden Fällen; sie
  liegen im freien Raum, Start, Teilen, Verbinden und der Knopf bleiben, wo sie sind. Feste Zahl als Konstante
  (`JUMP_ROWS = 5`) statt „so viele wie passen“ – einfacher und bleibt auch auf dem S24 ohne Scrollen (Story 56;
  das Log meldet es, falls doch).
- Meldezeile: „Sprung 3: Kontakt 0,32 s · Flug 0,28 s · 9,3 cm“ = 48 Zeichen; Platz ≈ 65 Zeichen (Story 47). Passt.

---

## Umsetzung Teil A (nach Freigabe, auf main)

1. `View.JUMP` „Reaktivsprung“, `Curve.AABS`, `DisplayStore.FIRST_START`, Texte (`view_jump`, `axis_abs_acceleration`
   „|a| [g]“).
2. `SensorScreen`: Diagramm auch für JUMP (y-Titel „|a| [g]“), rechte Spalte wie Hanteltraining (keine
   Kalibrierung), Knopf „XYZ“ fest; Rohwerte: Zeile „Bandbreite 0x1F“.
3. `SensorViewModel`: `recordSample` JUMP → |a|; `startCalibration` bleibt nur DEFAULT; wirksame Einstellungen
   `sensorSettings(view, rate)`; Abgleich nach Verbinden, Profilwechsel, Ratenwahl und nach jeder beendeten
   Änderung; Fehlermeldungen; „Rate gewählt“/CSV mit wirksamer Rate; 0x1F nach jedem Rücklesen. Start in allen
   Profilen gesperrt, solange eine Sensor-Änderung läuft (A1).
4. `RateSetup`/`SensorCommand`/`Wt901BleClient`: Schreiben von 0x1F wie Mess-Branch (ohne TEMP-Auswahl), Änderung
   „Rate + 0x1F“ statt nur Rate.
5. `CsvExport`: Dateiname `reaktivsprung`, Kopf „Kalibrierung;nicht verwendet“, Spalte `XYZ_g`.
6. Version 58 (`versionCode = 58`, `versionName = "58"`).
7. Tests: `sensorSettings`, `RateSetup` (Verbinden und Änderung mit 0x1F, falscher Wert, Schreibfehler),
   `SensorCommand`, `CsvExport` (Reaktivsprung-Kopf, Dateiname), `MeasurementFile` (Reaktivsprung lesen/schreiben),
   `ViewTest` (Reihenfolge), `DisplayStoreTest`.
8. Prüfung am S20 (Abnahme 1–4 selbst vorab, Screenshots, logcat), Bericht `claude/story53_6_bericht.md`.

## Umsetzung Teil B (nur nach Entscheidung)

`measurement/JumpDetector.kt` (Regeln als Konstanten, Ergebnis Liste von Sprüngen mit Landung/Absprung/Landung,
Kontakt, Flug, Höhe), live in `recordSample`, neu nach Stopp und nach `restoreLastMeasurement`; Meldezeile, Liste
in der rechten Spalte; Log je Sprung (`JUMP n=… land=… takeoff=… land2=…`) und je verworfener erster Landung mit
Grund; Tests mit den vier CSVs (Sollwerte ±5 ms).

## Abweichungen und Fragen (bitte entscheiden)

- **F1 – Regel für Teil B:** Mit den Regeln wie im Briefing gibt die Klopf-Datei einen Sprung. Der Design-Chat
  möge die Regel nachschärfen. Aus den Daten wäre z. B. denkbar: „im Flug Median |a| < 0,7 g“ (Flug 0,37–0,52 g,
  Klopfen 1,02 g) – nur als Befund, nicht als Vorschlag von mir umgesetzt. Ohne Entscheidung kein Teil B.
- **F2 – Teil B in Version 58?** Mein Vorschlag siehe V3.
- **A1 – Start gesperrt während einer Sensor-Änderung** (≈ 0,1–0,3 s nach Profilwechsel oder Ratenwahl). Sonst
  begänne eine Messung in Reaktivsprung noch mit der alten Rate/Bandbreite, und der CSV-Kopf stimmte nicht. Nicht im
  Briefing; sichtbar nur als kurz ausgegrauter Start-Knopf, mit Logzeile.
- **A2 – kein automatisches Wiederholen** bei nicht bestätigtem Wert (siehe V2); die Fehlermeldung bleibt stehen.
- **A3 – Liste mit fester Zeilenzahl 5** statt „so viele wie passen“ (V4).

## Angesehen / bewusst weggelassen

Angesehen: `View.kt`, `Recording.kt` (Curve), `CurveVisibility.kt`, `DisplayStore.kt`, `SensorScreen.kt`
(Diagramm, Kopf, rechte Spalte, Rohwerte), `SensorViewModel.kt` (Profilwechsel, Sperren, `recordSample`,
Verbinden, Rate, Teilen, letzte Messung), `RateSetup.kt`, `Wt901BleClient.kt`, `CsvExport.kt`,
`MeasurementFile.kt`; Mess-Branch `c82a933` (aus dieser Sitzung bekannt); Bericht `story53_3_bericht.md`; die CSVs
in `claude\daten\` (Probe der Regeln, Median |a| im Flug).

Bewusst weggelassen: kein Code, kein Versuch am Gerät; Platz in der rechten Spalte aus dem Screenshot geschätzt,
nicht gemessen; ob die 0–1 „Sprünge“ in den Hanteltraining-Dateien plausibel sind, nicht geprüft; S24 nicht
betrachtet (privates Gerät).
