package at.wima.accelerate

import org.junit.Assert.assertEquals
import org.junit.Test

class UiMessageTest {

    @Test
    fun logTextHasKind() {
        assertEquals("[info] 51 Werte · 5,0 s · 9,9 Hz", UiMessage.info("51 Werte · 5,0 s · 9,9 Hz").logText)
        assertEquals(
            "[error] Mindestens eine Kurve muss sichtbar sein",
            UiMessage.error("Mindestens eine Kurve muss sichtbar sein").logText,
        )
    }
}
