import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Google sign-in and Cloud Firestore (Firebase) read app/google-services.json, downloaded from the
// Firebase console. The file is machine-local (see .gitignore). Without it the app builds as before
// and simply hides sign-in, so the game stays playable offline on any machine.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.genoma.territoryconqueror"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.genoma.territoryconqueror"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "4.1.1.1"

        // Default online server. Override without code changes by adding to local.properties or
        // gradle.properties:  tc.serverUrl=wss://your-server.example.com/ws
        // Players can also change it in the app (Play online > Server).
        val serverUrl = providers.gradleProperty("tc.serverUrl").orNull
            ?: localProperty("tc.serverUrl")
            ?: ""
        buildConfigField("String", "DEFAULT_SERVER_URL", "\"$serverUrl\"")
    }

    buildTypes {
        debug {
            // Debug builds talk to a server on the development machine by default
            // (10.0.2.2 is the host machine as seen from the Android emulator).
            if ((providers.gradleProperty("tc.serverUrl").orNull ?: localProperty("tc.serverUrl")) == null) {
                buildConfigField("String", "DEFAULT_SERVER_URL", "\"ws://10.0.2.2:8080/ws\"")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

/** Reads a key from local.properties (machine-specific, not committed). */
fun localProperty(key: String): String? {
    val file = rootProject.file("local.properties")
    if (!file.exists()) return null
    val props = Properties()
    file.inputStream().use(props::load)
    return props.getProperty(key)?.takeIf { it.isNotBlank() }
}

dependencies {
    // Game engine + network protocol (pure Kotlin, shared with the server)
    implementation(project(":core"))

    // Online rooms: WebSocket client
    implementation(libs.okhttp)

    // Google sign-in: Firebase Auth + Credential Manager ("Sign in with Google")
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // The signed-in player's document (users/{uid}): Cloud Firestore, from the same BoM
    implementation(libs.firebase.firestore)

    // AndroidX core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen) // logo on the launch screen, on every Android version
    implementation(libs.androidx.activity.compose)

    // Compose (versions aligned by the BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Architecture: ViewModel + StateFlow + DataStore
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    // Unit tests (plain JVM: the game engine has no Android dependencies)
    testImplementation(libs.junit)
}
