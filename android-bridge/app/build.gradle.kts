plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val xmsLibs = fileTree("libs") {
    include("*.jar", "*.aar")
}
val hasXmsSdk = !xmsLibs.isEmpty

val envKeystorePath = System.getenv("SIGNING_KEYSTORE")
val hasReleaseSigning = !envKeystorePath.isNullOrBlank() && file(envKeystorePath).exists()

android {
    namespace = "id.bandnav.pro"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.bandnav.pro"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("boolean", "HAS_XMS_SDK", hasXmsSdk.toString())
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(envKeystorePath!!)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD") ?: System.getenv("SIGNING_STORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            // Pilih implementasi Xiaomi SDK asli bila file jar/aar sudah diletakkan di app/libs/.
            java.srcDir(if (hasXmsSdk) "src/xms/java" else "src/stub/java")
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

dependencies {
    if (hasXmsSdk) {
        implementation(xmsLibs)
    }
    testImplementation("junit:junit:4.13.2")
}
