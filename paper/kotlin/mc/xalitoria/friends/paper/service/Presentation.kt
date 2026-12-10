package mc.xalitoria.friends.paper.service

import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.model.Settings
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.data.model.Profile
import org.bukkit.entity.Player
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** How the data reads to a player: dates, who is online, and the words for a setting. Shared by the commands and the menus. */
class Presentation(private val plugin: FriendsRuntime) {
    @Volatile
    private var cachedFormat: Pair<String, DateTimeFormatter> = "" to DateTimeFormatter.ISO_LOCAL_DATE_TIME

    private val words get() = plugin.messages.words

    fun date(date: Instant?): String {
        if (date == null) return words.never
        val wanted = plugin.config.data.dateFormat
        val current = cachedFormat
        val formatter = if (current.first == wanted) current.second else {
            runCatching { DateTimeFormatter.ofPattern(wanted) }
                .getOrDefault(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .also { cachedFormat = wanted to it }
        }
        return formatter.format(date.atZone(ZoneId.systemDefault()))
    }

    /**
     * Whether [friend] is online on this server or behind Velocity/XaliChat and visible to [viewer],
     * respecting staff vanish plugins (PremiumVanish, SuperVanish, Essentials, CMI, and metadata).
     */
    fun isOnline(viewer: Player?, friend: Profile): Boolean {
        val local = plugin.bukkitServer.getPlayer(friend.uuid)
        if (local != null) return plugin.vanish.canSee(viewer, local)
        // Velocity's ProxyLink holds authoritative per-viewer vanish state (including layered PV levels and backend vanish).
        val link = plugin.link
        if (link != null) return link.isOnline(friend.uuid, viewer)
        val chat = plugin.chat
        if (chat != null) return chat.isOnline(friend.name, viewer)
        return false
    }

    /** The server [friend] is on, as players read it; empty when it isn't known, they are hidden from [viewer], or they keep it to themselves. */
    fun server(friend: Profile, viewer: Player? = null): String {
        if (!plugin.service.effectiveSettings(friend).showServer || !isOnline(viewer, friend)) return ""
        val link = plugin.link ?: return ""
        return link.serverOf(friend.uuid, viewer)?.let(link::displayName).orEmpty()
    }

    /** "Online", and where when that is known. */
    fun online(friend: Profile, viewer: Player? = null): String {
        val server = server(friend, viewer)
        return if (server.isEmpty()) words.online else "${words.online} ${words.onServer(plugin.filler, server)}"
    }

    fun onlineWord(online: Boolean): String = if (online) words.online else words.offline

    /** "Last seen: <date>", or that it's hidden when the friend chose to hide it. */
    fun lastSeen(friend: Profile): String =
        if (plugin.service.effectiveSettings(friend).showLastSeen) words.lastSeen(plugin.filler, date(friend.lastSeen)) else words.lastSeenHidden

    /** Just the last-seen date (or `words.hidden` when hidden, `words.never` when never recorded). */
    fun lastSeenDate(friend: Profile): String =
        if (plugin.service.effectiveSettings(friend).showLastSeen) date(friend.lastSeen) else words.hidden

    fun status(profile: Profile): String = profile.status ?: words.noStatus

    fun toggle(on: Boolean): String = words.toggle.get(on).orEmpty()

    fun messages(privacy: MessagePrivacy): String = when (privacy) {
        MessagePrivacy.ENABLED -> words.everyone
        MessagePrivacy.FRIENDS_ONLY -> words.friendsOnly
        MessagePrivacy.DISABLED -> words.nobody
    }

    /** Localized word for [key] from [settings], shared by `/friend toggle` feedback and placeholders. */
    fun setting(settings: Settings, key: SettingKey): String = when (key) {
        SettingKey.INVITES -> toggle(settings.invites)
        SettingKey.NOTIFICATIONS -> toggle(settings.notifications)
        SettingKey.MESSAGES -> messages(settings.messages)
        SettingKey.LAST_SEEN -> toggle(settings.showLastSeen)
        SettingKey.JUMP -> toggle(settings.jump)
        SettingKey.SERVER -> toggle(settings.showServer)
        SettingKey.ALERT -> toggle(settings.alert)
    }
}
