package at.wima.accelerate.measurement

import org.junit.Assert.assertEquals
import org.junit.Test

class JumpTableTest {

    private fun jump(n: Int) = JumpDetector.Jump(n, landing1S = n * 30.0, takeoffS = n * 30.0 + 0.320, landing2S = n * 30.0 + 0.640)

    @Test
    fun twelveJumpsAllKeptNewestFirst() {
        val rows = JumpTable.rows((1..12).map { jump(it) })
        assertEquals(12, rows.size)
        assertEquals((12 downTo 1).map { it.toString() }, rows.map { it.nr })
    }

    @Test
    fun valuesWithoutUnitsInMsAndCm() {
        // Abnahme 5, jump 3: contact 0.320 s, flight 0.320 s, 12.6 cm
        val row = JumpTable.rows(listOf(JumpDetector.Jump(3, 56.253, 56.573, 56.893))).single()
        assertEquals(JumpTable.Row("3", "320", "320", "12,6"), row)
    }

    @Test
    fun noJumpsNoRows() {
        assertEquals(emptyList<JumpTable.Row>(), JumpTable.rows(emptyList()))
    }
}
