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
}
