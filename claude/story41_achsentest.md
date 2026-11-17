# Story 41 – Kontrollierter Achsentest (Auswertung)

Stand 17.11.2026. Manfred am Tisch, Sensor flach, Ablauf a–g laut Design-Chat. Quelle: `logcat -s Accelerate`
vom S20 (vorübergehende `SAMPLE`-Zeilen, 911 Messwerte 10:59:36–11:01:07, 9,93 Hz, keine Lücken).
Zeiten unten in Sekunden ab dem Ende der Kalibrierung a (10:59:44,16).

`cal` = Werte mit der Kalibrierung aus Schritt a, so wie am Bildschirm angezeigt (ax, ay, az in g).

## a) Kalibrierung

`CALIB … result ok`:
- X' = (0,14; −0,99; 0,04), Y' = (0,99; 0,14; 0,01), Z' = (−0,01; 0,04; 1,00)
- |g| = 1,013 g, Anschieben 0,21 g im Fenster (3 Werte)

„Vorne“ ist also etwa die Sensor-−y-Richtung. Achsen senkrecht und rechtshändig (nachgerechnet).

## Zuordnung der Bewegungen

| Bewegung | Zeit | Schritt |
|---|---|---|
| Ruhe | 0,2–6,6 s | b |
| c1, c2, c3 | 6,8 / 8,0 / 9,5 s | c vorne |
| (kleines Zucken, max. 0,11 g) | 10,7–12,1 s | Übergang, nicht gewertet |
| d1, d2, d3 | 13,3 / 14,9 / 16,4 s | d links |
| e1, e2, e3 | 19,8 / 21,2 / 22,6 s | e anheben |
| weitere Bewegungen beim Absetzen | 24,6 und 27–31 s | e (Absetzen), nicht gewertet |
| Ruhe | 31,2–34,5 s | f |
| Kalibrierung g | ab 34,6 s (11:00:18,7) | g (Test 9) |

Die Pausen bei c und d waren nur etwa 1,1–1,5 s statt 3 s. Die Bewegungen ließen sich trotzdem eindeutig trennen.

## Je Bewegung

„Zuerst“ = erste Achse, die über 0,1 g geht, mit Vorzeichen. Spitzen je Achse (positiv/negativ).
Übersprechen = größter Ausschlag der anderen Achse in % des größten Ausschlags der erwarteten Achse.

| | zuerst | ax +/− | ay +/− | az +/− | Übersprechen |
|---|---|---|---|---|---|
| c1 vorne | **ax +0,29** | +0,29 / −0,28 | +0,08 / −0,03 | +0,09 / −0,04 | ay 27 %, az 30 % |
| c2 vorne | **ax +0,50** | +0,50 / −0,10 | +0,02 / −0,03 | +0,08 / −0,04 | ay 7 %, az 16 % |
| c3 vorne | **ax +0,25** | +0,25 / −0,34 | +0,08 / −0,03 | +0,17 / −0,07 | ay 24 %, az 49 % |
| d1 links | **ay −1,49** | +0,28 / −0,22 | +1,64 / −1,49 | −0,02 / −0,18 | ax 17 %, az 11 % |
| d2 links | **ay −0,88** | +0,16 / −0,14 | +0,57 / −0,88 | +0,08 / −0,22 | ax 18 %, az 25 % |
| d3 links | **ay −0,32** | +0,20 / −0,09 | +0,88 / −0,32 | +0,07 / −0,17 | ax 23 %, az 19 % |
| e1 anheben | **az +0,37** | +0,27 / −0,17 | +0,01 / −0,20 | +0,37 / −0,32 | ax 72 %, ay 53 % |
| e2 anheben | ay +0,13, dann **az +0,36** | +0,37 / −0,26 | +0,56 / −0,13 | +0,36 / −0,46 | ax 79 %, ay 121 % |
| e3 anheben | **az +0,36** | −0,06 / −0,31 | +0,20 / −0,04 | +0,36 / −0,46 | ax 67 %, ay 43 % |

Hinweise:
- **c (vorne):** Alle drei beginnen mit ax **positiv**, danach folgt das Abbremsen mit ax negativ. Übersprechen
  7–49 %. Bei 10 Hz und kurzen Stößen liegt der Spitzenwert oft zwischen zwei Messungen, die Prozente sind
  daher grob.
- **d (links):** Alle drei beginnen mit ay **negativ**, danach ay positiv. Das ist genau das Spiegelbild von c.
  Siehe Fazit.
- **e (anheben):** Der Hub beginnt mit az **positiv** (e2: im ersten Wert knapp ay +0,13, im nächsten Wert
  az +0,36).
  - Das hohe Übersprechen bei e ist zum großen Teil kein Übersprechen. Nach dem ersten Anheben lag der Sensor
    nicht mehr wie vorher: Rohwert y von 0,02 auf 0,15–0,24 g, also um etwa 7–12° anders geneigt.
  - Dadurch stehen ax und ay schon in den Pausen bei etwa −0,10…−0,19 bzw. +0,04…+0,09 (siehe f).
  - Ein Anheben mit der Hand ist außerdem nie rein senkrecht.

## Ruhephasen

| | Dauer | ax | ay | az | aRes |
|---|---|---|---|---|---|
| b | 6,3 s (64 Werte) | +0,019 ± 0,003 | +0,003 ± 0,004 | +0,001 ± 0,003 | 0,019 ± 0,004 |
| f | 3,2 s (33 Werte) | **−0,111** ± 0,001 | **+0,037** ± 0,001 | −0,007 ± 0,001 | **0,117** ± 0,001 |

(Mittel ± Standardabweichung, g)

- **b ≈ 0:** ✔. ax +0,02 ist ein kleiner Rest, weil der Sensor nach dem Kalibrier-Schub etwa 1° anders lag.
- **f nicht ≈ 0:**
  - Der Sensor lag nach dem Anheben und Absetzen etwa 7,5° anders geneigt als beim Kalibrieren: Rohwerte
    (0,007; 0,155; 1,001) statt (−0,008; 0,022; 1,014).
  - Das ergibt 0,12 g Schwerkraftanteil in ax/ay. Erwartet, weil die App die Lage nicht nachführt (Out of
    Scope). Das ist kein Rechenfehler.
  - Vermutlich lag der Sensor schief auf (Kabel, Kante, Unterlage).
  - Die Ruhe war außerdem nur 3,2 s statt 5 s.

## g) Test 9 „nur senkrecht anheben“ – **angenommen statt abgelehnt**

`CALIB still … g=(0,006; 0,152; 1,002) result=ok` (Sensor lag schon schief, siehe f),
`CALIB move onset_s=1.21 window_n=3 mean_o=(0,068; −0,176; 0,026) mean_abs=0,190 result=ok`,
`CALIB result ok … saved ok=true`.

- Rohwerte beim Anheben: (+0,29; −0,15; +1,51), (−0,05; −0,07; +1,34), (−0,02; +0,25; +0,90).
- Im Fenster:
  - waagrechter Anteil im Mittel **0,19 g**, also über der Schwelle 0,1 g
  - senkrechter Anteil im Mittel etwa **0,23 g** (nachgerechnet)
- Das Anheben mit der Hand war also fast genauso stark waagrecht wie senkrecht. Die Regel „waagrechtes Mittel
  ≥ 0,1 g“ lässt das durch. Bei der Abnahme (Läufe A/B) waren zwei solche Versuche schwächer und wurden abgelehnt.
- **Folge:** Die gespeicherte Kalibrierung ist jetzt die aus dem Anheben (X' zufällig, Z' vom schief liegenden
  Sensor). **Vor weiteren Tests neu kalibrieren** (oder löschen).

## Fazit

1. **Vorne → ax+:** ✔ 3 von 3.
2. **Oben → az+:** ✔ 3 von 3 (beim zweiten Mal zuerst knapp ay, dann deutlich az).
3. **Links → ay+:** ✘ **3 von 3 beginnen mit ay negativ.** Der Verlauf ist das genaue Spiegelbild von „vorne“
   (erst −, dann +). Zwei mögliche Erklärungen:
   - a) Die Bewegung ging tatsächlich nach rechts, oder „links“ war anders gemeint.
   - b) Die Sensorachsen x/y/z bilden physisch ein **linkshändiges** System. Dann zeigt Y' = Z' × X' nach
     **rechts**, obwohl die Rechnung stimmt. Die Rechnung in der App ist geprüft (Unit-Tests, Zahlen oben
     nachgerechnet). Ob der WT901 rechts- oder linkshändig misst, kann das Log nicht zeigen, weil es nicht weiß,
     wo „links“ ist.

   **Eindeutige Prüfung ohne Zeitproblem (statisch):**
   1. Neu kalibrieren (flach, nach vorne).
   2. Dann die **linke Kante** des Sensors etwa 1–2 cm anheben und halten. Bei Y' = links muss ay **positiv**
      werden (etwa +0,1…+0,3 g). Wird ay negativ, zeigt Y' nach rechts → Fall b.
   3. Gegenprobe: **vordere Kante** anheben → ax positiv.
4. **Ruhe:** nach dem Kalibrieren ≈ 0 ✔. Nach Lageänderung nicht mehr (erwartet).
5. **Test 9:** Ein Anheben mit der Hand kann angenommen werden, wenn es seitlich genug ist (hier 0,19 g
   waagrecht). Entscheidung für den Design-Chat, z. B. zusätzliche Regel „Ablehnung, wenn der senkrechte Anteil
   im Fenster größer ist als der waagrechte“. Hier wäre das 0,23 > 0,19 → abgelehnt. Keine Code-Änderung ohne
   Entscheidung.

## Rückmeldung Manfred (17.11.2026)

- **d:** Manfred hat **nach rechts** geschoben, nicht nach links. Rechts → ay zuerst negativ ist korrekt
  (Y' zeigt nach links). Damit gilt: **vorne → ax+, links → ay+ (Gegenrichtung rechts → ay−), oben → az+
  bestätigt.** Fall b (linkshändige Sensorachsen) entfällt, die statische Prüfung ist nicht nötig.
- **Test 9 abgeschlossen. Befund bleibt:** Senkrechtes Anheben mit der Hand wird als Kalibrierung angenommen.
  Offen für den Design-Chat (Vorschlag siehe Fazit Punkt 5).

## Stand des Codes

Die vorübergehende `SAMPLE`-Logzeile (`logSampleTemp` in `SensorViewModel.kt`) ist am 17.11. wieder entfernt
worden. Neu installiert. Nicht committet.
