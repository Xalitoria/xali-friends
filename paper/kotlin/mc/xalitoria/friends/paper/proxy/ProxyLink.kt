package mc.xalitoria.friends.paper.proxy

import com.xalitoria.friends.protocol.Located
import com.xalitoria.friends.protocol.Message
import com.xalitoria.friends.protocol.Protocol
import com.xalitoria.util.bukkit.seesVanished
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.constants.Permissions
import org.bukkit.entity.Player
import org.bukkit.plugin.messaging.PluginMessageListener
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * This server's end of the proxy relay (the Velocity plugin): it learns where every player on the network is, from the
 * proxy, and asks the proxy to move a player to a friend or to tell a player on another server something.
 *
 * Messages are signed with Velocity's forwarding secret, which Paper keeps in `config/paper-global.yml` (`proxies.velocity`).
 * Without it there is no link, and the plugin works from what this server alone knows.
 */
class ProxyLink(private val plugin: XaliFriends, val secret: String) : PluginMessageListener {
    private val located = ConcurrentHashMap<UUID, Located>()

    private data class PendingJump(val uuid: UUID, val name: String)

    /** Who asked to jump to whom, until the proxy answers: the answer only knows the player. */
    private val jumping = ConcurrentHashMap<UUID, PendingJump>()

    /** When each player was last announced as arriving on the network, so a server switch isn't taken for an arrival. */
    private val arrivals = ConcurrentHashMap<UUID, Long>()

    fun forget(uuid: UUID) {
        jumping.remove(uuid)
        arrivals.remove(uuid)
    }

    /** Whether [uuid] arrived on the network just now (once: it answers true for the first ask only). */
    fun consumeArrival(uuid: UUID): Boolean {
        val now = System.currentTimeMillis()
        if (arrivals.size > 64) arrivals.values.removeIf { now - it > ARRIVAL_MILLIS }
        val ts = arrivals.remove(uuid) ?: return false
        return now - ts <= ARRIVAL_MILLIS
    }

    fun start() {
        plugin.server.messenger.registerOutgoingPluginChannel(plugin, Protocol.CHANNEL)
        plugin.server.messenger.registerIncomingPluginChannel(plugin, Protocol.CHANNEL, this)
    }

    fun stop() {
        plugin.server.messenger.unregisterIncomingPluginChannel(plugin, Protocol.CHANNEL, this)
        plugin.server.messenger.unregisterOutgoingPluginChannel(plugin, Protocol.CHANNEL)
    }

    /**
     * The server [uuid] is on, as the proxy names it; null when they are not on the network, it hasn't said yet, or
     * [viewer] is not allowed to see them while vanished.
     */
    fun serverOf(uuid: UUID, viewer: Player? = null): String? =
        located[uuid]?.takeIf { who ->
            when {
                viewer == null -> !who.vanished
                viewer.uniqueId == uuid -> true
                viewer.uniqueId in who.hiddenFrom -> false
                !who.vanished -> true
                viewer.hasPermission(Permissions.VANISH_BYPASS) -> true
                else -> viewer.seesVanished()
            }
        }?.server

    /** Overload with pre-resolved vanish permissions for tight per-friend catalog/sort loops. */
    fun serverOf(uuid: UUID, viewerId: UUID, canBypassVanish: Boolean, viewerSeesVanished: Boolean): String? =
        located[uuid]?.takeIf { who ->
            when {
                viewerId == uuid -> true
                viewerId in who.hiddenFrom -> false
                !who.vanished -> true
                canBypassVanish -> true
                else -> viewerSeesVanished
            }
        }?.server

    fun isOnline(uuid: UUID, viewer: Player? = null): Boolean = serverOf(uuid, viewer) != null

    /** [server] as the players should read it: `proxy.server-names` may give it another name. */
    fun displayName(server: String): String = plugin.config.data.proxy.serverNames[server] ?: server

    override fun onPluginMessageReceived(channel: String, player: Player, message: ByteArray) {
        if (channel != Protocol.CHANNEL) return
        // Anything a client can send to a plugin channel reaches here too, so only a signed message is acted on.
        val opened = runCatching { Protocol.open(secret, message) }.getOrNull()
        if (opened == null) {
            debug("Ignored a proxy message with a missing or wrong signature")
            return
        }
        try {
            handle(opened)
        } catch (e: Exception) {
            plugin.logger.fail("Failed to handle ${opened::class.simpleName} from the proxy", e)
        }
    }

    private fun handle(message: Message) {
        when (message) {
            is Message.Locations -> {
                if (message.replace) located.clear()
                message.players.forEach { located[it.uuid] = it }
                debug("Proxy locations: {0} players", located.size)
            }
            is Message.Joined -> {
                located[message.who.uuid] = message.who
                arrivals[message.who.uuid] = System.currentTimeMillis()
                plugin.service.announce(
                    message.who.uuid,
                    message.who.name,
                    joined = true,
                    hiddenFrom = message.who.hiddenFrom,
                    vanished = message.who.vanished,
                    silent = message.silent,
                )
            }
            is Message.Moved -> located[message.who.uuid] = message.who
            is Message.Left -> {
                arrivals.remove(message.uuid)
                val previous = located.remove(message.uuid)
                plugin.service.announce(
                    message.uuid,
                    message.name,
                    joined = false,
                    hiddenFrom = previous?.hiddenFrom.orEmpty(),
                    vanished = previous?.vanished == true,
                    silent = message.silent,
                )
            }
            is Message.JumpResult -> jumped(message)
            is Message.Notify -> plugin.scope.launch { plugin.service.receive(message.kind, message.target, message.fromName, message.from) }
            is Message.Messages -> plugin.scope.launch(Dispatchers.IO) { plugin.applyProxyMessages(message.language, message.yaml) }
            is Message.Jump -> debug("Ignored a Jump: only the proxy receives those")
            is Message.Vanished -> debug("Ignored a Vanished: only the proxy receives those")
        }
    }

    private fun jumped(result: Message.JumpResult) {
        val player = plugin.server.getPlayer(result.player) ?: return
        val friend = if (result.status == Message.JumpResult.Status.SENT) {
            jumping[result.player]
        } else {
            jumping.remove(result.player)
        } ?: return
        val msg = plugin.messages.friend
        when (result.status) {
            Message.JumpResult.Status.SENT -> {
                player info msg.jumping(plugin.filler, friend.name, displayName(result.server))
                plugin.webhooks?.emit("friend_jumped", player.uniqueId.toString(), player.name, friend.uuid.toString(), friend.name, result.server)
            }
            Message.JumpResult.Status.OFFLINE -> player fail msg.jumpOffline(plugin.filler, friend.name)
            Message.JumpResult.Status.SAME_SERVER -> player info msg.jumpSame(plugin.filler, friend.name)
            Message.JumpResult.Status.UNAVAILABLE -> player fail msg.jumpFailed(plugin.filler, friend.name)
        }
    }

    /** Asks the proxy to send [player] to the server [friend] is on. */
    fun jump(player: Player, friend: UUID, friendName: String) {
        jumping[player.uniqueId] = PendingJump(friend, friendName)
        send(player, Message.Jump(player.uniqueId, friend))
    }

    /** Tells the proxy to pass on to the server [target] is on that [fromName] (who is on this one) did [kind] to them. */
    fun notify(kind: Message.Notify.Kind, target: UUID, from: UUID, fromName: String) {
        val carrier = plugin.server.getPlayer(from) ?: plugin.server.onlinePlayers.firstOrNull() ?: return
        send(carrier, Message.Notify(kind, target, from, fromName))
    }

    /** Tells the proxy whether [player], who is on this server, is currently [vanished]. */
    fun reportVanish(player: Player, vanished: Boolean) {
        send(player, Message.Vanished(player.uniqueId, vanished))
    }

    /** Signs [message] and sends it to the proxy by way of [carrier], who has to be on this server. */
    private fun send(carrier: Player, message: Message) {
        val bytes = Protocol.seal(secret, message)
        plugin.runOwned(carrier) {
            if (carrier.isOnline) carrier.sendPluginMessage(plugin, Protocol.CHANNEL, bytes)
        }
    }

    companion object {
        /** How long an arrival is remembered for the join summary, which is drawn a couple of seconds after it. */
        private const val ARRIVAL_MILLIS = 30_000L
    }
}
