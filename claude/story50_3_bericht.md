# Story 50 – Rohdaten einer Messung teilen – Bericht

Stand 22.11.2026, Version **53** (Dev). Grundlage: `claude/story50_1_briefing.md`, Plan `claude/story50_2_plan.md`,
Freigabe vom 22.11.2026 (A1–A8, F1 „hanteltraining“/„default“, F2 Knopf immer „Start“, F3 BACK erlaubt). Kein Commit.

## Kurzfassung

- **Teilen-Knopf:** In Default und Hanteltraining steht neben „Start“ ein quadratischer Knopf mit Teilen-Symbol.
  - Grau ist er vor der ersten Messung, während der Messung und nach einem Profilwechsel.
  - Nach einer gestoppten Messung ist er aktiv.
  - In Rohwerte gibt es ihn nicht.
- **Datei:** CSV für deutsches Excel: `;`, Dezimalkomma, UTF-8 mit BOM, `\r\n`.
  - Kopf mit 12 bzw. 14 Zeilen, dann je Messwert die 9 Rohwerte, Index- und Empfangszeit und die Kurven des Profils.
  - Name z. B. `accelerate_2026-11-22_10-25-48_hanteltraining_50Hz.csv`.
- **Teilen:** Der Android-Dialog geht auf und zeigt den Dateinamen. Am S20 werden 6 Ziele angeboten (Quick Share,
  Bluetooth, Gmail, OneDrive …).
- **200 Hz, 5 min:** 60 792 Werte, Datei **6,3 MB**, erzeugt in **196 ms** im Hintergrund. Der Java-Speicher der App
  lag danach bei 14 MB.
- **Start-Knopf:** heißt immer „Start“ bzw. „Stopp“ (F2). Der Text „Start … (verbinde)“ ist entfernt.
- `gradlew test`: **173 Tests, alle grün** (156 bisherige + 17 neue).
- **CLAUDE.md:** Die Ausnahme für `keyevent BACK` bei System-Dialogen, die die App öffnet, steht im Abschnitt
  Device (nur S20/Tab A).

## Was umgesetzt ist

| Teil | Datei | Inhalt |
|---|---|---|
| Rohwerte (R6) | `measurement/Recording.kt` | zusätzliches `FloatArray` mit 9 Rohwerten je Messwert, wächst mit; `add(reading, …)` statt `add(arrival, …)`; `raw(i, k)`, `RAW_COUNT` |
| CSV (R4, R5) | neu `measurement/CsvExport.kt` | `ExportInfo` (Kopfwerte), `write(out, info, rec)` → Zeilen und nicht endliche Werte, `fileName`, `subject`, eigener Formatierer `fixed`/`appendFixed` (Dezimalkomma, keine E-Form, kein „-0“) |
| Kopfwerte (V5) | `SensorViewModel.kt`, `sensor/Wt901BleClient.kt` | `onConnected(rate, bandwidthRegister)`; beim Start werden festgehalten: Uhrzeit mit Zone, Profil, Rate (Text wie in Rohwerte), Kalibrierung (nur Default), Bandbreite; beim Stopp der Grund |
| Erzeugen (R7) | `SensorViewModel.kt` | `shareMeasurement()`: Prüfung → eigener Hintergrund-Thread: `cache/share/` leeren, Datei schreiben (64-KB-Puffer) → Main-Thread: Log, `ui.shareRequest` |
| Teilen (R1) | `MainActivity.kt` | `FileProvider`-Uri, `ACTION_SEND` `text/csv`, `EXTRA_STREAM`, `ClipData` + Leserecht, Betreff und Text; Prüfung auf Ziele; Auswahl „Messung teilen“ |
| Manifest | `AndroidManifest.xml`, neu `res/xml/file_paths.xml` | `FileProvider` (`${applicationId}.fileprovider`, nicht exportiert) auf `cache/share/`; `<queries>` für `SEND`/`text/csv` (A2) |
| Knopf (R2) | `ui/Components.kt`, `SensorScreen.kt`, neu `res/drawable/ic_share.xml` | `ShareButton` 44 × 44 dp im Stil einer normalen Aktion; `Row` aus Start (Rest der Breite) und Teilen; Inhaltsbeschreibung „Messung teilen“ |
| F2 | `SensorScreen.kt`, `strings.xml` | Start-Text nur noch „Start“/„Stopp“, String `button_start_pending` entfernt; gesperrt beim Warten wie bisher |
| Abhängigkeit (A1) | `libs.versions.toml`, `build.gradle.kts` | `androidx.core:core:1.18.0`, dieselbe Version, die schon über `activity-compose` kam |
| Version | `build.gradle.kts` | 53 |

**Wann der Knopf aktiv ist** (A6, A7): Es läuft keine Messung, die letzte gestoppte Messung hat eine Rate (mindestens
2 Werte mit Zeitabstand), es wird gerade keine Datei erzeugt und kein Dialog wartet.
- Ein Profilwechsel verwirft die Messung, und der Knopf wird grau.
- Eine Kalibrierung nach der Messung ändert den Kopf der Datei nicht: Die Kalibrierung wird beim Start festgehalten.

**Fehlerwege (R7):** Jeder Fehler gibt eine Meldung der Art Fehler „Teilen nicht möglich – …“ und eine Logzeile
`SHARE failed reason=…`:
- Schreiben fehlgeschlagen (mit Ausnahme-Text)
- keine App zum Teilen
- Uri nicht freigegeben
- `ActivityNotFoundException`

Ein abgelehntes Tippen (z. B. während der Messung) gibt `SHARE ignored reason=…`. Am Gerät habe ich keinen Fehlerweg
ausgelöst. Am S20 gibt es immer Ziele, und das Schreiben in den Cache klappt.

**Logzeilen bei Erfolg:**
```
SHARE start view=barbell n=1024 file=accelerate_2026-11-22_10-25-48_hanteltraining_50Hz.csv
SHARE file name=accelerate_2026-11-22_10-25-48_hanteltraining_50Hz.csv rows=1038 bytes=102800 ms=19 non_finite=0
SHARE chooser opened targets=6
SHARE cleanup accelerate_2026-11-22_10-25-48_hanteltraining_50Hz.csv deleted=true   (beim nächsten Teilen)
```

## Selbstprüfung am S20 (22.11.2026, Sensor `E3:17:5F:C3:71:CA`)

| Prüfung | Ergebnis |
|---|---|
| Knopf vor der ersten Messung (Hanteltraining) | grau, neben „Start“ (Screenshot) |
| Knopf während der Messung | grau neben „Stopp“; Tippen bewirkt nichts |
| Knopf nach dem Stopp | aktiv, Rand Anthrazit |
| Rohwerte | kein Start- und kein Teilen-Knopf, wie bisher „Trennen“ und Abtastrate |
| Default nach Profilwechsel | grau (Messung verworfen) |
| Teilen Hanteltraining 50 Hz, 20,6 s | Dialog mit Dateinamen und Excel-Symbol, 6 Ziele. Mit BACK geschlossen, die App ist wieder vorn |
| Teilen Default 10 Hz, 15 s | ebenso; die vorige Datei wurde gelöscht, im Ordner liegt nur die neue |
| Datei: BOM, Zeilenende | BOM vorhanden; alle Zeilen enden mit `\r\n` (Anzahl `\r\n` = Anzahl `\n`) |
| Zeilenzahl | Hanteltraining 1038 = 1024 + 14; Default 166 = 150 + 16; 200 Hz 60 806 = 60 792 + 14 |
| 200 Hz, 5 min (Hanteltraining) | 60 792 Werte, 198,6 Hz, 6 329 503 Byte, **196 ms**, `non_finite=0` |
| Speicher nach der 200-Hz-Messung | Java-Heap 14 MB (`dumpsys meminfo`) |
| Absturz | keiner (`logcat -b crash` leer) |
| Ende | Rate wieder 10 Hz, Profil Hanteltraining wie vorher |

Die Dateigröße liegt mit etwa 104 B je Zeile unter meiner Schätzung im Plan (145 B). Die Werte in Ruhe sind kurz, z. B.
„0,000“. Bei Bewegung werden die Zeilen etwas länger. Grob gerechnet ergeben 5 min bei 200 Hz 6–9 MB.

### Auszug Hanteltraining (50 Hz, erste 17 Zeilen)

```
App;Accelerate 53 (Dev)
Start;2026-11-22 10:25:48 +01:00 (Europe/Vienna)
Profil;Hanteltraining
Rate gewählt;50 Hz
Rate gemessen;49,711 Hz
Werte;1024
Dauer;20,579 s
Sensor;E3:17:5F:C3:71:CA
Bandbreite (Register 0x1F);0x04
Kalibrierung;nicht verwendet
Lageformel;u aus Roll/Pitch (Z-Y-X), a_v = a·u − G, a_h = |a − (a·u)·u|, G = 1,0 g
Ende;Stopp

i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;Z_g;XY_g
0;0,0000;0,0000;-0,00732;-0,00488;1,01318;0,000;0,000;-0,183;-0,313;0,434;0,000;0,01322;0,00074
1;0,0201;0,0000;-0,00732;-0,00537;1,01318;0,000;0,061;-0,183;-0,313;0,434;0,000;0,01322;0,00039
2;0,0402;0,0288;-0,00732;-0,00537;1,01318;0,000;0,061;-0,183;-0,313;0,434;0,000;0,01322;0,00039
…
1023;20,5791;20,5791;-0,00732;-0,00537;1,01270;0,000;0,061;-0,244;-0,313;0,434;0,000;0,01274;0,00038
```

Die Werte 0 und 1 kamen in derselben Notification an (`empfang_s` gleich), `t_s` läuft trotzdem gleichmäßig.

### Auszug Default (10 Hz, erste 19 Zeilen)

```
App;Accelerate 53 (Dev)
Start;2026-11-22 10:27:03 +01:00 (Europe/Vienna)
Profil;Default
Rate gewählt;10 Hz
Rate gemessen;9,914 Hz
Werte;150
Dauer;15,029 s
Sensor;E3:17:5F:C3:71:CA
Bandbreite (Register 0x1F);0x04
Kalibrierung;vom 22.11.2026 09:45, Schwerkraft 1,0134 g
Kalibrierung X';0,0210;0,9995;0,0217
Kalibrierung Y';-0,9998;0,0211;-0,0042
Kalibrierung Z';-0,0047;-0,0217;0,9998
Ende;Stopp

i;t_s;empfang_s;ax_g;ay_g;az_g;wx_dps;wy_dps;wz_dps;roll_deg;pitch_deg;yaw_deg;X_g;Y_g;Z_g;XYZ_g
0;0,0000;0,0000;-0,00732;-0,00537;1,01318;0,000;0,061;-0,183;-0,313;0,434;0,000;0,01651;0,00292;-0,00031;0,01677
1;0,1009;0,1203;-0,00732;-0,00488;1,01318;0,000;0,000;-0,183;-0,313;0,434;0,000;0,01700;0,00293;-0,00032;0,01725
2;0,2017;0,2107;-0,00732;-0,00537;1,01318;0,000;0,000;-0,183;-0,313;0,434;0,000;0,01651;0,00292;-0,00031;0,01677
…
149;15,0289;15,0289;-0,00781;-0,00537;1,01367;0,000;0,000;-0,183;-0,319;0,434;0,000;0,01651;0,00341;0,00018;0,01686
```

Die Kurven X/Y/Z/XYZ sind kalibriert wie angezeigt, die Spalten ax…az sind die unkalibrierten Werte vom Sensor.
`yaw_deg` ist in beiden Messungen fast immer 0,000: Der Sensor lag ruhig, und das ist der Wert, den er liefert.

## Tests

- **Neu:**
  - `CsvExportTest` (13): BOM einmal, `\r\n` überall, Kopf und Spalten in Hanteltraining (ganze Datei verglichen),
    Default mit Kalibrierung (Matrix, vier Kurven, aRes), Default ohne Kalibrierung, Bandbreite nicht gelesen,
    Indexzeit bei gebündelten Werten, weniger als 2 Werte abgelehnt.
  - Zahlen: Dezimalkomma, Rundung, kein Tausendertrennzeichen, sehr kleine Werte ohne E-Form, „-0“ → „0“, NaN wird
    gezählt.
  - Dateiname (Sekunden, Profil, Rate, nur `[A-Za-z0-9_.-]`), kein Dateiname für Rohwerte, Betreff.
  - `RecordingTest` +4: Rohwerte in Reihenfolge und passend zu den Kurvenwerten, Default behält unkalibrierte Rohwerte,
    Rohwerte über das Wachsen hinweg, falscher Index abgelehnt.
- **Geändert:** `RecordingTest`, `YAxisTest` auf die neue `add`-Signatur. Dazu kommt die Testhilfe `reading(…)` in
  `TestReadings.kt`. Das geprüfte Verhalten ist gleich.
- Alle 156 bisherigen Tests sind grün.

## Abweichungen vom Plan

- **Keine** in der Sache.
- **Zeilenenden (Nebenbefund, behoben):** Meine Hilfsskripte (Python unter Windows) hatten beim Bearbeiten LF in CRLF
  umgewandelt. In dieser Story habe ich das vor dem Bericht zurückgestellt.
  - Dabei kam heraus: Schon in **v52** sind zwei Dateien mit CRLF committet, aus meinem Nachtrag 3 zu Story 47:
    `sensor/CalibrationCalculator.kt` und `sensor/CalibrationCalculatorTest.kt`.
  - Beide sind jetzt wieder LF. Im Diff erscheinen sie deshalb als ganz geändert. Inhaltlich ändert sich nichts,
    `git diff --ignore-cr-at-eol` zeigt für sie keine Änderung.
  - Künftig schreibe ich solche Skripte mit `newline=''` bzw. binär.

## Hinweise

- **Mail-Größe:** Eine 5-min-Datei bei 200 Hz hat 6–9 MB. Ab etwa 15–20 min bei 200 Hz wird sie für viele
  Mail-Dienste zu groß, Drive geht dann noch.
- **Zurück aus einer anderen App:** Wählt man im Dialog eine App (Gmail, Drive …), geht Accelerate in den Hintergrund.
  Die Verbindung endet wie bisher und kommt beim Zurückkehren automatisch wieder. Die gestoppte Messung bleibt, sie
  kann also nochmals geteilt werden. Am S20 habe ich nur den Dialog geöffnet und mit BACK geschlossen, kein Ziel
  gewählt.
- Der Abnahmetest am S24 (Datei schicken, in Excel öffnen) steht noch aus. Erst dort zeigt sich, ob Excel die Umlaute
  und Spalten richtig liest.

## Geänderte und neue Dateien

- **Geändert:**
  - `measurement/Recording.kt`, `SensorViewModel.kt`, `MainActivity.kt`, `SensorScreen.kt`, `ui/Components.kt`,
    `sensor/Wt901BleClient.kt`
  - `AndroidManifest.xml`, `res/values/strings.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`
  - `RecordingTest.kt`, `YAxisTest.kt`
  - `CLAUDE.md`
  - nur Zeilenenden: `sensor/CalibrationCalculator.kt`, `CalibrationCalculatorTest.kt`
- **Neu:**
  - `measurement/CsvExport.kt`, `res/xml/file_paths.xml`, `res/drawable/ic_share.xml`
  - `CsvExportTest.kt`, `TestReadings.kt`

Commit (macht Manfred): `53: Story A50 - Rohdaten teilen`, Tag `v53`.
