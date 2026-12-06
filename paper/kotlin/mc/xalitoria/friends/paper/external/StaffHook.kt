package mc.xalitoria.friends.paper.external

import com.xalitoria.util.message.FAIL_COLOR
import com.xalitoria.util.message.PASS_COLOR
import com.xalitoria.util.message.send
import com.xalitoria.util.message.toComponent
import mc.xalitoria.friends.paper.FriendsRuntime
import net.kyori.adventure.text.Component
import net.xalitoria.staff.StaffChannels
import net.xalitoria.staff.channel.StaffChannelInfo
import org.bukkit.entity.Player

/**
 * Routes friend notifications (online/offline alerts, requests, acceptances, refusals and removals) into XaliStaff's `friends` channel
 * for players who have the client mod, falling back transparently to ordinary chat for players without it.
 *
 * Uses `StaffChannels.post` (0.2.0+) so notifications triggered from background coroutines are safely dispatched onto the player's owning
 * Folia thread. Only this object touches `net.xalitoria.staff.*`, and only after checking XaliStaff is enabled.
 */
object StaffHook {
    private const val PLUGIN = "XaliStaff"
    private const val OWNER = "XaliFriends"
    const val CHANNEL = "friends"

    fun declare(plugin: FriendsRuntime) {
        val channels = channels(plugin) ?: return
        channels.declare(OWNER, listOf(StaffChannelInfo.of(CHANNEL, "Friends")))
    }

    fun clear(plugin: FriendsRuntime) {
        val channels = channels(plugin) ?: return
        channels.undeclare(OWNER)
    }

    fun send(plugin: FriendsRuntime, target: Player, message: String) {
        val channels = channels(plugin)
        if (channels == null || !channels.hasMod(target)) {
            target send message
            return
        }
        channels.post(target.uniqueId, CHANNEL, message.toComponent())
    }

    /** Sends a pre-parsed [component] to multiple targets without re-parsing MiniMessage or re-querying ServicesManager per recipient. */
    fun broadcast(plugin: FriendsRuntime, targets: List<Player>, message: String) {
        if (targets.isEmpty()) return
        val component = message.toComponent()
        val channels = channels(plugin)
        for (target in targets) {
            if (channels != null && channels.hasMod(target)) {
                channels.post(target.uniqueId, CHANNEL, component)
            } else {
                target.sendMessage(component)
            }
        }
    }

    fun pass(plugin: FriendsRuntime, target: Player, message: String) = send(plugin, target, PASS_COLOR + message)

    fun fail(plugin: FriendsRuntime, target: Player, message: String) = send(plugin, target, FAIL_COLOR + message)

    private fun channels(plugin: FriendsRuntime): StaffChannels? {
        if (!plugin.bukkitServer.pluginManager.isPluginEnabled(PLUGIN)) return null
        return plugin.bukkitServer.servicesManager.load(StaffChannels::class.java)
    }
}
