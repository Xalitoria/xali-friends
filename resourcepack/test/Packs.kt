import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlList
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
import com.charleskorn.kaml.YamlScalar
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What can be checked about the packs without a game client: that every file reads, that every model, texture, glyph and
 * item they name is there, and that the three packs agree on the glyphs. The pack formats (26.1 is 84.0, 26.2 is 88.0,
 * 26.3 is 97.1, 26.4 is 104.0) and the vanilla files the packs lean on were compared in the client jars of those versions.
 */
private class Source(val prefix: String, val dir: String)

private class Glyph(val char: String, val file: String, val ascent: Int, val height: Int)

class Packs {
    private val root = File(".").absoluteFile.normalize()
    private val vanilla = File(root, "vanilla")
    private val nexo = File(root, "nexo")
    private val itemsAdder = File(root, "itemsadder")

    /** Models and textures of the game itself that the packs build on. */
    private val vanillaModels = setOf("item/generated", "item/paper", "item/template_skull", "builtin/entity")
    private val vanillaTexturePrefixes: List<String> = ["block/", "item/", "entity/"]

    private fun json(file: File): JsonElement = Json.parseToJsonElement(file.readText())

    private fun jsonFiles(dir: File) = dir.walkTopDown().filter { it.isFile && it.extension in setOf("json", "mcmeta") }.toList()

    private fun name(id: String) = id.substringAfter(':')

    private fun yaml(file: File): YamlMap = Yaml.default.parseToYamlNode(file.readText()) as YamlMap

    private fun YamlMap.map(key: String): YamlMap? = get<YamlNode>(key) as? YamlMap

    private fun YamlMap.text(key: String): String? = (get<YamlNode>(key) as? YamlScalar)?.content

    private fun YamlMap.list(key: String): List<String> = (get<YamlNode>(key) as? YamlList)?.items?.map { (it as YamlScalar).content }.orEmpty()

    @Test
    fun `every JSON file reads`() {
        val files = jsonFiles(vanilla) + jsonFiles(nexo) + jsonFiles(itemsAdder)
        assertTrue(files.size > 100)
        files.forEach { json(it) }
    }

    @Test
    fun `the format range covers every pack 26 version`() {
        val pack = json(File(vanilla, "pack.mcmeta")).jsonObject.getValue("pack").jsonObject
        // 26.1 and its patches are 84.0, 26.2 is 88.0, 26.3 is 97.1, and 26.4/26.4.1 are 104.0. A bare number as max_format stands for all its minors.
        assertEquals(84, pack.getValue("min_format").jsonPrimitive.int)
        assertEquals(104, pack.getValue("max_format").jsonPrimitive.int)
        // Both are deprecated from format 65 on and refused beside min_format and max_format.
        assertTrue("pack_format" !in pack && "supported_formats" !in pack)
        assertTrue(pack.getValue("description").jsonPrimitive.content.isNotBlank())
    }

    @Test
    fun `nothing legacy is left`() {
        // Item models lost their `overrides` in 1.21.4; the items/ definitions are what picks a model now.
        jsonFiles(File(vanilla, "assets")).forEach { assertTrue("overrides" !in it.readText(), "${it.relativeTo(root)} has overrides") }
        assertTrue(!File(vanilla, "assets/minecraft/models").exists(), "vanilla custom models live under assets/xalifriends/models")
        assertTrue(!File(vanilla, "assets/minecraft/textures").exists(), "vanilla custom textures live under assets/xalifriends/textures")
        assertTrue(!File(vanilla, "assets/friends").exists(), "vanilla uses xalifriends namespace, not friends")
        for (dir in listOf(
            File(vanilla, "assets/xalifriends/textures/required"),
            File(nexo, "pack/external_packs/xalifriends/assets/xalifriends/textures/required"),
            File(itemsAdder, "contents/xalifriends/textures/required"),
        )) assertTrue(!dir.exists(), "legacy required/ texture folder should not exist: ${dir.relativeTo(root)}")
    }

    // ---- vanilla

    private fun vanillaAsset(id: String, kind: String, ext: String = ""): File {
        val ns = id.substringBefore(':', "minecraft")
        val path = id.substringAfter(':')
        return File(vanilla, "assets/$ns/$kind/$path$ext")
    }

    private fun vanillaModelFile(id: String) = vanillaAsset(id, "models", ".json")

    private fun modelsOf(element: JsonElement): List<String> = when (element) {
        is JsonObject -> element.flatMap { (key, value) ->
            if ((key == "model" || key == "base") && value is JsonPrimitive) listOf(value.content) else modelsOf(value)
        }
        is JsonArray -> element.flatMap(::modelsOf)
        else -> []
    }

    @Test
    fun `item definitions pick models that exist`() {
        val minecraftDefs = File(vanilla, "assets/minecraft/items").listFiles { f -> f.extension == "json" }.orEmpty()
        assertEquals(setOf("paper.json", "player_head.json"), minecraftDefs.map { it.name }.toSet())
        for (file in minecraftDefs) {
            val root = json(file).jsonObject
            assertTrue(root["oversized_in_gui"]?.jsonPrimitive?.boolean == true, "${file.name} should allow oversized GUI models")
            val model = root.getValue("model").jsonObject
            if (model.getValue("type").jsonPrimitive.content == "minecraft:range_dispatch") {
                assertEquals("minecraft:custom_model_data", model.getValue("property").jsonPrimitive.content)
                val thresholds = model.getValue("entries").jsonArray.map { it.jsonObject.getValue("threshold").jsonPrimitive.int }
                assertEquals(thresholds.sorted().distinct(), thresholds, "${file.name}: thresholds ascend")
            }
            for (id in modelsOf(model).filter { it != "minecraft:player_head" }) {
                val known = name(id) in vanillaModels || vanillaModelFile(id).isFile
                assertTrue(known, "${file.name} names the model $id, which is not there")
            }
        }

        val xaliDefs = File(vanilla, "assets/xalifriends/items").listFiles { f -> f.extension == "json" }.orEmpty()
        assertEquals(25, xaliDefs.size, "vanilla pack should ship direct item_model definitions for all 23 buttons and 2 heads")
        val oversizedNames = setOf(
            "accept.json", "add.json", "back.json", "change_status.json", "deny.json",
            "invite.json", "jump.json", "send.json", "teleport.json", "big_head.json", "little_head.json",
        )
        for (file in xaliDefs) {
            val root = json(file).jsonObject
            if (file.name in oversizedNames) assertTrue(root["oversized_in_gui"]?.jsonPrimitive?.boolean == true, "${file.name} should set oversized_in_gui: true")
            val model = root.getValue("model").jsonObject
            for (id in modelsOf(model).filter { it != "minecraft:player_head" }) {
                assertEquals("xalifriends", id.substringBefore(':'), "${file.name}: model $id should use xalifriends namespace")
                assertTrue(vanillaModelFile(id).isFile, "${file.name} names the model $id, which is not there")
            }
        }
    }

    @Test
    fun `models have their textures in an atlas`() {
        val atlas = json(File(vanilla, "assets/minecraft/atlases/items.json")).jsonObject.getValue("sources").jsonArray.map { it.jsonObject }
        val directories = atlas.filter { it.getValue("type").jsonPrimitive.content == "minecraft:directory" }
            .map { Source(it.getValue("prefix").jsonPrimitive.content, it.getValue("source").jsonPrimitive.content) }
        val singles = atlas.filter { it.getValue("type").jsonPrimitive.content == "minecraft:single" }.map { it.getValue("resource").jsonPrimitive.content }
        for (source in directories) assertTrue(File(vanilla, "assets/xalifriends/textures/${source.dir}").isDirectory, "atlas directory ${source.dir}")
        for (single in singles) assertTrue(vanillaAsset(single, "textures", ".png").isFile, "atlas texture $single")

        val models = jsonFiles(File(vanilla, "assets/xalifriends/models"))
        assertTrue(models.isNotEmpty())
        for (file in models) {
            val model = json(file).jsonObject
            model["parent"]?.jsonPrimitive?.content?.let { parent ->
                assertTrue(name(parent) in vanillaModels || vanillaModelFile(parent).isFile, "${file.name}: parent $parent")
            }
            val textures = model["textures"]?.jsonObject.orEmpty().values.map { it.jsonPrimitive.content }.filter { !it.startsWith("#") }
            for (raw in textures) {
                val texture = name(raw)
                if (vanillaTexturePrefixes.any { texture.startsWith(it) }) continue
                assertEquals("xalifriends", raw.substringBefore(':'), "${file.name}: texture $raw should use xalifriends namespace")
                assertTrue(vanillaAsset(raw, "textures", ".png").isFile, "${file.name}: texture $raw is missing")
                val covered = raw in singles || directories.any {
                    it.dir.isNotEmpty() && texture.startsWith(it.prefix) &&
                        File(vanilla, "assets/xalifriends/textures/${it.dir}/${texture.removePrefix(it.prefix)}.png").isFile
                }
                assertTrue(covered, "${file.name}: texture $raw is in no atlas source")
            }
        }
    }

    private fun uiGlyphs(): List<Glyph> =
        json(File(vanilla, "assets/minecraft/font/default.json")).jsonObject.getValue("providers").jsonArray.mapNotNull {
            val provider = it.jsonObject
            val type = provider.getValue("type").jsonPrimitive.content
            if (type == "space") return@mapNotNull null
            assertEquals("bitmap", type)
            val chars = provider.getValue("chars").jsonArray.map { c -> c.jsonPrimitive.content }
            assertTrue(chars.size == 1 && chars.single().codePointCount(0, chars.single().length) == 1, "one character per glyph: $chars")
            val ascent = provider.getValue("ascent").jsonPrimitive.int
            val height = provider.getValue("height").jsonPrimitive.int
            assertTrue(ascent <= height, "ascent ($ascent) is at most the height ($height)")
            Glyph(chars.single(), provider.getValue("file").jsonPrimitive.content, ascent, height)
        }

    @Test
    fun `glyphs point at textures`() {
        val glyphs = uiGlyphs()
        assertEquals(7, glyphs.size)
        val space = json(File(vanilla, "assets/minecraft/font/default.json")).jsonObject.getValue("providers").jsonArray
            .map { it.jsonObject }.single { it.getValue("type").jsonPrimitive.content == "space" }
        val spaceChars = space.getValue("advances").jsonObject.keys
        assertEquals(setOf("ᛮ", "ᛯ", "ᛰ", "ᛱ"), spaceChars)
        assertEquals(-8, space.getValue("advances").jsonObject.getValue("ᛮ").jsonPrimitive.int)

        val allChars = glyphs.map { it.char } + spaceChars
        assertEquals(allChars.size, allChars.distinct().size, "no character twice")
        for (glyph in glyphs) {
            assertEquals("xalifriends", glyph.file.substringBefore(':'), "glyph texture ${glyph.file} should use xalifriends namespace")
            assertTrue(vanillaAsset(glyph.file, "textures").isFile, "glyph texture ${glyph.file}")
        }
    }

    @Test
    fun `language files are flat`() {
        for (file in File(vanilla, "assets/minecraft/lang").listFiles().orEmpty()) assertTrue(json(file).jsonObject.values.all { it is JsonPrimitive }, file.name)
    }

    // ---- nexo

    private val nexoPack = File(nexo, "pack/external_packs/xalifriends")

    private fun nexoAsset(id: String, kind: String, ext: String = ""): File {
        val ns = id.substringBefore(':', "minecraft")
        val path = id.substringAfter(':')
        return File(nexoPack, "assets/$ns/$kind/$path$ext")
    }

    @Test
    fun `Nexo items have their files`() {
        assertTrue(!File(nexo, "pack/assets").exists(), "Nexo pack assets live under pack/external_packs/xalifriends, not pack/assets")
        assertTrue(!File(nexo, "pack/external_packs/friends").exists(), "Nexo external pack should be named xalifriends, not friends")
        assertTrue(!File(nexoPack, "assets/minecraft").exists(), "Nexo pack uses item_model definitions under assets/xalifriends, with no assets/minecraft overrides")
        val items = yaml(File(nexo, "items/xalifriends.yml"))
        assertEquals(23, items.entries.size)
        val itemKeys = items.entries.keys.map { it.content }.toSet()
        for (required in listOf("friend_toggle_gray", "friend_add", "friend_back", "friend_change_status")) assertTrue(required in itemKeys, "Nexo pack should define $required")
        val wideButtons = setOf(
            "friend_accept",
            "friend_add",
            "friend_back",
            "friend_change_status",
            "friend_deny",
            "friend_invite",
            "friend_jump",
            "friend_send",
            "friend_teleport",
        )
        for ((key, value) in items.entries) {
            val pack = (value as YamlMap).map("Pack") ?: error("${key.content} has no Pack")
            pack.text("texture")?.let {
                assertEquals("xalifriends", it.substringBefore(':'), "${key.content}: texture $it should use xalifriends namespace")
                assertTrue(nexoAsset(it, "textures").isFile, "${key.content}: texture $it")
            }
            pack.text("model")?.let {
                assertEquals("xalifriends", it.substringBefore(':'), "${key.content}: model $it should use xalifriends namespace")
                assertTrue(nexoAsset(it, "models", ".json").isFile, "${key.content}: model $it")
            }
            assertTrue(pack.text("texture") != null || pack.text("model") != null, "${key.content} names a texture or a model")
            val components = value.map("Components") ?: error("${key.content} has no Components")
            assertEquals("nexo:${key.content}", components.text("item_model"), "${key.content} should set Components.item_model")
            if (key.content in wideButtons) assertEquals("true", pack.text("oversized_in_gui"), "${key.content} should set Pack.oversized_in_gui: true")
        }
        val headItems = File(nexoPack, "assets/xalifriends/items").listFiles { f -> f.extension == "json" }.orEmpty()
        assertEquals(setOf("little_head.json", "big_head.json"), headItems.map { it.name }.toSet())
        for (file in headItems) {
            val root = json(file).jsonObject
            assertTrue(root["oversized_in_gui"]?.jsonPrimitive?.boolean == true, "${file.name} should set oversized_in_gui: true")
            val base = root.getValue("model").jsonObject.getValue("base").jsonPrimitive.content
            assertEquals("xalifriends", base.substringBefore(':'), "${file.name}: base $base should use xalifriends namespace")
            assertTrue(nexoAsset(base, "models", ".json").isFile, "${file.name}: base model $base is missing")
        }
    }

    @Test
    fun `Nexo models have their textures`() {
        val models = jsonFiles(File(nexoPack, "assets/xalifriends/models"))
        assertTrue(models.isNotEmpty())
        for (file in models) {
            for (texture in json(file).jsonObject["textures"]?.jsonObject.orEmpty().values) {
                val raw = texture.jsonPrimitive.content
                val id = name(raw)
                if (vanillaTexturePrefixes.any { id.startsWith(it) }) continue
                assertEquals("xalifriends", raw.substringBefore(':'), "${file.name}: texture $raw should use xalifriends namespace")
                assertTrue(nexoAsset(raw, "textures", ".png").isFile, "${file.name}: texture $raw")
            }
        }
    }

    @Test
    fun `Nexo glyphs are the vanilla ones`() {
        val ours = yaml(File(nexo, "glyphs/xalifriends.yml")).entries.values.map {
            val glyph = it as YamlMap
            Glyph(glyph.text("char")!!, glyph.text("texture")!!, glyph.text("ascent")!!.toInt(), glyph.text("height")!!.toInt())
        }
        for (glyph in ours) {
            assertEquals("xalifriends", glyph.file.substringBefore(':'), "glyph texture ${glyph.file} should use xalifriends namespace")
            assertTrue(nexoAsset(glyph.file, "textures").isFile, "glyph texture ${glyph.file}")
        }
        val nexoIds = yaml(File(nexo, "glyphs/xalifriends.yml")).entries.keys.map { it.content }.toSet()
        val itemsAdderIds = yaml(File(itemsAdder, "contents/xalifriends/configs/xalifriends.yml")).map("font_images")!!.entries.keys.map { it.content }.toSet()
        assertTrue(nexoIds.all { it.startsWith("xfriends_") }, "Nexo glyph ids are prefixed: $nexoIds")
        assertEquals(nexoIds.map { it.removePrefix("xfriends_") }.toSet(), itemsAdderIds, "Nexo (xfriends_ prefix) and ItemsAdder (xalifriends namespace) name the glyphs the same")
        fun Glyph.key() = "$char $ascent $height ${file.removePrefix("xalifriends:").removeSuffix(".png")}"
        assertEquals(uiGlyphs().map { it.key() }.toSet(), ours.map { it.key() }.toSet())
    }

    @Test
    fun `Nexo heads have an overlay for the clients that call them head`() {
        // Nexo's pack covers clients down to 1.21.4 (format 46) when ViaBackwards is installed. Those up to format 62 (1.21.5)
        // know the player head as `head` with kind `player`; `player_head` is from format 63 (1.21.6).
        val entry = json(File(nexoPack, "pack.mcmeta")).jsonObject.getValue("overlays").jsonObject.getValue("entries").jsonArray.single().jsonObject
        assertEquals(listOf(46, 62), entry.getValue("formats").jsonArray.map { it.jsonPrimitive.int })
        val overlayDir = File(nexoPack, entry.getValue("directory").jsonPrimitive.content)
        assertEquals("xalifriends_1_21_4", overlayDir.name)
        assertTrue(!File(overlayDir, "assets/minecraft").exists(), "Overlay uses assets/xalifriends/items, not assets/minecraft")

        for (head in listOf("little_head", "big_head")) {
            val current = json(File(nexoPack, "assets/xalifriends/items/$head.json")).jsonObject.getValue("model").jsonObject
            val old = json(File(overlayDir, "assets/xalifriends/items/$head.json")).jsonObject.getValue("model").jsonObject
            assertEquals("minecraft:special", current.getValue("type").jsonPrimitive.content)
            assertEquals("minecraft:special", old.getValue("type").jsonPrimitive.content)
            assertEquals(current.getValue("base"), old.getValue("base"), "base of $head")
            assertEquals("minecraft:player_head", current.getValue("model").jsonObject.getValue("type").jsonPrimitive.content)
            assertEquals(
                mapOf("type" to "minecraft:head", "kind" to "player"),
                old.getValue("model").jsonObject.mapValues { it.value.jsonPrimitive.content },
            )
        }
    }

    // ---- itemsadder

    @Test
    fun `ItemsAdder items and glyphs have their files`() {
        val config = yaml(File(itemsAdder, "contents/xalifriends/configs/xalifriends.yml"))
        assertEquals("xalifriends", config.map("info")?.text("namespace"), "ItemsAdder namespace should be xalifriends")
        val textures = File(itemsAdder, "contents/xalifriends/textures")
        val images = config.map("font_images")!!.entries.values.map { it as YamlMap }
        // ItemsAdder provides its own shift offsets; the font_images here are the vanilla GUI glyphs.
        for (image in images) assertTrue(File(textures, image.text("path")!!).isFile, "font image ${image.text("path")}")
        // y_position is the glyph's ascent and scale_ratio its height.
        val ours = images.map { Glyph(it.text("symbol")!!, it.text("path")!!, it.text("y_position")!!.toInt(), it.text("scale_ratio")!!.toInt()) }
        fun Glyph.key() = "$char $ascent $height ${file.removePrefix("xalifriends:").removeSuffix(".png")}"
        assertEquals(uiGlyphs().map { it.key() }.toSet(), ours.map { it.key() }.toSet())
        for ((key, value) in config.map("items")!!.entries) {
            val resource = (value as YamlMap).map("resource") ?: error("${key.content} has no resource")
            resource.list("textures").forEach { assertTrue(File(textures, it).isFile, "${key.content}: texture $it") }
            resource.text("model_path")?.let { assertTrue(File(itemsAdder, "contents/xalifriends/models/$it").isFile, "${key.content}: model $it") }
        }
    }

    @Test
    fun `ItemsAdder models have their textures`() {
        for (file in jsonFiles(File(itemsAdder, "contents/xalifriends/models"))) {
            for (texture in json(file).jsonObject["textures"]?.jsonObject.orEmpty().values) {
                val value = texture.jsonPrimitive.content
                if (value.startsWith("#") || vanillaTexturePrefixes.any { name(value).startsWith(it) }) continue
                assertEquals("xalifriends", value.substringBefore(':'), "${file.name}: texture $value should use xalifriends namespace")
                assertTrue(File(itemsAdder, "contents/xalifriends/textures/${name(value)}.png").isFile, "${file.name}: texture $value")
            }
        }
    }

    @Test
    fun `all three packs share the exact same textures`() {
        fun pngs(dir: File) = dir.walkTopDown().filter { it.isFile && it.extension == "png" }
            .associate { it.relativeTo(dir).path.replace('\\', '/') to it.readBytes().contentHashCode() }

        val vanillaPngs = pngs(File(vanilla, "assets/xalifriends/textures"))
        val nexoPngs = pngs(File(nexoPack, "assets/xalifriends/textures"))
        val itemsAdderPngs = pngs(File(itemsAdder, "contents/xalifriends/textures"))
        assertEquals(30, vanillaPngs.size)
        assertEquals(vanillaPngs, nexoPngs, "Nexo textures should match Vanilla byte-for-byte")
        assertEquals(vanillaPngs, itemsAdderPngs, "ItemsAdder textures should match Vanilla byte-for-byte")
    }
}
