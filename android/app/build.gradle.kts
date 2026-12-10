plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val vCode = (System.getenv("VERSION_CODE") ?: "1").toInt()

android {
    namespace = "dev.anneciov.lumi"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.anneciov.lumi"
        minSdk = 26
        targetSdk = 35
        versionCode = vCode
        versionName = "1.$vCode"
    }

    signingConfigs {
        create("lumi") {
            val ks = System.getenv("KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASS")
                keyAlias = "lumi"
                keyPassword = System.getenv("KEYSTORE_PASS")
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            val ks = System.getenv("KEYSTORE_FILE")
            signingConfig = if (ks != null && file(ks).exists()) signingConfigs.getByName("lumi") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.webkit:webkit:1.12.1")
}
