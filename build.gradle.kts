import mc.xalitoria.gradle.Load
import mc.xalitoria.gradle.RelativeLoad

plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
    id("mc.xalitoria.minecraft")
    alias(libs.plugins.shadow) apply false
}

subprojects {
    // Named for the package of what the module holds, see the Packages section of the root README.
    group = when (name) {
        "api" -> "net.xalitoria.friends"
        "common" -> "com.xalitoria.friends"
        "paper" -> "mc.xalitoria.friends.paper"
        "velocity" -> "mc.xalitoria.friends.velocity"
        "resourcepack" -> "com.xalitoria.friends"
        else -> error("No group for $path")
    }
    version = "0.8.1"
}

tasks.named("build") {
    dependsOn(subprojects.map { "${it.path}:build" })
}

paper {
    name = "XaliFriends"
    main = "mc.xalitoria.friends.paper.XaliFriends"
    prefix = "XaliFriends"
    author = "Xalitoria"
    authors += "audizian"
    website = "https://github.com/Xalitoria/xali-friends"
    apiVersion = "26.2"
    load = Load.POSTWORLD
    foliaSupported = true
    relocateSources = true
    serverDependencies {
        // All three load first: the menus and the message gate are registered while this plugin enables.
        register("PlaceholderAPI") { load = RelativeLoad.BEFORE; required = false }
        register("XaliMenu") { load = RelativeLoad.BEFORE; required = false }
        register("XaliChat") { load = RelativeLoad.BEFORE; required = false }
        register("XaliStaff") { load = RelativeLoad.BEFORE; required = false }
        register("PremiumVanish") { load = RelativeLoad.BEFORE; required = false }
        register("SuperVanish") { load = RelativeLoad.BEFORE; required = false }
        register("ConditionalEvents") { required = false }
        // The pack installer writes into whichever of these packs.handler names, so it has to have enabled.
        register("Nexo") { load = RelativeLoad.BEFORE; required = false }
        register("ItemsAdder") { load = RelativeLoad.BEFORE; required = false }
    }
}

velocity {
    name = "XaliFriends"
    id = "xalifriends"
    main = "mc.xalitoria.friends.velocity.XaliFriends"
    author = "Xalitoria"
    authors += "audizian"
    url = "https://github.com/Xalitoria/xali-friends"
    description = "Tells the servers when a friend joins, leaves or switches server."
    relocateSources = true
    dependencies {
        register("premiumvanish") { required = false }
    }
}
