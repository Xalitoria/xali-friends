package mc.xalitoria.friends.paper.external

import com.xalitoria.util.bukkit.isVanished
import com.xalitoria.util.bukkit.isVisibleTo
import com.xalitoria.util.bukkit.seesVanished
import mc.xalitoria.friends.paper.data.constants.Permissions
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin

/**
 * Staff vanish integration for Paper: combines PremiumVanish / SuperVanish API checks (when installed)
 * with generic `"vanished"` metadata and Bukkit [Player.canSee], and listens to hide/show events for
 * immediate cross-server vanish updates without waiting for polling ticks.
 */
interface VanishHook {
    val isEventDriven: Boolean get() = false

    fun isVanished(player: Player): Boolean

    fun canSee(viewer: CommandSender?, target: Player): Boolean

    fun registerListener(plugin: Plugin, onChange: (Player, Boolean) -> Unit) {}

    companion object {
        fun detect(plugin: Plugin, log: (String) -> Unit): VanishHook {
            val pm = plugin.server.pluginManager
            val found = ["PremiumVanish", "SuperVanish"].firstOrNull { pm.isPluginEnabled(it) }
            if (found == null) {
                log("No PremiumVanish/SuperVanish plugin found: using player metadata and Bukkit visibility for vanish respect")
                return MetadataVanishHook
            }
            log("Hooked $found API for immediate vanish respect")
            return SuperVanishHook
        }
    }
}

/** Fallback [VanishHook] using generic `"vanished"` metadata, Bukkit visibility, and [Permissions.VANISH_BYPASS]. */
object MetadataVanishHook : VanishHook {
    override fun isVanished(player: Player): Boolean = player.isVanished()

    override fun canSee(viewer: CommandSender?, target: Player): Boolean {
        if (viewer == null) return !isVanished(target)
        if (viewer !is Player || viewer.uniqueId == target.uniqueId) return true
        if (viewer.hasPermission(Permissions.VANISH_BYPASS)) return true
        return target.isVisibleTo(viewer)
    }
}

/**
 * Touches `de.myzelyam.api.vanish.*` only after confirming PremiumVanish or SuperVanish is enabled.
 */
private object SuperVanishHook : VanishHook {
    override val isEventDriven: Boolean = true

    override fun isVanished(player: Player): Boolean =
        runCatching { de.myzelyam.api.vanish.VanishAPI.isInvisible(player) }.getOrDefault(false) || player.isVanished()

    override fun canSee(viewer: CommandSender?, target: Player): Boolean {
        val pvVanished = runCatching { de.myzelyam.api.vanish.VanishAPI.isInvisible(target) }.getOrDefault(false)
        if (viewer == null) return !pvVanished && !target.isVanished()
        if (viewer !is Player || viewer.uniqueId == target.uniqueId) return true
        if (pvVanished) {
            return runCatching { de.myzelyam.api.vanish.VanishAPI.canSee(viewer, target) }
                .getOrElse { viewer.hasPermission(Permissions.VANISH_BYPASS) || viewer.seesVanished() }
        }
        if (target.isVanished()) {
            return viewer.hasPermission(Permissions.VANISH_BYPASS) || target.isVisibleTo(viewer)
        }
        return viewer.canSee(target)
    }

    override fun registerListener(plugin: Plugin, onChange: (Player, Boolean) -> Unit) {
        plugin.server.pluginManager.registerEvents(
            object : Listener {
                @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
                fun onHide(event: de.myzelyam.api.vanish.PlayerHideEvent) {
                    onChange(event.player, true)
                }

                @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
                fun onShow(event: de.myzelyam.api.vanish.PlayerShowEvent) {
                    onChange(event.player, false)
                }
            },
            plugin,
        )
    }
}
