# Story 58 – Stand-Auszug für die Optik-Umstellung „Tartan“

Stand 19.11.2026, aktueller Arbeitsstand (App-Version 50, noch nicht committet, Basis `f3eb3c4`).
Nur gelesen, kein Code geändert. Grundlage: Quellcode unter `app/src`, `app/build.gradle.kts`,
`gradle/libs.versions.toml`.

Kurzfassung:
- Es gibt **kein eigenes Theme**. `MainActivity` ruft `MaterialTheme { … }` ohne Argumente auf. Damit gelten die
  Material-3-Standardwerte: helles Farbschema (das Lila von Material), Standard-Schrift, Standard-Formen.
- **Kein Dynamic Color, kein Dunkelmodus.** Die App ist immer hell, auch wenn das Handy auf dunkel steht.
- Direkt gesetzte Farben gibt es nur an **einer Stelle**: `chart/AccelChart.kt` (Kurvenfarben, Raster,
  Nulllinie, Beschriftung). Die Häkchen-Beschriftungen übernehmen die Kurvenfarbe.
- **Kein Launcher-Icon.** Im Manifest fehlt `android:icon`, und es gibt keinen `mipmap`-Ordner. Das Handy zeigt
  das Standard-Symbol von Android.
- **Keine eigenen Schriften.** Nur die Systemschrift und `FontFamily.Monospace` für die Zahlen der Rohwerte.
- **Keinen Peak-Marker** im Diagramm. Es gibt keinen Code dafür (siehe 3).
- **Keine UI-Tests.** Alle Unit-Tests prüfen reine Logik.

---

## 1. Theme

| Ort | Inhalt |
|---|---|
| `res/values/themes.xml` | `Theme.Accelerate`, Parent `android:Theme.Material.Light.NoActionBar` (Plattform-Theme, sonst leer). Der Kommentar sagt: die Oberfläche gestaltet Compose. |
| `AndroidManifest.xml:23` | `android:theme="@style/Theme.Accelerate"` an der `<application>` |
| `MainActivity.kt:103-114` | `setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { SensorScreen(…) } } }`, **ohne** `colorScheme`, `typography` oder `shapes` |

- Es gibt kein `Color.kt`, `Theme.kt` oder `Type.kt` und keine `colors.xml`.
- `colorScheme`: Standard `lightColorScheme()` von Material 3. `Surface` malt den Hintergrund in
  `colorScheme.surface`. Knöpfe, Häkchen, Menü und Karte nehmen ihre Farben aus dem Schema (primary,
  outline, …).
- Typografie: Standard `Typography()`. Verwendet werden `bodyMedium`, `bodySmall`, `labelSmall`, `labelLarge`
  und `headlineSmall` (Belegstellen in 2, 4, 5, 6).
- Formen: Standard `Shapes()`. Knöpfe sind voll gerundet, die Karte hat die Standard-Rundung.
- Dynamic Color: nicht verwendet (kein `dynamicLightColorScheme`). Dunkelmodus: nicht verwendet (kein
  `isSystemInDarkTheme`, kein `darkColorScheme`, kein `values-night`).
- Material 3 kommt über die Compose-BOM `2026.09.00` (`androidx.compose.material3:material3`).
- Edge-to-edge: wegen targetSdk 37 zeichnet Android bis an den Rand. `SensorScreen` hält den Inhalt mit
  `windowInsetsPadding(WindowInsets.safeDrawing)` frei. Die Farbe der Systemleisten wird nirgends gesetzt.

**Direkt im Code gesetzte Farben** (`grep Color(`): nur in `chart/AccelChart.kt:26-37`, siehe 3. Dazu
`SensorScreen.kt:319` (`color = curve.color()` für die Häkchen-Beschriftung). Sonst kommt jede Farbe aus dem
Theme.

## 2. Knöpfe und Bedienelemente

Alles liegt in `SensorScreen.kt`. Die rechte Leiste ist `SideBar` (Zeile 231 ff.): 200 dp breit, scrollbar,
Abstand 3 dp. Knöpfe dort: `fillMaxWidth().height(36.dp)`, `contentPadding` 8/2 dp, Beschriftung im
Standard-Stil (`labelLarge` aus dem Knopf).

### Auswahl oben (alle Ansichten)
- `ViewSelector` (Zeile 156-179): `OutlinedButton`, Höhe 32 dp, Padding 10/0 dp, Text `"<Ansicht> ▾"`.
- Gesperrt (`enabled = false`) während Messung, Kalibrierung oder wartendem Start.
- Darunter `DropdownMenu` mit einem `DropdownMenuItem` je Ansicht: „Default“, „Hanteltraining“, „Rohwerte“
  (aus `measurement/View.kt`). Die gewählte Ansicht steht **fett**.

### Rechte Leiste je Ansicht

| Element | Composable / Stil | Default | Hantel | Rohwerte | Zeile |
|---|---|---|---|---|---|
| Statustext (2 Zeilen, fett) | `Text` `bodySmall` | ✓ | ✓ | ✓ | 246-253 |
| Kalibrierstatus | `Text` `bodySmall` | ✓ | – | – | 254 |
| „Start“ / „Stopp“ / „Start … (verbinde)“ | `Button` (gefüllt) | ✓ | ✓ | – | 257-269 |
| „Verbinden“ (getrennt) bzw. „Trennen“ (sonst) | `OutlinedButton` | ✓ | ✓ | ✓ | 270-278 |
| „Kalibrieren“ | `OutlinedButton` | ✓ | – | – | 288-293 |
| „Kalibrierung löschen“ | `OutlinedButton` | ✓ | – | – | 294-299 |
| Häkchen ax, ay, az, aRes (2 × 2) | `CurveCheck` | ✓ | – | – | 302-311 |
| Häkchen „a vertikal“, „a horizontal“ (untereinander) | `CurveCheck` | – | ✓ | – | 280-285 |

- `CurveCheck` (Zeile 315-321): `Row` aus `Checkbox` (Standardfarben) und `Text` mit der Kurvenfarbe, fett.
  Die Mindestgröße zum Antippen ist auf 36 dp verkleinert
  (`LocalMinimumInteractiveComponentSize provides 36.dp`), damit die Leiste in die Querformat-Höhe passt.
- Gesperrt (`enabled`):
  - Start/Stopp: während Kalibrierung und wartendem Start.
  - Kalibrieren: nur wenn verbunden und weder Kalibrierung noch Messung noch wartender Start läuft.
  - Kalibrierung löschen: nur wenn kalibriert und weder Kalibrierung noch Messung läuft.

### Kalibrier-Karte (nur Default, während der Kalibrierung)
- `SensorScreen.kt:136-149`: `Card` in der Mitte über dem Diagramm, max. 520 dp breit.
- Darin die Anweisung (`headlineSmall`, fett) und „Abbrechen“ als `OutlinedButton`.

Weitere Bedienelemente gibt es nicht: kein TextButton, kein Schalter, keine Leiste oben (TopAppBar), kein
Dialog der App. Die Dialoge für Berechtigung und Bluetooth kommen vom System.
Im Diagramm wird mit Gesten bedient (Zoom, Verschieben, Doppeltipp), nicht mit Knöpfen.

## 3. Diagramm: Farben und Beschriftung

Alles in `chart/AccelChart.kt`:

| Element | Wert | Zeile |
|---|---|---|
| `Curve.color()` ax | `0xFFFF0000` rot | 26-33 |
| ay | `0xFF008000` grün | |
| az | `0xFF0000FF` blau | |
| aRes | `0xFF000000` schwarz | |
| a vertikal (AV) | `0xFF0000FF` blau | |
| a horizontal (AH) | `0xFFFF0000` rot | |
| Raster `GRID` | `0xFFDDDDDD`, 1 px | 35, 103, 114 |
| Nulllinie `ZERO_LINE` | `0xFF999999`, 1 px (die y-Rasterlinie bei 0) | 36, 103 |
| Beschriftung und Achsen `LABEL` | `0xFF444444`. Schrift 11 sp, ohne Familie, also Systemschrift. Auch die y-Achse links und die x-Achse unten sind 1 px in dieser Farbe. | 37, 59, 119-120 |
| Achsentitel | „a [g]“ oben links, „t [s]“ unten rechts | 121-124 |
| Linienstärke | 1,5 dp | 151 |
| Ränder | links 44, rechts 8, oben 8, unten 20 dp | 145-148 |

- Die Farben stehen als `private val`. Der Diagramm-Hintergrund wird nicht gemalt: man sieht den
  `Surface`-Hintergrund des Themes.
- Die Kommentarzeile 25 sagt: die Farben sind wie in der Desktop-App.
- **Peak-Marker: gibt es nicht.** Der einzige Treffer für „peak“ ist im Decimator (`chart/Decimator.kt:14`):
  dort bleiben Spitzen beim Ausdünnen der Punkte sichtbar. Im Diagramm wird nichts markiert.

## 4. Statusanzeige (rechte Leiste)

- Anzeige: `SensorScreen.kt:246-253`, `Text(ui.statusText, bodySmall, fett, minLines = 2, maxLines = 2,
  overflow = TextOverflow.Ellipsis)`.
- Die Zahl der Zeilen steht in `private const val STATUS_LINES = 2` (Zeile 57).
- **So ist die Kürzung gebaut (Story 56):** minLines und maxLines sind beide 2. Die Höhe bleibt also immer
  gleich, und die Knöpfe darunter springen nicht. Ein längerer Text wird mit „…“ abgeschnitten.
- Den vollen Text schreibt `setStatus` ins Log (`status: …`, `SensorViewModel.kt:697-701`). Bei
  `statusText = "Verbunden"` in `onConnected` (Zeile 251) gibt es keine `status:`-Logzeile. Dort steht die
  Zeile `connected` im Log.
- Entstehung: `UiState.statusText` (Startwert „Getrennt“). Gesetzt wird er über `setStatus`, `showError` und
  `showInfo` im `SensorViewModel`, und über `MainActivity` beim Prüfen vor dem Verbinden.

| Statustext | Bedingung | Ort |
|---|---|---|
| Getrennt | App-Start (Startwert) | VM:46 |
| Verbinde … (suche Sensor) | Verbinden begonnen / Suche läuft | VM:176, 235 |
| Verbinde … (baue Verbindung auf) | Sensor gefunden, Verbindungsaufbau | VM:236 |
| Verbinde … (zweiter Versuch) | Wiederholversuch nach Fehler (Story 48) | VM:237 |
| Verbunden | Verbindung steht | VM:251 |
| Getrennt (von Hand) – „Verbinden“ tippen | „Trennen“ getippt, oder automatisches Verbinden ausgelassen wegen Trennen von Hand | VM:184, 197, 722 |
| Getrennt (App im Hintergrund) | App in den Hintergrund während Verbinden/Verbunden | VM:203 |
| Verbindung verloren (Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0) | Verbindung weg mit Status 0 | VM:306 |
| Verbindung verloren (Status …) | Verbindung weg, anderer Status; Text aus `statusDe` (8, 19, 22, 34, 62, 133, 147 mit Klartext, sonst „Status N“) | VM:308 |
| Verbindung verloren (Bluetooth ausgeschaltet) | Bluetooth aus während verbunden | VM:145 |
| Fehler (Bluetooth wurde ausgeschaltet) | Bluetooth aus während Verbinden | VM:139 |
| Fehler (\<Grund\>) aus dem Verbindungsaufbau, bei Fehlschlag nach Wiederholung mit Zusatz „ (nach 2 Versuchen)“ | `onSetupFailed` (VM:299). Gründe aus `Wt901BleClient`: Kein Bluetooth auf diesem Gerät · Bluetooth ist nicht bereit · Berechtigung für die Bluetooth-Suche fehlt · Bluetooth-Suche fehlgeschlagen (Code N) · Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden · Berechtigung für die Bluetooth-Verbindung fehlt · Verbindungsaufbau nicht möglich · Verbindungsaufbau: Zeitüberschreitung nach N s · Verbindungsaufbau fehlgeschlagen (Status …) · Dienste des Sensors nicht abrufbar [(Status N)] · Sensor-Dienst FFE5 fehlt · Sensor-Kennwert FFE4 fehlt · Benachrichtigungen nicht einschaltbar [(Status N)] | BLE:91-371, 436-453 |
| Fehler (Bluetooth ist aus – Einschalten abgelehnt) | System-Dialog „Bluetooth einschalten“ abgelehnt | MA:59 |
| Getrennt (Bluetooth eingeschaltet – bitte „Verbinden“ tippen) | Bluetooth eingeschaltet, Auslöser war nicht ein Tipp auf Verbinden/Start | MA:63 |
| Fehler (Kein Bluetooth auf diesem Gerät) | kein Bluetooth-Adapter | MA:184 |
| Bluetooth ist aus – „Verbinden“ tippen | automatisches Verbinden, Bluetooth aus | MA:190 |
| Bluetooth ist aus | „Start“ getippt, Bluetooth aus (System-Dialog folgt) | MA:196 |
| Fehler (Bluetooth ist aus) | „Verbinden“ getippt, Bluetooth aus (System-Dialog folgt) | MA:198 |
| Fehler (Bluetooth ist aus – bitte in den Einstellungen einschalten) | System-Dialog nicht erlaubt | MA:206 |
| Fehler (Standort ist aus – unter Android 11 für die Bluetooth-Suche nötig) | Android 11, Standort aus | MA:214 |
| Fehler (Berechtigung „Geräte in der Nähe“ bzw. „Standort“ fehlt – bei „Verbinden“ bitte zulassen) | Berechtigung fehlt, Dialog möglich | MA:236-242 |
| Fehler (Berechtigung … fehlt – bitte in den App-Einstellungen erlauben) | Berechtigung fehlt, Dialog gesperrt | MA:236-242 |

(VM = `SensorViewModel.kt`, MA = `MainActivity.kt`, BLE = `sensor/Wt901BleClient.kt`)

Unter dem Status (nur Default) steht der **Kalibrierstatus** `ui.calibrationStatus`, normaler `bodySmall` und
nicht gekürzt (`refreshCalibrationUi`, VM:440-452). Mögliche Texte:
- „Kalibrierung: keine“
- „Kalibrierung: keine (gespeicherte Kalibrierung unlesbar: …)“
- „Kalibriert am TT.MM. um HH:MM (Schwerkraft x,xx g)“

## 5. Kopfzeile (über dem Diagramm bzw. den Rohwerten)

`SensorScreen.kt:104-117`: eine `Row` mit Padding links/rechts 8 dp und oben 4 dp, senkrecht mittig. Darin von
links nach rechts:
1. `ViewSelector`, die Auswahl (siehe 2).
2. Abstand 8 dp.
3. Meldezeile `Text(ui.message ?: "")`, `bodyMedium`, `maxLines = 2`, `weight(1f)`. Es gibt keine Kürzung mit
   „…“ (kein `overflow`), längerer Text wird also hart abgeschnitten. Die Meldungen sind: Ergebnis der Messung
   („Messung beendet …: n Messwerte, x s, y Hz“, „Keine Messwerte empfangen …“, „Nur ein Messwert empfangen …“,
   „Messung nicht gestartet: …“), Ergebnis der Kalibrierung („Kalibriert – Schwerkraft …“, „Kalibrierung nicht
   übernommen: …“, „Kalibrierung abgebrochen …“, „Kalibrierung gelöscht …“) und Speicherfehler der Ansicht.
   Die neueste Meldung ersetzt die alte.
4. Versionsanzeige `Text("Accelerate $versionName")`, `labelSmall`.

Woher Version und Variante kommen:
- `app/build.gradle.kts:33-34` setzt `versionCode = 50` und `versionName = "50"`. `buildConfig = true`.
- `MainActivity.kt:27`: `versionLabel(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TYPE)`.
- `AppVersion.kt` macht daraus „50 (Rel)“ für release, „50 (Dev)“ für debug, sonst „50 (<buildType>)“.
- Dieses Label wird als `versionName` an `SensorScreen` gegeben und steht auch in der Start-Logzeile.

## 6. Rohwerte

`RawValuesView` (`SensorScreen.kt:182-201`): eine `Row` mit 8 dp Rand, senkrecht scrollbar, 24 dp zwischen den
Spalten. Drei gleich breite Spalten (`weight(1f)`):

| Spalte | Überschrift (`labelLarge`) | Inhalt |
|---|---|---|
| 1 | „Rohwerte vom Sensor“ | `RawLines`: ax, ay, az (g), wx, wy, wz (°/s), Roll, Pitch, Yaw (°) |
| 2 | „Berechnet (aus den Rohwerten)“ | `CalculatedLines`: a vertikal, a horizontal (beide fett), aRes |
| 3 | „Statistik seit dem Verbinden“ (die Überschrift steht hier erst nach der Zeile mit dem Alter) | `StatisticsLines`: nur wenn verbunden die Zeile „Letzter Messwert vor x s“ bzw. „Noch kein Messwert seit x s“ (`bodySmall`), dann die Überschrift, dann `StatsLines` (Dauer, Messwerte, Rate letzte Sekunde, Rate gesamt, Abstand min/Mittel/max, Lücken, Verworfene Blöcke) oder „–“, dann „Verbindungsabbrüche seit App-Start“ |

- Jede Wertzeile ist `ValueLine` (Zeile 363-374): `Row` mit der Bezeichnung links (`bodySmall`, `weight(1f)`)
  und dem Wert rechts (`bodySmall` mit `FontFamily.Monospace`, wahlweise fett).
- Zahlen im deutschen Format (Komma), fehlende Werte als „–“.
- Abstand zwischen den Zeilen 2 dp.
- Der Einzelwert „–“ bei fehlender Statistik ist ein `Text` ohne Stil, also im Standardstil des Themes.

## 7. Launcher-Icon und App-Name

- **Es gibt kein Icon.** `res/` enthält nur `values/strings.xml` und `values/themes.xml`. Es gibt keinen
  `mipmap-*`- oder `drawable`-Ordner, kein adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml`) und kein
  monochromes Icon.
- Im Manifest steht an `<application>` weder `android:icon` noch `android:roundIcon` (`AndroidManifest.xml:21-23`).
  Das Handy zeigt also das Standard-Symbol von Android.
- Für ein eigenes Icon braucht es:
  - neue Dateien unter `res/mipmap-*`,
  - ein adaptive icon mit `<foreground>`, `<background>` und `<monochrome>` (für themenbasierte Symbole ab
    Android 13),
  - `android:icon` (und gegebenenfalls `android:roundIcon`) im Manifest.
  minSdk ist 30, adaptive icons gehen also immer. Ein PNG-Satz als Ersatz ist nicht nötig.
- App-Name: `res/values/strings.xml`, `app_name = "Accelerate"`, im Manifest `android:label="@string/app_name"`.
  Der Name in der Kopfzeile („Accelerate 50 (Dev)“) steht dagegen fest im Code (`SensorScreen.kt:116`) und
  kommt nicht aus `app_name`.

## 8. Schriften

- Eigene Schriften: **keine**. Es gibt keinen `res/font`-Ordner und keine `FontFamily(Font(…))`.
- Verwendet werden die Systemschrift (über die Standard-Typografie) und `FontFamily.Monospace`, nur in
  `ValueLine`. Die Diagrammbeschriftung nutzt `TextStyle(fontSize = 11.sp)` ohne Familie.
- Möglichkeiten zum Einbinden:
  - **Als Ressource:** `.ttf`/`.otf` nach `app/src/main/res/font/` legen (Dateiname klein, mit `_`), in Compose
    `FontFamily(Font(R.font.name, FontWeight.Normal), …)` schreiben und über eine eigene `Typography` an
    `MaterialTheme(typography = …)` geben. Das braucht keine neue Abhängigkeit, geht offline und sieht auf
    jedem Gerät gleich aus. Die APK wird um die Schriftdatei größer. Die Lizenz muss das Mitliefern erlauben
    (Google Fonts meist OFL).
  - **Downloadable Fonts:** Abhängigkeit `androidx.compose.ui:ui-text-google-fonts` (Version über die BOM),
    `GoogleFont.Provider` mit den Zertifikaten der Google-Play-Dienste als Array-Ressource, und
    `Font(GoogleFont("Name"), provider)`. Die Schrift wird zur Laufzeit von den Google-Play-Diensten geladen.
    Beim ersten Mal braucht das Netz, bis dahin oder bei einem Fehler zeigt die App die Systemschrift. Das
    wäre ein Rückfall, den man nicht sieht. Er widerspricht der Regel „keine stillen Ausweichwerte“ und hängt
    von den Play-Diensten auf dem Gerät ab.
  - Für diese App passt die **Ressource** besser (KISS, offline, ein und dasselbe Aussehen). Das ist eine
    Einschätzung, keine Entscheidung.

## 9. Tests, die die Oberfläche berühren

- Es gibt keine UI-Tests: keinen Ordner `androidTest`, keine Abhängigkeit auf Compose-UI-Test oder Espresso,
  keine Screenshot-Tests.
- Die Unit-Tests unter `app/src/test` prüfen Logik, die nur mittelbar mit der Anzeige zu tun hat:
  - `AppVersionTest`: Text „N (Rel)/(Dev)“
  - `chart/NiceTicksTest`, `YAxisTest`, `TimeViewportTest`, `DecimatorTest`: Achsenteilung, y-Bereich,
    Zeitfenster, Ausdünnen
  - `measurement/ViewTest`: Ansichten und Schlüssel
- Farben, Schriften und der Aufbau der Oberfläche werden von keinem Test berührt. Eine reine Optik-Umstellung
  bricht deshalb keinen bestehenden Test, solange `Curve`, `View` und `versionLabel` unverändert bleiben.

---

## Angesehen / bewusst weggelassen

Angesehen:
- `AndroidManifest.xml`, `res/values/strings.xml`, `res/values/themes.xml`, `app/build.gradle.kts`,
  `gradle/libs.versions.toml`
- `MainActivity.kt`, `SensorScreen.kt`, `chart/AccelChart.kt`, `AppVersion.kt`, `measurement/View.kt`, `Curve`
  in `measurement/Recording.kt`, `DisplayStore.kt`, `ViewStore.kt`
- In `SensorViewModel.kt`: `UiState`, alle Stellen mit Status und Meldungen
- In `sensor/Wt901BleClient.kt`: alle `fail(…)`-Gründe, `statusDe`, die Wiederholung in `fail`
- `ConnectRetry.AFTER_RETRY_SUFFIX_DE`
- Liste der Testdateien und Suche nach UI-Testabhängigkeiten
- Suche nach `Color(`, `Typography`, `Shapes`, `FontFamily`, `isSystemInDarkTheme`, `dynamic`, `peak`

Bewusst weggelassen:
- Die BLE-Logik, Kalibrierung, Statistik und das Parsen im Einzelnen, weil sie für die Optik keine Rolle spielen.
- Der Inhalt der Unit-Tests: nur, was sie prüfen.
- Die Referenzsysteme (Desktop, Bridge), weil die Farben dort schon im Kommentar von `Curve.color()` genannt sind.
- Kein Build, keine Installation, kein Screenshot vom Gerät.
- Zu Downloadable Fonts habe ich nicht im Netz nachgelesen. Die Angaben in 8 sind Allgemeinwissen und sollten
  vor der Umsetzung gegen die aktuelle Android-Doku geprüft werden.
- Story-Dateien 50–57 liegen nicht unter `claude/`. Die Story-56-Kürzung habe ich nur aus dem Code beschrieben.
