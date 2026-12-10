import mc.xalitoria.friends.paper.external.ShippedMenus
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShippedMenusTest {
    private val root: Path = Files.createTempDirectory("shipped-menus")
    private val own = root.resolve("plugin/menus")
    private val shared = root.resolve("XaliMenu/menus").also { it.createDirectories() }

    @AfterTest
    fun clean() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun aMissingMenuIsWrittenAndOneThatIsThereIsLeftAlone() {
        val first = mapOf("a" to "title = \"A\"\n", "b" to "title = \"B\"\n")
        assertEquals(listOf("a", "b"), ShippedMenus.write(own, first))
        assertEquals(emptyList(), shared.toFile().list()!!.toList(), "nothing goes into the server's menus folder")
        own.resolve("a.conf").writeText("title = \"mine\"\n")
        val updated = mapOf("a" to "title = \"A2\"\n", "b" to "title = \"B2\"\n")
        assertEquals(emptyList(), ShippedMenus.write(own, updated), "neither an edit nor an update of the plugin replaces a file that is there")
        assertEquals("title = \"mine\"\n", own.resolve("a.conf").readText())
        assertEquals("title = \"B\"\n", own.resolve("b.conf").readText())
        own.resolve("b.conf").toFile().delete()
        assertEquals(listOf("b"), ShippedMenus.write(own, updated), "a menu that was deleted is written again")
    }

    @Test
    fun aResetWritesTheShippedMenuAndKeepsWhatWasThereAsABackup() {
        val shipped = mapOf("a" to "title = \"A\"\n", "b" to "title = \"B\"\n")
        ShippedMenus.write(own, shipped)
        own.resolve("a.conf").writeText("title = \"mine\"\n")
        assertEquals(listOf("a"), ShippedMenus.write(own, shipped, replace = true))
        assertEquals("title = \"A\"\n", own.resolve("a.conf").readText())
        assertEquals("title = \"mine\"\n", own.resolve("a.conf.bak").readText())
        assertEquals(setOf("a.conf", "a.conf.bak", "b.conf"), own.toFile().list()!!.toSet(), "a menu that is the shipped one is not touched")
        assertEquals(emptyList(), ShippedMenus.write(own, shipped, replace = true))
        assertEquals("title = \"mine\"\n", own.resolve("a.conf.bak").readText(), "a reset that changes nothing keeps the backup")
        own.resolve("a.conf").writeText("title = \"later\"\n")
        ShippedMenus.write(own, shipped, replace = true)
        assertEquals("title = \"later\"\n", own.resolve("a.conf.bak").readText())
    }

    @Test
    fun aResetThatCannotWriteLeavesTheOldFileWhereItWas() {
        ShippedMenus.write(own, mapOf("a" to "title = \"A\"\n"))
        own.resolve("a.conf").writeText("title = \"mine\"\n")
        // Nothing can be written where a folder is.
        own.resolve("a.conf.tmp").createDirectories()
        assertTrue(runCatching { ShippedMenus.write(own, mapOf("a" to "title = \"A\"\n"), replace = true) }.isFailure)
        assertEquals("title = \"mine\"\n", own.resolve("a.conf").readText())
        assertFalse(Files.exists(own.resolve("a.conf.bak")))
    }

    @Test
    fun theMenusHaveNoNameThatRepeatsTheNamespace() {
        assertEquals(listOf("friends", "requests", "profile", "remove", "settings-1", "settings-2"), ShippedMenus.NAMES)
        assertEquals("xalifriends:friends", ShippedMenus.id("friends"))
    }

    @Test
    fun aConfigThatNamesAMenuTheOldWayStillFindsIt() {
        assertEquals("friends", ShippedMenus.current("friends"))
        assertEquals("requests", ShippedMenus.current("friends-requests"))
        assertEquals("profile", ShippedMenus.current("friend-profile"))
        assertEquals("remove", ShippedMenus.current("friends-remove"))
        assertEquals("settings-1", ShippedMenus.current("friends-settings-1"))
        assertEquals("settings-2", ShippedMenus.current("friends-settings-2"))
        assertEquals("friends", ShippedMenus.current("xalifriends:friends"))
        assertEquals("my-menu", ShippedMenus.current("my-menu"), "a menu of the server's own is not renamed")
    }

    @Test
    fun whatAnEarlierVersionWroteIntoTheServersFolderIsToldAndAnOldDefaultIsMarked() {
        shared.resolve("friends-requests.conf").writeText("title = \"old\"\nlayout = [\"#########\"]\nlegend { \"#\" = border }\n")
        shared.resolve("unrelated.conf").writeText("title = \"x\"\n")
        assertEquals(listOf(ShippedMenus.Leftover("friends-requests", "requests", true)), ShippedMenus.leftovers(shared))
        shared.resolve("friends-requests.conf").writeText("title = \"mine\"\nsize = 9\n")
        assertEquals(listOf(ShippedMenus.Leftover("friends-requests", "requests", false)), ShippedMenus.leftovers(shared))
    }

    @Test
    fun nothingIsToldWhenTheServersFolderHasNoSuchFile() {
        assertEquals(emptyList(), ShippedMenus.leftovers(shared))
    }

    @Test
    fun theGeneratedMenusDrawTheirBorderWithAMatrixAndOpenOnlyEachOther() {
        for (style in listOf(mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style.VANILLA, mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style.NEXO)) {
            for ([name, text] in mc.xalitoria.friends.paper.external.DefaultMenus.all(style)) {
                assertFalse(Regex("(?m)^(layout|legend)\\b").containsMatchIn(text), "$style $name has a menu-level layout or legend: XaliMenu ignores them")
                assertTrue(name in ShippedMenus.NAMES, "$style $name is not a name of ShippedMenus")
                if (style == mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style.NEXO) {
                    assertFalse(Regex("""(?m)^\s*model\s*=""").containsMatchIn(text), "Nexo $name should use item-model rather than legacy custom_model_data")
                }
            }
        }
    }
}
