package mc.xalitoria.friends.paper.api

import com.xalitoria.friends.model.SettingKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.service.MessageRule
import net.xalitoria.friends.FriendProfile
import net.xalitoria.friends.XaliFriendsApi
import org.bukkit.entity.Player
import java.util.Collections
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** Paper implementation of [XaliFriendsApi], registered on Bukkit's ServicesManager. */
class FriendsApiImpl(private val plugin: FriendsRuntime) : XaliFriendsApi {
    override fun areFriendsCached(first: UUID, second: UUID): Boolean {
        plugin.cache.get(first)?.let { return second in it.friendIds }
        plugin.cache.get(second)?.let { return first in it.friendIds }
        return false
    }

    override fun areFriends(first: UUID, second: UUID): CompletableFuture<Boolean> =
        async { FriendRepository.areFriends(first, second) }

    override fun getFriendsCached(player: UUID): Set<UUID> =
        plugin.cache.get(player)?.friendIds?.let { Collections.unmodifiableSet(HashSet(it)) } ?: emptySet()

    override fun getFriends(player: UUID): CompletableFuture<Set<UUID>> =
        async {
            val entries = FriendRepository.friends(player)
            Collections.unmodifiableSet(entries.mapTo(HashSet()) { it.profile.uuid })
        }

    override fun getRequestsCached(player: UUID): Set<UUID> =
        plugin.cache.get(player)?.requests?.mapTo(HashSet()) { it.profile.uuid }?.let(Collections::unmodifiableSet) ?: emptySet()

    override fun getProfileCached(player: UUID): FriendProfile? =
        plugin.cache.peek(player)?.profile?.toApi()

    override fun getProfile(player: UUID): CompletableFuture<FriendProfile?> =
        async { PlayerRepository.get(player)?.toApi() }

    override fun canMessage(sender: UUID?, receiver: UUID): Boolean {
        val snapshot = plugin.cache.get(receiver)
        val online = plugin.bukkitServer.getPlayer(receiver)
        val privacy = if (snapshot != null && online != null && !plugin.service.canToggle(online, SettingKey.MESSAGES)) {
            plugin.config.data.defaults.privateMessages
        } else {
            snapshot?.settings?.messages
        }
        return MessageRule.allows(snapshot, sender, privacy)
    }

    override fun isVisibleOnline(viewer: Player?, target: UUID): Boolean {
        val local = plugin.bukkitServer.getPlayer(target)
        if (local != null) return plugin.vanish.canSee(viewer, local)
        val link = plugin.link
        if (link != null) return link.isOnline(target, viewer)
        val profile = plugin.cache.peek(target)?.profile ?: return false
        return plugin.presentation.isOnline(viewer, profile)
    }

    private fun <T> async(block: suspend () -> T): CompletableFuture<T> {
        val future = CompletableFuture<T>()
        if (!plugin.scope.isActive) {
            future.completeExceptionally(CancellationException("XaliFriends is disabled"))
            return future
        }
        val job = plugin.scope.launch(Dispatchers.IO) {
            try {
                future.complete(block())
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }
        job.invokeOnCompletion { cause -> if (cause != null) future.completeExceptionally(cause) }
        return future
    }

    companion object {
        fun Profile.toApi(): FriendProfile = FriendProfile(
            uuid = uuid,
            name = name,
            status = status.orEmpty(),
            lastSeen = lastSeen,
            invitesEnabled = settings.invites,
            notificationsEnabled = settings.notifications,
            messagePrivacy = settings.messages.stateName,
            showLastSeen = settings.showLastSeen,
            jumpEnabled = settings.jump,
            showServer = settings.showServer,
            alertEnabled = settings.alert,
        )
    }
}
