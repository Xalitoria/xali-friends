import mc.xalitoria.gradle.repo.mavenPaperMC

// What other Paper plugins compile against to query friendships or listen to XaliFriends Bukkit events.
// The server provides it at run time from XaliFriends' jar, so plugins list XaliFriends as a dependency and never bundle this.

plugins {
    `maven-publish`
}

repositories {
    mavenPaperMC()
}

dependencies {
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}

tasks.test {
    useJUnitPlatform()
}
