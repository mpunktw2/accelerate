# Story 62 – Letzte Messung bleibt nach einem Neustart erhalten – Plan

Stand 24.11.2026. Antwort auf `claude/story62_2_briefing.md`. Grundlage: Auszug `story62_1_auszug.md`, Code nach
Commit `d88d4d2` (Version 54). Noch keine Codeänderung.

## Verifikationen

### V1 – Format

Ein eigenes **Binärformat** mit `java.io.DataOutputStream`/`DataInputStream` (Teil des JDK, kein Framework, keine
Datenbank), Big Endian, eine Datei `files/last_measurement.bin`.

```
Kopf
  magic          4 Byte  "ACLM"
  version        int     1                       ← Versionskennung
ExportInfo
  appVersion     UTF
  start          long epochSecond, int nano, UTF zoneId
  view           UTF  View.key                   ← Profil (Regel 6)
  profileName    UTF
  rateHz         int
  rateText       UTF
  sensorAddress  UTF
  bandwidth      boolean vorhanden, int Wert
  calibration    boolean vorhanden; wenn ja: 9 Achsenwerte + gravityG (je long = Double-Rohbits),
                 calibratedAtMillis long
  curveLabels    int Anzahl, je UTF
  endText        UTF
Recording
  curves         int Anzahl, je UTF Curve.key    (muss zu view.curves passen)
  size           int
  je Wert i:     long arrivalNanos, je Kurve long (Double-Rohbits), 9 × int (Float-Rohbits der Rohwerte)
Abschluss
  crc32          long    CRC32 über alle Bytes davor
```

**Größe**, 200 Hz × 60 s im Default (12 000 Werte, 4 Kurven): je Wert 8 + 4 × 8 + 9 × 4 = 76 Byte → 912 000 Byte,
dazu Kopf < 1 KB und 8 Byte CRC, **≈ 0,91 MB**. Hanteltraining: 60 Byte je Wert (≈ 0,72 MB).

**Warum verlustfrei:**
- Gespeichert wird genau das, was `Recording` hält, in derselben Darstellung: Kurvenwerte als Double-Rohbits
  (`doubleToRawLongBits`, auch NaN bleibt bitgleich), Empfangszeiten als `long`, Rohwerte als Float-Rohbits
  (`floatToRawIntBits`). Nichts wird gerundet und nichts in Text umgewandelt.
- Beim Laden wird die Messung über das vorhandene `Recording.add(reading, values)` neu aufgebaut, in derselben
  Reihenfolge wie beim Messen. `min`/`max`, `size`, Kapazität und abgeleitete Werte (`rateHz`, `durationS`)
  entstehen damit auf demselben Rechenweg und sind bit-gleich. Für die Rohwerte wird ein `SensorReading` aus
  `float.toDouble()` gebaut; `add` speichert `toFloat()`, und das ergibt exakt denselben Float.
- `ExportInfo`: Texte unverändert, Zahlen binär. `start` wird mit `ZonedDateTime.ofInstant(Instant, ZoneId)` wieder
  aufgebaut (gleicher Zeitpunkt, gleiche Zone, gleicher Offset). `AxisCalibration` hat kein `equals`. Die Tests
  vergleichen deshalb die einzelnen Felder und zusätzlich die CSV Byte für Byte.

**Unlesbar** (→ `ReadResult.Unreadable(key, detail)`): falsches Magic, unbekannte Version, Datei leer oder zu kurz
(`EOFException`), unbekanntes Profil oder unbekannte Kurve, Kurven passen nicht zum Profil, `size < 2`, Restlänge
passt nicht zu `size` (Vorabprüfung, damit keine riesigen Arrays angelegt werden), CRC falsch, Bytes nach der CRC.

### V2 – Zeitpunkt und Thread des Schreibens

- **Wo:** am Ende von `SensorViewModel.stopMeasurement(reason)`, nachdem `exportInfo.endText` gesetzt ist, für
  **alle** Stoppursachen. Taste, Trennen, Verbindung verloren, Bluetooth aus und Hintergrund laufen alle über
  `stopMeasurement`, der Hintergrund über `MainActivity.onStop` → `onAppBackground` → `stopConnection` →
  `endConnection` → `stopMeasurement("background")`.
- **Bedingung:** `rate != null`, also mindestens 2 Werte mit Zeitspanne. Das ist dieselbe Bedingung wie für eine
  sichtbare Kurve und für „Teilen“ (`shareAvailable`). *Kleine Präzisierung zu Regel 2:* Bei 2 Werten mit gleicher
  Empfangszeit (gebündelt) gibt es keine Rate und keine Kurve. Dann wird nichts abgelegt, mit Log
  `LAST save skipped reason=no_rate`.
- **Thread:** ein eigener Hintergrund-Thread (`Executors.newSingleThreadExecutor()`, `lastExecutor`). Alle
  Dateioperationen der letzten Messung (Schreiben, Löschen) laufen über diesen einen Thread, damit die Reihenfolge
  stimmt: „Stopp → schreiben“ ist sicher fertig, bevor ein folgendes „Start → löschen“ ausgeführt wird. Die gestoppte
  `Recording` und `ExportInfo` werden danach nicht mehr verändert (ein neuer Start legt neue Objekte an). Der Thread
  darf sie lesen, mit derselben Begründung wie beim Teilen (Story 50). Das Ergebnis geht per `handler.post` zurück
  auf den Main-Thread und wird dort geloggt.
- **Atomar:** schreiben nach `files/last_measurement.tmp` (gepuffert 64 KB), `flush`, `FileDescriptor.sync()`, dann
  `renameTo(last_measurement.bin)`. Das Umbenennen im selben Ordner ersetzt atomar.
- **Dauer:** geschätzt **30–100 ms** auf dem S20 für 0,91 MB. Etwa 12 000 × 14 Schreibaufrufe in einen Puffer plus
  ein `sync` auf UFS-Speicher. Zum Vergleich: Die CSV mit 1364 Zeilen und viel Textformatierung brauchte 28 ms. Die
  echte Dauer wird gemessen, geloggt (`LAST save ok bytes=… ms=…`) und kommt in den Bericht. Da es im Hintergrund
  läuft, blockiert es die Anzeige nicht.
- **Prozess-Tod während des Schreibens:** Zurück bleibt eine halbe `last_measurement.tmp`. Die `.bin` ist dann nicht
  da, weil sie beim Start der Messung gelöscht wurde (Regel 3). Beim nächsten Laden wird die übrig gebliebene `.tmp`
  erkannt, gelöscht, geloggt (`LAST load tmp_left … deleted=…`) und als „Letzte Messung nicht lesbar – verworfen“
  gemeldet. Wäre doch eine halbe `.bin` vorhanden (z. B. absichtlich gekürzt, Abnahme 6), erkennen das die
  Längenprüfung bzw. die CRC.
- **Schreibfehler:** Log `LAST save failed detail=…`. Zusätzlich gibt es eine Fehlermeldung in der Meldungszeile:
  „Letzte Messung nicht gespeichert – geht beim Schließen der App verloren (…)“, nach dem Muster der vorhandenen
  Meldungen „Speichern fehlgeschlagen – gilt nur bis zum Schließen der App“. *Auslegung zu Regel 8 (dort nur
  „geloggt“). Ich zeige es an, weil es für den Trainer wichtig ist (CLAUDE.md: keine stillen Pfade).*

### V3 – Laden

- **Wo:** am Ende von `SensorViewModel.init`, **nach** `loadCalibration`, `loadDisplay`, `loadView` und `loadRate`.
  Das gespeicherte Profil (Regel 6) und die sichtbaren Kurven (y-Bereich) müssen dann schon feststehen.
- **Thread:** **synchron auf dem Main-Thread**. Lesen von 0,91 MB plus 12 000 × `Recording.add`, geschätzt
  **30–100 ms**, einmal beim Start vor dem ersten Bild. Asynchrones Laden würde Wettläufe bringen (Start, Profil-
  oder Ratenwechsel, bevor geladen ist) und bräuchte zusätzliche Sperren. Das ist für diese Dauer nicht gerechtfertigt.
  Die echte Dauer wird geloggt (`LAST load ok n=… bytes=… ms=…`). Liegt sie am Gerät deutlich über 200 ms, melde
  ich das vor der Abnahme.
- **Ablauf:** übrig gebliebene `.tmp` behandeln (siehe V2), dann:
  - keine Datei → Log `LAST load none`, nichts weiter;
  - unlesbar → Datei löschen, Log `LAST load unreadable reason=<key> detail=… deleted=…`, Meldung (Fehler)
    „Letzte Messung nicht lesbar – verworfen“;
  - anderes Profil als `ui.view` (Regel 6) → löschen, Log `LAST load discarded reason=view_mismatch file=<key>
    current=<key>`, Meldung (Fehler) „Letzte Messung gehört zum Profil <Name> – verworfen“;
  - sonst: `recording` und `exportInfo` setzen, `yAxis.recompute(recording, shownCurves(ui.visible))`, `ui` mit
    `viewport = TimeViewport.full(duration)`, `yRange`, `shareAvailable = true`, `chartVersion + 1` und Meldung
    (Info) nach Regel 5.
- **Wechselwirkungen:**
  - Automatisches Verbinden läuft in `onStart`. Das ViewModel entsteht schon in `onCreate`, das Laden ist also fertig,
    bevor verbunden wird. Verbinden fasst `recording` nicht an.
  - Die Berechtigungsabfrage hängt nur an `savedInstanceState` und den Berechtigungen und bleibt unverändert.
  - Kalibrierung und Rate der geladenen Messung stehen in deren eigener `ExportInfo` und sind unabhängig von der
    aktuellen Kalibrierung bzw. Rate.
  - Ein späterer Fehler- oder Statushinweis (z. B. „Messung nicht gestartet …“) ersetzt die Meldung wie heute.
  - Gespeichertes Profil „Rohwerte“: Dort gibt es keine Messung, eine Datei wäre nach Regel 3 schon gelöscht. Sonst
    greift Regel 6.

**Meldung (Regel 5):** „Letzte Messung 24.11. 10:08: 1364 Werte · 13,7 s · 99,6 Hz“. Startzeit aus
`exportInfo.start`, Zahlen im Format der Stoppmeldung. *Auslegung:* Bei automatischem Stopp hänge ich wie bei der
Stoppmeldung die Ursache in Klammern an, z. B. „… · 99,6 Hz (App im Hintergrund)“. Abnahme 3 erwartet, dass die
Ursache „App im Hintergrund“ zu sehen ist. Bei „Stopp“ gibt es keinen Zusatz.

### V4 – Auto-Backup

**Empfehlung: nicht ausnehmen, keine Änderung.**
- Die Testgeräte haben kein Konto, dort läuft kein Backup.
- Auf einem privaten Gerät mit Backup käme die letzte Messung nach einer Neuinstallation zurück. Das passt zu
  Kalibrierung und Einstellungen, die heute ebenfalls gesichert werden. Die Meldung „Letzte Messung <Datum>“ zeigt,
  dass sie alt ist.
- Größe ≤ ca. 1 MB, weit unter der Backup-Grenze von 25 MB.
- Eine ältere oder fremde Formatversion wird über die Versionskennung erkannt und verworfen (Regel 8).
- Ausnehmen würde zwei neue Regeldateien bedeuten (`dataExtractionRules` ab Android 12, `fullBackupContent` für
  Android 11) und mehr Code. KISS.

## Umsetzung

1. **Neu `measurement/MeasurementFile.kt`** (reines Kotlin):
   `write(out: OutputStream, info: ExportInfo, rec: Recording)` und
   `read(input: InputStream): ReadResult` (`Ok(info, recording)` | `Unreadable(key, detail)`). Konstanten `MAGIC`,
   `VERSION = 1`. CRC über `CheckedOutputStream`/`CheckedInputStream` (`java.util.zip.CRC32`). `Recording` wird nur
   über die vorhandene öffentliche API gelesen und aufgebaut (`value`, `arrivalNanos`, `raw`, `add`), es gibt keine
   Änderung an `Recording`.
2. **Neu `measurement/LastMeasurementStore.kt`** (reines Kotlin, nur `java.io.File`): Ordner im Konstruktor
   (`filesDir`). `save(info, rec): SaveResult` (tmp → sync → rename; Bytes, ms oder Fehler), `load(): LoadResult`
   (None | TmpLeft + … | Ok | Unreadable, mit Bytes und ms; löscht Unlesbares selbst und meldet `deleted`),
   `delete(): DeleteResult`. Kein Logging hier, das macht das ViewModel (wie bei den anderen Stores).
3. **`SensorViewModel.kt`:**
   - `lastStore` und `lastExecutor`. In `onCleared` `lastExecutor.shutdown()`, **nicht** `shutdownNow`, damit ein
     laufendes Schreiben zu Ende kommt.
   - `loadLastMeasurement()` am Ende von `init` (V3).
   - `stopMeasurement`: nach dem Setzen von `ui` → `saveLastMeasurement(rec, info)` (V2).
   - `startMeasurement` und `selectView` (nur bei `discarded = true`) → `deleteLastMeasurement(reason)`, mit Log
     `LAST delete reason=start|view_change deleted=…`. Gibt es keine Datei, wird `deleted=no_file` geloggt.
   - Meldungstexte als Konstanten im Companion.
4. **`app/build.gradle.kts`:** `versionCode = 55`, `versionName = "55"`.
5. **Tests** (bestehende unverändert):
   - `measurement/MeasurementFileTest.kt`:
     - Hin- und Rückweg Default mit Kalibrierung und Hanteltraining: alle `ExportInfo`-Felder einzeln (Kalibrierung
       feldweise). `Recording`: `curves`, `size`, `rateHz`, `durationS`, je Wert `value`-Bits, `arrivalNanos`,
       `raw`-Bits, `min`/`max` je Kurve. Dabei auch NaN und −0,0 in den Werten.
     - CSV aus geladener Messung = CSV aus Original (`CsvExport.write`, String-Gleichheit, also Byte-gleich).
     - Unlesbar: leere Datei, **jede** gekürzte Länge einer kleinen Messung (0 … Länge − 1), ein umgekipptes Byte
       (CRC), falsches Magic, Version 2, Bytes nach der CRC, Kurven passen nicht zum Profil.
   - `measurement/LastMeasurementStoreTest.kt` (JUnit `TemporaryFolder`): speichern → laden ok; laden ohne Datei →
     None; übrig gebliebene `.tmp` → erkannt und gelöscht; unlesbare Datei → gelöscht; löschen.
6. `.\gradlew.bat test`, `installDebug` auf dem S20.

## Abnahme (S20, Gesten und Messungen durch Manfred)

Wie im Briefing, Punkte 1–7, logcat durchgehend mitgeschrieben. Technisch dazu:
- **Wegwischen** (1, 2) macht Manfred über „Zuletzt verwendet“. Das ist eine Systemoberfläche, dort gebe ich keine
  Eingaben.
- **Abnahme 2:** Vergleich der Teilen-Datei vor und nach dem Neustart mit
  `adb shell run-as at.wima.accelerate ls -l cache/share` und `… md5sum cache/share/<Datei>`. Dabei werden nur Größe
  und Prüfsumme gelesen, nicht der Inhalt. Wird `md5sum` wie in Story 61 `cat` abgelehnt, vergleiche ich nur die Größe
  und melde das.
- **Abnahme 3:** `adb shell am kill at.wima.accelerate`. Das wirkt nur, solange die App im Hintergrund ist.
- **Abnahme 6:** Kürzen mit `adb shell run-as at.wima.accelerate truncate -s 1000 files/last_measurement.bin`.
  Wird das abgelehnt, frage ich dich, bevor ich etwas anderes versuche.

## Abweichungen / Auslegungen zur Freigabe

1. Abgelegt wird nur mit Rate (≥ 2 Werte **mit Zeitspanne**), statt nur „≥ 2 Werte“ (V2).
2. Ein Schreibfehler erscheint zusätzlich zum Log auch in der Meldungszeile (V2).
3. Die Meldung „Letzte Messung …“ bekommt bei automatischem Stopp die Ursache in Klammern (V3).
4. Eine übrig gebliebene `.tmp` (abgebrochenes Schreiben) wird wie eine unlesbare Datei gemeldet (V2).
5. Auto-Backup: keine Änderung (V4).
