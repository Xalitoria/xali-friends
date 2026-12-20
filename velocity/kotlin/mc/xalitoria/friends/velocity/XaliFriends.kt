package mc.xalitoria.friends.velocity

import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.LiteralArgumentBuilder.literal
import com.mojang.brigadier.context.CommandContext
import com.velocitypowered.api.command.CommandSource
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.connection.PluginMessageEvent
import com.velocitypowered.api.event.player.ServerPostConnectEvent
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.proxy.ServerConnection
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier
import com.velocitypowered.api.proxy.server.RegisteredServer
import com.velocitypowered.api.scheduler.ScheduledTask
import com.xalitoria.friends.protocol.Located
import com.xalitoria.friends.protocol.Message
import com.xalitoria.friends.protocol.Message.Joined
import com.xalitoria.friends.protocol.Message.Jump
import com.xalitoria.friends.protocol.Message.JumpResult
import com.xalitoria.friends.protocol.Message.Left
import com.xalitoria.friends.protocol.Message.Locations
import com.xalitoria.friends.protocol.Message.Messages
import com.xalitoria.friends.protocol.Message.Moved
import com.xalitoria.friends.protocol.Message.Notify
import com.xalitoria.friends.protocol.Message.Vanished
import com.xalitoria.friends.protocol.Protocol
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.strings.verbatim
import com.xalitoria.util.velocity.CommandResult
import com.xalitoria.util.velocity.forwardingSecret
import com.xalitoria.util.velocity.hasAnyPermission
import com.xalitoria.util.velocity.registerBrigadier
import org.slf4j.Logger
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.io.path.createDirectories

/**
 * The proxy end of XaliFriends. The servers hold the friendships; the proxy is what sees a player arrive on, leave and
 * move between servers, so it tells every server who is where, moves a player to a friend's server when a server asks,
 * passes a request, an answer or a removal on to the server the other player is on, and (when `sync-messages` is enabled
 * in `config.yml`) shares one master language file across the network.
 *
 * Messages are signed with the forwarding secret from velocity.toml and anything else is dropped. The proxy trusts
 * the servers to have checked that two players are friends, and checks only that the player a message is about is
 * on the server that sent it.
 */
class XaliFriends(
    private val proxy: ProxyServer,
    private val logger: Logger,
    private val dataDirectory: Path,
    /** The loader Velocity knows as the plugin, which listeners are registered with. */
    private val plugin: Any,
) : Runnable, AutoCloseable {
    private val channel = MinecraftChannelIdentifier.from(Protocol.CHANNEL)

    /** Who has been announced as arrived, so that a connection that never got onto a server isn't announced as gone. */
    private val present = ConcurrentHashMap.newKeySet<UUID>()

    /** Players whose current Paper server reported them as vanished. */
    private val serverVanished = ConcurrentHashMap.newKeySet<UUID>()

    /** When each server was last pushed the master language file, to debounce rapid joins. */
    private val lastMessagesSent = ConcurrentHashMap<String, Long>()

    /** Serializes master language commits and pushes so a join send can never out-order a reload. */
    private val messagesLock = Any()

    /** PremiumVanish, when it is on the proxy. */
    private var vanish: Vanish? = null

    private val locationRefreshTask = AtomicReference<ScheduledTask?>()

    @Volatile
    private var config: ProxyConfig = ProxyConfig()

    @Volatile
    private var masterMessages: ProxyMessages.Loaded? = null

    /**
     * The forwarding secret, found the way Velocity finds it: `VELOCITY_FORWARDING_SECRET`, else the file named by
     * `forwarding-secret-file` in velocity.toml (`forwarding.secret` when unset). The API doesn't expose it.
     */
    private var secret: String? = null

    override fun run() {
        dataDirectory.createDirectories()
        secret = forwardingSecret(dataDirectory)
        if (secret == null) logger.error("Could not read the forwarding secret, so no message will be relayed")

        try {
            val [loadedConfig, loadedMessages] = readConfigAndMessages(backupBroken = true)
            synchronized(messagesLock) {
                config = loadedConfig
                masterMessages = loadedMessages
                lastMessagesSent.clear()
            }
        } catch (e: Exception) {
            logger.error("Could not load proxy configuration or language file; using defaults until fixed", e)
        }

        proxy.channelRegistrar.register(channel)
        proxy.eventManager.register(plugin, this)
        registerCommand()
        if (proxy.pluginManager.isLoaded("premiumvanish")) try {
            vanish = Vanish(::refreshLocations).also { proxy.eventManager.register(plugin, it) }
            logger.info("PremiumVanish found: vanished friends are shown as offline to those who can't see them")
        } catch (e: Throwable) {
            logger.warn("PremiumVanish is loaded but its API couldn't be used, so vanished players are not filtered", e)
        }
        logger.info(
            "XaliFriends relay ready on {} (sync-messages={})",
            Protocol.CHANNEL,
            if (config.syncMessages) config.language else "off",
        )
    }

    override fun close() {
        locationRefreshTask.getAndSet(null)?.cancel()
        proxy.commandManager.unregister(COMMAND)
        for (alias in COMMAND_ALIASES) proxy.commandManager.unregister(alias)
        proxy.channelRegistrar.unregister(channel)
    }

    /**
     * Reads `config.yml` and (when `sync-messages` is enabled) `language/<language>.yml`. If either fails to parse,
     * nothing changes and the error is thrown.
     */
    fun reload(): Int {
        val [loadedConfig, loadedMessages] = readConfigAndMessages(backupBroken = false)
        return synchronized(messagesLock) {
            config = loadedConfig
            masterMessages = loadedMessages
            lastMessagesSent.clear()
            shareMessagesAllLocked()
        }
    }

    private fun sealMessages(loaded: ProxyMessages.Loaded?): ByteArray? {
        val s = secret ?: return null
        if (loaded == null) return null
        return Protocol.seal(s, Messages(loaded.language, loaded.yaml))
    }

    private fun readConfigAndMessages(backupBroken: Boolean): Pair<ProxyConfig, ProxyMessages.Loaded?> {
        val loadedConfig = ProxyConfig.load(
            dataDirectory.resolve("config.yml"),
            backupBroken = backupBroken,
        ) { backup, err ->
            logger.warn(
                "config.yml could not be loaded ({}); backed it up to {} and wrote the default configuration",
                err.message,
                backup.fileName,
            )
        }
        val loadedMessages = if (loadedConfig.syncMessages) {
            val loaded = ProxyMessages.load(
                dataDirectory,
                loadedConfig.language,
                backupBroken = backupBroken,
                onInvalidLanguage = { bad ->
                    logger.warn("Invalid language '{}' in config.yml; falling back to 'en-us'", bad)
                },
                onBackup = { backup, err ->
                    logger.warn(
                        "Language file {}.yml could not be loaded ({}); backed it up to {} and wrote the default language file",
                        loadedConfig.language,
                        err.message,
                        backup.fileName,
                    )
                },
            )
            // Verify it fits within the plugin-message frame size before committing.
            Messages(loaded.language, loaded.yaml).encode().also { bytes ->
                require(bytes.size <= Protocol.MAX_BYTES - 64) {
                    "Compressed language file (${bytes.size} bytes) exceeds plugin message limit"
                }
            }
            loaded
        } else null
        return loadedConfig to loadedMessages
    }

    private fun <T : ArgumentBuilder<CommandSource, T>> T.executor(block: CommandContext<CommandSource>.(CommandSource) -> Unit): T =
        executes { ctx ->
            ctx.block(ctx.source)
            CommandResult.PASS()
        }

    private fun registerCommand() {
        val node = literal<CommandSource>(COMMAND)
            .requires { it.hasPermission(PERMISSION_RELOAD) }
            .executor { source ->
                val status = if (config.syncMessages) "sync-messages: on (${masterMessages?.language ?: config.language})" else "sync-messages: off"
                source send "&7XaliFriends proxy relay ($status). Use /$COMMAND reload after editing language files."
            }
            .then(literal<CommandSource>("reload").executor { source ->
                try {
                    val pushed = reload()
                    source pass if (config.syncMessages) {
                        "Reloaded XaliFriends proxy config (${masterMessages?.language ?: config.language}) and pushed messages to $pushed online server(s)."
                    } else {
                        "Reloaded XaliFriends proxy config (sync-messages is off)."
                    }
                } catch (e: Exception) {
                    logger.error("Failed to reload XaliFriends proxy config", e)
                    source fail "Reload failed (nothing changed): ${e.message.orEmpty().verbatim()}"
                }
            })
            .build()
        proxy.commandManager.registerBrigadier(plugin, node, *COMMAND_ALIASES)
    }

    /** Pushes the master language file immediately to every server that has a player connected. Caller holds [messagesLock]. */
    private fun shareMessagesAllLocked(): Int {
        // Seal fresh at send time so SignedFrames timestamps never expire 60s after proxy startup/reload.
        val frame = sealMessages(masterMessages) ?: return 0
        var count = 0
        val now = System.currentTimeMillis()
        for (server in proxy.allServers) {
            if (server.playersConnected.isEmpty()) continue
            if (server.sendPluginMessage(channel, frame)) {
                lastMessagesSent[server.serverInfo.name] = now
                count++
            }
        }
        return count
    }

    /** Sends the master language file to [server] if enabled and outside the debounce window. */
    private fun shareMessages(server: RegisteredServer) {
        synchronized(messagesLock) {
            val loaded = masterMessages ?: return
            val name = server.serverInfo.name
            val now = System.currentTimeMillis()
            if (now - (lastMessagesSent[name] ?: 0L) < MESSAGES_DEBOUNCE_MILLIS) return
            val frame = sealMessages(loaded) ?: return
            if (server.sendPluginMessage(channel, frame)) lastMessagesSent[name] = now
        }
    }

    @Subscribe
    fun onServerPostConnect(event: ServerPostConnectEvent) {
        val player = event.player
        val server = player.currentServer.map { it.server }.orElse(null) ?: return
        if (event.previousServer != null) serverVanished.remove(player.uniqueId)
        val who = locate(player) ?: return
        // Only send a full snapshot when a server transitions from empty to having a player; active servers track deltas via Joined/Moved/Left.
        if (server.playersConnected.size <= 1) snapshot().forEach { deliver(server, it) }
        shareMessages(server)
        broadcast(if (present.add(player.uniqueId)) Joined(who, silent = player.hasPermission(PERMISSION_ALERT_SILENT)) else Moved(who))
    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        val player = event.player
        serverVanished.remove(player.uniqueId)
        if (!present.remove(player.uniqueId)) return
        broadcast(Left(player.uniqueId, player.username, silent = player.hasPermission(PERMISSION_ALERT_SILENT)))
    }

    @Subscribe
    fun onPluginMessage(event: PluginMessageEvent) {
        if (event.identifier != channel) return
        // A client can send on any channel, and what it sends here would be taken as the proxy's own by the server
        // behind it, so nothing a player sends here goes anywhere. The secret would stop a forgery anyway.
        event.result = PluginMessageEvent.ForwardResult.handled()
        val origin = (event.source as? ServerConnection)?.server ?: return

        when (val message = Protocol.open(secret, event.data)) {
            is Jump -> jump(origin, message)
            is Notify -> {
                val from = proxy.getPlayer(message.from).orElse(null)
                if (from == null || !isOn(from, origin)) return
                val server = proxy.getPlayer(message.target).orElse(null)?.currentServer?.map { it.server }?.orElse(null) ?: return
                if (server != origin) deliver(server, message)
            }
            is Vanished -> {
                val player = proxy.getPlayer(message.player).orElse(null)
                if (player == null || !isOn(player, origin)) return
                val changed = if (message.vanished) serverVanished.add(message.player) else serverVanished.remove(message.player)
                if (changed) {
                    val who = locate(player)
                    if (who != null) broadcast(Moved(who)) else refreshLocations()
                }
            }
            null -> logger.warn("Dropped a message from {} with a missing or wrong signature", origin.serverInfo.name)
            else -> logger.warn("Dropped a {} from {}: only the proxy sends those", message::class.simpleName, origin.serverInfo.name)
        }
    }

    /** Sends the player to the server their friend is on. */
    private fun jump(origin: RegisteredServer, message: Jump) {
        val player = proxy.getPlayer(message.player).orElse(null)
        if (player == null || !isOn(player, origin)) return
        val target = proxy.getPlayer(message.target).orElse(null)
        val hidden = target != null && isHiddenFrom(player, target)
        val server = if (hidden) null else target?.currentServer?.map { it.server }?.orElse(null)
        when {
            server == null -> deliver(origin, JumpResult(message.player, OFFLINE, ""))
            server == origin -> deliver(origin, JumpResult(message.player, SAME_SERVER, server.serverInfo.name))
            config.blockedServers.any { it.equals(server.serverInfo.name, ignoreCase = true) } &&
                !player.hasPermission("xalifriends.jump.bypass") ->
                deliver(origin, JumpResult(message.player, UNAVAILABLE, server.serverInfo.name))
            else -> {
                deliver(origin, JumpResult(message.player, SENT, server.serverInfo.name))
                player.createConnectionRequest(server).connect().thenAccept { result ->
                    if (!result.isSuccessful) {
                        logger.info("{} could not be sent to {}: {}", player.username, server.serverInfo.name, result.status)
                        // They are still where they were, so that server can tell them.
                        if (isOn(player, origin)) deliver(origin, JumpResult(message.player, UNAVAILABLE, server.serverInfo.name))
                    }
                }
            }
        }
    }

    private fun isOn(player: Player, server: RegisteredServer): Boolean =
        player.currentServer.map { it.server == server }.orElse(false)

    private fun invisibleIds(): Set<UUID> = try {
        vanish?.invisible().orEmpty()
    } catch (e: Throwable) {
        logger.warn("Could not ask PremiumVanish who is vanished; failing closed with server-reported vanish state", e)
        serverVanished.toSet()
    }

    private fun isHiddenFrom(viewer: Player, target: Player, invisible: Set<UUID> = invisibleIds()): Boolean {
        if (viewer == target) return false
        val targetId = target.uniqueId
        val pv = vanish
        if (pv != null && targetId in invisible) {
            val canSee = try {
                pv.canSee(viewer, target)
            } catch (_: Throwable) {
                false
            }
            if (!canSee) return true
        }
        return targetId in serverVanished && !viewer.hasAnyPermission("xalifriends.vanish.bypass", "pv.see")
    }

    private fun locate(player: Player, invisible: Set<UUID> = invisibleIds()): Located? {
        val server = player.currentServer.map { it.serverInfo.name }.orElse(null) ?: return null
        val pvVanished = player.uniqueId in invisible
        val hiddenFrom = if (pvVanished) {
            proxy.allPlayers.filter { isHiddenFrom(it, player, invisible) }.mapTo(HashSet()) { it.uniqueId }
        } else emptySet()
        return Located(player.uniqueId, player.username, server, hiddenFrom, pvVanished || player.uniqueId in serverVanished)
    }

    /** Everyone who is on a server, as parts that each fit a plugin message: the first replaces what a server knew. */
    private fun snapshot(): List<Message> {
        val invisible = invisibleIds()
        val everyone = proxy.allPlayers.mapNotNull { locate(it, invisible) }
        if (everyone.isEmpty()) return [Locations(true, [])]
        val parts = ArrayList<List<Located>>()
        var current = ArrayList<Located>()
        var currentBytes = LOCATIONS_HEADER_BYTES
        for (who in everyone) {
            val size = 16 + (2 + who.name.length * 3) + (2 + who.server.length * 3) + 4 + who.hiddenFrom.size * 16 + 1
            if (current.isNotEmpty() && (current.size >= Locations.PART || currentBytes + size > LOCATIONS_BUDGET_BYTES)) {
                parts += current
                current = ArrayList()
                currentBytes = LOCATIONS_HEADER_BYTES
            }
            current += who
            currentBytes += size
        }
        if (current.isNotEmpty()) parts += current
        return parts.mapIndexed { index, players -> Locations(index == 0, players) }
    }

    private fun refreshLocations() {
        val next = proxy.scheduler.buildTask(plugin, Runnable {
            val s = secret ?: return@Runnable
            val frames = snapshot().map { Protocol.seal(s, it) }
            for (server in proxy.allServers) {
                if (server.playersConnected.isEmpty()) continue
                for (frame in frames) server.sendPluginMessage(channel, frame)
            }
        }).delay(150L, TimeUnit.MILLISECONDS).schedule()
        locationRefreshTask.getAndSet(next)?.cancel()
    }

    /** Tells every server that has someone on it to carry [message] to its plugin, sealing the frame once. */
    private fun broadcast(message: Message) {
        val s = secret ?: return
        val frame = Protocol.seal(s, message)
        for (server in proxy.allServers) if (server.playersConnected.isNotEmpty()) server.sendPluginMessage(channel, frame)
    }

    /** Sends [message] to [target]; false when it can't be signed or nobody is on [target] to carry it. */
    private fun deliver(target: RegisteredServer, message: Message): Boolean {
        val secret = secret ?: return false
        return target.sendPluginMessage(channel, Protocol.seal(secret, message))
    }

    companion object {
        const val COMMAND = "xalifriendsv"
        val COMMAND_ALIASES = arrayOf("friendsv", "xfriendsv")
        const val PERMISSION_RELOAD = "xalifriendsv.reload"
        const val PERMISSION_ALERT_SILENT = "xalifriends.alert.silent"
        private const val MESSAGES_DEBOUNCE_MILLIS = 5_000L
        private const val LOCATIONS_HEADER_BYTES = 16
        private const val LOCATIONS_BUDGET_BYTES = 24_000
    }
}
