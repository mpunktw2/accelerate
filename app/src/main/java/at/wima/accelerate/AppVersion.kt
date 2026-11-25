package at.wima.accelerate

/**
 * Version text for the logo tooltip, the start log and the CSV head (Story 51, addendum 2): "56" for release builds,
 * "56 (Dev)" for debug builds. Any other build type is shown in brackets, e.g. "56 (staging)".
 */
fun versionLabel(versionName: String, buildType: String): String = when (buildType) {
    "release" -> versionName
    "debug" -> "$versionName (Dev)"
    else -> "$versionName ($buildType)"
}
