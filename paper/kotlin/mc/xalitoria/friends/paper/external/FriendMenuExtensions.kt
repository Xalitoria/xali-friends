package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.bukkit.seesVanished
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.message.toComponent
import mc.xalitoria.friends.paper.XaliFriends
import net.xalitoria.menu.Catalog
import net.xalitoria.menu.CatalogType
import net.xalitoria.menu.Condition
import net.xalitoria.menu.ConditionType
import net.xalitoria.menu.MenuContext
import net.xalitoria.menu.XaliMenuApi

/** Filter options for the `xalifriends:friends` catalog. */
enum class FriendFilter(val key: String) {
    ALL("all"),
    ONLINE("online"),
    OFFLINE("offline"),
    FAVORITES("favorites");

    companion object {
        fun of(input: String): FriendFilter? = entries.firstOrNull { it.key.equals(input.trim(), ignoreCase = true) }
    }
}

/** Checks supported by the `xalifriends:selected` condition. */
enum class SelectedCheck(val key: String) {
    PRESENT("present"),
    FAVORITE("favorite"),
    JUMPABLE("jumpable"),
    ONLINE("online");

    companion object {
        fun of(input: String): SelectedCheck? = entries.firstOrNull { it.key.equals(input.trim(), ignoreCase = true) }
    }
}

/** Validated settings and names of the XaliMenu catalogs and conditions [FriendMenuExtensions] adds. */
object FriendMenuKinds {
    const val FRIENDS_CATALOG = "xalifriends:friends"
    const val REQUESTS_CATALOG = "xalifriends:requests"
    const val SETTING_CONDITION = "xalifriends:setting"
    const val HAS_REQUESTS_CONDITION = "xalifriends:has-requests"
    const val SELECTED_CONDITION = "xalifriends:selected"

    fun filter(text: String): FriendFilter = FriendFilter.of(text)
        ?: throw IllegalArgumentException("'filter' is '$text'; it is all, online, offline or favorites")

    fun repeat(count: Int): Int = count.also {
        require(it in 1..9) { "'repeat' is $count; it is from 1 to 9" }
    }

    fun settingValue(key: SettingKey, text: String): String {
        val value = text.trim().lowercase()
        val allowed = key.allowedValues
        require(value in allowed) { "'value' for '${key.key}' is '$text'; it is ${allowed.joinToString(" or ")}" }
        return value
    }

    fun selectedCheck(text: String): SelectedCheck = SelectedCheck.of(text)
        ?: throw IllegalArgumentException("'check' is '$text'; it is ${SelectedCheck.entries.joinToString { it.key }}")

    /** Strips formatting codes so catalog values, which XaliMenu shows verbatim, contain plain text only. */
    fun plain(text: String): String = PLAIN.serialize(text.toComponent())
}

/**
 * XaliMenu catalogs and conditions for friend menus.
 *
 * Catalogs:
 * - `xalifriends:friends` (optional `filter`: `all`, `online`, `offline`, `favorites`)
 * - `xalifriends:requests` (optional `repeat`: 1..9, repeating each request so a `pages.matrix` row can hold head + buttons)
 *
 * Conditions:
 * - `xalifriends:setting` (`setting`, `value`)
 * - `xalifriends:has-requests`
 * - `xalifriends:selected` (`check`: `present`, `favorite`, `jumpable`, `online`)
 */
class FriendMenuExtensions(private val plugin: XaliFriends, private val api: XaliMenuApi) {
    fun register() {
        api.registerCatalog(plugin, FriendMenuKinds.FRIENDS_CATALOG, FRIENDS_VALUES, mapOf("filter" to FriendFilter.ALL.key), CatalogType { settings ->
            FriendsCatalog(plugin, FriendMenuKinds.filter(settings.string("filter", FriendFilter.ALL.key)))
        })
        api.registerCatalog(plugin, FriendMenuKinds.REQUESTS_CATALOG, REQUESTS_VALUES, mapOf("repeat" to "1"), CatalogType { settings ->
            RequestsCatalog(plugin, FriendMenuKinds.repeat(settings.int("repeat", 1)))
        })
        api.registerCondition(plugin, FriendMenuKinds.SETTING_CONDITION, ConditionType { settings ->
            val key = FriendActionKinds.setting(settings.requireString("setting"))
            val expected = FriendMenuKinds.settingValue(key, settings.string("value", key.defaultConditionValue))
            SettingCondition(plugin, key, expected)
        })
        api.registerCondition(plugin, FriendMenuKinds.HAS_REQUESTS_CONDITION, ConditionType {
            object : Condition {
                override fun test(ctx: MenuContext): Boolean = plugin.cache.get(ctx.player.uniqueId)?.requests?.isNotEmpty() == true
            }
        })
        api.registerCondition(plugin, FriendMenuKinds.SELECTED_CONDITION, ConditionType { settings ->
            SelectedCondition(plugin, FriendMenuKinds.selectedCheck(settings.requireString("check")))
        })
    }

    private class FriendsCatalog(private val plugin: XaliFriends, private val filter: FriendFilter) : Catalog {
        override fun elements(ctx: MenuContext): List<Map<String, String>> {
            val viewer = ctx.player
            val snapshot = plugin.cache.get(viewer.uniqueId) ?: return []
            val view = plugin.presentation
            val link = plugin.link
            val canJumpGlobally = link != null && plugin.config.data.proxy.jump && viewer.hasPermission(mc.xalitoria.friends.paper.data.constants.Permissions.JUMP)
            val viewerId = viewer.uniqueId
            val canBypassVanish = viewer.hasPermission(mc.xalitoria.friends.paper.data.constants.Permissions.VANISH_BYPASS)
            val viewerSeesVanished = viewer.seesVanished()
            val viewerServer = if (canJumpGlobally) link?.serverOf(viewerId, viewerId, canBypassVanish, viewerSeesVanished) else null
            val plainOnline = FriendMenuKinds.plain(view.onlineWord(true))
            val plainOffline = FriendMenuKinds.plain(view.onlineWord(false))
            val plainNoStatus = FriendMenuKinds.plain(plugin.messages.words.noStatus)
            val plainHidden = FriendMenuKinds.plain(plugin.messages.words.hidden)
            val plainLastSeenHidden = FriendMenuKinds.plain(plugin.messages.words.lastSeenHidden)

            // Resolve online + server once per friend, then sort and build catalog entries.
            val friends = snapshot.friends
            val onlineByUuid = HashMap<java.util.UUID, Boolean>(friends.size * 2)
            val rawServerByUuid = HashMap<java.util.UUID, String?>(friends.size * 2)
            val chat = plugin.chat
            for (entry in friends) {
                val friend = entry.profile
                val local = plugin.bukkitServer.getPlayer(friend.uuid)
                val rawServer = if (link != null) link.serverOf(friend.uuid, viewerId, canBypassVanish, viewerSeesVanished) else null
                val isOnline = when {
                    local != null -> plugin.vanish.canSee(viewer, local)
                    link != null -> rawServer != null
                    chat != null -> chat.isOnline(friend.name, viewer)
                    else -> false
                }
                onlineByUuid[friend.uuid] = isOnline
                rawServerByUuid[friend.uuid] = rawServer
            }

            val sorted = friends.sortedWith(
                compareByDescending<mc.xalitoria.friends.paper.data.model.FriendEntry> { it.favorite }
                    .thenByDescending { onlineByUuid[it.profile.uuid] == true }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.profile.name },
            )

            val out = ArrayList<Map<String, String>>(sorted.size)
            for (entry in sorted) {
                val friend = entry.profile
                val online = onlineByUuid[friend.uuid] == true
                val matches = when (filter) {
                    FriendFilter.ALL -> true
                    FriendFilter.ONLINE -> online
                    FriendFilter.OFFLINE -> !online
                    FriendFilter.FAVORITES -> entry.favorite
                }
                if (!matches) continue
                val rawServer = rawServerByUuid[friend.uuid]
                val shownServer = if (online && friend.settings.showServer && rawServer != null && link != null) link.displayName(rawServer) else ""
                val seen = when {
                    online -> if (shownServer.isEmpty()) plainOnline else FriendMenuKinds.plain("${plugin.messages.words.online} ${plugin.messages.words.onServer(plugin.filler, shownServer)}")
                    !friend.settings.showLastSeen -> plainLastSeenHidden
                    else -> FriendMenuKinds.plain(view.lastSeen(friend))
                }
                val lastSeenDate = if (friend.settings.showLastSeen) FriendMenuKinds.plain(view.date(friend.lastSeen)) else plainHidden
                val jumpable = canJumpGlobally && online && friend.settings.jump && rawServer != null && rawServer != viewerServer
                out.add(
                    mapOf(
                        "name" to friend.name,
                        "uuid" to friend.uuid.toString(),
                        "status" to if (friend.status == null) plainNoStatus else FriendMenuKinds.plain(friend.status),
                        "online" to online.toString(),
                        "state" to if (online) plainOnline else plainOffline,
                        "seen" to seen,
                        "last_seen" to lastSeenDate,
                        "server" to shownServer,
                        "jumpable" to jumpable.toString(),
                        "since" to view.date(entry.since),
                        "favorite" to entry.favorite.toString(),
                        "star" to if (entry.favorite) "★ " else "",
                    ),
                )
            }
            return out
        }
    }

    private class RequestsCatalog(private val plugin: XaliFriends, private val repeat: Int) : Catalog {
        override fun elements(ctx: MenuContext): List<Map<String, String>> {
            val snapshot = plugin.cache.get(ctx.player.uniqueId) ?: return []
            val view = plugin.presentation
            val requests = plugin.listings.requests(snapshot)
            if (requests.isEmpty()) return []
            return buildList(requests.size * repeat) {
                for (entry in requests) {
                    val element = mapOf(
                        "name" to entry.profile.name,
                        "uuid" to entry.profile.uuid.toString(),
                        "date" to view.date(entry.date),
                    )
                    repeat(repeat) { add(element) }
                }
            }
        }
    }

    private class SettingCondition(private val plugin: XaliFriends, private val key: SettingKey, private val expected: String) : Condition {
        override fun test(ctx: MenuContext): Boolean {
            val viewer = ctx.player
            val stored = plugin.cache.get(viewer.uniqueId)?.settings ?: return false
            val effective = plugin.service.effectiveSettings(viewer, stored)
            if (effective != stored) plugin.service.scheduleLockedSync(viewer)
            return effective.stateOf(key) == expected
        }
    }

    private class SelectedCondition(private val plugin: XaliFriends, private val check: SelectedCheck) : Condition {
        override fun test(ctx: MenuContext): Boolean {
            val viewer = ctx.player
            val entry = plugin.listings.selected(viewer) ?: return false
            return when (check) {
                SelectedCheck.PRESENT -> true
                SelectedCheck.FAVORITE -> entry.favorite
                SelectedCheck.JUMPABLE -> plugin.service.canJump(viewer, entry.profile)
                SelectedCheck.ONLINE -> plugin.presentation.isOnline(viewer, entry.profile)
            }
        }
    }

    private companion object {
        val FRIENDS_VALUES = mapOf(
            "name" to "Notch",
            "uuid" to "069a79f4-44e9-4726-a5be-fca90e38aaf5",
            "status" to "Mining",
            "online" to "true",
            "state" to "Online",
            "seen" to "Online on Survival",
            "last_seen" to "2026-11-21 21:00:21",
            "server" to "Survival",
            "jumpable" to "true",
            "since" to "2026-11-01 12:00:00",
            "favorite" to "true",
            "star" to "★ ",
        )
        val REQUESTS_VALUES = mapOf(
            "name" to "Alex",
            "uuid" to "ec561538-f3fd-461d-aff5-086b22154bce",
            "date" to "2026-11-20 18:30:00",
        )
    }
}
