plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.ptkdrake.valime.benchmark"
    // 37 because OkHttp 5.5 is built against it; targetSdk stays 36, so runtime behaviour is unchanged.
    compileSdk = 37

    defaultConfig {
        // Macrobenchmark 1.5 requires API 24, but this test-only module does not change the app's
        // API-22 minimum for first/second-generation Fire TV Sticks.
        minSdk = 24
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    // The app's flavors, mirrored. Without them Gradle cannot pick which of the app's variants a
    // profile is for, and generation has failed with a variant-ambiguity error since the tv/mobile
    // split — which is how the shipped profile came to predate the `com.ptkdrake.valime` package entirely.
    flavorDimensions += "form"
    productFlavors {
        create("tv") { dimension = "form" }
        create("mobile") { dimension = "form" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

baselineProfile {
    // API 33+ connected emulators can generate profiles without root. Keeping the device external
    // lets this same module run against the TV emulator, a Firestick, or another Android TV box.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation("androidx.test.ext:junit:1.3.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
