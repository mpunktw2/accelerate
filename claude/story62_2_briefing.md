# Story 62 – Letzte Messung bleibt nach einem Neustart erhalten – Briefing

Stand 24.11.2026. Grundlage: `claude/story62_1_auszug.md`.

## Ziel

Die zuletzt gestoppte Messung ist nach einem Neustart der App wieder da – mit Kurve, Meldungszeile und „Teilen“ –,
egal ob die App abgestürzt ist, von Android im Hintergrund beendet, weggewischt oder (Android 11) mit Zurück
geschlossen wurde.

## Fachliche Regeln

1. **Genau eine Messung** wird abgelegt: die zuletzt gestoppte. Keine Liste, keine Namen, kein Laden älterer
   Messungen.
2. **Ablegen beim Stopp**, bei jeder Stoppursache (Taste, Trennen, Verbindung verloren, Bluetooth aus, Hintergrund),
   sobald die Messung mindestens 2 Werte hat.
3. **Löschen**, wenn die Messung in der App verschwindet: bei Start einer neuen Messung und beim Profilwechsel
   (heute `discarded_curve=yes`). Angezeigt und abgelegt ist also immer dasselbe.
4. **Laden beim Anlegen des ViewModels.** Danach ist der Zustand wie direkt nach dem Stopp: Gesamtansicht
   (`TimeViewport.full`), y-Bereich neu berechnet, Teilen aktiv. Zoom/Pan werden nicht wiederhergestellt.
5. **Meldungszeile** nach dem Laden: „Letzte Messung <TT.MM. HH:MM>: n Werte · s · Hz“ (Startzeit der Messung),
   damit erkennbar ist, dass es eine wiederhergestellte Messung ist. Beim nächsten Start gilt wieder die bisherige
   Meldung.
6. **Profil:** Gehört die abgelegte Messung zu einem anderen Profil als dem gespeicherten (sollte nach Regel 3 nicht
   vorkommen), wird sie nicht angezeigt, sondern verworfen – mit Status und Log.
7. **Vollständig und verlustfrei:** Nach dem Laden sind `Recording` (Kurvenwerte, Empfangszeiten, Rohwerte, min/max,
   size) und `ExportInfo` (alle Felder inkl. Kalibrierung und `endText`) bit-gleich mit dem Stand beim Stopp.
   Ein Teilen nach dem Neustart erzeugt dieselbe CSV wie vor dem Neustart.
8. **Keine stillen Pfade:** Ist die Datei nicht lesbar (Format geändert durch ein Update, beschädigt, falsche Version),
   wird sie gelöscht; die App zeigt das im Status („Letzte Messung nicht lesbar – verworfen“) und loggt den Grund.
   Schreib- und Lesefehler werden geloggt, Erfolg mit Größe und Dauer ebenfalls.
9. Ablage im App-Speicher (`filesDir`), **nicht** im Cache und nicht in der CSV-Teilen-Datei. Format frei wählbar
   (kein Excel-Bezug), mit Versionskennung. Die CSV bleibt unverändert.

## Verifikationen vor dem Coding (V1–V4)

- **V1 Format:** Schlage das Ablageformat vor (Aufbau, Versionskennung, Größe bei 200 Hz × 60 s im Default) und
  begründe, warum es verlustfrei ist. Kein neues Framework/keine Datenbank.
- **V2 Zeitpunkt und Thread:** Wo genau wird geschrieben (Stopp im Vordergrund und bei `onAppBackground`) und auf
  welchem Thread? Wie lange dauert das Schreiben bei 200 Hz × 60 s (abschätzen oder messen)? Was passiert, wenn
  Android den Prozess während des Schreibens beendet (halbe Datei → muss beim Laden als unlesbar erkannt werden)?
- **V3 Laden:** Wo im Ablauf (`init`, vor/nach `loadView`), auf welchem Thread, und wie lange bei derselben Größe?
  Gibt es Wechselwirkungen mit automatischem Verbinden oder der Berechtigungsabfrage?
- **V4 Auto-Backup:** `allowBackup` ist Standard (an). Soll die Datei vom Backup ausgenommen werden? Nur Empfehlung
  mit Begründung.

## Umsetzung

Nach Freigabe des Plans. Abweichungen von den Regeln vorher freigeben lassen.

## Tests

- Unit-Tests für Schreiben/Lesen als reine Kotlin-Funktion: Hin- und Rückweg bit-gleich (Default mit Kalibrierung,
  Hanteltraining), beschädigte bzw. gekürzte Datei, falsche Versionskennung, leere Datei → jeweils als unlesbar
  erkannt.
- CSV aus geladener Messung = CSV aus Original (Byte-Vergleich).
- Bestehende Tests bleiben unverändert grün.

## Abnahmetests (am S20, Claude Code mit Manfred)

1. Hanteltraining, 100 Hz, etwa 30 s messen, Stopp. App über „Zuletzt verwendet“ wegwischen, neu öffnen:
   Kurve und Meldung „Letzte Messung …“ sind da; Zoomen, Verschieben und Teilen funktionieren.
2. Wie 1, aber Default mit Kalibrierung, 200 Hz, etwa 60 s. Teilen vor und nach dem Neustart: beide CSV-Dateien
   gleich (Claude Code vergleicht Größe und Prüfsumme der Datei im App-Speicher, ohne sie auszulesen).
3. Messen, App in den Hintergrund (Home), Prozess beenden (`adb shell am kill at.wima.accelerate`), App öffnen:
   Messung ist da (Stopp mit Ursache „App im Hintergrund“).
4. Nach dem Neustart neue Messung starten: alte Kurve ist weg; nach erneutem Neustart ist die neue da.
5. Profil wechseln, Neustart: keine Kurve.
6. Abgelegte Datei absichtlich beschädigen (über `run-as` kürzen) und neu starten: Meldung „nicht lesbar –
   verworfen“, keine Kurve, kein Absturz.
7. logcat: Schreiben und Laden mit Größe und Dauer sichtbar, kein `FATAL EXCEPTION`.

## Out of Scope

- Mehrere Messungen, Namen, Liste, Laden älterer Messungen (spätere Speicherung).
- Wiederherstellen von Zoom/Pan, Verbindungszustand oder einer laufenden Messung.
- Änderungen am CSV-Export.

## Konventionen

Nach `CLAUDE.md`. Version 55. Plan in `claude/story62_3_plan.md`, Bericht in `claude/story62_4_bericht.md`.
