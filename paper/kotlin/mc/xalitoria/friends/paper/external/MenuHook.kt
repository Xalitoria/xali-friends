package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.config.MainConfig
import net.xalitoria.menu.ActivatorFilter
import net.xalitoria.menu.ActivatorSource
import net.xalitoria.menu.ActivatorType
import net.xalitoria.menu.Completer
import net.xalitoria.menu.XaliMenuApi
import org.bukkit.entity.Player
import java.nio.file.Path
import java.util.UUID

/**
 * XaliMenu's side of this plugin: registers the `xalifriends:*` actions, catalogs, conditions, completers, and
 * `xalifriends:request` activator, and writes the default friend menus (`vanilla` or `nexo` style) into the plugin's
 * own `menus` folder, which XaliMenu reads as the namespace `xalifriends`. Only made when XaliMenu is installed.
 */
class MenuHook(private val plugin: XaliFriends) {
    private val api = XaliMenuApi.get()
    private val requestActivator: ActivatorSource

    init {
        FriendActions(plugin, api).register()
        FriendMenuExtensions(plugin, api).register()

        // Tab-completion providers usable in custom XaliMenu menu commands via `@xalifriends:*`.
        api.registerCompleter(plugin, "xalifriends:friends", Completer { sender ->
            val player = sender as? Player ?: return@Completer emptyList()
            plugin.cache.get(player.uniqueId)?.friends?.map { it.profile.name }.orEmpty()
        })
        api.registerCompleter(plugin, "xalifriends:requests", Completer { sender ->
            val player = sender as? Player ?: return@Completer emptyList()
            val names = plugin.cache.get(player.uniqueId)?.requests?.map { it.profile.name }.orEmpty()
            if (names.isEmpty()) emptyList() else listOf("all") + names
        })
        api.registerCompleter(plugin, "xalifriends:settings", Completer { SettingKey.canonicalNames() })

        // Activator allowing custom menus to auto-open on incoming friend requests (`open-with = [{ type = "xalifriends:request" }]`).
        requestActivator = api.registerActivator(plugin, "xalifriends:request", ActivatorType { settings ->
            val fromFilter = settings.string("from")?.trim()?.takeIf { it.isNotEmpty() }
            ActivatorFilter { values ->
                fromFilter == null || values["from"].equals(fromFilter, ignoreCase = true)
            }
        })
    }

    /** Fires the `xalifriends:request` menu activator for [recipient] when they receive a request from [fromName]. */
    fun fireRequestActivator(recipient: Player, fromName: String, fromUuid: UUID? = null) {
        val values = buildMap {
            put("from", fromName)
            put("sender", fromName)
            if (fromUuid != null) {
                val id = fromUuid.toString()
                put("from_uuid", id)
                put("sender_uuid", id)
            }
        }
        requestActivator.fire(recipient, values)
    }

    /** The folder this plugin keeps its menus in, which XaliMenu reads as the namespace `xalifriends`. */
    val menuFolder: Path get() = plugin.dataPath.resolve("menus")

    /** Has XaliMenu read [menuFolder] (the menus are `xalifriends:friends`, `xalifriends:requests` and so on). Returns the namespace in effect. */
    fun registerMenus(): String = api.registerMenuFolder(plugin, menuFolder.toFile())

    /**
     * The id of the menu the config names: an id that is loaded as it is written (a menu of the server's own, or `xalifriends:friends`), else this plugin's
     * own menu of that name, which is also what the id comes to when another place wanted the namespace and every id is a folder's path.
     */
    private fun idOf(name: String): String? = if (name in api.menus) name else api.menuId(plugin, ShippedMenus.current(name))

    /** Whether menus are enabled and the main menu exists, which it doesn't until XaliMenu has read its folders. */
    fun hasMenu(): Boolean = plugin.config.data.gui.enabled && idOf(plugin.config.data.gui.menu) != null

    fun open(player: Player) {
        if (!plugin.config.data.gui.enabled || !player.isOnline) return
        val id = idOf(plugin.config.data.gui.menu) ?: return
        api.open(player, id)
    }

    /** Writes the menus of the configured style that [menuFolder] does not have; a file that is there is left as the admin has it. Returns the names written. */
    fun writeMenus(): List<String> = ShippedMenus.write(menuFolder, DefaultMenus.all(plugin.config.data.menuStyle()))

    /**
     * Puts the shipped menu [name] of [style], or every one, back into [menuFolder]; a file it replaces is kept as `<name>.conf.bak`. A reset of
     * every menu also sets aside, the same way, the one the style has no use for. Returns the names that differed and were written or set aside.
     */
    fun resetMenus(style: MainConfig.Gui.Style = plugin.config.data.menuStyle(), name: String? = null): List<String> {
        val menus = DefaultMenus.all(style)
        val written = ShippedMenus.write(menuFolder, menus.filterKeys { name == null || it == name }, replace = true)
        if (name != null) return written
        return written + DefaultMenus.RETIRED_NAMES.filter { it !in menus && ShippedMenus.backUp(menuFolder, it) }
    }

    /** The files an earlier version wrote into XaliMenu's own menus folder, which are not used any more (see [ShippedMenus.leftovers]). */
    fun leftovers(): List<ShippedMenus.Leftover> {
        val dir = plugin.server.pluginManager.getPlugin("XaliMenu")?.dataPath?.resolve("menus") ?: return []
        return ShippedMenus.leftovers(dir)
    }
}
