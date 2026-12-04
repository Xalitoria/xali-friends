package mc.xalitoria.friends.paper.redis

import com.xalitoria.friends.protocol.Message.Notify
import com.xalitoria.util.redis.Assigned
import com.xalitoria.util.redis.RedisConfig
import com.xalitoria.util.redis.RedisLink
import com.xalitoria.util.redis.RedisLog
import com.xalitoria.util.redis.VersionedHash
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

/** Cross-server friend event broadcast over Redis pub/sub (`<prefix>:events`). */
@Serializable
data class RedisFriendEvent(
    val origin: String,
    val kind: String,
    val actorUuid: String,
    val actorName: String,
    val targetUuid: String = "",
) {
    companion object {
        const val REQUESTED = "REQUESTED"
        const val ACCEPTED = "ACCEPTED"
        const val DENIED = "DENIED"
        const val REMOVED = "REMOVED"
        const val PROFILE_UPDATED = "PROFILE_UPDATED"

        fun notifyKind(kind: String): Notify.Kind? = when (kind) {
            REQUESTED -> Notify.Kind.REQUESTED
            ACCEPTED -> Notify.Kind.ACCEPTED
            DENIED -> Notify.Kind.DENIED
            REMOVED -> Notify.Kind.REMOVED
            else -> null
        }
    }
}

/**
 * Optional Redis pub/sub + newest-save-wins locale sync built on `com.xalitoria:redis` (`RedisLink` & `VersionedHash`).
 *
 * - Publishes cross-server cache invalidations and notifications immediately, even to servers with zero players online
 *   or networks without Velocity.
 * - Shares the locale file across servers through [VersionedHash] so edits propagate without requiring a Velocity carrier.
 */
class RedisSync(
    private val config: RedisConfig,
    private val log: RedisLog,
    private val onEvent: (RedisFriendEvent) -> Unit,
    private val onLocale: (language: String, yaml: String) -> Unit,
    private val origin: String = UUID.randomUUID().toString(),
) : AutoCloseable {
    private val eventsChannel = "${config.prefix}:events"
    private val localeHash = VersionedHash("${config.prefix}:messages", "${config.prefix}:messages:changed")
    private val json = Json { ignoreUnknownKeys = true }

    private val link = RedisLink(
        config = config,
        channels = listOf(eventsChannel, localeHash.channel),
        log = log,
        threadName = "xalifriends-redis",
        whenDown = "friends continue using the database and local cache until Redis is back",
        listener = object : RedisLink.Listener {
            override fun connected() = pullAllLocales()

            override fun message(channel: String, message: String) {
                when (channel) {
                    eventsChannel -> handleEvent(message)
                    localeHash.channel -> pullLocale(message)
                }
            }
        },
    )

    val connected: Boolean get() = link.connected

    fun start() {
        if (!config.enable) return
        link.start()
    }

    /** Publishes a friend mutation event to all other servers on the same Redis prefix. */
    fun publish(kind: String, actorUuid: UUID, actorName: String, targetUuid: UUID? = null) {
        val client = link.commands ?: return
        val event = RedisFriendEvent(
            origin = origin,
            kind = kind,
            actorUuid = actorUuid.toString(),
            actorName = actorName,
            targetUuid = targetUuid?.toString().orEmpty(),
        )
        runCatching { client.publish(eventsChannel, json.encodeToString(RedisFriendEvent.serializer(), event)) }
            .onFailure { log.warn("Failed to publish Redis friend event ($kind)", it) }
    }

    /** Offers a locale file to Redis's newest-save-wins hash; if Redis holds a newer copy, delivers it via [onLocale]. */
    fun publishLocale(language: String, yaml: String, ageMillis: Long = 0L) {
        val client = link.commands ?: return
        runCatching {
            when (val result = localeHash.assign(client, language, age = ageMillis, value = yaml)) {
                is Assigned.Taken -> log.debug("Published locale '$language' to Redis (modified=${result.modified})")
                is Assigned.Newer -> result.held?.value?.let { onLocale(language, it) }
            }
        }.onFailure { log.warn("Failed to sync locale '$language' with Redis", it) }
    }

    private fun handleEvent(payload: String) {
        val event = runCatching { json.decodeFromString(RedisFriendEvent.serializer(), payload) }
            .onFailure { log.warn("Ignored malformed Redis friend event", it) }
            .getOrNull() ?: return
        if (event.origin == origin) return
        onEvent(event)
    }

    private fun pullAllLocales() {
        val client = link.commands ?: return
        runCatching {
            for (entry in localeHash.readAll(client)) {
                val yaml = entry.value ?: continue
                onLocale(entry.key, yaml)
            }
        }.onFailure { log.warn("Failed to read shared locales from Redis", it) }
    }

    private fun pullLocale(language: String) {
        val client = link.commands ?: return
        runCatching {
            val yaml = localeHash.read(client, language)?.value ?: return
            onLocale(language, yaml)
        }.onFailure { log.warn("Failed to pull locale '$language' from Redis", it) }
    }

    override fun close() {
        link.close()
    }
}
