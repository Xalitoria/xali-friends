package mc.xalitoria.friends.paper.service

import com.xalitoria.util.message.Pager
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.RequestEntry
import mc.xalitoria.friends.paper.data.model.Snapshot
import org.bukkit.entity.Player
import java.util.UUID

/** The friends and requests in the order the menus and `/friend list` show them, paged via [Pager]. */
class Listings(private val plugin: FriendsRuntime) {
    enum class Kind(val key: String) {
        FRIENDS("friends"),
        REQUESTS("requests");

        companion object {
            fun of(input: String): Kind? = entries.firstOrNull { it.key.equals(input.trim(), ignoreCase = true) }
        }
    }

    enum class Move(val key: String) {
        NEXT("next"),
        PREVIOUS("previous"),
        FIRST("first");

        companion object {
            fun of(input: String): Move? = entries.firstOrNull { it.key.equals(input.trim(), ignoreCase = true) }
        }
    }

    /** Favorites first, then those online, then by name. */
    fun friends(viewer: Player?, snapshot: Snapshot): List<FriendEntry> {
        val online = HashMap<UUID, Boolean>(snapshot.friends.size * 2)
        for (entry in snapshot.friends) online[entry.profile.uuid] = plugin.presentation.isOnline(viewer, entry.profile)
        return snapshot.friends.sortedWith(
            compareByDescending<FriendEntry> { it.favorite }
                .thenByDescending { online[it.profile.uuid] == true }
                .thenBy { it.profile.name.lowercase() },
        )
    }

    fun requests(snapshot: Snapshot): List<RequestEntry> = snapshot.requests

    /** 1-based [Pager] over [viewer]'s sorted friends list, with [Pager.currentPage] clamped to `1..totalPages`. */
    fun friendsPager(
        viewer: Player?,
        snapshot: Snapshot,
        page: Int,
        perPage: Int = friendsPerPage(),
    ): Pager<FriendEntry> = paged(friends(viewer, snapshot).toTypedArray(), page, perPage)

    /** 1-based [Pager] over [snapshot]'s pending requests, with [Pager.currentPage] clamped to `1..totalPages`. */
    fun requestsPager(
        snapshot: Snapshot,
        page: Int,
        perPage: Int = requestsPerPage(),
    ): Pager<RequestEntry> = paged(requests(snapshot).toTypedArray(), page, perPage)

    /** 1-based [Pager] for [snapshot]'s menu page metadata (unsorted for friends when only page counts/bounds are needed). */
    fun menuPager(snapshot: Snapshot, kind: Kind, page: Int): Pager<*> = when (kind) {
        Kind.FRIENDS -> paged(snapshot.friends.toTypedArray(), page, friendsPerPage())
        Kind.REQUESTS -> paged(snapshot.requests.toTypedArray(), page, requestsPerPage())
    }

    /** Turns [uuid]'s friends or requests menu page according to [move]. */
    fun turnPage(uuid: UUID, kind: Kind, move: Move) {
        val snapshot = plugin.cache.get(uuid) ?: return
        val state = plugin.cache.state(uuid)
        val currentOneBased = (if (kind == Kind.FRIENDS) state.friendsPage else state.requestsPage) + 1
        val pager = menuPager(snapshot, kind, currentOneBased)
        val nextOneBased = when (move) {
            Move.NEXT -> (pager.currentPage + 1).coerceAtMost(pager.totalPages)
            Move.PREVIOUS -> (pager.currentPage - 1).coerceAtLeast(1)
            Move.FIRST -> 1
        }
        val nextZeroBased = nextOneBased - 1
        if (kind == Kind.FRIENDS) state.friendsPage = nextZeroBased else state.requestsPage = nextZeroBased
    }

    fun friendsPerPage(): Int = plugin.config.data.friendsPerPage().coerceAtLeast(1)

    fun requestsPerPage(): Int = plugin.config.data.requestsPerPage().coerceAtLeast(1)

    /** The friend in place [index] (from 1) of the page [viewer]'s menu is on. */
    fun friendAt(viewer: Player, index: Int): FriendEntry? {
        val snapshot = plugin.cache.get(viewer.uniqueId) ?: return null
        val page = plugin.cache.state(viewer.uniqueId).friendsPage + 1
        return friendsPager(viewer, snapshot, page).getPage().getOrNull(index - 1)
    }

    fun requestAt(viewer: Player, index: Int): RequestEntry? {
        val snapshot = plugin.cache.get(viewer.uniqueId) ?: return null
        val page = plugin.cache.state(viewer.uniqueId).requestsPage + 1
        return requestsPager(snapshot, page).getPage().getOrNull(index - 1)
    }

    /** The friend [viewer] selected in the menu, if they still are friends. */
    fun selected(viewer: Player): FriendEntry? {
        val uuid: UUID = plugin.cache.state(viewer.uniqueId).selected ?: return null
        return plugin.cache.get(viewer.uniqueId)?.friends?.firstOrNull { it.profile.uuid == uuid }
    }

    /** Builds a 1-based [Pager] over [elements] with [Pager.currentPage] clamped to `1..totalPages`. */
    inline fun <reified T> pagerOf(elements: List<T>, page: Int, perPage: Int): Pager<T> =
        Pager(perPage.coerceAtLeast(1), page, *elements.toTypedArray()).apply {
            currentPage = page.coerceIn(1, totalPages)
        }

    private fun <T> paged(elements: Array<T>, page: Int, perPage: Int): Pager<T> =
        Pager(perPage.coerceAtLeast(1), page, *elements).apply {
            currentPage = page.coerceIn(1, totalPages)
        }
}
