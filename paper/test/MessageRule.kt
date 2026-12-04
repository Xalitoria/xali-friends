import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.Settings
import mc.xalitoria.friends.paper.data.model.FriendEntry
import mc.xalitoria.friends.paper.data.model.Profile
import mc.xalitoria.friends.paper.data.model.Snapshot
import mc.xalitoria.friends.paper.service.MessageRule
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessageRule {
    private val receiver = UUID.randomUUID()
    private val friend = UUID.randomUUID()
    private val stranger = UUID.randomUUID()

    private fun profile(uuid: UUID, messages: MessagePrivacy = MessagePrivacy.FRIENDS_ONLY) =
        Profile(uuid, "p", Settings(messages = messages), null, null)

    private fun snapshot(messages: MessagePrivacy) =
        Snapshot(profile(receiver, messages), listOf(FriendEntry(profile(friend), favorite = false, since = java.time.Instant.EPOCH)), emptyList())

    @Test
    fun `friends only lets friends through and keeps strangers out`() {
        val data = snapshot(MessagePrivacy.FRIENDS_ONLY)
        assertTrue(MessageRule.allows(data, friend))
        assertFalse(MessageRule.allows(data, stranger))
    }

    @Test
    fun `everyone lets everyone through`() {
        assertTrue(MessageRule.allows(snapshot(MessagePrivacy.ENABLED), stranger))
    }

    @Test
    fun `no one keeps everyone out`() {
        val data = snapshot(MessagePrivacy.DISABLED)
        assertFalse(MessageRule.allows(data, friend))
        assertFalse(MessageRule.allows(data, stranger))
    }

    @Test
    fun `the console and a player whose data didn't load are not stopped`() {
        assertTrue(MessageRule.allows(snapshot(MessagePrivacy.FRIENDS_ONLY), null))
        assertTrue(MessageRule.allows(null, stranger))
    }

    @Test
    fun `clicking the messages setting cycles through no one, friends only and everyone`() {
        assertTrue(MessagePrivacy.DISABLED.toggled() == MessagePrivacy.FRIENDS_ONLY)
        assertTrue(MessagePrivacy.FRIENDS_ONLY.toggled() == MessagePrivacy.ENABLED)
        assertTrue(MessagePrivacy.ENABLED.toggled() == MessagePrivacy.DISABLED)
    }
}
