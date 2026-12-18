package at.wima.accelerate

import at.wima.accelerate.measurement.Curve
import at.wima.accelerate.measurement.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Loading of the stored curve visibility ([DisplayStore.resolve], Story 58 addendum 2). */
class DisplayStoreTest {

    @Test
    fun firstStartUsesFirstStartValues() {
        val loaded = DisplayStore.resolve { null }
        assertEquals(DisplayStore.FIRST_START, loaded.visible)
        assertEquals(Curve.entries.toList(), loaded.notStored)
        assertTrue(loaded.repairedViews.isEmpty())
    }

    @Test
    fun storedValuesAreKept() {
        val stored = mapOf(
            Curve.AX to true, Curve.AY to false, Curve.AZ to false, Curve.ARES to false, Curve.V to true,
            Curve.F to false, Curve.P to false, Curve.AABS to false, Curve.S to true,
        )
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.AX, Curve.V, Curve.S), loaded.visible)
        assertTrue(loaded.notStored.isEmpty())
        assertTrue(loaded.repairedViews.isEmpty())
    }

    @Test
    fun viewWithoutVisibleCurveGetsFirstStartCurves() {
        // Hanteltraining has its only curve switched off (not possible in the app, but stored values are not trusted)
        val stored = mapOf(
            Curve.AX to true, Curve.AY to false, Curve.AZ to false, Curve.ARES to false, Curve.V to false,
            Curve.AABS to false, Curve.S to true,
        )
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.AX, Curve.V, Curve.S), loaded.visible)
        assertEquals(listOf(View.BARBELL), loaded.repairedViews)
    }

    @Test
    fun allStoredOffGivesFirstStartForAllViewsWithCurves() {
        val loaded = DisplayStore.resolve { false }
        assertEquals(DisplayStore.FIRST_START, loaded.visible)
        assertEquals(listOf(View.DEFAULT, View.BARBELL, View.JUMP), loaded.repairedViews)
    }

    @Test
    fun installationBeforeStory53GetsReaktivsprungCurve() {
        // Version 57 stored all curves but AABS and S
        val stored = mapOf(Curve.AX to false, Curve.AY to false, Curve.AZ to false, Curve.ARES to true, Curve.V to true)
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.ARES, Curve.V, Curve.S), loaded.visible)
        // Story 72: F and P are not stored either
        assertEquals(listOf(Curve.F, Curve.P, Curve.AABS, Curve.S), loaded.notStored)
        assertTrue(loaded.repairedViews.isEmpty())
    }

    @Test
    fun curveOutsideTheChartIsNeverVisible() {
        // A dev build of version 58 may have stored |a| as visible
        val loaded = DisplayStore.resolve { if (it == Curve.AABS) true else null }
        assertTrue(Curve.AABS !in loaded.visible)
        assertTrue(Curve.S in loaded.visible)
    }

    @Test
    fun hanteltrainingWithBothCurvesStoredKeepsV() {
        // Story 72: exclusive view; stored values are not trusted
        val stored = mapOf(Curve.ARES to true, Curve.V to true, Curve.P to true, Curve.S to true)
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.ARES, Curve.V, Curve.S), loaded.visible)
        assertEquals(listOf(View.BARBELL), loaded.narrowedViews)
        assertTrue(loaded.repairedViews.isEmpty())
    }

    @Test
    fun hanteltrainingWithPStoredKeepsP() {
        val stored = mapOf(Curve.ARES to true, Curve.V to false, Curve.P to true, Curve.S to true)
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.ARES, Curve.P, Curve.S), loaded.visible)
        assertTrue(loaded.narrowedViews.isEmpty())
    }
}
