package net.xalitoria.friends

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * Public API for XaliFriends, registered on Bukkit's [org.bukkit.plugin.ServicesManager].
 *
 * Exposes only JDK, Bukkit, and `net.xalitoria.friends` types (no Kotlin types or default interface method bodies)
 * so Java and Kotlin plugins running with separate Kotlin runtimes can use it safely.
 */
interface XaliFriendsApi {
    /** Checks in memory whether [first] and [second] are friends (fast, safe on any thread; false if neither is cached). */
    fun areFriendsCached(first: UUID, second: UUID): Boolean

    /** Checks in the database whether [first] and [second] are friends asynchronously. */
    fun areFriends(first: UUID, second: UUID): CompletableFuture<Boolean>

    /** Cached friend UUIDs of [player] (empty if [player] is not loaded in memory). */
    fun getFriendsCached(player: UUID): Set<UUID>

    /** Loads the friend UUIDs of [player] from the database asynchronously. */
    fun getFriends(player: UUID): CompletableFuture<Set<UUID>>

    /** Cached incoming friend-request sender UUIDs waiting on [player]. */
    fun getRequestsCached(player: UUID): Set<UUID>

    /** Cached profile of [player], or null if not currently in memory. */
    fun getProfileCached(player: UUID): FriendProfile?

    /** Loads [player]'s profile from the database asynchronously. */
    fun getProfile(player: UUID): CompletableFuture<FriendProfile?>

    /** Whether [sender] (null for console) is permitted to private-message [receiver] under XaliFriends' rules. */
    fun canMessage(sender: UUID?, receiver: UUID): Boolean

    /** Whether [target] appears online to [viewer], respecting staff vanish visibility. */
    fun isVisibleOnline(viewer: Player?, target: UUID): Boolean

    companion object {
        /** Returns the registered [XaliFriendsApi] service, throwing if XaliFriends is not enabled. */
        @JvmStatic
        fun get(): XaliFriendsApi = Bukkit.getServicesManager().load(XaliFriendsApi::class.java)
            ?: error("XaliFriends is not enabled; add it as a dependency of your plugin")
    }
}
