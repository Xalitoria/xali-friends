import mc.xalitoria.gradle.repo.mavenJitpack
import mc.xalitoria.gradle.repo.mavenPaperMC
import mc.xalitoria.gradle.sibling

plugins {
    kotlin("plugin.serialization")
    alias(libs.plugins.shadow)
}

repositories {
    mavenPaperMC()
    mavenJitpack()
}

// Declared with api, so the proxy downloads these libraries when the plugin loads (Velocity has none) and the
// plugin gets a loader class; nothing declared with api is shaded.
dependencies {
    implementation(sibling("common"))
    api("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    api(libs.xali.util.velocity)
    api(libs.xali.util.link)
    compileOnly(libs.velocity.api)
    compileOnly(libs.premiumvanish.api)

    testImplementation(libs.velocity.api)
    testImplementation(libs.xali.util.velocity)
}

tasks {
    jar { enabled = false }
    test { useJUnitPlatform() }
    build {
        dependsOn(shadowJar)
    }
}
