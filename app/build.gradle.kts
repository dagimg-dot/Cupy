plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

kotlin.jvmToolchain(17)

android {
    namespace = "dev.cupy.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.cupy.app"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    // An app only updates one signed with the same key, so there is one, kept out of git. The file is the secret.
    val key = signingConfigs.create("cupy") {
        storeFile = rootProject.file("cupy.keystore")
        storePassword = "android"
        keyAlias = "cupy"
        keyPassword = "android"
    }

    buildTypes {
        debug { signingConfig = key }
        release {
            signingConfig = key
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures.compose = true
    dependenciesInfo.includeInApk = false

    // Cupy speaks English; the libraries bring eighty languages.
    androidResources.localeFilters += "en"

    // Read by nothing in the app.
    packaging.resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/kotlin/**", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
}
