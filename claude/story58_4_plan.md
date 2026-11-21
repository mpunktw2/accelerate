# Story 58 – Optik „Tartan“ – Plan (Antwort auf das Briefing)

Stand 21.11.2026. Grundlage: `claude/story58_3_briefing.md`, `claude/story58_2_entwurf.pdf`, `claude/story58_1_auszug.md`
und der Code im Stand von Version 50 (Commit `7534a69`, Arbeitsbaum sauber). Nur gelesen, kein Code geändert.
Das S20 war beim Lesen nicht angeschlossen. Die Gerätemaße (V1) sind deshalb gerechnet und als Annahme A1
markiert. Vor dem Coding messe ich sie am Gerät nach.

Version dieser Story: N = 51.

---

## Kurzfassung

- **Platz (V1):** Mit 44 dp und 200 dp Breite passen die **vier Umschalter nicht** in eine Reihe (je 43 dp breit,
  „XYZ“ braucht etwa 51 dp). Vorschlag **D1: rechte Spalte 232 dp statt 200 dp.** Die Höhe reicht in Default
  knapp, aber nur, wenn die Kalibrierinfo höchstens 2 Zeilen hat. Vorschlag **D2: Kalibrierinfo höchstens
  2 Zeilen mit „…“**, voller Text ins Log.
- **Status (V2):** Alle Statustexte sind aufgeteilt in Art, Titel, Erklärung und Punktfarbe, feiner aufgeschlüsselt
  als im Auszug: 33 Zeilen (Tabelle unten).
  Alle Titel haben höchstens 25 Zeichen. Wo möglich, ist der alte Wortlaut nur aufgeteilt. Drei Titel sind neu
  formuliert (F2).
- **Bausteine (V3):** Das Theme deckt Farben, Schrift und Formen ab. Eigene kleine Composables gibt es für
  Hauptknopf, normalen Knopf, Textknopf, Umschalter, Profil-Pill, Versions-Pill, Statusblock und Logo.
- **Schrift (V4):** Die Datei kommt aus dem offiziellen Repo `google/fonts`. Ich habe geprüft, dass sie dort liegt
  (HTTP 200, 115 020 Byte). Die Lizenz OFL liegt in der APK unter `assets/licenses/`.
- **Icon (V5):** Das Logo steht im Maßstab 1:1 (64 → 64 dp), mittig im 108-dp-Feld, ganz in der sicheren Zone.
  Monochrom heißt hier: dieselben Formen in einer Farbe. Das kleine Logo hat keinen Querstrich und Strichstärke 6.
- **Entwurf (V6):** Es gibt 12 Unterschiede, die gewollt sind. Bei der Abnahme zählen sie nicht als Fehler.
- **UI-Texte (V7):** Heute steht in `strings.xml` nur **1** Text (`app_name`). Fest im Code stehen etwa **50** Texte
  der Oberfläche und etwa **90** Status-, Melde- und Kalibriertexte in der Logik. Vorschlag: In Story 58 kommen
  die Oberflächentexte nach `strings.xml`, auch alle neuen (Aufwand etwa 2–3 h). Die Texte der Logik kommen in
  einer eigenen Story (etwa 1,5–2 Tage). Das ist eine Abweichung vom Briefing (**D3**, Frage **F1**).

---

## V1 – Platz in der rechten Spalte

### Grundlagen (A1, am Gerät nachzumessen)
- S20 FE: 2400 × 1080 px, Dichte 2,625 → im Querformat etwa **914 × 411 dp**.
- `safeDrawing` zieht ab: oben die Statusleiste (etwa 24 dp), seitlich die Kameraöffnung bzw. die
  Navigationsleiste, je nach Bedienart unten die Gestenleiste. Nutzbare Höhe **etwa 380 dp**. Der Plan zu Story 49
  hat denselben Wert verwendet.
- Die Spalte hat oben und unten je 4 dp Rand. Für den Inhalt bleiben also etwa **372 dp**.

### Höhen (Default, ungünstigster Fall)

| Element | Höhe |
|---|---|
| Statusblock: Titel 15 sp (≈ 20 dp) + Erklärung 2 × 13 sp (≈ 2 × 17 dp), feste Höhe | 54 |
| Kalibrierinfo 13 sp, **2 Zeilen** (D2) | 34 |
| Start (Hauptaktion) | 52 |
| Verbinden/Trennen | 44 |
| Kalibrieren | 44 |
| Kalibrierung löschen (Textknopf, Antippfläche) | 44 |
| Überschrift „BESCHLEUNIGUNG“ 12 sp | 16 |
| Umschalter-Reihe | 44 |
| Abstände 7 × 4 dp | 28 |
| **Summe** | **360** |

- **Mit D2 passt es: 360 von etwa 372 dp, es bleiben etwa 12 dp.** Die Umschalter sitzen ganz unten. Darüber
  liegt ein flexibler Abstand, der den Rest aufnimmt.
- **Ohne D2:** Die längste Kalibrierinfo („Kalibrierung: keine (gespeicherte Kalibrierung unlesbar: Feld 12 ist
  keine gültige Zahl („…“))“) braucht bis zu 4 Zeilen. Das sind 34 dp mehr, also etwa 394 dp, und passt nicht.
  Der Fall ist selten (beschädigter Speicher), aber die Regel aus Story 56 gilt auch für ihn.
- Die Abstände sinken von heute 3 dp und Rand auf 4 dp. Mehr geht nicht. Die Spalte bleibt als Sicherheitsnetz
  scrollbar wie heute. Im Normalfall wird aber nichts gescrollt.
- **Hanteltraining:** 54 + 52 + 44 + 16 + 44 + 4 × 4 = 226 dp. Passt.
- **Rohwerte:** 54 + 44 + 4 = 102 dp. Passt.

### Breite (Umschalter)
- 200 dp minus 2 × 8 dp Rand = 184 dp. Vier Umschalter mit 3 × 4 dp Abstand ergeben je **43 dp**.
- Platzbedarf eines Umschalters: Rand innen 2 × 6 + Punkt 9 + Abstand 4 + Text. Bei „X“ (14 sp halbfett, etwa
  9 dp) sind das etwa 34 dp, bei „XYZ“ (etwa 26 dp) etwa **51 dp**. „XYZ“ passt also nicht. Mit verschieden breiten
  Knöpfen ginge es, dann wären X, Y und Z aber nur 38 dp breit und damit unter 44 dp.
- **D1: Spalte 232 dp** → innen 216 dp → je 51 dp. Das passt, und jeder Umschalter ist mindestens 44 dp breit.
  Hanteltraining: 2 × 106 dp.
- Folge: Das Diagramm wird 32 dp schmaler. Bei etwa 620 dp sind das rund 5 %. Im Entwurf ist die rechte Spalte im
  Verhältnis sogar etwas breiter (etwa 29 % der Breite).
- Nebeneffekt: Die Erklärung im Status hat 216 dp Platz, bei 13 sp also etwa 33 Zeichen je Zeile. „aus, außer
  Reichweite oder mit anderem Gerät verbunden“ (53 Zeichen) passt dann in 2 Zeilen.

### Kopfzeile
- Die Profil-Pill hat 44 dp statt heute 32 dp. Das Diagramm wird dadurch etwa 12 dp niedriger (rund 3 %).
- Breite: Pill „Profil Hanteltraining ▾“ etwa 170 dp, rechts Logo, Schriftzug und Versions-Pill etwa 190 dp. Für
  die Meldezeile bleiben etwa 250 dp, also etwa 38 Zeichen. Längere Meldungen enden mit „…“ (wie in R5 gewollt).
  Der volle Text steht im Log (siehe R5 unten).

---

## V2 – Statustabelle

Arten und Punktfarben: **Fehler** (rot `#B91C1C`, dazu zählt „Verbindung verloren“), **getrennt** und
**unterwegs** (beide `#A39185`), **verbunden** (grün `#2B8A3E`). Die Spalte „Zeichen“ zählt die Zeichen des
Titels.

| # | Heutiger Text | Art | Titel | Zeichen | Erklärung |
|---|---|---|---|---|---|
| 1 | Getrennt (Startwert) | getrennt | Getrennt | 8 | – |
| 2 | Verbinde … (suche Sensor) | unterwegs | Verbinde … | 10 | suche Sensor |
| 3 | Verbinde … (baue Verbindung auf) | unterwegs | Verbinde … | 10 | baue Verbindung auf |
| 4 | Verbinde … (zweiter Versuch) | unterwegs | Verbinde … | 10 | zweiter Versuch |
| 5 | Verbunden | verbunden | Verbunden | 9 | – |
| 6 | Getrennt (von Hand) – „Verbinden“ tippen | getrennt | Getrennt | 8 | von Hand – „Verbinden“ tippen |
| 7 | Getrennt (App im Hintergrund) | getrennt | Getrennt | 8 | App im Hintergrund |
| 8 | Verbindung verloren (Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0) | Fehler | Verbindung verloren | 19 | Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0 ¹ |
| 9 | Verbindung verloren (Status …) | Fehler | Verbindung verloren | 19 | Text aus `statusDe`, z. B. „Status 8: Zeitüberschreitung der Verbindung“ |
| 10 | Verbindung verloren (Bluetooth ausgeschaltet) | Fehler | Verbindung verloren | 19 | Bluetooth ausgeschaltet |
| 11 | Fehler (Bluetooth wurde ausgeschaltet) | Fehler | **Bluetooth ausgeschaltet** ² | 23 | während des Verbindens ² |
| 12 | Fehler (Kein Bluetooth auf diesem Gerät) – aus dem BLE-Client und aus der Activity | Fehler | Kein Bluetooth | 14 | auf diesem Gerät |
| 13 | Fehler (Bluetooth ist nicht bereit) | Fehler | Bluetooth nicht bereit | 22 | – |
| 14 | Fehler (Berechtigung für die Bluetooth-Suche fehlt) | Fehler | Berechtigung fehlt | 18 | für die Bluetooth-Suche |
| 15 | Fehler (Bluetooth-Suche fehlgeschlagen (Code N)) | Fehler | Suche fehlgeschlagen | 20 | Bluetooth-Suche, Code N |
| 16 | Fehler (Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden) | Fehler | Sensor nicht gefunden | 21 | aus, außer Reichweite oder mit anderem Gerät verbunden |
| 17 | Fehler (Berechtigung für die Bluetooth-Verbindung fehlt) | Fehler | Berechtigung fehlt | 18 | für die Bluetooth-Verbindung |
| 18 | Fehler (Verbindungsaufbau nicht möglich) | Fehler | **Keine Verbindung** ² | 16 | Verbindungsaufbau nicht möglich |
| 19 | Fehler (Verbindungsaufbau: Zeitüberschreitung nach N s) | Fehler | Keine Verbindung | 16 | Zeitüberschreitung beim Aufbau nach N s |
| 20 | Fehler (Verbindungsaufbau fehlgeschlagen (Status …)) | Fehler | Keine Verbindung | 16 | Text aus `statusDe`, z. B. „Status 133: allgemeiner Bluetooth-Fehler“ |
| 21 | Fehler (Dienste des Sensors nicht abrufbar [(Status N)]) | Fehler | **Sensor nicht nutzbar** ² | 20 | Dienste des Sensors nicht abrufbar [(Status N)] |
| 22 | Fehler (Sensor-Dienst FFE5 fehlt) | Fehler | Sensor nicht nutzbar | 20 | Sensor-Dienst FFE5 fehlt |
| 23 | Fehler (Sensor-Kennwert FFE4 fehlt) | Fehler | Sensor nicht nutzbar | 20 | Sensor-Kennwert FFE4 fehlt |
| 24 | Fehler (Benachrichtigungen nicht einschaltbar [(Status N)]) | Fehler | Sensor nicht nutzbar | 20 | Benachrichtigungen nicht einschaltbar [(Status N)] |
| 25 | Fehler (Bluetooth ist aus – Einschalten abgelehnt) | Fehler | Bluetooth ist aus | 17 | Einschalten abgelehnt |
| 26 | Getrennt (Bluetooth eingeschaltet – bitte „Verbinden“ tippen) | getrennt | Getrennt | 8 | Bluetooth eingeschaltet – bitte „Verbinden“ tippen |
| 27 | Bluetooth ist aus – „Verbinden“ tippen (automatisch, Info) | getrennt | Bluetooth ist aus | 17 | „Verbinden“ tippen |
| 28 | Bluetooth ist aus („Start“ getippt, Info, Systemdialog folgt) | getrennt | Bluetooth ist aus | 17 | – |
| 29 | Fehler (Bluetooth ist aus) („Verbinden“ getippt, Systemdialog folgt) | Fehler | Bluetooth ist aus | 17 | – |
| 30 | Fehler (Bluetooth ist aus – bitte in den Einstellungen einschalten) | Fehler | Bluetooth ist aus | 17 | bitte in den Einstellungen einschalten |
| 31 | Fehler (Standort ist aus – unter Android 11 für die Bluetooth-Suche nötig) | Fehler | Standort ist aus | 16 | unter Android 11 für die Bluetooth-Suche nötig |
| 32 | Fehler (Berechtigung „Geräte in der Nähe“ bzw. „Standort“ fehlt – bei „Verbinden“ bitte zulassen) | Fehler | Berechtigung fehlt | 18 | „Geräte in der Nähe“ (bzw. „Standort“) – bei „Verbinden“ bitte zulassen |
| 33 | Fehler (Berechtigung … fehlt – bitte in den App-Einstellungen erlauben) | Fehler | Berechtigung fehlt | 18 | „Geräte in der Nähe“ (bzw. „Standort“) – bitte in den App-Einstellungen erlauben |

¹ Länger als 2 Zeilen. Die Erklärung endet mit „…“, der volle Text steht im Log.
² Neu formuliert, weil der alte Text länger als 25 Zeichen ist oder kein kurzer Titel darin steckt (F2).

Regeln dazu:
- **Zusatz „(nach 2 Versuchen)“** (Story 48): Er wird an die Erklärung angehängt, bei Zeilen ohne Erklärung wird er
  selbst die Erklärung („nach 2 Versuchen“). Er kann bei jedem Setup-Fehler 12–24 vorkommen. Bei #16 wird die
  Erklärung dadurch zu lang und endet mit „…“, im Log steht der volle Text (A3).
- #28 und #29 unterscheiden sich wie heute nur in der Art. Heute fehlt bei #28 das Wort „Fehler“, künftig ist der
  Punkt grau statt rot.
- Die Zeilen der Tabelle im Auszug sind hier feiner aufgeteilt: Setup-Gründe einzeln (12–24) und Bluetooth aus je
  nach Auslöser (27–29). Inhaltlich fehlt keine.
- **Logzeile** (R4): `status: …` bleibt und enthält den vollen Text. Vorschlag für das Format (A2):
  `status: [error] Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden`.
  Die Art steht als englischer Schlüssel in Klammern (`error`, `disconnected`, `connecting`, `connected`). Bei
  „Verbunden“ gibt es wie heute keine `status:`-Zeile, dort steht `connected`.
- Der Grund in „Messung nicht gestartet: …“ (Meldezeile) bleibt inhaltlich gleich. Er wird aus Titel und
  Erklärung zusammengesetzt (Titel – Erklärung).

Umsetzung: neue reine Kotlin-Datei `ConnectionStatus.kt` mit `enum StatusKind` und `data class ConnectionStatus(kind, title,
detail)` sowie einer Funktion je Tabellenzeile bzw. Gruppe. `Wt901BleClient.fail(…)` liefert künftig Titel und
Erklärung getrennt statt eines `reasonDe` (`onSetupFailed(status: ConnectionStatus, logReason)`). Die Logik
(wann welcher Status) bleibt unverändert.

---

## V3 – Bausteine

| Baustein | Lösung |
|---|---|
| Theme | Neue Dateien `ui/theme/Color.kt` (alle Farben der Richtlinie, auch die Kurvenfarben, als `val`), `Type.kt` (Typografie: 15/13/12 sp, Roboto, dazu `BrandFont` Barlow), `Theme.kt` (`AccelerateTheme { … }` mit `lightColorScheme(…)`, `Typography`, `Shapes`). `MainActivity` ruft `AccelerateTheme` statt `MaterialTheme`. Kein Dunkelmodus, kein Dynamic Color. |
| Systemleisten | In `themes.xml`: `statusBarColor`/`navigationBarColor` `#FAF7F5`, `windowLightStatusBar`/`windowLightNavigationBar` = true. Auf dem S20 (Android 13) zeichnet die App nicht bis an den Rand, dort wirkt die Farbe. Ab Android 15 sind die Leisten durchsichtig, dort liegt der helle Hintergrund dahinter und die Symbole sind dunkel. Am Layout ändert sich nichts. |
| Hauptknopf | Material-`Button` mit eigenen Farben, Form (Radius 12) und Höhe 52, Text 18 sp fett. Hülle `PrimaryButton`. |
| Normaler Knopf | Material-`OutlinedButton` mit 2 dp Rand Anthrazit, Text 15 sp halbfett, Höhe 44. Deaktiviert: kein Rand (`border = null`), Hintergrund `#F5EFEB`. Hülle `SecondaryButton`. Radius 12 wie beim Hauptknopf (A4). |
| Textknopf | Material-`TextButton`, Schrift orange, deaktiviert `#A39185` ohne Hintergrund (A5). Hülle `QuietButton`. |
| Umschalter | **Eigenes Composable** `CurveToggle`: `Surface` + `Modifier.toggleable(role = Checkbox)`, Punkt 9 dp. Das Material-`FilterChip` hat feste Innenabstände, damit passt „XYZ“ nicht in 51 dp. |
| Profil-Pill | `OutlinedButton` (Rand 1,5 dp, ganz rund, 44 dp) mit `AnnotatedString`: „Profil “ grau + Name fett + „ ▾“. Menü: Material-`DropdownMenu` mit `shape` (14 dp), `containerColor` weiß und `shadowElevation`. Die Einträge sind `DropdownMenuItem` (48 dp). Der aktive Eintrag hat ein „✓“ in Orange als `leadingIcon` (Textzeichen, keine Icon-Bibliothek nötig) und den Hintergrund `#FBEFE8`. Die anderen Einträge haben links einen gleich breiten Platzhalter. |
| Versions-Pill | Eigenes kleines Composable: `Text` 12 sp auf `#F3E8E1`, ganz rund. Den Text liefert die reine Funktion `versionPill("51", "debug")` → „51 · Dev“, neben `versionLabel` in `AppVersion.kt`. |
| Statusblock | Eigenes Composable `StatusBlock`: Punkt 10 dp + Titel (15 sp halbfett, 1 Zeile, „…“), darunter die Erklärung (13 sp grau, `minLines = maxLines = 2`, „…“). Die Höhe ist fest. |
| Logo | Vektorgrafik `res/drawable/ic_logo_small.xml` mit `Image(painterResource(…))`, 26 dp. |
| Schriftzug | `Text("Accelerate", fontFamily = BrandFont)`, etwa 20 sp (Entwurf). |
| Kalibrier-Karte | Material-`Card` mit weißem Hintergrund, Radius 14, Schatten 4 dp. „Abbrechen“ als `SecondaryButton`. |
| Rechte Spalte | Weißer Hintergrund, links Trennlinie 1 dp `#EFE6E0`. Der linke Bereich hat den Hintergrund `#FAF7F5`, die Diagrammfläche ist weiß (R8). |
| Diagramm | `AccelChart`: Die Farben kommen aus `Color.kt` statt aus eigenen `private val`. Die Beschriftung bekommt 12 sp statt 11 sp und die Farbe `#52606D`. Der Hintergrund wird weiß gemalt. Sonst bleibt alles gleich. |
| Rohwerte | `ValueLine` neu: Bezeichnung, Punktlinie (eine Zeile Punkte, rechts abgeschnitten, nimmt den Rest der Breite) und Wert, alles in Monospace. Die Überschriften sind fett und auch in Monospace. Keine Karten. |

Die Bausteine liegen in `ui/Components.kt`. Ich lege also eine Theme-Datei, eine Bausteine-Datei und die
Statusdatei an, nicht mehr.

---

## V4 – Schrift

- Quelle: offizielles Repo `github.com/google/fonts`, Pfad `ofl/barlowsemicondensed/BarlowSemiCondensed-BoldItalic.ttf`
  (Abruf geprüft: HTTP 200, 115 020 Byte). Die Lizenz liegt im selben Ordner: `ofl/barlowsemicondensed/OFL.txt`.
- Ablage im Projekt: `app/src/main/res/font/barlow_semi_condensed_bold_italic.ttf`. Android verlangt Dateinamen
  in Kleinbuchstaben mit `_`.
- Lizenz: `app/src/main/assets/licenses/BarlowSemiCondensed-OFL.txt`. Damit liegt sie in der APK bei der Schrift,
  wie die OFL es beim Weitergeben verlangt. Im Bericht nenne ich Quelle, Commit-Stand des Repos und SHA-256 der
  Datei.
- Einbindung: `FontFamily(Font(R.font.barlow_semi_condensed_bold_italic, FontWeight.Bold, FontStyle.Italic))`.
  Keine Downloadable Fonts und keine neue Abhängigkeit.

---

## V5 – Icon

- **Adaptive Icon:** `res/mipmap-anydpi/ic_launcher.xml` (minSdk 30, also kein Ersatz-PNG nötig) mit
  `<background android:drawable="@color/ic_launcher_background"/>` (`#C2410C` in `res/values/colors.xml`; nur
  für das Icon, die App-Farben stehen in `Color.kt`), `<foreground>` = `@drawable/ic_launcher_foreground` und
  `<monochrome>` = `@drawable/ic_launcher_monochrome`. Im Manifest stehen `android:icon` und
  `android:roundIcon` = `@mipmap/ic_launcher`.
- **Geometrie Vordergrund:** Feld 108 × 108 dp. Die sichere Zone ist ein Kreis mit 66 dp Durchmesser um (54, 54).
  Das Briefing nennt 72 dp, das ist der sichtbare Bereich. Ohne das orange Quadrat umfasst die Grafik inklusive
  Strichstärke x 6,5…57,5 und y 9,5…47,5 (51 × 38 Einheiten, Mitte bei (32; 28,5)).
  - Maßstab 1:1, verschoben um (22; 25,5), damit die Mitte der Grafik auf (54, 54) liegt.
  - Die weitesten Punkte (die äußeren Linienenden) liegen dann 31,8 dp von der Mitte entfernt, also innerhalb von
    33 dp. Damit liegt alles in der sicheren Zone.
  - Größer geht nicht: Bei 72/64 (1,125) lägen die Linienenden bei 35,8 dp und würden von runden Masken
    abgeschnitten.
  - Ich zentriere nach der Grafik, nicht nach dem Feld 64 × 64. Im SVG sitzt die Grafik etwas höher als die Mitte
    (A6).
  - Kurve weiß, Strich 5. Querstrich weiß, Strich 4. Punkt `#1F2933`, r 5,5.
- **Monochrom:** dieselben drei Formen in einer Farbe, das System färbt sie ein. Der Punkt verschmilzt dabei mit
  der Spitze der Kurve. Das bleibt erkennbar und kommt ohne zusätzliche Form aus (A7).
- **Kleines Logo (Kopfzeile, 26 dp):** `ic_logo_small.xml`, viewBox 64: oranges Quadrat rx 15, Kurve weiß mit
  Strich 6, **ohne Querstrich**, Punkt anthrazit.

---

## V6 – Unterschiede Entwurf ↔ App (gewollt, kein Fehler bei der Abnahme)

1. **Peak-Punkt** (schwarzer Punkt an der Spitze in Default): gibt es in der App nicht.
2. **Beispielkurven:** Die App zeigt echte Messungen, vor der ersten Messung ein leeres Diagramm.
3. **Hanteltraining:** Überschrift „BESCHLEUNIGUNG“ und Achse „a [g]“ statt „GESCHWINDIGKEIT“ und „v [m/s]“
   (R11, erst Story 51).
4. **Version:** Die App zeigt „51 · Dev“ (Entwurf: „50 · Dev“).
5. **Status-Erklärung:** im Entwurf 1 Zeile mit „…“. Die App zeigt bis zu 2 Zeilen (R4), z. B. „aus, außer
   Reichweite oder / mit anderem Gerät verbunden“.
6. **Kalibrierinfo:** höchstens 2 Zeilen (D2), im Entwurf ebenfalls 2 Zeilen.
7. **Rechte Spalte:** etwas schmaler als im Entwurf (232 dp, D1).
8. **Rohwerte, Überschriften:** Die App behält „Berechnet (aus den Rohwerten)“ und „Statistik seit dem Verbinden“
   (Entwurf: „aus Rohwerten“, „seit Verbinden“), weil Texte unverändert bleiben (R2).
9. **Rohwerte, Statistik:** Wenn verbunden, zeigt die App wie heute die Zeile „Letzter Messwert vor x s“ und die
   Statistikzeilen (Dauer, Messwerte, Raten, Abstand, Lücken, Verworfene Blöcke). Der Entwurf zeigt nur den
   getrennten Zustand („–“). Lange Bezeichnungen wie „Abstand min / Mittel / max“ samt Wert passen nicht in eine
   Zeile. Dort bricht die Bezeichnung um, und die Punktlinie steht in der letzten Zeile.
10. **„Verbindungsabbrüche seit App-Start“:** Im Entwurf ist das auf 2 Zeilen gebrochen, in der App bricht es nur,
    wenn der Platz nicht reicht.
11. **Profil-Pill bei offenem Menü:** Im Entwurf ist der Rand orange und das Zeichen „▴“. Das steht nicht in der
    Richtlinie, die App bleibt bei „▾“ und dunklem Rand (F3).
12. **Rahmen um die Screens** (abgerundete Karte im Entwurf): Das ist nur die Darstellung im Entwurf, die App
    füllt den ganzen Bildschirm.

---

## V7 – UI-Texte

### Heute
- `res/values/strings.xml`: **1 Text** (`app_name`).
- Alles andere steht fest im Kotlin-Code:

| Datei | Anzahl | Texte |
|---|---|---|
| `SensorScreen.kt` | 35 (+ 6 Zahlenformate mit Einheit) | Knöpfe: Abbrechen, Stopp, Start … (verbinde), Start, Verbinden, Trennen, Kalibrieren, Kalibrierung löschen · Rohwerte-Überschriften: Rohwerte vom Sensor, Berechnet (aus den Rohwerten), Statistik seit dem Verbinden · Alter: Noch kein Messwert seit … s, Letzter Messwert vor … s · Statistik: Verbindungsabbrüche seit App-Start, Dauer, Messwerte, Rate letzte Sekunde, Rate gesamt, Abstand min / Mittel / max, Lücken (> 3 × Mittel), Verworfene Blöcke · Bezeichnungen: ax, ay, az, wx, wy, wz, Roll, Pitch, Yaw, a vertikal, a horizontal, aRes · Kopf: „Accelerate %s“, „%s ▾“ · Formate: g, °/s, °, Hz, ms, min |
| `chart/AccelChart.kt` | 2 | a [g], t [s] |
| `measurement/View.kt` | 3 | Profilnamen Default, Hanteltraining, Rohwerte |
| `measurement/Recording.kt` | 6 | `Curve.label` ax, ay, az, aRes, a vertikal, a horizontal (nur für die Häkchen benutzt) |
| **Oberfläche gesamt** | **≈ 46** | |
| `SensorViewModel.kt` | ≈ 40 | Status (9), Meldungen (≈ 20 Teile: Messung, Kalibrierung, Speicherfehler), Kalibrierschritte (3), Kalibrierinfo (3), Abbruchgründe (3) |
| `MainActivity.kt` | 11 | Status vor dem Verbinden (9) und die Namen der Berechtigungen (2) |
| `sensor/Wt901BleClient.kt` | 21 | Setup-Gründe (13), `statusDe` (8) |
| `sensor/ConnectRetry.kt` | 1 | „ (nach 2 Versuchen)“ |
| `sensor/CalibrationCalculator.kt`, `AxisCalibration.kt`, `CalibrationStore.kt` | 17 | Ablehnungsgründe der Kalibrierung, Gründe für eine unlesbare Kalibrierung |
| **Logik gesamt** | **≈ 90** | |

Neu in Story 58 dazu (etwa 8): „Profil“, „BESCHLEUNIGUNG“, X, Y, Z, XYZ, XY, Versions-Pill „%1$s · %2$s“.

### Wie Texte aus der Logik sauber aus Ressourcen kämen
- **Befund zur Frage im Briefing:** `Wt901BleClient` hat einen `Context` (er holt damit den `BluetoothManager`).
  Das ViewModel ist ein `AndroidViewModel` und hat die `Application`. Ohne Context sind nur die reinen
  Kotlin-Klassen (`CalibrationCalculator`, `AxisCalibration`, `ConnectRetry`, die neue `ConnectionStatus`).
- **Empfohlenes Muster:** Die Logik liefert Schlüssel und Parameter, die Oberfläche holt den Text. Konkret: eine
  kleine Klasse `UiText(@StringRes id, args)`. Status, Meldung und Kalibrierinfo werden zu `UiText` statt
  `String`, und die Oberfläche löst sie mit `stringResource` auf. Für die Logzeilen löst das ViewModel denselben
  Text über die `Application` auf. So bleiben die Logzeilen inhaltlich gleich.
- Der einfachere Weg wäre, dass das ViewModel `getString` direkt aufruft. Dann blieben aber bei einem
  Sprachwechsel zur Laufzeit alte Texte stehen, und die reinen Klassen hätten trotzdem Schlüssel nötig. Das
  empfehle ich nicht.

### Aufwand (grob)
- **Oberfläche (≈ 46 + 8 neue):** mechanisch, `stringResource` im Composable. Profilnamen: `View` bekommt eine
  `@StringRes`-Nummer statt `label`. `ViewTest` prüft heute `label` und müsste auf die Nummer umgestellt werden
  (eine Zeile). **Etwa 2–3 h.**
- **Logik (≈ 90):** `UiText`-Modell, rund 60 Aufrufstellen in VM, Activity und BLE-Client umstellen. Die
  Ablehnungsgründe der Kalibrierung bekommen Schlüssel. `CalibrationCalculatorTest` (5 Textprüfungen) und die
  neuen Statustests prüfen dann Schlüssel statt Text. Jede Logzeile mit deutschem Text muss gleich bleiben. **Etwa
  1,5–2 Tage**, mit Risiko für R2 (Logs, Verhalten).

### Vorschlag (D3, Entscheidung F1)
- **In Story 58:** alle Oberflächentexte nach `strings.xml`, auch alle neuen (Profil, Überschrift,
  Umschalter-Beschriftung, Versions-Pill, Profilnamen, Rohwerte-Bezeichnungen, Achsentitel).
- **Eigene Story „Texte aus Ressourcen“:** Status, Meldungen, Kalibrier- und BLE-Texte mit dem `UiText`-Muster.
- Das weicht vom Briefing ab: Die Statustexte schreibt Story 58 neu (R4), sie blieben trotzdem vorerst im Code
  (in `ConnectionStatus.kt`, an einer Stelle gesammelt).
- Gründe:
  - Story 58 ist eine Optik-Story mit „Verhalten bit-identisch“.
  - Der Status-Umbau ist hier ohnehin der riskanteste Teil.
  - Die Tests zur Statusaufteilung (Briefing, Abschnitt Tests) prüfen mit Text deutlich mehr als mit Nummern.
  - Die spätere Story fasst alle 90 Texte einheitlich an, statt die Hälfte jetzt und die Hälfte später.

---

## Abweichungen (D…)

- **D1** Rechte Spalte **232 dp** statt 200 dp, damit vier Umschalter mit mindestens 44 dp Breite in eine Reihe
  passen. Das Diagramm wird etwa 5 % schmaler.
- **D2** Kalibrierinfo **höchstens 2 Zeilen mit „…“** (heute ungekürzt). Neue Logzeile
  `calibration status: <voller Text>`, wenn sich der Text ändert.
- **D3** Texte der Logik (Status, Meldungen, Kalibrierung, BLE) erst in einer eigenen Story nach `strings.xml`
  (siehe V7).
- **D4** Format der `status:`-Logzeile ändert sich (siehe A2). Der Inhalt ist vollständig, aber ohne „Fehler (…)“.
- **D5** `Curve.label` wird nach dem Umbau nicht mehr gebraucht (die Umschalter zeigen X, Y, Z …) und entfällt.
  Die Schlüssel (`ax`, `av`, …) und die gespeicherte Sichtbarkeit bleiben (R11).
- **D6** Die Kopfzeile ist 44 dp hoch statt 32 dp. Das Diagramm wird etwa 12 dp niedriger.

## Annahmen (A…)

- **A1** S20 im Querformat etwa 914 × 411 dp, nutzbar etwa 380 dp hoch. Vor dem Coding messe ich am Gerät mit
  `wm size`/`wm density` und einem Screenshot nach. Weicht es ab, melde ich mich.
- **A2** Logformat `status: [error|disconnected|connecting|connected] Titel – Erklärung`.
- **A3** Der Zusatz „(nach 2 Versuchen)“ kommt an die Erklärung.
- **A4** Radius normaler Knöpfe 12 dp wie beim Hauptknopf (in der Richtlinie nicht angegeben).
- **A5** Deaktivierter Textknopf („Kalibrierung löschen“): nur graue Schrift, kein Hintergrund. So sieht man ihn
  von einem deaktivierten normalen Knopf weiterhin als Textknopf.
- **A6** Icon nach dem Inhalt zentriert, Maßstab 1:1.
- **A7** Monochrom-Icon: dieselben Formen in einer Farbe, Punkt und Spitze verschmelzen.
- **A8** Meldezeile R5: Heute gehen Meldungen **nicht** mit vollem Text ins Log. Neue Logzeile `message: <Text>`
  an jeder Stelle, die eine Meldung setzt (eine kleine Hilfsfunktion im ViewModel).
- **A9** Schriftzug „Accelerate“ etwa 20 sp (Größe nicht in der Richtlinie, aus dem Entwurf geschätzt).

## Offene Fragen (F…)

- **F1** V7: Logik-Texte in eine eigene Story (meine Empfehlung, D3), oder alles schon in Story 58 (etwa 1,5–2 Tage
  mehr)?
- **F2** V2: Sind die neu formulierten Titel in Ordnung?
  - #11 „Bluetooth ausgeschaltet“ / „während des Verbindens“
  - #18–20 „Keine Verbindung“
  - #21–24 „Sensor nicht nutzbar“
- **F3** Profil-Pill bei offenem Menü: wie in der Richtlinie (▾, dunkler Rand, meine Annahme), oder wie im Entwurf
  (▴, oranger Rand)?
- **F4** D1 (232 dp) und D2 (Kalibrierinfo 2 Zeilen): einverstanden?

---

## Umsetzungsplan

1. **Messen am S20** (A1): `wm size`, `wm density`, Screenshot von Version 50 in Default. Bei Abweichung melden.
2. **Theme:** `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`. Schrift und Lizenz (V4) ablegen. `themes.xml`
   Systemleisten. In `MainActivity` `AccelerateTheme` statt `MaterialTheme`, Hintergrund `#FAF7F5`.
3. **Bausteine** `ui/Components.kt`: PrimaryButton, SecondaryButton, QuietButton, CurveToggle, ProfileButton (mit
   Menü), VersionPill, StatusBlock, Logo.
4. **Status (R4):** `ConnectionStatus.kt`. `UiState.statusText` → `UiState.status`. `setStatus`, `showError`,
   `showInfo`, `onSetupFailed` und `Wt901BleClient.fail` liefern Titel und Erklärung. `status:`-Logzeile im neuen
   Format. Logik und Reihenfolge bleiben gleich.
5. **Kopfzeile:** Profil-Pill, Meldezeile einzeilig mit „…“ und `message:`-Log (A8), Logo, Schriftzug,
   Versions-Pill.
6. **Rechte Spalte:** 232 dp, weiß, Trennlinie. StatusBlock, Kalibrierinfo (2 Zeilen, Log), Knöpfe in neuen Stilen
   (gleiche Bedingungen für sichtbar und aktiv), flexibler Abstand, Überschrift „BESCHLEUNIGUNG“, Umschalter-Reihe
   (Default X Y Z XYZ, Hanteltraining Z XY). Die Absenkung auf 36 dp Mindestgröße entfällt.
7. **Diagramm, Kalibrier-Karte, Rohwerte** (R8, R9, Monospace mit Punktlinie).
8. **App-Icon** (V5), Manifest.
9. **Texte der Oberfläche nach `strings.xml`** (V7, Umfang nach F1).
10. **Version 51** in `app/build.gradle.kts`.
11. **Tests** (`gradlew test`): alle 109 bleiben grün. Neu: `ConnectionStatusTest` (jede Zeile der Tabelle V2,
    auch mit „nach 2 Versuchen“), `AppVersionTest` + `versionPill` („51 · Dev“, „51 · Rel“, sonst Build-Typ).
    Angepasst wird nur `ViewTest` (Prüfung auf `label` → Text-Ressource), und nur, wenn die Profilnamen nach F1
    in Story 58 nach `strings.xml` gehen.
12. **Build, Installation am S20, Selbstprüfung:** jede Ansicht, Menü offen, Fehlerstatus (Sensor aus, Bluetooth
    aus), gesperrte Knöpfe, Messung, Kalibrierung, Rohwerte verbunden. Vergleich mit dem Entwurf, Screenshots nur
    im Scratch-Ordner.
13. **Bericht** `claude/story58_5_bericht.md`.

Geänderte Dateien (Hauptteil): `MainActivity.kt`, `SensorScreen.kt`, `SensorViewModel.kt`, `chart/AccelChart.kt`,
`sensor/Wt901BleClient.kt`, `measurement/Recording.kt`, `measurement/View.kt`, `AppVersion.kt`,
`res/values/strings.xml`, `res/values/themes.xml`, `AndroidManifest.xml`, `app/build.gradle.kts`. Neu:
`ui/theme/*`, `ui/Components.kt`, `ConnectionStatus.kt`, `res/font/…`, `res/drawable/ic_*.xml`,
`res/mipmap-anydpi/ic_launcher.xml`, `res/values/colors.xml`, `assets/licenses/…`, zwei Testdateien.
