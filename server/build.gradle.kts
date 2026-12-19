import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Online room server. Runs the authoritative game simulation (the same :core engine as the app)
// and talks to phones over WebSockets.
//
//   Run locally:      ./gradlew :server:run            (listens on PORT, default 8080)
//   Package:          ./gradlew :server:installDist    -> server/build/install/server/bin/server
//   Docker:           docker build -f server/Dockerfile -t territory-server .
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("com.genoma.territoryconqueror.server.MainKt")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.websockets)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.logback.classic)

    testImplementation(libs.junit)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.websockets)
}
