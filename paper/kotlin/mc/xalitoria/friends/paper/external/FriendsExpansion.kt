package mc.xalitoria.friends.paper.external

import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.data.model.RequestEntry
import mc.xalitoria.friends.paper.data.model.SettingState
import mc.xalitoria.friends.paper.data.model.Snapshot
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
 * - `setting_invites`, `setting_notifies`, `setting_msgs`, `setting_lastseen`, `setting_jump`, `setting_server`: a setting as a word.
 *   With `_state` after the name (`setting_msgs_state`) it is the same in a fixed form that a menu can test: `on` or `off`, and
 *   for `msgs` `everyone`, `friends` or `nobody`.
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
            key == "status" -> view.status(snapshot.profile)
            key == "status_raw" -> snapshot.profile.status.orEmpty()
            key.startsWith("setting_") && key.endsWith("_state") -> when (key.removePrefix("setting_").removeSuffix("_state")) {
                "invites" -> state(snapshot.settings.invites)
                "notifies" -> state(snapshot.settings.notifies)
                "msgs" -> when (snapshot.settings.msgs) {
                    SettingState.ENABLED -> "everyone"
                    SettingState.FRIENDS_ONLY -> "friends"
                    SettingState.DISABLED -> "nobody"
                }
                "lastseen" -> state(snapshot.settings.showLastSeen)
                "jump" -> state(snapshot.settings.jump)
                "server" -> state(snapshot.settings.showServer)
                else -> null
            }
            key.startsWith("setting_") -> when (key.removePrefix("setting_")) {
                "invites" -> view.toggle(snapshot.settings.invites)
                "notifies" -> view.toggle(snapshot.settings.notifies)
                "msgs" -> view.messages(snapshot.settings.msgs)
                "lastseen" -> view.toggle(snapshot.settings.showLastSeen)
                "jump" -> view.toggle(snapshot.settings.jump)
                "server" -> view.toggle(snapshot.settings.showServer)
                else -> null
            }
            // The rest is about the menu a player has open, and a player who is not online here has none.
            isMenu(key) -> if (viewer == null) "" else menu(viewer, snapshot, key)
            else -> null
        }
    }

    private fun state(on: Boolean): String = if (on) "on" else "off"

    private fun isMenu(key: String): Boolean = MENU_KEYS.any { key.startsWith(it) }

    private fun menu(viewer: Player, snapshot: Snapshot, key: String): String? {
        val listings = plugin.listings
        val state = plugin.cache.state(viewer.uniqueId)
        return when {
            key == "page_friends" -> (listings.clamp(state.friendsPage, snapshot.friends.size, listings.friendsPerPage()) + 1).toString()
            key == "pages_friends" -> listings.pages(snapshot.friends.size, listings.friendsPerPage()).toString()
            key == "page_requests" -> (listings.clamp(state.requestsPage, snapshot.requests.size, listings.requestsPerPage()) + 1).toString()
            key == "pages_requests" -> listings.pages(snapshot.requests.size, listings.requestsPerPage()).toString()
            key.startsWith("has_") -> hasPage(key.removePrefix("has_"), viewer, snapshot.friends.size, snapshot.requests.size)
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
    private fun hasPage(rest: String, viewer: Player, friends: Int, requests: Int): String? {
        val listings = plugin.listings
        val state = plugin.cache.state(viewer.uniqueId)
        val move = rest.substringBefore('_')
        val friendsList = when (rest.substringAfter('_', "")) {
            "friends" -> true
            "requests" -> false
            else -> return null
        }
        val size = if (friendsList) friends else requests
        val perPage = if (friendsList) listings.friendsPerPage() else listings.requestsPerPage()
        val current = if (friendsList) state.friendsPage else state.requestsPage
        val page = listings.clamp(current, size, perPage)
        return when (move) {
            "next" -> (page + 1 < listings.pages(size, perPage)).toString()
            "previous" -> (page > 0).toString()
            else -> null
        }
    }

    private companion object {
        val MENU_KEYS = listOf("page_", "pages_", "has_", "friend_", "request_", "selected_")
    }

    private class Place(val index: Int, val field: String)

    /** `3_name` as place 3 and the field `name`. */
    private fun place(rest: String): Place? {
        val index = rest.substringBefore('_').toIntOrNull() ?: return null
        return Place(index, rest.substringAfter('_', ""))
    }

    private fun friendField(viewer: Player, entry: FriendEntry?, field: String): String? {
        val view = plugin.presentation
        val words = plugin.messageConfig.data.words
        if (field == "present") return (entry != null).toString()
        if (entry == null) return ""
        val friend: Profile = entry.profile
        return when (field) {
            "name" -> friend.name
            "uuid" -> friend.uuid.toString()
            "status" -> view.status(friend)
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
