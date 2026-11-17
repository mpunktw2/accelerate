# Story 40 – [A] Sensor verbinden (BLE-Machbarkeit) – Bericht

Stand 12.11.2026, Version 0.1 (40). Umgesetzt laut `claude/story40_plan.md` mit Freigabe vom 12.11.2026.
Nicht committet.

## Was die App jetzt kann
- Sie sucht den Sensor `E3:17:5F:C3:71:CA` (10 s), verbindet sich, schaltet die Messdaten ein (CCCD `01 00`) und zeigt
  ax, ay, az und aRes live in g an.
- Statistik seit dem Verbinden:
  - Dauer, Messwerte
  - Rate der letzten Sekunde und Rate gesamt
  - Abstand zwischen Messwerten (min / Mittel / max)
  - Lücken, verworfene Blöcke
  - Verbindungsabbrüche seit App-Start
- Solange „Verbunden“ steht, zeigt sie zusätzlich „Letzter Messwert vor x,x s“ (Ergänzung zu A2).
- Mit „Trennen“, Home-Taste oder Zurück wird sauber getrennt (CCCD `00 00`, dann GATT schließen). Kein
  automatisches Wiederverbinden. An den Sensor werden keine Befehle geschrieben.
- Beim Drehen des Handys bleibt die Verbindung bestehen. Solange „Verbinde …“ oder „Verbunden“ steht, bleibt der
  Bildschirm an.
- Ins Log (`logcat`, Tag `Accelerate`) schreibt sie:
  - den Ablauf mit Zeit (`CONN n …`),
  - alle 10 s eine `STATS`-Zeile,
  - beim Ende eine `summary`-Zeile mit `max_no_sample_ms` (längste Zeit ohne Messwert),
  - die ersten 20 verworfenen Blöcke mit Hexdump (`REJECT …`).

## Geänderte und neue Dateien
| Datei | Inhalt |
|---|---|
| `app/build.gradle.kts` | Version 40 / „0.1 (40)“, `testImplementation(libs.junit)` |
| `gradle/libs.versions.toml` | `junit = "4.13.2"` |
| `app/src/main/AndroidManifest.xml` | Berechtigungen Android 11 (`maxSdkVersion=30`) und 12+ (`BLUETOOTH_SCAN` mit `neverForLocation`, `BLUETOOTH_CONNECT`) |
| `MainActivity.kt` | Berechtigungen, Bluetooth-Einschalt-Dialog, Standort-Prüfung (Android 11), Trennen im Hintergrund |
| `SensorViewModel.kt` (neu) | Status, Statistik, Log-Zeilen, Anzeige alle 100 ms, Bluetooth an/aus |
| `SensorScreen.kt` (neu) | Anzeige |
| `sensor/Wt901BleClient.kt` (neu) | Suche, Verbindung, CCCD, Priorität „hoch“, Zeitgrenzen |
| `sensor/Wt901Parser.kt` (neu) | Zerlegen in 20-Byte-Blöcke, Umrechnung in g, Verwerfen mit Grund (reines Kotlin) |
| `sensor/SampleStatistics.kt` (neu) | Zählung, Raten, Abstände, Lücken, `STATS`-Zeile (reines Kotlin) |
| `app/src/test/.../Wt901ParserTest.kt`, `SampleStatisticsTest.kt` (neu) | 21 Unit-Tests |
| `CLAUDE.md` | Unter „Files under claude/“ ergänzt: Antwort auf ein Briefing → `claude/storyNN_plan.md` |
| `claude/story40_plan.md`, `claude/story40_bericht.md` | Plan (mit Freigabe-Abschnitt) und dieser Bericht |

Es gibt keine neuen Bibliotheken außer JUnit (D2). Build und Install sind unverändert wie in `CLAUDE.md`.

## Build und Tests
- `gradlew test`: 21 Tests, 0 Fehler (12 Parser, 9 Statistik).
- `assembleDebug` und `installDebug` aufs S20: erfolgreich.
- Eine Compiler-Warnung: Die verwendete `connectGatt`-Variante ist in API 37 als veraltet markiert. Sie
  funktioniert trotzdem; für Story 40 ändere ich das nicht.

## Prüfungen am S20 ohne Sensor (V5)
Alle Prüfungen habe ich per adb ausgelöst, die Screenshots liegen nur im Scratch-Ordner.

| # | Prüfung | Ergebnis |
|---|---|---|
| 1 | Erster Start (App-Daten zurückgesetzt) | Dialog „Zulassen, dass Accelerate Geräte in der Nähe finden …“ erscheint. Zulassen → Status „Getrennt“, Log `PERMISSION … granted=true`. ✔ |
| 2 | Berechtigung abgelehnt | Status „Fehler (Berechtigung „Geräte in der Nähe“ fehlt – bei „Verbinden“ bitte zulassen)“. „Verbinden“ zeigt den Dialog erneut, nach dem Zulassen startet die Suche sofort. ✔ |
| 3 | Bluetooth aus, „Verbinden“ | Status „Fehler (Bluetooth ist aus)“, System-Dialog „Accelerate möchte Bluetooth einschalten“. „Zulassen“ → „Getrennt (Bluetooth eingeschaltet – bitte „Verbinden“ tippen)“. „Ablehnen“ → „Fehler (Bluetooth ist aus – Einschalten abgelehnt)“. Log `BT state TURNING_OFF/OFF/ON`. ✔ |
| 4 | „Verbinden“ ohne Sensor | „Verbinde … (suche Sensor)“, nach 10,0 s „Fehler (Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden)“. Im Log `other_devices_seen=9…15`, die Suche selbst funktioniert also. ✔ |
| 5 | Home-Taste während der Suche | Zurück in der App: „Getrennt (App im Hintergrund)“, Log `setup aborted (background)`, `scan stopped`. ✔ |
| 6 | Bildschirm bleibt an | Während der Suche ist das Fenster-Flag „Bildschirm an“ gesetzt, danach nicht mehr. ✔ |
| 7 | Versionszeile | „Accelerate 0.1 (40)“ unten. ✔ |

Nicht ohne Sensor prüfbar: Verbinden, Werte, Rate, Drehen bei laufender Verbindung, Abbruch, Reichweite.

Nebenbefund: Das Handy war während der Prüfung zweimal schon von Hand bedient worden (Dialog zugelassen), bevor
mein adb-Tippen ankam. Ich habe beide Fälle danach gezielt wiederholt.

## Log-Speicher (Frage 1)
- `adb logcat -G 16M` habe ich ausgeführt. Samsung lässt aber **höchstens 5 MiB** pro Log-Bereich zu
  („MAX log buffer size is 5 MiB“). Der Hauptbereich, in dem die App schreibt, hatte schon 5 MiB. Er ist also
  nicht größer geworden. Die Bereiche system/crash/kernel sind jetzt ebenfalls 5 MiB.
- Das gilt nur **bis zum nächsten Neustart des Handys**. Danach gelten wieder die Samsung-Standardwerte.
  Für den Hauptbereich ändert sich dadurch nichts.
- Die App schreibt wenig (ca. 0,4 KB alle 10 s). Andere Apps schreiben aber in denselben Bereich. Über eine
  ganze Testsitzung können deshalb ältere Zeilen verloren gehen.
- **Ausweg:** Das Handy nach Test 6, nach Test 9 und am Ende kurz anstecken und mir Bescheid geben. Ich lese das
  Log dann sofort aus und hänge die Teile zusammen.

---

## Anleitung für die Abnahmetests (Manfred, mit Sensor)

Am Bildschirm von oben nach unten:
- Status
- Knöpfe „Verbinden“ / „Trennen“
- ax, ay, az, aRes
- „Letzter Messwert vor … s“ (nur wenn verbunden)
- Statistik
- Version

**0. Vorher:** Mit der Desktop-App kurz messen, dann die Desktop-App schließen. Im Task-Manager darf kein
`Wt901BleBridge.exe` mehr laufen. Sonst ist der Sensor belegt und die App meldet „Sensor nicht gefunden“.

**1. Erster Start:** App öffnen. Es erscheint „Zulassen, dass Accelerate Geräte in der Nähe finden …“ →
**Erlauben**. Status „Getrennt“.
(Die App ist schon installiert und die Berechtigung erteilt. Für einen echten Erststart: Einstellungen → Apps →
Accelerate → Speicher → Daten löschen.)

**2. Bluetooth aus:** Bluetooth am Handy ausschalten, „Verbinden“ tippen. Erwartet: „Fehler (Bluetooth ist
aus)“ und die Abfrage „Accelerate möchte Bluetooth einschalten“. **Zulassen** → „Getrennt (Bluetooth
eingeschaltet – bitte „Verbinden“ tippen)“.

**3. Sensor aus:** Sensor ausgeschaltet, „Verbinden“. Erwartet: 10 s lang „Verbinde … (suche Sensor)“, dann
„Fehler (Sensor nicht gefunden – …)“.

**4. Verbinden:** Sensor ein, „Verbinden“. Erwartet: „Verbinde … (suche Sensor)“, kurz „Verbinde … (baue
Verbindung auf)“, nach höchstens etwa 10 s „Verbunden“. Die Zahlen laufen, „Letzter Messwert vor 0,… s“.
Erscheint stattdessen „Fehler (Verbindungsaufbau …, Status 133 …)“: einfach noch einmal „Verbinden“, und den
Text bitte notieren.

**5. Ruhetest:** Sensor flach am Tisch. Erwartet: aRes ca. 1,00 g, eine Achse ca. ±1,00 g, die anderen ca. 0,00 g.

**6. Klopftest:** Neben den Sensor klopfen bzw. ihn ruckartig bewegen. Die Werte springen sofort.
→ Danach Handy kurz anstecken und mir Bescheid geben (Log auslesen).

**7. Rate:** „Rate letzte Sekunde“ und „Rate gesamt“ notieren (erwartet laut Doku ca. 10 Hz, wenn der Sensor im
Werkszustand ist).

**8. Drehen:** Handy quer und wieder hoch. Die Verbindung bleibt, die Zahlen laufen weiter, und die Dauer läuft
weiter (sie beginnt nicht neu).

**9. Dauertest:** Neu verbinden (vorher „Trennen“), 10 Minuten verbunden lassen, Handy 1–2 m vom Sensor. Danach
notieren: Lücken, Verworfene Blöcke, Verbindungsabbrüche, Abstand max. Dann „Trennen“. Die Werte bleiben nach
dem Trennen stehen.
→ Danach Handy kurz anstecken und mir Bescheid geben.

**10. Reichweite:** Verbinden, Sensor bleibt liegen, langsam mit dem Handy weggehen (5 m, 10 m, 20 m). Auf
„Letzter Messwert vor … s“ und „Lücken“ achten und notieren, ab wann Lücken kommen bzw. wann „Verbindung verloren“
erscheint. Hinweis: Android meldet den Abriss erst nach einigen Sekunden (je nach Handy ca. 5–20 s). Bis dahin
steht noch „Verbunden“, aber „Letzter Messwert vor … s“ zählt hoch.

**11. Abbruch:** Während der Verbindung den Sensor ausschalten. Erwartet: „Letzter Messwert vor … s“ zählt
hoch, nach einigen Sekunden „Verbindung verloren (Status 8: Zeitüberschreitung der Verbindung)“ oder ähnlich, mit
Statusnummer. Die Verbindungsabbrüche zählen +1. Sensor wieder ein, „Verbinden“: es läuft wieder.

**12. Hintergrund:** Während der Verbindung die Home-Taste, dann zurück in die App. Erwartet: „Getrennt (App im
Hintergrund)“. „Verbinden“ funktioniert wieder.
→ Am Ende Handy anstecken und mir Bescheid geben. Ich werte die `STATS`-Zeilen aus und schreibe
`claude/story40_messung.md`.

## Wie ich die Messung auswerte
- Auslesen: `adb -s RF8NA2TFH2Y logcat -d -v time -s Accelerate` in den Scratch-Ordner.
- Jede „Verbinden“-Aktion bekommt eine Nummer (`CONN n`, `conn=n`). Startet die App neu, beginnt die Zählung
  wieder bei 1; das erkenne ich an der Zeile `App started`.
- Die Nummern ordne ich in deiner Reihenfolge den Tests zu.
- Je Verbindung nehme ich die `summary`-Zeile. Fehlt sie, nehme ich die letzte `periodic`-Zeile.
- Daraus kommen in `story40_messung.md` je Test: Rate, Abstände, Lücken, Notification-Längen (`notif_len`),
  verworfene Blöcke, Abbrüche, `setup_ms`, `max_no_sample_ms`.

Beispiel einer Zeile:
```
STATS kind=summary conn=3 t_s=600.2 samples=6001 rate_1s_hz=10.00 rate_avg_hz=10.00 int_min_ms=62.5 int_mean_ms=100.0 int_max_ms=187.5 gaps=0 rejected=0 rej_incomplete=0 rej_bad_header=0 rej_other_frame=0 notifs=6001 notif_len=20:6001 disconnects=0 end=user status=na max_no_sample_ms=188
```

## Offene Punkte
- Ob der Sensor mit einer „random“-Adresse sendet und wie er die Pakete auf Notifications verteilt, zeigt sich
  erst mit dem Sensor (Log `services discovered`, `notif_len`).

---

## Nachtrag (16.11.2026, Entscheidungen Design-Chat) – abgeschlossen 17.11.2026

Nicht committet. Version bleibt 0.1 (40).

### Erledigt
1. **Status 0 bei Verbindungsverlust** (`SensorViewModel.kt`): Statustext jetzt „Verbindung verloren (Sensor nicht
   mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0)“. Andere Statuscodes wie bisher mit Nummer.
   Fehler beim Verbindungsaufbau (auch mit Status 0) unverändert. Am Gerät nicht gesehen; Manfred akzeptiert am
   17.11. die Prüfung im Code, kein weiterer Gerätetest.
2. **„App started“ einmal je Prozess** (`MainActivity.kt`, Merker im Companion). Am S20 geprüft (17.11., siehe unten).
4. **`CLAUDE.md`**: neuer Abschnitt „Device“ (Testgerät, Erlaubtes, Verbotenes, fremde Geräte).
   **`.claude/settings.json`** (neu, versioniert) mit diesen Deny-Regeln:
   ```json
   "deny": [
     "Bash(*adb* pull*)",            "PowerShell(*adb* pull*)",
     "Bash(*adb* push*)",            "PowerShell(*adb* push*)",
     "Bash(*adb* shell*rm *)",       "PowerShell(*adb* shell*rm *)",
     "Bash(*adb* shell*settings put*)", "PowerShell(*adb* shell*settings put*)",
     "Bash(*adb*reboot*)",           "PowerShell(*adb*reboot*)"
   ]
   ```
   Für Bash und PowerShell, weil adb mit vollem Pfad aufgerufen wird (deshalb `*adb*` statt Präfix). Probe: ein
   harmloses `adb pull` einer nicht vorhandenen Datei wurde blockiert („Permission … has been denied“).
5. `gradlew test`: 21 Tests, 0 Fehler. `installDebug` aufs S20: erfolgreich.

### Punkt 3 „Letzter Messwert vor x,x s“ – Prüfung vom 16.11.
- **Code:** Die Zeile steht nur da, solange der Status „Verbunden“ ist. Sie wird alle 100 ms neu berechnet
  (Abstand jetzt minus letzter Messwert). Sobald Android den Verlust meldet („Verbindung verloren“), wird sie
  ausgeblendet. Einen Fehler habe ich im Code nicht gefunden.
- **Am S20 (16:40):** Mit Sensor verbunden, Screenshot zeigt „Letzter Messwert vor 0,1 s“. Die Zeile wird also
  angezeigt.
- **Nicht am Gerät gesehen:** Ob sie bei ausbleibenden Werten hochzählt (am 17.11. ohne Gerätetest akzeptiert). Eine Screenshot-Serie lief, der Sensor wurde aber nicht
  mehr abgeschirmt (keine Zeit mehr).
- **Vermutete Ursache für Test 11:** Android hat den Verlust schon nach 4,0 s gemeldet; danach ist die Zeile weg.
  Das Fenster, in dem sie hochzählt, war also nur etwa 4 s lang und leicht zu übersehen. Kein Programmfehler,
  sondern Absicht der bisherigen Anzeige („nur wenn verbunden“).

### Abschluss 17.11.2026
- **Punkt 1 (Status 0):** Kein weiterer Gerätetest. Manfred akzeptiert die Prüfung im Code.
- **Punkt 2 („App started“ einmal):** Am S20 die App geöffnet, Handy mehrmals quer und wieder hoch gedreht
  (ohne Sensorverbindung). Im System-Log 6 Neuaufbauten der Ansicht (`wm_relaunch_resume_activity`, 09:02:11 bis
  09:02:41), der Prozess blieb derselbe (PID 20288, gestartet 16.11. 16:37:45). Im App-Log steht genau ein
  „App started“ (16.11. 16:37:45), beim Drehen kam keines dazu. Erfüllt.
- **Punkt 3 („Letzter Messwert vor x,x s“):** Kein weiterer Gerätetest. Manfred akzeptiert die Prüfung im Code
  und den Screenshot vom 16.11. 16:40 („Letzter Messwert vor 0,1 s“). Dass die Zeile nach „Verbindung verloren“
  verschwindet, ist Absicht. Falls sie auch danach stehen bleiben soll, wäre das eine neue Entscheidung.

Nicht committet.
