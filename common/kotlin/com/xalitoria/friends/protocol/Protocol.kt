package com.xalitoria.friends.protocol

import com.xalitoria.util.link.SignedFrames
import java.io.IOException

/**
 * Seals a [Message] for the plugin channel and opens one that arrived.
 *
 * Anything a client can send to a plugin channel reaches the plugins too, and these messages move players and change
 * what they are told, so each travels signed (see `SignedFrames` in link): the HMAC-SHA256 of the message and the time it was made, so that a
 * copy that is kept cannot be used later. The key is Velocity's forwarding secret, which the proxy and every server already share.
 */
object Protocol {
    const val CHANNEL = "xalifriends:main"

    /** What a plugin message may carry before Bukkit refuses it. */
    const val MAX_BYTES = 32_000

    private val frames = SignedFrames(MAX_BYTES, domain = CHANNEL, replayProtection = true)

    /** [message] signed with [secret], made at [now] (milliseconds since the epoch). */
    fun seal(secret: String, message: Message, now: Long = System.currentTimeMillis()): ByteArray = frames.seal(secret, message.encode(), now)

    /**
     * The message in a [frame], read at [now]; null when it is unsigned, forged, signed with another secret, made by a clock that is
     * more than a minute away, unknown or cut short.
     */
    fun open(secret: String?, frame: ByteArray, now: Long = System.currentTimeMillis()): Message? {
        val body = frames.open(secret, frame, now) ?: return null
        return try {
            Message.decode(body)
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }
}
