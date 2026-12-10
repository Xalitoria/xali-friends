package mc.xalitoria.friends.paper.command

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.bukkit.CommandResult
import com.xalitoria.util.bukkit.hasAnyPermission
import com.xalitoria.util.bukkit.suggestMatching
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.LocalizedPlaceholders
import com.xalitoria.util.message.Placeholderable
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.message.verbatim
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.RequestEntry
import mc.xalitoria.friends.paper.external.DefaultMenus
import mc.xalitoria.friends.paper.external.ShippedMenus
import mc.xalitoria.friends.paper.service.FriendService
import org.bukkit.command.CommandSender
import org.bukkit.command.PluginIdentifiableCommand
import org.bukkit.entity.Player

/**
 * `/xalifriends`, also `/friends`, `/friend`, `/f`: opens the friend menu, provides every friend subcommand, and
 * holds the permission-gated `admin` subcommands (`reload`, `pack update`, `menus reset`).
 */
class FriendCommand(private val plugin: FriendsRuntime) {
    private val cmdMsg get() = plugin.messages.commands
    private val msg get() = plugin.messages.friend

    fun register(registrar: Commands) {
        claim(listOf(LABEL) + ALIASES)
        val registered = registrar.register(builder().build(), DESCRIPTION, ALIASES)
        val lost = (listOf(LABEL) + ALIASES).filter { it !in registered }
        if (lost.isNotEmpty()) plugin.log.warning(
            "/${lost.joinToString(", /")} could not be registered for /$LABEL: another command already uses ${if (lost.size == 1) "it" else "them"}. " +
                "It is still reachable as /xalifriends:$LABEL."
        )
    }

    /** Frees [labels] held by another plugin so XaliFriends owns `/friend`, `/friends`, and `/f`. */
    private fun claim(labels: List<String>) {
        val known = plugin.bukkitServer.commandMap.knownCommands
        val taken = labels.mapNotNull { label ->
            val holder = known.remove(label) ?: return@mapNotNull null
            label.takeIf { (holder as? PluginIdentifiableCommand)?.plugin.let { it != null && it != plugin } }
        }
        if (taken.isNotEmpty()) plugin.log.info("/${taken.joinToString(", /")} now run XaliFriends' /$LABEL instead of another plugin's command.")
    }

    private fun invokedLabel(ctx: CommandContext<CommandSourceStack>): String {
        val raw = ctx.input.trimStart().removePrefix("/").substringBefore(' ').substringAfter(':')
        return if (raw.isBlank() || raw.equals(LABEL, ignoreCase = true)) "friend" else raw
    }

    fun builder(): LiteralArgumentBuilder<CommandSourceStack> = Commands
        .literal(LABEL)
        .requires { it.sender.hasAnyPermission(Permissions.FRIEND, Permissions.RELOAD, Permissions.PACK) }
        .executes { ctx ->
            val sender = ctx.source.sender
            val label = invokedLabel(ctx)
            if (sender !is Player) {
                cmdMsg.help(plugin.filler, label, admin = hasAdmin(sender)).takeIf { it.isNotBlank() }?.let { sender send it }
                CommandResult.PASS()
            } else run(ctx) { player -> openMenu(player, label) }
        }
        .then(Commands.literal("help").executes { ctx ->
            val sender = ctx.source.sender
            cmdMsg.help(plugin.filler, invokedLabel(ctx), admin = hasAdmin(sender)).takeIf { it.isNotBlank() }?.let { sender send it }
            CommandResult.PASS()
        })
        .then(Commands.literal("menu")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> val label = invokedLabel(ctx); run(ctx) { player -> openMenu(player, label) } }
        )
        .then(withPlayer("add", online = true) { player, name -> plugin.service.add(player, name) })
        .then(withPlayer("remove", friends = true) { player, name -> plugin.service.remove(player, name) })
        .then(favoriteCommand())
        .then(
            withPlayer("jump", friends = true) { player, name -> plugin.service.jump(player, name) }
                .requires { it.sender.hasPermission(Permissions.FRIEND) && it.sender.hasPermission(Permissions.JUMP) },
        )
        .then(withPlayer("accept", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = true) else plugin.service.accept(player, name)
        })
        .then(withPlayer("deny", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = false) else plugin.service.deny(player, name)
        })
        .then(paged("list") { player, page, label -> list(player, page, label) })
        .then(paged("requests") { player, page, label -> requests(player, page, label) })
        .then(Commands.literal("status")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> run(ctx) { player -> statusHint(player) } }
            .then(Commands.argument("text", StringArgumentType.greedyString()).executes { ctx ->
                val text = StringArgumentType.getString(ctx, "text")
                run(ctx) { player -> plugin.service.status(player, text) }
            })
        )
        .then(Commands.literal("removestatus")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> run(ctx) { player -> plugin.service.status(player, "") } }
        )
        .then(toggleCommand())
        .then(admin())

    /** `/friend favorite <friend> [true|false]`: toggles favorite when omitted, or sets it explicitly. */
    private fun favoriteCommand(): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal("favorite")
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .then(
            playerArgument(friends = true)
                .executes { ctx ->
                    val name = StringArgumentType.getString(ctx, "player")
                    run(ctx) { player -> plugin.service.favorite(player, name) }
                }
                .then(
                    Commands.argument("state", StringArgumentType.word())
                        .suggests { _, builder -> builder.suggestMatching(SettingKey.BOOLEAN_SUGGESTIONS) }
                        .executes { ctx ->
                            val player = guard(ctx) ?: return@executes CommandResult.PASS()
                            val name = StringArgumentType.getString(ctx, "player")
                            val raw = StringArgumentType.getString(ctx, "state")
                            val parsed = SettingKey.parseBoolean(raw)
                            if (parsed == null) {
                                player fail cmdMsg.invalidValue(plugin.filler, raw, "favorite", SettingKey.BOOLEAN_SUGGESTIONS.joinToString("|"))
                                CommandResult.PASS()
                            } else run(ctx) { actor -> plugin.service.favorite(actor, name, parsed) }
                        },
                ),
        )

    /** `/friend toggle [setting] [value]`: shows usage with no args, flips/cycles with a setting, or sets an explicit value. */
    private fun toggleCommand(): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal("toggle")
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .executes { ctx ->
            val sender = guard(ctx) ?: return@executes CommandResult.PASS()
            cmdMsg.toggleUsage(plugin.filler, invokedLabel(ctx)).takeIf { it.isNotBlank() }?.let { sender info it }
            CommandResult.PASS()
        }
        .then(
            Commands.argument("setting", StringArgumentType.word())
                .suggests { ctx, builder ->
                    val player = ctx.source.sender as? Player
                    val allowed = if (player != null) {
                        SettingKey.entries.filter { plugin.service.canToggle(player, it) }.map { it.key }
                    } else SettingKey.canonicalNames()
                    builder.suggestMatching(allowed)
                }
                .executes { ctx ->
                    val player = guard(ctx) ?: return@executes CommandResult.PASS()
                    val name = StringArgumentType.getString(ctx, "setting")
                    val key = SettingKey.of(name)
                    if (key == null) {
                        player fail cmdMsg.unknownSetting(plugin.filler, name)
                        CommandResult.PASS()
                    } else run(ctx) { actor -> plugin.service.toggle(actor, key) }
                }
                .then(
                    Commands.argument("value", StringArgumentType.word())
                        .suggests { ctx, builder ->
                            val player = ctx.source.sender as? Player
                            val setting = runCatching { StringArgumentType.getString(ctx, "setting") }.getOrNull()?.let(SettingKey::of)
                            val suggestions = if (setting != null && (player == null || plugin.service.canToggle(player, setting))) {
                                setting.suggestedValues()
                            } else emptyList()
                            builder.suggestMatching(suggestions)
                        }
                        .executes { ctx ->
                            val player = guard(ctx) ?: return@executes CommandResult.PASS()
                            val name = StringArgumentType.getString(ctx, "setting")
                            val rawValue = StringArgumentType.getString(ctx, "value")
                            val key = SettingKey.of(name)
                            if (key == null) {
                                player fail cmdMsg.unknownSetting(plugin.filler, name)
                                CommandResult.PASS()
                            } else run(ctx) { actor -> plugin.service.toggle(actor, key, rawValue) }
                        },
                ),
        )

    private fun admin(): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal("admin")
        .requires { hasAdmin(it.sender) }
        .executes { ctx ->
            ctx.source.sender send cmdMsg.help(plugin.filler, "friend", admin = true)
            CommandResult.PASS()
        }
        .then(Commands.literal("reload")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .executes { ctx ->
                runAdmin(ctx.source.sender, Permissions.RELOAD, "reload") { sender ->
                    debug("{0} reloaded the configuration", sender.name)
                    try {
                        plugin.reload()
                        sender pass cmdMsg.reload.pass
                    } catch (e: Exception) {
                        plugin.log.fail("Failed to reload XaliFriends configuration", e)
                        sender fail cmdMsg.reload.fail(plugin.filler, e.message.orEmpty())
                    }
                }
            }
        )
        .then(Commands.literal("pack")
            .requires { it.sender.hasPermission(Permissions.PACK) }
            .then(Commands.literal("update").executes { ctx ->
                runAdmin(ctx.source.sender, Permissions.PACK, "pack update") { sender ->
                    debug("{0} updates the packs", sender.name)
                    // Downloads and unpacks, so not on a region thread.
                    plugin.scope.launch { plugin.installPacks(sender) }
                }
            })
        )
        .then(Commands.literal("menus")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .then(Commands.literal("reset")
                .executes { ctx -> resetMenus(ctx.source.sender, null, null) }
                .then(Commands.argument("style", StringArgumentType.word())
                    .suggests { _, builder -> builder.suggestMatching(STYLES + ShippedMenus.NAMES) }
                    .executes { ctx -> resetMenus(ctx.source.sender, StringArgumentType.getString(ctx, "style"), null) }
                    .then(Commands.argument("menu", StringArgumentType.word())
                        .suggests { _, builder -> builder.suggestMatching(ShippedMenus.NAMES) }
                        .executes { ctx -> resetMenus(ctx.source.sender, StringArgumentType.getString(ctx, "style"), StringArgumentType.getString(ctx, "menu")) }
                    )
                )
            )
        )

    private fun hasAdmin(sender: CommandSender): Boolean =
        sender.hasAnyPermission(Permissions.RELOAD, Permissions.PACK)

    private fun runAdmin(sender: CommandSender, permission: String, subcommand: String, block: (CommandSender) -> Unit): Int {
        if (!sender.hasPermission(permission)) {
            debug("/xalifriends admin {0} denied for {1}: missing {2}", subcommand, sender.name, permission)
            sender fail cmdMsg.noPermission
            return CommandResult.PASS()
        }
        block(sender)
        return CommandResult.PASS()
    }

    /**
     * Puts shipped menus back over what is in the plugin's folder: every one, or [menu]. [first] is the style to write them in, or, with no [menu]
     * after it, a menu's name, which is then written in the configured style.
     */
    internal fun resetMenus(sender: CommandSender, first: String?, menu: String?): Int =
        runAdmin(sender, Permissions.RELOAD, "menus reset") {
            val hook = plugin.menu
            if (hook == null) {
                sender fail cmdMsg.menus.unavailable
                return@runAdmin
            }
            val onlyMenu = menu == null && first != null && first.lowercase() !in STYLES
            val styleName = if (onlyMenu) null else first?.lowercase()
            val name = (if (onlyMenu) first else menu)?.let { ShippedMenus.current(it.lowercase()) }
            val style = when (styleName) {
                null, "auto" -> plugin.config.data.menuStyle()
                "vanilla" -> MainConfig.Gui.Style.VANILLA
                "nexo" -> MainConfig.Gui.Style.NEXO
                else -> {
                    sender fail cmdMsg.menus.badStyle(plugin.filler, styleName)
                    return@runAdmin
                }
            }
            if (name != null && name !in DefaultMenus.all(style)) {
                sender fail cmdMsg.menus.unknown(plugin.filler, name, DefaultMenus.all(style).keys.joinToString())
                return@runAdmin
            }
            val written = hook.resetMenus(style, name)
            // Registering the folder again is what has XaliMenu read it, which it does on the global thread. With nothing written
            // too: what XaliMenu has loaded may be older than the files.
            plugin.runGlobal {
                hook.registerMenus()
                plugin.runOwned(sender) {
                    if (written.isEmpty()) sender info cmdMsg.menus.current
                    else sender pass cmdMsg.menus.written(plugin.filler, written.joinToString(), style.name.lowercase())
                }
            }
        }

    /** Opens the menu when there is one, and prints the help otherwise. */
    internal suspend fun openMenu(player: Player, label: String = "friend") {
        plugin.cache.load(player.uniqueId)
        val menu = plugin.menu
        if (plugin.config.data.gui.enabled && menu != null && menu.hasMenu()) menu.open(player)
        else if (plugin.config.data.gui.enabled) player fail msg.noMenu
        else cmdMsg.help(plugin.filler, label, admin = hasAdmin(player)).takeIf { it.isNotBlank() }?.let { player send it }
    }

    internal fun statusHint(player: Player) {
        msg.statusHint(plugin.filler, FriendService.MAX_STATUS).takeIf { it.isNotBlank() }?.let { player info it }
    }

    internal suspend fun list(player: Player, page: Int, label: String = "friend") {
        val snapshot = plugin.cache.get(player.uniqueId) ?: plugin.cache.load(player.uniqueId) ?: return
        if (snapshot.friends.isEmpty()) {
            msg.noFriends.takeIf { it.isNotBlank() }?.let { player info it }
            return
        }
        plugin.runOwned(player) {
            val rows = plugin.listings.friends(player, snapshot).map { FriendRow(it, player, plugin) }
            val pager = plugin.listings.pagerOf(rows, page, plugin.config.data.friends.perPage)
            msg.list.setPlaceholders(pager).trimEnd('\n', '\r').takeIf { it.isNotBlank() }?.let { player send it }
            if (pager.totalPages > 1) {
                msg.pageFooter(plugin.filler, PageMeta.of(pager), "$label list").takeIf { it.isNotBlank() }?.let { player send it }
            }
        }
    }

    internal suspend fun requests(player: Player, page: Int, label: String = "friend") {
        val snapshot = plugin.cache.load(player.uniqueId) ?: return
        if (snapshot.requests.isEmpty()) {
            msg.noRequests.takeIf { it.isNotBlank() }?.let { player info it }
            return
        }
        val rows = plugin.listings.requests(snapshot).map { RequestRow(it, plugin) }
        val pager = plugin.listings.pagerOf(rows, page, plugin.config.data.friends.perPage)
        msg.requests.setPlaceholders(pager).trimEnd('\n', '\r').takeIf { it.isNotBlank() }?.let { player send it }
        if (pager.totalPages > 1) {
            msg.pageFooter(plugin.filler, PageMeta.of(pager), "$label requests").takeIf { it.isNotBlank() }?.let { player send it }
        }
    }

    /** Lazy [Placeholderable] row evaluated only for entries on the active [com.xalitoria.util.message.Pager] page. */
    private class FriendRow(
        private val entry: FriendEntry,
        private val viewer: Player,
        private val plugin: FriendsRuntime,
    ) : Placeholderable {
        override fun setPlaceholders(message: String, prefix: String): String {
            val words = plugin.messages.words
            val marker = if (entry.favorite) words.favoriteMarker else words.plainMarker
            val name = entry.profile.name.verbatim()
            val online = plugin.presentation.isOnline(viewer, entry.profile)
            val detail = if (online) plugin.presentation.online(entry.profile, viewer) else plugin.presentation.lastSeen(entry.profile)
            return LocalizedPlaceholders()
                .with("marker" to marker, "name" to name, "detail" to detail)
                .fill(message, prefix)
        }
    }

    private class RequestRow(
        private val request: RequestEntry,
        private val plugin: FriendsRuntime,
    ) : Placeholderable {
        override fun setPlaceholders(message: String, prefix: String): String {
            val name = request.profile.name.verbatim()
            val date = plugin.presentation.date(request.date)
            return LocalizedPlaceholders()
                .with("name" to name, "date" to date)
                .fill(message, prefix)
        }
    }

    private fun paged(label: String, action: suspend (Player, Int, String) -> Unit): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(label)
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> val root = invokedLabel(ctx); run(ctx) { player -> action(player, 1, root) } }
            .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes { ctx ->
                val page = IntegerArgumentType.getInteger(ctx, "page")
                val root = invokedLabel(ctx)
                run(ctx) { player -> action(player, page, root) }
            })

    /** `/friend <label> <player>`; the suggestions are the online players (vanish-filtered), the player's friends, or those who asked them. */
    private fun withPlayer(
        label: String,
        online: Boolean = false,
        friends: Boolean = false,
        requests: Boolean = false,
        action: suspend (Player, String) -> Unit,
    ): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal(label)
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .then(
            playerArgument(online = online, friends = friends, requests = requests)
                .executes { ctx ->
                    val name = StringArgumentType.getString(ctx, "player")
                    run(ctx) { player -> action(player, name) }
                },
        )

    private fun playerArgument(
        online: Boolean = false,
        friends: Boolean = false,
        requests: Boolean = false,
    ): RequiredArgumentBuilder<CommandSourceStack, String> =
        RequiredArgumentBuilder.argument<CommandSourceStack, String>("player", StringArgumentType.word())
            .suggests { ctx, builder ->
                val sender = ctx.source.sender
                val player = sender as? Player
                val names = buildList {
                    if (online) plugin.bukkitServer.onlinePlayers.filter { it != player && plugin.vanish.canSee(sender, it) }.mapTo(this) { it.name }
                    val snapshot = player?.let { plugin.cache.get(it.uniqueId) }
                    if (friends) snapshot?.friends?.mapTo(this) { it.profile.name }
                    if (requests) {
                        add("all")
                        snapshot?.requests?.mapTo(this) { it.profile.name }
                    }
                }
                builder.suggestMatching(names)
            }

    /** The sender if they may use the command and are a player; otherwise they are told why and it is null. */
    private fun guard(ctx: CommandContext<CommandSourceStack>): Player? {
        val sender = ctx.source.sender
        if (!sender.hasPermission(Permissions.FRIEND)) {
            debug("/friend denied for {0}: missing {1}", sender.name, Permissions.FRIEND)
            sender fail cmdMsg.noPermission
            return null
        }
        if (sender !is Player) {
            sender fail cmdMsg.playerCommandOnly
            return null
        }
        return sender
    }

    /** Runs [block] for the sender in the plugin's scope, once [guard] lets them. */
    private fun run(ctx: CommandContext<CommandSourceStack>, block: suspend (Player) -> Unit): Int {
        val sender = guard(ctx) ?: return CommandResult.PASS()
        plugin.scope.launch(Dispatchers.IO) {
            try {
                block(sender)
            } catch (e: Exception) {
                plugin.log.fail("Failed to run /friend for ${sender.name}", e)
                sender fail cmdMsg.unexpectedError
            }
        }
        return CommandResult.PASS()
    }

    companion object {
        const val LABEL = "xalifriends"
        val ALIASES: List<String> = ["friends", "xfriends", "friend", "xfriend", "f"]
        private const val DESCRIPTION = "Manage your friends"
        private val STYLES: List<String> = ["auto", "vanilla", "nexo"]
    }
}
