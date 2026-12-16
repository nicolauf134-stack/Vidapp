import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Fester Signaturschlüssel: jede neue Version lässt sich über die alte installieren (ohne Deinstallieren).
val vaKeyB64 = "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"
val vaKeystore: File = layout.buildDirectory.file("signing/vidapp.jks").get().asFile
run {
    val bytes = Base64.getDecoder().decode(vaKeyB64.filterNot { it.isWhitespace() })
    val ks = KeyStore.getInstance("JKS")
    ks.load(ByteArrayInputStream(bytes), "vidapp".toCharArray())
    requireNotNull(ks.getKey("vidapp", "vidapp".toCharArray())) { "Schluessel fehlt" }
    vaKeystore.parentFile.mkdirs()
    vaKeystore.writeBytes(bytes)
}

// Jeder Build auf GitHub bekommt automatisch eine höhere Versionsnummer.
val buildNr = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "de.nico.vidapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.nico.vidapp"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNr
        versionName = "1.0.$buildNr"
    }

    signingConfigs {
        create("fixed") {
            storeFile = vaKeystore
            storeType = "jks"
            storePassword = "vidapp"
            keyAlias = "vidapp"
            keyPassword = "vidapp"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Zugriff auf USB-Stick / Zielordner
    implementation("androidx.documentfile:documentfile:1.0.1")
    // Video-Player
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
}
