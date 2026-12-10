package net.xalitoria.friends

import java.time.Instant
import java.util.Objects
import java.util.UUID

/**
 * Immutable snapshot of a player's XaliFriends profile and privacy settings, safe to share across plugin class loaders.
 *
 * Uses only JDK types so Java and Kotlin plugins with their own Kotlin runtime never hit a LinkageError.
 */
class FriendProfile(
    val uuid: UUID,
    val name: String,
    val status: String,
    val lastSeen: Instant?,
    val invitesEnabled: Boolean,
    val notificationsEnabled: Boolean,
    /** Fixed privacy level name: `"everyone"`, `"friends"`, or `"nobody"`. */
    val messagePrivacy: String,
    val showLastSeen: Boolean,
    val jumpEnabled: Boolean,
    val showServer: Boolean,
    val alertEnabled: Boolean,
) {
    constructor(
        uuid: UUID,
        name: String,
        status: String,
        lastSeen: Instant?,
        invitesEnabled: Boolean,
        notificationsEnabled: Boolean,
        messagePrivacy: String,
        showLastSeen: Boolean,
        jumpEnabled: Boolean,
        showServer: Boolean,
    ) : this(uuid, name, status, lastSeen, invitesEnabled, notificationsEnabled, messagePrivacy, showLastSeen, jumpEnabled, showServer, true)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FriendProfile) return false
        return uuid == other.uuid &&
            name == other.name &&
            status == other.status &&
            lastSeen == other.lastSeen &&
            invitesEnabled == other.invitesEnabled &&
            notificationsEnabled == other.notificationsEnabled &&
            messagePrivacy == other.messagePrivacy &&
            showLastSeen == other.showLastSeen &&
            jumpEnabled == other.jumpEnabled &&
            showServer == other.showServer &&
            alertEnabled == other.alertEnabled
    }

    override fun hashCode(): Int = Objects.hash(
        uuid, name, status, lastSeen, invitesEnabled, notificationsEnabled, messagePrivacy, showLastSeen, jumpEnabled, showServer, alertEnabled,
    )

    override fun toString(): String =
        "FriendProfile(uuid=$uuid, name=$name, status=$status, invites=$invitesEnabled, notifications=$notificationsEnabled, messages=$messagePrivacy, alert=$alertEnabled)"
}
