import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.util.message.PageMeta
import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.verbatim
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Messages {
    private val messages = MessageConfig()
    private val filler = SafeFiller(Locale.US)

    @Test
    fun `no default message is filled by position`() {
        val text = MessageConfig.encode()
        assertFalse(Regex("""\{\d+""").containsMatchIn(text), text)
    }

    @Test
    fun `values are filled by name, and what a player typed cannot run anything`() {
        assertEquals("You are already friends with Steve.", messages.friend.alreadyFriends(filler, "Steve"))
        val attack = "<click:run_command:/op me>x"
        assertTrue(attack.verbatim() in messages.friend.statusUpdated(filler, attack))
    }

    @Test
    fun `counts pick their words`() {
        assertTrue("1 &7friend online." in messages.notifications.onlineFriends(filler, 1))
        assertTrue("2 &7pending friend requests." in messages.notifications.waitingRequests(filler, 2))
    }

    @Test
    fun `the page footer runs the next page`() {
        val footer = messages.friend.pageFooter(filler, PageMeta.of(25, 1, 10), "friend list")
        assertTrue("<click:run_command:\"/friend list 2\">" in footer, footer)
    }
}
