package mc.xalitoria.friends.paper.data.db.repository

import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.model.Settings
import com.xalitoria.util.serial.toUuidOrNull
import mc.xalitoria.friends.paper.data.db.DatabaseManager.dbTransaction
import mc.xalitoria.friends.paper.data.db.tables.PlayerTable
import mc.xalitoria.friends.paper.data.model.Profile
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid

/** Database operations for player profiles, privacy settings, statuses, and last-seen timestamps. */
object PlayerRepository {
    internal fun ResultRow.toProfile(): Profile = Profile(
        uuid = this[PlayerTable.uuid].toJavaUuid(),
        name = this[PlayerTable.name],
        settings = Settings(
            invites = this[PlayerTable.invites],
            notifications = this[PlayerTable.notifications],
            messages = MessagePrivacy.of(this[PlayerTable.messages].toInt()) ?: MessagePrivacy.ENABLED,
            showLastSeen = this[PlayerTable.showLastSeen],
            jump = this[PlayerTable.jump],
            showServer = this[PlayerTable.showServer],
            alert = this[PlayerTable.alert],
        ),
        lastSeen = this[PlayerTable.lastSeen]?.let(Instant::ofEpochMilli),
        status = this[PlayerTable.status],
    )

    suspend fun get(uuid: UUID): Profile? =
        dbTransaction {
            PlayerTable.selectAll().where { PlayerTable.uuid eq uuid.toKotlinUuid() }.singleOrNull()?.toProfile()
        }

    /** A player by UUID or by name in any case. */
    suspend fun find(uuidOrName: String): Profile? {
        val uuid = uuidOrName.toUuidOrNull()
        return if (uuid != null) get(uuid) else dbTransaction {
            PlayerTable.selectAll().where { PlayerTable.nameLower eq uuidOrName.lowercase() }.firstOrNull()?.toProfile()
        }
    }

    suspend fun getAll(uuids: Collection<UUID>): Map<UUID, Profile> {
        if (uuids.isEmpty()) return emptyMap()
        return dbTransaction {
            PlayerTable.selectAll()
                .where { PlayerTable.uuid inList uuids.map { it.toKotlinUuid() } }
                .map { it.toProfile() }
                .associateBy { it.uuid }
        }
    }

    /** A player arrives: their row is made with [defaults] the first time, and otherwise kept up to date with their name and the time. */
    suspend fun join(uuid: UUID, name: String, defaults: Settings): Profile =
        dbTransaction {
            val id = uuid.toKotlinUuid()
            val now = System.currentTimeMillis()
            val existing = PlayerTable.selectAll().where { PlayerTable.uuid eq id }.singleOrNull()
            if (existing == null) {
                PlayerTable.insert {
                    it[PlayerTable.uuid] = id
                    it[PlayerTable.name] = name
                    it[nameLower] = name.lowercase()
                    it[invites] = defaults.invites
                    it[notifications] = defaults.notifications
                    it[messages] = defaults.messages.id.toByte()
                    it[showLastSeen] = defaults.showLastSeen
                    it[jump] = defaults.jump
                    it[showServer] = defaults.showServer
                    it[alert] = defaults.alert
                    it[lastSeen] = now
                }
                Profile(uuid, name, defaults, Instant.ofEpochMilli(now), status = null)
            } else {
                PlayerTable.update({ PlayerTable.uuid eq id }) {
                    it[PlayerTable.name] = name
                    it[nameLower] = name.lowercase()
                    it[lastSeen] = now
                }
                existing.toProfile().copy(name = name, lastSeen = Instant.ofEpochMilli(now))
            }
        }

    suspend fun seen(uuid: UUID) {
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) { it[lastSeen] = System.currentTimeMillis() }
        }
    }

    /** An empty [status] clears it. */
    suspend fun setStatus(uuid: UUID, status: String) {
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) { it[PlayerTable.status] = status.ifEmpty { null } }
        }
    }

    /** Persists all toggle columns from [settings] in a single update. */
    suspend fun saveSettings(uuid: UUID, settings: Settings) {
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) {
                it[invites] = settings.invites
                it[notifications] = settings.notifications
                it[messages] = settings.messages.id.toByte()
                it[showLastSeen] = settings.showLastSeen
                it[jump] = settings.jump
                it[showServer] = settings.showServer
                it[alert] = settings.alert
            }
        }
    }

    /** Persists the column corresponding to [key] from [settings]. */
    suspend fun saveSetting(uuid: UUID, key: SettingKey, settings: Settings) {
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) {
                when (key) {
                    SettingKey.INVITES -> it[invites] = settings.invites
                    SettingKey.NOTIFICATIONS -> it[notifications] = settings.notifications
                    SettingKey.MESSAGES -> it[messages] = settings.messages.id.toByte()
                    SettingKey.LAST_SEEN -> it[showLastSeen] = settings.showLastSeen
                    SettingKey.JUMP -> it[jump] = settings.jump
                    SettingKey.SERVER -> it[showServer] = settings.showServer
                    SettingKey.ALERT -> it[alert] = settings.alert
                }
            }
        }
    }

    /** Stores a boolean toggle setting ([key] must not be [SettingKey.MESSAGES]). */
    suspend fun setBooleanSetting(uuid: UUID, key: SettingKey, enabled: Boolean) {
        require(key != SettingKey.MESSAGES) { "Use setMessagePrivacy for SettingKey.MESSAGES" }
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) {
                when (key) {
                    SettingKey.INVITES -> it[invites] = enabled
                    SettingKey.NOTIFICATIONS -> it[notifications] = enabled
                    SettingKey.LAST_SEEN -> it[showLastSeen] = enabled
                    SettingKey.JUMP -> it[jump] = enabled
                    SettingKey.SERVER -> it[showServer] = enabled
                    SettingKey.ALERT -> it[alert] = enabled
                    SettingKey.MESSAGES -> error("Unreachable")
                }
            }
        }
    }

    /** Stores who may send [uuid] private messages. */
    suspend fun setMessagePrivacy(uuid: UUID, privacy: MessagePrivacy) {
        dbTransaction {
            PlayerTable.update({ PlayerTable.uuid eq uuid.toKotlinUuid() }) {
                it[messages] = privacy.id.toByte()
            }
        }
    }
}
