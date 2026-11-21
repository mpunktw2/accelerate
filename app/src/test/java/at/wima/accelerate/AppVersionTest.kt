package at.wima.accelerate

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVersionTest {

    @Test
    fun releaseBuildShowsRel() {
        assertEquals("49 (Rel)", versionLabel("49", "release"))
    }

    @Test
    fun debugBuildShowsDev() {
        assertEquals("49 (Dev)", versionLabel("49", "debug"))
    }

    @Test
    fun otherBuildTypeIsShownAsIs() {
        assertEquals("49 (staging)", versionLabel("49", "staging"))
    }

    @Test
    fun variantFromBuildType() {
        assertEquals("Dev", versionVariant("debug"))
        assertEquals("Rel", versionVariant("release"))
        assertEquals("staging", versionVariant("staging"))
    }
}
