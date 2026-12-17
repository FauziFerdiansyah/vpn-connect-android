import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.reader().use { load(it) }
}

android {
    namespace = "id.fauzi.vpnconnect"
    compileSdk = 37

    signingConfigs {
        create("dist") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile", "keystore/release.keystore"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    defaultConfig {
        applicationId = "id.fauzi.vpnconnect"
        minSdk = 31
        targetSdk = 36
        versionCode = 22
        versionName = "1.21"
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Same key as the debug build so the release installs over it and keeps the saved profile.
            signingConfig = signingConfigs.getByName("debug")
        }
        // Distribution build for sharing: dedicated release key, fresh install.
        create("dist") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("dist")
        }
        // Debuggable build signed with the release key: lets run-as refill the profile
        // right after a signature-change reinstall, before dist goes on top.
        create("distDebug") {
            initWith(getByName("debug"))
            signingConfig = signingConfigs.getByName("dist")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // libovpnexec.so is an executable; it must be extracted to nativeLibraryDir to be exec'd.
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment:1.8.5")
    testImplementation("junit:junit:4.13.2")
    // Android ships org.json in the OS; plain JVM unit tests need the real library.
    testImplementation("org.json:json:20240303")
}
