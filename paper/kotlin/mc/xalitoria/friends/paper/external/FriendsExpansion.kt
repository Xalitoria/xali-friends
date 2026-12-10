package mc.xalitoria.friends.paper.external

import com.xalitoria.util.message.verbatim
import com.xalitoria.friends.model.SettingKey
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.data.model.RequestEntry
import mc.xalitoria.friends.paper.data.model.Snapshot
import mc.xalitoria.friends.paper.service.Listings
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player

/**
 * `%xfriends_...%`, which is what the friend menus are drawn from.
 *
 * `friends`, `online`, `requests`, `status` and the `setting_` ones answer for any player: for one who is not online here from what
 * the database held of them when it was last read in the background (empty until the first read is done). The others are about
 * the menu a player has open, and are empty for a player who is not online here.
 *
 * - `name`: the player's own name.
 * - `friends`, `online`, `requests`: counts. `status`: the player's own status (or `words.no-status`); `status_raw` is empty when unset.
 * - `page_friends`, `pages_friends`, `page_requests`, `pages_requests`: the page the player's menu is on, and how many there are.
 * - `has_next_friends`, `has_previous_friends`, `has_next_requests`, `has_previous_requests`: true or false.
 * - `setting_invites`, `setting_notifications`, `setting_messages`, `setting_lastseen`, `setting_jump`, `setting_server`, `setting_alert`
 *   (and their [SettingKey] aliases): a setting as a localized word. With `_state` appended (`setting_messages_state`) it returns
 *   a fixed machine value: `on` or `off`, and for `messages` `everyone`, `friends` or `nobody`.
 * - `friend_<n>_<field>`: place n (from 1) of the friends page the player's menu is on. Fields: `present` (true/false),
 *   `name`, `uuid`, `status`, `online` (true/false), `state` (the online/offline word), `seen` (online, and on which
 *   server when it is known and shown, or when they were last seen), `last_seen` (just the last-seen date, or hidden/never),
 *   `server` (empty when unknown), `jumpable` (true/false: the viewer may jump to them now), `since`, `favorite`
 *   (true/false), `marker`, `star` (`favorite-marker` + space for favorites, empty otherwise).
 * - `request_<n>_<field>`: the same for requests, with `present`, `name`, `uuid`, `date`.
 * - `selected_<field>`: the friend picked in the menu, with the fields of a friend.
 *
 * A place with nobody in it answers with nothing (`present` with false), so a menu can leave its slot empty.
 */
class FriendsExpansion(private val plugin: XaliFriends) : PlaceholderExpansion() {
    override fun getIdentifier() = "xfriends"
    override fun getAuthor() = "audizian"
    override fun getVersion() = plugin.pluginMeta.version
    override fun persist() = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        val uuid = player?.uniqueId ?: return ""
        // What the database held of a player who is not online here, as it was last read in the background; empty until that is done.
        val snapshot = plugin.cache.peek(uuid) ?: return ""
        val view = plugin.presentation
        val viewer = player.player
        val key = params.lowercase()

        return when {
            key == "name" -> snapshot.profile.name
            key == "friends" -> snapshot.friends.size.toString()
            key == "online" -> snapshot.friends.count { view.isOnline(viewer, it.profile) }.toString()
            key == "requests" -> snapshot.requests.size.toString()
            key == "status" -> status(snapshot.profile)
            key == "status_raw" -> snapshot.profile.status?.verbatim().orEmpty()
            key.startsWith("setting_") && key.endsWith("_state") ->
                SettingKey.of(key.removePrefix("setting_").removeSuffix("_state"))?.let { settingKey ->
                    effectiveSettings(viewer, snapshot.settings, settingKey).stateOf(settingKey)
                }
            key.startsWith("setting_") ->
                SettingKey.of(key.removePrefix("setting_"))?.let { settingKey ->
                    view.setting(effectiveSettings(viewer, snapshot.settings, settingKey), settingKey)
                }
            // The rest is about the menu a player has open, and a player who is not online here has none.
            isMenu(key) -> if (viewer == null) "" else menu(viewer, snapshot, key)
            else -> null
        }
    }

    /**
     * Effective settings for [key]: if [viewer] is online and lacks permission to change [key], returns `config.yml`'s
     * default immediately and schedules a background DB reset when the stored value differs.
     */
    private fun effectiveSettings(
        viewer: Player?,
        stored: com.xalitoria.friends.model.Settings,
        key: SettingKey,
    ): com.xalitoria.friends.model.Settings {
        if (viewer == null || plugin.service.canToggle(viewer, key)) return stored
        val defaults = plugin.config.data.defaults.settings()
        if (stored.stateOf(key) != defaults.stateOf(key)) plugin.service.scheduleLockedSync(viewer)
        return defaults
    }

    /**
     * What [profile] says they are up to, or `words.no-status`. A player typed it, and what asks for a placeholder may read tags in it,
     * so it carries no formatting of its own.
     */
    private fun status(profile: Profile): String = profile.status?.verbatim() ?: plugin.messages.words.noStatus

    private fun isMenu(key: String): Boolean = MENU_KEYS.any { key.startsWith(it) }

    private fun menu(viewer: Player, snapshot: Snapshot, key: String): String? {
        val listings = plugin.listings
        val state = plugin.cache.state(viewer.uniqueId)
        return when {
            key == "page_friends" -> listings.pageBounds(snapshot, Listings.Kind.FRIENDS, state.friendsPage + 1).first.toString()
            key == "pages_friends" -> listings.pageBounds(snapshot, Listings.Kind.FRIENDS, state.friendsPage + 1).second.toString()
            key == "page_requests" -> listings.pageBounds(snapshot, Listings.Kind.REQUESTS, state.requestsPage + 1).first.toString()
            key == "pages_requests" -> listings.pageBounds(snapshot, Listings.Kind.REQUESTS, state.requestsPage + 1).second.toString()
            key.startsWith("has_") -> hasPage(key.removePrefix("has_"), viewer, snapshot)
            key.startsWith("friend_") -> place(key.removePrefix("friend_"))?.let {
                friendField(viewer, listings.friendAt(viewer, it.index), it.field)
            }
            key.startsWith("request_") -> place(key.removePrefix("request_"))?.let {
                requestField(listings.requestAt(viewer, it.index), it.field)
            }
            key.startsWith("selected_") -> friendField(viewer, listings.selected(viewer), key.removePrefix("selected_"))
            else -> null
        }
    }

    /** `next_friends` and the like: whether the viewer's menu has a page that way. */
    private fun hasPage(rest: String, viewer: Player, snapshot: Snapshot): String? {
        val listings = plugin.listings
        val state = plugin.cache.state(viewer.uniqueId)
        val move = rest.substringBefore('_')
        val kind = Listings.Kind.of(rest.substringAfter('_', "")) ?: return null
        val page = (if (kind == Listings.Kind.FRIENDS) state.friendsPage else state.requestsPage) + 1
        val [currentPage, totalPages] = listings.pageBounds(snapshot, kind, page)
        return when (move) {
            "next" -> (currentPage < totalPages).toString()
            "previous" -> (currentPage > 1).toString()
            else -> null
        }
    }

    private companion object {
        val MENU_KEYS: List<String> = ["page_", "pages_", "has_", "friend_", "request_", "selected_"]
    }

    private class Place(val index: Int, val field: String)

    /** `3_name` as place 3 and the field `name`. */
    private fun place(rest: String): Place? {
        val index = rest.substringBefore('_').toIntOrNull() ?: return null
        return Place(index, rest.substringAfter('_', ""))
    }

    private fun friendField(viewer: Player, entry: FriendEntry?, field: String): String? {
        val view = plugin.presentation
        val words = plugin.messages.words
        if (field == "present") return (entry != null).toString()
        if (entry == null) return ""
        val friend: Profile = entry.profile
        return when (field) {
            "name" -> friend.name
            "uuid" -> friend.uuid.toString()
            "status" -> status(friend)
            "online" -> view.isOnline(viewer, friend).toString()
            "state" -> view.onlineWord(view.isOnline(viewer, friend))
            "seen" -> if (view.isOnline(viewer, friend)) view.online(friend, viewer) else view.lastSeen(friend)
            "last_seen" -> view.lastSeenDate(friend)
            "server" -> view.server(friend, viewer)
            "jumpable" -> plugin.service.canJump(viewer, friend).toString()
            "since" -> view.date(entry.since)
            "favorite" -> entry.favorite.toString()
            "marker" -> if (entry.favorite) words.favoriteMarker else words.plainMarker
            "star" -> if (entry.favorite) "${words.favoriteMarker} " else ""
            else -> null
        }
    }

    private fun requestField(entry: RequestEntry?, field: String): String? {
        if (field == "present") return (entry != null).toString()
        if (entry == null) return ""
        return when (field) {
            "name" -> entry.profile.name
            "uuid" -> entry.profile.uuid.toString()
            "date" -> plugin.presentation.date(entry.date)
            else -> null
        }
    }
}
