package mc.xalitoria.friends.paper.service

import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.model.Settings
import com.xalitoria.friends.protocol.Message.Notify
import com.xalitoria.util.paper.seesVanished
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.info
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.paper.message.toSender
import com.xalitoria.util.paper.message.toTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.external.StaffHook
import mc.xalitoria.friends.paper.redis.RedisFriendEvent
import net.xalitoria.friends.event.CancellableFriendEvent
import net.xalitoria.friends.event.FriendFavoriteToggleEvent
import net.xalitoria.friends.event.FriendJumpEvent
import net.xalitoria.friends.event.FriendOnlineNotifyEvent
import net.xalitoria.friends.event.FriendRemoveEvent
import net.xalitoria.friends.event.FriendRequestAcceptEvent
import net.xalitoria.friends.event.FriendRequestDenyEvent
import net.xalitoria.friends.event.FriendRequestSendEvent
import net.xalitoria.friends.event.FriendSettingToggleEvent
import net.xalitoria.friends.event.FriendStatusChangeEvent
import org.bukkit.entity.Player
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * What the friend commands and the menus' actions do. Every method runs off the main thread, fires cancellable
 * `net.xalitoria.friends.event.*` Bukkit events (usable by plugins and ConditionalEvents), tells [actor] how it went,
 * notifies the other player locally/over Velocity/Redis, and dispatches optional outgoing webhooks.
 */
class FriendService(private val plugin: FriendsRuntime) {
    private val msg get() = plugin.messages.friend
    private val cache get() = plugin.cache
    private val view get() = plugin.presentation
    private val pendingLockedSync = ConcurrentHashMap.newKeySet<UUID>()

    /** Whether [player] has permission to change [key]. */
    fun canToggle(player: Player, key: SettingKey): Boolean = player.hasPermission(Permissions.toggle(key))

    /** The settings [player] has permission to change (call on a thread safe for permission checks). */
    fun allowedToggles(player: Player): Set<SettingKey> =
        SettingKey.entries.filterTo(EnumSet.noneOf(SettingKey::class.java)) { canToggle(player, it) }

    /** Returns [stored] with every setting not in [allowed] reset to `config.yml`'s `defaults`. */
    fun effectiveSettings(stored: Settings, allowed: Set<SettingKey>): Settings =
        stored.enforceDefaults(plugin.config.data.defaults.settings()) { it in allowed }

    /** Returns [stored] with every setting [player] cannot toggle reset to `config.yml`'s `defaults`. */
    fun effectiveSettings(player: Player, stored: Settings): Settings =
        effectiveSettings(stored, allowedToggles(player))

    /** Effective settings for [profile]: enforces `config.yml` defaults immediately when that player is online here. */
    fun effectiveSettings(profile: Profile): Settings {
        val online = plugin.bukkitServer.getPlayer(profile.uuid) ?: return profile.settings
        return effectiveSettings(online, profile.settings)
    }

    /**
     * Resets any setting [player] lacks permission to change back to `config.yml`'s `defaults`, persisting to the
     * database, reloading the cache, and notifying Redis when anything changed.
     */
    suspend fun syncLockedSettings(player: Player, allowed: Set<SettingKey> = allowedToggles(player)): Boolean {
        val stored = PlayerRepository.get(player.uniqueId)?.settings ?: return false
        val enforced = effectiveSettings(stored, allowed)
        if (enforced == stored) {
            if (cache.get(player.uniqueId)?.settings != stored) reload(player.uniqueId)
            return false
        }
        PlayerRepository.saveSettings(player.uniqueId, enforced)
        reload(player.uniqueId)
        plugin.redis?.publish(RedisFriendEvent.PROFILE_UPDATED, player.uniqueId, player.name)
        debug("Reset locked settings for {0} to defaults ({1} -> {2})", player.name, stored, enforced)
        return true
    }

    /** Deduplicated async trigger for [syncLockedSettings]; captures [allowed] on the caller's thread. */
    fun scheduleLockedSync(player: Player, allowed: Set<SettingKey> = allowedToggles(player)) {
        val uuid = player.uniqueId
        if (!pendingLockedSync.add(uuid)) return
        plugin.scope.launch(Dispatchers.IO) {
            try {
                syncLockedSettings(player, allowed)
            } catch (e: Exception) {
                plugin.log.fail("Failed to reset locked settings for ${player.name}", e)
            } finally {
                pendingLockedSync.remove(uuid)
            }
        }
    }

    suspend fun add(actor: Player, target: String) = withTarget(actor, target) { me, other ->
        val ownSide = cache.get(actor.uniqueId) ?: return@withTarget
        val otherName = other.name
        if (other.uuid in ownSide.friendIds) return@withTarget actor fail msg.alreadyFriends(plugin.filler, otherName)
        if (ownSide.requests.any { it.profile.uuid == other.uuid }) return@withTarget actor fail msg.alreadyReceived(plugin.filler, otherName)
        limitOf(actor)?.let { if (ownSide.friends.size >= it) return@withTarget actor fail msg.friendLimit(plugin.filler, it) }
        if (!effectiveSettings(other).invites) return@withTarget actor fail msg.invitesOff(plugin.filler, otherName)
        when (FriendRepository.checkBeforeAdd(actor.uniqueId, other.uuid, plugin.requestCutoff())) {
            ALREADY_FRIENDS   -> actor fail msg.alreadyFriends(plugin.filler, otherName)
            ALREADY_RECEIVED  -> actor fail msg.alreadyReceived(plugin.filler, otherName)
            ALREADY_REQUESTED -> actor fail msg.alreadyRequested(plugin.filler, otherName)
            OK -> {
                if (fireCanceled(FriendRequestSendEvent(actor, other.uuid, other.name))) return@withTarget
                FriendRepository.addRequest(actor.uniqueId, other.uuid)
                reload(actor.uniqueId, other.uuid)
                sendToSender(msg.request, actor, other)
                tell(REQUESTED, other.uuid, me)
                plugin.redis?.publish(RedisFriendEvent.REQUESTED, me.uuid, me.name, other.uuid)
                plugin.webhooks?.emit("request_sent", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
            }
        }
    }

    suspend fun remove(actor: Player, target: String) = withTarget(actor, target) { me, other ->
        val ownSide = cache.get(actor.uniqueId)
        val otherName = other.name
        if (ownSide != null && other.uuid !in ownSide.friendIds && !FriendRepository.areFriends(actor.uniqueId, other.uuid)) {
            return@withTarget actor fail msg.notFriends(plugin.filler, otherName)
        }
        if (fireCanceled(FriendRemoveEvent(actor, other.uuid, other.name))) return@withTarget
        if (!FriendRepository.remove(actor.uniqueId, other.uuid)) return@withTarget actor fail msg.notFriends(plugin.filler, otherName)
        reload(actor.uniqueId, other.uuid)
        sendToSender(msg.removed, actor, other)
        tell(REMOVED, other.uuid, me)
        plugin.redis?.publish(RedisFriendEvent.REMOVED, me.uuid, me.name, other.uuid)
        plugin.webhooks?.emit("friend_removed", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
    }

    suspend fun accept(actor: Player, target: String) = withTarget(actor, target) { me, other ->
        val ownSide = cache.get(actor.uniqueId) ?: return@withTarget
        val otherName = other.name
        val limit = limitOf(actor)
        when {
            other.uuid in ownSide.friendIds || FriendRepository.areFriends(actor.uniqueId, other.uuid) ->
                actor fail msg.alreadyFriends(plugin.filler, otherName)
            ownSide.requests.none { it.profile.uuid == other.uuid } &&
                !FriendRepository.hasRequest(actor.uniqueId, other.uuid, plugin.requestCutoff()) ->
                actor fail msg.noRequest(plugin.filler, otherName)
            limit != null && ownSide.friends.size >= limit ->
                actor fail msg.friendLimit(plugin.filler, limit)
            else -> {
                if (fireCanceled(FriendRequestAcceptEvent(actor, other.uuid, other.name))) return@withTarget
                when (FriendRepository.acceptChecked(actor.uniqueId, other.uuid, limit, plugin.requestCutoff())) {
                    ACCEPTED -> {
                        reload(actor.uniqueId, other.uuid)
                        sendToSender(msg.accepted, actor, other)
                        tell(ACCEPTED, other.uuid, me)
                        plugin.redis?.publish(RedisFriendEvent.ACCEPTED, me.uuid, me.name, other.uuid)
                        plugin.webhooks?.emit("request_accepted", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
                    }
                    ALREADY_FRIENDS -> {
                        reload(actor.uniqueId)
                        actor fail msg.alreadyFriends(plugin.filler, otherName)
                    }
                    NO_REQUEST -> {
                        reload(actor.uniqueId)
                        actor fail msg.noRequest(plugin.filler, otherName)
                    }
                    LIMIT_REACHED -> {
                        reload(actor.uniqueId)
                        actor fail msg.friendLimit(plugin.filler, limit ?: 0)
                    }
                }
            }
        }
    }

    suspend fun deny(actor: Player, target: String) = withTarget(actor, target) { me, other ->
        val ownSide = cache.get(actor.uniqueId)
        val otherName = other.name
        if (ownSide != null && ownSide.requests.none { it.profile.uuid == other.uuid } &&
            !FriendRepository.hasRequest(actor.uniqueId, other.uuid, plugin.requestCutoff())
        ) {
            return@withTarget actor fail msg.noRequest(plugin.filler, otherName)
        }
        if (fireCanceled(FriendRequestDenyEvent(actor, other.uuid, other.name))) return@withTarget
        if (!FriendRepository.deny(actor.uniqueId, other.uuid)) return@withTarget actor fail msg.noRequest(plugin.filler, otherName)
        reload(actor.uniqueId, other.uuid)
        sendToSender(msg.denied, actor, other)
        tell(DENIED, other.uuid, me)
        plugin.redis?.publish(RedisFriendEvent.DENIED, me.uuid, me.name, other.uuid)
        plugin.webhooks?.emit("request_denied", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
    }

    /** `accept all` and `deny all`: answers each request that is waiting, reloading [actor]'s cache once at the end. */
    suspend fun answerAll(actor: Player, accept: Boolean) {
        val snapshot = cache.load(actor.uniqueId) ?: cache.get(actor.uniqueId) ?: return actor fail msg.noRequests
        val requests = snapshot.requests
        if (requests.isEmpty()) return actor fail msg.noRequests
        val me = snapshot.profile
        val limit = if (accept) limitOf(actor) else null
        var friendCount = snapshot.friends.size
        var changed = false
        for (request in requests) {
            val other = request.profile
            if (accept) {
                if (limit != null && friendCount >= limit) {
                    if (changed) cache.load(actor.uniqueId)
                    return actor fail msg.friendLimit(plugin.filler, limit)
                }
                if (other.uuid in snapshot.friendIds) continue
                if (fireCanceled(FriendRequestAcceptEvent(actor, other.uuid, other.name))) continue
                when (FriendRepository.acceptChecked(actor.uniqueId, other.uuid, limit, plugin.requestCutoff())) {
                    ACCEPTED -> {
                        friendCount++
                        changed = true
                        reload(other.uuid)
                        sendToSender(msg.accepted, actor, other)
                        tell(ACCEPTED, other.uuid, me)
                        plugin.redis?.publish(RedisFriendEvent.ACCEPTED, me.uuid, me.name, other.uuid)
                        plugin.webhooks?.emit("request_accepted", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
                    }
                    LIMIT_REACHED -> {
                        cache.load(actor.uniqueId)
                        return actor fail msg.friendLimit(plugin.filler, limit ?: 0)
                    }
                    ALREADY_FRIENDS, NO_REQUEST -> changed = true
                }
            } else {
                if (fireCanceled(FriendRequestDenyEvent(actor, other.uuid, other.name))) continue
                if (FriendRepository.deny(actor.uniqueId, other.uuid)) {
                    changed = true
                    reload(other.uuid)
                    sendToSender(msg.denied, actor, other)
                    tell(DENIED, other.uuid, me)
                    plugin.redis?.publish(RedisFriendEvent.DENIED, me.uuid, me.name, other.uuid)
                    plugin.webhooks?.emit("request_denied", me.uuid.toString(), me.name, other.uuid.toString(), other.name)
                }
            }
        }
        if (changed) cache.load(actor.uniqueId)
    }

    suspend fun favorite(actor: Player, target: String, state: Boolean? = null) = withTarget(actor, target) { me, other ->
        val otherName = other.name
        repeat(2) {
            val current = FriendRepository.favoriteState(actor.uniqueId, other.uuid)
                ?: return@withTarget actor fail msg.notFriends(plugin.filler, otherName)
            val desired = state ?: !current
            if (desired == current) {
                return@withTarget actor info if (desired) msg.favoriteAlready(plugin.filler, otherName) else msg.favoriteNot(plugin.filler, otherName)
            }
            if (fireCanceled(FriendFavoriteToggleEvent(actor, other.uuid, other.name, desired))) return@withTarget
            if (FriendRepository.setFavoriteIf(actor.uniqueId, other.uuid, expected = current, desired = desired)) {
                reload(actor.uniqueId)
                actor send msg.favorite(plugin.filler, desired, otherName)
                plugin.redis?.publish(RedisFriendEvent.PROFILE_UPDATED, me.uuid, me.name)
                plugin.webhooks?.emit("favorite_toggled", me.uuid.toString(), me.name, other.uuid.toString(), other.name, desired.toString())
                return@withTarget
            }
        }
        reload(actor.uniqueId)
        actor fail if (!FriendRepository.areFriends(actor.uniqueId, other.uuid)) msg.notFriends(plugin.filler, otherName) else plugin.messages.commands.unexpectedError
    }

    suspend fun toggle(actor: Player, key: SettingKey, rawValue: String? = null) {
        val allowed = allowedToggles(actor)
        if (key !in allowed) {
            syncLockedSettings(actor, allowed)
            return actor fail plugin.messages.commands.noPermission
        }
        val stored = PlayerRepository.get(actor.uniqueId)?.settings
            ?: return actor fail plugin.messages.commands.unexpectedError
        val updated = if (rawValue == null) {
            stored.toggled(key)
        } else {
            stored.withValue(key, rawValue)
                ?: return actor fail plugin.messages.commands.invalidValue(plugin.filler, rawValue, key.key, key.suggestedValues().joinToString("|"))
        }
        val oldState = stored.stateOf(key)
        val newState = updated.stateOf(key)
        if (updated == stored) {
            if (cache.get(actor.uniqueId)?.settings != stored) reload(actor.uniqueId)
            return sendToggleFeedback(actor, key, updated)
        }
        if (fireCanceled(FriendSettingToggleEvent(actor, key.key, oldState, newState))) return
        PlayerRepository.saveSetting(actor.uniqueId, key, updated)
        reload(actor.uniqueId)
        sendToggleFeedback(actor, key, updated)
        plugin.redis?.publish(RedisFriendEvent.PROFILE_UPDATED, actor.uniqueId, actor.name)
        plugin.webhooks?.emit("setting_toggled", actor.uniqueId.toString(), actor.name, detail = "${key.key}=$newState")
        debug("{0} toggled {1} ({2} -> {3})", actor.name, key, oldState, newState)
    }

    private fun sendToggleFeedback(actor: Player, key: SettingKey, settings: Settings) {
        if (key == MESSAGES) actor pass msg.toggleMessages(plugin.filler, view.messages(settings.messages))
        else actor send msg.toggle(key, settings.isEnabled(key))
    }

    /** Takes [actor] to the server their friend [target] is on, with the proxy plugin. */
    suspend fun jump(actor: Player, target: String) {
        if (!actor.hasPermission(Permissions.JUMP)) return actor fail plugin.messages.commands.noPermission
        if (isSelf(actor, target)) return actor fail msg.self
        val link = plugin.link
        if (link == null || !plugin.config.data.proxy.jump) return actor fail msg.jumpUnavailable
        val own = cache.get(actor.uniqueId) ?: cache.load(actor.uniqueId)
            ?: return actor fail plugin.messages.commands.unexpectedError
        val friendProfile = own.friends.firstOrNull { it.profile.uuid.toString() == target || it.profile.name.equals(target, ignoreCase = true) }?.profile
            ?: PlayerRepository.find(target)?.let { found ->
                if (found.uuid == actor.uniqueId) return actor fail msg.self
                if (FriendRepository.areFriends(actor.uniqueId, found.uuid)) found else null
            }
            ?: return actor fail msg.notFriends(plugin.filler, target)
        val name = friendProfile.name
        val server = if (view.isOnline(actor, friendProfile)) link.serverOf(friendProfile.uuid, actor) else null
        when {
            server == null -> actor fail msg.jumpOffline(plugin.filler, name)
            !effectiveSettings(friendProfile).jump -> actor fail msg.jumpDenied(plugin.filler, name)
            server == link.serverOf(actor.uniqueId, actor) -> actor info msg.jumpSame(plugin.filler, name)
            else -> {
                if (fireCanceled(FriendJumpEvent(actor, friendProfile.uuid, name, server))) return
                link.jump(actor, friendProfile.uuid, name)
            }
        }
    }

    /** Whether [actor] may jump to [friend] now: the proxy, the setting, the permission, and the friend being somewhere else. */
    fun canJump(actor: Player, friend: Profile): Boolean {
        val link = plugin.link ?: return false
        if (!plugin.config.data.proxy.jump || !effectiveSettings(friend).jump || !actor.hasPermission(Permissions.JUMP)) return false
        if (!view.isOnline(actor, friend)) return false
        val server = link.serverOf(friend.uuid, actor) ?: return false
        return server != link.serverOf(actor.uniqueId, actor)
    }

    /** Tells the players on this server who are friends with [uuid] that they [joined] the network (or the server, with no proxy plugin) or left it. */
    fun announce(
        uuid: UUID,
        name: String,
        joined: Boolean,
        hiddenFrom: Set<UUID> = emptySet(),
        vanished: Boolean = false,
        silent: Boolean = false,
    ) {
        if (silent) return
        val local = plugin.bukkitServer.getPlayer(uuid)
        val line = plugin.messages.notifications.presence(plugin.filler, joined, name)
        val deliver: (Boolean?) -> Unit = { localAlert ->
            if (localAlert != false) {
                for (online in plugin.bukkitServer.onlinePlayers) {
                    if (online.uniqueId == uuid || online.uniqueId in hiddenFrom) continue
                    val snapshot = cache.get(online.uniqueId) ?: continue
                    val friend = snapshot.friends.firstOrNull { it.profile.uuid == uuid } ?: continue
                    if (localAlert == null && !friend.profile.settings.alert) continue
                    plugin.runOwned(online) {
                        if (!online.isOnline) return@runOwned
                        val notificationsOn = if (canToggle(online, NOTIFICATIONS)) snapshot.settings.notifications else plugin.config.data.defaults.notifications
                        if (!notificationsOn) return@runOwned
                        if (local != null && !plugin.vanish.canSee(online, local)) return@runOwned
                        if (vanished && !online.seesVanished() && !online.hasPermission(Permissions.VANISH_BYPASS)) return@runOwned
                        val event = FriendOnlineNotifyEvent(online, uuid, name, joined, false)
                        plugin.bukkitServer.pluginManager.callEvent(event)
                        if (event.isCancelled) return@runOwned
                        if (!line.isNullOrBlank()) StaffHook.broadcast(plugin, listOf(online), line)
                    }
                }
            }
        }
        if (local != null) {
            plugin.runOwned(local) {
                if (local.hasPermission(Permissions.ALERT_SILENT)) return@runOwned
                val cached = cache.get(uuid)?.settings
                deliver(if (cached != null) effectiveSettings(local, cached).alert else null)
            }
        } else {
            deliver(null)
        }
    }

    /** What the other player is told, here when they are on this server and through the proxy when they are elsewhere. */
    private fun tell(kind: Notify.Kind, target: UUID, from: Profile) {
        val local = plugin.bukkitServer.getPlayer(target)
        if (local != null) show(local, kind, from.name, from.uuid)
        else plugin.link?.takeIf { it.isOnline(target) }?.notify(kind, target, from.uuid, from.name)
    }

    /** A [Notify] from the proxy or Redis: [target], if they are here, has their friends read again and is told. */
    suspend fun receive(kind: Notify.Kind, target: UUID, fromName: String, fromUuid: UUID? = null) {
        val player = plugin.bukkitServer.getPlayer(target) ?: return
        cache.load(target)
        show(player, kind, fromName, fromUuid)
    }

    private fun show(player: Player, kind: Notify.Kind, name: String, fromUuid: UUID? = null) {
        when (kind) {
            REQUESTED -> {
                sendToTarget(msg.request, player, name, fromUuid) { p, line -> StaffHook.send(plugin, p, line) }
                plugin.menu?.fireRequestActivator(player, name, fromUuid)
            }
            ACCEPTED -> sendToTarget(msg.accepted, player, name, fromUuid) { p, line -> StaffHook.pass(plugin, p, line) }
            DENIED   -> sendToTarget(msg.denied, player, name, fromUuid) { p, line -> StaffHook.fail(plugin, p, line) }
            REMOVED  -> sendToTarget(msg.removed, player, name, fromUuid) { p, line -> StaffHook.fail(plugin, p, line) }
        }
    }

    /** Sends [Recipient.toSender] to [actor], filling `{player}`, `{sender_name}`, `{target_name}` and any relational player placeholders on [actor]'s region thread. */
    private fun sendToSender(recipient: Recipient, actor: Player, other: Profile) {
        val template = recipient.toSender?.takeIf { it.isNotBlank() } ?: return
        val prefilled = plugin.filler.fill(
            template,
            "player"      to other.name,
            "sender_name" to actor.name,
            "target_name" to other.name,
        )
        if (prefilled.isBlank()) return
        if (!prefilled.contains("{sender_") && !prefilled.contains("{target_") && !prefilled.contains("%")) return actor pass prefilled
        val localTarget = plugin.bukkitServer.getPlayer(other.uuid)
        plugin.runOwned(actor) {
            val resolved = Recipient(toSender = prefilled, toTarget = null).toSender(actor, localTarget)?.takeIf { it.isNotBlank() } ?: return@runOwned
            actor pass resolved
        }
    }

    /** Sends [Recipient.toTarget] to [target], filling `{player}`, `{sender_name}`, `{target_name}` and any relational player placeholders on [target]'s region thread. */
    private fun sendToTarget(
        recipient: Recipient,
        target: Player,
        fromName: String,
        fromUuid: UUID?,
        deliver: (Player, String) -> Unit,
    ) {
        val template = recipient.toTarget?.takeIf { it.isNotBlank() } ?: return
        val prefilled = plugin.filler.fill(
            template,
            "player"      to fromName,
            "sender_name" to fromName,
            "target_name" to target.name,
        )
        if (prefilled.isBlank()) return
        if (!prefilled.contains("{sender_") && !prefilled.contains("{target_") && !prefilled.contains("%")) return deliver(target, prefilled)
        val localSender = fromUuid?.let(plugin.bukkitServer::getPlayer)
        plugin.runOwned(target) {
            val resolved = Recipient(toSender = null, toTarget = prefilled).toTarget(localSender, target)?.takeIf { it.isNotBlank() } ?: return@runOwned
            deliver(target, resolved)
        }
    }

    /** Sets what [actor] is up to; an empty [text] clears it. */
    suspend fun status(actor: Player, text: String) {
        val initial = text.trim()
        if (initial.length > MAX_STATUS) return actor fail msg.statusTooLong(plugin.filler, MAX_STATUS)
        val oldStatus = (cache.get(actor.uniqueId) ?: cache.load(actor.uniqueId))?.profile?.status.orEmpty()
        if (initial.isEmpty() && oldStatus.isEmpty()) return actor info msg.statusEmpty
        val event = FriendStatusChangeEvent(actor, oldStatus, initial)
        if (fireCanceled(event)) return
        val status = event.getNewStatus().trim()
        if (status.length > MAX_STATUS) return actor fail msg.statusTooLong(plugin.filler, MAX_STATUS)
        PlayerRepository.setStatus(actor.uniqueId, status)
        reload(actor.uniqueId)
        actor pass if (status.isEmpty()) msg.statusRemoved else msg.statusUpdated(plugin.filler, status)
        plugin.redis?.publish(RedisFriendEvent.PROFILE_UPDATED, actor.uniqueId, actor.name)
        plugin.webhooks?.emit("status_changed", actor.uniqueId.toString(), actor.name, detail = status)
    }

    /** The most friends [player] may have, or null for no limit. */
    fun limitOf(player: Player): Int? {
        val limit = plugin.config.data.friends.limit
        if (!limit.enabled) return null
        return limit.groups.filterKeys { it == limit.defaultGroup || player.hasPermission("xalifriends.group.$it") }.values.maxOrNull()
    }

    /** Fires [event]; if canceled, sends its optional cancel reason to the actor and returns true. */
    private fun fireCanceled(event: CancellableFriendEvent): Boolean {
        plugin.bukkitServer.pluginManager.callEvent(event)
        if (!event.isCancelled) return false
        event.getCancelReason().takeIf { it.isNotBlank() }?.let { event.player fail it }
        return true
    }

    private fun isSelf(actor: Player, target: String): Boolean {
        val trimmed = target.trim()
        return trimmed.equals(actor.name, ignoreCase = true) || trimmed.equals(actor.uniqueId.toString(), ignoreCase = true)
    }

    /** Finds [target], answering the actor if there is none or it is themself, then runs [block] with their own profile and the target's. */
    private suspend fun withTarget(actor: Player, target: String, block: suspend (Profile, Profile) -> Unit) {
        if (isSelf(actor, target)) return actor fail msg.self
        val own = (cache.get(actor.uniqueId) ?: cache.load(actor.uniqueId))?.profile
            ?: return actor fail plugin.messages.commands.unexpectedError
        val other = PlayerRepository.find(target) ?: return actor fail msg.targetInvalid(plugin.filler, target)
        if (other.uuid == own.uuid) return actor fail msg.self
        block(own, other)
    }

    /** Reads the data of each of [players] again, those that are online on this server. */
    private suspend fun reload(vararg players: UUID) {
        for (uuid in players) if (cache.get(uuid) != null) cache.load(uuid)
    }

    companion object {
        const val MAX_STATUS = 64
    }
}
