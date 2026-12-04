package mc.xalitoria.friends.paper.external

import mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style

/**
 * The default menus written into the plugin's own folder (`vanilla` or `nexo` style), which XaliMenu reads as the namespace `xalifriends`.
 * A menu is written when its file is missing and is the admin's after that; `/friend admin menus reset` writes it again.
 *
 * Both styles use XaliMenu's paged catalog system (`xalifriends:friends`, `xalifriends:requests`), addon conditions
 * (`xalifriends:setting`, `xalifriends:has-requests`, `xalifriends:selected`), addon actions (`xalifriends:*`), native
 * `input` prompts (for adding a friend and changing status), `skull` heads and Bedrock-friendly metadata.
 */
object DefaultMenus {
    /** The ids of the menus, which open each other: kept in the plugin's own folder under the `xalifriends` namespace. */
    internal const val MAIN = "xalifriends:friends"
    internal const val PROFILE = "xalifriends:profile"
    internal const val REQUESTS = "xalifriends:requests"
    internal const val SETTINGS_1 = "xalifriends:settings-1"
    internal const val SETTINGS_2 = "xalifriends:settings-2"
    internal const val REMOVE = "xalifriends:remove"

    internal fun name(id: String): String = id.substringAfter(':')

    /** The menu written for one style and not the other, removed from the folder when it is not part of the style written. */
    val RETIRED_NAMES: Set<String> = setOf(name(SETTINGS_2))

    /** The menus of [style] by name (the file in the plugin's folder, and the menu `xalifriends:<name>`). */
    fun all(style: Style = Style.VANILLA): Map<String, String> = when (style) {
        Style.NEXO -> NexoMenus.all()
        else -> VanillaMenus.all()
    }

    internal fun indent(text: String, spaces: Int): String {
        val pad = " ".repeat(spaces)
        return text.lines().joinToString("\n") { if (it.isEmpty()) it else pad + it }
    }

    internal fun header(comment: String, title: String, size: Int, bedrockTitle: String? = null): String = buildString {
        appendLine("# $comment")
        appendLine("# XaliFriends writes this file into plugins/XaliFriends/menus when it is missing and never changes it after: edit it here, then /xmenu reload. /friend admin menus reset puts the shipped menus back and keeps yours as .conf.bak.")
        appendLine("""title = "$title"""")
        appendLine("size = $size")
        appendLine("register = false")
        appendLine("refresh = 5s")
        if (bedrockTitle != null) {
            appendLine("""bedrock { title = "$bedrockTitle" }""")
        }
    }

    internal fun addFriendInput(returnMenu: String, spaces: Int): String = indent(
        """
        {
          type = "input"
          title = "Add Friend"
          prompt = "&eType the player's name, or cancel"
          submit = "Send Request"
          cancel = "Cancel"
          max-length = 16
          match = "[A-Za-z0-9_]{3,16}"
          invalid = "&cEnter a valid player name (3 to 16 letters, digits or underscores)."
          then = [{ type = "xalifriends:add", player = "{input}", after = "open:$returnMenu" }]
          on-cancel = [{ type = "open", menu = "$returnMenu" }]
        }
        """.trimIndent(),
        spaces,
    )

    internal fun statusInput(returnMenu: String, spaces: Int): String = indent(
        """
        {
          type = "input"
          title = "Change Status"
          prompt = "&eType your new status (or leave empty to clear), or cancel"
          initial = "%xfriends_status_raw%"
          submit = "Save"
          cancel = "Cancel"
          max-length = 64
          then = [{ type = "xalifriends:status", text = "{input}", after = "open:$returnMenu" }]
          on-cancel = [{ type = "open", menu = "$returnMenu" }]
        }
        """.trimIndent(),
        spaces,
    )
}
