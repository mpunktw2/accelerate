package at.wima.accelerate

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVersionTest {

    @Test
    fun releaseBuildShowsNumberOnly() {
        assertEquals("49", versionLabel("49", "release"))
    }

    @Test
    fun debugBuildShowsDev() {
        assertEquals("49 (Dev)", versionLabel("49", "debug"))
    }

    @Test
    fun otherBuildTypeIsShownAsIs() {
        assertEquals("49 (staging)", versionLabel("49", "staging"))
    }
}
