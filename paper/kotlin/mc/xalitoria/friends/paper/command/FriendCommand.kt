package mc.xalitoria.friends.paper.command

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.paper.CommandResult
import com.xalitoria.util.paper.hasAnyPermission
import com.xalitoria.util.paper.suggestMatching
import com.xalitoria.util.strings.LocalizedPlaceholders
import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.Placeholderable
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.strings.verbatim
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.Commands.argument
import io.papermc.paper.command.brigadier.Commands.literal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style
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

    private fun <T : ArgumentBuilder<CommandSourceStack, T>> T.executor(block: CommandContext<CommandSourceStack>.(CommandSender) -> Unit): T =
        executes { ctx ->
            ctx.block(ctx.source.sender)
            CommandResult.PASS()
        }

    private fun <T : ArgumentBuilder<CommandSourceStack, T>> T.playerExecutor(block: suspend CommandContext<CommandSourceStack>.(Player) -> Unit): T =
        executes { ctx ->
            val player = guard(ctx) ?: return@executes CommandResult.PASS()
            launchFor(player) { ctx.block(player) }
            CommandResult.PASS()
        }

    fun register(registrar: Commands) {
        val labels = listOf(LABEL) + ALIASES
        val known = plugin.bukkitServer.commandMap.knownCommands
        val taken = labels.mapNotNull { label ->
            val holder = known.remove(label) ?: return@mapNotNull null
            label.takeIf { (holder as? PluginIdentifiableCommand)?.plugin.let { it != null && it != plugin } }
        }
        if (taken.isNotEmpty()) plugin.log.info("/${taken.joinToString(", /")} now run XaliFriends' /$LABEL instead of another plugin's command.")
        val registered = registrar.register(builder().build(), DESCRIPTION, ALIASES)
        val lost = labels.filter { it !in registered }
        if (lost.isNotEmpty()) plugin.log.warning(
            "/${lost.joinToString(", /")} could not be registered for /$LABEL: another command already uses ${if (lost.size == 1) "it" else "them"}. " +
                "It is still reachable as /xalifriends:$LABEL."
        )
    }

    private fun invokedLabel(ctx: CommandContext<CommandSourceStack>): String {
        val raw = ctx.input.trimStart().removePrefix("/").substringBefore(' ').substringAfter(':')
        return if (raw.isBlank() || raw.equals(LABEL, ignoreCase = true)) "friend" else raw
    }

    fun builder(): LiteralArgumentBuilder<CommandSourceStack> = literal(LABEL)
        .requires { it.sender.hasAnyPermission(Permissions.FRIEND, Permissions.RELOAD, Permissions.PACK) }
        .executor { sender ->
            val label = invokedLabel(this)
            if (sender !is Player) {
                cmdMsg.help(plugin.filler, label, admin = hasAdmin(sender)).takeIf { it.isNotBlank() }?.let { sender send it }
                return@executor
            }
            val player = guard(this) ?: return@executor
            launchFor(player) { openMenu(player, label) }
        }
        .then(literal("help").executor { sender ->
            cmdMsg.help(plugin.filler, invokedLabel(this), admin = hasAdmin(sender)).takeIf { it.isNotBlank() }?.let { sender send it }
        })
        .then(literal("menu")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .playerExecutor { openMenu(it, invokedLabel(this)) }
        )
        .then(withPlayer("add", online = true) { player, name -> plugin.service.add(player, name) })
        .then(withPlayer("remove", friends = true) { player, name -> plugin.service.remove(player, name) })
        .then(favoriteCommand())
        .then(withPlayer("jump", friends = true) { player, name -> plugin.service.jump(player, name) }
            .requires { it.sender.hasPermission(Permissions.FRIEND) && it.sender.hasPermission(Permissions.JUMP) }
        )
        .then(withPlayer("accept", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = true) else plugin.service.accept(player, name)
        })
        .then(withPlayer("deny", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = false) else plugin.service.deny(player, name)
        })
        .then(paged("list") { player, page, label -> list(player, page, label) })
        .then(paged("requests") { player, page, label -> requests(player, page, label) })
        .then(literal("status")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .playerExecutor { statusHint(it) }
            .then(argument("text", StringArgumentType.greedyString())
                .playerExecutor { plugin.service.status(it, StringArgumentType.getString(this, "text")) }
            )
        )
        .then(literal("removestatus")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .playerExecutor { plugin.service.status(it, "") }
        )
        .then(toggleCommand())
        .then(admin())

    /** `/friend favorite <friend> [true|false]`: toggles favorite when omitted, or sets it explicitly. */
    private fun favoriteCommand(): LiteralArgumentBuilder<CommandSourceStack> = literal("favorite")
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .then(playerArgument(friends = true)
            .playerExecutor { plugin.service.favorite(it, StringArgumentType.getString(this, "player")) }
            .then(argument("state", StringArgumentType.word())
                .suggests { _, builder -> builder.suggestMatching(SettingKey.BOOLEAN_SUGGESTIONS) }
                .executor {
                    val player = guard(this) ?: return@executor
                    val name = StringArgumentType.getString(this, "player")
                    val raw = StringArgumentType.getString(this, "state")
                    val parsed = SettingKey.parseBoolean(raw)
                        ?: return@executor player fail cmdMsg.invalidValue(plugin.filler, raw, "favorite", SettingKey.BOOLEAN_SUGGESTIONS.joinToString("|"))
                    launchFor(player) { plugin.service.favorite(player, name, parsed) }
                }
            )
        )

    /** `/friend toggle [setting] [value]`: shows usage with no args, flips/cycles with a setting, or sets an explicit value. */
    private fun toggleCommand(): LiteralArgumentBuilder<CommandSourceStack> = literal("toggle")
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .executor {
            val sender = guard(this) ?: return@executor
            cmdMsg.toggleUsage(plugin.filler, invokedLabel(this)).takeIf { it.isNotBlank() }?.let { sender info it }
        }
        .then(argument("setting", StringArgumentType.word())
            .suggests { ctx, builder ->
                val player = ctx.source.sender as? Player
                val allowed = if (player != null) {
                    SettingKey.entries.filter { plugin.service.canToggle(player, it) }.map { it.key }
                } else SettingKey.canonicalNames()
                builder.suggestMatching(allowed)
            }
            .executor {
                val player = guard(this) ?: return@executor
                val name = StringArgumentType.getString(this, "setting")
                val key = SettingKey.of(name) ?: return@executor player fail cmdMsg.unknownSetting(plugin.filler, name)
                launchFor(player) { plugin.service.toggle(player, key) }
            }
            .then(argument("value", StringArgumentType.word())
                .suggests { ctx, builder ->
                    val player = ctx.source.sender as? Player
                    val setting = runCatching { StringArgumentType.getString(ctx, "setting") }.getOrNull()?.let(SettingKey::of)
                    val suggestions = if (setting != null && (player == null || plugin.service.canToggle(player, setting))) {
                        setting.suggestedValues()
                    } else emptyList()
                    builder.suggestMatching(suggestions)
                }
                .executor {
                    val player = guard(this) ?: return@executor
                    val name = StringArgumentType.getString(this, "setting")
                    val rawValue = StringArgumentType.getString(this, "value")
                    val key = SettingKey.of(name) ?: return@executor player fail cmdMsg.unknownSetting(plugin.filler, name)
                    launchFor(player) { plugin.service.toggle(player, key, rawValue) }
                }
            )
        )

    private fun admin(): LiteralArgumentBuilder<CommandSourceStack> = literal("admin")
        .requires { hasAdmin(it.sender) }
        .executor { it send cmdMsg.help(plugin.filler, "friend", admin = true) }
        .then(literal("reload")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .executor {
                runAdmin(it, Permissions.RELOAD, "reload") { sender ->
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
        .then(literal("pack")
            .requires { it.sender.hasPermission(Permissions.PACK) }
            .then(literal("update").executor {
                runAdmin(it, Permissions.PACK, "pack update") { sender ->
                    debug("{0} updates the packs", sender.name)
                    // Downloads and unpacks, so not on a region thread.
                    plugin.scope.launch { plugin.installPacks(sender) }
                }
            })
        )
        .then(literal("menus")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .then(literal("reset")
                .executor { resetMenus(it, null, null) }
                .then(argument("style", StringArgumentType.word())
                    .suggests { _, builder -> builder.suggestMatching(STYLES + ShippedMenus.NAMES) }
                    .executor { resetMenus(it, StringArgumentType.getString(this, "style"), null) }
                    .then(argument("menu", StringArgumentType.word())
                        .suggests { _, builder -> builder.suggestMatching(ShippedMenus.NAMES) }
                        .executor { resetMenus(it, StringArgumentType.getString(this, "style"), StringArgumentType.getString(this, "menu")) }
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
            val hook = plugin.menu ?: return@runAdmin sender fail cmdMsg.menus.unavailable
            val onlyMenu = menu == null && first != null && first.lowercase() !in STYLES
            val styleName = if (onlyMenu) null else first?.lowercase()
            val name = (if (onlyMenu) first else menu)?.let { ShippedMenus.current(it.lowercase()) }
            val style: Style = when (styleName) {
                null, "auto" -> plugin.config.data.menuStyle()
                "vanilla" -> Style.VANILLA
                "nexo" -> Style.NEXO
                else -> return@runAdmin sender fail cmdMsg.menus.badStyle(plugin.filler, styleName)
            }
            if (name != null && name !in DefaultMenus.all(style)) {
                return@runAdmin sender fail cmdMsg.menus.unknown(plugin.filler, name, DefaultMenus.all(style).keys.joinToString())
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
        plugin.runOwned(player) {
            val menu = plugin.menu
            if (plugin.config.data.gui.enabled && menu != null && menu.hasMenu()) menu.open(player)
            else if (plugin.config.data.gui.enabled) player fail msg.noMenu
            else cmdMsg.help(plugin.filler, label, admin = hasAdmin(player)).takeIf { it.isNotBlank() }?.let { player send it }
        }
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
            if (pager.totalPages > 1) msg.pageFooter(plugin.filler, PageMeta.of(pager), "$label list").takeIf { it.isNotBlank() }?.let { player send it }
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
        if (pager.totalPages > 1) msg.pageFooter(plugin.filler, PageMeta.of(pager), "$label requests").takeIf { it.isNotBlank() }?.let { player send it }
    }

    /** Lazy [Placeholderable] row evaluated only for entries on the active [com.xalitoria.util.strings.Pager] page. */
    private class FriendRow(
        private val entry: FriendEntry,
        private val viewer: Player,
        private val plugin: FriendsRuntime,
    ) : Placeholderable {
        override fun setPlaceholders(message: String, prefix: String): String {
            val words = plugin.messages.words
            return LocalizedPlaceholders()
                .with(
                    "marker" to if (entry.favorite) words.favoriteMarker else words.plainMarker,
                    "name"   to entry.profile.name.verbatim(),
                    "detail" to if (plugin.presentation.isOnline(viewer, entry.profile)) {
                        plugin.presentation.online(entry.profile, viewer)
                    } else plugin.presentation.lastSeen(entry.profile),
                )
                .fill(message, prefix)
        }
    }

    private class RequestRow(
        private val request: RequestEntry,
        private val plugin: FriendsRuntime,
    ) : Placeholderable {
        override fun setPlaceholders(message: String, prefix: String): String = LocalizedPlaceholders()
            .with("name" to request.profile.name.verbatim(), "date" to plugin.presentation.date(request.date))
            .fill(message, prefix)
    }

    private fun paged(label: String, action: suspend (Player, Int, String) -> Unit): LiteralArgumentBuilder<CommandSourceStack> =
        literal(label)
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .playerExecutor { action(it, 1, invokedLabel(this)) }
            .then(argument("page", IntegerArgumentType.integer(1))
                .playerExecutor { action(it, IntegerArgumentType.getInteger(this, "page"), invokedLabel(this)) }
            )

    /** `/friend <label> <player>`; the suggestions are the online players (vanish-filtered), the player's friends, or those who asked them. */
    private fun withPlayer(
        label: String,
        online: Boolean = false,
        friends: Boolean = false,
        requests: Boolean = false,
        action: suspend (Player, String) -> Unit,
    ): LiteralArgumentBuilder<CommandSourceStack> = literal(label)
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .then(playerArgument(online = online, friends = friends, requests = requests)
            .playerExecutor { action(it, StringArgumentType.getString(this, "player")) }
        )

    private fun playerArgument(
        online: Boolean = false,
        friends: Boolean = false,
        requests: Boolean = false,
    ): RequiredArgumentBuilder<CommandSourceStack, String> =
        argument("player", StringArgumentType.word())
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

    /** Runs [block] for [player] on the IO dispatcher. */
    private fun launchFor(player: Player, block: suspend () -> Unit) {
        plugin.scope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                plugin.log.fail("Failed to run /friend for ${player.name}", e)
                player fail cmdMsg.unexpectedError
            }
        }
    }

    companion object {
        const val LABEL = "xalifriends"
        val ALIASES: List<String> = ["friends", "xfriends", "friend", "xfriend", "f"]
        private const val DESCRIPTION = "Manage your friends"
        private val STYLES: List<String> = ["auto", "vanilla", "nexo"]
    }
}
