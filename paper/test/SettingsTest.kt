import com.xalitoria.util.message.SafeFiller
import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.friends.model.Settings
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.message.toComponent
import mc.xalitoria.friends.paper.data.config.MainConfig
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsTest {
    @Test
    fun `setting keys resolve canonical names and english shorthand aliases`() {
        assertEquals(SettingKey.INVITES, SettingKey.of("invites"))
        assertEquals(SettingKey.INVITES, SettingKey.of("INVS"))
        assertEquals(SettingKey.INVITES, SettingKey.of("inv"))

        assertEquals(SettingKey.NOTIFICATIONS, SettingKey.of("notifications"))
        assertEquals(SettingKey.NOTIFICATIONS, SettingKey.of("notifs"))
        assertEquals(SettingKey.NOTIFICATIONS, SettingKey.of("NOTIFY"))

        assertEquals(SettingKey.MESSAGES, SettingKey.of("messages"))
        assertEquals(SettingKey.MESSAGES, SettingKey.of("msgs"))
        assertEquals(SettingKey.MESSAGES, SettingKey.of("msg"))

        assertEquals(SettingKey.LAST_SEEN, SettingKey.of("lastseen"))
        assertEquals(SettingKey.JUMP, SettingKey.of("jump"))
        assertEquals(SettingKey.SERVER, SettingKey.of("server"))
        assertEquals(SettingKey.ALERT, SettingKey.of("alert"))
        assertEquals(SettingKey.ALERT, SettingKey.of("ALERTS"))

        assertNull(SettingKey.of("notifies"))
        assertNull(SettingKey.of("unknown"))
        assertNull(SettingKey.of(""))
    }

    @Test
    fun `canonical names are verbose and ordered`() {
        assertEquals(
            listOf("invites", "notifications", "messages", "lastseen", "jump", "server", "alert"),
            SettingKey.canonicalNames(),
        )
    }

    @Test
    fun `toggling updates each setting and stateOf reports fixed machine values`() {
        var settings = Settings()
        assertEquals("on", settings.stateOf(SettingKey.INVITES))
        assertEquals("on", settings.stateOf(SettingKey.NOTIFICATIONS))
        assertEquals("everyone", settings.stateOf(SettingKey.MESSAGES))
        assertEquals("on", settings.stateOf(SettingKey.LAST_SEEN))
        assertEquals("on", settings.stateOf(SettingKey.JUMP))
        assertEquals("on", settings.stateOf(SettingKey.SERVER))
        assertEquals("on", settings.stateOf(SettingKey.ALERT))

        settings = settings.toggled(SettingKey.INVITES)
        assertFalse(settings.invites)
        assertEquals("off", settings.stateOf(SettingKey.INVITES))

        settings = settings.toggled(SettingKey.NOTIFICATIONS)
        assertFalse(settings.notifications)
        assertEquals("off", settings.stateOf(SettingKey.NOTIFICATIONS))

        settings = settings.toggled(SettingKey.MESSAGES)
        assertEquals(MessagePrivacy.DISABLED, settings.messages)
        assertEquals("nobody", settings.stateOf(SettingKey.MESSAGES))

        settings = settings.toggled(SettingKey.MESSAGES)
        assertEquals(MessagePrivacy.FRIENDS_ONLY, settings.messages)
        assertEquals("friends", settings.stateOf(SettingKey.MESSAGES))

        settings = settings.toggled(SettingKey.LAST_SEEN)
        assertFalse(settings.showLastSeen)
        assertEquals("off", settings.stateOf(SettingKey.LAST_SEEN))

        settings = settings.toggled(SettingKey.JUMP)
        assertFalse(settings.jump)
        assertEquals("off", settings.stateOf(SettingKey.JUMP))

        settings = settings.toggled(SettingKey.SERVER)
        assertFalse(settings.showServer)
        assertEquals("off", settings.stateOf(SettingKey.SERVER))

        settings = settings.toggled(SettingKey.ALERT)
        assertFalse(settings.alert)
        assertEquals("off", settings.stateOf(SettingKey.ALERT))
    }

    @Test
    fun `enforceDefaults resets only locked settings to config defaults`() {
        val defaults = Settings(
            invites = true,
            notifications = false,
            messages = MessagePrivacy.ENABLED,
            showLastSeen = true,
            jump = false,
            showServer = true,
            alert = false,
        )
        val stored = Settings(
            invites = false,
            notifications = true,
            messages = MessagePrivacy.DISABLED,
            showLastSeen = false,
            jump = true,
            showServer = false,
            alert = true,
        )
        val allowed = setOf(SettingKey.INVITES, SettingKey.MESSAGES)
        val enforced = stored.enforceDefaults(defaults) { it in allowed }
        assertEquals(
            Settings(
                invites = false,
                notifications = false,
                messages = MessagePrivacy.DISABLED,
                showLastSeen = true,
                jump = false,
                showServer = true,
                alert = false,
            ),
            enforced,
        )
    }

    @Test
    fun `locale config serializes multi-line messages as literal block scalars without wrapping single-line scalars`() {
        val original = MessageConfig()
        val encoded = MessageConfig.YAML.encodeToString(MessageConfig.serializer(), original)

        assertTrue("  help: |-\n" in encoded, "help should use |- literal block scalar:\n$encoded")
        assertTrue("  admin-help: |-\n" in encoded, "admin-help should use |- literal block scalar:\n$encoded")
        assertTrue("    to-target: |-\n" in encoded, "request.to-target should use |- literal block scalar:\n$encoded")
        assertFalse("\\\n" in encoded, "single-line strings should not be backslash-wrapped at 80 chars:\n$encoded")
        assertTrue("toggle-notifications:" in encoded)
        assertTrue("toggle-alert:" in encoded)
        assertTrue("toggle-messages:" in encoded)
        assertTrue("notifications:" in encoded)
        assertTrue("  request:\n" in encoded)
        assertTrue("  list:\n" in encoded)
        assertTrue("  requests:\n" in encoded)
        assertTrue("  presence:\n" in encoded)
        assertTrue("toggle-notifies:" !in encoded)
        assertTrue("toggle-msgs:" !in encoded)

        val decoded = MessageConfig.YAML.decodeFromString(MessageConfig.serializer(), encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `main config and custom long gradient messages do not wrap with backslashes`() {
        val mainYaml = MainConfig.YAML.encodeToString(MainConfig.serializer(), MainConfig())
        assertFalse("\\\n" in mainYaml, "config.yml should not backslash-wrap long strings")

        val custom = MessageConfig(
            commands = MessageConfig.Commands(
                noPermission = "{#15803D>}&lFRIENDS{#4ADE80<} &8| &cYou don't have permission to use this command.",
                unknownSetting = "{#15803D>}&lFRIENDS{#4ADE80<} &8| &cUnknown setting '{setting}'. Available settings: invites, notifications, messages, lastseen, jump, server.",
            ),
        )
        val encoded = MessageConfig.encode(custom)
        assertFalse("\\\n" in encoded, "long formatted messages must stay on one line:\n$encoded")
        assertEquals(custom, MessageConfig.decode(encoded))
    }

    @Test
    fun `xalichat-style mixed legacy, hex, gradient, and minimessage click tags render intact`() {
        val yaml = """
            friend:
              request:
                to-sender: "Friend request sent to {player}."
                to-target: |-
                  &a{player} &chas sent you a friend request.
                    <click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click> <click:run_command:"/friend deny {player}">&c&l[DENY]</click>
        """.trimIndent()
        val decoded = MessageConfig.decode(yaml)
        val rendered = decoded.friend.received(SafeFiller(java.util.Locale.US), "Alice")!!.toComponent()
        val plain = PLAIN.serialize(rendered)
        assertTrue("Alice has sent you a friend request." in plain, plain)
        assertTrue("[ACCEPT]" in plain, plain)
        assertTrue("[DENY]" in plain, plain)

        val clicks = collectClicks(rendered)
        assertTrue(ClickEvent.runCommand("/friend accept Alice") in clicks, "expected accept click event in $clicks")
        assertTrue(ClickEvent.runCommand("/friend deny Alice") in clicks, "expected deny click event in $clicks")

        val acceptNode = findTextNode(rendered, "[ACCEPT]")
        assertEquals(NamedTextColor.GREEN, acceptNode?.color())
        assertEquals(TextDecoration.State.TRUE, acceptNode?.decoration(TextDecoration.BOLD))

        val denyNode = findTextNode(rendered, "[DENY]")
        assertEquals(NamedTextColor.RED, denyNode?.color())
        assertEquals(TextDecoration.State.TRUE, denyNode?.decoration(TextDecoration.BOLD))

        val gradient = "{#15803D>}&lFRIENDS{#4ADE80<} &8| &#ff55aaHi {#gold}there".toComponent()
        assertEquals("FRIENDS | Hi there", PLAIN.serialize(gradient))
    }

    @Test
    fun `incompatible legacy language file is backed up and replaced with defaults via loadOrBackup`() {
        val dir = Files.createTempDirectory("xalifriends-lang-backup")
        try {
            val langFile = dir.resolve("en-us.yml")
            val oldLegacy = """
                friend:
                  accepted: "&aYou are now friends with {player}."
            """.trimIndent() + "\n"
            langFile.writeText(oldLegacy)

            val yamlFile = YamlFile(langFile, MessageConfig.serializer(), ::MessageConfig, MessageConfig.YAML)
            val backup = yamlFile.loadOrBackup()
            assertEquals(dir.resolve("en-us.yml.bak"), backup)
            assertEquals(oldLegacy, backup!!.readText())
            assertEquals(MessageConfig(), yamlFile.data)
            assertEquals(MessageConfig(), MessageConfig.decode(langFile.readText()))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private fun collectClicks(component: Component): Set<ClickEvent<*>> = buildSet {
        component.clickEvent()?.let(::add)
        for (child in component.children()) addAll(collectClicks(child))
    }

    private fun findTextNode(component: Component, needle: String): Component? {
        if (PLAIN.serialize(component) == needle && component.children().isEmpty()) return component
        for (child in component.children()) {
            findTextNode(child, needle)?.let { return it }
        }
        return null
    }
}
