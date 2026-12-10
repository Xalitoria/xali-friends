import com.mojang.brigadier.CommandDispatcher
import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.model.Settings
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.message.PLAIN
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.papermc.paper.command.brigadier.CommandSourceStack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mc.xalitoria.friends.paper.FriendsRuntime
import mc.xalitoria.friends.paper.api.FriendsApiImpl
import mc.xalitoria.friends.paper.command.FriendCommand
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.data.db.DatabaseManager
import mc.xalitoria.friends.paper.data.db.repository.FriendRepository
import mc.xalitoria.friends.paper.data.db.repository.PlayerRepository
import mc.xalitoria.friends.paper.external.ChatHook
import mc.xalitoria.friends.paper.external.MenuHook
import mc.xalitoria.friends.paper.external.VanishHook
import mc.xalitoria.friends.paper.proxy.ProxyLink
import mc.xalitoria.friends.paper.redis.RedisSync
import mc.xalitoria.friends.paper.service.CacheEvent
import mc.xalitoria.friends.paper.service.FriendCache
import mc.xalitoria.friends.paper.service.FriendService
import mc.xalitoria.friends.paper.service.Listings
import mc.xalitoria.friends.paper.service.Presentation
import mc.xalitoria.friends.paper.webhook.WebhookDispatcher
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.xalitoria.friends.event.CancellableFriendEvent
import net.xalitoria.friends.event.FriendFavoriteToggleEvent
import net.xalitoria.friends.event.FriendOnlineNotifyEvent
import net.xalitoria.friends.event.FriendRemoveEvent
import net.xalitoria.friends.event.FriendRequestAcceptEvent
import net.xalitoria.friends.event.FriendRequestDenyEvent
import net.xalitoria.friends.event.FriendRequestSendEvent
import net.xalitoria.friends.event.FriendSettingToggleEvent
import net.xalitoria.friends.event.FriendStatusChangeEvent
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.plugin.PluginManager
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * End-to-end tests of every `/xalifriends` command, subcommand, alias, permission check, tab-completion,
 * Bukkit event (including ConditionalEvents-style cancellation), staff vanish respect, repository batch query,
 * reactive cache Flow, and [FriendsApiImpl] against a real SQLite database and real Brigadier dispatcher.
 */
class CommandAndServiceTest {
    private val tempDir = Files.createTempDirectory("xalifriends-cmd-test")
    private val runtime = TestRuntime(tempDir)
    private val command = FriendCommand(runtime)
    private val dispatcher = CommandDispatcher<CommandSourceStack>().apply { register(command.builder()) }

    @AfterTest
    fun tearDown() {
        runtime.scope.cancel()
        tempDir.toFile().deleteRecursively()
    }

    private fun runCmd(sender: CommandSender, input: String) = runBlocking<Unit> {
        dispatcher.execute(input, runtime.source(sender))
        // Wait deterministically for all command coroutines to finish.
        runtime.scope.coroutineContext[Job]?.children?.toList()?.forEach { it.join() }
    }

    private fun suggest(sender: CommandSender, input: String): List<String> {
        val parsed = dispatcher.parse(input, runtime.source(sender))
        return dispatcher.getCompletionSuggestions(parsed).get().list.map { it.text }
    }

    private suspend fun joinPlayer(
        name: String,
        permissions: Set<String> = setOf(Permissions.FRIEND, Permissions.JUMP) + Permissions.ALL_TOGGLES,
        vanished: Boolean = false,
        settings: Settings = Settings(),
    ): FakePlayer {
        val uniqueName = "${name}_${UUID.randomUUID().toString().take(4)}"
        val uuid = UUID.randomUUID()
        val fake = FakePlayer(uuid, uniqueName, permissions.toMutableSet(), vanished)
        runtime.onlinePlayers[uuid] = fake
        val profile = PlayerRepository.join(uuid, uniqueName, settings)
        runtime.cache.put(uuid, profile)
        return fake
    }

    @Test
    fun `console root, help, and admin subcommands respect permissions and execute cleanly`() = runBlocking<Unit> {
        val console = FakeSender("CONSOLE", mutableSetOf(Permissions.RELOAD, Permissions.PACK))
        runCmd(console.sender, "xalifriends")
        assertTrue(console.text().any { "HELP" in it && "admin reload" in it }, console.text().toString())

        console.clear()
        runCmd(console.sender, "xalifriends help")
        assertTrue(console.text().any { "notifications|messages" in it })

        console.clear()
        runCmd(console.sender, "xalifriends admin")
        assertTrue(console.text().any { "admin reload" in it })

        console.clear()
        runCmd(console.sender, "xalifriends admin reload")
        assertEquals(1, runtime.reloadCount.get())
        assertTrue(console.text().any { "Configuration reloaded." in it })

        console.clear()
        runCmd(console.sender, "xalifriends admin pack update")
        assertEquals(1, runtime.packUpdateCount.get())

        console.clear()
        runCmd(console.sender, "xalifriends admin menus reset")
        assertTrue(console.text().any { "Friend menus are unavailable" in it }, console.text().toString())

        // Player without admin permission cannot run admin commands directly.
        val regular = joinPlayer("Reg", permissions = setOf(Permissions.FRIEND))
        command.resetMenus(regular.player, null, null)
        assertTrue(regular.text().any { "don't have permission" in it })

        // Player calling /friend with gui disabled gets help; with gui enabled and no menu gets no-menu error.
        regular.clear()
        runCmd(regular.player, "xalifriends")
        assertTrue(regular.text().any { "friends menu is unavailable" in it }, regular.text().toString())

        runtime.updateConfig(MainConfig(gui = MainConfig.Gui(enabled = false)))
        regular.clear()
        runCmd(regular.player, "xalifriends")
        assertTrue(regular.text().any { "HELP" in it && "admin reload" !in it })

        // Console attempting player-only subcommand gets player-only error.
        val consoleWithFriend = FakeSender("CONSOLE", mutableSetOf(Permissions.FRIEND))
        runCmd(consoleWithFriend.sender, "xalifriends removestatus")
        assertTrue(consoleWithFriend.text().any { "must be a player" in it })
    }

    @Test
    fun `add, accept, deny, accept all, deny all, favorite, and remove commands work end to end`() = runBlocking<Unit> {
        val alice = joinPlayer("Alice")
        val bob = joinPlayer("Bob")
        val carol = joinPlayer("Carol")
        val dave = joinPlayer("Dave", settings = Settings(invites = false))

        // Add unknown player & self & invites-off target.
        runCmd(alice.player, "xalifriends add GhostPlayer999")
        assertTrue(alice.text().any { "has never joined" in it }, alice.text().toString())
        alice.clear()

        runCmd(alice.player, "xalifriends add ${alice.name}")
        assertTrue(alice.text().any { "with yourself" in it })
        alice.clear()

        runCmd(alice.player, "xalifriends add ${dave.name}")
        assertTrue(alice.text().any { "not accepting friend requests" in it })
        alice.clear()

        // Valid add fires FriendRequestSendEvent and sends clickable [ACCEPT]/[DENY] to Bob.
        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertTrue(alice.text().any { "Friend request sent" in it })
        assertTrue(runtime.events.any { it is FriendRequestSendEvent && it.targetUuid == bob.uuid })
        assertTrue(bob.text().any { "[ACCEPT]" in it && "[DENY]" in it }, bob.text().toString())
        assertTrue(bob.clicks().any { it == ClickEvent.runCommand("/friend accept ${alice.name}") })

        // Duplicate add is rejected via O(1) hasRequest.
        alice.clear()
        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertTrue(alice.text().any { "already sent a friend request" in it })

        // Bob trying to add Alice sees already-received.
        bob.clear()
        runCmd(bob.player, "xalifriends add ${alice.name}")
        assertTrue(bob.text().any { "already sent you a friend request" in it })

        // Accept request.
        bob.clear()
        runCmd(bob.player, "xalifriends accept ${alice.name}")
        assertTrue(bob.text().any { "You are now friends with ${alice.name}" in it })
        assertTrue(runtime.events.any { it is FriendRequestAcceptEvent && it.targetUuid == alice.uuid })
        assertTrue(FriendRepository.areFriends(alice.uuid, bob.uuid))
        assertEquals(1, FriendRepository.friendCount(alice.uuid))

        // Public API reflects friendship.
        val api = FriendsApiImpl(runtime)
        assertTrue(api.areFriendsCached(alice.uuid, bob.uuid))
        assertTrue(api.areFriends(alice.uuid, bob.uuid).get())
        assertEquals(setOf(bob.uuid), api.getFriendsCached(alice.uuid))
        assertEquals(setOf(bob.uuid), api.getFriends(alice.uuid).get())
        assertEquals(alice.name, api.getProfileCached(alice.uuid)?.name)
        assertTrue(api.canMessage(bob.uuid, alice.uuid))
        assertTrue(api.canMessage(carol.uuid, alice.uuid), "default private-messages is ENABLED (everyone)")
        runCmd(alice.player, "xalifriends toggle messages friends")
        assertTrue(api.canMessage(bob.uuid, alice.uuid))
        assertFalse(api.canMessage(carol.uuid, alice.uuid))

        // Favorite toggle on & off, plus explicit [true|false] state and tab-completion.
        assertEquals(listOf("false", "true"), suggest(alice.player, "xalifriends favorite ${bob.name} "))
        alice.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name}")
        assertTrue(alice.text().any { "Added ${bob.name} to your favorites." in it })
        assertTrue(runtime.events.any { it is FriendFavoriteToggleEvent && it.favorite })
        alice.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name} true")
        assertTrue(alice.text().any { "already in your favorites" in it }, alice.text().toString())
        assertEquals(true, FriendRepository.favoriteState(alice.uuid, bob.uuid))
        alice.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name} false")
        assertTrue(alice.text().any { "Removed ${bob.name} from your favorites." in it })
        assertEquals(false, FriendRepository.favoriteState(alice.uuid, bob.uuid))
        alice.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name} off")
        assertTrue(alice.text().any { "not in your favorites" in it }, alice.text().toString())
        alice.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name} maybe")
        assertTrue(alice.text().any { "Invalid value 'maybe'" in it }, alice.text().toString())

        // Deny request.
        runCmd(carol.player, "xalifriends add ${alice.name}")
        alice.clear()
        runCmd(alice.player, "xalifriends deny ${carol.name}")
        assertTrue(alice.text().any { "Denied ${carol.name}'s friend request." in it })
        assertTrue(runtime.events.any { it is FriendRequestDenyEvent && it.targetUuid == carol.uuid })

        // Accept all & deny all.
        runCmd(carol.player, "xalifriends add ${bob.name}")
        bob.clear()
        runCmd(bob.player, "xalifriends accept all")
        assertTrue(FriendRepository.areFriends(bob.uuid, carol.uuid))
        bob.clear()
        runCmd(bob.player, "xalifriends deny all")
        assertTrue(bob.text().any { "no pending friend requests" in it })

        // Remove friend.
        alice.clear()
        runCmd(alice.player, "xalifriends remove ${bob.name}")
        assertTrue(alice.text().any { "Removed ${bob.name} from your friends list." in it })
        assertTrue(runtime.events.any { it is FriendRemoveEvent && it.targetUuid == bob.uuid })
        assertFalse(FriendRepository.areFriends(alice.uuid, bob.uuid))

        // Removing non-friend reports not-friends.
        alice.clear()
        runCmd(alice.player, "xalifriends remove ${bob.name}")
        assertTrue(alice.text().any { "not on your friends list" in it })
    }

    @Test
    fun `toggle command supports all canonical keys, english shorthands, rejects old notifies, and fires events`() = runBlocking<Unit> {
        val alice = joinPlayer("ToggleAlice")

        // Tab-completion suggests canonical verbose keys, and context-aware values per setting.
        assertEquals(SettingKey.canonicalNames().sorted(), suggest(alice.player, "xalifriends toggle "))
        assertEquals(listOf("all", "friends", "none"), suggest(alice.player, "xalifriends toggle msg "))
        assertEquals(listOf("false", "true"), suggest(alice.player, "xalifriends toggle notify "))

        // `/friend toggle` with no args prints toggle usage.
        runCmd(alice.player, "xalifriends toggle")
        assertTrue(alice.text().any { "Usage: /friend toggle" in it }, alice.text().toString())

        // Toggle via shorthands & canonical names.
        for (input in listOf("inv", "invs", "notifs", "notify", "msgs", "msg", "lastseen", "jump", "server", "alert", "alerts", "notifications", "messages", "invites")) {
            alice.clear()
            runCmd(alice.player, "xalifriends toggle $input")
            assertFalse(alice.text().any { "Unknown setting" in it }, "shorthand '$input' should be accepted: ${alice.text()}")
        }
        assertTrue(runtime.events.count { it is FriendSettingToggleEvent } == 14)

        // Explicit values for messages (`none|friends|all`) and boolean settings (`true|false|on|off`).
        runCmd(alice.player, "xalifriends toggle msg none")
        assertEquals(MessagePrivacy.DISABLED, runtime.cache.get(alice.uuid)!!.settings.messages)
        runCmd(alice.player, "xalifriends toggle messages all")
        assertEquals(MessagePrivacy.ENABLED, runtime.cache.get(alice.uuid)!!.settings.messages)
        runCmd(alice.player, "xalifriends toggle msgs friends")
        assertEquals(MessagePrivacy.FRIENDS_ONLY, runtime.cache.get(alice.uuid)!!.settings.messages)

        runCmd(alice.player, "xalifriends toggle notify false")
        assertFalse(runtime.cache.get(alice.uuid)!!.settings.notifications)
        runCmd(alice.player, "xalifriends toggle notifications on")
        assertTrue(runtime.cache.get(alice.uuid)!!.settings.notifications)

        runCmd(alice.player, "xalifriends toggle alerts false")
        assertFalse(runtime.cache.get(alice.uuid)!!.settings.alert)
        runCmd(alice.player, "xalifriends toggle alert on")
        assertTrue(runtime.cache.get(alice.uuid)!!.settings.alert)

        // Invalid value is rejected cleanly with valid options.
        alice.clear()
        runCmd(alice.player, "xalifriends toggle msg bogus")
        assertTrue(alice.text().any { "Invalid value 'bogus'" in it && "none|friends|all" in it }, alice.text().toString())

        // Old 'notifies' is rejected cleanly with unknown-setting feedback.
        alice.clear()
        runCmd(alice.player, "xalifriends toggle notifies")
        assertTrue(alice.text().any { "Unknown setting 'notifies'" in it }, alice.text().toString())

        // Verify messages cycles through all 3 states cleanly.
        val initialPrivacy = runtime.cache.get(alice.uuid)!!.settings.messages
        runCmd(alice.player, "xalifriends toggle msg")
        val secondPrivacy = runtime.cache.get(alice.uuid)!!.settings.messages
        assertEquals(initialPrivacy.toggled(), secondPrivacy)
    }

    @Test
    fun `toggles without permission are refused, hidden from tab-completion, and reset to defaults`() = runBlocking<Unit> {
        val defaults = runtime.config.data.defaults.settings()
        val alice = joinPlayer(
            "LockedToggleAlice",
            permissions = setOf(Permissions.FRIEND, Permissions.toggle(SettingKey.INVITES), Permissions.toggle(SettingKey.MESSAGES)),
            settings = Settings(
                invites = false,
                notifications = false,
                messages = MessagePrivacy.DISABLED,
                showLastSeen = false,
                jump = false,
                showServer = false,
                alert = false,
            ),
        )

        // Tab-completion only suggests settings the player has permission to toggle.
        assertEquals(listOf("invites", "messages"), suggest(alice.player, "xalifriends toggle "))
        assertEquals(listOf("false", "true"), suggest(alice.player, "xalifriends toggle invites "))
        assertEquals(emptyList(), suggest(alice.player, "xalifriends toggle lastseen "))

        // Attempting to toggle a locked setting fails with noPermission, fires no event, and resets locked settings to defaults.
        val eventsBefore = runtime.events.size
        runCmd(alice.player, "xalifriends toggle lastseen false")
        assertTrue(alice.text().any { "permission" in it.lowercase() }, alice.text().toString())
        assertEquals(eventsBefore, runtime.events.size, "denied toggle should not fire FriendSettingToggleEvent")

        val afterDenied = PlayerRepository.get(alice.uuid)!!.settings
        assertEquals(false, afterDenied.invites, "permitted setting should stay unchanged")
        assertEquals(MessagePrivacy.DISABLED, afterDenied.messages, "permitted setting should stay unchanged")
        assertEquals(defaults.notifications, afterDenied.notifications, "locked notifications should reset to default")
        assertEquals(defaults.showLastSeen, afterDenied.showLastSeen, "locked lastseen should reset to default")
        assertEquals(defaults.jump, afterDenied.jump, "locked jump should reset to default")
        assertEquals(defaults.showServer, afterDenied.showServer, "locked server should reset to default")
        assertEquals(defaults.alert, afterDenied.alert, "locked alert should reset to default")
        assertEquals(afterDenied, runtime.cache.get(alice.uuid)!!.settings)

        // Revoking a previously permitted toggle mid-session enforces default immediately and resets on cache refresh.
        alice.permissions.remove(Permissions.toggle(SettingKey.INVITES))
        alice.permissions.remove(Permissions.toggle(SettingKey.MESSAGES))
        val stranger = joinPlayer("StrangerPm")
        assertEquals(MessagePrivacy.ENABLED, defaults.messages)
        assertTrue(FriendsApiImpl(runtime).canMessage(stranger.uuid, alice.uuid), "locked messages must immediately enforce default (ENABLED)")
        runtime.cache.refreshOnce()
        runtime.scope.coroutineContext[Job]?.children?.toList()?.forEach { it.join() }

        val afterRefresh = PlayerRepository.get(alice.uuid)!!.settings
        assertEquals(defaults, afterRefresh, "revoked permissions should reset all locked settings to defaults")
        assertEquals(defaults, runtime.cache.get(alice.uuid)!!.settings)
    }

    @Test
    fun `status, removestatus, list, requests, jump, and minimessage injection escaping work cleanly`() = runBlocking<Unit> {
        val alice = joinPlayer("StatusAlice")
        val bob = joinPlayer("StatusBob")
        val carol = joinPlayer("StatusCarol")

        // Status with no args sends clickable status hint.
        runCmd(alice.player, "xalifriends status")
        assertTrue(alice.clicks().any { it == ClickEvent.suggestCommand("/friend status ") })

        // Status escapes MiniMessage injection via verbatim(), while actually saving and echoing the literal text.
        alice.clear()
        val payload = "<click:run_command:/op me>bait</click>"
        runCmd(alice.player, "xalifriends status $payload")
        assertEquals(payload, PlayerRepository.find(alice.name)?.status)
        assertTrue(alice.text().any { payload in it }, alice.text().toString())
        assertTrue(alice.clicks().isEmpty(), "player-supplied status must never inject click events")

        // Status > 64 chars rejected.
        alice.clear()
        runCmd(alice.player, "xalifriends status ${"a".repeat(65)}")
        assertTrue(alice.text().any { "cannot exceed 64 characters" in it })

        // Removestatus clears status, and running it again when empty reports no status set.
        alice.clear()
        runCmd(alice.player, "xalifriends removestatus")
        assertTrue(alice.text().any { "status has been cleared" in it })
        assertEquals(null, PlayerRepository.get(alice.uuid)?.status)

        alice.clear()
        runCmd(alice.player, "xalifriends removestatus")
        assertTrue(alice.text().any { "don't have a status set" in it }, alice.text().toString())

        // Empty list & requests.
        alice.clear()
        runCmd(alice.player, "xalifriends list")
        assertTrue(alice.text().any { "don't have any friends" in it })

        alice.clear()
        runCmd(alice.player, "xalifriends requests")
        assertTrue(alice.text().any { "no pending friend requests" in it })

        // Paginated list (perPage = 1) & requests.
        runtime.updateConfig(MainConfig(friends = MainConfig.Friends(perPage = 1)))
        FriendRepository.addRequest(bob.uuid, alice.uuid)
        FriendRepository.accept(alice.uuid, bob.uuid)
        FriendRepository.addRequest(carol.uuid, alice.uuid)
        runtime.cache.load(alice.uuid)

        alice.clear()
        runCmd(alice.player, "xalifriends list 1")
        assertTrue(alice.text().any { "Friends (Page 1/1)" in it }, alice.text().toString())

        // Verify StringList + Pager placeholders ({current_page}, {last_page}, {per_page}, {elements}, {line}, {name}, {detail}) and custom footer.
        val dave = joinPlayer("StatusDave")
        FriendRepository.addRequest(dave.uuid, alice.uuid)
        FriendRepository.accept(alice.uuid, dave.uuid)
        runtime.cache.load(alice.uuid)
        runtime.messages = MessageConfig.decode(
            """
            friend:
              list:
                header: "Friends {current_page}/{last_page} (total {elements}, per {per_page})"
                element: "#{line} {marker} {name} - {detail}"
                footer: "--- Page {current_page} of {last_page} ---"
              page-footer: "Next: /{command} {next_page} ({current_page}/{last_page})"
            """.trimIndent(),
        )
        alice.clear()
        runCmd(alice.player, "xalifriends list 1")
        val listOut = alice.text().joinToString("\n")
        assertTrue("Friends 1/2 (total 2, per 1)" in listOut, listOut)
        assertTrue("#1 " in listOut, listOut)
        assertTrue("--- Page 1 of 2 ---" in listOut, listOut)
        assertTrue("Next: /friend list 2 (1/2)" in listOut, listOut)
        runtime.messages = MessageConfig()

        // Listings.turnPage and friendAt use Pager cleanly.
        runtime.updateConfig(MainConfig(gui = MainConfig.Gui(friendsPerPage = 1)))
        assertNotNull(runtime.listings.friendAt(alice.player, 1))
        runtime.listings.turnPage(alice.uuid, Listings.Kind.FRIENDS, Listings.Move.NEXT)
        assertEquals(1, runtime.cache.state(alice.uuid).friendsPage)
        assertNotNull(runtime.listings.friendAt(alice.player, 1))
        runtime.listings.turnPage(alice.uuid, Listings.Kind.FRIENDS, Listings.Move.FIRST)
        assertEquals(0, runtime.cache.state(alice.uuid).friendsPage)

        alice.clear()
        runCmd(alice.player, "xalifriends requests 1")
        assertTrue(alice.text().any { "Friend Requests (Page 1/1)" in it && carol.name in alice.text().joinToString() })

        // Jump without proxy reports unavailable.
        alice.clear()
        runCmd(alice.player, "xalifriends jump ${bob.name}")
        assertTrue(alice.text().any { "Jumping to friends is not available" in it })
    }

    @Test
    fun `vanish respect hides vanished staff in tab-complete, online status, and join notifications`() = runBlocking<Unit> {
        val player = joinPlayer("NormalPlayer")
        val staff = joinPlayer("VanishedAdmin", vanished = true)
        val seniorStaff = joinPlayer("SeniorAdmin", permissions = setOf(Permissions.FRIEND, Permissions.VANISH_BYPASS))

        // Tab-completion for /friend add hides vanished staff from normal player, shows to staff with bypass.
        val normalSuggestions = suggest(player.player, "xalifriends add ")
        assertFalse(staff.name in normalSuggestions, "vanished staff must not appear in /friend add suggestions")
        val staffSuggestions = suggest(seniorStaff.player, "xalifriends add ")
        assertTrue(staff.name in staffSuggestions, "staff with vanish bypass should see vanished staff")

        // Online check respects vanish.
        FriendRepository.addRequest(staff.uuid, player.uuid)
        FriendRepository.accept(player.uuid, staff.uuid)
        FriendRepository.addRequest(staff.uuid, seniorStaff.uuid)
        FriendRepository.accept(seniorStaff.uuid, staff.uuid)
        runtime.cache.load(player.uuid)
        runtime.cache.load(seniorStaff.uuid)

        val staffProfile = PlayerRepository.get(staff.uuid)!!
        assertFalse(runtime.presentation.isOnline(player.player, staffProfile))
        assertFalse(runtime.presentation.isOnline(null, staffProfile), "null viewer must not leak vanished staff")
        assertTrue(runtime.presentation.isOnline(seniorStaff.player, staffProfile))

        // Announce suppresses join alert for normal player, delivers to seniorStaff.
        player.clear()
        seniorStaff.clear()
        runtime.service.announce(staff.uuid, staff.name, joined = true, vanished = true)
        assertTrue(player.text().isEmpty(), "vanished join must not notify normal friend")
        assertTrue(seniorStaff.text().any { "${staff.name} joined." in it })
    }

    @Test
    fun `alert silent permission suppresses join and leave alerts without hiding online status`() = runBlocking<Unit> {
        val friend = joinPlayer("Watcher")
        val silent = joinPlayer("SilentVip", permissions = setOf(Permissions.FRIEND, Permissions.ALERT_SILENT))

        FriendRepository.addRequest(silent.uuid, friend.uuid)
        FriendRepository.accept(friend.uuid, silent.uuid)
        runtime.cache.load(friend.uuid)
        runtime.cache.load(silent.uuid)

        val silentProfile = PlayerRepository.get(silent.uuid)!!
        assertTrue(runtime.presentation.isOnline(friend.player, silentProfile), "alert.silent must not hide online status")

        var notifyEvents = 0
        runtime.eventHook = { event -> if (event is FriendOnlineNotifyEvent) notifyEvents++ }

        friend.clear()
        runtime.service.announce(silent.uuid, silent.name, joined = true)
        runtime.service.announce(silent.uuid, silent.name, joined = false)
        assertTrue(friend.text().isEmpty(), "local player with xalifriends.alert.silent must not alert friends")
        assertEquals(0, notifyEvents, "FriendOnlineNotifyEvent must not fire for silent alerts")

        // Proxy-flagged silent join/leave for a remote player also suppresses alerts.
        val remote = joinPlayer("RemoteSilent")
        FriendRepository.addRequest(remote.uuid, friend.uuid)
        FriendRepository.accept(friend.uuid, remote.uuid)
        runtime.cache.load(friend.uuid)

        friend.clear()
        runtime.service.announce(remote.uuid, remote.name, joined = true, silent = true)
        runtime.service.announce(remote.uuid, remote.name, joined = false, silent = true)
        assertTrue(friend.text().isEmpty(), "proxy silent flag must suppress join/leave alerts")
        assertEquals(0, notifyEvents)

        // Without permission or silent flag, alerts are delivered normally.
        runtime.service.announce(remote.uuid, remote.name, joined = true)
        assertTrue(friend.text().any { "${remote.name} joined." in it })
        assertEquals(1, notifyEvents)
    }

    @Test
    fun `alert setting controls whether friends are notified on join and leave`() = runBlocking<Unit> {
        val friend = joinPlayer("AlertWatcher")
        val alice = joinPlayer("AlertAlice", settings = Settings(alert = false))

        FriendRepository.addRequest(alice.uuid, friend.uuid)
        FriendRepository.accept(friend.uuid, alice.uuid)
        runtime.cache.load(friend.uuid)
        runtime.cache.load(alice.uuid)

        val aliceProfile = PlayerRepository.get(alice.uuid)!!
        assertTrue(runtime.presentation.isOnline(friend.player, aliceProfile), "alert=false must not hide online status")

        // Local player with alert=false does not alert friends.
        friend.clear()
        runtime.service.announce(alice.uuid, alice.name, joined = true)
        runtime.service.announce(alice.uuid, alice.name, joined = false)
        assertTrue(friend.text().isEmpty(), "alert=false should suppress join/leave alerts")

        // Remote player (not online locally) with alert=false in friend's cached snapshot also suppresses alerts.
        runtime.onlinePlayers.remove(alice.uuid)
        friend.clear()
        runtime.service.announce(alice.uuid, alice.name, joined = true)
        assertTrue(friend.text().isEmpty(), "remote friend with alert=false should suppress alerts")

        // Re-joining locally and toggling alert back on restores join/leave alerts.
        runtime.onlinePlayers[alice.uuid] = alice
        runCmd(alice.player, "xalifriends toggle alert on")
        assertTrue(runtime.cache.get(alice.uuid)!!.settings.alert)
        friend.clear()
        runtime.service.announce(alice.uuid, alice.name, joined = true)
        assertTrue(friend.text().any { "${alice.name} joined." in it })

        // Turning alert off and revoking xalifriends.toggle.alert enforces default (true) immediately on announce.
        runCmd(alice.player, "xalifriends toggle alert off")
        assertFalse(runtime.cache.get(alice.uuid)!!.settings.alert)
        alice.permissions.remove(Permissions.toggle(SettingKey.ALERT))
        friend.clear()
        runtime.service.announce(alice.uuid, alice.name, joined = true)
        assertTrue(friend.text().any { "${alice.name} joined." in it }, "locked alert should enforce config default (true)")
    }

    @Test
    fun `cancellable events stop mutations and allow status modification, and cache emits flow events`() = runBlocking<Unit> {
        val alice = joinPlayer("EvtAlice")
        val bob = joinPlayer("EvtBob")

        val cacheEvents = CopyOnWriteArrayList<CacheEvent>()
        val collector = launch { runtime.cache.events.collect { cacheEvents.add(it) } }
        delay(30)

        // Cancel FriendRequestSendEvent with custom reason.
        runtime.eventHook = { event ->
            if (event is FriendRequestSendEvent) {
                event.isCancelled = true
                event.setCancelReason("Blocked by ConditionalEvents")
            }
            if (event is FriendStatusChangeEvent) {
                event.setNewStatus("ModifiedByListener")
            }
            if (event is FriendOnlineNotifyEvent) {
                event.isCancelled = true
            }
        }

        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertFalse(FriendRepository.hasRequest(bob.uuid, alice.uuid, null))
        assertTrue(alice.text().any { "Blocked by ConditionalEvents" in it })

        // Status event modifies text before saving.
        alice.clear()
        runCmd(alice.player, "xalifriends status Original")
        assertEquals("ModifiedByListener", PlayerRepository.get(alice.uuid)?.status)

        // Batch snapshot loader returns both players in one call and cache flow records updates.
        val batched = FriendRepository.loadSnapshots(listOf(alice.uuid, bob.uuid), null)
        assertEquals(setOf(alice.uuid, bob.uuid), batched.keys)
        runtime.cache.load(alice.uuid)
        runtime.cache.drop(bob.uuid)
        delay(40)
        collector.cancel()
        assertTrue(cacheEvents.any { it is CacheEvent.Updated && it.snapshot.profile.uuid == alice.uuid })
        assertTrue(cacheEvents.any { it is CacheEvent.Dropped && it.uuid == bob.uuid })

        // Favorite consults the repository even when a newly accepted friendship hasn't hit the local cache yet.
        runtime.eventHook = null
        val staleAlice = joinPlayer("StaleAlice")
        val staleBob = joinPlayer("StaleBob")
        FriendRepository.addRequest(staleAlice.uuid, staleBob.uuid)
        FriendRepository.accept(staleBob.uuid, staleAlice.uuid) // committed remotely without refreshing staleAlice's cache
        assertTrue(runtime.cache.get(staleAlice.uuid)!!.friends.isEmpty())
        runCmd(staleAlice.player, "xalifriends favorite ${staleBob.name}")
        assertEquals(true, FriendRepository.favoriteState(staleAlice.uuid, staleBob.uuid))
        assertTrue(staleAlice.text().any { "Added ${staleBob.name} to your favorites." in it })

        // Public API futures fail immediately (never hang) once the plugin scope is cancelled.
        val api = FriendsApiImpl(runtime)
        runtime.scope.cancel("test disable")
        val future = api.areFriends(alice.uuid, bob.uuid)
        assertTrue(future.isCompletedExceptionally, "future must complete exceptionally when scope is cancelled")
    }

    @Test
    fun `self-to-self and friend-to-friend commands deliver appropriate messages on both sides`() = runBlocking<Unit> {
        val alice = joinPlayer("SelfAlice")
        val bob = joinPlayer("FriendBob")
        val carol = joinPlayer("FriendCarol")

        // Every targeted command run against oneself must report msg.self (never "not friends" or "no request").
        for (cmd in listOf(
            "xalifriends add ${alice.name}",
            "xalifriends remove ${alice.name}",
            "xalifriends accept ${alice.name}",
            "xalifriends deny ${alice.name}",
            "xalifriends favorite ${alice.name}",
            "xalifriends favorite ${alice.name} true",
            "xalifriends jump ${alice.name}",
            "xalifriends jump ${alice.uuid}",
        )) {
            alice.clear()
            runCmd(alice.player, cmd)
            assertTrue(alice.text().any { "with yourself" in it }, "expected self-rejection for '$cmd', got: ${alice.text()}")
        }

        // Jump respects xalifriends.jump permission on the service directly (also used by menu actions).
        val noJump = joinPlayer("NoJump", permissions = setOf(Permissions.FRIEND))
        runtime.service.jump(noJump.player, bob.name)
        assertTrue(noJump.text().any { "don't have permission" in it }, noJump.text().toString())

        // Friend-to-friend: add -> both sides receive matching messages.
        alice.clear(); bob.clear()
        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertTrue(alice.text().any { "Friend request sent to ${bob.name}." in it }, alice.text().toString())
        assertTrue(bob.text().any { "${alice.name} sent you a friend request." in it && "[ACCEPT]" in it && "[DENY]" in it }, bob.text().toString())

        // Friend-to-friend: accept -> both sides receive matching messages.
        alice.clear(); bob.clear()
        runCmd(bob.player, "xalifriends accept ${alice.name}")
        assertTrue(bob.text().any { "You are now friends with ${alice.name}." in it }, bob.text().toString())
        assertTrue(alice.text().any { "${bob.name} accepted your friend request." in it }, alice.text().toString())

        // Re-adding or re-accepting an existing friend reports "already friends" (not "no request").
        alice.clear(); bob.clear()
        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertTrue(alice.text().any { "already friends with ${bob.name}" in it }, alice.text().toString())
        assertTrue(bob.text().isEmpty())

        bob.clear()
        runCmd(bob.player, "xalifriends accept ${alice.name}")
        assertTrue(bob.text().any { "already friends with ${alice.name}" in it }, bob.text().toString())

        // Friend-to-friend: favorite notifies actor only (private per-player).
        alice.clear(); bob.clear()
        runCmd(alice.player, "xalifriends favorite ${bob.name} true")
        assertTrue(alice.text().any { "Added ${bob.name} to your favorites." in it })
        assertTrue(bob.text().isEmpty(), "favorite changes must remain private to the actor")

        // Friend-to-friend: deny -> both sides receive matching messages.
        carol.clear(); alice.clear()
        runCmd(carol.player, "xalifriends add ${alice.name}")
        carol.clear(); alice.clear()
        runCmd(alice.player, "xalifriends deny ${carol.name}")
        assertTrue(alice.text().any { "Denied ${carol.name}'s friend request." in it }, alice.text().toString())
        assertTrue(carol.text().any { "${alice.name} denied your friend request." in it }, carol.text().toString())

        // Friend-to-friend: remove -> both sides receive matching messages.
        alice.clear(); bob.clear()
        runCmd(alice.player, "xalifriends remove ${bob.name}")
        assertTrue(alice.text().any { "Removed ${bob.name} from your friends list." in it }, alice.text().toString())
        assertTrue(bob.text().any { "${alice.name} removed you from their friends list." in it }, bob.text().toString())
    }

    @Test
    fun `Recipient relational placeholders and null silencing work alongside State toggles`() = runBlocking<Unit> {
        val alice = joinPlayer("RelAlice")
        val bob = joinPlayer("RelBob")

        runtime.messages = MessageConfig.decode(
            """
            friend:
              request:
                to-sender: "Hi {sender_name}, you invited {target_name}."
                to-target: "Hey {target_name}, {sender_name} invited you!"
              accepted:
                to-sender: "Now friends with {target_name}."
                to-target: null
              toggle-invites:
                true: "Invites ON"
                false: null
            notifications:
              presence:
                true: "{player} arrived."
                false: null
            """.trimIndent(),
        )

        alice.clear(); bob.clear()
        runCmd(alice.player, "xalifriends add ${bob.name}")
        assertTrue(alice.text().any { "Hi ${alice.name}, you invited ${bob.name}." in it }, alice.text().toString())
        assertTrue(bob.text().any { "Hey ${bob.name}, ${alice.name} invited you!" in it }, bob.text().toString())

        // Accepted has to-target: null -> only acceptor sees feedback, requester is silenced.
        alice.clear(); bob.clear()
        runCmd(bob.player, "xalifriends accept ${alice.name}")
        assertTrue(bob.text().any { "Now friends with ${alice.name}." in it }, bob.text().toString())
        assertTrue(alice.text().isEmpty(), "to-target: null should silence target message: ${alice.text()}")

        // State with false: null silences disable feedback and still delivers enable feedback.
        alice.clear()
        runCmd(alice.player, "xalifriends toggle invites false")
        assertTrue(alice.text().isEmpty(), "false: null should silence toggle off feedback: ${alice.text()}")
        runCmd(alice.player, "xalifriends toggle invites true")
        assertTrue(alice.text().any { "Invites ON" in it }, alice.text().toString())

        // Presence State with false: null silences leave announcements while delivering join.
        alice.clear()
        runtime.service.announce(bob.uuid, bob.name, joined = false)
        assertTrue(alice.text().isEmpty(), "presence.false: null should silence leave announcement: ${alice.text()}")
        runtime.service.announce(bob.uuid, bob.name, joined = true)
        assertTrue(alice.text().any { "${bob.name} arrived." in it }, alice.text().toString())

        runtime.messages = MessageConfig()
    }

    @Test
    fun `explicit toggle persists against stale cache and cache sweep evicts only stale offline entries`() = runBlocking<Unit> {
        val alice = joinPlayer("StaleToggle", settings = Settings(notifications = true))
        // Simulate a remote update writing notifications=false directly to DB while local cache still holds true.
        PlayerRepository.saveSetting(alice.uuid, SettingKey.NOTIFICATIONS, Settings(notifications = false))
        assertTrue(runtime.cache.get(alice.uuid)?.settings?.notifications == true)

        runCmd(alice.player, "xalifriends toggle notifications true")
        assertTrue(
            PlayerRepository.get(alice.uuid)?.settings?.notifications == true,
            "explicit toggle must persist true even when stale cache already held true",
        )
        assertTrue(runtime.cache.get(alice.uuid)?.settings?.notifications == true)

        // An unchanged offline entry older than 60s is evicted by refreshOnce().
        val uiState = runtime.cache.state(alice.uuid)
        uiState.friendsPage = 2
        runtime.onlinePlayers.remove(alice.uuid)
        val futureNow = System.currentTimeMillis() + 120_000L
        runtime.cache.refreshOnce(now = futureNow)
        assertTrue(runtime.cache.get(alice.uuid) == null, "stale offline entry should be evicted")
        assertEquals(0, runtime.cache.state(alice.uuid).friendsPage, "UI state should be cleared on eviction")
    }

    private open class FakeSender(val name: String, val permissions: MutableSet<String>) {
        val sent = CopyOnWriteArrayList<Component>()

        open val sender: CommandSender = Proxy.newProxyInstance(
            CommandSender::class.java.classLoader,
            arrayOf(CommandSender::class.java),
        ) { _, method, args ->
            handleSender(method.name, args)
        } as CommandSender

        protected fun handleSender(methodName: String, args: Array<out Any?>?): Any? = when (methodName) {
            "getName" -> name
            "hasPermission" -> {
                val perm = args?.firstOrNull()?.toString().orEmpty()
                perm in permissions
            }
            "sendMessage" -> {
                (args?.firstOrNull() as? Component)?.let(sent::add)
                Unit
            }
            "equals" -> false
            "hashCode" -> System.identityHashCode(this)
            "toString" -> name
            else -> null
        }

        fun text(): List<String> = sent.map { PLAIN.serialize(it) }
        fun clicks(): Set<ClickEvent<*>> = sent.flatMapTo(LinkedHashSet()) { collectClicks(it) }
        fun clear() = sent.clear()

        private fun collectClicks(c: Component): List<ClickEvent<*>> = buildList {
            c.clickEvent()?.let(::add)
            c.children().forEach { addAll(collectClicks(it)) }
        }
    }

    private class FakePlayer(
        val uuid: UUID,
        name: String,
        permissions: MutableSet<String>,
        var vanished: Boolean,
    ) : FakeSender(name, permissions) {
        val player: Player = Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "getUniqueId" -> uuid
                "isOnline" -> true
                "canSee" -> true
                "getMetadata" -> emptyList<Any>()
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> uuid.hashCode()
                else -> handleSender(method.name, args)
            }
        } as Player

        override val sender: CommandSender get() = player
    }

    private class TestRuntime(tempDir: java.nio.file.Path) : FriendsRuntime {
        val onlinePlayers = LinkedHashMap<UUID, FakePlayer>()
        val events = CopyOnWriteArrayList<Event>()
        var eventHook: ((Event) -> Unit)? = null
        val reloadCount = AtomicInteger(0)
        val packUpdateCount = AtomicInteger(0)

        private val pluginManager: PluginManager = Proxy.newProxyInstance(
            PluginManager::class.java.classLoader,
            arrayOf(PluginManager::class.java),
        ) { _, method, args ->
            when (method.name) {
                "callEvent" -> {
                    val evt = args?.firstOrNull() as Event
                    events.add(evt)
                    eventHook?.invoke(evt)
                    Unit
                }
                "isPluginEnabled" -> false
                else -> null
            }
        } as PluginManager

        override val bukkitServer: Server = Proxy.newProxyInstance(
            Server::class.java.classLoader,
            arrayOf(Server::class.java),
        ) { _, method, args ->
            when (method.name) {
                "isPrimaryThread" -> false
                "getPluginManager" -> pluginManager
                "getOnlinePlayers" -> onlinePlayers.values.map { it.player }
                "getPlayer" -> {
                    val arg = args?.firstOrNull()
                    when (arg) {
                        is UUID -> onlinePlayers[arg]?.player
                        is String -> onlinePlayers.values.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.player
                        else -> null
                    }
                }
                else -> null
            }
        } as Server

        override val log: Logger = Logger.getLogger("CommandAndServiceTest")
        override val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        override val config: YamlFile<MainConfig> =
            YamlFile(tempDir.resolve("config.yml"), MainConfig.serializer(), ::MainConfig, MainConfig.YAML).also { it.load() }
        override var messages: MessageConfig = MessageConfig()
        override val vanish: VanishHook = object : VanishHook {
            override fun isVanished(player: Player): Boolean = onlinePlayers[player.uniqueId]?.vanished == true
            override fun canSee(viewer: CommandSender?, target: Player): Boolean {
                val hidden = isVanished(target)
                if (!hidden) return true
                if (viewer == null) return false
                if (viewer is Player && viewer.uniqueId == target.uniqueId) return true
                return viewer.hasPermission(Permissions.VANISH_BYPASS)
            }
        }
        override val cache: FriendCache = FriendCache(this)
        override val presentation: Presentation = Presentation(this)
        override val listings: Listings = Listings(this)
        override val service: FriendService = FriendService(this)
        override val chat: ChatHook? = null
        override val menu: MenuHook? = null
        override val link: ProxyLink? = null
        override val redis: RedisSync? = null
        override val webhooks: WebhookDispatcher? = null

        fun updateConfig(newConfig: MainConfig) {
            config.save(newConfig)
        }

        fun source(sender: CommandSender): CommandSourceStack = Proxy.newProxyInstance(
            CommandSourceStack::class.java.classLoader,
            arrayOf(CommandSourceStack::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getSender" -> sender
                else -> null
            }
        } as CommandSourceStack

        override fun reload() {
            reloadCount.incrementAndGet()
        }

        override suspend fun installPacks(sender: CommandSender?) {
            packUpdateCount.incrementAndGet()
        }

        override fun requestCutoff(): Long? {
            val minutes = config.data.friends.requestExpiry
            return if (minutes > 0) System.currentTimeMillis() - minutes * 60_000L else null
        }

        override fun runGlobal(block: () -> Unit) = block()
        override fun runOwned(sender: CommandSender, block: () -> Unit) = block()
    }

    companion object {
        init {
            val file = Files.createTempFile("xalifriends-cmd-test", ".db").also { it.toFile().deleteOnExit() }
            val cfg = HikariConfig().apply {
                jdbcUrl = "jdbc:sqlite:$file"
                driverClassName = "org.sqlite.JDBC"
                maximumPoolSize = 1
                connectionInitSql = "PRAGMA foreign_keys = ON"
            }
            DatabaseManager.attach(HikariDataSource(cfg), MainConfig().database)
        }
    }
}
