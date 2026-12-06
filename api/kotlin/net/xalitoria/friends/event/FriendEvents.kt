package net.xalitoria.friends.event

import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.UUID

/**
 * Base class for all XaliFriends Bukkit events.
 *
 * Events are fired asynchronously (`Event(true)`) from database/command coroutines so gameplay threads are never blocked.
 * Listeners that touch the world or inventory must schedule onto the player's entity/region scheduler.
 *
 * Every concrete event exposes simple Java getters (`getPlayer()`, `getTargetName()`, `getTargetUuid()`, etc.)
 * designed to work seamlessly with both Java/Kotlin listeners and ConditionalEvents `custom_event_data`.
 */
abstract class FriendEvent(val player: Player, async: Boolean) : Event(async) {
    /** UUID of [player], the actor who initiated the friend action. */
    fun getActorUuid(): UUID = player.uniqueId

    /** Username of [player], the actor who initiated the friend action. */
    fun getActorName(): String = player.name
}

/** Base class for cancellable XaliFriends events with an optional custom cancel message. */
abstract class CancellableFriendEvent(player: Player, async: Boolean) : FriendEvent(player, async), Cancellable {
    private var canceled = false
    private var reason = ""

    override fun isCancelled(): Boolean = canceled

    override fun setCancelled(cancel: Boolean) {
        canceled = cancel
    }

    /** Optional feedback sent to [player] if canceled; leave empty to suppress any default message (e.g. when ConditionalEvents sends its own). */
    fun getCancelReason(): String = reason

    /** Sets the optional feedback message sent to [player] when canceled; null clears it. */
    fun setCancelReason(reason: String?) {
        this.reason = reason ?: ""
    }
}

/** Fired before [player] sends a friend request to [targetUuid] ([targetName]). Cancel to prevent sending. */
class FriendRequestSendEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/** Fired before [player] accepts a friend request from [targetUuid] ([targetName]). Cancel to stop acceptance. */
class FriendRequestAcceptEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/** Fired before [player] denies a friend request from [targetUuid] ([targetName]). Cancel to keep the request pending. */
class FriendRequestDenyEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/** Fired before [player] removes [targetUuid] ([targetName]) from their friends list. Cancel to keep the friendship. */
class FriendRemoveEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/** Fired before [player] toggles favorite status for [targetUuid] ([targetName]). [favorite] is the resulting state. */
class FriendFavoriteToggleEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
    val favorite: Boolean,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/**
 * Fired before [player] changes a personal setting via `/friend toggle` or the settings menu.
 *
 * [setting] is the canonical key (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`);
 * [oldValue] and [newValue] are fixed machine values (`on`/`off`, or `everyone`/`friends`/`nobody`).
 */
class FriendSettingToggleEvent(
    player: Player,
    val setting: String,
    val oldValue: String,
    val newValue: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/**
 * Fired before [player] changes or clears their status text.
 * [oldStatus] and [newStatus] are empty strings when unset (never null, for safe placeholder capture).
 */
class FriendStatusChangeEvent(
    player: Player,
    val oldStatus: String,
    private var updatedStatus: String,
) : CancellableFriendEvent(player, true) {
    /** Returns the pending status text (empty string when clearing status). */
    fun getNewStatus(): String = updatedStatus

    /** Replaces the pending status text; null clears it to an empty string. */
    fun setNewStatus(status: String?) {
        updatedStatus = status ?: ""
    }

    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/** Fired before [player] jumps to [targetUuid] ([targetName]) on [targetServer] via the Velocity proxy. */
class FriendJumpEvent(
    player: Player,
    val targetUuid: UUID,
    val targetName: String,
    val targetServer: String,
) : CancellableFriendEvent(player, true) {
    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}

/**
 * Fired before [player] is notified that their friend [friendUuid] ([friendName]) [joined] or left the network.
 * Cancel to suppress the join/leave notification for this viewer.
 */
class FriendOnlineNotifyEvent(
    player: Player,
    val friendUuid: UUID,
    val friendName: String,
    val joined: Boolean,
    async: Boolean,
) : CancellableFriendEvent(player, async) {
    constructor(player: Player, friendUuid: UUID, friendName: String, joined: Boolean) :
        this(player, friendUuid, friendName, joined, true)

    override fun getHandlers(): HandlerList = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = handlerList
    }
}
