package mc.xalitoria.friends.paper.listener

import com.xalitoria.util.bukkit.runTaskLater
import com.xalitoria.util.bukkit.runTaskTimer
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.send
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.db.DatabaseManager.dbTransaction
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.AsyncPlayerPreLoginEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

/**
 * Makes a player's row on their first login, keeps their name and last seen current, reports vanish state to Velocity,
 * and tells their friends when they come and go: on this server alone, or, with the proxy plugin, on the whole network.
 */
class PlayerListener(private val plugin: XaliFriends) : Listener {
    private val notifications get() = plugin.messages.notifications

    /** Reads the player's data before they are in, so it is there for the first message sent to them. This thread may block. */
    @EventHandler
    fun onPreLogin(event: AsyncPlayerPreLoginEvent) {
        if (event.loginResult != AsyncPlayerPreLoginEvent.Result.ALLOWED) return
        try {
            runBlocking {
                dbTransaction {
                    val profile = PlayerRepository.join(event.uniqueId, event.name, plugin.config.data.defaults.settings())
                    plugin.cache.put(event.uniqueId, profile)
                }
            }
        } catch (e: Exception) {
            // They may still play; with no data their messages aren't filtered until the next refresh.
            plugin.logger.fail("Failed to load the friends of ${event.name}", e)
        }
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        val allowed = plugin.service.allowedToggles(player)
        val cachedSettings = plugin.cache.get(player.uniqueId)?.settings
        if (cachedSettings == null || plugin.service.effectiveSettings(cachedSettings, allowed) != cachedSettings) {
            plugin.service.scheduleLockedSync(player, allowed)
        }
        val initialVanished = plugin.vanish.isVanished(player)
        // With the proxy plugin the proxy announces arrivals once for the whole network; alone, this server does.
        if (plugin.link == null) {
            plugin.service.announce(
                player.uniqueId,
                player.name,
                joined = true,
                vanished = initialVanished,
                silent = player.hasPermission(Permissions.ALERT_SILENT),
            )
            summary(player)
        } else {
            // Report initial vanish immediately on join so silent-vanish joins never leak.
            var lastVanished = initialVanished
            if (initialVanished) plugin.link?.reportVanish(player, true)
            // Fallback poller only for metadata-only vanish plugins (Essentials, CMI); PV/SV fire hide/show events directly.
            if (!plugin.vanish.isEventDriven) {
                player.runTaskTimer(plugin, 40L, 40L) {
                    if (!player.isOnline) {
                        cancel()
                        return@runTaskTimer
                    }
                    val now = plugin.vanish.isVanished(player)
                    if (now != lastVanished) {
                        lastVanished = now
                        plugin.link?.reportVanish(player, now)
                    }
                }
            }
            player.runTaskLater(plugin, SUMMARY_DELAY_TICKS) {
                // Only for coming onto the network, not for each server a player passes through.
                if (plugin.link?.consumeArrival(player.uniqueId) == true) summary(player)
            }
        }
    }

    private fun summary(player: Player) {
        val snapshot = plugin.cache.get(player.uniqueId) ?: return
        val counts = plugin.config.data.notifications
        val onlineFriends = snapshot.friends.count { plugin.presentation.isOnline(player, it.profile) }
        if (onlineFriends > 0 && onlineFriends >= counts.onlineFriendsMinimum) player send notifications.onlineFriends(plugin.filler, onlineFriends)
        if (snapshot.requests.isNotEmpty() && snapshot.requests.size >= counts.requestsMinimum) player send notifications.waitingRequests(plugin.filler, snapshot.requests.size)
        debug("{0} joined with {1} friends and {2} requests", player.name, snapshot.friends.size, snapshot.requests.size)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val player = event.player
        if (plugin.link == null) {
            plugin.service.announce(
                player.uniqueId,
                player.name,
                joined = false,
                vanished = plugin.vanish.isVanished(player),
                silent = player.hasPermission(Permissions.ALERT_SILENT),
            )
        }
        plugin.link?.forget(player.uniqueId)
        plugin.cache.drop(player.uniqueId)
        seen(player)
    }

    companion object {
        private const val SUMMARY_DELAY_TICKS = 40L
    }

    private fun seen(player: Player) {
        val uuid = player.uniqueId
        plugin.scope.launch {
            try {
                PlayerRepository.seen(uuid)
            } catch (e: Exception) {
                plugin.logger.fail("Failed to record when ${player.name} left", e)
            }
        }
    }
}
