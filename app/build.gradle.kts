plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "at.wima.accelerate"
    compileSdk = 37

    defaultConfig {
        applicationId = "at.wima.accelerate"
        minSdk = 30
        targetSdk = 37
        // versionCode = story number (see how2deploy_android.md)
        versionCode = 48
        versionName = "0.1 (48)"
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

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.junit)
}
