/*
 * The merged LiveQuad feature ("Đa Live"), since Bop 2.5.0.
 *
 * LiveQuad was its own Android app; it now lives here as a library module so Bop can open the
 * 2 × 2 multi-live grid as one more hub screen. The seam is deliberate: the hub starts
 * com.example.twoaccmess.live.LiveQuadActivity and nothing else crosses the boundary, so the
 * player stack keeps its own lifecycle rules (one WebView per tile, Media3 players released on
 * stop) and its own JVM tests.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.twoaccmess.live"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    // Nothing from :app crosses into this module (a library cannot depend on the app anyway).
    // The hub reaches in only through the LiveQuadActivity intent.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.webkit)
    // Media3 players the HLS/DASH tile type. WebView tiles (TikTok/YouTube/Facebook/any page)
    // never touch these.
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Real org.json on the JVM test classpath (the platform one is a "not mocked" stub there) so
    // the slot codec keeps its tests, same reason as the app module.
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}