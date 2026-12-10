package com.xalitoria.friends.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * A player on the proxy: who, the name the proxy knows the server they are on by, the players on the proxy from whom
 * they are hidden, and whether they are vanished on their server.
 */
class Located(val uuid: UUID, val name: String, val server: String, val hiddenFrom: Set<UUID> = emptySet(), val vanished: Boolean = false)

/**
 * What the servers and the proxy tell each other. [encode] writes the subchannel as a `writeUTF` string followed by
 * the fields below; UUIDs are two longs, strings are `writeUTF`.
 */
sealed interface Message {
    fun encode(): ByteArray

    /**
     * `LOCATIONS`: where players are, from the proxy. [replace] starts a new picture, which the following ones
     * (only [replace] false) add to; a picture is cut into parts so that none outgrows a plugin message.
     */
    class Locations(val replace: Boolean, val players: List<Located>) : Message {
        override fun encode() = write("LOCATIONS") { writeBoolean(replace); writeInt(players.size); players.forEach { writeLocated(it) } }

        companion object {
            /** About how many players one part takes (`Located` is 16 + 18 + 18 bytes at most, usually less). */
            const val PART = 400
        }
    }

    /** `JOINED`: [who] came onto the proxy; [silent] suppresses friend join alerts (`xalifriends.alert.silent`). */
    class Joined(val who: Located, val silent: Boolean = false) : Message {
        override fun encode() = write("JOINED") { writeLocated(who); writeBoolean(silent) }
    }

    /** `MOVED`: [who] changed server; [who] holds the new one. */
    class Moved(val who: Located) : Message {
        override fun encode() = write("MOVED") { writeLocated(who) }
    }

    /** `LEFT`: the player [uuid], called [name], left the proxy; [silent] suppresses friend leave alerts (`xalifriends.alert.silent`). */
    class Left(val uuid: UUID, val name: String, val silent: Boolean = false) : Message {
        override fun encode() = write("LEFT") { writeUuid(uuid); writeUTF(name); writeBoolean(silent) }
    }

    /** `JUMP`: the player [player] wants to go to the server [target] is on. The server has checked that they are friends. */
    class Jump(val player: UUID, val target: UUID) : Message {
        override fun encode() = write("JUMP") { writeUuid(player); writeUuid(target) }
    }

    /** `JUMP_RESULT`: what became of the [Jump] of [player]; [server] is where they are being sent, for [Status.SENT]. */
    class JumpResult(val player: UUID, val status: Status, val server: String) : Message {
        /** The wire carries the ordinal. */
        enum class Status { SENT, OFFLINE, SAME_SERVER, UNAVAILABLE }

        override fun encode() = write("JUMP_RESULT") { writeUuid(player); writeByte(status.ordinal); writeUTF(server) }
    }

    /**
     * `NOTIFY`: something happened between [from] ([fromName]) and [target], who is on another server: the proxy passes
     * it to the server [target] is on, which reloads their friends and tells them.
     */
    class Notify(val kind: Kind, val target: UUID, val from: UUID, val fromName: String) : Message {
        /** The wire carries the ordinal. */
        enum class Kind { REQUESTED, ACCEPTED, DENIED, REMOVED }

        override fun encode() = write("NOTIFY") { writeByte(kind.ordinal); writeUuid(target); writeUuid(from); writeUTF(fromName) }
    }

    /** `VANISHED`: a server tells the proxy whether [player], who is on that server, is currently [vanished]. */
    class Vanished(val player: UUID, val vanished: Boolean) : Message {
        override fun encode() = write("VANISHED") { writeUuid(player); writeBoolean(vanished) }
    }

    /**
     * `MESSAGES`: the proxy's locale file (`language/<language>.yml`), gzipped UTF-8 YAML, pushed to Paper servers
     * that have `proxy.sync-messages` enabled.
     */
    class Messages(val language: String, val yaml: String) : Message {
        override fun encode(): ByteArray {
            val raw = yaml.toByteArray(Charsets.UTF_8)
            require(raw.size <= MAX_YAML_BYTES) { "Locale YAML exceeds ${MAX_YAML_BYTES / 1024} KiB (${raw.size} bytes)" }
            val compressed = gzip(raw)
            return write("MESSAGES") {
                writeUTF(language)
                writeInt(compressed.size)
                write(compressed)
            }
        }

        companion object {
            const val MAX_YAML_BYTES = 256 * 1024
        }
    }

    companion object {
        /** Reads a message written by [encode]; null for a subchannel this version doesn't know. */
        fun decode(bytes: ByteArray): Message? = DataInputStream(ByteArrayInputStream(bytes)).run {
            when (readUTF()) {
                "LOCATIONS" -> Locations(readBoolean(), List(readInt().also { require(it in 0..10_000) }) { readLocated() })
                "JOINED" -> Joined(readLocated(), if (available() > 0) readBoolean() else false)
                "MOVED" -> Moved(readLocated())
                "LEFT" -> Left(readUuid(), readUTF(), if (available() > 0) readBoolean() else false)
                "JUMP" -> Jump(readUuid(), readUuid())
                "JUMP_RESULT" -> JumpResult(readUuid(), JumpResult.Status.entries[readByte().toInt()], readUTF())
                "NOTIFY" -> Notify(Notify.Kind.entries[readByte().toInt()], readUuid(), readUuid(), readUTF())
                "VANISHED" -> Vanished(readUuid(), readBoolean())
                "MESSAGES" -> {
                    val language = readUTF()
                    val size = readInt().also { require(it in 0..Protocol.MAX_BYTES) }
                    val compressed = ByteArray(size)
                    readFully(compressed)
                    Messages(language, String(gunzip(compressed, Messages.MAX_YAML_BYTES), Charsets.UTF_8))
                }
                else -> null
            }
        }

        private fun write(subchannel: String, body: DataOutputStream.() -> Unit): ByteArray =
            ByteArrayOutputStream().also { DataOutputStream(it).apply { writeUTF(subchannel); body() } }.toByteArray()

        private fun DataOutputStream.writeUuid(uuid: UUID) { writeLong(uuid.mostSignificantBits); writeLong(uuid.leastSignificantBits) }

        private fun DataOutputStream.writeLocated(who: Located) {
            writeUuid(who.uuid)
            writeUTF(who.name)
            writeUTF(who.server)
            writeInt(who.hiddenFrom.size)
            who.hiddenFrom.forEach { writeUuid(it) }
            writeBoolean(who.vanished)
        }

        private fun DataInputStream.readUuid() = UUID(readLong(), readLong())

        private fun DataInputStream.readLocated() = Located(
            readUuid(),
            readUTF(),
            readUTF(),
            List(readInt().also { require(it in 0..10_000) }) { readUuid() }.toSet(),
            readBoolean(),
        )

        private fun gzip(bytes: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            GZIPOutputStream(out).use { it.write(bytes) }
            return out.toByteArray()
        }

        private fun gunzip(bytes: ByteArray, maxBytes: Int): ByteArray {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) { "Decompressed locale YAML exceeds $maxBytes bytes" }
                    out.write(buffer, 0, read)
                }
                return out.toByteArray()
            }
        }
    }
}
