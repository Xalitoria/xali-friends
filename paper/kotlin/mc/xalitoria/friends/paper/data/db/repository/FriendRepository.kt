package mc.xalitoria.friends.paper.data.db.repository

import mc.xalitoria.friends.paper.data.db.DatabaseManager.dbTransaction
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository.toProfile
import mc.xalitoria.friends.paper.data.db.tables.FriendTable
import mc.xalitoria.friends.paper.data.db.tables.PlayerTable
import mc.xalitoria.friends.paper.data.db.tables.RequestTable
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.RequestEntry
import mc.xalitoria.friends.paper.data.model.Snapshot
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid

/**
 * Friendships and requests. A friendship is one row, read from either side (see [FriendTable]); a request is a row held
 * by the player it was sent to. The checks (who may ask whom) are the service's; this only stores.
 */
object FriendRepository {
    suspend fun friends(owner: UUID): List<FriendEntry> =
        dbTransaction { readFriends(owner) }

    /** The requests [target] holds. Those sent before [expiredBefore] (milliseconds) are taken away first. */
    suspend fun requests(target: UUID, expiredBefore: Long?): List<RequestEntry> =
        dbTransaction { readRequests(target, expiredBefore) }

    /**
     * Loads a player's full [Snapshot] (profile, friends, and pending requests) in a single transaction,
     * avoiding multiple pool acquisitions and round-trips per refresh.
     */
    suspend fun loadSnapshot(owner: UUID, expiredBefore: Long?): Snapshot? =
        dbTransaction {
            val profile = PlayerTable.selectAll()
                .where { PlayerTable.uuid eq owner.toKotlinUuid() }
                .singleOrNull()
                ?.toProfile()
                ?: return@dbTransaction null
            Snapshot(profile, readFriends(owner), readRequests(owner, expiredBefore))
        }

    /**
     * Batch-loads snapshots for all [owners] inside one database transaction for periodic cache refresh.
     * Uses indexed `IN` queries instead of opening 3N transactions.
     */
    suspend fun loadSnapshots(owners: Collection<UUID>, expiredBefore: Long?): Map<UUID, Snapshot> {
        if (owners.isEmpty()) return emptyMap()
        return dbTransaction {
            val ids = owners.map { it.toKotlinUuid() }
            if (expiredBefore != null) {
                RequestTable.deleteWhere { (RequestTable.target inList ids) and (RequestTable.sentAt less expiredBefore) }
            }
            val profiles = PlayerTable.selectAll()
                .where { PlayerTable.uuid inList ids }
                .map { it.toProfile() }
                .associateBy { it.uuid }
            if (profiles.isEmpty()) return@dbTransaction emptyMap()

            val activeIds = profiles.keys.map { it.toKotlinUuid() }
            val friendsByOwner = HashMap<UUID, MutableList<FriendEntry>>(profiles.size * 2)
            FriendTable.join(PlayerTable, JoinType.INNER, FriendTable.high, PlayerTable.uuid)
                .selectAll()
                .where { FriendTable.low inList activeIds }
                .forEach { row ->
                    val ownerUuid = row[FriendTable.low].toJavaUuid()
                    friendsByOwner.getOrPut(ownerUuid) { ArrayList() }
                        .add(FriendEntry(row.toProfile(), row[FriendTable.favoriteLow], Instant.ofEpochMilli(row[FriendTable.since])))
                }
            FriendTable.join(PlayerTable, JoinType.INNER, FriendTable.low, PlayerTable.uuid)
                .selectAll()
                .where { FriendTable.high inList activeIds }
                .forEach { row ->
                    val ownerUuid = row[FriendTable.high].toJavaUuid()
                    friendsByOwner.getOrPut(ownerUuid) { ArrayList() }
                        .add(FriendEntry(row.toProfile(), row[FriendTable.favoriteHigh], Instant.ofEpochMilli(row[FriendTable.since])))
                }

            val requestsByTarget = HashMap<UUID, MutableList<RequestEntry>>(profiles.size * 2)
            RequestTable.join(PlayerTable, JoinType.INNER, RequestTable.requester, PlayerTable.uuid)
                .selectAll()
                .where { RequestTable.target inList activeIds }
                .orderBy(RequestTable.sentAt, SortOrder.ASC)
                .forEach { row ->
                    val targetUuid = row[RequestTable.target].toJavaUuid()
                    requestsByTarget.getOrPut(targetUuid) { ArrayList() }
                        .add(RequestEntry(row.toProfile(), Instant.ofEpochMilli(row[RequestTable.sentAt])))
                }

            val loadedAt = System.currentTimeMillis()
            profiles.mapValues { [uuid, profile] ->
                Snapshot(
                    profile = profile,
                    friends = friendsByOwner[uuid].orEmpty(),
                    requests = requestsByTarget[uuid].orEmpty(),
                    loadedAt = loadedAt,
                )
            }
        }
    }

    /** O(1) primary-key check for whether [a] and [b] are friends. */
    suspend fun areFriends(a: UUID, b: UUID): Boolean =
        dbTransaction {
            val pair = Pairing.order(a, b)
            FriendTable.select(FriendTable.low)
                .where { (FriendTable.low eq pair.low.toKotlinUuid()) and (FriendTable.high eq pair.high.toKotlinUuid()) }
                .limit(1)
                .any()
        }

    /** Indexed count of [owner]'s friends without joining [PlayerTable]. */
    suspend fun friendCount(owner: UUID): Int =
        dbTransaction {
            val id = owner.toKotlinUuid()
            FriendTable.select(FriendTable.low)
                .where { (FriendTable.low eq id) or (FriendTable.high eq id) }
                .count()
                .toInt()
        }

    /** O(1) primary-key check for whether [target] currently holds an unexpired request from [requester]. */
    suspend fun hasRequest(target: UUID, requester: UUID, expiredBefore: Long?): Boolean =
        dbTransaction {
            val targetId = target.toKotlinUuid()
            val requesterId = requester.toKotlinUuid()
            RequestTable.select(RequestTable.sentAt)
                .where {
                    val match = (RequestTable.target eq targetId) and (RequestTable.requester eq requesterId)
                    if (expiredBefore != null) match and (RequestTable.sentAt greaterEq expiredBefore) else match
                }
                .limit(1)
                .any()
        }

    suspend fun addRequest(requester: UUID, target: UUID) {
        dbTransaction {
            val targetId = target.toKotlinUuid()
            val requesterId = requester.toKotlinUuid()
            // Check before insertIgnore to avoid InnoDB shared-lock deadlocks under concurrent writes.
            val exists = RequestTable.select(RequestTable.sentAt)
                .where { (RequestTable.target eq targetId) and (RequestTable.requester eq requesterId) }
                .limit(1)
                .any()
            if (!exists) {
                RequestTable.insertIgnore {
                    it[RequestTable.target] = targetId
                    it[RequestTable.requester] = requesterId
                    it[sentAt] = System.currentTimeMillis()
                }
            }
        }
    }

    /** Whether [target] held a request from [requester] to answer, and makes them friends if so. */
    suspend fun accept(target: UUID, requester: UUID): Boolean =
        dbTransaction {
            if (deleteRequest(target, requester) == 0) return@dbTransaction false
            val pair = Pairing.order(target, requester)
            val lowId = pair.low.toKotlinUuid()
            val highId = pair.high.toKotlinUuid()
            val exists = FriendTable.select(FriendTable.low)
                .where { (FriendTable.low eq lowId) and (FriendTable.high eq highId) }
                .limit(1)
                .any()
            if (!exists) {
                FriendTable.insertIgnore {
                    it[low] = lowId
                    it[high] = highId
                    it[since] = System.currentTimeMillis()
                }
            }
            true
        }

    /** Whether there was a request to turn down. */
    suspend fun deny(target: UUID, requester: UUID): Boolean =
        dbTransaction { deleteRequest(target, requester) > 0 }

    /** Whether they were friends. */
    suspend fun remove(a: UUID, b: UUID): Boolean =
        dbTransaction {
            val pair = Pairing.order(a, b)
            FriendTable.deleteWhere {
                (FriendTable.low eq pair.low.toKotlinUuid()) and (FriendTable.high eq pair.high.toKotlinUuid())
            } > 0
        }

    /** Committed favorite flag of [friend] for [owner], or null if they are not friends. */
    suspend fun favoriteState(owner: UUID, friend: UUID): Boolean? =
        dbTransaction {
            val pair = Pairing.order(owner, friend)
            val low = pair.low.toKotlinUuid()
            val high = pair.high.toKotlinUuid()
            val row = FriendTable.select(FriendTable.favoriteLow, FriendTable.favoriteHigh)
                .where { (FriendTable.low eq low) and (FriendTable.high eq high) }
                .singleOrNull()
                ?: return@dbTransaction null
            if (pair.firstIsLow) row[FriendTable.favoriteLow] else row[FriendTable.favoriteHigh]
        }

    /** Guarded conditional update of [owner]'s favorite flag for [friend]; returns true only when the row matched [expected]. */
    suspend fun setFavoriteIf(owner: UUID, friend: UUID, expected: Boolean, desired: Boolean): Boolean =
        dbTransaction {
            val pair = Pairing.order(owner, friend)
            val low = pair.low.toKotlinUuid()
            val high = pair.high.toKotlinUuid()
            val column = if (pair.firstIsLow) FriendTable.favoriteLow else FriendTable.favoriteHigh
            FriendTable.update({ (FriendTable.low eq low) and (FriendTable.high eq high) and (column eq expected) }) {
                it[column] = desired
            } > 0
        }

    /** Flips [friend] as one of [owner]'s favorites and says what it is now; null if they aren't friends. */
    suspend fun toggleFavorite(owner: UUID, friend: UUID): Boolean? =
        dbTransaction {
            val pair = Pairing.order(owner, friend)
            val low = pair.low.toKotlinUuid()
            val high = pair.high.toKotlinUuid()
            val row = FriendTable.selectAll().where { (FriendTable.low eq low) and (FriendTable.high eq high) }.singleOrNull()
                ?: return@dbTransaction null
            val now = !(if (pair.firstIsLow) row[FriendTable.favoriteLow] else row[FriendTable.favoriteHigh])
            FriendTable.update({ (FriendTable.low eq low) and (FriendTable.high eq high) }) {
                if (pair.firstIsLow) it[favoriteLow] = now else it[favoriteHigh] = now
            }
            now
        }

    private fun JdbcTransaction.readFriends(owner: UUID): List<FriendEntry> {
        val id = owner.toKotlinUuid()
        // The owner is the low side: the friend is the high one, and the favorite the low side's.
        val asLow = FriendTable.join(PlayerTable, JoinType.INNER, FriendTable.high, PlayerTable.uuid)
            .selectAll()
            .where { FriendTable.low eq id }
            .map { FriendEntry(it.toProfile(), it[FriendTable.favoriteLow], Instant.ofEpochMilli(it[FriendTable.since])) }
        val asHigh = FriendTable.join(PlayerTable, JoinType.INNER, FriendTable.low, PlayerTable.uuid)
            .selectAll()
            .where { FriendTable.high eq id }
            .map { FriendEntry(it.toProfile(), it[FriendTable.favoriteHigh], Instant.ofEpochMilli(it[FriendTable.since])) }
        return asLow + asHigh
    }

    private fun JdbcTransaction.readRequests(target: UUID, expiredBefore: Long?): List<RequestEntry> {
        val id = target.toKotlinUuid()
        if (expiredBefore != null) {
            RequestTable.deleteWhere { (RequestTable.target eq id) and (RequestTable.sentAt less expiredBefore) }
        }
        return RequestTable.join(PlayerTable, JoinType.INNER, RequestTable.requester, PlayerTable.uuid)
            .selectAll()
            .where { RequestTable.target eq id }
            .orderBy(RequestTable.sentAt, SortOrder.ASC)
            .map { RequestEntry(it.toProfile(), Instant.ofEpochMilli(it[RequestTable.sentAt])) }
    }

    private fun deleteRequest(target: UUID, requester: UUID): Int =
        RequestTable.deleteWhere {
            (RequestTable.target eq target.toKotlinUuid()) and (RequestTable.requester eq requester.toKotlinUuid())
        }
}
