package at.wima.accelerate

/**
 * Version text shown on screen and in the start log: "49 (Rel)" for release builds, "49 (Dev)" for debug builds.
 * Any other build type is shown as it is, e.g. "49 (staging)".
 */
fun versionLabel(versionName: String, buildType: String): String = when (buildType) {
    "release" -> "$versionName (Rel)"
    "debug" -> "$versionName (Dev)"
    else -> "$versionName ($buildType)"
}
