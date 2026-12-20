package mc.xalitoria.friends.velocity

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlComment
import com.charleskorn.kaml.YamlConfiguration
import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.util.config.YamlFile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path

/** `plugins/xalifriends/config.yml` on the Velocity proxy. */
@Serializable
data class ProxyConfig(
    @SerialName("sync-messages")
    @YamlComment(
        "Manage the network's language file on this proxy (plugins/xalifriends/language/<language>.yml) and push it to",
        "every Paper server that has proxy.sync-messages enabled. Run /xalifriendsv reload after editing.",
    )
    val syncMessages: Boolean = true,
    @YamlComment("Which language file under plugins/xalifriends/language/<language>.yml to load and share with Paper servers.")
    val language: String = MessageConfig.DEFAULT_LANGUAGE,
    @SerialName("blocked-servers")
    @YamlComment("Servers that /friend jump refuses unless the player has xalifriends.jump.bypass (e.g. staff, lobby-dev).")
    val blockedServers: List<String> = emptyList(),
) {
    companion object {
        private val yaml = Yaml(
            configuration = YamlConfiguration(
                strictMode = false,
                encodeDefaults = true,
                breakScalarsAt = Int.MAX_VALUE,
            ),
        )

        /**
         * Reads [file]; if missing, writes the defaults first. An existing file is never overwritten when it parses
         * cleanly. When [backupBroken] is true and the file cannot be parsed (e.g. after a plugin update), backs it up
         * to `<file>.bak` and writes defaults instead of failing.
         */
        fun load(
            file: Path,
            backupBroken: Boolean = false,
            onBackup: (backup: Path, error: Exception) -> Unit = { _, _ -> },
        ): ProxyConfig {
            val yamlFile = YamlFile(file, serializer(), ::ProxyConfig, yaml)
            if (backupBroken) yamlFile.loadOrBackup(onBackup = onBackup) else yamlFile.load()
            return yamlFile.data
        }
    }
}
