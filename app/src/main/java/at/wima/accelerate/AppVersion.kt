package at.wima.accelerate

/**
 * Version text for the start log (the logo tooltip shows the version since Story 58): "49 (Rel)" for release builds, "49 (Dev)" for debug builds.
 * Any other build type is shown as it is, e.g. "49 (staging)".
 */
fun versionLabel(versionName: String, buildType: String): String = when (buildType) {
    "release" -> "$versionName (Rel)"
    "debug" -> "$versionName (Dev)"
    else -> "$versionName ($buildType)"
}

/** Variant shown in the logo tooltip (Story 58): "Rel", "Dev", any other build type as it is. */
fun versionVariant(buildType: String): String = when (buildType) {
    "release" -> "Rel"
    "debug" -> "Dev"
    else -> buildType
}
