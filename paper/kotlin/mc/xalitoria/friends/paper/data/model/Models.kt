package mc.xalitoria.friends.paper.data.model

import java.time.Instant
import java.util.UUID

/** Who may send a player private messages; stored as 0, 1 and 2, as the original plugin did. */
enum class SettingState(val id: Int) {
    DISABLED(0),
    FRIENDS_ONLY(1),
    ENABLED(2);

    /** Cycles through the three privacy levels: no one -> friends only -> everyone -> no one. */
    fun toggled(): SettingState = when (this) {
        DISABLED -> FRIENDS_ONLY
        FRIENDS_ONLY -> ENABLED
        ENABLED -> DISABLED
    }

    companion object {
        fun of(id: Int?): SettingState? = entries.firstOrNull { it.id == id }
    }
}

/** What a player chose. */
data class Settings(
    val invites: Boolean = true,
    val notifies: Boolean = true,
    val msgs: SettingState = SettingState.FRIENDS_ONLY,
    val showLastSeen: Boolean = true,
    /** Whether friends may jump to this player's server. */
    val jump: Boolean = true,
    /** Whether friends are told which server this player is on. */
    val showServer: Boolean = true,
)

/** A row of the player table. */
data class Profile(
    val uuid: UUID,
    val name: String,
    val settings: Settings,
    val lastSeen: Instant?,
    val status: String?,
)

data class FriendEntry(val profile: Profile, val favorite: Boolean, val since: Instant)

data class RequestEntry(val profile: Profile, val date: Instant)

/** One player's side of the system: their row, friends and requests, as read from the database. */
class Snapshot(
    val profile: Profile,
    val friends: List<FriendEntry>,
    val requests: List<RequestEntry>,
    val loadedAt: Long = System.currentTimeMillis(),
) {
    val settings: Settings get() = profile.settings
    val friendIds: Set<UUID> = friends.mapTo(HashSet()) { it.profile.uuid }
}
