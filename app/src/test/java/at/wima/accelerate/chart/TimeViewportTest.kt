package at.wima.accelerate.chart

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeViewportTest {

    private val eps = 1e-9
    private val duration = 10.0

    @Test
    fun zoomAroundFocusKeepsFocusInPlace() {
        val v = TimeViewport(0.0, 10.0).zoom(2.0, 4.0, duration)
        assertEquals(5.0, v.span, eps)
        // focus 4 s was at 40 % of the view and stays there
        assertEquals(2.0, v.start, eps)
        assertEquals(7.0, v.end, eps)
    }

    @Test
    fun zoomOutLimitedToWholeMeasurement() {
        val v = TimeViewport(2.0, 4.0).zoom(0.01, 3.0, duration)
        assertEquals(0.0, v.start, eps)
        assertEquals(10.0, v.end, eps)
    }

    @Test
    fun zoomInLimitedToMinSpan() {
        val v = TimeViewport(0.0, 10.0).zoom(1000.0, 5.0, duration)
        assertEquals(TimeViewport.MIN_VIEW_SPAN_S, v.span, eps)
        assertEquals(4.9, v.start, eps)
    }

    @Test
    fun zoomNearBorderStaysInside() {
        // zoom out at the left border of the view would reach beyond 10 s and is shifted back
        val v = TimeViewport(6.0, 10.0).zoom(0.5, 6.0, duration)
        assertEquals(8.0, v.span, eps)
        assertEquals(2.0, v.start, eps)
        assertEquals(10.0, v.end, eps)
    }

    @Test
    fun panIsLimitedAtBothEnds() {
        val v = TimeViewport(2.0, 4.0)
        assertEquals(TimeViewport(8.0, 10.0), v.pan(100.0, duration))
        assertEquals(TimeViewport(0.0, 2.0), v.pan(-100.0, duration))
        val moved = v.pan(1.5, duration)
        assertEquals(3.5, moved.start, eps)
        assertEquals(5.5, moved.end, eps)
    }

    @Test
    fun fullShowsWholeMeasurement() {
        assertEquals(TimeViewport(0.0, 12.3), TimeViewport.full(12.3))
        assertEquals(TimeViewport(0.0, TimeViewport.MIN_VIEW_SPAN_S), TimeViewport.full(0.0))
    }

    @Test
    fun liveRangeStartsAtFiveAndGrowsWithLead() {
        assertEquals(TimeViewport(0.0, 5.0), TimeViewport.live(null))
        assertEquals(TimeViewport(0.0, 5.0), TimeViewport.live(3.0))
        assertEquals(TimeViewport(0.0, 7.5), TimeViewport.live(6.5))
        // never shrinks below the previous end
        assertEquals(TimeViewport(0.0, 7.5), TimeViewport.live(6.4, 7.5))
    }
}
