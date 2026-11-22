# Story 50 – Rohdaten einer Messung teilen – Plan

Stand 22.11.2026. Grundlage: `claude/story50_1_briefing.md`, Code-Stand Version 52 (Arbeitskopie inkl. Story 47 mit
Nachträgen 1–3). Version dieser Story: **53**. Noch kein Code geändert.

## Kurzfassung

- **Rohwerte:** Sie kommen in `Recording` selbst, als `FloatArray` mit 9 Werten je Messwert. Das reicht verlustfrei
  für die Sensorauflösung und braucht halb so viel Speicher wie `Double`. Bei 200 Hz und 60 min sind es etwa 80 MB.
  Die Grenze je App am S20 liegt bei 256 MB.
- **CSV:** Sie wird von einer reinen Kotlin-Funktion erzeugt, die ohne Android testbar ist. Für Dezimalkomma-Zahlen
  gibt es einen eigenen schnellen Formatierer statt `String.format`. Geschrieben wird in einem Hintergrund-Thread
  direkt in die Datei. Bei 200 Hz und 5 min sind das etwa 60 000 Zeilen, etwa 9 MB und geschätzt unter 1 s.
- **Teilen:** `FileProvider` (aus `androidx.core`, ist schon in der App) auf `cache/share/`. Der Ordner wird vor jedem
  Teilen geleert. Danach `ACTION_SEND` mit `text/csv`, Leserecht und System-Auswahl.
- **Knopf:** eigene kleine Vektorgrafik (Material-Symbol „share“), keine neue Bibliothek. Der Knopf misst 44 × 44 dp
  und steht rechts neben Start/Stopp. Start/Stopp wird dafür 137 statt 184 dp breit. Die Spalte wird nicht höher.
- **Kopfzeilen:** Alle Werte sind vorhanden. Zwei davon müssen erst zum ViewModel durchgereicht werden: die Bandbreite
  (heute nur im Log) und die Startzeit als Uhrzeit (heute gibt es nur die Laufzeit-Uhr).
- **Offene Fragen:**
  - F1: Profilname im Dateinamen
  - F2: Text „Start … (verbinde)“ im schmaleren Knopf
  - F3: Teilen-Dialog bei der Selbstprüfung schließen

---

## V1 – Rohwerte in der Aufnahme

**Ist-Stand:**
- `measurement/Recording.kt` hält je Kurve ein `DoubleArray` und die Empfangszeit (`LongArray`). Bei Bedarf verdoppelt
  sich der Platz, Startgröße 1024.
- Befüllt wird sie in `SensorViewModel.recordSample(reading)`:
  - Default: kalibrierte `Sample`
  - Hanteltraining: `Attitude.of(reading)`
- Die Rohwerte (`SensorReading`: ax, ay, az, wx, wy, wz, roll, pitch, yaw) sind dort vorhanden, werden aber
  verworfen.

**Plan:**
- In `Recording` kommt ein zusätzliches `FloatArray` mit 9 × Platz (je Messwert 9 Werte hintereinander). Es wächst
  zusammen mit den anderen Feldern in `grow()`.
- Die `add`-Methoden bekommen das ganze `SensorReading`:
  - `add(reading: SensorReading, values: DoubleArray)`: Die Empfangszeit kommt aus `reading.sample.timestampNanos`.
  - Default: `add(reading, calibrated: Sample)`. Daraus ergeben sich wie bisher ax, ay, az und aRes, aber aus dem
    kalibrierten Wert.
- Zugriff: `raw(i: Int, k: Int): Double` mit `k` = 0…8 in der Reihenfolge der CSV-Spalten.
- Die Rohwerte werden **in allen Profilen** und ab dem Start der Messung mitgeschrieben. Es gibt keinen eigenen
  Speicherort daneben. So bleiben Index, Empfangszeit, Rohwerte und Kurvenwerte zwangsläufig gleich zugeordnet.

**Warum `Float`:** Die Sensorauflösung ist 16 g / 32768 ≈ 0,0005 g, 2000 °/s / 32768 ≈ 0,06 °/s und 180° / 32768 ≈
0,0055°. `Float` hat etwa 7 gültige Stellen, also reichen z. B. bei 179,995° noch 0,0001°. Es geht nichts verloren.
`Double` würde den Speicher für die Rohwerte verdoppeln, ohne Nutzen.

**Speicherbedarf (200 Hz):**

Je Messwert sind es 8 B Empfangszeit + 8 B je Kurve + 36 B Rohwerte:
- Default: 76 B (bisher 40 B)
- Hanteltraining: 60 B (bisher 24 B)

Der Platz wächst in Zweierpotenzen. Gezählt wird der belegte Platz, beim Vergrößern kurz etwa ×1,5.

| Dauer | Werte | Platz | Default | Hanteltraining | Zum Vergleich mit `Double` (Default) |
|---|---|---|---|---|---|
| 5 min | 60 000 | 65 536 | 5,0 MB | 3,9 MB | 7,3 MB |
| 30 min | 360 000 | 524 288 | 40 MB | 31 MB | 59 MB |
| 60 min | 720 000 | 1 048 576 | 80 MB (kurz 120 MB) | 63 MB | 117 MB (kurz 176 MB) |

Die Grenze je App am S20 ist `dalvik.vm.heapgrowthlimit = 256m` (gelesen per `getprop`). Echte Sätze dauern Sekunden
bis wenige Minuten, das ist weit darunter.

**Auswirkung auf Tests:**
- `RecordingTest` (5 Aufrufe von `add`) und `YAxisTest` (2 Aufrufe) werden auf die neue Signatur umgestellt.
- Eine Hilfsfunktion `reading(t, ax, ay, az, …)` in den Testdaten baut das `SensorReading`.
- Das Verhalten (Rate, Dauer, min/max) ändert sich nicht. Die Tests prüfen weiter dasselbe.

## V2 – CSV als reine Funktion

**Neue Datei `measurement/CsvExport.kt`** (reines Kotlin, keine Android-Klassen außer den `@StringRes`-Ids, die
`Recording` schon hat):
- `data class ExportInfo(...)`: alle Kopfwerte, fertig als Text oder Zahl (siehe V5).
- `fun write(out: Appendable, info: ExportInfo, rec: Recording, curveLabels: List<String>): Int` schreibt die ganze
  Datei und gibt die Zahl der Zeilen zurück. Auf dem Gerät ist `out` ein `BufferedWriter` auf die Datei, im Test ein
  `StringBuilder`.
- `fun fileName(info): String` (R5).
- `fun fixed(v: Double, decimals: Int): String` ist der eigene Formatierer:
  - Er rundet über `Math.round(v · 10^d)` und setzt ein Komma statt Punkt.
  - Er erzeugt nie die Form „1.0E-5“ und kein Tausendertrennzeichen.
  - „−0“ wird zu „0“. Ohne diese Regel stünde z. B. „-0,00000“ in der Datei.
  - `NaN` oder unendlich: Das gibt es bei Messwerten nicht. Falls doch, wird „NaN“ geschrieben und die Logzeile
    `SHARE` zählt es (kein stiller Wert).

**Aufbau (R4):**
```
[BOM U+FEFF direkt vor „App“, nur einmal am Dateianfang]
App;Accelerate 53 (Dev)
Start;2026-11-22 10:15:30 +01:00 (Europe/Vienna)
Profil;Hanteltraining
Rate gewählt;50 Hz
Rate gemessen;49,737 Hz
Werte;1003
Dauer;20,146 s
Sensor;E3:17:5F:C3:71:CA
Bandbreite (Register 0x1F);0x04
Kalibrierung;nicht verwendet
Lageformel;u aus Roll/Pitch (Z-Y-X), a_v = a·u − G, a_h = |a − (a·u)·u|, G = 1,0 g
Ende;Stopp
                                        (Leerzeile)
i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;Z_g;XY_g
0;0,0000;0,0000;-0,01221;0,02393;1,01318;0,000;0,061;-0,183;1,329;-0,698;-126,211;0,01412;0,02679
…
```
- Zeilenende ist `\r\n`, Trennzeichen `;`, Kodierung UTF-8.
- `t_s` = i / Rate (gemessen) wie die Kurve, `empfang_s` = (Empfang_i − Empfang_0) / 10⁹.
- **Nachkommastellen** (A3):
  - Zeiten 4
  - Beschleunigung, auch die Kurven, 5
  - Drehrate und Winkel 3

  Das ist jeweils mindestens so viel wie verlangt und feiner als eine Sensorstufe.
- Default-Kopf statt „nicht verwendet“:
  - `Kalibrierung;vom 21.11.2026 15:23, Schwerkraft 1,0127 g`
  - dann drei Zeilen `Kalibrierung X';-0,5212;0,8532;0,0196`, ebenso Y' und Z'. Jede Zahl steht in einer eigenen
    Zelle.
  - Ohne Kalibrierung: `Kalibrierung;keine (Rohachsen)`.
- Kurvenspalten: die Bezeichnung aus der App mit Einheit (A4):
  - Default: `X_g;Y_g;Z_g;XYZ_g`
  - Hanteltraining: `Z_g;XY_g`
- Kein `sep=;` in der ersten Zeile: Damit würde Excel die BOM übergehen und Umlaute falsch zeigen. Deutsches Excel
  trennt ohnehin an `;`.

**Größe:** etwa 145 B je Zeile in Default, etwa 128 B in Hanteltraining.

| Messung | Zeilen | Datei |
|---|---|---|
| 50 Hz, 20 s | 1 000 | etwa 140 KB |
| 200 Hz, 5 min | 60 000 | etwa 8–9 MB |
| 200 Hz, 30 min | 360 000 | etwa 50 MB |

Ab etwa 12 min bei 200 Hz ist die Datei für viele Mail-Dienste (20–25 MB) zu groß. Drive geht immer. Das ist nur ein
Hinweis, es kommt keine Sperre in die App.

**Hintergrund:**
- Im ViewModel gibt es einen eigenen Hintergrund-Thread (`Executors.newSingleThreadExecutor()`, wird in `onCleared`
  beendet). Das Ergebnis geht über den vorhandenen `handler` zurück auf den Main-Thread. `kotlinx.coroutines` brauchen
  wir dafür nicht.
- Der Zugriff ist sicher: Eine gestoppte `Recording` wird nicht mehr verändert.
  - Start legt eine neue `Recording` an.
  - Ein Profilwechsel setzt nur die Referenz auf `null`, das Objekt selbst bleibt unverändert.
  - Der Hintergrund-Thread bekommt die Referenz beim Übergeben (`submit`). Damit sind die Werte auch über die Threads
    hinweg sichtbar.

**Dauer (geschätzt):** Bei 200 Hz und 5 min sind es etwa 1,1 Mio. Zahlen.
- Eigener Formatierer: etwa 0,1–0,2 µs je Zahl, dazu etwa 9 MB auf den Speicher schreiben. Zusammen unter 1 s.
- Mit `String.format`: 3–6 s.

Gemessen wird bei der Selbstprüfung (Logzeile `ms=`).

## V3 – FileProvider und Teilen

- **Bibliothek:** `androidx.core.content.FileProvider` liegt in `androidx.core:core`. Das kommt schon über
  `activity-compose` in die App. Ich trage es zusätzlich ausdrücklich in `libs.versions.toml` / `build.gradle.kts` ein
  (A1). Die APK wird dadurch nicht größer.
- **Manifest:**
  - Neu ist `<provider android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">`
    mit `meta-data android.support.FILE_PROVIDER_PATHS` → `@xml/file_paths`.
  - Neu ist auch `<queries>` für `ACTION_SEND` / `text/csv` (A2). Nur damit kann die App prüfen, ob es überhaupt eine
    App zum Teilen gibt (R7). Seit Android 11 sieht sie fremde Apps sonst nicht.
- **`res/xml/file_paths.xml`:** `<cache-path name="share" path="share/" />`.
- **Aufräumen:** Vor jedem Teilen wird `cacheDir/share/` geleert. Jede gelöschte Datei kommt ins Log, ein Fehler beim
  Löschen auch (dann wird trotzdem weitergemacht). So liegt höchstens die letzte geteilte Datei im Cache. Android darf
  den Cache außerdem selbst leeren.
- **Intent:**
  - `ACTION_SEND`, `type = "text/csv"`, `EXTRA_STREAM = uri`, `clipData = ClipData.newRawUri(…)` (nötig, damit das
    Leserecht auch über die Auswahl hinweg gilt), `FLAG_GRANT_READ_URI_PERMISSION`
  - `EXTRA_SUBJECT`: „Accelerate – Hanteltraining 22.11.2026 10:15:30 (50 Hz, 1003 Werte)“
  - `EXTRA_TEXT`: dieselbe Zeile, dazu „CSV im Anhang (Excel: Doppelklick)“
  - geöffnet mit `Intent.createChooser(send, "Messung teilen")`
- **Wer öffnet den Dialog:** die `MainActivity`, nicht das ViewModel. Dieses hat nur den App-Kontext. Ablauf:
  1. ViewModel: Datei fertig → `ui.shareRequest = ShareRequest(file, subject)`
  2. Activity: Sie bemerkt das, holt die Uri über `FileProvider.getUriForFile` und prüft mit
     `queryIntentActivities`, ob es Ziele gibt.
  3. Activity: Sie öffnet den Dialog (mit `try/catch ActivityNotFoundException`) und meldet das Ergebnis zurück
     (`vm.onShareOpened()` / `vm.onShareFailed(reason)`).
- **Fehlerwege (R7):** Meldung der Art Fehler und Logzeile `SHARE failed reason=…` in diesen Fällen:
  - Schreiben schlägt fehl: „Teilen nicht möglich – Datei konnte nicht geschrieben werden (…)“
  - keine App zum Teilen: „Teilen nicht möglich – keine App zum Teilen gefunden“
  - Uri oder Dialog schlagen fehl: „Teilen nicht möglich – (Grund)“
- **Erfolg:** Logzeile `SHARE file name=… rows=… bytes=… ms=…`, danach `SHARE chooser opened targets=N`. Am Schirm gibt
  es keine eigene Meldung, der Dialog ist das Feedback.
- **Hinweis:** Wählt der Nutzer eine andere App (Mail, Drive), geht Accelerate in den Hintergrund. Die Verbindung
  endet dann wie bisher (Logik aus Story 43/48) und kommt beim Zurückkehren automatisch wieder. Die gestoppte Messung
  bleibt erhalten, es lief ja keine Messung.

## V4 – Knopf

- **Symbol:**
  - Es gibt keine Material-Icons-Bibliothek in der App. `material3` bringt seit Compose 1.7 keine Icons mehr mit, und
    `material-icons-extended` ist groß und abgekündigt.
  - Deshalb kommt eine eigene Vektorgrafik `res/drawable/ic_share.xml` dazu: das Material-Symbol „share“ (drei Punkte
    mit zwei Linien), Lizenz Apache 2.0, ein Pfad, 24 × 24.
  - Die Anzeige läuft über `painterResource`, wie beim Logo.
- **Neue Komponente** `ShareButton(enabled, onClick, modifier)` in `ui/Components.kt`:
  - Sie sieht aus wie `SecondaryButton`: weiß, 2-dp-Rand Anthrazit, Ecken 12 dp, gesperrt ohne Rand und grau.
  - Größe 44 × 44 dp (laut R2 wie Start), Innenabstand 0, Symbol 22 dp in Anthrazit bzw. Grau.
- **Platz:** In `SideBarContent` wird aus dem Start-Knopf eine `Row` aus `PrimaryButton(weight 1f)` und `ShareButton`,
  Abstand 3 dp. Bei 200 dp Breite der Spalte minus 2 × 8 dp Rand bleiben 184 dp. Start ist dann 137 dp breit, Teilen
  44 dp. Die Höhe der Spalte ändert sich nicht, es gibt in keinem Profil zusätzliches Scrollen. Das Log
  „UI side bar does not fit“ bleibt als Kontrolle.
- **Bedienbarkeit:** 44 dp ist das Mindestmaß für Antippen. Die Inhaltsbeschreibung ist „Messung teilen“
  (`strings.xml`). Gesperrt meldet der Knopf das selbst.
- **Aktiv**, wenn alle drei gelten:
  - Es läuft keine Messung (`!ui.measuring`).
  - Es gibt eine Aufnahme mit mindestens 2 Werten (`recording.size ≥ 2`).
  - Es wird gerade keine Datei erzeugt (`!ui.shareRunning`).

  Bei 0 Werten setzt die App die Aufnahme schon heute auf `null`. Bei einem Wert bleibt sie, ist dann aber
  „< 2 Werte“. Während einer Kalibrierung bleibt der Knopf bedienbar, die gestoppte Messung bleibt ja bestehen (A6).
- In Rohwerte gibt es den Knopf nicht. Dort gibt es auch keinen Start-Knopf (`ui.view != View.RAW`).
- **Start-Text im schmaleren Knopf → F2.**

## V5 – Kopfzeilen: Herkunft

Alle Werte werden **beim Start der Messung** festgehalten (neu: `MeasurementContext` im ViewModel). Ausnahmen sind
Anzahl, Rate gemessen, Dauer und Ende, die kommen beim Stopp. Grund: Nach dem Stopp kann z. B. eine neue Kalibrierung
laufen, die Kurve wurde aber mit der alten berechnet.

| Kopfzeile | Quelle | Neu nötig |
|---|---|---|
| App | `versionLabel(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TYPE)` (`AppVersion.kt`) → „Accelerate 53 (Dev)“ | nein |
| Start | `System.currentTimeMillis()` + `ZoneId.systemDefault()` beim Start | ja, heute gibt es nur `elapsedRealtimeNanos` |
| Profil | Name des Profils aus `strings.xml` (`View.label`) | nein |
| Rate gewählt | `ui.rate` beim Start; ist sie nicht bestätigt, mit Zusatz wie in Rohwerte, z. B. „50 Hz – nicht bestätigt“ | nein |
| Rate gemessen, Werte, Dauer | `Recording.rateHz()`, `size`, `durationS()` | nein |
| Sensor | `Wt901BleClient.SENSOR_ADDRESS` (fest) | nein |
| Bandbreite | `RateSetup.bandwidth`; heute nur im Log | **ja:** `Listener.onConnected(rate, bandwidth: Int?)`, im ViewModel je Verbindung merken; nicht gelesen → „nicht gelesen“ |
| Kalibrierung | Default: `calibration` beim Start (X', Y', Z', g, Datum); keine → „keine (Rohachsen)“; Hanteltraining → „nicht verwendet“ | festhalten beim Start |
| Lageformel | nur Hanteltraining: fester Text nach `Attitude` (Konstante `Attitude.G`) | nein |
| Ende | Grund aus `stopMeasurement(reason)`: Stopp / Verbindung verloren / Bluetooth ausgeschaltet / App im Hintergrund / getrennt (dieselben Texte wie die Meldung) | Grund beim Stopp festhalten |

„Verbindungsabbrüche“: Ein Abbruch beendet die Messung immer. Innerhalb einer Messung gibt es also höchstens einen,
und den zeigt die Zeile „Ende“. Den Zähler seit dem App-Start schreibe ich nicht dazu (A5).

---

## Abweichungen D…

Keine. Was als Abweichung gelten könnte, steht als Frage unter F2.

## Annahmen A…

- **A1** `androidx.core` wird ausdrücklich als Abhängigkeit eingetragen. Es ist schon in der App, es kommt keine neue
  Bibliothek dazu.
- **A2** `<queries>` für `ACTION_SEND`/`text/csv` im Manifest, nötig für die Prüfung „keine App zum Teilen“.
- **A3** Nachkommastellen: Zeiten 4, Beschleunigung 5, Drehrate und Winkel 3 (mindestens so viel wie in R4).
- **A4** Kurvenspalten mit Einheit: `X_g`, `XYZ_g`, `Z_g`, `XY_g`. Die Bezeichnung aus der App bleibt erkennbar.
- **A5** Kein Zähler „Verbindungsabbrüche seit App-Start“ im Kopf. Die Zeile „Ende“ zeigt den Abbruch.
- **A6** Der Teilen-Knopf ist auch während einer Kalibrierung und beim Verbinden bedienbar, solange eine gestoppte
  Messung vorliegt. Gesperrt ist er nur beim Messen, beim Erzeugen der Datei und ohne Messung.
- **A7** Während die Datei erzeugt wird, ist der Knopf gesperrt. Eine Fortschrittsanzeige gibt es nicht (unter 1 s).
- **A8** Die Rohwerte werden als `Float` gespeichert (siehe V1).

## Offene Fragen F…

- **F1 Profil im Dateinamen:** Der interne Schlüssel von Hanteltraining ist `barbell` (in Logs und Einstellungen),
  das Beispiel in R5 nennt `hanteltraining`.
  - **Vorschlag:** wie im Beispiel `hanteltraining` bzw. `default`, fest im Export hinterlegt.
  - Alternative: der interne Schlüssel `barbell`.
- **F2 Start-Knopf schmaler:** Bei 137 dp (16 sp fett) passt „Start“ und „Stopp“. „Start … (verbinde)“ (Start
  ohne Verbindung) braucht etwa 155 dp und würde zu „Start … (verbi…“ gekürzt.
  - **Vorschlag:** den Text auf „Start …“ kürzen. Der Status oben zeigt ohnehin „Verbinde …“.
  - Alternative: die Kürzung so lassen.
- **F3 Teilen-Dialog bei der Selbstprüfung:** Der Dialog von Android ist nicht Teil der App. Ihn per `keyevent BACK`
  zu schließen wäre eine Eingabe außerhalb der App (CLAUDE.md).
  - **Vorschlag:** Ich mache einen Screenshot vom Dialog und rufe danach die App per `am start` wieder nach vorn (das
    ist erlaubt). Bleibt der Dialog trotzdem offen, halte ich an und bitte dich, ihn zu schließen.
  - Alternative: Du erlaubst einmalig `keyevent BACK`, nur zum Schließen dieses Dialogs.

## Umsetzungsplan

1. **Rohwerte (R6):** `Recording` mit `FloatArray` für die 9 Rohwerte, neue `add`-Signaturen, `raw(i, k)`. Dazu
   `recordSample` im ViewModel umstellen, `RecordingTest` und `YAxisTest` anpassen. Neue Tests: Anzahl, Reihenfolge,
   Zuordnung Rohwert ↔ Kurvenwert, Wachsen über 1024.
2. **CSV und Dateiname (R4, R5):** `measurement/CsvExport.kt` mit `ExportInfo`, `write`, `fileName`, `fixed`. Neuer
   `CsvExportTest`:
   - BOM, `;`, `\r\n`, Kopf in fester Reihenfolge, Leerzeile, Spalten je Profil
   - Dezimalkomma, negative Werte, sehr kleine Werte (keine `E`-Form), −0 → 0, Rundung
   - Zeilenzahl = Werte + Kopf
   - Dateiname: Datum/Zeit mit Sekunden, Profil, Rate, nur `[a-z0-9_.-]`
3. **Kopfwerte (V5):**
   - `Wt901BleClient.Listener.onConnected(rate, bandwidth)` und `ConnectionStatusTest` / Aufrufe nachziehen.
   - `MeasurementContext` beim Start festhalten (Uhrzeit, Profil, Rate, Kalibrierung, Bandbreite), den Grund beim
     Stopp.
4. **Teilen (R1, R7):**
   - Manifest (`provider`, `queries`), `res/xml/file_paths.xml`, Abhängigkeit `androidx.core`.
   - ViewModel: `shareMeasurement()` mit Prüfungen. Abgelehnt → Logzeile `SHARE ignored reason=…`.
   - Hintergrund-Thread: Ordner leeren, Datei schreiben, Ergebnis an den Main-Thread, dann `ui.shareRequest`.
   - `MainActivity`: Uri, Prüfung auf Ziele, Auswahl öffnen, Rückmeldung. Fehler als Meldung und Logzeile.
5. **Knopf (R2):** `ic_share.xml`, `ShareButton` in `Components.kt`, `Row` mit Start in `SideBarContent` (nur Default
   und Hanteltraining), neue `ScreenActions.onShare`, String „Messung teilen“. F2 nach deiner Entscheidung.
6. **Version 53** (`versionCode`/`versionName`), `gradlew test`, Build, Installation am S20.
7. **Selbstprüfung am S20 mit Sensor:**
   - Knopf grau vor der ersten Messung und während der Messung, in Rohwerte nicht vorhanden (Screenshots).
   - Hanteltraining 50 Hz, etwa 20 s → Teilen → Dialog erscheint (Screenshot, dann wie in F3).
   - Default 10 Hz, ebenso.
   - Datei mit `adb shell run-as at.wima.accelerate cat cache/share/<name>` lesen: Kopf, Spalten, Dezimalkomma, BOM
     (`od`/`head -c`), Zeilenzahl = Werte + 14 (Hanteltraining) bzw. + 16 (Default mit Kalibrierung), Anfang und Ende plausibel. Die ersten etwa 15 Zeilen kommen
     in den Bericht.
   - 200 Hz, 5 min in Hanteltraining: Dauer (`ms=`) und Größe aus der Logzeile `SHARE file`.
   - Danach wieder 10 Hz einstellen (wie in Story 47).
8. **Bericht** `claude/story50_3_bericht.md`. Kein Commit.

**Betroffene Dateien:**
- `measurement/Recording.kt`, neu `measurement/CsvExport.kt`
- `SensorViewModel.kt`, `MainActivity.kt`, `SensorScreen.kt`, `ui/Components.kt`, `sensor/Wt901BleClient.kt`
- `AndroidManifest.xml`, neu `res/xml/file_paths.xml`, neu `res/drawable/ic_share.xml`, `strings.xml`
- `app/build.gradle.kts`, `gradle/libs.versions.toml`
- Tests `RecordingTest`, `YAxisTest`, neu `CsvExportTest`
