# Story 61 – Absturz beim Zoomen (Hanteltraining) – Auszug

Stand 24.11.2026. Keine Codeänderung. Dev-Build von Version 53 (Commit `ce5211d`), Galaxy S20 FE
(`RF8NA2TFH2Y`), Sensor WT901, Querformat (Bildschirm 2400 × 1080 px, 480 dpi).

## 1. Ablauf der Versuche

logcat wurde vor Versuch 1 geleert und über alle Versuche vollständig mitgeschrieben (`adb -s RF8NA2TFH2Y logcat
-v threadtime`, Datei nur im Scratch-Ordner, nicht im Repo).

| # | Profil | Rate | Messung (laut Log `MEAS stop`) | Geste | Absturz | Zeitpunkt |
|---|--------|------|--------------------------------|-------|---------|-----------|
| 1 | Hanteltraining | 100 Hz | n=6368, 64,08 s, 99,36 Hz, Stopp 09:25:39.9 | nach Stopp zwei Finger zoomen | **ja** | 09:25:53.076 |
| 2 | Hanteltraining | 100 Hz | n=4184, 42,09 s, 99,38 Hz, Start 09:28:45.6, Stopp 09:29:27.7 | während der Messung zoomen und wischen | nein (Kurve bewegt sich nicht) | – |
| 3 | Hanteltraining | 100 Hz | dieselbe Messung wie Versuch 2 | nach Stopp zwei Finger zoomen | **ja** | 09:30:01.811 |
| 4 | Hanteltraining | 200 Hz | n=13072, 65,76 s, 198,76 Hz, Stopp 09:35:06.4 | nach Stopp zwei Finger zoomen | **ja** | 09:35:10.190 |
| 5 | Default (kalibriert) | 200 Hz | n=13152, 66,20 s, 198,67 Hz, Stopp 09:36:43.6 | nach Stopp zwei Finger zoomen | **ja** | 09:36:48.405 |

- Ergebnis: Der Absturz ist reproduzierbar, bei jeder Zoom-Geste nach dem Stopp (4 von 4), in beiden Profilen und
  bei 100 und 200 Hz. Die Geste wurde vom Besitzer am Gerät ausgeführt, ohne `adb input`.
- Versuch 2: Kein Absturz, weil Zoom und Verschieben während der Messung absichtlich abgeschaltet sind
  (`gesturesEnabled = !ui.measuring && …` in `SensorScreen.kt`, zusätzlich `stoppedDuration()` im ViewModel).
- Alle vier Abstürze haben dieselbe Exception an derselben Stelle (`Decimator.kt:62`). Die Arraylänge ist bei
  100 Hz 8192 und bei 200 Hz 16384 (Kapazität der `Recording`), der Index ist jedes Mal −1. Es gibt keinen
  `Caused by`.
- Das Log der App (Tag `Accelerate`) enthält vor dem Absturz keinen Hinweis. Zoom und Pan werden nicht geloggt.
  Der letzte App-Eintrag vor dem Absturz ist jeweils `MEAS stop` bzw. die Meldungszeile.

## 2. Stacktrace (Versuch 1, vollständig)

Der Block `E AndroidRuntime` von PID 23853, um den Präfix aus Datum, Zeit, PID und TID gekürzt. Die Versuche 3, 4
und 5 haben einen gleich langen Block (je 104 Zeilen) mit denselben App-Zeilen. Unterschiede gibt es nur bei
Zeit, PID und Arraylänge.

```
FATAL EXCEPTION: main
Process: at.wima.accelerate, PID: 23853
java.lang.ArrayIndexOutOfBoundsException: length=8192; index=-1
	at at.wima.accelerate.measurement.Recording.value(Recording.kt:84)
	at at.wima.accelerate.chart.AccelChartKt.AccelChart$lambda$3$0$0$0(AccelChart.kt:131)
	at at.wima.accelerate.chart.AccelChartKt.$r8$lambda$XiMucXzR_WP-v3sdhUCsZZ0UZYw(Unknown Source:0)
	at at.wima.accelerate.chart.AccelChartKt$$ExternalSyntheticLambda2.invoke(D8$$SyntheticClass:0)
	at at.wima.accelerate.chart.Decimator.points(Decimator.kt:62)
	at at.wima.accelerate.chart.AccelChartKt.AccelChart$lambda$3$0(AccelChart.kt:131)
	at at.wima.accelerate.chart.AccelChartKt.$r8$lambda$at2j0GEJnS8k2Cmuzzy67H7fC7g(Unknown Source:0)
	at at.wima.accelerate.chart.AccelChartKt$$ExternalSyntheticLambda0.invoke(D8$$SyntheticClass:0)
	at androidx.compose.ui.draw.DrawBackgroundModifier.draw(DrawModifier.kt:126)
	at androidx.compose.ui.node.LayoutNodeDrawScope.drawDirect-eZhPAX0$ui(LayoutNodeDrawScope.kt:132)
	at androidx.compose.ui.node.LayoutNodeDrawScope.performDraw(LayoutNodeDrawScope.kt:109)
	at androidx.compose.ui.node.LayoutNodeDrawScope.drawContent(LayoutNodeDrawScope.kt:65)
	at androidx.compose.foundation.BackgroundNode.draw(Background.kt:167)
	at androidx.compose.ui.node.LayoutNodeDrawScope.drawDirect-eZhPAX0$ui(LayoutNodeDrawScope.kt:132)
	at androidx.compose.ui.node.LayoutNodeDrawScope.draw-eZhPAX0$ui(LayoutNodeDrawScope.kt:119)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:515)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutNode.draw$ui(LayoutNode.kt:1041)
	at androidx.compose.ui.node.InnerNodeCoordinator.performDraw(InnerNodeCoordinator.kt:179)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutNode.draw$ui(LayoutNode.kt:1041)
	at androidx.compose.ui.node.InnerNodeCoordinator.performDraw(InnerNodeCoordinator.kt:179)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutNode.draw$ui(LayoutNode.kt:1041)
	at androidx.compose.ui.node.InnerNodeCoordinator.performDraw(InnerNodeCoordinator.kt:179)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutModifierNodeCoordinator.performDraw(LayoutModifierNodeCoordinator.kt:275)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator.draw(NodeCoordinator.kt:504)
	at androidx.compose.ui.node.LayoutNode.draw$ui(LayoutNode.kt:1041)
	at androidx.compose.ui.node.InnerNodeCoordinator.performDraw(InnerNodeCoordinator.kt:179)
	at androidx.compose.ui.node.NodeCoordinator.drawContainedDrawModifiers(NodeCoordinator.kt:512)
	at androidx.compose.ui.node.NodeCoordinator._get_drawBlock_$lambda$0(NodeCoordinator.kt:538)
	at androidx.compose.ui.node.NodeCoordinator$$ExternalSyntheticLambda0.invoke(D8$$SyntheticClass:0)
	at androidx.compose.runtime.snapshots.SnapshotStateObserver.observeReads(SnapshotStateObserver.kt:758)
	at androidx.compose.ui.node.NodeCoordinator._get_drawBlock_$lambda$1(NodeCoordinator.kt:2587)
	at androidx.compose.ui.node.NodeCoordinator$$ExternalSyntheticLambda1.invoke(D8$$SyntheticClass:0)
	at androidx.compose.ui.platform.GraphicsLayerOwnerLayer.recordLambda$lambda$0(GraphicsLayerOwnerLayer.android.kt:293)
	at androidx.compose.ui.platform.GraphicsLayerOwnerLayer$$ExternalSyntheticLambda0.invoke(D8$$SyntheticClass:0)
	at androidx.compose.ui.graphics.layer.GraphicsLayer.drawWithChildTracking(AndroidGraphicsLayer.android.kt:480)
	at androidx.compose.ui.graphics.layer.GraphicsLayer.access$drawWithChildTracking(AndroidGraphicsLayer.android.kt:57)
	at androidx.compose.ui.graphics.layer.GraphicsLayer$clipDrawBlock$1.invoke(AndroidGraphicsLayer.android.kt:70)
	at androidx.compose.ui.graphics.layer.GraphicsLayer$clipDrawBlock$1.invoke(AndroidGraphicsLayer.android.kt:65)
	at androidx.compose.ui.graphics.layer.GraphicsLayerV29.record(GraphicsLayerV29.android.kt:323)
	at androidx.compose.ui.graphics.layer.GraphicsLayer.recordInternal(AndroidGraphicsLayer.android.kt:473)
	at androidx.compose.ui.graphics.layer.GraphicsLayer.record-mL-hObY(AndroidGraphicsLayer.android.kt:469)
	at androidx.compose.ui.platform.GraphicsLayerOwnerLayer.updateDisplayList(GraphicsLayerOwnerLayer.android.kt:286)
	at androidx.compose.ui.platform.AndroidComposeView.dispatchDraw(AndroidComposeView.android.kt:2243)
	at android.view.View.draw(View.java:24409)
	at android.view.View.updateDisplayListIfDirty(View.java:23267)
	at android.view.ViewGroup.recreateChildDisplayList(ViewGroup.java:4732)
	at android.view.ViewGroup.dispatchGetDisplayList(ViewGroup.java:4704)
	at android.view.View.updateDisplayListIfDirty(View.java:23214)
	at android.view.ViewGroup.recreateChildDisplayList(ViewGroup.java:4732)
	at android.view.ViewGroup.dispatchGetDisplayList(ViewGroup.java:4704)
	at android.view.View.updateDisplayListIfDirty(View.java:23214)
	at android.view.ViewGroup.recreateChildDisplayList(ViewGroup.java:4732)
	at android.view.ViewGroup.dispatchGetDisplayList(ViewGroup.java:4704)
	at android.view.View.updateDisplayListIfDirty(View.java:23214)
	at android.view.ViewGroup.recreateChildDisplayList(ViewGroup.java:4732)
	at android.view.ViewGroup.dispatchGetDisplayList(ViewGroup.java:4704)
	at android.view.View.updateDisplayListIfDirty(View.java:23214)
	at android.view.ThreadedRenderer.updateViewTreeDisplayList(ThreadedRenderer.java:777)
	at android.view.ThreadedRenderer.updateRootDisplayList(ThreadedRenderer.java:783)
	at android.view.ThreadedRenderer.draw(ThreadedRenderer.java:881)
	at android.view.ViewRootImpl.draw(ViewRootImpl.java:5647)
	at android.view.ViewRootImpl.performDraw(ViewRootImpl.java:5330)
	at android.view.ViewRootImpl.performTraversals(ViewRootImpl.java:4486)
	at android.view.ViewRootImpl.doTraversal(ViewRootImpl.java:3116)
	at android.view.ViewRootImpl$TraversalRunnable.run(ViewRootImpl.java:10885)
	at android.view.Choreographer$CallbackRecord.run(Choreographer.java:1301)
	at android.view.Choreographer$CallbackRecord.run(Choreographer.java:1309)
	at android.view.Choreographer.doCallbacks(Choreographer.java:923)
	at android.view.Choreographer.doFrame(Choreographer.java:852)
	at android.view.Choreographer$FrameDisplayEventReceiver.run(Choreographer.java:1283)
	at android.os.Handler.handleCallback(Handler.java:942)
	at android.os.Handler.dispatchMessage(Handler.java:99)
	at android.os.Looper.loopOnce(Looper.java:226)
	at android.os.Looper.loop(Looper.java:313)
	at android.app.ActivityThread.main(ActivityThread.java:8762)
	at java.lang.reflect.Method.invoke(Native Method)
	at com.android.internal.os.RuntimeInit$MethodAndArgsCaller.run(RuntimeInit.java:604)
	at com.android.internal.os.ZygoteInit.main(ZygoteInit.java:1067)
```

## 3. Betroffene Methoden

### Aufrufkette

```
Choreographer.doFrame → … → AndroidComposeView.dispatchDraw            (Android/Compose, Zeichnen eines Frames)
  → AccelChart(...) Canvas-Lambda                       AccelChart.kt:131 (chart/AccelChart.kt)
    → Decimator.points(rec.size, rate, { rec.value(curve, it) }, vp.start, vp.end, plotW.toInt())
                                                        Decimator.kt:62  (chart/Decimator.kt)
      → value(minI) mit minI = -1  →  Lambda { rec.value(curve, it) }  AccelChart.kt:131
        → Recording.value(curve, i) = data[index(curve)][i]            Recording.kt:84
          → ArrayIndexOutOfBoundsException: index=-1
```

Auslöser des neuen Frames ist die Zoom-Geste:
`AccelChart.detectTransformGestures` → `onZoom(factor, focus)` → `SensorViewModel.zoom` →
`TimeViewport.zoom` → neuer `ui.viewport` + `chartVersion + 1` → Neuzeichnen.

### `Decimator.points` (chart/Decimator.kt, Zeilen 19–68)

```kotlin
fun points(n: Int, rateHz: Double, value: (Int) -> Double, start: Double, end: Double, widthPx: Int): PlotPoints {
    if (n < 2 || rateHz <= 0.0 || end <= start || widthPx <= 0) return PlotPoints(DoubleArray(0), DoubleArray(0))
    // t_i = i / rate, so the index range follows directly from the time range
    val first = (floor(start * rateHz).toInt() - 1).coerceIn(0, n - 1)      // one neighbour left of the view
    val last = (ceil(end * rateHz).toInt() + 1).coerceIn(0, n - 1)
    val count = last - first + 1
    if (count <= widthPx) { /* all samples, no decimation */ ... return PlotPoints(t, v) }
    ...
    var column = -1
    var minI = -1
    var maxI = -1
    fun flush() { if (minI < 0) return; ... }
    for (i in first..last) {
        val t = i / rateHz
        val c = floor((t - start) / span * widthPx).toInt().coerceIn(-1, widthPx)
        if (c != column) {
            flush(); column = c; minI = i; maxI = i
        } else {
            if (value(i) < value(minI)) minI = i      // line 62: value(-1) → crash
            if (value(i) > value(maxI)) maxI = i
        }
    }
    flush()
    return PlotPoints(times.toDoubleArray(), values.toDoubleArray())
}
```

### `AccelChart` Zeichnen der Kurven (chart/AccelChart.kt, Zeilen 123–138)

```kotlin
val rec = recording ?: return@Canvas
val rate = rec.rateHz() ?: return@Canvas
...
for (curve in rec.curves) {
    if (curve !in visible) continue
    val pts = Decimator.points(rec.size, rate, { rec.value(curve, it) }, vp.start, vp.end, plotW.toInt())  // 131
    if (pts.size < 2) continue
    ...
}
```

### `Recording.value` (measurement/Recording.kt, Zeile 84)

```kotlin
fun value(curve: Curve, i: Int): Double = data[index(curve)][i]   // no range check, array has capacity > size
```

### Zoom (chart/TimeViewport.kt, SensorViewModel.kt, AccelChart.kt)

```kotlin
// AccelChart: gesture → focus time
detectTransformGestures { centroid, pan, zoom, _ ->
    ...
    if (zoom != 1f) {
        val focus = vp.start + ((centroid.x - left) / plotW).coerceIn(0f, 1f) * vp.span
        onZoom(zoom.toDouble(), focus)
    }
    if (pan.x != 0f) onPan(-pan.x / plotW * vp.span)
}

// SensorViewModel
fun zoom(factor: Double, focusS: Double) {
    val duration = stoppedDuration() ?: return
    ui = ui.copy(viewport = ui.viewport.zoom(factor, focusS, duration), chartVersion = ui.chartVersion + 1)
}

// TimeViewport
fun zoom(factor: Double, focusS: Double, durationS: Double): TimeViewport {
    if (factor <= 0.0) return this
    val maxSpan = maxOf(durationS, MIN_VIEW_SPAN_S)
    val newSpan = (span / factor).coerceIn(MIN_VIEW_SPAN_S, maxSpan)
    val ratio = if (span > 0) ((focusS - start) / span).coerceIn(0.0, 1.0) else 0.5
    val newStart = focusS - ratio * newSpan
    return clamp(newStart, newSpan, durationS)
}
```

## 4. Ursachenvermutung (Vermutung, nicht durch Codeänderung bestätigt)

**Vermutung:** Der Fehler liegt in `Decimator.points`, im Zweig mit Ausdünnung (`count > widthPx`, also mehr
sichtbare Werte als Pixelspalten), sobald der sichtbare Bereich **nicht bei 0 s beginnt**.

1. `first` ist absichtlich ein Wert links vom sichtbaren Bereich (`floor(start·rate) − 1`), damit die Linie bis
   zum Rand reicht. Seine Zeit liegt vor `start`, daher ergibt die Spaltenberechnung `c = floor(negativ) = −1`
   (`coerceIn(-1, widthPx)` lässt −1 ausdrücklich zu).
2. `column` ist mit −1 vorbelegt, ebenso `minI` und `maxI`. Für den ersten Wert gilt also `c == column` (beide
   −1). Statt des `if`-Zweigs (flush, minI = i) läuft der `else`-Zweig, und `value(minI)` wird mit `minI = −1`
   aufgerufen.
3. `Recording.value` greift ungeprüft auf das Array zu → `ArrayIndexOutOfBoundsException: index=-1`. Der Fehler
   tritt im Zeichnen auf dem Main-Thread auf und wird nicht abgefangen, daher beendet sich die App.

Warum gerade beim Zoomen: Die Gesamtansicht nach dem Stopp beginnt bei `start = 0`. Dann ist `first = 0` und der
erste Wert liegt in Spalte 0, der Fehler tritt nicht auf. Der erste Zoomschritt schiebt `start` über 0. Weil die
Spanne nach einem kleinen Zoomschritt noch fast die ganze Messung umfasst, sind weiterhin mehr Werte sichtbar als
Pixelspalten. Das passt dazu, dass die App gleich bei der ersten Zoom-Geste abstürzt, wenige Sekunden nach dem
Stopp.

Bedingungen laut Vermutung: Messung gestoppt, Ansicht beginnt nach dem ersten Wert (`start·rate ≥ 1`) **und**
sichtbare Werte > Breite der Zeichenfläche in Pixeln. Das hängt nicht vom Profil ab (Versuch 5: Default stürzt
gleich ab), sondern nur von Rate × sichtbarer Dauer. Bei 100 oder 200 Hz und 40–60 s ist die Bedingung sicher
erfüllt. Bei kurzen Messungen oder niedriger Rate (weniger Werte als Pixel) läuft der Zweig ohne Ausdünnung, und
es gibt keinen Absturz. Gilt die Vermutung, müsste auch ein Wischen mit einem Finger in einer schon gezoomten
Ansicht abstürzen. Das ist nicht eigens getestet, weil schon der erste Zoom abstürzt.

Warum die Unit-Tests es nicht finden: `DecimatorTest` prüft die Ausdünnung nur mit `start = 0.0`
(`manySamplesGiveAtMostTwoPerColumnAndKeepPeak`) und einen Bereich mit `start > 0` nur ohne Ausdünnung
(`onlySamplesInsideViewPlusOneNeighbour`, 11 Werte bei 800 px). Die Kombination aus beidem fehlt.

## 5. Weitere Stellen aus der Code-Durchsicht (bei großen Datenmengen / extremem Zoom)

Geprüft, ohne Absturz in den Versuchen. Hier nur notiert, nicht bewertet:

- **`NiceTicks.ticks`** (`while (true)`, Abbruch nur über `v > max + …`): Wären `min`/`max` `NaN` (z. B.
  Viewport `NaN`), endet die Schleife nie, die Liste wächst bis zu einem `OutOfMemoryError`. Ein möglicher Weg
  dorthin: `centroid` der Geste wäre `Offset.Unspecified` (NaN) → `focus` NaN (`coerceIn` lässt NaN durch) →
  `TimeViewport.zoom` gibt NaN-Start/Ende zurück. Ob Compose in `detectTransformGestures` je einen unspezifizierten
  Centroid übergibt, habe ich nicht in der Compose-Quelle nachgesehen. In den Versuchen ist es nicht aufgetreten.
- **`Recording.value(i)`** prüft den Index nicht gegen `size`. Die Arrays haben Kapazität > `size`, ein Index
  zwischen `size` und Kapazität würde also stillschweigend 0,0 liefern statt zu scheitern. `Decimator` begrenzt
  `last` auf `n − 1`, daher kommt das derzeit nicht vor.
- **Division:** `xOf`/`yOf` teilen durch `vp.span` bzw. `yRange.max − yRange.min`. Beide sind nach unten begrenzt
  (`MIN_VIEW_SPAN_S = 0,2 s`, `MIN_RANGE_G = 2 g`), keine Division durch 0. `Decimator` fängt
  `end <= start`/`widthPx <= 0` ab.
- **Speicher:** `Decimator` erzeugt höchstens etwa 2 Punkte pro Pixelspalte. Eine Messung mit 200 Hz × 66 s
  (13152 Werte) ist unkritisch. `Recording.grow` verdoppelt die Arrays (Kapazität 16384 bei 13152 Werten).
- **Leerer Bereich:** `pts.size < 2` → Kurve wird übersprungen. `rateHz()` null → Zeichnen endet vor den Kurven.
  Beides wird beim Zeichnen nicht geloggt (bei jedem Frame wäre es auch zu viel), ist aber kein Absturzweg.
- **Extremer Zoom:** `TimeViewport.zoom` begrenzt die Spanne auf 0,2 s bis zur Messdauer, `clamp` hält den Bereich
  in [0, Dauer]. Bei 0,2 s und 100 Hz sind etwa 20 Werte sichtbar, das läuft durch den Zweig ohne Ausdünnung.

## 6. Angesehen / bewusst weggelassen

Angesehen:
- `chart/AccelChart.kt` (Gesten, Zeichnen), `chart/Decimator.kt`, `chart/TimeViewport.kt`, `chart/YAxis.kt`,
  `chart/NiceTicks.kt`, `chart/DrawTiming.kt`
- `measurement/Recording.kt` (Datenstruktur, `value`, `rateHz`, `durationS`, `grow`)
- `sensor/Attitude.kt` (Werte des Profils Hanteltraining: endlich, keine NaN-Quelle erkennbar)
- `SensorViewModel.kt`: `startMeasurement`, `stopMeasurement`, `recordSample`, `updateLiveChart`, `zoom`, `pan`,
  `resetView`, `stoppedDuration`, `toggleCurve`, `selectView`
- `SensorScreen.kt` (Einbindung des Charts, `gesturesEnabled`), `MainActivity.kt` (Verdrahtung `onZoom`/`onPan`)
- `app/src/test/.../chart/DecimatorTest.kt` (Testabdeckung)
- logcat aller fünf Versuche (gesamtes Log, nicht nur Tag `Accelerate`)

Bewusst weggelassen:
- Keine Codeänderung, kein Testlauf mit zusätzlichem Unit-Test (laut Auftrag nur Auszug).
- Kein Versuch auf dem S24 (nicht angeschlossen) und kein Release-Build. Beide Builds verwenden denselben Code, der
  Stacktrace ist eindeutig.
- Rohwerte-Profil: Es hat keine Kurve und keine Gesten.
- Nicht eigens getestet: Wischen in gezoomter Ansicht, Doppeltipp, Kurven ein-/ausblenden nach dem Zoom (der erste
  Zoom stürzt schon ab).
- BLE-Teil (`Wt901BleClient`, `RateSetup`, Parser) und CSV-Export: nicht beteiligt laut Stacktrace.
- Compose-Quellcode von `detectTransformGestures` (Frage zum NaN-Centroid in Abschnitt 5) nicht nachgesehen.
