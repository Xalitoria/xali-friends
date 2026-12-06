package mc.xalitoria.friends.paper.data.model

import com.xalitoria.friends.model.Settings
import java.time.Instant
import java.util.UUID

/** A row of the player table. */
data class Profile(
    val uuid: UUID,
    val name: String,
    val settings: Settings,
    val lastSeen: Instant?,
    val status: String?,
)

/** One accepted friend entry with its [profile], per-owner [favorite] flag, and friendship timestamp. */
data class FriendEntry(val profile: Profile, val favorite: Boolean, val since: Instant)

/** One pending incoming friend request with the requester's [profile] and creation [date]. */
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
