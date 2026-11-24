# Story 61 – Absturz beim Zoomen – Briefing

Stand 24.11.2026. Grundlage: `claude/story61_1_auszug.md`.

## Ziel

Nach dem Stopp lässt sich die Kurve wieder zoomen und verschieben, ohne dass die App abstürzt. Gilt für alle Profile
mit Kurve und alle Raten.

## Ausgangslage

Die Ursache steht im Auszug (Abschnitt 4) und ist schlüssig: Im Zweig mit Ausdünnung von `Decimator.points` liegt
der Nachbarwert links vom sichtbaren Bereich in Spalte −1. `column` ist mit −1 vorbelegt, also läuft der erste Wert in
den `else`-Zweig, und `value(minI)` wird mit `minI = −1` aufgerufen. Der Fehler tritt auf, sobald die Ansicht nicht
bei 0 s beginnt und mehr Werte sichtbar sind als die Zeichenfläche Pixelspalten hat.

## Regeln

- Der erste Wert einer Messung beginnt immer eine neue Spalte. Ein Startwert für `column`, den keine echte Spalte
  annehmen kann, genügt. Kein Abfangen der Exception, keine Sonderbehandlung von −1 an anderer Stelle.
- Die gezeichnete Kurve bleibt sonst unverändert (bit-identisch für die Gesamtansicht ab 0 s).
- `Recording.value(curve, i)` prüft den Index gegen `size` und scheitert laut, wenn er außerhalb liegt (heute
  liefert ein Index zwischen `size` und Kapazität stillschweigend 0,0). Fehlermeldung Englisch, mit Index und Größe.

## Verifikationen vor dem Coding (V1–V3)

- **V1:** Bestätige die Ursache mit einem Unit-Test, der **vor** der Korrektur rot ist: Ausdünnung (mehr Werte als
  `widthPx`) und `start > 0`, z. B. 6000 Werte bei 100 Hz, Bereich 5–55 s, 800 px. Nenne Testname und Ergebnis.
- **V2:** Prüfe in der Compose-Quelle der verwendeten Version, ob `detectTransformGestures` einen unspezifizierten
  Centroid (NaN) übergeben kann (Auszug Abschnitt 5, `NiceTicks`). Nur berichten; Änderung nur, wenn es nachweislich
  möglich ist, und dann als Abweichung zur Freigabe.
- **V3:** Gibt es außer `Decimator` weitere Aufrufer von `Recording.value`, für die die neue Indexprüfung etwas
  ändert (z. B. CSV-Export, Statistik)? Liste sie auf.

## Umsetzung

1. Korrektur in `Decimator.points` nach den Regeln.
2. Indexprüfung in `Recording.value`.
3. Tests: der Test aus V1 (jetzt grün); zusätzlich Ausdünnung mit Bereich am rechten Rand (Ende = Messdauer) und ein
   Test, dass die Ausdünnung den größten und kleinsten Wert jeder Spalte behält, auch in der ersten Spalte.
   Bestehende Tests bleiben unverändert grün.

## Abnahmetests (am S20, durch Claude Code mit Manfred für die Gesten)

1. Hanteltraining, 100 Hz, etwa 60 s messen, Stopp: mit zwei Fingern mehrmals hinein- und herauszoomen,
   bis zur kleinsten Spanne – kein Absturz, die Kurve folgt.
2. In der gezoomten Ansicht mit einem Finger nach links und rechts bis an beide Enden wischen – kein Absturz,
   die Kurve reicht bis an beide Ränder der Zeichenfläche.
3. Dasselbe mit 200 Hz und im Profil Default.
4. Eine kurze Messung (etwa 3 s, 10 Hz) zoomen und verschieben – unverändert wie bisher.
5. logcat ohne `FATAL EXCEPTION` über alle Versuche.

## Out of Scope

- Keine Änderungen an Gesten, Zoomgrenzen, Achsen oder Darstellung.
- Kein Logging von Zoom und Pan.
- Story 62 (Messung nach Neustart erhalten) und alles andere.

## Konventionen

Nach `CLAUDE.md`. Plan in `claude/story61_3_plan.md`, Bericht in `claude/story61_4_bericht.md`.
