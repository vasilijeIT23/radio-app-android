plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.app.radioapp"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.app.radioapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // The Docker host (vasilije-thinkcentre-m910q) over Tailscale.
        // Served by `tailscale serve` with a real cert, so no cleartext and
        // no IP to update if the tailnet address ever changes.
        // Was http://100.86.123.81:4173 — the Windows desktop, which only
        // ran the Vite dev server and no longer serves the API.
        // A test build can point elsewhere without editing this file, e.g. the
        // emulator reaching a server on this computer:
        //   gradlew assembleDebug -PradioBaseUrl=http://10.0.2.2:5190/
        val baseUrl = (project.findProperty("radioBaseUrl") as String?)
            ?: "https://vasilije-thinkcentre-m910q.tail927dd9.ts.net/"
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.material3)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Media3 (ExoPlayer for audio + HLS)
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")

    // ViewModel for Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    // Coil for loading album art images
    implementation("io.coil-kt:coil-compose:2.7.0")

    // player
    implementation("androidx.media3:media3-session:1.4.1")

    implementation("androidx.navigation:navigation-compose:2.8.4")

    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
}