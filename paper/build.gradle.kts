import mc.xalitoria.gradle.sibling
plugins {
    kotlin("plugin.serialization")
    alias(libs.plugins.shadow)
}

dependencies {
    implementation(sibling("common"))

    // Libraries the server downloads when the plugin loads (see loader.json); nothing declared here is shaded.
    api(libs.xalicraft.util)
    api(libs.xalicraft.link)
    api(libs.xalicraft.database)
    api(libs.bundles.exposed)

    // Folia's API is Paper's plus the regionized scheduler, so it covers both platforms.
    compileOnly(libs.folia.api)
    compileOnly(libs.placeholderapi)
    // XaliMenu, XaliChat and XaliStaff provide these at run time (their jars carry the API), when they are installed.
    compileOnly(libs.xali.menu.api)
    compileOnly(libs.xali.chat.api)
    compileOnly(libs.xali.staff.api)
    testImplementation(libs.xalicraft.util)
    testImplementation(libs.folia.api)
    testImplementation(libs.xalicraft.database)
    testImplementation(libs.bundles.exposed)
}

tasks.test {
    useJUnitPlatform()
}

tasks {
    jar { enabled = false }
    shadowJar {
        minimize()
    }
    build {
        dependsOn(shadowJar)
    }
}
