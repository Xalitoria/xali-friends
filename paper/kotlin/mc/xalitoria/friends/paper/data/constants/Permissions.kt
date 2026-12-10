package mc.xalitoria.friends.paper.data.constants

import com.xalitoria.friends.model.SettingKey

/** Permission node constants for XaliFriends commands, setting toggles, and vanish bypass. */
object Permissions {
    const val RELOAD = "xalifriends.reload"
    const val PACK = "xalifriends.pack"
    const val FRIEND = "xalifriends.friend"
    const val JUMP = "xalifriends.jump"
    const val VANISH_BYPASS = "xalifriends.vanish.bypass"
    const val ALERT_SILENT = "xalifriends.alert.silent"
    const val TOGGLE_PREFIX = "xalifriends.toggle."

    /** Permission required to change [key]; when absent, the setting resets to `config.yml`'s default. */
    fun toggle(key: SettingKey): String = "$TOGGLE_PREFIX${key.key}"

    /** All per-setting toggle permission nodes (`xalifriends.toggle.<setting>`). */
    val ALL_TOGGLES: Set<String> = SettingKey.entries.mapTo(LinkedHashSet()) { toggle(it) }
}
