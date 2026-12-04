import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("plugin.serialization")
}

// What the Paper and Velocity plugins share: domain setting models, locale message config, and the signed proxy
// protocol. It uses no platform API, so both jars bundle it, and it targets Java 17 because Velocity may run on an
// older JVM than Paper. Libraries are compileOnly: each platform module declares them with api.
dependencies {
    compileOnly(libs.xalicraft.util.common)
    compileOnly(libs.xalicraft.link)
    compileOnly(libs.kaml)
    compileOnly(libs.kotlinx.serialization)

    testImplementation(libs.xalicraft.util.common)
    testImplementation(libs.xalicraft.link)
    testImplementation(libs.kaml)
    testImplementation(libs.kotlinx.serialization)
}

tasks.test {
    useJUnitPlatform()
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    disableAutoTargetJvm()
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}
