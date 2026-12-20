import com.xalitoria.friends.config.MessageConfig
import mc.xalitoria.friends.velocity.ProxyConfig
import mc.xalitoria.friends.velocity.ProxyMessages
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProxySyncTest {
    private val dir: Path = Files.createTempDirectory("xalifriends-proxy-test")

    @AfterTest
    fun clean() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun `proxy config writes defaults once and preserves admin comments afterwards`() {
        val file = dir.resolve("config.yml")
        val initial = ProxyConfig.load(file)
        assertTrue(initial.syncMessages)
        assertEquals("en-us", initial.language)
        assertTrue(initial.blockedServers.isEmpty())
        assertTrue(file.exists())
        assertFalse("\\\n" in file.readText(), "velocity config.yml must not backslash-wrap scalars")

        val custom = "# custom admin header\nsync-messages: false\nlanguage: de-de\nblocked-servers:\n  - staff\n  - limbo\n"
        file.writeText(custom)
        val reloaded = ProxyConfig.load(file)
        assertFalse(reloaded.syncMessages)
        assertEquals("de-de", reloaded.language)
        assertEquals(listOf("staff", "limbo"), reloaded.blockedServers)
        assertEquals(custom, file.readText(), "existing config.yml must never be overwritten")
    }

    @Test
    fun `proxy messages writes literal block defaults, preserves raw yaml, and validates syntax`() {
        val loaded = ProxyMessages.load(dir, "en-us")
        assertEquals("en-us", loaded.language)
        assertTrue("  help: |-\n" in loaded.yaml)
        assertTrue("  admin-help: |-\n" in loaded.yaml)
        assertEquals(MessageConfig(), loaded.config)

        val langFile = dir.resolve("language/en-us.yml")
        val edited = "# network-wide messages\n" + loaded.yaml.replace("Configuration reloaded.", "Network reloaded.")
        langFile.writeText(edited)

        val reloaded = ProxyMessages.load(dir, "en-us")
        assertEquals(edited, reloaded.yaml)
        assertEquals("Network reloaded.", reloaded.config.commands.reload.pass)

        langFile.writeText("commands: [\ninvalid: yaml")
        assertFailsWith<Exception> { ProxyMessages.load(dir, "en-us") }

        // With backupBroken = true (used on startup/update), an incompatible or broken file is backed up and replaced with defaults.
        val legacy = "friend:\n  accepted: \"&aYou are now friends with {0}.\"\n"
        langFile.writeText(legacy)
        var backupPath: Path? = null
        val recovered = ProxyMessages.load(dir, "en-us", backupBroken = true, onBackup = { b, _ -> backupPath = b })
        assertEquals(dir.resolve("language/en-us.yml.bak"), backupPath)
        assertEquals(legacy, backupPath!!.readText())
        assertEquals(MessageConfig(), recovered.config)
        assertEquals(MessageConfig(), ProxyMessages.load(dir, "en-us").config)
    }

    @Test
    fun `invalid language path falls back to en-us`() {
        var warned: String? = null
        val loaded = ProxyMessages.load(dir, "../../etc/passwd", onInvalidLanguage = { warned = it })
        assertEquals("../../etc/passwd", warned)
        assertEquals("en-us", loaded.language)
        assertTrue(dir.resolve("language/en-us.yml").exists())
    }
}
