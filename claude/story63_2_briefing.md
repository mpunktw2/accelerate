# Story 63 – Briefing 2: Werte an einer Stelle der Kurve ablesen

Stand 26.11.2026 · Epic „Reaktivsprung“ · Android-Repo, main (Version 59) · Antwort in `claude/story63_3_plan.md`
Grundlage: Auszug `claude/story63_1_auszug.md`

## Ziel

Nach dem Stopp (und nach dem Wiederherstellen der letzten Messung) lassen sich an jeder Stelle der Kurve die genauen
Werte ablesen, ähnlich wie bei Garmin: eine senkrechte Linie mit einem kleinen Werte-Kästchen. Gilt für alle Profile
mit Diagramm: Default, Hanteltraining, Reaktivsprung. Version 60.

## Entscheidungen Manfred (26.11.2026)

- **Setzen und Verschieben:** Ein Tipp ins Diagramm setzt die Linie an diese Stelle. Ein Ziehen, das **nahe an der
  Linie** beginnt, verschiebt die Linie; ein Ziehen anderswo verschiebt wie bisher die Zeitachse.
- **Ausblenden:** Ein Tipp **auf die Linie** blendet sie aus; ein Tipp anderswo setzt sie an die neue Stelle.
- **Werte-Kästchen im Diagramm**, nahe an der Linie.

## Regeln

1. **Wann:** Nur wenn Gesten erlaubt sind (nach dem Stopp, nach dem Wiederherstellen), also nie während der Messung.
2. **„Nahe an der Linie“:** waagrechter Abstand ≤ 24 dp (Konstante). Gilt für Tipp (ausblenden) und Ziehen (verschieben).
3. **Zwei Finger** zoomen wie bisher; **Doppeltipp** zeigt wie bisher die ganze Messung. Ein einfacher Tipp darf
   wegen des Doppeltipps verzögert ankommen (≈ 300 ms) – in Ordnung. Der erste Tipp eines Doppeltipps darf die Linie
   nicht setzen oder ausblenden.
4. **Die Linie hängt an der Zeit, nicht am Pixel:** Beim Zoomen und Verschieben bleibt sie an derselben Stelle der
   Messung. Liegt sie außerhalb des sichtbaren Bereichs, wird sie (samt Kästchen) nicht gezeichnet, bleibt aber gesetzt.
   Gelöscht wird sie bei Start einer Messung, Profilwechsel und App-Neustart.
5. **Wert an der Linie:** genauer Abtastwert aus der Aufnahme am Index `round(t · rate)` (begrenzt auf 0 … size − 1),
   nicht aus der Ausdünnung. Die Linie rastet auf diesen Abtastzeitpunkt ein (`t = i / rate`).
6. **Kästchen-Inhalt** (Schrift 13 sp, Monospace für Zahlen, Zahlen rechtsbündig, deutsches Komma):
   - erste Zeile: Zeit „t 12,345 s“ (3 Nachkommastellen);
   - je **sichtbarer** Kurve eine Zeile: Farbpunkt (9 dp, Kurvenfarbe) + Name wie auf dem Umschalter + Wert mit Einheit:
     Default „X +0,12 g“ (2 Nachkommastellen, Vorzeichen bei den Achsen, XYZ ohne), Hanteltraining „Z +1,95 m/s“
     (2, mit Vorzeichen), Reaktivsprung „Z 18,0 cm“ (1).
   - **Reaktivsprung zusätzlich** (hier ist die Zeitachse das Wichtigste – Heli, 26.11.):
     - eine Zeile mit der Phase und der Zeit **seit Beginn dieser Phase / Dauer der Phase** in ms:
       „Sprung 2 · Kontakt 120 / 216 ms“, „Sprung 2 · Flug 180 / 430 ms“; in der Down-Phase nur
       „Sprung 2 · Niedersprung“ (ohne Zeiten); außerhalb eines Sprungs keine Zeile.
     - In der **Down-Phase** wird für s **kein Wert** angezeigt („Z –“), weil die Down-Phase nur angedeutet ist
       (keine Messgröße).
     - Die Phasengrenzen (erste Landung, Absprung, zweite Landung) sind die Werte aus der Erkennung, dieselben wie
       in der Tabelle; am Ende einer Phase steht also genau deren Dauer (z. B. „Flug 430 / 430 ms“).
7. **Kästchen-Lage:** oben in der Zeichenfläche, rechts neben der Linie; reicht der Platz rechts nicht, links davon.
   Es darf den y-Achsentitel oben links nicht verdecken (dann eine Zeile tiefer).
8. **Optik** (Designrichtlinie „Tartan“): Linie 1 dp Anthrazit `#1F2933`; Kästchen weiß, Rand 1 dp `#DDD0C7`,
   Radius 8 dp, Innenabstand 6 dp, Text Anthrazit, Namen grau `#52606D`.
9. Logzeile beim Setzen/Verschieben-Ende/Ausblenden (z. B. `CURSOR set t=12.345 i=2457`, `CURSOR hide`).

## Verifikationen vor dem Coding (Plan-Modus)

- **V1** Gestenerkennung: Wie lassen sich Tipp (mit Doppeltipp), Ziehen an der Linie, Ziehen der Zeitachse und
  Zwei-Finger-Zoom in `AccelChart` sauber unterscheiden (Compose-Gesten-APIs, Reihenfolge der `pointerInput`)?
  Risiken (z. B. Ziehen, das als Tipp erkannt wird)?
- **V2** Wo liegt der Zustand der Linie (UiState im ViewModel oder Compose-Zustand)? Vorschlag mit Begründung;
  Regel 4 muss erfüllt sein.
- **V3** Reine Logik als testbare Funktionen: x → t, t → Index → Werte je Kurve, Phase eines Sprungs zu t
  (zu `JumpDetector`), Lage des Kästchens (rechts/links).
- **V4** Passt das Kästchen mit 4 Kurven (Default) am S20 quer, ohne Kurven dauerhaft zu verdecken?

## Abnahmetests (Manfred, am S20, nach einer kurzen Messung)

1. **Setzen:** Nach dem Stopp in die Kurve tippen → eine dunkle senkrechte Linie mit Kästchen erscheint; Zeit und
   Werte stehen darin, je sichtbarer Kurve eine Zeile in deren Farbe.
2. **Verschieben:** Die Linie mit dem Finger fassen und ziehen → Linie und Werte laufen mit. Neben der Linie ziehen →
   die Zeitachse verschiebt sich wie bisher, die Linie bleibt an ihrer Stelle der Messung.
3. **Neu setzen und ausblenden:** Anderswo tippen → Linie springt dorthin. Auf die Linie tippen → sie verschwindet.
4. **Zoom und Doppeltipp:** Mit zwei Fingern zoomen → Linie bleibt an derselben Stelle der Messung. Doppeltipp → ganze
   Messung, Linie bleibt gesetzt (sofern sichtbar), es wird dabei keine neue Linie gesetzt.
5. **Profile:** In Default mit X, Y, Z, XYZ sichtbar → vier Wertezeilen; eine Kurve ausschalten → Zeile weg.
   Hanteltraining → eine Zeile v. Reaktivsprung (letzte Messung mit Sprüngen) → s und Phase; in der hellen
   Down-Phase „Niedersprung“ ohne Wert; im Flug-Scheitel der Wert = Höhe in der Tabelle. Linie an den Anfang des
   Flugs ziehen → „Flug 0 / … ms“, an das Ende → „Flug 430 / 430 ms“ (Dauer = Wert in der Tabelle); ebenso für den
   Kontakt.
6. **Während der Messung** tut ein Tipp nichts. Nach Start einer neuen Messung oder Profilwechsel ist die Linie weg.

Am S20 nur Funktionstest; der Praxistest kommt mit dem nächsten Release.

## Tests (Unit)

x → t (Ränder, Zoom), t → Index (Runden, Grenzen), Werte je sichtbarer Kurve, Phase eines Sprungs (vor, Down-Phase,
Kontakt, Flug, danach, zwischen zwei Sprüngen) mit der Test-CSV `18-51-18` (Tim), Lage des Kästchens am linken und
rechten Rand.

## Out of Scope

Mehrere Linien, Differenzen zwischen zwei Stellen, Werte während der Messung, Speichern der Linie über einen Neustart,
Ablesen in Rohwerte, neue Kurven, Kennzahlen, Änderungen an Erkennung, Tabelle oder CSV.

## Danach

Bericht `claude/story63_<n>_bericht.md`. Designrichtlinie zieht der Design-Chat nach.
