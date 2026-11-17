# Story 42 – Beschleunigungsverlauf Start bis Stopp – Plan (Antwort auf das Briefing)

Stand 17.11.2026. Nur gelesen, nichts geändert. Grundlage: `claude/story42_2_briefing.md`,
`claude/story42_1_referenz.md`, Code Stand `v41`.

---

## V1 Repo

- `git describe --tags` → `v41`. `HEAD` = `d4f6567 41: Story A41 - Kalibrierung`.
- `git status`: keine geänderten Dateien. Unversioniert sind nur `claude/story42_1_referenz.md` und
  `claude/story42_2_briefing.md`. Dazu kommt jetzt dieser Plan.
- Abhängigkeiten heute: Compose BOM, `ui`, `material3`, `activity-compose`, JUnit. Keine Diagramm-Bibliothek.

## V2 Diagramm

**Entscheidung: eigene Zeichnung mit Compose `Canvas`, keine Bibliothek.**

Begründung:
- Gebraucht werden nur Linien, Gitter, Achsenzahlen und Zoom/Verschieben in x. Das sind wenige hundert Zeilen
  in reinem Compose (`Canvas`, `drawPath`, `drawText`, `pointerInput`). Es kommt keine neue Abhängigkeit dazu,
  also keine Versions- oder Lizenzfrage.
- Die Rechenlogik (Achsen, Ausdünnung, Zoom-Grenzen) liegt in reinem Kotlin und lässt sich mit Unit-Tests
  prüfen.
- Bibliotheken wie Vico oder MPAndroidChart können viel mehr als nötig (y-Zoom, Legenden, Animationen). Sie
  müssten zurechtgebogen werden (nur x zoomen, y fixieren). MPAndroidChart ist außerdem View-basiert, nicht
  Compose.

**Zoom und Verschieben nur in x** (nur nach Stopp, während der Messung sind Gesten aus):
- `detectTransformGestures`: Vom Zoom-Faktor zählt nur x, das Zentrum ist die Fingermitte. Vom Verschieben zählt
  nur der x-Anteil. y bleibt unverändert.
- `detectTapGestures(onDoubleTap)` zeigt wieder die ganze Messung.
- Reine Klasse `TimeViewport(start, end)` mit den Funktionen `zoom(faktor, fokus)`, `pan(Δt)` und `reset`.
  Grenzen:
  - Ausschnitt bleibt innerhalb [0, Dauer]
  - kleinste Breite `MIN_VIEW_SPAN_S = 0.2` s (2 Messwerte bei 10 Hz, neue Konstante)
  - größte Breite = Dauer

**Ausdünnung beim Zeichnen** (nur die Darstellung, die Daten bleiben vollständig):
- Je Kurve werden nur die Werte im sichtbaren Zeitausschnitt betrachtet.
- Liegen mehr Werte im Ausschnitt als die Breite in Pixeln, fasst die App je Pixelspalte die Werte zusammen.
  Gezeichnet werden dann **Minimum und Maximum** dieser Spalte. So bleiben Spitzen (Aufprall) sichtbar, ein
  einfaches „jeder n-te Wert“ würde sie verschlucken.
- Höchstens 2 Punkte je Pixelspalte und Kurve. Der Aufwand je Bild ist höchstens linear in der Zahl der Werte im
  Ausschnitt, nie quadratisch. Bei 10 Hz ist das auch nach 10 min (6000 Werte) unkritisch.
- Bei 10 Hz liegen meist weniger Werte als Pixel im Ausschnitt, dann wird jeder Wert gezeichnet. Die Ausdünnung
  greift erst bei langen Messungen oder später bei 100 Hz (Story 47).

**Neuzeichnen:** im vorhandenen 100-ms-Takt, also höchstens 10 Bilder/s. Nicht je Messwert.

**Achsen:**
- x „t [s]“, y „a [g]“
- Gitterlinien und Zahlen in „runden“ Schritten 1–2–5 × 10ⁿ (reine Funktion `niceTicks`)
- nur Linien, keine Punkte, ungeglättet
- Farben: ax rot, ay grün (#008000 wie im Desktop), az blau, aRes schwarz

## V3 Zeitachse

- **Daten je Messung** (reine Klasse `Recording`):
  - je Messwert ax, ay, az (bereits mit der aktiven Kalibrierung umgerechnet, wie die Anzeige) und die
    Empfangszeit (ns)
  - dazu laufend Minimum und Maximum je Kurve, damit die y-Achse ohne erneutes Durchlaufen bestimmt werden kann
- **Rate f:** f = (n − 1) / (Empfangszeit_letzter − Empfangszeit_erster).
  - Sie wird bei jedem neuen Messwert neu bestimmt.
  - Das ist die Rate über die ganze bisherige Messung. Gebündelte Empfänge mitten drin heben sich auf, nur
    erster und letzter Zeitpunkt zählen.
- **t_i = i / f** mit i = 0, 1, 2 … ab dem ersten Messwert nach Start (t₀ = 0).
  - t_i wird nicht gespeichert, sondern beim Zeichnen aus i und dem aktuellen f berechnet.
  - Nach Stopp gilt automatisch das endgültige f. „Neu berechnen“ kostet also nichts.
  - Die Kurve wird live mit jedem Update minimal gestreckt oder gestaucht, solange f sich noch einpendelt.
- **Prüfgröße:** `max_index_vs_arrival_ms` = max |i/f − (Empfangszeit_i − Empfangszeit_0)| über alle i, mit dem
  endgültigen f. Erster und letzter Wert haben per Definition 0 Abweichung. Verluste oder Drift in der Mitte
  fallen auf.
- **Sehr kurze Messungen:**
  - 0 Werte: „Keine Messwerte empfangen“, keine Kurve, Log `n=0 rate_hz=na`.
  - 1 Wert: f ist nicht bestimmbar. Es wird keine Rate erfunden, die Kurve hat einen Punkt bei t = 0. Eine
    Linie ist mit einem Punkt nicht zeichenbar, daher zeigt das Diagramm nichts. Der Wert steht in „Details“.
    Log `n=1 rate_hz=na max_index_vs_arrival_ms=na`. Meldung „Nur ein Messwert empfangen – keine Kurve“.
  - Ab 2 Werten normal.

## V4 Automatisch verbinden

**Wo:** `MainActivity.onStart()`, also jedes Sichtbarwerden: App-Start und Rückkehr aus dem Hintergrund.
Drehen gibt es durch das feste Querformat nicht mehr. Eine andere Konfigurationsänderung (z. B.
Schriftgröße) erkennt die App wie bisher an `isChangingConfigurations` in `onStop` und verbindet dann nicht neu.

**Ablauf in `onStart`** (nur wenn keine Verbindung besteht und kein Verbindungsaufbau läuft). Gemeinsame
Prüfung mit „Verbinden“, aber ohne Systemdialoge:

| Lage | Verhalten | Log |
|---|---|---|
| Berechtigung fehlt | Kein Verbindungsaufbau. Beim ersten Start fragt `onCreate` wie bisher. Nach dem Erlauben verbindet die App automatisch (sie ist ja sichtbar). | `CONN auto skipped: permissions missing` |
| Bluetooth aus | Nur Status „Bluetooth ist aus – „Verbinden“ tippen“, **keine** Systemabfrage | `CONN auto skipped: bluetooth off` |
| Standort aus (nur Android 11) | Nur Status wie bei „Verbinden“ | `CONN auto skipped: location off` |
| alles da | Verbinden | `CONN n auto` (zusätzlich zur bisherigen Zeile `connect tapped` heißt sie hier `connect auto`) |

**Sensor nicht gefunden:** Meldung wie bisher, kein Wiederholversuch. Neuer Versuch mit „Verbinden“, „Start“
oder beim nächsten Sichtbarwerden.

**„Trennen“:** Kein Merker nötig. Automatisch wird nur in `onStart` verbunden, also erst beim nächsten
Sichtbarwerden wieder.

**Hintergrund:**
- `onStop` trennt wie bisher. Eine laufende Messung endet mit `reason=background`, eine laufende Kalibrierung
  wird abgebrochen (Story 41).
- Die Kurve bleibt im ViewModel und ist nach der Rückkehr zu sehen, solange der Prozess lebt.
- Danach verbindet `onStart` automatisch neu.

**„Start“ ohne Verbindung:**
- „Start“ läuft durch dieselbe Prüfung wie „Verbinden“, mit Systemdialogen: Berechtigung, Bluetooth einschalten.
- Ein Merker `startAfterConnect` wird gesetzt. In `onConnected` startet dann die Messung.
- Scheitert der Aufbau (Sensor nicht gefunden, Bluetooth-Dialog abgelehnt, Berechtigung verweigert, „Trennen“
  während des Aufbaus): Merker löschen, Meldung „Messung nicht gestartet: <Grund>“.

## V5 Layout

Querformat fest: `android:screenOrientation="landscape"` im Manifest. S20 im Querformat etwa 915 × 411 dp.

```
┌──────────────────────────────────────────────────────────┬────────────────────┐
│ Meldung (eine Zeile, z. B. „Messung beendet: Verbindung   │ Verbunden          │
│ verloren“; verschwindet bei der nächsten Aktion)          │ Kalibriert 17.11.  │
│  a [g]                                                    │ 10:49 (1,01 g)     │
│   2 ┤┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄       │ [  Start / Stopp ] │
│   1 ┤      ╱╲                                             │ [Verbinden/Trennen]│
│   0 ┤─────╱──╲───────────────── aRes schwarz, ax rot …    │ [ Kalibrieren    ] │
│  -1 ┤┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄       │ [Kalibr. löschen ] │
│     └──┬──────┬──────┬──────┬──────┬──────┬──── t [s]      │ ☐ax  ☐ay           │
│        0      1      2      3      4      5                │ ☐az  ☑aRes         │
│                                                           │ [ Details        ] │
│                                                           │ Accelerate 0.1 (42)│
└──────────────────────────────────────────────────────────┴────────────────────┘
```

**Leiste rechts:**
- etwa 190 dp breit, scrollbar falls es knapp wird
- Statuszeilen klein (Verbindung, Kalibrierung mit Datum/Uhrzeit/Schwerkraft)
- Knöpfe untereinander
- Häkchen 2 × 2, Text in Kurvenfarbe
- Version klein unten

**Knöpfe aktiv/grau:**
- Start/Stopp: grau während einer Kalibrierung
- Kalibrieren und Kalibrierung löschen: grau während der Messung, Regeln aus Story 41 sonst unverändert
- Verbinden/Trennen ist **ein** Knopf, die Beschriftung wechselt mit dem Zustand

**Details** (Standard aus): Halbdurchsichtige Tafel links oben **über** dem Diagramm. Sie zeigt:
- Zahlenwerte ax/ay/az/aRes
- „Letzter Messwert vor … s“
- Statistik aus Story 40: Dauer, Messwerte, Rate, Abstände, Lücken, verworfene Blöcke, Abbrüche
- Das Diagramm bleibt dahinter sichtbar. Noch einmal „Details“ blendet sie aus.

**Kalibrier-Ablauf:**
- Läuft er, liegt eine Karte **mittig über dem Diagramm**: Schritt-Text groß und fett (wie bisher
  `headlineSmall`), Countdown, Knopf „Abbrechen“ in der Karte.
- Das Ergebnis (Erfolg/Ablehnung/Abbruch) erscheint danach in der Meldungszeile oben links.
- Logik, Texte und Ablauf aus Story 41 bleiben unverändert.

**Meldungszeile:** eine Zeile über dem Diagramm für Mess- und Kalibrier-Meldungen. Die neueste Meldung ersetzt
die vorige.

**Häkchen merken:**
- `SharedPreferences` „display“, Schlüssel `show_ax/ay/az/ares` (Boolean), bei jedem Umschalten sofort
  geschrieben.
- Fehlen die Schlüssel (erster Start): nur aRes. Log `DISPLAY load …`.

## V6 Unit-Tests (reine Logik, `gradlew test`)

1. **`RecordingTest`:**
   - Rate aus Empfangszeiten (10 Hz gleichmäßig → 10,00; mit ±50 ms Zittern → ≈ 10)
   - t_i = i/f
   - gebündelte Empfänge (3 Werte gleichzeitig) ändern t_i nicht
   - `max_index_vs_arrival_ms` (gleichmäßig → 0; ein verspäteter Wert → seine Verspätung)
   - 0 und 1 Werte → Rate nicht bestimmbar (kein Ersatzwert)
   - laufende Min/Max je Kurve
2. **`YScaleTest`:**
   - 10 % Rand
   - Bereich < 2 g wird symmetrisch auf 2 g erweitert (Ruhe um 0 → −1…+1)
   - live nur vergrößern: kleinere neue Werte verkleinern nicht
   - Ein-/Ausblenden bestimmt neu (auch kleiner)
   - nach Stopp fixiert, neue Bestimmung nur beim Umschalten
   - keine sichtbare Kurve → fester Standardbereich −1…+1 g, im Log vermerkt
3. **`TimeViewportTest`:**
   - Zoom um die Fingermitte
   - Grenzen [0, Dauer]
   - kleinste Breite 0,2 s
   - Verschieben über den Rand wird begrenzt
   - Doppeltippen/Reset = ganze Dauer
   - live: 0…max(5, t + 1)
4. **`DecimatorTest`:**
   - weniger Werte als Pixel → alle Werte
   - mehr → je Spalte Min und Max, eine Spitze bleibt erhalten
   - nur Werte im Ausschnitt
   - Anzahl Punkte ≤ 2 × Breite
5. **`NiceTicksTest`:** 0–5 s → 0,1,2,3,4,5; −1…1 g → −1, −0,5, 0 … bzw. sinnvolle Schritte; sehr kleiner und
   sehr großer Bereich.
6. Bestehende 48 Tests bleiben grün.

---

## Offene Punkte zur Entscheidung

- **F1 „Trennen“ während der Messung:** Das Briefing nennt nur `user|lost|bt_off|background`. Vorschlag:
  - Messung endet mit `reason=disconnect` und Meldung „Messung beendet (getrennt)“.
  - `user` bleibt für „Stopp“.
- **F2 Neue Konstante `MIN_VIEW_SPAN_S = 0.2`** (kleinster Zoom-Ausschnitt).
- **F3 „Start“ gesperrt während einer Kalibrierung.** Das ist die Umkehrung der Sperre aus dem Briefing.
- **F4 Querformat `landscape`** (eine feste Richtung). Alternative `sensorLandscape` (beide Querrichtungen) wäre
  bequemer, ist aber nicht „fest“. Vorschlag: `landscape`.
- **F5 Keine sichtbare Kurve:** y-Bereich −1…+1 g als fester Standard. Das ist ein Darstellungs-Standard, kein
  Messwert; im Log vermerkt.
- **F6 Meldungen:** eine Meldungszeile über dem Diagramm für alles außer dem laufenden Kalibrier-Schritt, statt
  der bisherigen eigenen Zeile im Kalibrier-Block.

## Umsetzung nach Freigabe

1. **Namensregel in `CLAUDE.md`** unter „Files under claude/“ eintragen: `storyNN_<n>_<dokumentart>.md`, n
   fortlaufend in der Reihenfolge des Entstehens (höchste vorhandene Nummer + 1), keine festen Nummern je
   Dokumentart. Die Erinnerung (Memory) „Antwort aufs Briefing in Datei“ passe ich an die neue Regel an.
2. **Neu, reine Logik:** `measurement/Recording.kt`, `chart/YScale.kt`, `chart/TimeViewport.kt`,
   `chart/Decimator.kt`, `chart/NiceTicks.kt` mit Tests.
3. **Neu, Oberfläche:** `chart/AccelChart.kt` (Canvas, Gesten), `DisplayStore.kt` (Häkchen).
4. **Geändert:**
   - `SensorViewModel.kt`: Messung Start/Stopp/Ende, `startAfterConnect`, Auto-Verbinden, Häkchen, Meldung
   - `SensorScreen.kt`: neues Querformat-Layout, Details, Kalibrier-Karte
   - `MainActivity.kt`: `onStart` → Auto-Verbinden, „Start“ mit Prüfung
   - `AndroidManifest.xml`: Querformat
   - `app/build.gradle.kts`: 42 / „0.1 (42)“
5. **Logging:**
   - `MEAS start conn=n calibrated=yes|no`
   - `MEAS start pending_connect` (falls „Start“ erst verbindet)
   - `MEAS stop reason=user|lost|bt_off|background|disconnect n=… dur_s=… rate_hz=… max_index_vs_arrival_ms=…`
   - `CONN n connect auto` bzw. `CONN auto skipped: …`
   - `DISPLAY load/save …`
6. `gradlew test`, `installDebug`. Ohne Bewegung am S20 prüfen:
   - Querformat und Leiste
   - Details ein/aus
   - Auto-Verbinden (Start, Home und zurück, Trennen)
   - Start/Stopp mit ruhendem Sensor (Kurven nahe 0)
   - Zoom nach Stopp
7. Für Abnahmetest 8 **vorübergehend** die `SAMPLE`-Zeile (TEMP markiert) mit `idx=` und `t_idx_ms=` zusätzlich
   zu Empfangszeit, Roh- und kalibrierten Werten. Vor dem Commit entfernen.
8. Nicht committen. Bericht `claude/story42_4_bericht.md` mit Anleitung für die Abnahmetests.

**Erst nach Freigabe weiter.**

---

## Nachtrag (Entscheidungen Design-Chat 17.11.2026)

Die Version bleibt 0.1 (42). Bereits erledigt, weil es keine Code-Änderung ist:
- Dateiregel in `CLAUDE.md` eingetragen.
- `story42_5/6/7` als Abschnitte in `story42_4_bericht.md` übernommen, die Einzeldateien gelöscht.
- Test 8 als bestanden vermerkt, der Desktop-Vergleich entfällt.

### N1 Von Hand getrennt bleibt getrennt

- **Merker:** neue kleine Klasse `ConnectionStore`, `SharedPreferences` „connection“, ein Wert
  `manual_disconnect` (ja/nein). Gleiches Muster wie `DisplayStore`.
- **Setzen:** bei „Trennen“, auch während des Verbindungsaufbaus und während einer Messung.
  - Die Messung endet wie bisher mit „Messung beendet (getrennt)“.
  - Status: **„Getrennt (von Hand) – „Verbinden“ tippen“**
  - Log: `CONN manual disconnect stored ok=true|false`
- **Beachten:** Beim Sichtbarwerden (Start, zurück aus Home, nach einem Neustart) verbindet die App nicht. Status
  wie oben, Log `CONN auto skipped: manual disconnect`. Die Prüfung sitzt in der gemeinsamen Verbindungsprüfung
  für „automatisch“. So gilt sie auch nach dem Berechtigungs-Dialog beim ersten Start.
- **Löschen:** beim Tippen auf „Verbinden“ oder „Start“ (wenn nicht verbunden), noch vor den Prüfungen
  Berechtigung/Bluetooth. Log `CONN manual disconnect cleared by=connect|start ok=…`. Danach verbindet die App
  beim Sichtbarwerden wieder automatisch.
- **Nicht betroffen:** Trennung durch Home-Taste, Verbindungsverlust und Bluetooth aus. Diese zählen nicht als
  „von Hand“, danach wird wie bisher automatisch verbunden.
- **Kann der Merker nicht gespeichert werden** (`ok=false`, praktisch nie): Er gilt dann nur bis zum Neustart. Das
  ist im Log sichtbar.

### N2 Bluetooth über „Verbinden“ eingeschaltet

- Im Systemdialog „Zulassen“ → die App verbindet sofort weiter, wie schon bei „Start“. Der Text „bitte „Verbinden“
  tippen“ entfällt.
- „Ablehnen“ → wie bisher „Fehler (Bluetooth ist aus – Einschalten abgelehnt)“.
- Log wie bisher `bluetooth enable dialog result: enabled=… trigger=CONNECT`, danach `CONN n connect tapped`.

### Änderungen

- neu `ConnectionStore.kt`
- `SensorViewModel.kt`: Merker laden, setzen in `disconnectByUser`, löschen
- `MainActivity.kt`:
  - Prüfung bei „automatisch“
  - Löschen bei „Verbinden“/„Start“
  - Bluetooth-Dialog weiter bei `CONNECT`
- **Keine neuen Unit-Tests:** Der Nachtrag hat keine Rechenlogik, nur Ablauf und Speicherung. Er wird am Gerät
  geprüft.
- **Abnahmetest 1 im Bericht ändert sich:** Bisher galt „Trennen, Home und zurück: verbindet sich wieder“. Jetzt
  bleibt die App getrennt. Ich passe die Anleitung im Bericht an.
- **Danach:** `gradlew test`, `installDebug`, Prüfung ohne Tippen (App-Start verbindet automatisch, solange
  nicht von Hand getrennt). Nicht committen.
- **TEMP-`SAMPLE`-Zeile:** wird nach der Abnahme des Nachtrags entfernt, vor dem Commit.

### Abnahmetests Nachtrag (mit Sensor)

**N1-1 Getrennt bleibt getrennt:**
1. App offen und verbunden, „Trennen“ tippen: Oben steht „Getrennt (von Hand) – „Verbinden“ tippen“.
2. Home-Taste, dann zurück in die App: Sie bleibt getrennt, gleicher Text.

**N1-2 Auch nach Neustart:**
1. Nach N1-1 die App über „Letzte Apps“ wegwischen und neu öffnen.
2. Sie bleibt getrennt, gleicher Text.

**N1-3 „Verbinden“ hebt es auf:**
1. „Verbinden“ tippen: Die App verbindet sich.
2. Home und zurück: Sie verbindet sich wieder von selbst.

**N1-4 „Start“ hebt es auf:**
1. „Trennen“, dann „Start“: Die App verbindet sich und die Messung beginnt.
2. „Stopp“, dann Home und zurück: Sie verbindet sich wieder von selbst.

**N1-5 Nur von Hand zählt:**
1. Verbunden, Sensor ausschalten, bis „Verbindung verloren“ dasteht.
2. Sensor wieder einschalten, Home und zurück: Die App verbindet sich von selbst.

**N1-6 „Trennen“ während einer Messung:**
1. „Start“, dann „Trennen“: „Messung beendet (getrennt): …“, Status „Getrennt (von Hand) …“.
2. Home und zurück: Sie bleibt getrennt.

**N2-1 Bluetooth über „Verbinden“:**
1. Bluetooth in den Schnelleinstellungen ausschalten, App öffnen: Hinweis „Bluetooth ist aus – „Verbinden“
   tippen“.
2. „Verbinden“, im Systemdialog „Zulassen“: Die App verbindet sich sofort, ohne nochmal zu tippen.

**N2-2 Ablehnen:**
1. Bluetooth wieder aus, „Verbinden“, im Systemdialog „Ablehnen“: „Fehler (Bluetooth ist aus – Einschalten
   abgelehnt)“.
2. Bluetooth danach wieder einschalten.

Danach Handy anstecken, ich werte die `CONN`-Zeilen aus.

**Erst nach Freigabe weiter.**
