package mc.xalitoria.friends.paper.external

import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.config.MainConfig
import net.xalitoria.menu.XaliMenuApi
import org.bukkit.entity.Player
import kotlin.io.path.deleteIfExists

/**
 * XaliMenu's side of this plugin: registers the `xalifriends:*` actions, catalogs and conditions, and writes the
 * default friend menus (`vanilla` or `nexo` style) into the plugin's own `menus` folder, which XaliMenu reads as the namespace `xalifriends`. Only made when XaliMenu is
 * installed, since it loads XaliMenu's classes.
 */
class MenuHook(private val plugin: XaliFriends) {
    private val api = XaliMenuApi.get()

    init {
        FriendActions(plugin, api).register()
        FriendMenuExtensions(plugin, api).register()
    }

    /** The folder this plugin keeps its menus in, which XaliMenu reads as the namespace `xalifriends`. */
    val menuFolder: java.nio.file.Path get() = plugin.dataPath.resolve("menus")

    /** Has XaliMenu read [menuFolder] (the menus are `xalifriends:friends`, `xalifriends:requests` and so on). Returns the namespace in effect. */
    fun registerMenus(): String = api.registerMenuFolder(plugin, menuFolder.toFile())

    /**
     * The id of the menu the config names: an id that is loaded as it is written (a menu of the server's own, or `xalifriends:friends`), else this plugin's
     * own menu of that name, which is also what the id comes to when another place wanted the namespace and every id is a folder's path.
     */
    private fun idOf(name: String): String? = if (name in api.menus) name else api.menuId(plugin, ShippedMenus.current(name))

    /** Whether the main menu exists, which it doesn't until XaliMenu has read its folders. */
    fun hasMenu(): Boolean = idOf(plugin.config.data.gui.menu) != null

    fun open(player: Player) {
        val id = idOf(plugin.config.data.gui.menu) ?: return
        api.open(player, id)
    }

    /** Writes the menus of the configured style that [menuFolder] does not have; a file that is there is left as the admin has it. Returns the names written. */
    fun writeMenus(): List<String> = ShippedMenus.write(menuFolder, DefaultMenus.all(plugin.config.data.menuStyle()))

    /**
     * Puts the shipped menu [name] of [style], or every one, back into [menuFolder] over what is there. A reset of every menu also removes the one the
     * style has no use for. Returns the names that differed and were written.
     */
    fun resetMenus(style: MainConfig.Gui.Style = plugin.config.data.menuStyle(), name: String? = null): List<String> {
        val menus = DefaultMenus.all(style)
        val written = ShippedMenus.write(menuFolder, menus.filterKeys { name == null || it == name }, replace = true)
        if (name == null) {
            for (retired in DefaultMenus.RETIRED_NAMES) {
                if (retired !in menus) menuFolder.resolve("$retired.conf").deleteIfExists()
            }
        }
        return written
    }

    /** The files an earlier version wrote into XaliMenu's own menus folder, which are not used any more (see [ShippedMenus.leftovers]). */
    fun leftovers(): List<ShippedMenus.Leftover> {
        val dir = plugin.server.pluginManager.getPlugin("XaliMenu")?.dataPath?.resolve("menus") ?: return []
        return ShippedMenus.leftovers(dir)
    }
}
