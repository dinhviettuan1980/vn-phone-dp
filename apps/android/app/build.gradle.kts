plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "vn.tuandv.phoneintel"
    compileSdk = 34

    defaultConfig {
        applicationId = "vn.tuandv.phoneintel"
        // 29 = Android 10: first version with RoleManager.ROLE_CALL_SCREENING
        // and CallScreeningService.CallResponse.setSilenceCall.
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        // Installed by cable only (adb), never via Play -- the debug key is
        // fine as long as builds keep coming from this same Mac.
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
