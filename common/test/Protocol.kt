import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.friends.protocol.Located
import com.xalitoria.friends.protocol.Message
import com.xalitoria.friends.protocol.Protocol
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Protocol {
    private val secret = "s3cret\n"
    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()

    private fun roundTrip(message: Message) = Protocol.open(secret, Protocol.seal(secret, message))

    @Test
    fun `locations survive the trip`() {
        val viewer = UUID.randomUUID()
        val sent = Message.Locations(true, [Located(a, "Alice", "lobby", setOf(viewer), vanished = true), Located(b, "Bob", "survival")])
        val got = assertIs<Message.Locations>(roundTrip(sent))
        assertTrue(got.replace)
        assertEquals(listOf("Alice" to "lobby", "Bob" to "survival"), got.players.map { it.name to it.server })
        assertEquals(listOf(a, b), got.players.map { it.uuid })
        assertEquals(listOf(setOf(viewer), emptySet()), got.players.map { it.hiddenFrom })
        assertEquals(listOf(true, false), got.players.map { it.vanished })
    }

    @Test
    fun `presence events survive the trip`() {
        val joinedMsg = assertIs<Message.Joined>(roundTrip(Message.Joined(Located(a, "Alice", "lobby", setOf(b), vanished = true), silent = true)))
        val joined = joinedMsg.who
        assertEquals("lobby", joined.server)
        assertEquals(setOf(b), joined.hiddenFrom)
        assertTrue(joined.vanished)
        assertTrue(joinedMsg.silent)
        assertEquals(a, assertIs<Message.Moved>(roundTrip(Message.Moved(Located(a, "Alice", "creative")))).who.uuid)
        val left = assertIs<Message.Left>(roundTrip(Message.Left(a, "Alice", silent = true)))
        assertEquals(a to "Alice", left.uuid to left.name)
        assertTrue(left.silent)
        assertFalse(assertIs<Message.Left>(roundTrip(Message.Left(a, "Alice"))).silent)
        val vanished = assertIs<Message.Vanished>(roundTrip(Message.Vanished(a, true)))
        assertEquals(a to true, vanished.player to vanished.vanished)

        // Wire compatibility: older JOINED/LEFT frames without the trailing silent boolean default to false.
        val legacyLeftBytes = ByteArrayOutputStream().also { out ->
            DataOutputStream(out).apply {
                writeUTF("LEFT")
                writeLong(a.mostSignificantBits)
                writeLong(a.leastSignificantBits)
                writeUTF("Alice")
            }
        }.toByteArray()
        val decodedLegacyLeft = assertIs<Message.Left>(Message.decode(legacyLeftBytes))
        assertEquals(a to "Alice", decodedLegacyLeft.uuid to decodedLegacyLeft.name)
        assertFalse(decodedLegacyLeft.silent)
    }

    @Test
    fun `jumps and their results survive the trip`() {
        val jump = assertIs<Message.Jump>(roundTrip(Message.Jump(a, b)))
        assertEquals(a to b, jump.player to jump.target)
        for (status in Message.JumpResult.Status.entries) {
            val result = assertIs<Message.JumpResult>(roundTrip(Message.JumpResult(a, status, "survival")))
            assertEquals(status to "survival", result.status to result.server)
        }
    }

    @Test
    fun `notices survive the trip`() {
        for (kind in Message.Notify.Kind.entries) {
            val notify = assertIs<Message.Notify>(roundTrip(Message.Notify(kind, a, b, "Bob")))
            assertEquals(listOf<Any>(kind, a, b, "Bob"), listOf(notify.kind, notify.target, notify.from, notify.fromName))
        }
    }

    @Test
    fun `a message signed with another secret, or altered, or cut short, is not opened`() {
        val frame = Protocol.seal(secret, Message.Jump(a, b))
        assertNull(Protocol.open("other", frame))
        assertNull(Protocol.open(null, frame))
        assertNull(Protocol.open("", frame))
        assertNull(Protocol.open(secret, frame.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }))
        assertNull(Protocol.open(secret, frame.copyOf(10)))
        assertNull(Protocol.open(secret, ByteArray(0)))
    }

    /** [body] with a valid signature, as a peer of another version might send it. */
    private fun signed(body: ByteArray): ByteArray = Mac.getInstance("HmacSHA256")
        .apply { init(SecretKeySpec(secret.trim().toByteArray(), "HmacSHA256")) }
        .doFinal(body) + body

    @Test
    fun `a signed message that is not one of ours is ignored`() {
        val unknown = ByteArrayOutputStream().also { DataOutputStream(it).writeUTF("SOMETHING") }.toByteArray()
        assertNull(Protocol.open(secret, signed(unknown)))
        assertNull(Protocol.open(secret, signed(Message.Jump(a, b).encode().copyOf(12))), "cut off")
    }

    @Test
    fun `a part of the locations fits a plugin message`() {
        val players = List(Message.Locations.PART) { Located(UUID.randomUUID(), "N".repeat(16), "server-".padEnd(16, 'x')) }
        assertTrue(Protocol.seal(secret, Message.Locations(true, players)).size < Protocol.MAX_BYTES)
    }

    @Test
    fun `a valid frame cannot be replayed twice`() {
        val frame = Protocol.seal(secret, Message.Jump(a, b), now = 1_000_000)
        assertIs<Message.Jump>(Protocol.open(secret, frame, now = 1_000_000))
        assertNull(Protocol.open(secret, frame, now = 1_000_005))
    }

    @Test
    fun `a copy that was kept is refused once its minute is over`() {
        val frame = Protocol.seal(secret, Message.Locations(true, [Located(a, "Alice", "lobby")]), now = 1_000_000)
        assertIs<Message.Locations>(Protocol.open(secret, frame, now = 1_000_000 + 60_000))
        assertNull(Protocol.open(secret, frame, now = 1_000_000 + 60_001))
        assertNull(Protocol.open(secret, frame, now = 1_000_000 - 60_001))
    }

    @Test
    fun `a message that was signed without the time is refused`() {
        // The envelope of an older version: the signature and the message, no version and time between them.
        val inner = Message.Locations(true, [Located(a, "Alice", "lobby")]).encode()
        assertNull(Protocol.open(secret, signed(inner)))
    }

    @Test
    fun `locale messages survive the trip compressed and fit well within a plugin frame`() {
        val yaml = MessageConfig.encode()
        val frame = Protocol.seal(secret, Message.Messages("en-us", yaml))
        assertTrue(frame.size < Protocol.MAX_BYTES / 4, "gzipped locale frame should be compact, was ${frame.size} bytes")
        val decoded = assertIs<Message.Messages>(Protocol.open(secret, frame))
        assertEquals("en-us", decoded.language)
        assertEquals(yaml, decoded.yaml)
        assertEquals(MessageConfig(), MessageConfig.decode(decoded.yaml))
    }

    @Test
    fun `oversized locale yaml is refused before encoding`() {
        assertFailsWith<IllegalArgumentException> { Message.Messages("en-us", "x".repeat(Message.Messages.MAX_YAML_BYTES + 1)).encode() }
    }
}
