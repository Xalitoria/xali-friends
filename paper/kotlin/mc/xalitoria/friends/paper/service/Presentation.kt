package mc.xalitoria.friends.paper.service

import com.xalitoria.util.bukkit.isVisibleTo
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.data.model.SettingState
import org.bukkit.entity.Player
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** How the data reads to a player: dates, who is online, and the words for a setting. Shared by the commands and the menus. */
class Presentation(private val plugin: XaliFriends) {
    private var pattern = ""
    private var formatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    private val words get() = plugin.messageConfig.data.words

    fun date(date: Instant?): String {
        if (date == null) return words.never
        val wanted = plugin.config.data.dateFormat
        if (wanted != pattern) {
            formatter = runCatching { DateTimeFormatter.ofPattern(wanted) }.getOrDefault(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            pattern = wanted
        }
        return formatter.format(date.atZone(ZoneId.systemDefault()))
    }

    /** Whether [friend] is online on this server or, with the proxy plugin or XaliChat, anywhere behind the proxy, and visible to [viewer]. */
    fun isOnline(viewer: Player?, friend: Profile): Boolean {
        val local = plugin.server.getPlayer(friend.uuid)
        if (local != null) return local.isVisibleTo(viewer)
        val chat = plugin.chat
        if (chat != null) {
            if (chat.isOnline(friend.name, viewer)) return true
            if (chat.isOnline(friend.name, null)) return false
        }
        return plugin.link?.isOnline(friend.uuid, viewer) == true
    }

    /** The server [friend] is on, as players read it; empty when it isn't known, they are hidden from [viewer], or they keep it to themselves. */
    fun server(friend: Profile, viewer: Player? = null): String {
        if (!friend.settings.showServer || !isOnline(viewer, friend)) return ""
        val link = plugin.link ?: return ""
        return link.serverOf(friend.uuid, viewer)?.let(link::displayName).orEmpty()
    }

    /** "Online", and where when that is known. */
    fun online(friend: Profile, viewer: Player? = null): String {
        val server = server(friend, viewer)
        return if (server.isEmpty()) words.online else "${words.online} ${words.onServer(server)}"
    }

    fun onlineWord(online: Boolean): String = if (online) words.online else words.offline

    /** "Last seen: <date>", or that it's hidden when the friend chose to hide it. */
    fun lastSeen(friend: Profile): String =
        if (friend.settings.showLastSeen) words.lastSeen(date(friend.lastSeen)) else words.lastSeenHidden

    /** Just the last-seen date (or `words.hidden` when hidden, `words.never` when never recorded). */
    fun lastSeenDate(friend: Profile): String =
        if (friend.settings.showLastSeen) date(friend.lastSeen) else words.hidden

    fun status(profile: Profile): String = profile.status ?: words.noStatus

    fun toggle(on: Boolean): String = if (on) words.on else words.off

    fun messages(state: SettingState): String = when (state) {
        SettingState.ENABLED -> words.everyone
        SettingState.FRIENDS_ONLY -> words.friendsOnly
        SettingState.DISABLED -> words.nobody
    }
}
