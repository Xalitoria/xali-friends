package mc.xalitoria.friends.paper.service

import com.xalitoria.util.cache.OfflineCache
import com.xalitoria.util.kotlin.ticks
import com.xalitoria.util.message.fail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.XaliFriends.Companion.debug
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.data.model.Snapshot
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Which page of the friends and requests a player's menus show, and the friend their player menu is about. */
class UiState {
    @Volatile var friendsPage = 0
    @Volatile var requestsPage = 0
    @Volatile var selected: UUID? = null
    @Volatile internal var sortedSnapshot: Snapshot? = null
    @Volatile internal var sortedAt: Long = 0L
    @Volatile internal var sortedFriends: List<FriendEntry> = []
}

/** Reactive cache notifications emitted on [FriendCache.events]. */
sealed interface CacheEvent {
    /** A player's cached friend/request [snapshot] was loaded or refreshed. */
    data class Updated(val snapshot: Snapshot) : CacheEvent

    /** A player's cached snapshot was evicted on quit or invalidation. */
    data class Dropped(val uuid: UUID) : CacheEvent
}

/**
 * What the database holds about the players who are online, kept in memory. Private messages are checked against it
 * (they can't wait for a query) and so are the menus' placeholders, which also ask about players who are not online (see [peek]).
 * It is loaded before a player joins, redone after every change made here (or via Redis/Velocity), and batch-refreshed via a
 * [ticks] flow so changes made on another server always arrive cleanly.
 *
 * Each cached entry carries a session id and a monotonic revision token so an in-flight batch refresh or reload can never
 * resurrect a player who already left (or reconnected) and can never overwrite a fresher mutation.
 */
class FriendCache(private val plugin: FriendsRuntime) {
    private data class Entry(val session: Long, val revision: Long, val order: Long, val snapshot: Snapshot)

    private val entries = ConcurrentHashMap<UUID, Entry>()
    private val states = ConcurrentHashMap<UUID, UiState>()
    private val counter = AtomicLong(1L)

    private val _events = MutableSharedFlow<CacheEvent>(extraBufferCapacity = 64)

    /** Hot stream of cache updates and evictions for reactive observers. */
    val events: SharedFlow<CacheEvent> = _events.asSharedFlow()

    /** What the database holds of players who are not online here, as it was when last read in the background; for the placeholders. */
    private val offline = OfflineCache<UUID, Snapshot>(plugin.scope, { OFFLINE_MAX_AGE_MILLIS }, { uuid, e -> plugin.log.warning("Could not read the friends of $uuid: ${e.message}") }) {
        read(it)
    }

    fun get(uuid: UUID): Snapshot? = entries[uuid]?.snapshot

    /**
     * [get] for a placeholder: the snapshot of a player who is online, and for anyone else what was last read of them in the
     * background. Null for a player with no row, and until that first read is done.
     */
    fun peek(uuid: UUID): Snapshot? = entries[uuid]?.snapshot ?: offline.get(uuid)?.value

    fun state(uuid: UUID): UiState = states.computeIfAbsent(uuid) { UiState() }

    /**
     * Reads [uuid]'s data in one transaction and keeps it; null if they have no row.
     * If [uuid] was evicted, reconnected under a new session, or already updated by a newer reload while the read
     * was in flight, the stale result is discarded.
     */
    suspend fun load(uuid: UUID): Snapshot? {
        offline.invalidate(uuid)
        val prior = entries[uuid]
        val order = counter.getAndIncrement()
        val loaded = read(uuid) ?: return null
        var installed = false
        val active = entries.compute(uuid) { _, current ->
            when {
                prior != null && (current == null || current.session != prior.session || order <= current.order) -> current
                prior == null && current != null -> current
                prior == null && plugin.bukkitServer.getPlayer(uuid) == null -> null
                else -> {
                    installed = true
                    val session = current?.session ?: counter.getAndIncrement()
                    Entry(session, counter.getAndIncrement(), order, loaded)
                }
            }
        }
        if (installed) _events.tryEmit(CacheEvent.Updated(loaded))
        return active?.snapshot ?: loaded
    }

    private suspend fun read(uuid: UUID): Snapshot? =
        FriendRepository.loadSnapshot(uuid, plugin.requestCutoff())

    /** Keeps [uuid]'s data, as [PlayerRepository.join] made it, with the friends and requests read for it. */
    suspend fun put(uuid: UUID, profile: Profile): Snapshot {
        offline.invalidate(uuid)
        val session = counter.getAndIncrement()
        val order = counter.getAndIncrement()
        val snapshot = Snapshot(profile, FriendRepository.friends(uuid), FriendRepository.requests(uuid, plugin.requestCutoff()))
        entries[uuid] = Entry(session, counter.getAndIncrement(), order, snapshot)
        _events.tryEmit(CacheEvent.Updated(snapshot))
        return snapshot
    }

    fun drop(uuid: UUID) {
        entries.remove(uuid)
        states.remove(uuid)
        // What was read of them while they were away is older than what they had.
        offline.invalidate(uuid)
        _events.tryEmit(CacheEvent.Dropped(uuid))
    }

    /** Batch-reloads everyone online on a [ticks] flow driven by `cache.refresh-seconds`, and forgets those who left. */
    fun startRefreshing() {
        plugin.scope.launch {
            ticks { plugin.config.data.cache.refreshSeconds.coerceAtLeast(5) * 1000L }.collect {
                refreshOnce()
            }
        }
    }

    internal suspend fun refreshOnce(now: Long = System.currentTimeMillis()) {
        val tokens = HashMap<UUID, Pair<Long, Long>>()
        for ([uuid, entry] in entries.entries.toList()) {
            // A player still logging in isn't online yet; give them a minute before they count as gone.
            if (plugin.bukkitServer.getPlayer(uuid) == null) {
                if (now - entry.snapshot.loadedAt > 60_000 && entries.remove(uuid, entry)) {
                    states.computeIfPresent(uuid) { _, current -> if (entries.containsKey(uuid)) current else null }
                    offline.invalidate(uuid)
                    _events.tryEmit(CacheEvent.Dropped(uuid))
                }
            } else {
                tokens[uuid] = entry.session to entry.revision
            }
        }
        if (tokens.isNotEmpty()) {
            val batchOrder = counter.getAndIncrement()
            try {
                val refreshed = FriendRepository.loadSnapshots(tokens.keys.toList(), plugin.requestCutoff())
                for (snapshot in refreshed.values) {
                    val uuid = snapshot.profile.uuid
                    val [expectedSession, expectedRevision] = tokens[uuid] ?: continue
                    var installed = false
                    entries.computeIfPresent(uuid) { _, current ->
                        if (current.session == expectedSession && current.revision == expectedRevision) {
                            installed = true
                            Entry(current.session, counter.getAndIncrement(), maxOf(current.order, batchOrder), snapshot)
                        } else {
                            current
                        }
                    }
                    if (installed) _events.tryEmit(CacheEvent.Updated(snapshot))
                    val online = plugin.bukkitServer.getPlayer(uuid) ?: continue
                    plugin.runOwned(online) {
                        if (!online.isOnline) return@runOwned
                        val allowed = plugin.service.allowedToggles(online)
                        if (plugin.service.effectiveSettings(snapshot.settings, allowed) != snapshot.settings) plugin.service.scheduleLockedSync(online, allowed)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                plugin.log.fail("Failed to batch-refresh friends for ${tokens.size} online players", e)
            }
        }
        plugin.requestCutoff()?.let {
            try {
                FriendRepository.purgeExpiredRequests(it)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        offline.sweep()
        debug("Refreshed the friends of {0} players", tokens.size)
    }

    private companion object {
        const val OFFLINE_MAX_AGE_MILLIS = 30_000L
    }
}
