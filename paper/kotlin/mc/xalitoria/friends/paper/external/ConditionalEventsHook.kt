package mc.xalitoria.friends.paper.external

import mc.xalitoria.friends.paper.XaliFriends

/**
 * Detects ConditionalEvents on startup so admins know XaliFriends' Bukkit events (`net.xalitoria.friends.event.*`)
 * and PlaceholderAPI expansion (`%xfriends_*%`) are ready for `type: custom` ConditionalEvents rules.
 */
object ConditionalEventsHook {
    const val PLUGIN = "ConditionalEvents"

    fun detect(plugin: XaliFriends): Boolean {
        if (!plugin.server.pluginManager.isPluginEnabled(PLUGIN)) return false
        plugin.logger.info("ConditionalEvents found: net.xalitoria.friends.event.* custom events and %xfriends_*% placeholders are ready")
        return true
    }
}
