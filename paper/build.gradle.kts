import mc.xalitoria.gradle.repo.mavenHelpChat
import mc.xalitoria.gradle.repo.mavenJitpack
import mc.xalitoria.gradle.repo.mavenPaperMC
import mc.xalitoria.gradle.sibling

plugins {
    kotlin("plugin.serialization")
    alias(libs.plugins.shadow)
}

repositories {
    mavenPaperMC()
    mavenHelpChat()
    mavenJitpack()
}

dependencies {
    implementation(sibling("common"))
    // Other plugins use the API's classes and Bukkit events from this jar at run time.
    implementation(sibling("api"))

    // Libraries the server downloads when the plugin loads (see loader.json); nothing declared here is shaded.
    api(libs.xali.util.paper)
    api(libs.xali.util.link)
    api(libs.xali.util.database)
    api(libs.xali.util.redis)
    api(libs.bundles.exposed)

    // Folia's API is Paper's plus the regionized scheduler, so it covers both platforms.
    compileOnly(libs.folia.api)
    compileOnly(libs.placeholderapi)
    compileOnly(libs.vanish.api)
    // XaliMenu, XaliChat and XaliStaff provide these at run time (their jars carry the API), when they are installed.
    compileOnly(libs.xali.menu.api)
    compileOnly(libs.xali.chat.api)
    compileOnly(libs.xali.staff.api)

    testImplementation(libs.xali.util.paper)
    testImplementation(libs.xali.util.redis)
    testImplementation(libs.folia.api)
    testImplementation(libs.xali.util.database)
    testImplementation(libs.bundles.exposed)
    testImplementation(libs.xali.menu.api)
}

tasks.test {
    useJUnitPlatform()
}

tasks {
    jar { enabled = false }
    shadowJar {
        minimize {
            exclude(project(sibling("api").path))
        }
    }
    build {
        dependsOn(shadowJar)
    }
}
