package mc.xalitoria.friends.velocity

import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.util.config.YamlFile
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Loads and validates the proxy's master language file (`plugins/xalifriends/language/<language>.yml`).
 *
 * When the file is missing it is created once with defaults (using `|-` literal block scalars for multi-line messages)
 * and never overwritten afterwards while valid. The raw YAML text is preserved as-written when pushed to Paper servers
 * so comments and layout survive intact. When [backupBroken] is true and an existing file fails to parse (e.g. after a
 * plugin update), it is moved aside to `<file>.bak` and replaced with fresh defaults.
 */
object ProxyMessages {
    /** Loaded master language file holding the resolved [language] code, raw [yaml] text, and parsed [config]. */
    data class Loaded(val language: String, val yaml: String, val config: MessageConfig)

    fun load(
        dataDirectory: Path,
        language: String,
        backupBroken: Boolean = false,
        onInvalidLanguage: (String) -> Unit = {},
        onBackup: (backup: Path, error: Exception) -> Unit = { _, _ -> },
    ): Loaded {
        val file = MessageConfig.resolveFile(dataDirectory.resolve("language"), language, onInvalidLanguage)
        if (!file.exists()) {
            file.parent?.createDirectories()
            file.writeText(MessageConfig.encode(), Charsets.UTF_8)
        }
        return try {
            val text = file.readText(Charsets.UTF_8)
            val parsed = MessageConfig.decode(text)
            Loaded(file.nameWithoutExtension, text, parsed)
        } catch (e: Exception) {
            if (!backupBroken || !YamlFile.isBrokenConfigError(e) || !file.exists()) throw e
            val backup = YamlFile.backup(file)
            val defaults = MessageConfig.encode()
            file.parent?.createDirectories()
            file.writeText(defaults, Charsets.UTF_8)
            onBackup(backup, e)
            Loaded(file.nameWithoutExtension, defaults, MessageConfig())
        }
    }
}
