# Story 47 – [A] Abtastrate einstellbar – Briefing

Stand 21.11.2026. Grundlage: `claude/story47_1_auszug.md` (Version 51, Tag `v51`). Version dieser Story: **N = 52**.
Epic „Hanteltraining“: 49 ✓ → 58 (Optik) ✓ → **47** → 50 → 51.

## Ziel

Die Abtastrate des Sensors lässt sich in der App wählen. Die App schreibt sie bei jedem Verbinden an den Sensor und
zeigt gewählte und gemessene Rate nebeneinander. Grund: Bei 10 Hz werden kurze Stöße verpasst, und für die
Geschwindigkeit (Story 51) braucht die Integration mehr Messpunkte.

## Fachliche Ausgangslage (aus dem Auszug)

- Befehl Rate: `FF AA 03 <RATE> 00` an FFE9 (Dienst FFE5). 10 Hz `06` (Werkszustand), 20 Hz `07` (nur eine Quelle),
  50 Hz `08`, 100 Hz `09`; **200 Hz `0A` oder `0B`** (Quellen widersprechen sich).
- Unlock `FF AA 69 88 B5` – laut Quellen teils nötig, teils nicht. Speichern `FF AA 00 00 00`.
- Ob die Rate **ohne Speichern** wirkt, ist nirgends belegt.
- Zurücklesen: `FF AA 27 03 00` → Antwort `55 71 03 00 <lo> <hi> …` über FFE4. Auf Schreibbefehle antwortet der Sensor nicht.
- Bandbreite Register `0x1F`, Werte je Index in den Quellen widersprüchlich.
- Die App schreibt heute nichts an den Sensor außer dem CCCD. Nichts im Code hängt fest an 10 Hz.
- Bei hohen Raten wachsen: `SampleStatistics` (speichert alle Abstände der Verbindung, durchläuft sie alle 100 ms),
  Neuzeichnen der Live-Kurve (immer die ganze Messung), Speicher. Die Lückenerkennung schlägt bei gebündelten Werten
  fälschlich an.

## Regeln (Entscheidungen Manfred, 21.11.2026)

**R1 Auswahl in „Rohwerte“.** Rechte Spalte unter „Verbinden/Trennen“: Auswahl der Rate (z. B. Dropdown im Stil der
Profil-Pill bzw. eine Reihe Umschalter – Vorschlag im Plan). Gesperrt während einer Messung (wie die Profilauswahl)
und während des Verbindungsaufbaus. Die gewählte Rate gilt für alle Profile.

**R2 Liste.** 10, 20, 50, 100, 200 Hz – aber **nur Raten, die der Versuch (V-Versuch, unten) am S20 bestätigt.**
Bestätigt = zurückgelesener Registerwert gleich dem geschriebenen **und** gemessene Rate innerhalb ±5 % der gewählten
über mindestens 20 s, ohne verlorene Pakete. Was nicht bestätigt ist, fehlt in der Liste (im Bericht begründen).
Erststart: 10 Hz.

**R3 Speichern in der App, Schreiben bei jedem Verbinden.** Die gewählte Rate liegt in der App (Store-Klasse nach dem
Muster `ViewStore`, SharedPreferences) und bleibt über App-Neustarts erhalten. Nach jedem Verbindungsaufbau
(nach dem CCCD, vor „Verbunden“) schreibt die App sie an den Sensor und liest sie zurück. Eine Änderung bei bestehender
Verbindung wird sofort geschrieben und zurückgelesen.
Im Sensor **nicht speichern** (`FF AA 00 00 00`), sofern der Versuch zeigt, dass die Rate ohne Speichern sofort wirkt.
Wirkt sie nur mit Speichern, wird gespeichert (im Plan bzw. Bericht begründen).

**R4 Bandbreite nicht verändern.** Nur nach dem Verbinden auslesen (`FF AA 27 1F 00`) und ins Log schreiben
(Logzeile mit Rohwert). Kein Schreiben der Bandbreite in dieser Story.

**R5 Fehler beim Schreiben.** Die Verbindung bleibt bestehen. Jeder Fehlschritt (FFE9 fehlt, Schreiben abgelehnt,
keine Antwort auf das Zurücklesen in einer Frist, Wert ≠ geschrieben) erscheint mit Grund im Log und als Meldung
(Art Fehler), z. B. „Rate 100 Hz nicht übernommen – Sensor liefert 10 Hz“. Gemessen wird mit der Rate, die der Sensor
tatsächlich liefert. Kein Abbruch des Verbindungsaufbaus, kein stiller Ersatz. Setup-Timeout muss den neuen Schritt
abdecken.

**R6 Anzeige.** In „Rohwerte“, Statistik: Zeile „Rate gewählt“ neben bzw. über „Rate gesamt“/„Rate letzte Sekunde“.
Ist die Rate laut Zurücklesen nicht übernommen, ist das dort erkennbar. Messmeldung unverändert.

**R7 Folgen hoher Raten beheben.**
- `SampleStatistics`: nur noch ein gleitendes Fenster (z. B. letzte 10 s) statt aller Abstände der Verbindung;
  Gesamtrate weiterhin aus Anzahl und Dauer. Anzeige und `STATS`-Zeile inhaltlich gleich.
- Lückenerkennung robust gegen gebündelt ankommende Werte (Vorschlag im Plan, z. B. Lücke = Rate letzter Sekunde
  deutlich unter der gewählten bzw. Abstand > fester Mindestwert); bei 10 Hz bleibt das Ergebnis wie heute.
- Live-Kurve: am S20 bei der höchsten bestätigten Rate und 5 min Messung prüfen, ob die Anzeige flüssig bleibt
  (Log: Zeichendauer). Nur melden, nicht vorab optimieren. Ruckelt es deutlich, Vorschlag im Bericht.

**R8 Antworten `55 71`.** Werden für das Zurücklesen ausgewertet. Im Messbetrieb bleiben sie `OTHER_FRAME` mit Grund
(wie heute), damit nichts still verschwindet.

## Verifikationen vor dem Coding (Plan-Modus, ohne Gerät)

- **V1 Ablauf im BLE-Client:** Zwischenschritt nach dem CCCD: (Unlock?) → Rate → Zurücklesen Rate → Zurücklesen
  Bandbreite → „Verbunden“. Warteschlange (eine GATT-Operation zur Zeit), Write-Typ, Fristen, Zustände, Timeout,
  Verhalten bei Verbindungsabbruch. Was mit Notifications während des Schritts passiert.
- **V2 Änderung bei bestehender Verbindung:** Ablauf, Sperren, was mit einer laufenden Anzeige/Statistik passiert.
- **V3 Bauteile:** enum Rate (key, Registerwert, Anzeige), reine Funktionen für Befehlsbytes und das Auswerten von
  `55 71` (testbar), Store, Statistik-Fenster, Lückenregel.
- **V4 Auswahl in Rohwerte:** Platz (Rohwerte hat rechts ≈ 248 dp frei), Darstellung nach Designrichtlinie
  (`claude/designrichtlinie.md` im Projekt; Kurzform: Normale Knöpfe 40 dp, Umschalter 44 dp, Anthrazit/Orange).
- **V5 Versuchsplan** (wird nach der Freigabe am Gerät ausgeführt, siehe unten): Reihenfolge, Erfolgskriterien
  nach R2, was geloggt wird.

Ergebnis in `claude/story47_3_plan.md`: Findings, Abweichungen D…, Annahmen A…, offene Fragen F…. Erst nach Freigabe
Code ändern.

## Umsetzung

1. Rate-enum, Befehls- und Antwortfunktionen, Store, Tests.
2. BLE-Client: Schreiben, Zurücklesen, Warteschlange, Fehlerwege (R5), Bandbreite auslesen (R4).
3. ViewModel/Oberfläche: Auswahl in Rohwerte (R1), Anzeige (R6), Sperren.
4. Statistik-Fenster und Lückenregel (R7).
5. **Versuch am S20 mit Sensor** (Claude Code selbst, Eingaben und logcat erlaubt; der Sensor muss eingeschaltet sein –
   falls nicht erreichbar, anhalten und melden):
   - je Rate 10, 20, 50, 100, 200 Hz: wählen, zurücklesen, 20 s messen (Rate, Lücken, verworfene Pakete);
   - 200 Hz zuerst mit `0B` (SDK), bei Misserfolg `0A`;
   - zuerst **ohne** Unlock; nur wenn das Zurücklesen nicht stimmt, mit Unlock;
   - zuerst **ohne** Speichern; wirkt die Rate nicht, mit Speichern;
   - Ergebnis als Tabelle in den Bericht; danach die Liste nach R2 festlegen.
6. Live-Kurve bei höchster Rate, 5 min (R7).
7. Version 52, `gradlew test`, Build, Installation, Selbstprüfung, Bericht `claude/story47_<n>_bericht.md`.

## Tests (Unit)

- Befehlsbytes je Rate; Auswerten von `55 71` (gültig, falsches Register, zu kurz).
- Rate-enum `fromKey` (unbekannt → null, mit Logzeile beim Laden wie bei `View`).
- Statistik-Fenster: Raten bei 10/50/200 Hz, gebündelte Ankunft ohne Fehl-Lücken, echte Lücke wird erkannt.
- Recording/Kalibrierung: bestehende Tests zusätzlich mit 50 und 200 Hz, soweit einfach.
- Alle 126 bestehenden Tests bleiben grün.

## Abnahmetests (Manfred am S20, mit Sensor)

1. **Auswahl:** In „Rohwerte“ steht rechts unter „Verbinden/Trennen“ die Auswahl der Rate. In Default und
   Hanteltraining gibt es keine.
2. **Umstellen:** Rate z. B. auf 50 Hz stellen. In der Statistik steht „Rate gewählt 50 Hz“, nach ein paar Sekunden
   zeigt „Rate letzte Sekunde“ etwa 50 Hz.
3. **Jede Rate der Liste** einmal wählen: die gemessene Rate passt jeweils.
4. **Neustart:** App schließen und neu öffnen, verbinden: die zuletzt gewählte Rate gilt wieder (gewählt und gemessen).
5. **Messung:** Bei der höchsten Rate in Hanteltraining 1–2 min messen: Kurve läuft flüssig, die Meldung nach Stopp
   zeigt etwa die gewählte Rate.
6. **Sperre:** Während einer Messung lässt sich die Rate nicht ändern.
7. **Kalibrieren** in Default bei 50 Hz: geht mindestens so gut wie bei 10 Hz (Hinweis für Story 59).

## Out of Scope

- Bandbreite/Filter setzen (nur auslesen)
- Speichern von Messungen, CSV (Story 50)
- Kalibrierung robuster (Story 59), Änderung der Kalibrier-Schwellen
- Optimierung des Zeichnens ohne Befund
- Größere MTU, mehrere Sensoren
- Tab A (nur S20)

## Konventionen

- `CLAUDE.md` gilt. Version: `versionCode` 52, `versionName` "52".
- Commit (macht Manfred): `52: Story A47 - Abtastrate einstellbar`, Tag `v52`.
- Bericht: `claude/story47_<n>_bericht.md`, Versuchsergebnisse als Abschnitt darin.
