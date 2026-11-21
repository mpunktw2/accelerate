# Story 49 (+ 56) – Ansichten und Lage aus dem Sensor – Bericht

Stand 19.11.2026, Version 50 (`versionCode` 50, `versionName` "50"). Umgesetzt laut `claude/story49_3_plan.md`,
Freigabe und Nachträge vom 19.11.2026: Schritte 1–7 von Story 49 und Story 56. Kein Commit.
Commit-Text (macht Manfred): `50: Story A49, A56 - Ansichten und Lage aus dem Sensor`.

## Was umgesetzt ist

**Story 49**
- **Parser:** Jedes Paket liefert alle neun Größen als `SensorReading`: Beschleunigung (g), Winkelgeschwindigkeit
  (°/s), Roll/Pitch/Yaw (°). `Sample` ist unverändert; Default rechnet weiter nur mit ax/ay/az.
- **Berechnung** (`sensor/Attitude.kt`): `G = 1.0`,
  u = (−sin Pitch, sin Roll · cos Pitch, cos Roll · cos Pitch),
  a vertikal = a·u − G, a horizontal = |a − (a·u)·u|. Yaw wird nicht verwendet.
- **Auswahl oben links** („Default ▾“): Default, Hanteltraining, Rohwerte.
  - Gesperrt (sichtbar, ausgegraut), solange gemessen oder kalibriert wird oder „Start … (verbinde)“ ansteht (D1).
  - Ein Wechsel verwirft eine gestoppte Kurve, löscht die Meldezeile; die Verbindung bleibt.
  - Die Ansicht wird gespeichert (SharedPreferences `view`); erster Start: Default.
- **Default:** wie Version 49, aber ohne „Details“. Die Kurve ist um die Höhe der Auswahl etwas niedriger (D4).
- **Hanteltraining:** Kurve mit „a vertikal“ (blau) und „a horizontal“ (rot), je ein Häkchen. Rechte Leiste:
  Status, Start/Stopp, Verbinden/Trennen, die zwei Häkchen. Kein Kalibrieren; die gespeicherte Kalibrierung wird
  nicht verwendet und nicht verändert. Start/Stopp, Live-Kurve, Zoom nach Stopp wie in Default.
- **Rohwerte:** drei Spalten über den linken Bereich: „Rohwerte vom Sensor“ (ax, ay, az, wx, wy, wz, Roll, Pitch,
  Yaw), „Berechnet (aus den Rohwerten)“ (a vertikal, a horizontal, aRes), Statistik wie bisher in „Details“.
  Rechte Leiste: Status und Verbinden/Trennen. Die Werte sind roh, nicht kalibriert (D2).
- **Sichtbarkeit der Kurven:** Neue Kurven ohne gespeicherten Wert bekommen ihren Erststart-Wert; „a vertikal“
  und „a horizontal“ sind deshalb nach dem Update von 49 eingeschaltet (D3, A6).

**Story 56**
- Die Statusmeldung oben in der rechten Leiste hat in allen drei Ansichten eine feste Höhe von 2 Zeilen.
  Längerer Text wird mit „…“ abgeschnitten; der volle Text steht weiter im Log (`status: …`).

## Logzeilen (neu oder geändert)

```
VIEW load default|barbell|raw [(first start)]
VIEW load unknown value="…" -> default
VIEW change from=… to=… discarded_curve=yes|no ok=true|false
VIEW change to=… ignored, measuring=… calibrating=… start_pending=…
DISPLAY load visible=… (first start: av,ah)          ← nennt Kurven ohne gespeicherten Wert
MEAS start conn=n view=default|barbell calibrated=yes|no|not_used   ← neu: view=, not_used
CALIB start ignored, view=… (calibration only in default)
```

## Unit-Tests und Installation

- `gradlew test`: **109 Tests, alle grün**. Die 88 bisherigen sind unverändert; neu: 3 Parser (Bytes 8–19:
  Werte, Grenzen, Vorzeichen, jedes Feld an seinem Platz, Low-Byte zuerst), 11 `AttitudeTest` (flach, Kopf,
  ±90° um X und Y, |u| = 1, Pitch ±90°/89,9°, gleicher u-Wert nach dem 180°-Sprung, Ruhe ergibt 0/0, reine
  Aufwärts- bzw. Seitbeschleunigung), 3 `ViewTest` (Schlüssel hin und zurück, unbekannter Schlüssel, Reihenfolge),
  4 `RecordingTest` (Hantel-Aufnahme, Kurven je Ansicht, fremde Kurve und falsche Anzahl werden abgewiesen).
- `assembleDebug`, `installDebug` auf dem S20: ok. Start-Log `App started, version 50 (Dev)`,
  `DISPLAY load visible=az,av,ah (first start: av,ah)`.

## Oberflächenprüfung ohne Sensor

19.11.2026, 12:35–12:45, S20 im Querformat, Version 50 (Dev). Der Sensor war nicht verfügbar; jeder
Verbindungsversuch endete nach 10 s mit „Fehler (Sensor nicht gefunden – aus, außer Reichweite oder mit anderem
Gerät verbunden)“. Diese lange Meldung diente als Prüffall für Story 56. Bedient per `adb shell input tap`; vor
jeder Eingabe geprüft, dass die App im Vordergrund ist. Keine Eingabe landete außerhalb der App. Geprüft über
Screenshots und `logcat`.

| Prüfung | Ergebnis |
|---|---|
| Auswahl oben links | Menü mit Default, Hanteltraining, Rohwerte in dieser Reihenfolge; aktuelle Ansicht fett ✔ |
| Default, rechte Leiste (Story 56) | Meldung nach 2 Zeilen mit „…“ abgeschnitten. Status, Kalibrierstatus, Start, Verbinden, Kalibrieren, Kalibrierung löschen und vier Häkchen ohne Scrollen sichtbar, unten etwa 20 dp Luft ✔ (vorher: Meldung 3 Zeilen, untere Häkchen aus dem Bild gedrückt) |
| Hanteltraining, Inhalt | leere Kurve mit a [g] / t [s]; „a vertikal“ (blau) und „a horizontal“ (rot), beide eingeschaltet; kein Kalibrieren ✔ |
| Hanteltraining, rechte Leiste (Story 56) | Meldung nach 2 Zeilen mit „…“; Status, Start, Verbinden, zwei Häkchen ohne Scrollen sichtbar, unten viel Platz ✔ |
| Rohwerte, Inhalt | drei Spalten: „Rohwerte vom Sensor“ (ax, ay, az, wx, wy, wz, Roll, Pitch, Yaw), „Berechnet (aus den Rohwerten)“ (a vertikal, a horizontal, aRes), „Statistik seit dem Verbinden“; ohne Verbindung überall „–“ ✔ |
| Rohwerte, rechte Leiste (Story 56) | Meldung nach 2 Zeilen mit „…“; Status und Verbinden ohne Scrollen sichtbar ✔ |
| Neustart in Rohwerte | App beendet (`am force-stop`) und neu gestartet: `VIEW load raw`, Rohwerte wieder da ✔ |
| Neustart in Hanteltraining | auf Hanteltraining gewechselt, beendet, neu gestartet: `VIEW load barbell`, Hanteltraining wieder da ✔ |
| Wechsel im Log | z. B. `VIEW change from=default to=barbell discarded_curve=no ok=true`; alle Wechsel mit `ok=true` ✔ |

Hinweise:
- Im Log stehen zusätzlich Wechsel von 12:37–12:38, die nicht von mir kamen (vermutlich von Manfred am Gerät).
  Sie liefen ebenfalls ohne Fehler.
- Nicht ohne Sensor prüfbar: Werte in Rohwerte, Messung in Hanteltraining, die Sperre der Auswahl während einer
  Messung, das Verwerfen einer Kurve beim Wechsel (`discarded_curve=yes`).
- Die App steht am Ende auf „Rohwerte“ (passt für Test 3 und 3b).

## Hinweise

- Der Kalibrierstatus in Default ist nicht begrenzt (nicht Teil von Story 56). Normal ist er 2 Zeilen lang. Nur
  wenn die gespeicherte Kalibrierung unlesbar ist („Kalibrierung: keine (gespeicherte Kalibrierung unlesbar: …)“),
  kann er länger werden und die Leiste wieder zum Scrollen bringen.
- Die Werte je Messwert stehen nicht im Log (es gibt keine `SAMPLE`-Zeilen). Für die Abnahme brauche ich deine
  Notizen oder Fotos.
- Stimmt bei Test 3/3b ein Vorzeichen nicht, korrigiere ich nur `Attitude.up` samt Tests.

## Abnahme am Gerät – Anleitung

Vorbereitung: Sensor kurz bewegen, damit er aufwacht. App öffnen. Ggf. „Verbinden“ tippen.

**Zuerst 3 und 3b** (oben links „Default ▾“ antippen, „Rohwerte“ wählen):

- **3 – Ruhe in sechs Lagen:** Sensor nacheinander ruhig hinlegen: flach, auf dem Kopf, auf jede der vier Seiten.
  Erwartet je Lage: a vertikal etwa 0 (±0,05 g), a horizontal etwa 0, aRes etwa 1. Je Lage bitte Roll, Pitch,
  a vertikal, a horizontal notieren oder fotografieren. Zeigt eine Seite a vertikal etwa −2, stimmt ein Vorzeichen
  nicht.
- **3b – Über die Senkrechte kippen:** Sensor auf eine Seite stellen, bei der Pitch etwa ±90 zeigt, dann langsam
  darüber hinaus kippen und zurück. Erwartet: a vertikal bleibt durchgehend etwa 0, auch wenn Roll springt.

**Danach:**

1. **Auswahl:** Default, Hanteltraining, Rohwerte lassen sich wählen. App schließen und neu starten: die zuletzt
   gewählte Ansicht ist wieder da.
2. **Default:** wie bisher (verbinden, kalibrieren, messen, zoomen), nur ohne „Details“.
4. **Rohwerte – Anheben:** Sensor zügig anheben: a vertikal schlägt positiv aus, beim Abbremsen negativ. Seitlich
   schieben: a horizontal schlägt aus, a vertikal kaum.
5. **Hanteltraining – Messung:** Start, Sensor in der Hand einige Male heben und senken, dabei das Handgelenk drehen
   und kippen, Stopp. Die blaue Kurve zeigt das Heben und Senken, egal wie der Sensor gedreht war. Kein Kalibrieren
   zu sehen. Beide Häkchen schalten die Kurven ein und aus.
6. **Sperre:** Während einer Messung ist „… ▾“ ausgegraut und lässt sich nicht öffnen.
7. **Wechsel:** Nach Stopp andere Ansicht wählen: Verbindung bleibt, alte Kurve ist weg.
8. **Story 56:** In allen drei Ansichten ist die rechte Leiste ganz zu sehen, ohne Scrollen. Eine lange Meldung
   (z. B. „Sensor nicht gefunden“, wenn der Sensor schläft) endet nach 2 Zeilen mit „…“.

## Abnahme am Gerät

Abnahme Version 50 am S20 am 21.11.2026 durch Manfred: **alle Tests bestanden.**

- **3 – Ruhe in sechs Lagen:** a vertikal −0,02…+0,01 g, a horizontal 0,00…0,01 g, aRes 0,98…1,01 g.
  Vorzeichen korrekt, A1/A2 bestätigt.
- **3b – Über die Senkrechte kippen:** Pitch bis ±87°, beim Weiterkippen wird Pitch kleiner, Roll springt,
  a vertikal bleibt 0.
- **4 – Rohwerte, Anheben:** Anheben/Absenken und seitliches Schieben wie erwartet.
- **5 – Hanteltraining, Messung:** Messung mit beliebig gehaltenem Sensor: a vertikal zeigt jede Wiederholung,
  a horizontal klein und ≥ 0. Bei starkem Drehen des Handgelenks schlägt a horizontal deutlich aus (Bewegung,
  Rohdaten in Story 50). Kein Kalibrieren, Häkchen ok.
- **6 – Sperre:** ok.
- **7 – Wechsel:** ok.
- **2 – Default:** inkl. Kalibrieren ok.
