# Story 62 – Letzte Messung bleibt nach einem Neustart erhalten – Bericht

Stand 25.11.2026. Version 55. Grundlage: `story62_2_briefing.md`, Plan `story62_3_plan.md`, freigegeben
24.11.2026 (V1–V4, Umsetzung 1–6, Abweichungen 1–5).

## Umgesetzt

- `measurement/MeasurementFile.kt`: Binärformat nach Plan V1 („ACLM“, Version 1, ExportInfo, Recording als
  Rohbits, CRC32). Abweichung im Detail: `read` nimmt die ganzen Bytes (`ByteArray`) statt eines `InputStream`.
  So werden Länge und CRC vor dem Aufbau geprüft.
- `measurement/LastMeasurementStore.kt`: `files/last_measurement.bin`, Schreiben über `.tmp` → `sync` → `rename`,
  Laden mit Behandlung einer übrig gebliebenen `.tmp`, Löschen.
- `SensorViewModel.kt`: Laden am Ende von `init` (synchron), Speichern nach jedem Stopp mit Rate (eigener
  Hintergrund-Thread), Löschen bei Start und Profilwechsel mit verworfener Kurve, Meldungen nach Plan.
- `app/build.gradle.kts`: Version 55.
- Nicht im Plan: `.gitignore` ignoriert `/claude/daten/` (CSV-Dateien vom Testgerät). Entscheidung beim Commit.
- Während der Abnahme korrigiert: `bytes=` stand bei `crc_mismatch` doppelt in der Logzeile.

## Unit-Tests

`gradlew test`: alle grün. Neu: `MeasurementFileTest` (12), `LastMeasurementStoreTest` (7). Bestehende Tests
unverändert.

## Gemessene Zeiten (S20)

| Messung | Werte | Datei | Speichern | Laden |
|---|---|---|---|---|
| Hanteltraining 100 Hz, 25,1 s | 2496 | 149 920 B | 41 ms | 13 ms |
| Default kalibriert 200 Hz, 49,7 s | 9872 | 750 530 B | 74 ms | 32 ms |
| Default 200 Hz, 2,7 s (Hintergrund) | 552 | 42 223 B | 45 ms | 6 ms |
| Default 200 Hz, 5,5 s | 1096 | 83 554 B | 32 ms | 8 ms |

Hochgerechnet auf 200 Hz × 60 s (≈ 0,91 MB): Laden etwa 40 ms, weit unter der Grenze von 200 ms aus Plan V3.

## Abnahme (S20, 25.11.2026, mit Manfred)

1. **Hanteltraining 100 Hz, Wegwischen:** bestanden. Kurve und „Letzte Messung 25.11. 09:04: 2496 Werte ·
   25,1 s · 99,5 Hz“ sind da. Zoomen, Verschieben und Teilen funktionieren (CSV 266 451 B, 2510 Zeilen).
2. **Default kalibriert 200 Hz, CSV-Vergleich:** bestanden. Etwa 50 s statt 60 s gemessen. CSV vor und nach dem
   Neustart: je 1 217 963 B, MD5 `53c323e9b3725ae06e6f77718938a18e` (über `run-as … md5sum`, ohne Auslesen des
   Inhalts).
3. **Hintergrund + `am kill`:** bestanden. `MEAS stop reason=background`, gespeichert. Nach dem Öffnen kommt
   „… 202,0 Hz (App im Hintergrund)“.
4. **Neue Messung:** bestanden. `LAST delete reason=start deleted=true`, nach dem Neustart wird die neue Messung
   (1096 Werte) geladen.
5. **Profilwechsel:** bestanden. `LAST delete reason=view_change deleted=true`, nach dem Neustart `LAST load none`.
6. **Gekürzte Datei** (`run-as … truncate -s 1000`): bestanden. `LAST load unreadable reason=crc_mismatch …
   deleted=true`, Meldung „Letzte Messung nicht lesbar – verworfen“, keine Kurve.
7. **logcat:** Schreiben und Laden jeweils mit Bytes und ms geloggt. Kein `FATAL EXCEPTION` (ganzes logcat
   durchsucht).

Nicht am Gerät geprüft (nur per Unit-Test): übrig gebliebene `.tmp`, Schreibfehler, falsches Profil in der Datei
(Regel 6). Diese Fälle lassen sich ohne Eingriffe in den Code nicht gezielt herbeiführen.
