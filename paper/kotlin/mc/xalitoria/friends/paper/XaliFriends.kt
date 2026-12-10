package mc.xalitoria.friends.paper

import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.protocol.Message.Notify
import com.xalitoria.util.bukkit.coroutineScope
import com.xalitoria.util.bukkit.forwardingSecret
import com.xalitoria.util.bukkit.onGlobalThread
import com.xalitoria.util.bukkit.runOwned as utilRunOwned
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.formatArgs
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.warn
import com.xalitoria.util.redis.RedisLog
import com.xalitoria.util.serial.toUuidOrNull
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mc.xalitoria.friends.paper.api.FriendsApiImpl
import mc.xalitoria.friends.paper.command.FriendCommand
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.db.DatabaseManager
import mc.xalitoria.friends.paper.data.db.legacy.LegacyImport
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import mc.xalitoria.friends.paper.external.ChatHook
import mc.xalitoria.friends.paper.external.ConditionalEventsHook
import mc.xalitoria.friends.paper.external.FriendsExpansion
import mc.xalitoria.friends.paper.external.MenuHook
import mc.xalitoria.friends.paper.external.MetadataVanishHook
import mc.xalitoria.friends.paper.external.StaffHook
import mc.xalitoria.friends.paper.external.VanishHook
import mc.xalitoria.friends.paper.listener.PlayerListener
import mc.xalitoria.friends.paper.pack.HttpDownloader
import mc.xalitoria.friends.paper.pack.PackInstaller
import mc.xalitoria.friends.paper.proxy.ProxyLink
import mc.xalitoria.friends.paper.redis.RedisFriendEvent
import mc.xalitoria.friends.paper.redis.RedisSync
import mc.xalitoria.friends.paper.service.FriendCache
import mc.xalitoria.friends.paper.service.FriendService
import mc.xalitoria.friends.paper.service.Listings
import mc.xalitoria.friends.paper.service.Presentation
import mc.xalitoria.friends.paper.webhook.IncomingActionRequest
import mc.xalitoria.friends.paper.webhook.IncomingActionResponse
import mc.xalitoria.friends.paper.webhook.IncomingWebhookHandler
import mc.xalitoria.friends.paper.webhook.IncomingWebhookServer
import mc.xalitoria.friends.paper.webhook.WebhookDispatcher
import net.xalitoria.friends.XaliFriendsApi
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.permissions.Permission
import org.bukkit.permissions.PermissionDefault
import org.bukkit.plugin.ServicePriority
import org.bukkit.plugin.java.JavaPlugin
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.logging.Logger
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Paper/Folia entry point for XaliFriends: manages friendships, privacy settings, XaliMenu UI, resource pack installation, Redis/proxy sync, and [XaliFriendsApi]. */
class XaliFriends : JavaPlugin(), FriendsRuntime {
    override val bukkitServer: Server get() = server
    override val log: Logger get() = logger

    override lateinit var config: YamlFile<MainConfig>
        private set

    lateinit var messageConfig: YamlFile<MessageConfig>
        private set

    /** Messages pushed by the Velocity proxy or Redis; null when using local messages. */
    @Volatile
    private var syncedMessages: MessageConfig? = null

    /** Whether a Velocity forwarding secret was found in paper-global.yml (checked at startup and reload). */
    @Volatile
    private var hasVelocitySecret: Boolean = false

    /** The active messages: proxy/Redis-synced when enabled and received, otherwise this server's local language file. */
    override val messages: MessageConfig get() = syncedMessages ?: messageConfig.data

    override lateinit var scope: CoroutineScope
        private set

    override lateinit var cache: FriendCache
        private set

    override lateinit var service: FriendService
        private set

    override lateinit var presentation: Presentation
        private set

    override lateinit var listings: Listings
        private set

    /** Staff vanish integration (PremiumVanish/SuperVanish API or player metadata). */
    override var vanish: VanishHook = MetadataVanishHook
        private set

    /** XaliChat's side, when XaliChat is installed. */
    override var chat: ChatHook? = null
        private set

    /** XaliMenu's side, when XaliMenu and PlaceholderAPI are installed and the menus are on. */
    override var menu: MenuHook? = null
        private set

    /** The link to the Velocity plugin, when the server is behind Velocity with modern forwarding and `proxy.enabled` is on. */
    override var link: ProxyLink? = null
        private set

    /** Optional Redis pub/sub + shared locale sync (`redis.enable: true`). */
    override var redis: RedisSync? = null
        private set

    /** Optional outgoing authenticated webhook dispatcher (`webhooks.outgoing.enabled: true`). */
    override var webhooks: WebhookDispatcher? = null
        private set

    private var incomingWebhook: IncomingWebhookServer? = null
    private var expansion: FriendsExpansion? = null

    private val proxyMessagesFile: Path get() = dataPath.resolve("proxy-messages.yml")
    private val json = Json { encodeDefaults = true }

    override fun onEnable() {
        scope = coroutineScope()

        loadConfiguration(backupBroken = true)

        val pm = server.pluginManager
        try {
            DatabaseManager.connect(this, config.data.database)
        } catch (e: Exception) {
            logger.fail("Failed to connect to the database; disabling.", e)
            pm.disablePlugin(this)
            return
        }
        debug("Connected to the {0} database", config.data.database.type)

        try {
            LegacyImport.run(config.data, dataFolder) { logger.info(it) }
        } catch (e: Exception) {
            logger.fail("Failed to move the original FriendSystem's data in; disabling. Nothing of it was changed, so fix the cause and start again.", e)
            pm.disablePlugin(this)
            return
        }

        // Everyone may use the friend commands and toggles unless a permissions plugin says otherwise.
        pm.addPermission(Permission(Permissions.FRIEND, PermissionDefault.TRUE))
        pm.addPermission(Permission(Permissions.JUMP, PermissionDefault.TRUE))
        pm.addPermission(Permission(Permissions.VANISH_BYPASS, PermissionDefault.OP))
        pm.addPermission(Permission(Permissions.ALERT_SILENT, PermissionDefault.FALSE))
        for (setting in SettingKey.entries) {
            pm.addPermission(Permission(Permissions.toggle(setting), PermissionDefault.TRUE))
        }

        vanish = VanishHook.detect(this) { debug(it) }
        cache = FriendCache(this)
        presentation = Presentation(this)
        listings = Listings(this)
        service = FriendService(this)
        cache.startRefreshing()

        server.servicesManager.register(XaliFriendsApi::class.java, FriendsApiImpl(this), this, ServicePriority.Normal)

        if (config.data.proxy.enabled) {
            val secret = forwardingSecret { debug("Could not read the Velocity secret from paper-global.yml: {0}", it) }
            hasVelocitySecret = secret.isNotEmpty()
            if (hasVelocitySecret) {
                link = ProxyLink(this, secret).also { it.start() }
                vanish.registerListener(this) { player, hidden -> link?.reportVanish(player, hidden) }
                logger.info("Velocity forwarding found: friends are told of arrivals across the network, and can jump to each other")
            } else {
                syncedMessages = loadCachedProxyMessages(backupBroken = true)
                debug("No Velocity secret in paper-global.yml, so this server works alone")
            }
        } else {
            hasVelocitySecret = false
        }

        if (pm.isPluginEnabled("XaliChat")) {
            chat = ChatHook(this).also { it.register() }
            logger.info("XaliChat found: private messages follow each player's friends-only setting")
        }
        if (pm.isPluginEnabled("XaliStaff")) {
            StaffHook.declare(this)
            logger.info("XaliStaff found: friend notifications route to the `friends` channel for players with the mod")
        }
        ConditionalEventsHook.detect(this)
        if (pm.isPluginEnabled("PlaceholderAPI")) {
            expansion = FriendsExpansion(this).also { it.register() }
            if (config.data.gui.enabled && pm.isPluginEnabled("XaliMenu")) enableMenus()
        } else if (config.data.gui.enabled) {
            logger.info("PlaceholderAPI and XaliMenu are needed for the friend menus; /friend prints its help instead")
        }

        restartIntegrations()

        lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
            FriendCommand(this).register(event.registrar())
        }
        pm.registerEvents(PlayerListener(this), this)
        debug("Enabled: chat={0}, menus={1}, redis={2}, webhooks={3}", chat != null, menu != null, redis != null, webhooks != null)
        // The handler plugin has enabled by now (build.gradle.kts loads this after it); the download is off the main thread.
        if (config.data.packs.handler != MainConfig.Packs.Handler.NONE) scope.launch { installPacks() }
    }

    /**
     * Installs the packs that `packs` in the configuration asks for into the plugin that serves them, and tells the
     * console and [sender] how it went. Does nothing, but say so to [sender], when no handler is set.
     */
    override suspend fun installPacks(sender: CommandSender?) {
        val packs = config.data.packs
        val msg = messages.commands.pack
        val logToConsole = sender !is ConsoleCommandSender
        fun pass(text: String) { if (logToConsole) logger pass text; sender?.pass(text) }
        fun warn(text: String) { if (logToConsole) logger warn text; sender?.warn(text) }
        fun fail(text: String) { if (logToConsole) logger fail text; sender?.fail(text) }

        val handler = packs.handler
        if (handler.folder == null) {
            sender?.info(msg.disabled)
            return
        }
        if (!packs.url.startsWith("https://")) return fail(msg.badUrl(filler, packs.url))
        if (server.pluginManager.getPlugin(handler.folder) == null) return warn(msg.notInstalled(filler, handler.folder))

        val installer = PackInstaller(HttpDownloader(), server.pluginsFolder.toPath(), dataPath.resolve("packs"))
        val reload = if (handler == MainConfig.Packs.Handler.NEXO) "Nexo (/nexo reload)" else "ItemsAdder (/iazip)"
        for (result in installer.install(handler, packs.url, packs.install)) {
            when (result.status) {
                PackInstaller.Status.INSTALLED -> pass(msg.installed(filler, result.pack, result.detail, reload))
                PackInstaller.Status.CURRENT -> sender?.info(msg.current(filler, result.pack))
                PackInstaller.Status.FAILED -> fail(msg.failed(filler, result.pack, result.detail))
            }
            debug("Pack {0}: {1} ({2})", result.pack, result.status, result.detail)
        }
    }

    private fun enableMenus() {
        val hook = MenuHook(this)
        menu = hook
        if (config.data.gui.writeMenus) {
            val written = hook.writeMenus()
            if (written.isNotEmpty()) {
                logger.info("Wrote ${written.size} missing friend menu(s) (${config.data.menuStyle().name.lowercase()} style) into plugins/XaliFriends/menus; /xmenu reload reads them if XaliMenu has already started")
            }
        }
        val namespace = hook.registerMenus()
        for (left in hook.leftovers()) {
            val file = "plugins/XaliMenu/menus/${left.file}.conf"
            val shipped = "$namespace:${left.menu}"
            logger.warning(
                if (left.menu == "friends" && config.data.gui.menu == left.file) {
                    "$file was written by an earlier XaliFriends, and gui.menu in the config still names it, so it is what opens. Set gui.menu to \"$shipped\" and delete the file to use the menu XaliFriends ships" +
                        if (left.oldDefault) " (it is an old default that XaliMenu cannot draw: layout and legend became matrix)." else "."
                } else {
                    "$file was written by an earlier XaliFriends and is not used any more: the menu opened is $shipped. " +
                        if (left.oldDefault) "It is an old default that XaliMenu cannot draw (layout and legend became matrix): delete it." else "Delete it" + (if (left.menu == "friends") ", or keep it as your own menu and set gui.menu to \"${left.file}\"." else ".")
                },
            )
        }
    }

    override fun onDisable() {
        if (server.pluginManager.isPluginEnabled("XaliStaff")) StaffHook.clear(this)
        expansion?.unregister()
        link?.stop()
        redis?.close()
        redis = null
        webhooks?.close()
        webhooks = null
        incomingWebhook?.close()
        incomingWebhook = null
        server.servicesManager.unregisterAll(this)
        if (::scope.isInitialized) {
            scope.cancel("XaliFriends is disabling")
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                    scope.coroutineContext[kotlinx.coroutines.Job]?.cancelAndJoin()
                }
            }
        }
        DatabaseManager.close()
    }

    override fun reload() = loadConfiguration(backupBroken = false)

    private fun loadConfiguration(backupBroken: Boolean) {
        val loadedConfig = YamlFile(dataPath.resolve("config.yml"), MainConfig.serializer(), ::MainConfig, MainConfig.YAML)
        if (backupBroken) {
            loadedConfig.loadOrBackup { backup, err ->
                logger.warning(
                    "config.yml could not be loaded (${err.message}); backed it up to ${backup.fileName} and wrote the default configuration.",
                )
            }
        } else {
            loadedConfig.load()
        }
        val loadedMessages = loadLanguageFile(loadedConfig.data.language, backupBroken)
        config = loadedConfig
        messageConfig = loadedMessages
        debugger =
            if (config.data.debug) { message: String, args: Array<out Any?> -> logger.info(message.formatArgs(*args)) }
            else { message: String, args: Array<out Any?> -> }
        debug("Reloaded: language={0}, database={1}, sync-messages={2}, redis={3}", config.data.language, config.data.database.type, config.data.proxy.syncMessages, config.data.redis.enable)
        hasVelocitySecret = if (config.data.proxy.enabled) {
            forwardingSecret { debug("Could not read the Velocity secret from paper-global.yml: {0}", it) }.isNotEmpty()
        } else false
        syncedMessages = loadCachedProxyMessages(backupBroken)
        if (::service.isInitialized) restartIntegrations()
    }

    private fun restartIntegrations() {
        if (config.data.proxy.enabled && hasVelocitySecret) {
            if (link == null) {
                val secret = forwardingSecret { debug("Could not read the Velocity secret from paper-global.yml: {0}", it) }
                if (secret.isNotEmpty()) {
                    link = ProxyLink(this, secret).also { it.start() }
                    logger.info("Velocity forwarding enabled on reload: proxy relay started")
                }
            }
        } else if (link != null) {
            link?.stop()
            link = null
            logger.info("Proxy relay stopped on reload")
        }

        redis?.close()
        redis = null
        if (config.data.redis.enable) {
            redis = RedisSync(
                config = config.data.redis,
                log = object : RedisLog {
                    override fun info(message: String) = logger.info(message)
                    override fun warn(message: String, error: Throwable?) =
                        if (error != null) logger.fail(message, error) else logger.warning(message)
                    override fun debug(message: String) = Companion.debug(message)
                },
                onEvent = { event -> handleRedisEvent(event) },
                onLocale = { language, yaml ->
                    if (config.data.proxy.syncMessages && language.equals(config.data.language, ignoreCase = true)) {
                        applySyncedMessages(language, yaml, source = "redis", sourceLabel = "Redis")
                    }
                },
            ).also { sync ->
                sync.start()
                if (config.data.proxy.syncMessages) {
                    val activeLanguage = config.data.language
                    val localeFile = MessageConfig.resolveFile(dataPath.resolve("language"), activeLanguage)
                    scope.launch(Dispatchers.IO) {
                        if (localeFile.exists()) {
                            val yaml = runCatching { localeFile.readText(Charsets.UTF_8) }.getOrNull() ?: return@launch
                            val age = runCatching {
                                (System.currentTimeMillis() - Files.getLastModifiedTime(localeFile).toMillis()).coerceAtLeast(0L)
                            }.getOrDefault(0L)
                            sync.publishLocale(activeLanguage, yaml, age)
                        }
                    }
                }
            }
        }

        webhooks?.close()
        webhooks = if (config.data.webhooks.outgoing.enabled) {
            WebhookDispatcher(config.data.webhooks.outgoing, scope, logger).also { it.start() }
        } else null

        incomingWebhook?.close()
        incomingWebhook = if (config.data.webhooks.incoming.enabled) {
            IncomingWebhookServer(config.data.webhooks.incoming, incomingWebhookHandler(), logger).also { it.start() }
        } else null

        syncMenus()
        for (online in server.onlinePlayers) {
            runOwned(online) {
                if (!online.isOnline) return@runOwned
                val stored = cache.get(online.uniqueId)?.settings ?: return@runOwned
                val allowed = service.allowedToggles(online)
                if (service.effectiveSettings(stored, allowed) != stored) {
                    service.scheduleLockedSync(online, allowed)
                }
            }
        }
    }

    /** Connects or refreshes XaliMenu on reload without re-registering extensions if already hooked. */
    private fun syncMenus() {
        val gui = config.data.gui
        if (!gui.enabled) {
            if (menu != null) logger.info("gui.enabled is off: /friend prints help instead. XaliMenu keeps the registered menus until the server restarts.")
            return
        }
        val existing = menu
        if (existing != null) {
            if (gui.writeMenus) {
                val written = existing.writeMenus()
                if (written.isNotEmpty()) {
                    logger.info("Wrote ${written.size} missing friend menu(s) into plugins/XaliFriends/menus")
                    runTask { existing.registerMenus() }
                }
            }
            return
        }
        val pm = server.pluginManager
        if (pm.isPluginEnabled("PlaceholderAPI") && pm.isPluginEnabled("XaliMenu")) {
            runTask {
                if (menu == null && config.data.gui.enabled) enableMenus()
            }
        }
    }

    private fun handleRedisEvent(event: RedisFriendEvent) {
        scope.launch(Dispatchers.IO) {
            val actorUuid = event.actorUuid.toUuidOrNull()
            val targetUuid = event.targetUuid.toUuidOrNull()
            if (actorUuid != null && cache.get(actorUuid) != null) cache.load(actorUuid)
            if (targetUuid != null) {
                val notifyKind = RedisFriendEvent.notifyKind(event.kind)
                if (notifyKind != null) {
                    // When Velocity ProxyLink is active, ProxyLink.Notify already reloads the target's cache and delivers the notification.
                    if (link == null) service.receive(notifyKind, targetUuid, event.actorName, actorUuid)
                } else if (cache.get(targetUuid) != null) {
                    cache.load(targetUuid)
                }
            }
        }
    }

    private fun incomingWebhookHandler(): IncomingWebhookHandler = object : IncomingWebhookHandler {
        override suspend fun profile(player: String): String? {
            val profile = PlayerRepository.find(player) ?: return null
            val friendCount = FriendRepository.friendCount(profile.uuid)
            val requestCount = FriendRepository.requests(profile.uuid, requestCutoff()).size
            return json.encodeToString(
                WebhookProfileResponse.serializer(),
                WebhookProfileResponse(
                    ok = true,
                    uuid = profile.uuid.toString(),
                    name = profile.name,
                    status = profile.status.orEmpty(),
                    friends = friendCount,
                    requests = requestCount,
                    invites = profile.settings.invites,
                    notifications = profile.settings.notifications,
                    messages = profile.settings.messages.stateName,
                    showLastSeen = profile.settings.showLastSeen,
                    jump = profile.settings.jump,
                    showServer = profile.settings.showServer,
                    alert = profile.settings.alert,
                ),
            )
        }

        override suspend fun action(request: IncomingActionRequest): IncomingActionResponse =
            when (request.action.lowercase()) {
                "reload" -> {
                    try {
                        onGlobalThread { reload() }
                        IncomingActionResponse(true, "Reloaded")
                    } catch (e: Exception) {
                        logger.fail("Incoming webhook reload failed", e)
                        IncomingActionResponse(false, "Reload failed: ${e.message ?: e::class.simpleName}")
                    }
                }
                "add" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val target = PlayerRepository.find(request.target) ?: return IncomingActionResponse(false, "Unknown target")
                    if (actor.uuid == target.uuid) return IncomingActionResponse(false, "Cannot add self")
                    val cutoff = requestCutoff()
                    if (FriendRepository.areFriends(actor.uuid, target.uuid)) return IncomingActionResponse(false, "Already friends")
                    if (FriendRepository.hasRequest(actor.uuid, target.uuid, cutoff)) return IncomingActionResponse(false, "Target already requested actor")
                    if (FriendRepository.hasRequest(target.uuid, actor.uuid, cutoff)) return IncomingActionResponse(false, "Already requested")
                    if (!target.settings.invites) return IncomingActionResponse(false, "Target has invites disabled")
                    val limitCfg = config.data.friends.limit
                    if (limitCfg.enabled) {
                        val onlineActor = server.getPlayer(actor.uuid)
                        val limit = if (onlineActor != null) service.limitOf(onlineActor) else limitCfg.groups[limitCfg.defaultGroup]
                        if (limit != null && FriendRepository.friendCount(actor.uuid) >= limit) {
                            return IncomingActionResponse(false, "Actor at friend limit ($limit)")
                        }
                    }
                    FriendRepository.addRequest(actor.uuid, target.uuid)
                    if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                    if (cache.get(target.uuid) != null) cache.load(target.uuid)
                    notifyTarget(Notify.Kind.REQUESTED, target.uuid, actor.uuid, actor.name)
                    redis?.publish(RedisFriendEvent.REQUESTED, actor.uuid, actor.name, target.uuid)
                    webhooks?.emit("request_sent", actor.uuid.toString(), actor.name, target.uuid.toString(), target.name)
                    IncomingActionResponse(true, "Request added")
                }
                "accept" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val target = PlayerRepository.find(request.target) ?: return IncomingActionResponse(false, "Unknown target")
                    if (!FriendRepository.hasRequest(actor.uuid, target.uuid, requestCutoff())) {
                        return IncomingActionResponse(false, "No pending request")
                    }
                    val limitCfg = config.data.friends.limit
                    if (limitCfg.enabled) {
                        val onlineActor = server.getPlayer(actor.uuid)
                        val limit = if (onlineActor != null) service.limitOf(onlineActor) else limitCfg.groups[limitCfg.defaultGroup]
                        if (limit != null && FriendRepository.friendCount(actor.uuid) >= limit) {
                            return IncomingActionResponse(false, "Actor at friend limit ($limit)")
                        }
                    }
                    val ok = FriendRepository.accept(actor.uuid, target.uuid)
                    if (ok) {
                        if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                        if (cache.get(target.uuid) != null) cache.load(target.uuid)
                        notifyTarget(Notify.Kind.ACCEPTED, target.uuid, actor.uuid, actor.name)
                        redis?.publish(RedisFriendEvent.ACCEPTED, actor.uuid, actor.name, target.uuid)
                        webhooks?.emit("request_accepted", actor.uuid.toString(), actor.name, target.uuid.toString(), target.name)
                    }
                    IncomingActionResponse(ok, if (ok) "Accepted" else "No pending request")
                }
                "deny" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val target = PlayerRepository.find(request.target) ?: return IncomingActionResponse(false, "Unknown target")
                    val ok = FriendRepository.deny(actor.uuid, target.uuid)
                    if (ok) {
                        if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                        notifyTarget(Notify.Kind.DENIED, target.uuid, actor.uuid, actor.name)
                        redis?.publish(RedisFriendEvent.DENIED, actor.uuid, actor.name, target.uuid)
                        webhooks?.emit("request_denied", actor.uuid.toString(), actor.name, target.uuid.toString(), target.name)
                    }
                    IncomingActionResponse(ok, if (ok) "Denied" else "No pending request")
                }
                "remove" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val target = PlayerRepository.find(request.target) ?: return IncomingActionResponse(false, "Unknown target")
                    val ok = FriendRepository.remove(actor.uuid, target.uuid)
                    if (ok) {
                        if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                        if (cache.get(target.uuid) != null) cache.load(target.uuid)
                        notifyTarget(Notify.Kind.REMOVED, target.uuid, actor.uuid, actor.name)
                        redis?.publish(RedisFriendEvent.REMOVED, actor.uuid, actor.name, target.uuid)
                        webhooks?.emit("friend_removed", actor.uuid.toString(), actor.name, target.uuid.toString(), target.name)
                    }
                    IncomingActionResponse(ok, if (ok) "Removed" else "Not friends")
                }
                "status" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val text = request.value.trim()
                    if (text.length > FriendService.MAX_STATUS) return IncomingActionResponse(false, "Status too long")
                    if (text.any { it.isISOControl() }) return IncomingActionResponse(false, "Status contains control characters")
                    PlayerRepository.setStatus(actor.uuid, text)
                    if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                    redis?.publish(RedisFriendEvent.PROFILE_UPDATED, actor.uuid, actor.name)
                    webhooks?.emit("status_changed", actor.uuid.toString(), actor.name, detail = text)
                    IncomingActionResponse(true, "Status updated")
                }
                "toggle" -> {
                    val actor = PlayerRepository.find(request.actor) ?: return IncomingActionResponse(false, "Unknown actor")
                    val key = SettingKey.of(request.setting) ?: return IncomingActionResponse(false, "Unknown setting")
                    val updated = if (request.value.isBlank()) {
                        actor.settings.toggled(key)
                    } else {
                        actor.settings.withValue(key, request.value)
                            ?: return IncomingActionResponse(false, "Invalid value for ${key.key}")
                    }
                    PlayerRepository.saveSetting(actor.uuid, key, updated)
                    if (cache.get(actor.uuid) != null) cache.load(actor.uuid)
                    redis?.publish(RedisFriendEvent.PROFILE_UPDATED, actor.uuid, actor.name)
                    webhooks?.emit("setting_toggled", actor.uuid.toString(), actor.name, detail = "${key.key}=${updated.stateOf(key)}")
                    IncomingActionResponse(true, "${key.key}=${updated.stateOf(key)}")
                }
                else -> IncomingActionResponse(false, "Unknown action '${request.action}'")
            }
    }

    private suspend fun notifyTarget(kind: Notify.Kind, target: UUID, from: UUID, fromName: String) {
        if (server.getPlayer(target) != null) {
            service.receive(kind, target, fromName, from)
        } else {
            link?.takeIf { it.isOnline(target) }?.notify(kind, target, from, fromName)
        }
    }

    /**
     * Applies locale YAML pushed by the Velocity proxy when `proxy.sync-messages` is enabled, and caches it in
     * `proxy-messages.yml` so restarts keep the synced messages before the first player connects.
     */
    fun applyProxyMessages(language: String, yaml: String) {
        if (!config.data.proxy.enabled || !config.data.proxy.syncMessages) return
        applySyncedMessages(language, yaml, source = "proxy", sourceLabel = "Velocity proxy")
    }

    private fun applySyncedMessages(language: String, yaml: String, source: String, sourceLabel: String) {
        val parsed = try {
            MessageConfig.decode(yaml)
        } catch (e: Exception) {
            logger.warning("Ignored invalid messages pushed by $sourceLabel ($language): ${e.message}")
            return
        }
        val previous = syncedMessages
        syncedMessages = parsed
        val tagged = "# xalifriends-sync: source=$source language=${language.trim()}\n$yaml"
        val changed = writeProxyMessagesCache(tagged)
        if (changed || previous == null) {
            logger.info("Synced language messages from $sourceLabel ($language)")
        } else {
            debug("Synced language messages from $sourceLabel ($language) are already up to date")
        }
    }

    private fun loadLanguageFile(language: String, backupBroken: Boolean): YamlFile<MessageConfig> {
        val file = MessageConfig.resolveFile(dataPath.resolve("language"), language) {
            logger.warning("Invalid language '$it' in config.yml; falling back to '${MessageConfig.DEFAULT_LANGUAGE}'.")
        }
        val yamlFile = YamlFile(file, MessageConfig.serializer(), ::MessageConfig, MessageConfig.YAML)
        if (backupBroken) {
            yamlFile.loadOrBackup { backup, err ->
                logger.warning(
                    "Language file ${file.fileName} could not be loaded (${err.message}); backed it up to ${backup.fileName} and wrote the default language file.",
                )
            }
        } else {
            yamlFile.load()
        }
        return yamlFile
    }

    private fun loadCachedProxyMessages(backupBroken: Boolean = false): MessageConfig? {
        val proxyEligible = config.data.proxy.enabled && config.data.proxy.syncMessages && hasVelocitySecret
        val redisEligible = config.data.redis.enable && config.data.proxy.syncMessages
        if (!proxyEligible && !redisEligible) return null
        val file = proxyMessagesFile
        if (!file.exists()) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            val firstLine = raw.lineSequence().firstOrNull().orEmpty()
            val match = SYNC_HEADER.matchEntire(firstLine)
            if (match != null) {
                val cachedSource = match.groupValues[1]
                val cachedLanguage = match.groupValues[2]
                val sourceAllowed = when (cachedSource) {
                    "proxy" -> proxyEligible
                    "redis" -> redisEligible
                    else -> false
                }
                if (!sourceAllowed) return null
                // For Redis-synced caches, only restore when the configured language still matches; Velocity proxy is the network master.
                if (cachedSource == "redis" && !cachedLanguage.equals(config.data.language, ignoreCase = true)) return null
            } else if (!proxyEligible) {
                return null
            }
            MessageConfig.decode(raw)
        } catch (e: Exception) {
            if (backupBroken && YamlFile.isBrokenConfigError(e) && file.exists()) {
                val backup = runCatching { YamlFile.backup(file) }.getOrNull()
                val note = if (backup != null) " (backed up to ${backup.fileName})" else ""
                logger.warning("Cached proxy-messages.yml could not be loaded$note; falling back to local language file: ${e.message}")
            } else {
                logger.warning("Could not read cached proxy-messages.yml; falling back to local language file: ${e.message}")
            }
            null
        }
    }

    @Synchronized
    private fun writeProxyMessagesCache(yaml: String): Boolean {
        val file = proxyMessagesFile
        if (file.exists() && runCatching { file.readText(Charsets.UTF_8) == yaml }.getOrDefault(false)) return false
        val staged = dataPath.resolve("proxy-messages.yml.tmp")
        try {
            dataPath.createDirectories()
            staged.writeText(yaml, Charsets.UTF_8)
            staged.moveTo(file, overwrite = true)
            return true
        } catch (e: Exception) {
            logger.warning("Could not cache proxy-messages.yml: ${e.message}")
            return false
        } finally {
            staged.deleteIfExists()
        }
    }

    /** Requests sent before this (milliseconds since the epoch) are gone; null when they never expire. */
    override fun requestCutoff(): Long? {
        val minutes = config.data.friends.requestExpiry
        return if (minutes > 0) System.currentTimeMillis() - minutes * 60_000L else null
    }

    override fun runGlobal(block: () -> Unit) {
        runTask { block() }
    }

    override fun runOwned(sender: CommandSender, block: () -> Unit) {
        sender.utilRunOwned(this) { block() }
    }

    @Serializable
    private data class WebhookProfileResponse(
        val ok: Boolean,
        val uuid: String,
        val name: String,
        val status: String,
        val friends: Int,
        val requests: Int,
        val invites: Boolean,
        val notifications: Boolean,
        val messages: String,
        val showLastSeen: Boolean,
        val jump: Boolean,
        val showServer: Boolean,
        val alert: Boolean,
    )

    companion object {
        private val SYNC_HEADER = Regex("""^#\s*xalifriends-sync:\s*source=(\S+)\s+language=(\S+)\s*$""")
        private var debugger = { message: String, args: Array<out Any?> -> }
        fun debug(message: String, vararg args: Any?) = debugger(message, args)
    }
}
