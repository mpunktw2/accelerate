# Story 58 – Optik „Tartan“ – Bericht

Stand 21.11.2026, Version **51** (Dev). Grundlage: `claude/story58_3_briefing.md`, Plan `claude/story58_4_plan.md`,
Freigabe vom 21.11.2026 (D1 abgelehnt, D2–D6 freigegeben, F1–F4 entschieden) und die Entscheidung „C“ nach dem
Nachmessen (A1). Kein Commit.

## Kurzfassung

- Die App hat jetzt die Optik „Tartan“: eigenes Theme, neue Knöpfe, Umschalter statt Häkchen, Kopfzeile mit Logo,
  Schriftzug und Versions-Pill, neue Kurvenfarben, Rohwerte in Monospace mit Punktlinien und ein App-Icon.
- Abläufe sind unverändert: wann ein Knopf da, aktiv oder gesperrt ist, Gesten, Speicherung der Sichtbarkeit,
  Sperre der Auswahl.
- Der Status ist zweiteilig: Punkt + Titel, darunter die Erklärung. Die Erklärung hat **1 Zeile** (Entscheidung C).
- Gekürzte Texte (Status, Kalibrierinfo, Meldezeile) zeigen beim Antippen oder langen Drücken den vollen Text.
- Alle Oberflächentexte kommen aus `strings.xml`. Die Texte der Logik folgen in Story 60.
- `gradlew test`: **117 Tests, alle grün** (109 bisherige + 8 neue).
- Build und Installation am S20 sind gelungen. Selbstprüfung unten.

## A1 – Nachmessen am S20 (vor dem Coding)

| | Annahme | Gemessen |
|---|---|---|
| Dichte | 2,625 | 3,0 (480 dpi) |
| Bildschirm quer | 914 × 411 dp | 800 × 360 dp |
| Ränder | – | oben 24 dp, links 29 dp (Kamera), rechts 48 dp (Navigationsleiste) |
| Nutzbar | ca. 380 dp hoch | ca. 723 × 336 dp |

Die Abweichung ist gemeldet. Entscheidung **C**:
- Status-Erklärung und Kalibrierinfo haben je 1 Zeile mit „…“, der volle Text erscheint im Tooltip.
- Die Abstände sind 3 dp.
- Die Knöpfe haben Richtliniengröße: Start 52 dp, die anderen 44 dp.

## Was umgesetzt ist

**Theme** (`ui/theme/Color.kt`, `Type.kt`, `Theme.kt`)
- Alle Farben der Richtlinie stehen in `Color.kt`, auch die Kurvenfarben (`Curve.color()`). An anderer Stelle stehen
  keine Farbwerte. Ausnahme: `res/values/colors.xml` für den Hintergrund des Plattform-Themes und den Hintergrund
  des Icons.
- Die Typografie verwendet Roboto mit 15/13/12 sp. Nur der Schriftzug „Accelerate“ ist in Barlow Semi Condensed
  Bold Italic gesetzt.
- Formen: Knöpfe mit Radius 12, Karte und Menü mit Radius 14.
- Kein Dunkelmodus, kein Dynamic Color.
- Systemleisten (`themes.xml`): Hintergrund `#FAF7F5`, dunkle Symbole.

**Bausteine** (`ui/Components.kt`)
- `PrimaryButton`, `SecondaryButton`, `QuietButton`, `CurveToggle`, `CurvesHeading`, `ProfileButton` mit Menü,
  `VersionPill`, `StatusBlock`, `CutText`.
- `CutText` kürzt einen Text auf eine Zeile mit „…“ und zeigt den vollen Text als Tooltip. Der Tooltip erscheint nur,
  wenn der Text wirklich gekürzt ist.

**Status** (`ConnectionStatus.kt`, R4)
- Jede Zeile der Tabelle V2 hat eine eigene Funktion. Titel wie freigegeben, auch F2: „Bluetooth ausgeschaltet“,
  „Sensor nicht verbunden“, „Keine Daten vom Sensor“.
- `Wt901BleClient` meldet Setup-Fehler als `ConnectionStatus`. Der Zusatz „(nach 2 Versuchen)“ kommt an die
  Erklärung.
- Logzeile im neuen Format (D4), z. B. `status: [error] Verbindung verloren – Bluetooth ausgeschaltet`.

**Kopfzeile**
- Profil-Pill „Profil <Name> ▾“, 44 dp hoch. Bei offenem Menü hat sie einen orangen Rand und „▴“ (F3).
- Menü: weiße Karte mit Schatten, aktiver Eintrag mit oranger Markierung „✓“, hinterlegt und fett.
- Meldezeile mit einer Zeile und „…“, voller Text als Tooltip. Neue Logzeile `message: …` (A8).
- Logo (26 dp, ohne Querstrich), Schriftzug, Pill „51 · Dev“.

**Rechte Spalte** (200 dp, weiß, Trennlinie links)
- Statusblock.
- Kalibrierinfo (nur Default): 1 Zeile mit Tooltip, neue Logzeile `calibration status: …` (D2).
- Start/Stopp (orange), Verbinden/Trennen, Kalibrieren, „Kalibrierung löschen“ als oranger Textknopf.
- Ein flexibler Abstand schiebt die Umschalter ans untere Ende. Darüber steht die Überschrift „BESCHLEUNIGUNG“.
- Umschalter: Default X · Y · Z · XYZ, Hanteltraining Z · XY.
- Die Spalte ist weiterhin scrollbar, aber nur als Sicherheitsnetz. Braucht sie das Scrollen, steht
  `UI side bar does not fit …` im Log.

**Diagramm** (R8)
- Weißer Hintergrund, Raster `#EFE6E0`, Nulllinie `#A39185`, Beschriftung 12 sp `#52606D`.
- Die Achsentitel kommen aus `strings.xml`. Kurvenfarben neu. Sonst unverändert.

**Kalibrier-Karte** (R9): weiß, Radius 14, Schatten, „Abbrechen“ als normaler Knopf.

**Rohwerte**
- Monospace 12 sp, Überschriften fett, Zeilen in der Form „Bezeichnung …… Wert“.
- Passt eine Zeile nicht, bricht nur die Bezeichnung um. Punktlinie und Wert stehen dann ungeteilt in der nächsten
  Zeile.
- Die Statistikspalte ist etwas breiter (Gewichte 1 / 1,1 / 1,3).

**App-Icon**
- `mipmap-anydpi/ic_launcher.xml` mit oranger Fläche, Vordergrund und Monochrom-Variante.
- `android:icon` und `android:roundIcon` im Manifest. Geometrie wie im Plan V5 (1:1, nach dem Inhalt zentriert).

**Schrift** (V4)
- `res/font/barlow_semi_condensed_bold_italic.ttf` aus `github.com/google/fonts`,
  `ofl/barlowsemicondensed/BarlowSemiCondensed-BoldItalic.ttf`. Letzter Commit dieser Datei im Repo:
  `89f5431ff0db41bd2fe3f7ba21a723a01622428b` (05.12.2018). 115 020 Byte.
- SHA-256 `65270ba022e056074b0b8f4a9e51a03b0df2e10d04700dcd0a792e524a87bced`.
- Lizenz: `app/src/main/assets/licenses/BarlowSemiCondensed-OFL.txt` (OFL 1.1, aus demselben Ordner).

**Texte** (F1): Alle sichtbaren Texte der Oberfläche stehen in `res/values/strings.xml`:
- Knöpfe, Profilnamen und Profil-Pill
- Überschrift und Beschriftung der Umschalter
- Achsentitel
- Rohwerte: Überschriften und Bezeichnungen

Einheiten in Zahlenformaten („g“, „°/s“, „Hz“, „ms“, „min“) bleiben in den Formatierungen im Code. `View.label` und
`Curve.buttonLabel` sind String-Ressourcen, `Curve.label` entfällt (D5).

**Version**: `versionCode` 51, `versionName` "51".

## Tests

- `gradlew test`: 117 Tests, 0 Fehler.
- Neu: `ConnectionStatusTest` (7 Tests: jede Zeile der Tabelle V2, Titel ≤ 25 Zeichen, „nach 2 Versuchen“,
  Volltext und Logtext) und `AppVersionTest.versionPillShowsNumberAndVariant`.
- Geändert: `ViewTest.orderAndFirstStart`. Statt der Namen prüft der Test jetzt die Schlüssel und die
  String-Ressourcen, wie in F1 freigegeben.

## Selbstprüfung am S20 (21.11.2026)

Geprüft mit Eingaben und Screenshots (nicht im Repo), verglichen mit `claude/story58_2_entwurf.pdf`. Der Sensor war
eingeschaltet.

| Prüfung | Ergebnis |
|---|---|
| Start, automatisches Verbinden | ok: grauer Punkt „Verbinde …“ / „suche Sensor“, dann grüner Punkt „Verbunden“ |
| Default | ok, entspricht dem Entwurf. Rechte Spalte vollständig ohne Scrollen, keine Logzeile `UI side bar does not fit` |
| Umschalter „XYZ“ bei 200 dp, Innenrand 2 dp | passt, keine Logzeile `UI curve toggle label cut` |
| Umschalter X aus/ein | ok, `DISPLAY save` wie bisher |
| Profilmenü | ok: oranger Rand, „▴“, aktives Profil mit „✓“ und hinterlegt |
| Profilwechsel Rohwerte → Default → Hanteltraining → Rohwerte → Default | ok, `VIEW change …` wie bisher |
| Messung Start/Stopp (5 s) | ok. Während der Messung sind Profil, Kalibrieren und „Kalibrierung löschen“ gesperrt (grau). Meldung „Messung beendet: 55 Mess…“, volle Meldung im Log |
| Tooltip Kalibrierinfo | ok: „Kalibriert am 21.11. um 15:23 (Schwerkraft 1,01 g)“ |
| Tooltip Meldezeile | ok: zweizeilige Blase mit dem vollen Text |
| Fehlerstatus: Bluetooth während der Verbindung aus (danach wieder eingeschaltet) | ok: roter Punkt „Verbindung verloren“ / „Bluetooth ausgeschaltet“ |
| Hanteltraining | ok: 2 Umschalter Z · XY unten, Überschrift „BESCHLEUNIGUNG“, Achse „a [g]“ |
| Trennen | ok: grauer Punkt „Getrennt“ / „von Hand – „Verbinden“ tip…“, nach Neustart kein automatisches Verbinden (wie bisher) |
| Rohwerte verbunden | ok: alle Werte und die Statistik ohne Scrollen sichtbar |
| Kalibrier-Karte | ok: weiße Karte, „Abbrechen“ als umrandeter Knopf. Die Kalibrierung endete von selbst („Keine Bewegung erkannt“), bevor ich „Abbrechen“ getippt habe. Der Tipp auf „Abbrechen“ ist also **nicht** geprüft |

Nicht geprüft (bitte bei der Abnahme):
- **App-Icon im App-Drawer und Themed Icons:** Den Launcher darf ich nicht bedienen und nicht fotografieren.
- **„Sensor nicht gefunden“** (Sensor aus).
- **„Abbrechen“ in der Kalibrier-Karte.**

### Befunde
- **Meldezeile:** Am S20 bleiben neben Profil-Pill und Logo etwa 150 dp, das sind rund 23–26 Zeichen.
  - Die Logik kennt **11 Arten von Meldungen**: Kalibrierung gelöscht (2), abgebrochen, nicht übernommen, interner
    Fehler, kalibriert, Messung nicht gestartet, keine Messwerte, nur ein Messwert, Messung beendet, Speichern der
    Ansicht fehlgeschlagen.
  - **Alle 11 sind länger und werden immer gekürzt.** Die kürzeste mögliche Meldung, „Keine Messwerte empfangen“
    (25 Zeichen), liegt an der Grenze.
  - Der volle Text erscheint beim Antippen und steht im Log (`message: …`).
- **Status-Erklärung** (etwa 27 Zeichen Platz): Etwa die Hälfte der Erklärungen wird gekürzt, z. B. „von Hand –
  „Verbinden“ tippen“, „aus, außer Reichweite oder …“, „Sensor nicht mehr erreichbar …“ und die Berechtigungstexte.
  Kurze Erklärungen wie „suche Sensor“ und „Bluetooth ausgeschaltet“ passen ganz.
- **Kalibrierinfo:** „Kalibriert am … (Schwerkraft … g)“ wird immer gekürzt, „Kalibrierung: keine“ nie.
- **„XYZ“ im Umschalter:** Der Text passt in die 200-dp-Spalte, die Breite ist aber knapp. Bei größer gestellter
  Schrift am Handy würde er gekürzt. Das stünde dann als `UI curve toggle label cut` im Log.
- **Verbunden ohne Erklärung:** Unter „Verbunden“ bleibt eine leere Zeile. Das ist gewollt (feste Höhe, damit
  nichts springt).

## Abweichungen vom Entwurf (V6, kein Fehler bei der Abnahme)

1. Kein Peak-Punkt. 2. Echte statt Beispielkurven. 3. Hanteltraining „BESCHLEUNIGUNG“ und „a [g]“ (Story 51).
4. Version „51 · Dev“. 5. Status-Erklärung 1 Zeile (wie im Entwurf). 6. **Kalibrierinfo 1 Zeile** (im Entwurf
2 Zeilen, Entscheidung C). 7. Rechte Spalte 200 dp (D1 abgelehnt). 8. Rohwerte-Überschriften im bisherigen
Wortlaut. 9. Rohwerte zeigen verbunden die Statistikzeilen, lange Bezeichnungen brechen um. 10. „Verbindungsabbrüche
seit App-Start“ bricht nur bei Platzmangel um. 11. Rahmen der Entwurfs-Screens gibt es nicht.

## Abnahmetests (Manfred am S20, Entwurf daneben)

Wie im Briefing (1–9). Dazu:

10. **Tooltip:** Auf die gekürzte Meldezeile, die Kalibrierinfo oder einen gekürzten Status tippen oder lange
    drücken. Eine dunkle Blase zeigt den ganzen Text. Ein Tipp daneben schließt sie. Bei nicht gekürztem Text
    erscheint nichts.
11. **Rohwerte:** Werte und Einheiten stehen nie zerrissen. Lange Bezeichnungen brechen um, der Wert steht rechts
    in der letzten Zeile.

## Geänderte und neue Dateien

- Geändert: `MainActivity.kt`, `SensorScreen.kt`, `SensorViewModel.kt`, `AppVersion.kt`, `chart/AccelChart.kt`,
  `measurement/Recording.kt`, `measurement/View.kt`, `sensor/Wt901BleClient.kt`, `res/values/strings.xml`,
  `res/values/themes.xml`, `AndroidManifest.xml`, `app/build.gradle.kts`, `AppVersionTest.kt`, `ViewTest.kt`.
- Neu: `ConnectionStatus.kt`, `ui/Components.kt`, `ui/theme/{Color,Type,Theme}.kt`, `res/values/colors.xml`,
  `res/font/barlow_semi_condensed_bold_italic.ttf`, `res/drawable/ic_launcher_foreground.xml`,
  `ic_launcher_monochrome.xml`, `ic_logo_small.xml`, `res/mipmap-anydpi/ic_launcher.xml`,
  `assets/licenses/BarlowSemiCondensed-OFL.txt`, `ConnectionStatusTest.kt`.

Commit (macht Manfred): `51: Story A58 - Optik Tartan`, Tag `v51`.

---

## Nachtrag 1 (21.11.2026, nach der Abnahme durch Manfred)

Umgesetzt, gebaut und am S20 installiert. `gradlew test`: **118 Tests, alle grün**. Kein Commit. Wo dieser Nachtrag
den Bericht oben ändert (Schrift, „Kalibrierung löschen“, Knopfgrößen, Umschalter), gilt der Nachtrag.

### Was geändert ist

1. **„Bluetooth ist aus“ ist immer ein Fehler (roter Punkt)**, auch #27 (automatisches Verbinden) und #28 („Start“
   getippt). Im `ConnectionStatusTest` sind beide Zeilen angepasst. Den Unterschied zwischen `showInfo` und
   `showError` gibt es weiterhin: Bei „Start“ wird der wartende Start nicht abgebrochen, das Verhalten bleibt also
   gleich.
2. **„Kalibrierung löschen“ entfällt.** Mit dem Knopf ist die Logik entfernt, die nur für ihn da war:
   - `ScreenActions.onClearCalibration`
   - `SensorViewModel.clearCalibration()` mit den beiden Meldungen „Kalibrierung gelöscht …“
   - `UiState.calibrated`
   - `CalibrationStore.clear()`
   - der Baustein `QuietButton` und der Text in `strings.xml`

   Eine neue Kalibrierung überschreibt die gespeicherte wie bisher.
3. **Überschrift „Beschleunigung“**: 12 sp, halbfett, grau, ohne Großbuchstaben und ohne Sperrung.
4. **Knopfgrößen:** Start/Stopp 44 dp hoch mit Text 16 sp fett. Normale Knöpfe 40 dp hoch mit Text 14 sp halbfett.
   Der Radius bleibt 12 dp.
5. **Verbinden/Trennen** in Default und Hanteltraining:
   - Solange keine Verbindung besteht, gibt es einen Knopf.
   - Bei bestehender Verbindung gibt es keinen Knopf.
   - **Annahme:** Während „Verbinde …“ steht wie bisher „Trennen“ (bricht den Aufbau ab). Erst wenn der Aufbau fertig
     ist, verschwindet der Knopf. Ist statt „Trennen“ dort „Verbinden“ gewünscht, bitte melden.

   In Rohwerte bleibt „Verbinden“/„Trennen“ wie bisher. Automatisches Verbinden, Trennen beim Gang in den
   Hintergrund und `manual_disconnect` sind unverändert. Um in Default zu trennen, geht man also über Rohwerte.
6. **Kopfzeile:**
   - Der Schriftzug entfällt, Logo und Pill „51 · Dev“ bleiben.
   - Antippen oder langes Drücken des Logos zeigt „WiMa Accelerate, Version 51, Dev“ (bei Release „Rel“). Der Text
     steht in `strings.xml`, die Variante kommt aus der neuen Funktion `versionVariant`.
   - Die Barlow-Schrift ist entfernt (`res/font/…ttf`, `assets/licenses/…OFL.txt`, `BrandFont`).
7. **Meldung nach der Messung:** „51 Werte · 5,0 s · 9,9 Hz“. Die Logzeile `message:` zeigt den neuen Text.
   - **Annahme:** Endet die Messung durch einen Abbruch, bleibt der Grund wie bisher in Klammern erhalten, z. B.
     „51 Werte · 5,0 s · 9,9 Hz (Verbindung verloren)“. Er geht sonst verloren.
   - Andere Meldungen sind unverändert.
8. **Umschalter Default in zwei Reihen:** oben X · Y · Z gleich breit, unten XYZ über die volle Breite. Innenrand
   6 dp, Höhe 44 dp. Hanteltraining hat eine Reihe Z · XY.

### Höhe der rechten Spalte in Default (ungünstigster Fall: nicht verbunden, Kalibrierinfo vorhanden)

| Element | dp |
|---|---|
| Status: Titel 20 + Erklärung 17 | 37 |
| Kalibrierinfo (1 Zeile) | 17 |
| Start | 44 |
| Verbinden | 40 |
| Kalibrieren | 40 |
| Überschrift „Beschleunigung“ | 16 |
| Umschalter Reihe 1 + Reihe 2 | 88 |
| Abstände 8 × 3 | 24 |
| **Summe** | **306 von etwa 328** |

- **Am S20 geprüft** (getrennt über Rohwerte, zurück in Default, Kalibrierinfo vorhanden): Alles ist ohne Scrollen
  sichtbar, über der Überschrift bleiben rund 25 dp frei. Keine Logzeile `UI side bar does not fit`.
- Verbunden fehlt der Knopf „Verbinden“, dann sind es etwa 40 dp mehr Luft.

### Meldezeile

- Ohne Schriftzug hat die Meldezeile jetzt etwa **265 dp**, das sind am S20 rund **48 Zeichen**. Vorher waren es
  etwa 150 dp bzw. 23–26 Zeichen.
- **Passen ganz:**
  - die neue Messmeldung („51 Werte · 5,0 s · 9,9 Hz“, auch mit „(getrennt)“ oder „(Verbindung verloren)“)
  - „Keine Messwerte empfangen“
  - „Nur ein Messwert empfangen – keine Kurve“
  - „Messung nicht gestartet: getrennt“
- **Werden noch gekürzt** (voller Text im Tooltip und im Log):
  - „Kalibrierung abgebrochen …“ (alle Varianten)
  - „Kalibrierung nicht übernommen: …“
  - „Kalibriert – Schwerkraft …, Bewegungsrichtung erkannt“
  - „Messung nicht gestartet: <Grund>“ mit längerem Grund, z. B. „Sensor nicht gefunden – …“
  - „Keine Messwerte empfangen – Messung beendet (…)“
  - „Ansicht gewählt, aber Speichern fehlgeschlagen …“
  - die Messmeldung mit dreistelliger Anzahl und „(Bluetooth ausgeschaltet)“ oder „(App im Hintergrund)“ (knapp)

### Selbstprüfung am S20

| Prüfung | Ergebnis |
|---|---|
| Default verbunden | ok: kein Verbinden-Knopf, nur Start und Kalibrieren, Umschalter in zwei Reihen, Überschrift „Beschleunigung“ |
| Default getrennt mit Kalibrierinfo (ungünstigster Fall) | ok: Verbinden sichtbar, Kalibrieren gesperrt, alles ohne Scrollen |
| Verbinden in Default | ok: „Verbinde …“, dann verschwindet der Knopf |
| Messung 5 s | ok: Meldung „51 Werte · 5,0 s · 9,9 Hz“, im Log `message: 51 Werte · 5,0 s · 9,9 Hz` |
| Logo antippen | ok: Tooltip „WiMa Accelerate, Version 51, Dev“ |
| Bluetooth aus beim App-Start (danach wieder eingeschaltet, `bluetooth_on=1`) | ok: **roter** Punkt „Bluetooth ist aus“ / „„Verbinden“ tippen“ |
| Hanteltraining verbunden | ok: nur Start, eine Reihe Z · XY |
| Rohwerte | ok: „Trennen“ wie bisher |

Hinweis: Beim Start lud die App die Sichtbarkeit `ax,av` (nur X bzw. Z ein). Das ist der gespeicherte Stand vom
Gerät, nicht von mir verstellt.

### Geänderte Dateien (Nachtrag)

- Geändert: `AppVersion.kt`, `CalibrationStore.kt`, `ConnectionStatus.kt`, `MainActivity.kt`, `SensorScreen.kt`,
  `SensorViewModel.kt`, `ui/Components.kt`, `ui/theme/Type.kt`, `res/values/strings.xml`, `AppVersionTest.kt`,
  `ConnectionStatusTest.kt`.
- Entfernt: `res/font/barlow_semi_condensed_bold_italic.ttf`, `assets/licenses/BarlowSemiCondensed-OFL.txt`.

---

## Nachtrag 2 (21.11.2026)

Umgesetzt, gebaut und am S20 installiert. `gradlew test`: **126 Tests, alle grün** (118 + 8 neue). Kein Commit.

### Was geändert ist

1. **Überschrift „Beschleunigung“** wie der Status-Titel: 15 sp, halbfett, Anthrazit. Sie ist jetzt etwa 20 dp statt
   16 dp hoch. Default im ungünstigsten Fall braucht damit rechnerisch **310 von etwa 328 dp**, es passt also weiter
   ohne Scrollen.
2. **Mindestens eine Kurve sichtbar** (Default und Hanteltraining, je Profil):
   - Die Regel steckt in der neuen reinen Funktion `CurveVisibility.toggle` (`measurement/CurveVisibility.kt`).
   - Der letzte eingeschaltete Umschalter eines Profils lässt sich nicht ausschalten. Ein Tipp darauf zeigt in der
     Meldezeile „Mindestens eine Kurve muss sichtbar sein“. Im Log stehen
     `DISPLAY toggle ignored curve=… reason=last_visible_of_view` und `message: …`.
   - Kurven des anderen Profils zählen nicht. Beispiel: In Hanteltraining ist nur Z an, in Default sind alle an.
     Dann lässt sich Z nicht ausschalten.
   - **Laden:** `DisplayStore.resolve` ist eine reine Funktion. Hat ein Profil gespeichert keine sichtbare Kurve
     (möglich mit Version 50/51), bekommt dieses Profil seine Erststart-Werte: Default XYZ, Hanteltraining Z und XY.
     Die anderen Profile behalten ihren gespeicherten Stand. Logzeile:
     `DISPLAY load view=<profil> had no visible curve stored -> first-start curves`.
   - Der korrigierte Stand wird beim Laden **nicht** gespeichert. Gespeichert wird er beim nächsten Tipp auf einen
     Umschalter (A). Bis dahin steht die Logzeile bei jedem Start.

### Tests (neu)
- `CurveVisibilityTest` (4 Tests):
  - Einschalten geht immer.
  - Ausschalten geht, solange eine andere Kurve des Profils an bleibt.
  - Die letzte Kurve lässt sich nicht ausschalten, Kurven des anderen Profils zählen nicht.
  - Reparatur nur für Profile ohne sichtbare Kurve.
- `DisplayStoreTest` (4 Tests):
  - Erststart.
  - Gespeicherte Werte bleiben.
  - Hanteltraining ohne sichtbare Kurve wird korrigiert.
  - Alles aus: beide Profile werden korrigiert.

### Selbstprüfung am S20

| Prüfung | Ergebnis |
|---|---|
| Überschrift | ok: „Beschleunigung“ gleich groß, gleich dick und gleich dunkel wie „Verbunden“ |
| Default: X, Y aus, dann Z antippen | ok: Z bleibt an, Meldung „Mindestens eine Kurve muss sichtbar sein“, Logzeilen wie oben |
| Hanteltraining: nur Z an, Z antippen | ok: Z bleibt an, gleiche Meldung |
| Rechte Spalte | ok: alles ohne Scrollen sichtbar |
| Laden mit gespeichertem „keine Kurve“ | am Gerät **nicht** geprüft. Dafür müsste ich die gespeicherten Daten der App von Hand verändern. Abgedeckt durch `DisplayStoreTest` |

Die Sichtbarkeit nach der Prüfung ist wie vorher: Default X, Y, Z, XYZ an; Hanteltraining Z an.

Befund: In Hanteltraining ist die Profil-Pill breiter. Dort hat die Meldezeile nur etwa 40 Zeichen Platz (Default:
etwa 48). „Mindestens eine Kurve muss sichtbar sein“ (40 Zeichen) wird dort knapp gekürzt („… sichtb…“). Der volle
Text steht im Tooltip und im Log.

### Geänderte Dateien (Nachtrag 2)
- Geändert: `DisplayStore.kt`, `SensorViewModel.kt`, `ui/Components.kt`.
- Neu: `measurement/CurveVisibility.kt`, `CurveVisibilityTest.kt`, `DisplayStoreTest.kt`.

---

## Nachtrag 3 (21.11.2026)

Umgesetzt, gebaut und am S20 installiert. `gradlew test`: **126 Tests, alle grün**. Der Test zur Versions-Pill ist
entfallen, `UiMessageTest` ist neu. Kein Commit.

### Was geändert ist

1. **Korrigierte Kurvenauswahl beim Laden wird sofort gespeichert.** Die Logzeile erscheint damit nur einmal:
   `DISPLAY load view=<profil> had no visible curve stored -> first-start curves, saved ok=<true|false>`.
   Schlägt das Speichern fehl, steht `ok=false` im Log, und beim nächsten Start kommt die Zeile wieder.
2. **Profil-Knopf** zeigt nur „<Name> ▾“ (offen „▴“), den Namen fett. Das Wort „Profil“ ist entfallen, auch aus
   `strings.xml`.
3. **Versions-Pill entfällt.** Die Version steht im Tooltip des Logos („WiMa Accelerate, Version 51, Dev“).
   - Entfernt sind `versionPill()`, der Baustein `VersionPill`, die Farbe `PillBackground` und der zugehörige Test.
   - `versionVariant()` bleibt, das Logo braucht es.
4. **Meldezeile mit Art** (ohne Punkt):
   - Info: grau `#52606D`.
   - Fehler/Hinweis: Anthrazit `#1F2933`.
   - Neue Klasse `UiMessage` (Art + Text).
   - Logzeile wie bei `status:`, z. B. `message: [info] 41 Werte · 4,0 s · 9,9 Hz` oder
     `message: [error] Mindestens eine Kurve muss sichtbar sein`.

### Alle Meldungen mit ihrer Art

| Meldung | Wann | Art |
|---|---|---|
| „<n> Werte · <t> s · <r> Hz“, ggf. mit Grund in Klammern | Messung beendet mit Kurve | Info |
| „Kalibriert – Schwerkraft … g, Bewegungsrichtung erkannt“ | Kalibrierung übernommen und gespeichert | Info |
| „Kalibrierung abgebrochen [(Verbindung beendet) / (App im Hintergrund)] – vorige Kalibrierung bleibt / – weiterhin keine Kalibrierung“ | Abbrechen getippt, Verbindung weg, App im Hintergrund | Info |
| „Kalibriert – … (Speichern fehlgeschlagen – gilt nur bis zum Schließen der App)“ | Kalibrierung übernommen, aber nicht gespeichert | Fehler |
| „Kalibrierung nicht übernommen: <Grund> – …“ | Kalibrierung abgelehnt (zu viel Bewegung, keine Bewegung …) | Fehler |
| „Kalibrierung nicht übernommen: interner Fehler (…) – …“ | Kalibrierung ungültig | Fehler |
| „Messung nicht gestartet: <Grund>“ | Start ohne Verbindung, Verbinden scheitert | Fehler |
| „Keine Messwerte empfangen [– Messung beendet (…)]“ | Messung ohne Werte | Fehler |
| „Nur ein Messwert empfangen – keine Kurve [– Messung beendet (…)]“ | Messung mit einem Wert | Fehler |
| „Ansicht gewählt, aber Speichern fehlgeschlagen – gilt nur bis zum Schließen der App“ | Profil gewechselt, Speichern fehlgeschlagen | Fehler |
| „Mindestens eine Kurve muss sichtbar sein“ | letzter Umschalter angetippt | Fehler |

Die beiden Meldungen „Kalibrierung gelöscht …“ gibt es seit Nachtrag 1 nicht mehr.

### Platz der Meldezeile (am S20 gemessen)

Ohne „Profil“ und ohne Versions-Pill:

| Profil | Platz | etwa Zeichen |
|---|---|---|
| Default | ca. 375 dp | 65–70 |
| Hanteltraining (längerer Name) | ca. 330 dp | 55–60 |
| Rohwerte | wie Default | 65–70 |

**Passen ganz:**
- alle Messergebnisse, auch mit Grund
- „Mindestens eine Kurve muss sichtbar sein“
- „Kalibriert – Schwerkraft … g, Bewegungsrichtung erkannt“
- „Kalibrierung abgebrochen – vorige Kalibrierung bleibt“ bzw. „… weiterhin keine Kalibrierung“
- „Keine Messwerte empfangen“
- „Nur ein Messwert empfangen – keine Kurve“
- „Messung nicht gestartet: <kurzer Grund>“, z. B. „getrennt“ oder „Bluetooth ist aus“

**Werden noch gekürzt** (voller Text im Tooltip und im Log):
- „Kalibrierung abgebrochen (Verbindung beendet / App im Hintergrund) – …“
- „Kalibrierung nicht übernommen: …“, fast alle Gründe
- „Kalibriert – … (Speichern fehlgeschlagen …)“
- „Messung nicht gestartet: <langer Grund>“, z. B. „Sensor nicht gefunden – aus, außer Reichweite …“
- „Keine Messwerte empfangen – Messung beendet (…)“ und „Nur ein Messwert … – Messung beendet (…)“ (in Default knapp,
  in Hanteltraining gekürzt)
- „Ansicht gewählt, aber Speichern fehlgeschlagen …“

### Selbstprüfung am S20

| Prüfung | Ergebnis |
|---|---|
| Profil-Knopf | ok: „Default ▾“, offen mit orangem Rand und „▴“, Menü wie bisher |
| Versions-Pill | ok: entfallen, rechts nur das Logo |
| Messung in Default | ok: „41 Werte · 4,0 s · 9,9 Hz“ in Grau, Log `message: [info] …` |
| Hanteltraining, letzten Umschalter Z antippen | ok: „Mindestens eine Kurve muss sichtbar sein“ in Anthrazit, ganz sichtbar, Log `message: [error] …` |
| Rechte Spalte | unverändert, ohne Scrollen |
| Speichern der korrigierten Auswahl beim Laden | am Gerät nicht geprüft (dafür müsste ich die gespeicherten Daten der App von Hand ändern). Die Auswahlfunktion ist durch `DisplayStoreTest` abgedeckt, das Speichern ist ein Aufruf von `DisplayStore.save` |

Die Sichtbarkeit nach der Prüfung ist wie vorher: Default X, Y, Z, XYZ an; Hanteltraining Z an.

### Geänderte Dateien (Nachtrag 3)
- Geändert: `AppVersion.kt`, `SensorScreen.kt`, `SensorViewModel.kt`, `ui/Components.kt`, `ui/theme/Color.kt`,
  `res/values/strings.xml`, `AppVersionTest.kt`.
- Neu: `UiMessage.kt`, `UiMessageTest.kt`.

---

## Nachtrag 4 (21.11.2026)

Umgesetzt, gebaut und am S20 installiert. `gradlew test`: **126 Tests, alle grün**. Kein Commit.

1. **Meldezeile, Art Fehler/Hinweis:** gleicher Stil wie der Status-Titel (15 sp, halbfett, Anthrazit). Die Art Info
   bleibt wie bisher (13 sp, grau).
   - **Kopfzeile nicht höher:** Ihre Höhe bestimmt der Profil-Knopf mit 44 dp, die Textzeile (20 dp) liegt darunter.
     Am S20 geprüft: Das Diagramm beginnt mit und ohne Fehlermeldung an derselben Stelle.
   - Folge für den Platz: Die größere, fette Schrift braucht mehr Breite. Fehlermeldungen passen jetzt etwa
     **53 Zeichen** (Default, Rohwerte) bzw. **46 Zeichen** (Hanteltraining) weit. Info-Meldungen bleiben bei 65–70
     bzw. 55–60 Zeichen.
   - Ganz passt weiterhin „Mindestens eine Kurve muss sichtbar sein“ (40 Zeichen).
   - Zusätzlich zur Liste in Nachtrag 3 werden nun gekürzt (voller Text im Tooltip und im Log):
     - „Messung nicht gestartet: <Grund>“ mit Gründen ab etwa 25 Zeichen
     - „Nur ein Messwert empfangen – keine Kurve“ mit Zusatz
     - „Keine Messwerte empfangen – Messung beendet (…)“
2. **Bestätigt aus Nachtrag 1, keine Änderung nötig:**
   - Während „Verbinde …“ bleibt „Trennen“ (Abbruch).
   - Der Abbruchgrund steht in Klammern hinter der Messmeldung.

### Selbstprüfung am S20

| Prüfung | Ergebnis |
|---|---|
| Hanteltraining, letzten Umschalter antippen | ok: „Mindestens eine Kurve muss sichtbar sein“ in 15 sp halbfett Anthrazit, ganz sichtbar, Log `message: [error] …` |
| Höhe der Kopfzeile | ok: unverändert, das Diagramm beginnt gleich hoch wie ohne Meldung |

### Geänderte Dateien (Nachtrag 4)
- Geändert: `SensorScreen.kt`.
