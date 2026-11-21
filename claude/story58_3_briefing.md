# Story 58 – [A] Optik „Tartan“ – Briefing

Stand 20.11.2026 (ergänzt um die Kurvenauswahl, R11, und die Prüfung der UI-Texte, V7). Grundlage:
`claude/story58_1_auszug.md` (Arbeitsstand Version 50), Designrichtlinie (unten Abschnitt „Richtlinie“, Quelle im
Claude-Projekt `claude/designrichtlinie.md`, Nachtrag 20.11.2026) und der Entwurf `claude/story58_2_entwurf.pdf`
**vom 20.11.2026** (vier Screens: Default, Hanteltraining, Profilauswahl offen, Rohwerte).

Umsetzung **erst nach dem Commit von Version 50**. Version dieser Story: **N = 51**.

## Ziel

Die App bekommt die Optik „Tartan“: eigenes Theme (Farben, Schrift, Formen), neue Knopfstile, Umschalter statt
Häkchen, neue Kopfzeile mit Logo, neue Kurvenfarben, Rohwerte im Monospace-Stil, App-Icon.
**Abläufe und Funktionen bleiben unverändert.** Ausnahmen (von Manfred entschieden):
1. Statusanzeige zweizeilig: Titel + Erklärung (statt eines gekürzten Satzes).
2. Profil-Knopf beschriftet „Profil <Name> ▾“.
3. Meldezeile einzeilig mit „…“ in der Kopfzeile (siehe R5).
4. Kurvenauswahl mit Überschrift (Messgröße) und Knöpfen nur nach Richtung: X · Y · Z · XYZ bzw. Z · XY (siehe R11).

## Richtlinie (verbindlich, Auszug aus `designrichtlinie.md`)

**Farben**
| Rolle | Wert |
|---|---|
| Tartan-Orange (Hauptaktion, App-Icon) | `#C2410C` |
| Anthrazit (Text, Umrandungen, aktive Umschalter) | `#1F2933` |
| Grau Nebentext | `#52606D` |
| Hintergrund | `#FAF7F5` |
| Fläche (rechte Spalte, Diagramm, Menü, Karte) | `#FFFFFF` |
| Trennlinien, Diagrammraster | `#EFE6E0` |
| Rand inaktiver Umschalter | `#DDD0C7` |
| Nulllinie, Punkt „getrennt“ | `#A39185` |
| Pill-Hintergrund (Version) | `#F3E8E1` |
| Deaktiviert Hintergrund / Schrift | `#F5EFEB` / `#A39185` |
| Statuspunkt Fehler / verbunden | `#B91C1C` / `#2B8A3E` |
| Aktiver Menüeintrag Hintergrund | `#FBEFE8` |

**Kurvenfarben** (fest, nirgends sonst verwenden): X (ax) und XY (a horizontal) `#C2410C`, Y (ay) `#2B8A3E`,
Z (az bzw. a vertikal) `#1D4ED8`, XYZ (aRes) `#1F2933`. Kein Peak-Marker (gibt es in der App nicht).

**Kurvenauswahl – Überschrift und Beschriftung** (Nachtrag 20.11.2026)
- Über den Umschaltknöpfen die Messgröße als Überschrift: 12 sp, fett, Großbuchstaben, grau `#52606D`, Sperrung 1 sp.
- Knöpfe nennen nur die Richtung: ein Buchstabe = eine Achse (mit Vorzeichen), mehrere Buchstaben = Resultierende
  (Betrag) aus diesen Achsen. Gemeint sind die verrechneten Achsen (Kalibrierung bzw. Lage), angezeigt ohne Strich.
- Default: „BESCHLEUNIGUNG“, Knöpfe X · Y · Z · XYZ (bisher ax, ay, az, aRes).
- Hanteltraining: Knöpfe Z · XY (bisher a vertikal, a horizontal); Überschrift siehe R11.

**Knöpfe**
- Hauptaktion (Start/Stopp): orange gefüllt, weiße Schrift fett 18 sp, Höhe 52 dp, Radius 12 dp. Höchstens eine je Screen.
- Normale Aktion (Verbinden/Trennen, Kalibrieren, Abbrechen in der Kalibrier-Karte): weiß, 2 dp Rand Anthrazit,
  Schrift Anthrazit halbfett 15 sp, Höhe 44 dp.
- Seltene/riskante Aktion (Kalibrierung löschen): Textknopf ohne Rahmen, Schrift orange.
- Deaktiviert: Hintergrund `#F5EFEB`, Schrift `#A39185`, ohne Rahmen.
- Kurvenauswahl: Umschaltknöpfe statt Häkchen, je mit Farbpunkt 9 dp in der Kurvenfarbe. Ein: Anthrazit gefüllt,
  weiße Schrift, Farbpunkt mit weißem Ring. Aus: weiß, Rand `#DDD0C7`, Schrift `#52606D`. In einer Reihe am
  unteren Ende der rechten Spalte, darüber die Überschrift (siehe unten).
- Antippbare Fläche mindestens 44 dp, besser 48 dp.

**Kopfzeile (alle Profile)**
- Links Profil-Knopf als Pill (Höhe 44 dp, Rand 1,5 dp Anthrazit): „Profil“ (grau) + Name (fett) + ▾.
- Menü: weiße Karte mit Schatten, Radius 14 dp, Einträge 48 dp. Aktiver Eintrag: oranges Häkchen, Hintergrund
  `#FBEFE8`, fett.
- Rechts: Logo 26 dp (kleine Variante, siehe Icon), Schriftzug „Accelerate“ (Barlow Semi Condensed Bold Italic),
  Pill mit Version/Variante „50 · Dev“ bzw. „50 · Rel“.

**Statusanzeige (rechte Spalte oben)**: Punkt 10 dp + Titel halbfett 15 sp, darunter Erklärung 13 sp grau.
Punktfarbe: Fehler `#B91C1C`, getrennt `#A39185`, verbunden `#2B8A3E`. Kalibrierinfo darunter 13 sp grau.

**Schrift**: Systemschrift (Roboto); 15 sp normal, 13 sp klein, 12 sp Achsbeschriftung. Nur der Schriftzug
„Accelerate“ in Barlow Semi Condensed Bold Italic.

**Rohwerte**: bewusst schlicht – Monospace für alles (Überschriften fett), Bezeichnung und Wert mit Punktlinie
verbunden („ax ........... –“), keine Karten. Kopfzeile und Statusspalte wie in allen Profilen.

**Logo / App-Icon** (SVG, viewBox 0 0 64 64):
```svg
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
  <rect width="64" height="64" rx="15" fill="#C2410C"/>
  <path d="M9 45 H21 L32 15 L43 45 H55" fill="none" stroke="#FFFFFF" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M26.2 34 H37.8" fill="none" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round"/>
  <circle cx="32" cy="15" r="5.5" fill="#1F2933"/>
</svg>
```
- Adaptive Icon: Hintergrund einfarbig `#C2410C`; Vordergrund Kurve weiß, Punkt Anthrazit, innerhalb der sicheren
  Zone; dazu `<monochrome>` für Themed Icons.
- Unter ca. 32 dp (Kopfzeile): ohne Querstrich, Strichstärke 6.

## Fachliche Ausgangslage (aus dem Auszug)

- Kein eigenes Theme: `MaterialTheme {}` ohne Argumente (Material-Lila), kein Dynamic Color, kein Dunkelmodus.
- Farben direkt nur in `chart/AccelChart.kt` und für die Häkchen-Beschriftung.
- Kein Launcher-Icon, keine eigenen Schriften, keine UI-Tests.
- Rechte Leiste 200 dp, Knöpfe 36 dp, Mindestantippgröße auf 36 dp gesenkt, damit alles in die Höhe passt.
- Statustext ist ein einzelner String (`ui.statusText`), gesetzt an vielen Stellen (Tabelle im Auszug, Abschnitt 4).
- Kopfzeile: `ViewSelector` „<Ansicht> ▾“, Meldezeile (2 Zeilen, hart abgeschnitten), „Accelerate 50 (Dev)“.

## Regeln

**R1 Theme zentral.** Eigene Theme-Datei(en) (Farben, Typografie, Formen) und wenige eigene Bausteine für die
Knopfstile und den Kurven-Umschalter. Keine Farbwerte verstreut im Code; Kurvenfarben an einer Stelle.
Kein Dunkelmodus, kein Dynamic Color – die App ist immer hell. Systemleisten passend (heller Hintergrund, dunkle
Symbole).

**R2 Verhalten bit-identisch.** Wann welcher Knopf da, aktiv oder gesperrt ist, Texte der Knöpfe, Gesten im
Diagramm, Speicherung der Kurvensichtbarkeit, Logzeilen, Sperre der Auswahl: alles wie in Version 50.
Ausnahmen nur R4, R5 und die Beschriftung des Profil-Knopfs.

**R3 Rechte Spalte.** Reihenfolge wie heute; Kurven-Umschalter in einer Reihe ganz unten (Default 4, Hanteltraining 2).
Alles muss im Querformat am S20 ohne Scrollen sichtbar sein, auch im ungünstigsten Fall (Default, lange
Fehlermeldung, Kalibrierinfo) – die Regel aus Story 56 bleibt. Antippgröße möglichst 44 dp; wenn das mit 200 dp
Breite bzw. der Höhe nicht geht, im Plan einen Vorschlag machen (z. B. Breite der Spalte), nicht still verkleinern.

**R4 Statusanzeige zweizeilig.**
- Jeder Status besteht künftig aus **Art** (Fehler / getrennt / unterwegs / verbunden), **Titel** (kurz, 1 Zeile)
  und **Erklärung** (optional, höchstens 2 Zeilen, sonst „…“). Feste Höhe, damit nichts darunter springt.
- Das Wort „Fehler“ entfällt im Titel; die Art zeigt der rote Punkt. Beispiel aus dem Entwurf:
  ● „Sensor nicht gefunden“ / „aus, außer Reichweite oder mit anderem Gerät verbunden“.
- Punktfarbe: Fehler und „Verbindung verloren“ rot, getrennt und unterwegs („Verbinde …“) `#A39185`, verbunden grün.
- Die `status:`-Logzeile bleibt mit dem vollen Text (Titel + Erklärung).
- Die Aufteilung aller Statustexte (Tabelle im Auszug, Abschnitt 4) legt der Plan als Tabelle vor (V2).

**R5 Meldezeile.** Bleibt in der Kopfzeile zwischen Profil-Knopf und Logo, 13 sp grau, **einzeilig**, bei Überlänge
„…“. Inhalt und Logik unverändert; der volle Text steht im Log (falls heute nicht, Logzeile ergänzen).

**R6 Version.** Die Pill zeigt „N · Dev“ bzw. „N · Rel“. `versionLabel` und die Start-Logzeile („50 (Dev)“) bleiben
unverändert; die Pill ist nur eine andere Darstellung.

**R7 Schriftzug.** Barlow Semi Condensed Bold Italic als Schriftdatei unter `res/font/` (keine Downloadable
Fonts – kein stiller Rückfall auf die Systemschrift). Lizenz (OFL) mitliefern, Ort im Plan nennen.

**R8 Diagramm.** Hintergrund Fläche weiß, Raster `#EFE6E0`, Nulllinie `#A39185`, Beschriftung und Achsen `#52606D`
12 sp, Kurvenfarben wie oben. Linienstärke, Ränder, Achsentitel, Zoom: unverändert.

**R9 Kalibrier-Karte.** Weiße Karte, Radius 14 dp, leichter Schatten; „Abbrechen“ als normale Aktion. Text
unverändert.

**R11 Kurvenauswahl (Nachtrag 20.11.2026).** Überschrift und Knopfbeschriftung wie in der Richtlinie.
- Die Überschrift nennt **die Größe, die tatsächlich angezeigt wird**. Nach Story 58 zeigt das Hanteltraining noch
  Beschleunigung: Überschrift dort „BESCHLEUNIGUNG“, Achse weiter „a [g]“. „GESCHWINDIGKEIT“ und „v [m/s]“ wie im
  Entwurf kommen erst mit Story 51 (der Entwurf zeigt den Zielzustand).
- Nur die **Anzeige** ändert sich: Kurvenschlüssel (`ax`, `av` …), gespeicherte Sichtbarkeit, Logzeilen und die
  Bezeichnungen in „Rohwerte“ (ax, ay, az, a vertikal, a horizontal, aRes = Rohwerte bzw. berechnete Werte) bleiben.

**R12 UI-Texte in `strings.xml`.** Alle sichtbaren Texte der App (Knöpfe, Überschriften, Status, Meldungen, Profilnamen,
Rohwerte-Bezeichnungen) sollen aus `res/values/strings.xml` kommen, damit eine weitere Sprache später nur eine weitere
Datei ist. Mehrsprachigkeit selbst ist nicht Teil der Story. Umfang erst nach V7 entscheiden.

**R10 App-Icon.** Adaptive Icon mit Hintergrund, Vordergrund und Monochrom aus der SVG oben; `android:icon` im
Manifest. App-Name unverändert („Accelerate“).

## Verifikationen vor dem Coding (Plan-Modus)

- **V1 Platz:** Höhen und Breiten der rechten Spalte im ungünstigsten Fall je Ansicht rechnen (S20 Querformat,
  Insets). Passt es mit 44 dp? Passen 4 Umschalter in eine Reihe bei 200 dp? Sonst Vorschlag (D…).
- **V2 Statustabelle:** jeder Statustext aus dem Auszug → Art, Titel, Erklärung, Punktfarbe. Vollständige Tabelle
  im Plan; Titel höchstens ca. 25 Zeichen.
- **V3 Bausteine:** welche Material-3-Komponenten über das Theme passen und wo eigene Composables nötig sind
  (Haupt-/Normal-/Textknopf, Umschalter, Profil-Pill, Versions-Pill, Statusblock).
- **V4 Schrift:** Bezugsquelle der Barlow-Datei (offizielles Google-Fonts-Repo), Dateiname, Lizenzablage.
- **V5 Icon:** Geometrie des Vordergrunds in der sicheren Zone (108/72 dp), Monochrom-Variante, kleine Variante für
  die Kopfzeile (ohne Querstrich, Strich 6).
- **V6 Entwurf:** Abweichungen zwischen Entwurf und App, die sich aus R2 ergeben (z. B. Peak-Punkt, Beispielkurven,
  Statistikzeilen in Rohwerte, „GESCHWINDIGKEIT“/„v [m/s]“ im Hanteltraining) – kurz auflisten, damit die Abnahme
  sie nicht als Fehler zählt.
- **V7 UI-Texte:** Welche sichtbaren Texte stehen heute in `strings.xml`, welche fest im Code (Kotlin)? Zählung und
  Liste nach Datei. Dazu: Statustexte und Meldungen entstehen im ViewModel bzw. in `Wt901BleClient` (ohne Context) –
  wie kämen sie sauber aus Ressourcen (z. B. ViewModel liefert Schlüssel + Parameter, die Oberfläche holt den Text)?
  Aufwand grob schätzen. Vorschlag: was in Story 58 mitgeht (mindestens alle Texte, die diese Story ohnehin neu
  schreibt oder ändert), was später als eigene Story. Die Log-Texte bleiben Englisch im Code.

Ergebnis in `claude/story58_4_plan.md`: Findings, Abweichungen D…, Annahmen A…, offene Fragen F…. Erst nach
Freigabe Code ändern.

## Umsetzung

1. Theme und Bausteine.
2. Kopfzeile (Profil-Pill, Meldezeile, Logo, Schriftzug, Versions-Pill).
3. Rechte Spalte: Statusblock (R4), Knöpfe, Umschalter.
4. Diagramm-Farben, Kalibrier-Karte, Rohwerte.
5. App-Icon.
6. `gradlew test` (alle grün, keine bestehenden Tests ändern außer wo der Statustext geprüft wird – dann im Plan nennen),
   Build, Installation am S20.
7. **Selbstprüfung am S20** (Eingaben und Screenshots erlaubt, Screenshots nicht ins Repo): jede Ansicht, Menü offen,
   Fehlerstatus, gesperrte Knöpfe; Vergleich mit dem Entwurf; Befunde in den Bericht.
8. Bericht `claude/story58_<n>_bericht.md`.

## Tests (Unit)

- Statusaufteilung (Art/Titel/Erklärung) für jeden Eintrag der Tabelle aus V2, falls als reine Funktion umgesetzt.
- Versions-Pill: „50 · Dev“ / „50 · Rel“.
- Alle bestehenden 109 Tests bleiben grün.

## Abnahmetests (Manfred am S20, Entwurf daneben)

1. **App-Icon:** Im App-Drawer erscheint das orange Icon mit der weißen Kurve und dem dunklen Punkt. Bei
   eingeschalteten „Designsymbolen“ (Themed Icons) erscheint die einfarbige Variante.
2. **Default:** Screen sieht aus wie im Entwurf „Profil Default“ – Kopfzeile mit „Profil Default ▾“, Logo,
   „Accelerate“, „50 · Dev“; rechts Status mit Punkt, Kalibrierinfo, oranger „Start“, umrandetes „Verbinden“,
   „Kalibrieren“, oranger Text „Kalibrierung löschen“, unten vier Umschalter mit Farbpunkten.
3. **Hanteltraining:** wie Entwurf „Profil Hanteltraining“, unten zwei Umschalter.
4. **Profilauswahl:** Menü wie im Entwurf, aktives Profil mit orangem Häkchen und hinterlegt.
5. **Rohwerte:** Monospace mit Punktlinien, wie im Entwurf.
6. **Status:** Sensor aus, „Verbinden“: roter Punkt, „Sensor nicht gefunden“, darunter die Erklärung. Sensor an,
   verbinden: grüner Punkt „Verbunden“. „Trennen“: grauer Punkt.
7. **Funktion unverändert:** Verbinden, Kalibrieren, Messen, Zoomen, Umschalter ein/aus, Profilwechsel, Sperre
   während der Messung – alles wie in Version 50. Nach Neustart sind die Umschalter so wie zuvor.
8. **Platz:** In allen Ansichten ist die rechte Spalte ganz sichtbar, ohne Scrollen, auch mit Fehlermeldung.
9. **Kurvenfarben und Beschriftung:** Default: Überschrift „BESCHLEUNIGUNG“, Knöpfe X (orange), Y (grün), Z (blau),
   XYZ (anthrazit). Hanteltraining: Überschrift „BESCHLEUNIGUNG“ (Geschwindigkeit erst ab Story 51), Knöpfe Z (blau),
   XY (orange). Die Kurven haben dieselben Farben wie ihre Knöpfe. Welche Kurven sichtbar sind, ist nach dem Update
   so wie vorher.

## Out of Scope

- Dunkelmodus, Dynamic Color
- Jede Änderung an Abläufen, Texten der Knöpfe, Meldungsinhalten (außer der Aufteilung in R4), Logik
- Peak-Marker, neue Funktionen, Linienarten für Farbschwäche
- Mehrsprachigkeit (nur die Vorbereitung nach R12/V7); Geschwindigkeit im Hanteltraining (Story 51)
- UI- oder Screenshot-Tests
- Desktop-App
- Tab A (nur S20)

## Konventionen

- `CLAUDE.md` gilt.
- Version: `versionCode` 51, `versionName` "51".
- Commit (macht Manfred): `51: Story A58 - Optik Tartan`, Tag `v51`.
- Bericht: `claude/story58_<n>_bericht.md` (nächste freie Nummer).
