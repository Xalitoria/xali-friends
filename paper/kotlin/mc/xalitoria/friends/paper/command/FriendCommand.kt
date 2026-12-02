package mc.xalitoria.friends.paper.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.xalitoria.util.bukkit.isVisibleTo
import com.xalitoria.util.bukkit.runOwned
import com.xalitoria.util.bukkit.runTask
import com.xalitoria.util.bukkit.suggestMatching
import com.xalitoria.util.message.*
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.db.repository.SettingKey
import mc.xalitoria.friends.paper.external.DefaultMenus
import mc.xalitoria.friends.paper.external.ShippedMenus
import mc.xalitoria.friends.paper.service.FriendService
import net.kyori.adventure.text.event.ClickEvent
import org.bukkit.command.CommandSender
import org.bukkit.command.PluginIdentifiableCommand
import org.bukkit.entity.Player

/**
 * `/xalifriends`, also `/friends`, `/friend`, `/f`: opens the friend menu, provides every friend subcommand, and
 * holds the permission-gated `admin` subcommands (`reload`, `pack update`, `menus reset`).
 */
object FriendCommand {
    const val LABEL = "xalifriends"
    val ALIASES: List<String> = ["friends", "xfriends", "friend", "xfriend", "f"]
    private const val DESCRIPTION = "Manage your friends"

    private val plugin get() = XaliFriends.INSTANCE
    private val cmdMsg get() = plugin.messageConfig.data.commands
    private val msg get() = plugin.messageConfig.data.friend

    fun register(registrar: Commands) {
        claim(listOf(LABEL) + ALIASES)
        val registered = registrar.register(builder().build(), DESCRIPTION, ALIASES)
        val lost = (listOf(LABEL) + ALIASES).filter { it !in registered }
        if (lost.isNotEmpty()) plugin.logger.warning(
            "/${lost.joinToString(", /")} could not be registered for /$LABEL: another command already uses ${if (lost.size == 1) "it" else "them"}. " +
                "It is still reachable as /xalifriends:$LABEL."
        )
    }

    /** Frees [labels] held by another plugin so XaliFriends owns `/friend`, `/friends`, and `/f`. */
    private fun claim(labels: List<String>) {
        val known = plugin.server.commandMap.knownCommands
        val taken = labels.mapNotNull { label ->
            val holder = known.remove(label) ?: return@mapNotNull null
            label.takeIf { (holder as? PluginIdentifiableCommand)?.plugin.let { it != null && it != plugin } }
        }
        if (taken.isNotEmpty()) plugin.logger.info("/${taken.joinToString(", /")} now run XaliFriends' /$LABEL instead of another plugin's command.")
    }

    fun builder(): LiteralArgumentBuilder<CommandSourceStack> = Commands
        .literal(LABEL)
        .requires { it.sender.hasPermission(Permissions.FRIEND) || hasAdmin(it.sender) }
        .executes { ctx ->
            val sender = ctx.source.sender
            if (sender !is Player) {
                sender send cmdMsg.help("friend", admin = hasAdmin(sender))
                Command.SINGLE_SUCCESS
            } else run(ctx) { player -> openMenu(player) }
        }
        .then(Commands.literal("help").executes { ctx ->
            val sender = ctx.source.sender
            sender send cmdMsg.help("friend", admin = hasAdmin(sender))
            Command.SINGLE_SUCCESS
        })
        .then(Commands.literal("menu")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> run(ctx) { player -> openMenu(player) } }
        )
        .then(withPlayer("add", online = true) { player, name -> plugin.service.add(player, name) })
        .then(withPlayer("remove", friends = true) { player, name -> plugin.service.remove(player, name) })
        .then(withPlayer("favorite", friends = true) { player, name -> plugin.service.favorite(player, name) })
        .then(withPlayer("jump", friends = true) { player, name -> plugin.service.jump(player, name) })
        .then(withPlayer("accept", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = true) else plugin.service.accept(player, name)
        })
        .then(withPlayer("deny", requests = true) { player, name ->
            if (name.equals("all", ignoreCase = true)) plugin.service.answerAll(player, accept = false) else plugin.service.deny(player, name)
        })
        .then(paged("list") { player, page -> list(player, page) })
        .then(paged("requests") { player, page -> requests(player, page) })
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
        .then(Commands.literal("toggle")
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .then(
                Commands.argument("setting", StringArgumentType.word())
                    .suggests { _, builder -> SettingKey.entries.map { it.key }.filter { it.startsWith(builder.remainingLowerCase) }.forEach(builder::suggest); builder.buildFuture() }
                    .executes { ctx ->
                        val name = StringArgumentType.getString(ctx, "setting")
                        val key = SettingKey.of(name)
                        if (key == null) {
                            ctx.source.sender fail cmdMsg.unknownSetting(name)
                            Command.SINGLE_SUCCESS
                        } else run(ctx) { player -> plugin.service.toggle(player, key) }
                    }
            )
        )
        .then(admin())

    private fun admin(): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal("admin")
        .requires { hasAdmin(it.sender) }
        .executes { ctx ->
            ctx.source.sender send cmdMsg.help("friend", admin = true)
            Command.SINGLE_SUCCESS
        }
        .then(Commands.literal("reload")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .executes { ctx ->
                val sender = ctx.source.sender
                if (!sender.hasPermission(Permissions.RELOAD)) {
                    debug("/xalifriends admin reload denied for {0}: missing {1}", sender.name, Permissions.RELOAD)
                    sender fail cmdMsg.noPermission
                } else {
                    debug("{0} reloaded the configuration", sender.name)
                    plugin.reload()
                    sender pass cmdMsg.reload.pass
                }
                Command.SINGLE_SUCCESS
            }
        )
        .then(Commands.literal("pack")
            .requires { it.sender.hasPermission(Permissions.PACK) }
            .then(Commands.literal("update").executes { ctx ->
                val sender = ctx.source.sender
                if (!sender.hasPermission(Permissions.PACK)) {
                    debug("/xalifriends admin pack update denied for {0}: missing {1}", sender.name, Permissions.PACK)
                    sender fail cmdMsg.noPermission
                } else {
                    debug("{0} updates the packs", sender.name)
                    // Downloads and unpacks, so not on a region thread.
                    plugin.scope.launch { plugin.installPacks(sender) }
                }
                Command.SINGLE_SUCCESS
            })
        )
        .then(Commands.literal("menus")
            .requires { it.sender.hasPermission(Permissions.RELOAD) }
            .then(Commands.literal("reset")
                .executes { ctx -> resetMenus(ctx.source.sender, null, null) }
                .then(Commands.argument("style", StringArgumentType.word())
                    .suggests { _, builder ->
                        (STYLES + ShippedMenus.NAMES).filter { it.startsWith(builder.remainingLowerCase) }.forEach(builder::suggest)
                        builder.buildFuture()
                    }
                    .executes { ctx -> resetMenus(ctx.source.sender, StringArgumentType.getString(ctx, "style"), null) }
                    .then(Commands.argument("menu", StringArgumentType.word())
                        .suggests { _, builder -> builder.suggestMatching(ShippedMenus.NAMES) }
                        .executes { ctx -> resetMenus(ctx.source.sender, StringArgumentType.getString(ctx, "style"), StringArgumentType.getString(ctx, "menu")) }
                    )
                )
            )
        )

    /** The styles `admin menus reset` takes. */
    private val STYLES get() = listOf("auto", "vanilla", "nexo")

    private fun hasAdmin(sender: CommandSender): Boolean =
        sender.hasPermission(Permissions.RELOAD) || sender.hasPermission(Permissions.PACK)

    /**
     * Puts shipped menus back over what is in the plugin's folder: every one, or [menu]. [first] is the style to write them in, or, with no [menu]
     * after it, a menu's name, which is then written in the configured style.
     */
    private fun resetMenus(sender: CommandSender, first: String?, menu: String?): Int {
        if (!sender.hasPermission(Permissions.RELOAD)) {
            debug("/xalifriends admin menus reset denied for {0}: missing {1}", sender.name, Permissions.RELOAD)
            sender fail cmdMsg.noPermission
            return Command.SINGLE_SUCCESS
        }
        val hook = plugin.menu
        if (hook == null) {
            sender fail cmdMsg.menus.unavailable
            return Command.SINGLE_SUCCESS
        }
        val onlyMenu = menu == null && first != null && first.lowercase() !in STYLES
        val styleName = if (onlyMenu) null else first?.lowercase()
        val name = (if (onlyMenu) first else menu)?.let { ShippedMenus.current(it.lowercase()) }
        val style = when (styleName) {
            null, "auto" -> plugin.config.data.menuStyle()
            "vanilla" -> MainConfig.Gui.Style.VANILLA
            "nexo" -> MainConfig.Gui.Style.NEXO
            else -> {
                sender fail cmdMsg.menus.badStyle(styleName)
                return Command.SINGLE_SUCCESS
            }
        }
        if (name != null && name !in DefaultMenus.all(style)) {
            sender fail cmdMsg.menus.unknown(name, DefaultMenus.all(style).keys.joinToString())
            return Command.SINGLE_SUCCESS
        }
        val written = hook.resetMenus(style, name)
        // Registering the folder again is what has XaliMenu read it, which it does on the global thread. With nothing written
        // too: what XaliMenu has loaded may be older than the files.
        plugin.runTask {
            hook.registerMenus()
            sender.runOwned(plugin) {
                if (written.isEmpty()) sender info cmdMsg.menus.current
                else sender pass cmdMsg.menus.written(written.joinToString(), style.name.lowercase())
            }
        }
        return Command.SINGLE_SUCCESS
    }

    /** Opens the menu when there is one, and prints the help otherwise. */
    private suspend fun openMenu(player: Player) {
        plugin.cache.load(player.uniqueId)
        val menu = plugin.menu
        if (menu != null && menu.hasMenu()) menu.open(player)
        else if (plugin.config.data.gui.enabled) player fail msg.noMenu
        else player send cmdMsg.help("friend", admin = hasAdmin(player))
    }

    private fun statusHint(player: Player) {
        player.sendMessage(
            (INFO_COLOR + msg.statusHint(FriendService.MAX_STATUS)).toComponent()
                .clickEvent(ClickEvent.suggestCommand("/friend status "))
        )
    }

    private suspend fun list(player: Player, page: Int) {
        val snapshot = plugin.cache.get(player.uniqueId) ?: plugin.cache.load(player.uniqueId) ?: return
        val listings = plugin.listings
        val friends = listings.friends(player, snapshot)
        if (friends.isEmpty()) return player info msg.noFriends
        val perPage = plugin.config.data.friends.perPage.coerceAtLeast(1)
        val pages = listings.pages(friends.size, perPage)
        val shown = page.coerceIn(1, pages)
        player send msg.listHeader(shown, pages)
        val words = plugin.messageConfig.data.words
        friends.drop((shown - 1) * perPage).take(perPage).forEach { entry ->
            val online = plugin.presentation.isOnline(player, entry.profile)
            player send msg.listEntry(
                if (entry.favorite) words.favoriteMarker else words.plainMarker,
                entry.profile.name,
                if (online) plugin.presentation.online(entry.profile, player) else plugin.presentation.lastSeen(entry.profile),
            )
        }
        if (shown < pages) player send msg.pageFooter("friend list", shown + 1)
    }

    private suspend fun requests(player: Player, page: Int) {
        val snapshot = plugin.cache.load(player.uniqueId) ?: return
        if (snapshot.requests.isEmpty()) return player info msg.noRequests
        val perPage = plugin.config.data.friends.perPage.coerceAtLeast(1)
        val pages = plugin.listings.pages(snapshot.requests.size, perPage)
        val shown = page.coerceIn(1, pages)
        player send msg.requestsHeader(shown, pages)
        snapshot.requests.drop((shown - 1) * perPage).take(perPage).forEach {
            player send msg.requestsEntry(it.profile.name, plugin.presentation.date(it.date))
        }
        if (shown < pages) player send msg.pageFooter("friend requests", shown + 1)
    }

    private fun paged(label: String, action: suspend (Player, Int) -> Unit): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(label)
            .requires { it.sender.hasPermission(Permissions.FRIEND) }
            .executes { ctx -> run(ctx) { player -> action(player, 1) } }
            .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes { ctx ->
                val page = IntegerArgumentType.getInteger(ctx, "page")
                run(ctx) { player -> action(player, page) }
            })

    /** `/friend <label> <player>`; the suggestions are the online players, the player's friends, or those who asked them. */
    private fun withPlayer(
        label: String,
        online: Boolean = false,
        friends: Boolean = false,
        requests: Boolean = false,
        action: suspend (Player, String) -> Unit,
    ): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal(label)
        .requires { it.sender.hasPermission(Permissions.FRIEND) }
        .then(
            RequiredArgumentBuilder.argument<CommandSourceStack, String>("player", StringArgumentType.word())
                .suggests { ctx, builder ->
                    val sender = ctx.source.sender
                    val player = sender as? Player
                    val names = buildList {
                        if (online) plugin.server.onlinePlayers.filter { it != player && it.isVisibleTo(sender) }.mapTo(this) { it.name }
                        val snapshot = player?.let { plugin.cache.get(it.uniqueId) }
                        if (friends) snapshot?.friends?.mapTo(this) { it.profile.name }
                        if (requests) {
                            add("all")
                            snapshot?.requests?.mapTo(this) { it.profile.name }
                        }
                    }
                    names.filter { it.startsWith(builder.remaining, ignoreCase = true) }.forEach(builder::suggest)
                    builder.buildFuture()
                }
                .executes { ctx ->
                    val name = StringArgumentType.getString(ctx, "player")
                    run(ctx) { player -> action(player, name) }
                }
        )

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
        val sender = guard(ctx) ?: return Command.SINGLE_SUCCESS
        plugin.scope.launch(Dispatchers.IO) {
            try {
                block(sender)
            } catch (e: Exception) {
                plugin.logger.fail("Failed to run /friend for ${sender.name}", e)
                sender fail cmdMsg.unexpectedError
            }
        }
        return Command.SINGLE_SUCCESS
    }
}
