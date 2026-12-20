import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.Settings
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.data.db.DatabaseManager
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import mc.xalitoria.friends.paper.data.db.tables.FriendTable
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.toKotlinUuid

/** The friend rules against a real SQLite file. The tables read the prefix once, so one database serves every test. */
class FriendRepository {
    private val alice = UUID.randomUUID()
    private val bob = UUID.randomUUID()
    private val carol = UUID.randomUUID()

    private fun run(block: suspend () -> Unit) = runBlocking<Unit> { block() }

    private suspend fun players() {
        PlayerRepository.join(alice, "Alice${alice.toString().take(5)}", Settings())
        PlayerRepository.join(bob, "Bob${bob.toString().take(5)}", Settings())
        PlayerRepository.join(carol, "Carol${carol.toString().take(5)}", Settings())
    }

    @Test
    fun `a request is answered by accepting it`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        assertEquals(listOf(alice), FriendRepository.requests(bob, null).map { it.profile.uuid })
        assertTrue(FriendRepository.accept(bob, alice))
        assertEquals(listOf(bob), FriendRepository.friends(alice).map { it.profile.uuid })
        assertEquals(listOf(alice), FriendRepository.friends(bob).map { it.profile.uuid })
        assertTrue(FriendRepository.friends(alice).single().since.toEpochMilli() > 0)
        assertTrue(FriendRepository.requests(bob, null).isEmpty())
        assertFalse(FriendRepository.accept(bob, alice), "there is nothing left to accept")
    }

    @Test
    fun `a request can be turned down`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        assertTrue(FriendRepository.deny(bob, alice))
        assertFalse(FriendRepository.deny(bob, alice))
        assertTrue(FriendRepository.friends(alice).isEmpty())
    }

    @Test
    fun `a request older than the cutoff is gone`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        val future = System.currentTimeMillis() + 5 * 60_000
        assertTrue(FriendRepository.requests(bob, future).isEmpty())
        assertFalse(FriendRepository.accept(bob, alice), "it was removed when it expired")
    }

    @Test
    fun `asking twice keeps one request`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        FriendRepository.addRequest(alice, bob)
        assertEquals(1, FriendRepository.requests(bob, null).size)
    }

    @Test
    fun `removing a friendship ends it for both sides`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        FriendRepository.accept(bob, alice)
        assertTrue(FriendRepository.remove(bob, alice))
        assertTrue(FriendRepository.friends(alice).isEmpty())
        assertTrue(FriendRepository.friends(bob).isEmpty())
        assertFalse(FriendRepository.remove(bob, alice))
    }

    @Test
    fun `a favorite is one side's choice, whichever side that is`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        FriendRepository.accept(bob, alice)
        // Which of them is the low side of the row is by UUID, so both are tried.
        for ([owner, other] in listOf(alice to bob, bob to alice)) {
            assertEquals(true, FriendRepository.toggleFavorite(owner, other))
            assertTrue(FriendRepository.friends(owner).single().favorite)
            assertFalse(FriendRepository.friends(other).single().favorite)
            assertEquals(false, FriendRepository.toggleFavorite(owner, other))
            assertFalse(FriendRepository.friends(owner).single().favorite)
        }
        assertNull(FriendRepository.toggleFavorite(alice, carol), "they aren't friends")
    }

    @Test
    fun `a friendship is one row that either side can read`() = run {
        players()
        FriendRepository.addRequest(alice, bob)
        FriendRepository.accept(bob, alice)
        assertEquals(listOf(bob), FriendRepository.friends(alice).map { it.profile.uuid })
        assertEquals(listOf(alice), FriendRepository.friends(bob).map { it.profile.uuid })
        assertEquals(1, transaction(DatabaseManager.database) { FriendTable.selectAll().where { FriendTable.low inList listOf(alice, bob).map { it.toKotlinUuid() } }.count() }.toInt())
    }

    @Test
    fun `a player joining twice keeps their settings and takes the new name`() = run {
        val first = PlayerRepository.join(carol, "Carol", Settings(messages = MessagePrivacy.ENABLED, invites = false))
        assertEquals(MessagePrivacy.ENABLED, first.settings.messages)
        assertFalse(first.settings.invites)
        PlayerRepository.setMessagePrivacy(carol, DISABLED)
        PlayerRepository.setBooleanSetting(carol, LAST_SEEN, enabled = false)
        PlayerRepository.setStatus(carol, "building")
        val again = PlayerRepository.join(carol, "CarolNew", Settings())
        assertEquals("CarolNew", again.name)
        assertEquals(MessagePrivacy.DISABLED, again.settings.messages)
        assertFalse(again.settings.showLastSeen)
        assertEquals("building", again.status)
        assertFalse(again.settings.invites, "defaults are only for the first time")
    }

    @Test
    fun `the jump and server settings are stored, and start as the defaults say`() = run {
        val first = PlayerRepository.join(UUID.randomUUID(), "Jumper${alice.toString().take(4)}", Settings(jump = false))
        assertFalse(first.settings.jump)
        assertTrue(first.settings.showServer)
        PlayerRepository.setBooleanSetting(first.uuid, JUMP, enabled = true)
        PlayerRepository.setBooleanSetting(first.uuid, SERVER, enabled = false)
        val read = PlayerRepository.get(first.uuid)!!
        assertTrue(read.settings.jump)
        assertFalse(read.settings.showServer)
    }

    @Test
    fun `players are found by name in any case, or by uuid`() = run {
        PlayerRepository.join(bob, "BobTheBuilder", Settings())
        assertEquals(bob, PlayerRepository.find("bobthebuilder")?.uuid)
        assertEquals(bob, PlayerRepository.find(bob.toString())?.uuid)
        assertNull(PlayerRepository.find("nobody-by-this-name"))
    }

    @Test
    fun `acceptChecked enforces friend limit atomically and preserves request on limit`() = run {
        players()
        val extra = UUID.randomUUID()
        PlayerRepository.join(extra, "Extra${extra.toString().take(5)}", Settings())
        FriendRepository.addRequest(alice, bob)
        FriendRepository.addRequest(carol, bob)
        assertEquals(
            FriendRepository.AcceptResult.ACCEPTED,
            FriendRepository.acceptChecked(bob, alice, maxFriends = 1, expiredBefore = null),
        )
        assertEquals(
            FriendRepository.AcceptResult.ALREADY_FRIENDS,
            FriendRepository.acceptChecked(bob, alice, maxFriends = 1, expiredBefore = null),
        )
        assertEquals(
            FriendRepository.AcceptResult.LIMIT_REACHED,
            FriendRepository.acceptChecked(bob, carol, maxFriends = 1, expiredBefore = null),
        )
        assertEquals(listOf(carol), FriendRepository.requests(bob, null).map { it.profile.uuid })
        assertEquals(
            FriendRepository.AcceptResult.NO_REQUEST,
            FriendRepository.acceptChecked(bob, carol, maxFriends = 5, expiredBefore = System.currentTimeMillis() + 60_000),
        )
        assertEquals(
            FriendRepository.AcceptResult.NO_REQUEST,
            FriendRepository.acceptChecked(bob, extra, maxFriends = 5, expiredBefore = null),
        )
    }

    companion object {
        init {
            val file = Files.createTempFile("xalifriends-test", ".db").also { it.toFile().deleteOnExit() }
            val config = HikariConfig().apply {
                jdbcUrl = "jdbc:sqlite:$file"
                driverClassName = "org.sqlite.JDBC"
                maximumPoolSize = 1
            }
            DatabaseManager.attach(HikariDataSource(config), MainConfig().database)
        }
    }
}
