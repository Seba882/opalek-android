plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val signingFile = providers.environmentVariable("OPALEK_KEYSTORE")
val signingPassword = providers.environmentVariable("OPALEK_STORE_PASSWORD")
val signingAlias = providers.environmentVariable("OPALEK_KEY_ALIAS")
val signingKeyPassword = providers.environmentVariable("OPALEK_KEY_PASSWORD")

android {
    namespace = "pl.opalek.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "pl.opalek.android"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.environmentVariable("OPALEK_VERSION_CODE").orNull?.toInt() ?: 1
        versionName = providers.environmentVariable("OPALEK_VERSION_NAME").orNull ?: "1.0.0"
    }

    signingConfigs {
        if (signingFile.isPresent) {
            create("distribution") {
                storeFile = file(signingFile.get())
                storePassword = signingPassword.get()
                keyAlias = signingAlias.get()
                keyPassword = signingKeyPassword.get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            if (signingFile.isPresent) signingConfig = signingConfigs.getByName("distribution")
        }
        release {
            if (signingFile.isPresent) signingConfig = signingConfigs.getByName("distribution")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

ksp { arg("room.schemaLocation", file("schemas").path) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-android-compiler:2.60.1")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("com.patrykandpatrick.vico:compose:3.3.0")
    implementation("org.apache.commons:commons-csv:1.14.1")
    testImplementation("junit:junit:4.13.2")
}
