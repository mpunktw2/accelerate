package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CurveVisibilityTest {

    private fun changed(t: CurveVisibility.Toggle): Set<Curve> = (t as CurveVisibility.Toggle.Changed).visible

    @Test
    fun switchOnAlwaysWorks() {
        assertEquals(setOf(Curve.AX, Curve.AY), changed(CurveVisibility.toggle(setOf(Curve.AX), Curve.AY)))
    }

    @Test
    fun switchOffWhenAnotherCurveOfTheViewStays() {
        assertEquals(setOf(Curve.AY), changed(CurveVisibility.toggle(setOf(Curve.AX, Curve.AY), Curve.AX)))
    }

    @Test
    fun lastVisibleCurveOfTheViewCannotBeSwitchedOff() {
        assertSame(CurveVisibility.Toggle.LastVisible, CurveVisibility.toggle(setOf(Curve.AX), Curve.AX))
        // Curves of the other view do not count
        assertSame(
            CurveVisibility.Toggle.LastVisible,
            CurveVisibility.toggle(setOf(Curve.V, Curve.AX, Curve.AY), Curve.V),
        )
    }

    @Test
    fun repairGivesFirstStartCurvesOnlyToViewsWithoutVisibleCurve() {
        val firstStart = setOf(Curve.ARES, Curve.V, Curve.S)
        val r = CurveVisibility.repair(setOf(Curve.AX), firstStart)
        assertEquals(setOf(Curve.AX, Curve.V, Curve.S), r.visible)
        assertEquals(listOf(View.BARBELL, View.JUMP), r.repairedViews)

        val none = CurveVisibility.repair(emptySet(), firstStart)
        assertEquals(firstStart, none.visible)
        assertEquals(listOf(View.DEFAULT, View.BARBELL, View.JUMP), none.repairedViews)

        val ok = CurveVisibility.repair(setOf(Curve.AY, Curve.V, Curve.S), firstStart)
        assertEquals(setOf(Curve.AY, Curve.V, Curve.S), ok.visible)
        assertTrue(ok.repairedViews.isEmpty())
    }

    // ------------------------------------------------------------------ Story 72: v or P in Hanteltraining

    private fun selected(s: CurveVisibility.Select): Set<Curve> = (s as CurveVisibility.Select.Changed).visible

    @Test
    fun selectSwitchesBetweenVAndP() {
        val others = setOf(Curve.AX, Curve.S)
        assertEquals(others + Curve.P, selected(CurveVisibility.select(others + Curve.V, Curve.P)))
        assertEquals(others + Curve.V, selected(CurveVisibility.select(others + Curve.P, Curve.V)))
    }

    @Test
    fun selectingTheSelectedChangesNothing() {
        assertSame(CurveVisibility.Select.AlreadySelected, CurveVisibility.select(setOf(Curve.ARES, Curve.P), Curve.P))
    }

    @Test
    fun repairKeepsOneCurveInAnExclusiveViewOnly() {
        val r = CurveVisibility.repair(setOf(Curve.AX, Curve.AY, Curve.V, Curve.P, Curve.S), DisplayStoreFirstStart)
        assertEquals(setOf(Curve.AX, Curve.AY, Curve.V, Curve.S), r.visible)
        assertEquals(listOf(View.BARBELL), r.narrowedViews)
        assertTrue(r.repairedViews.isEmpty())
        // Default with several visible curves stays as it is
        val d = CurveVisibility.repair(setOf(Curve.AX, Curve.AY, Curve.AZ, Curve.V, Curve.S), DisplayStoreFirstStart)
        assertEquals(setOf(Curve.AX, Curve.AY, Curve.AZ, Curve.V, Curve.S), d.visible)
        assertTrue(d.narrowedViews.isEmpty())
    }

    @Test
    fun onlyHanteltrainingIsExclusive() {
        assertEquals(listOf(View.BARBELL), View.entries.filter { it.exclusiveCurves })
        assertEquals(listOf(Curve.V, Curve.P), View.BARBELL.chartCurves)
    }

    private companion object {
        val DisplayStoreFirstStart = setOf(Curve.ARES, Curve.V, Curve.S)
    }
}
