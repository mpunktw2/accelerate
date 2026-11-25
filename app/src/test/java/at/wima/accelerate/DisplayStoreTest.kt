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
        val stored = mapOf(Curve.AX to true, Curve.AY to false, Curve.AZ to false, Curve.ARES to false, Curve.V to true)
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.AX, Curve.V), loaded.visible)
        assertTrue(loaded.notStored.isEmpty())
        assertTrue(loaded.repairedViews.isEmpty())
    }

    @Test
    fun viewWithoutVisibleCurveGetsFirstStartCurves() {
        // Hanteltraining has its only curve switched off (not possible in the app, but stored values are not trusted)
        val stored = mapOf(Curve.AX to true, Curve.AY to false, Curve.AZ to false, Curve.ARES to false, Curve.V to false)
        val loaded = DisplayStore.resolve { stored[it] }
        assertEquals(setOf(Curve.AX, Curve.V), loaded.visible)
        assertEquals(listOf(View.BARBELL), loaded.repairedViews)
    }

    @Test
    fun allStoredOffGivesFirstStartForBothViews() {
        val loaded = DisplayStore.resolve { false }
        assertEquals(DisplayStore.FIRST_START, loaded.visible)
        assertEquals(listOf(View.DEFAULT, View.BARBELL), loaded.repairedViews)
    }
}
