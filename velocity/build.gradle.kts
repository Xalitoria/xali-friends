import mc.xalitoria.gradle.sibling

plugins {
    kotlin("plugin.serialization")
    alias(libs.plugins.shadow)
}

// Declared with api, so the proxy downloads these libraries when the plugin loads (Velocity has none) and the
// plugin gets a loader class; nothing declared with api is shaded.
dependencies {
    implementation(sibling("common"))
    api("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    api(libs.xalicraft.util.velocity)
    api(libs.xalicraft.link)
    compileOnly(libs.velocity.api)
    compileOnly(libs.premiumvanish.api)

    testImplementation(libs.velocity.api)
    testImplementation(libs.xalicraft.util.velocity)
}

tasks {
    jar { enabled = false }
    test { useJUnitPlatform() }
    build {
        dependsOn(shadowJar)
    }
}
