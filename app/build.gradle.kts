import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing: read from keystore.properties in the repo root (not versioned, see keystore.properties.template)
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val signingKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val missingSigningKeys = signingKeys.filter { keystoreProps.getProperty(it).isNullOrBlank() }
val releaseSigningProblem: String? = when {
    !keystorePropsFile.exists() -> "file not found: $keystorePropsFile (copy keystore.properties.template)"
    missingSigningKeys.isNotEmpty() ->
        "missing or empty entries in keystore.properties: ${missingSigningKeys.joinToString()}"
    !file(keystoreProps.getProperty("storeFile")).exists() ->
        "keystore not found: ${keystoreProps.getProperty("storeFile")}"
    else -> null
}

android {
    namespace = "at.wima.accelerate"
    compileSdk = 37

    defaultConfig {
        applicationId = "at.wima.accelerate"
        minSdk = 30
        targetSdk = 37
        // versionCode = N, consecutive per story commit
        versionCode = 61
        versionName = "61"
    }

    signingConfigs {
        if (releaseSigningProblem == null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseSigningProblem == null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Without valid signing data the release APK must not be built (no silent unsigned APK).
// Hooked to packageRelease, not preReleaseBuild, so that `gradlew test` (testReleaseUnitTest) works without the file.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val problem = releaseSigningProblem
    doLast {
        if (problem != null) throw GradleException("Release signing not configured: $problem")
    }
}
tasks.matching { it.name == "packageRelease" }.configureEach { dependsOn(checkReleaseSigning) }

// Release APK file name: accelerate-<versionName>.apk (AGP has no public API for this, VariantOutputImpl is internal)
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            val impl = output as com.android.build.api.variant.impl.VariantOutputImpl
            impl.outputFileName.set(output.versionName.map { "accelerate-$it.apk" })
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    testImplementation(libs.junit)
}
