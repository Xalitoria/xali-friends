package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.message.fail
import com.xalitoria.util.serial.toUuidOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.service.Listings
import net.xalitoria.menu.Action
import net.xalitoria.menu.ActionType
import net.xalitoria.menu.MenuContext
import net.xalitoria.menu.Settings
import net.xalitoria.menu.XaliMenuApi
import org.bukkit.entity.Player

/** What an action does once its work is done: drawn again, closed, left alone, or replaced by another menu. */
sealed interface After {
    /** Re-render the current menu in place. */
    data object Refresh : After

    /** Close the open menu. */
    data object Close : After

    /** Leave the menu untouched. */
    data object Leave : After

    /** Replace the current menu with [menu]. */
    data class Open(val menu: String) : After

    companion object {
        /** `refresh`, `close`, `none` or `open:<menu>`; anything else is a mistake in the menu file. */
        fun parse(text: String): After = when {
            text.equals("refresh", ignoreCase = true) -> Refresh
            text.equals("close", ignoreCase = true) -> Close
            text.equals("none", ignoreCase = true) -> Leave
            text.startsWith("open:", ignoreCase = true) && text.length > 5 -> Open(text.substring(5).trim())
            else -> throw IllegalArgumentException("'after' is '$text'; it is refresh, close, none or open:<menu>")
        }
    }
}

/** Actions that operate on another player named in `player`, along with their default [After] behavior. */
enum class TargetedAction(val key: String, val defaultAfter: After = After.Refresh) {
    ADD("add"),
    ACCEPT("accept"),
    DENY("deny"),
    REMOVE("remove"),
    FAVORITE("favorite"),
    JUMP("jump", After.Close),
}

/** The settings and validation rules for each action [FriendActions] registers. */
object FriendActionKinds {
    const val PREFIX = "xalifriends:"

    val TARGETED: Map<String, After> = TargetedAction.entries.associate { it.key to it.defaultAfter }

    fun list(text: String): Listings.Kind = Listings.Kind.of(text)
        ?: throw IllegalArgumentException("'list' is '$text'; it is friends or requests")

    fun move(text: String): Listings.Move = Listings.Move.of(text)
        ?: throw IllegalArgumentException("'move' is '$text'; it is next, previous or first")

    fun setting(text: String): SettingKey = SettingKey.of(text)
        ?: throw IllegalArgumentException("'setting' is '$text'; it is one of ${SettingKey.canonicalNames().joinToString()}")
}

/**
 * XaliMenu's actions for the friend menus. Placeholders and `{input}` are parsed on the player's region thread
 * before handing DB/network work to `Dispatchers.IO`, then [After] runs back on the player's region thread.
 */
class FriendActions(private val plugin: XaliFriends, private val api: XaliMenuApi) {
    fun register() {
        for (action in TargetedAction.entries) {
            api.registerAction(plugin, FriendActionKinds.PREFIX + action.key, ActionType { settings ->
                val playerExpr = settings.requireString("player")
                val stateExpr = if (action == TargetedAction.FAVORITE) settings.string("state") else null
                val after = after(settings, action.defaultAfter)
                background(after, resolve = { ctx -> ctx.parse(playerExpr) to stateExpr?.let(ctx::parse) }) { actor, [target, rawState] ->
                    when (action) {
                        TargetedAction.ADD -> plugin.service.add(actor, target)
                        TargetedAction.ACCEPT -> answer(actor, target, accept = true)
                        TargetedAction.DENY -> answer(actor, target, accept = false)
                        TargetedAction.REMOVE -> plugin.service.remove(actor, target)
                        TargetedAction.FAVORITE -> plugin.service.favorite(actor, target, rawState?.let(SettingKey::parseBoolean))
                        TargetedAction.JUMP -> plugin.service.jump(actor, target)
                    }
                }
            })
        }
        api.registerAction(plugin, FriendActionKinds.PREFIX + "toggle", ActionType { settings ->
            val key = FriendActionKinds.setting(settings.requireString("setting"))
            val valueExpr = settings.string("value")
            background(after(settings, After.Refresh), resolve = { ctx -> valueExpr?.let(ctx::parse) }) { actor, value ->
                plugin.service.toggle(actor, key, value)
            }
        })
        api.registerAction(plugin, FriendActionKinds.PREFIX + "status", ActionType { settings ->
            val textExpr = settings.requireString("text")
            background(after(settings, After.Refresh), resolve = { ctx -> ctx.parse(textExpr) }) { actor, text ->
                plugin.service.status(actor, text)
            }
        })
        api.registerAction(plugin, FriendActionKinds.PREFIX + "clear-status", ActionType { settings ->
            background(after(settings, After.Refresh), resolve = {}) { actor, _ -> plugin.service.status(actor, "") }
        })
        api.registerAction(plugin, FriendActionKinds.PREFIX + "select", ActionType { settings ->
            val target = settings.string("player")
            val place = settings.int("place")
            require(target != null || place != null) { "select needs 'player' or 'place'" }
            if (place != null) require(place >= 1) { "'place' is $place; the first is 1" }
            immediate { ctx ->
                val player = ctx.player
                plugin.cache.state(player.uniqueId).selected = if (target != null) {
                    val value = ctx.parse(target).trim()
                    value.toUuidOrNull()
                        ?: plugin.cache.get(player.uniqueId)?.friends?.firstOrNull { it.profile.name.equals(value, ignoreCase = true) }?.profile?.uuid
                } else {
                    plugin.listings.friendAt(player, place!!)?.profile?.uuid
                }
            }
        })
        api.registerAction(plugin, FriendActionKinds.PREFIX + "page", ActionType { settings ->
            val kind = FriendActionKinds.list(settings.requireString("list"))
            val move = FriendActionKinds.move(settings.string("move", Listings.Move.NEXT.key))
            immediate { ctx ->
                plugin.listings.turnPage(ctx.player.uniqueId, kind, move)
                ctx.refresh()
            }
        })
    }

    private suspend fun answer(actor: Player, target: String, accept: Boolean) {
        if (target.equals("all", ignoreCase = true)) plugin.service.answerAll(actor, accept)
        else if (accept) plugin.service.accept(actor, target)
        else plugin.service.deny(actor, target)
    }

    private fun after(settings: Settings, default: After): After = settings.string("after")?.let(After::parse) ?: default

    /** Whether the viewer may use the friend commands; they are told when not. */
    private fun allowed(ctx: MenuContext): Boolean {
        if (ctx.player.hasPermission(Permissions.FRIEND)) return true
        ctx.player fail plugin.messages.commands.noPermission
        return false
    }

    /** An action that does [work] where the click is, once [allowed] says so. */
    private fun immediate(work: (MenuContext) -> Unit): Action = object : Action {
        override fun run(ctx: MenuContext) {
            if (allowed(ctx)) work(ctx)
        }
    }

    /**
     * Evaluates [resolve] on the player's region thread (Folia-safe for `ctx.parse`), runs [work] off-thread on
     * `Dispatchers.IO`, and executes [after] back on the player's region thread.
     */
    private fun <T> background(after: After, resolve: (MenuContext) -> T, work: suspend (Player, T) -> Unit): Action = immediate { ctx ->
        val player = ctx.player
        val input = resolve(ctx)
        plugin.scope.launch(Dispatchers.IO) {
            try {
                work(player, input)
            } catch (e: Exception) {
                plugin.logger.fail("Failed to run a friend menu action for ${player.name}", e)
                player fail plugin.messages.commands.unexpectedError
            } finally {
                ctx.runLater(1) { finish(ctx, after) }
            }
        }
    }

    private fun finish(ctx: MenuContext, after: After) = when (after) {
        After.Refresh -> ctx.refresh()
        After.Close -> ctx.close()
        After.Leave -> Unit
        is After.Open -> ctx.open(after.menu)
    }
}
