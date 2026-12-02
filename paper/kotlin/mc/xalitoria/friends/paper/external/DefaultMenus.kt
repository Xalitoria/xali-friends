package mc.xalitoria.friends.paper.external

import mc.xalitoria.friends.paper.data.config.MainConfig.Gui.Style

/**
 * The default menus written into the plugin's own folder (`vanilla` or `nexo` style), which XaliMenu reads as the namespace `xalifriends`.
 * A menu is written when its file is missing and is the admin's after that; `/friend admin menus reset` writes it again.
 *
 * Both styles use XaliMenu's paged catalog system (`xalifriends:friends`, `xalifriends:requests`), addon conditions
 * (`xalifriends:setting`, `xalifriends:has-requests`, `xalifriends:selected`), addon actions (`xalifriends:*`), native
 * `input` prompts (for adding a friend and changing status), `skull` heads and Bedrock-friendly metadata.
 *
 * The `nexo` style draws the resource pack's GUI backgrounds (`<white><shift:-18><glyph:id></white>`, Nexo's own tags),
 * custom button items (`nexo:friend_*`) and `player_head` custom model data (`5000` little head, `10050` 2x2 big head).
 */
object DefaultMenus {
    /** The ids of the menus, which open each other: the menus are kept in the plugin's own folder, as the namespace `xalifriends`, under the name after the colon. */
    private const val MAIN = "xalifriends:friends"
    private const val PROFILE = "xalifriends:profile"
    private const val REQUESTS = "xalifriends:requests"
    private const val SETTINGS_1 = "xalifriends:settings-1"
    private const val SETTINGS_2 = "xalifriends:settings-2"
    private const val REMOVE = "xalifriends:remove"

    private fun name(id: String): String = id.substringAfter(':')

    /** The menu written for one style and not the other, removed from the folder when it is not part of the style written. */
    val RETIRED_NAMES: Set<String> = setOf(name(SETTINGS_2))

    /** The ids of the glyphs in `friends/resourcepack/nexo/glyphs/friends.yml`; `<shift:-18>` moves one onto the chest background. */
    private const val GLYPH_FRIENDS = "friends"
    private const val GLYPH_PROFILE = "profile"
    private const val GLYPH_REQUESTS = "requests"
    private const val GLYPH_SETTINGS = "settings"
    private const val GLYPH_SETTINGS2 = "settings2"

    private const val BIG_HEAD_MODEL = 10050
    private const val LITTLE_HEAD_MODEL = 5000

    /** The menus of [style] by name (the file in the plugin's folder, and the menu `xalifriends:<name>`). */
    fun all(style: Style = Style.VANILLA): Map<String, String> = when (style) {
        Style.NEXO -> linkedMapOf(
            name(MAIN) to nexoFriends(MAIN),
            name(REQUESTS) to nexoRequests(MAIN),
            name(PROFILE) to nexoProfile(MAIN),
            name(REMOVE) to nexoRemove(MAIN),
            name(SETTINGS_1) to nexoSettings1(MAIN),
            name(SETTINGS_2) to nexoSettings2(MAIN),
        )
        else -> linkedMapOf(
            name(MAIN) to vanillaFriends(MAIN),
            name(REQUESTS) to vanillaRequests(MAIN),
            name(PROFILE) to vanillaProfile(MAIN),
            name(REMOVE) to vanillaRemove(MAIN),
            name(SETTINGS_1) to vanillaSettings1(MAIN),
        )
    }

    private fun nexoTitle(glyph: String): String = "<white><shift:-18><glyph:$glyph></white>"

    private fun indent(text: String, spaces: Int): String {
        val pad = " ".repeat(spaces)
        return text.lines().joinToString("\n") { if (it.isEmpty()) it else pad + it }
    }

    private fun header(comment: String, title: String, size: Int, bedrockTitle: String? = null): String = buildString {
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

    private fun addFriendInput(returnMenu: String, spaces: Int): String = indent(
        """
        {
          type = "input"
          title = "Add Friend"
          prompt = "&eType the player's name, or cancel"
          submit = "Send Request"
          max-length = 16
          match = "[A-Za-z0-9_]{3,16}"
          invalid = "&cEnter a valid player name (3 to 16 letters, digits or underscores)."
          then = [{ type = "xalifriends:add", player = "{input}", after = "open:$returnMenu" }]
          on-cancel = [{ type = "open", menu = "$returnMenu" }]
        }
        """.trimIndent(),
        spaces,
    )

    private fun statusInput(returnMenu: String, spaces: Int): String = indent(
        """
        {
          type = "input"
          title = "Change Status"
          prompt = "&eType your new status (or leave empty to clear), or cancel"
          initial = "%xfriends_status_raw%"
          submit = "Save"
          max-length = 64
          then = [{ type = "xalifriends:status", text = "{input}", after = "open:$returnMenu" }]
          on-cancel = [{ type = "open", menu = "$returnMenu" }]
        }
        """.trimIndent(),
        spaces,
    )

    // ---- Nexo style

    private fun nexoFriends(main: String): String = buildString {
        append(header("The friend list (Nexo pack), opened by /friend.", nexoTitle(GLYPH_FRIENDS), 54, "&8Friends &7(%xfriends_friends%)"))
        appendLine("pages {")
        appendLine("""  catalog { type = "xalifriends:friends" }""")
        appendLine("  layout = [")
        appendLine("""    "         """")
        appendLine("""    "         """")
        appendLine("""    "         """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    " xxxxxxx """")
        appendLine("  ]")
        appendLine("  item {")
        appendLine("""    material = "player_head"""")
        appendLine("""    skull = "{name}"""")
        appendLine("    model = $LITTLE_HEAD_MODEL")
        appendLine("""    name = "&6{star}&f{name}"""")
        appendLine("    lore = [")
        appendLine("""      "&7{state}"""")
        appendLine("""      "&7Last seen: &f{last_seen}"""")
        appendLine("""      "&7Status: &f{status}"""")
        appendLine("""      "&7Friends since: &f{since}"""")
        appendLine("""      """"")
        appendLine("""      "&eClick for options"""")
        appendLine("    ]")
        appendLine("    click.any.actions = [")
        appendLine("""      { type = "xalifriends:select", player = "{uuid}" }""")
        appendLine("""      { type = "open", menu = "$PROFILE" }""")
        appendLine("    ]")
        appendLine("  }")
        appendLine("  empty {")
        appendLine("""    material = "barrier"""")
        appendLine("""    name = "&7No Friends Yet"""")
        appendLine("""    lore = ["&eClick to add a friend"]""")
        appendLine("    click.any.actions = [")
        appendLine(addFriendInput(main, 6))
        appendLine("    ]")
        appendLine("  }")
        appendLine("}")
        appendLine("items {")
        appendLine(nexoProfileItem("profile", "player_head", "slot = 10", main, hidden = false, includeModel = true))
        appendLine(nexoProfileItem("profile_hitbox", "nexo:friend_empty", "slots = [0, 1, 9]", main, hidden = true, includeModel = false))
        appendLine(
            indent(
                """
                settings {
                  material = "nexo:friend_settings"
                  slot = 2
                  name = "&eSettings"
                  lore = ["&7Requests, notifications, messages, privacy"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_1" }]
                }
                requests {
                  material = "nexo:friend_notify"
                  slot = 11
                  priority = 0
                  name = "&eRequests &7(%xfriends_requests%)"
                  lore = ["&7Players who asked to be your friend"]
                  update = true
                  view.require = [{ condition { type = "xalifriends:has-requests" } }]
                  click.any.actions = [{ type = "open", menu = "$REQUESTS" }]
                }
                no_requests {
                  material = "nexo:friend_no_notify"
                  slot = 11
                  priority = 10
                  name = "&eRequests &7(0)"
                  lore = ["&7No friend requests waiting"]
                  update = true
                  click.any.actions = [{ type = "open", menu = "$REQUESTS" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine(nexoAddItem("add", "nexo:friend_invite", "slot = 5", main, hidden = false))
        appendLine(nexoAddItem("add_hitbox", "nexo:friend_empty", "slots = [6, 7]", main, hidden = true))
        appendLine(
            indent(
                """
                prev {
                  material = "nexo:friend_arrow_left"
                  slot = 36
                  name = "&ePrevious Page"
                  lore = ["&7Page {page_prev} of {pages}"]
                  bedrock.hidden = true
                  view.require = [{ condition { type = "compare", left = "{page}", op = "GT", right = "1" } }]
                  click.any.actions = [{ type = "page", by = -1 }]
                }
                next {
                  material = "nexo:friend_arrow_right"
                  slot = 44
                  name = "&eNext Page"
                  lore = ["&7Page {page_next} of {pages}"]
                  bedrock.hidden = true
                  view.require = [{ condition { type = "compare", left = "{page}", op = "LT", right = "{pages}" } }]
                  click.any.actions = [{ type = "page", by = 1 }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun nexoProfileItem(
        key: String,
        material: String,
        placement: String,
        returnMenu: String,
        hidden: Boolean,
        includeModel: Boolean,
    ): String = buildString {
        appendLine("  $key {")
        appendLine("""    material = "$material"""")
        if (includeModel) {
            appendLine("""    skull = "%xfriends_name%"""")
            appendLine("    model = $BIG_HEAD_MODEL")
        }
        appendLine("    $placement")
        appendLine("""    name = "&e%xfriends_name%"""")
        appendLine("    lore = [")
        appendLine("""      "&7Friends: &f%xfriends_online%&7/&f%xfriends_friends% online"""")
        appendLine("""      "&7Status: &f%xfriends_status%"""")
        appendLine("""      """"")
        appendLine("""      "&7Left-click to change status"""")
        appendLine("""      "&7Right-click to clear status"""")
        appendLine("    ]")
        appendLine("    update = true")
        if (hidden) appendLine("    bedrock.hidden = true")
        else appendLine("""    bedrock { left-label = "&eChange Status", right-label = "&cClear Status" }""")
        appendLine("    click.left.actions = [")
        appendLine(statusInput(returnMenu, 6))
        appendLine("    ]")
        appendLine("""    click.right.actions = [{ type = "xalifriends:clear-status" }]""")
        append("  }")
    }

    private fun nexoAddItem(key: String, material: String, placement: String, returnMenu: String, hidden: Boolean): String = buildString {
        appendLine("  $key {")
        appendLine("""    material = "$material"""")
        appendLine("    $placement")
        appendLine("""    name = "&aAdd Friend"""")
        appendLine("""    lore = ["&7Send a friend request by player name"]""")
        if (hidden) appendLine("    bedrock.hidden = true")
        appendLine("    click.any.actions = [")
        appendLine(addFriendInput(returnMenu, 6))
        appendLine("    ]")
        append("  }")
    }

    private fun nexoRequests(main: String): String = buildString {
        append(header("Friend requests (Nexo pack): one row per request with Accept and Deny buttons.", nexoTitle(GLYPH_REQUESTS), 54, "&8Requests &7(%xfriends_requests%)"))
        appendLine(
            """
            pages {
              catalog { type = "xalifriends:requests", repeat = 7 }
              matrix {
                cells = [
                  " habbdee "
                  " habbdee "
                  " habbdee "
                  " habbdee "
                  " habbdee "
                ]
                templates {
                  h {
                    material = "player_head"
                    skull = "{name}"
                    model = $LITTLE_HEAD_MODEL
                    name = "&f{name}"
                    lore = ["&7Requested: &f{date}", "", "&aLeft-click to accept", "&cRight-click to deny"]
                    bedrock { left-label = "&aAccept", right-label = "&cDeny" }
                    click.left.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
                    click.right.actions = [{ type = "xalifriends:deny", player = "{uuid}" }]
                  }
                  a {
                    material = "nexo:friend_accept"
                    name = "&aAccept &f{name}"
                    lore = ["&7Requested: &f{date}"]
                    bedrock.hidden = true
                    click.any.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
                  }
                  b {
                    material = "nexo:friend_empty"
                    name = "&aAccept &f{name}"
                    lore = ["&7Requested: &f{date}"]
                    bedrock.hidden = true
                    click.any.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
                  }
                  d {
                    material = "nexo:friend_deny"
                    name = "&cDeny &f{name}"
                    lore = ["&7Requested: &f{date}"]
                    bedrock.hidden = true
                    click.any.actions = [{ type = "xalifriends:deny", player = "{uuid}" }]
                  }
                  e {
                    material = "nexo:friend_empty"
                    name = "&cDeny &f{name}"
                    lore = ["&7Requested: &f{date}"]
                    bedrock.hidden = true
                    click.any.actions = [{ type = "xalifriends:deny", player = "{uuid}" }]
                  }
                }
              }
              empty {
                material = "barrier"
                name = "&7No Friend Requests"
                lore = ["&7Nobody has sent you a friend request"]
              }
            }
            items {
              prev {
                material = "nexo:friend_arrow_left"
                slot = 18
                name = "&ePrevious Page"
                lore = ["&7Page {page_prev} of {pages}"]
                bedrock.hidden = true
                view.require = [{ condition { type = "compare", left = "{page}", op = "GT", right = "1" } }]
                click.any.actions = [{ type = "page", by = -1 }]
              }
              next {
                material = "nexo:friend_arrow_right"
                slot = 26
                name = "&eNext Page"
                lore = ["&7Page {page_next} of {pages}"]
                bedrock.hidden = true
                view.require = [{ condition { type = "compare", left = "{page}", op = "LT", right = "{pages}" } }]
                click.any.actions = [{ type = "page", by = 1 }]
              }
              back {
                material = "nexo:friend_empty"
                slots = [48, 49, 50]
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun nexoProfile(main: String): String = buildString {
        append(header("A friend's profile menu (Nexo pack): opened by clicking them in the list.", nexoTitle(GLYPH_PROFILE), 54, "&8%xfriends_selected_name%"))
        appendLine(
            """
            items {
              friend {
                material = "player_head"
                skull = "%xfriends_selected_name%"
                model = $BIG_HEAD_MODEL
                slot = 10
                name = "%xfriends_selected_star%&f%xfriends_selected_name%"
                lore = [
                  "&7%xfriends_selected_seen%"
                  "&7Status: &f%xfriends_selected_status%"
                  "&7Friends since: &f%xfriends_selected_since%"
                ]
                update = true
              }
              friend_hitbox {
                material = "nexo:friend_empty"
                slots = [0, 1, 9]
                name = "%xfriends_selected_star%&f%xfriends_selected_name%"
                lore = [
                  "&7%xfriends_selected_seen%"
                  "&7Status: &f%xfriends_selected_status%"
                  "&7Friends since: &f%xfriends_selected_since%"
                ]
                update = true
                bedrock.hidden = true
              }
              favorite_on {
                material = "nexo:friend_like"
                slot = 2
                priority = 0
                glow = true
                name = "&6Favorite"
                lore = ["&7Click to remove from favorites"]
                update = true
                view.require = [{ condition { type = "xalifriends:selected", check = "favorite" } }]
                click.any.actions = [{ type = "xalifriends:favorite", player = "%xfriends_selected_uuid%" }]
              }
              favorite_off {
                material = "nexo:friend_like"
                slot = 2
                priority = 10
                name = "&eAdd to Favorites"
                lore = ["&7Favorites are listed first"]
                update = true
                click.any.actions = [{ type = "xalifriends:favorite", player = "%xfriends_selected_uuid%" }]
              }
              remove {
                material = "nexo:friend_cancel"
                slot = 8
                name = "&cRemove Friend"
                lore = ["&7Asks you to confirm first"]
                click.any.actions = [{ type = "open", menu = "$REMOVE" }]
              }
              jump {
                material = "nexo:friend_jump"
                slot = 21
                name = "&bJump to %xfriends_selected_name%"
                lore = ["&7%xfriends_selected_seen%", "", "&eClick to go to their server"]
                update = true
                view.require = [{ condition { type = "xalifriends:selected", check = "jumpable" } }]
                click.any.actions = [{ type = "xalifriends:jump", player = "%xfriends_selected_uuid%" }]
              }
              jump_hitbox {
                material = "nexo:friend_empty"
                slots = [22, 23]
                name = "&bJump to %xfriends_selected_name%"
                lore = ["&7%xfriends_selected_seen%", "", "&eClick to go to their server"]
                update = true
                bedrock.hidden = true
                view.require = [{ condition { type = "xalifriends:selected", check = "jumpable" } }]
                click.any.actions = [{ type = "xalifriends:jump", player = "%xfriends_selected_uuid%" }]
              }
              back {
                material = "nexo:friend_empty"
                slots = [48, 49, 50]
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun nexoRemove(main: String): String = buildString {
        append(header("Asks before ending a friendship (Nexo pack).", nexoTitle(GLYPH_PROFILE), 54))
        appendLine(
            """
            bedrock {
              mode = "MODAL"
              title = "&8Remove %xfriends_selected_name%?"
              content = "&7End the friendship with &f%xfriends_selected_name%&7?"
              confirm {
                text = "&aRemove"
                actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:$main" }]
              }
              cancel {
                text = "&cKeep"
                actions = [{ type = "open", menu = "$PROFILE" }]
              }
            }
            items {
              friend {
                material = "player_head"
                skull = "%xfriends_selected_name%"
                model = $BIG_HEAD_MODEL
                slot = 10
                name = "&f%xfriends_selected_name%"
                lore = ["&7Friends since: &f%xfriends_selected_since%"]
              }
              friend_hitbox {
                material = "nexo:friend_empty"
                slots = [0, 1, 9]
                name = "&f%xfriends_selected_name%"
                lore = ["&7Friends since: &f%xfriends_selected_since%"]
                bedrock.hidden = true
              }
              confirm {
                material = "nexo:friend_confirm"
                slot = 21
                name = "&aRemove"
                lore = ["&7End the friendship with %xfriends_selected_name%"]
                click.any.actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:$main" }]
              }
              cancel {
                material = "nexo:friend_cancel"
                slot = 23
                name = "&cKeep"
                lore = ["&7Go back"]
                click.any.actions = [{ type = "open", menu = "$PROFILE" }]
              }
              back {
                material = "nexo:friend_empty"
                slots = [48, 49, 50]
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$PROFILE" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun nexoSettings1(main: String): String = buildString {
        append(header("Friend settings page 1 (Nexo pack): requests, notifications, private messages, jumping and status.", nexoTitle(GLYPH_SETTINGS), 54, "&8Friend Settings (1/2)"))
        appendLine("items {")
        appendLine(nexoStatusButton(SETTINGS_1))
        appendLine(nexoBooleanToggle("invites", 10, [11, 12, 13, 14, 15], "Friend Requests"))
        appendLine(nexoBooleanToggle("notifies", 19, [20, 21, 22, 23, 24], "Notifications"))
        appendLine(
            indent(
                """
                msgs_everyone {
                  material = "nexo:friend_toggle_on"
                  slot = 28
                  priority = 0
                  name = "&ePrivate Messages"
                  lore = ["&7Current: &f%xfriends_setting_msgs%", "", "&eClick to change"]
                  update = true
                  view.require = [{ condition { type = "xalifriends:setting", setting = "msgs", value = "everyone" } }]
                  click.any.actions = [{ type = "xalifriends:toggle", setting = "msgs" }]
                }
                msgs_friends {
                  material = "nexo:friend_toggle_onlyfriends"
                  slot = 28
                  priority = 5
                  name = "&ePrivate Messages"
                  lore = ["&7Current: &f%xfriends_setting_msgs%", "", "&eClick to change"]
                  update = true
                  view.require = [{ condition { type = "xalifriends:setting", setting = "msgs", value = "friends" } }]
                  click.any.actions = [{ type = "xalifriends:toggle", setting = "msgs" }]
                }
                msgs_nobody {
                  material = "nexo:friend_toggle_off"
                  slot = 28
                  priority = 10
                  name = "&ePrivate Messages"
                  lore = ["&7Current: &f%xfriends_setting_msgs%", "", "&eClick to change"]
                  update = true
                  click.any.actions = [{ type = "xalifriends:toggle", setting = "msgs" }]
                }
                msgs_label {
                  material = "nexo:friend_empty"
                  slots = [29, 30, 31, 32, 33]
                  name = "&ePrivate Messages"
                  lore = ["&7Current: &f%xfriends_setting_msgs%", "", "&eClick to change"]
                  update = true
                  bedrock.hidden = true
                  click.any.actions = [{ type = "xalifriends:toggle", setting = "msgs" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine(nexoBooleanToggle("jump", 37, [38, 39, 40], "Allow Jumping"))
        appendLine(
            indent(
                """
                next_page {
                  material = "nexo:friend_empty"
                  slot = 35
                  name = "&eMore Settings"
                  lore = ["&7Last seen, server visibility"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_2" }]
                }
                back {
                  material = "nexo:friend_empty"
                  slots = [48, 49, 50]
                  name = "&eBack"
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun nexoSettings2(main: String): String = buildString {
        append(header("Friend settings page 2 (Nexo pack): last seen, server visibility and status.", nexoTitle(GLYPH_SETTINGS2), 54, "&8Friend Settings (2/2)"))
        appendLine("items {")
        appendLine(nexoStatusButton(SETTINGS_2))
        appendLine(nexoBooleanToggle("lastseen", 10, [11, 12, 13, 14, 15], "Show Last Seen"))
        appendLine(nexoBooleanToggle("server", 19, [20, 21, 22, 23], "Show Current Server"))
        appendLine(
            indent(
                """
                prev_page {
                  material = "nexo:friend_empty"
                  slot = 27
                  name = "&ePrevious Settings"
                  lore = ["&7Requests, notifications, messages, jumping"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_1" }]
                }
                back {
                  material = "nexo:friend_empty"
                  slots = [48, 49, 50]
                  name = "&eBack"
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun nexoStatusButton(returnMenu: String): String = buildString {
        appendLine("  status {")
        appendLine("""    material = "nexo:friend_empty"""")
        appendLine("    slots = [2, 3, 4, 5, 6]")
        appendLine("""    name = "&eChange Status"""")
        appendLine("""    lore = ["&7Current: &f%xfriends_status%", "", "&7Left-click to change status", "&7Right-click to clear status"]""")
        appendLine("    update = true")
        appendLine("""    bedrock { left-label = "&eChange Status", right-label = "&cClear Status" }""")
        appendLine("    click.left.actions = [")
        appendLine(statusInput(returnMenu, 6))
        appendLine("    ]")
        appendLine("""    click.right.actions = [{ type = "xalifriends:clear-status" }]""")
        append("  }")
    }

    private fun nexoBooleanToggle(key: String, slot: Int, labelSlots: List<Int>, label: String): String = indent(
        """
        ${key}_on {
          material = "nexo:friend_toggle_on"
          slot = $slot
          priority = 0
          name = "&e$label"
          lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
          update = true
          view.require = [{ condition { type = "xalifriends:setting", setting = "$key", value = "on" } }]
          click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
        }
        ${key}_off {
          material = "nexo:friend_toggle_off"
          slot = $slot
          priority = 10
          name = "&e$label"
          lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
          update = true
          click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
        }
        ${key}_label {
          material = "nexo:friend_empty"
          slots = [${labelSlots.joinToString()}]
          name = "&e$label"
          lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
          update = true
          bedrock.hidden = true
          click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
        }
        """.trimIndent(),
        2,
    )

    // ---- Vanilla style

    private fun vanillaFriends(main: String): String = buildString {
        append(header("The friend list, opened by /friend.", "&8Friends &7(%xfriends_friends%)", 54))
        appendLine(
            """
            matrix {
              cells = [
                "#########"
                "#       #"
                "#       #"
                "#       #"
                "#       #"
                "#########"
              ]
              map { "#" = border }
            }
            """.trimIndent()
        )
        appendLine("pages {")
        appendLine("""  catalog { type = "xalifriends:friends" }""")
        appendLine("  layout = [")
        appendLine("""    "         """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    " xxxxxxx """")
        appendLine("""    "         """")
        appendLine("  ]")
        appendLine("  item {")
        appendLine("""    material = "player_head"""")
        appendLine("""    skull = "{name}"""")
        appendLine("""    name = "&6{star}&f{name}"""")
        appendLine("    lore = [")
        appendLine("""      "&7{state}"""")
        appendLine("""      "&7Last seen: &f{last_seen}"""")
        appendLine("""      "&7Status: &f{status}"""")
        appendLine("""      "&7Friends since: &f{since}"""")
        appendLine("""      """"")
        appendLine("""      "&eClick for options"""")
        appendLine("    ]")
        appendLine("    click.any.actions = [")
        appendLine("""      { type = "xalifriends:select", player = "{uuid}" }""")
        appendLine("""      { type = "open", menu = "$PROFILE" }""")
        appendLine("    ]")
        appendLine("  }")
        appendLine("  empty {")
        appendLine("""    material = "barrier"""")
        appendLine("""    name = "&7No Friends Yet"""")
        appendLine("""    lore = ["&eClick to add a friend"]""")
        appendLine("    click.any.actions = [")
        appendLine(addFriendInput(main, 6))
        appendLine("    ]")
        appendLine("  }")
        appendLine("}")
        appendLine("items {")
        appendLine(
            indent(
                """
                border { material = "gray_stained_glass_pane", priority = 100, name = " " }
                prev {
                  material = "arrow"
                  slot = 45
                  name = "&ePrevious Page"
                  lore = ["&7Page {page_prev} of {pages}"]
                  bedrock.hidden = true
                  view.require = [{ condition { type = "compare", left = "{page}", op = "GT", right = "1" } }]
                  click.any.actions = [{ type = "page", by = -1 }]
                }
                page {
                  material = "book"
                  slot = 46
                  name = "&7Page &f{page}&7/&f{pages}"
                  bedrock.hidden = true
                }
                requests {
                  material = "paper"
                  slot = 47
                  name = "&eRequests &7(%xfriends_requests%)"
                  lore = ["&7Players who asked to be your friend"]
                  update = true
                  click.any.actions = [{ type = "open", menu = "$REQUESTS" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("  add {")
        appendLine("""    material = "emerald"""")
        appendLine("    slot = 48")
        appendLine("""    name = "&aAdd Friend"""")
        appendLine("""    lore = ["&7Send a friend request by player name"]""")
        appendLine("    click.any.actions = [")
        appendLine(addFriendInput(main, 6))
        appendLine("    ]")
        appendLine("  }")
        appendLine("  status {")
        appendLine("""    material = "name_tag"""")
        appendLine("    slot = 49")
        appendLine("""    name = "&eYour Status"""")
        appendLine("""    lore = ["&7Current: &f%xfriends_status%", "", "&7Left-click to change status", "&7Right-click to clear status"]""")
        appendLine("    update = true")
        appendLine("""    bedrock { left-label = "&eChange Status", right-label = "&cClear Status" }""")
        appendLine("    click.left.actions = [")
        appendLine(statusInput(main, 6))
        appendLine("    ]")
        appendLine("""    click.right.actions = [{ type = "xalifriends:clear-status" }]""")
        appendLine("  }")
        appendLine(
            indent(
                """
                settings {
                  material = "comparator"
                  slot = 51
                  name = "&eSettings"
                  lore = ["&7Requests, notifications, messages, privacy"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_1" }]
                }
                next {
                  material = "arrow"
                  slot = 53
                  name = "&eNext Page"
                  lore = ["&7Page {page_next} of {pages}"]
                  bedrock.hidden = true
                  view.require = [{ condition { type = "compare", left = "{page}", op = "LT", right = "{pages}" } }]
                  click.any.actions = [{ type = "page", by = 1 }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun vanillaRequests(main: String): String = buildString {
        append(header("Friend requests: left-click accepts, right-click denies.", "&8Requests &7(%xfriends_requests%)", 54))
        appendLine(
            """
            matrix {
              cells = [
                "#########"
                "#       #"
                "#       #"
                "#       #"
                "#       #"
                "#########"
              ]
              map { "#" = border }
            }
            pages {
              catalog { type = "xalifriends:requests" }
              layout = [
                "         "
                " xxxxxxx "
                " xxxxxxx "
                " xxxxxxx "
                " xxxxxxx "
                "         "
              ]
              item {
                material = "player_head"
                skull = "{name}"
                name = "&f{name}"
                lore = ["&7Requested: &f{date}", "", "&aLeft-click to accept", "&cRight-click to deny"]
                bedrock { left-label = "&aAccept", right-label = "&cDeny" }
                click.left.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
                click.right.actions = [{ type = "xalifriends:deny", player = "{uuid}" }]
              }
              empty {
                material = "barrier"
                name = "&7No Friend Requests"
                lore = ["&7Nobody has sent you a friend request"]
              }
            }
            items {
              border { material = "gray_stained_glass_pane", priority = 100, name = " " }
              prev {
                material = "arrow"
                slot = 45
                name = "&ePrevious Page"
                lore = ["&7Page {page_prev} of {pages}"]
                bedrock.hidden = true
                view.require = [{ condition { type = "compare", left = "{page}", op = "GT", right = "1" } }]
                click.any.actions = [{ type = "page", by = -1 }]
              }
              page {
                material = "book"
                slot = 46
                name = "&7Page &f{page}&7/&f{pages}"
                bedrock.hidden = true
              }
              back {
                material = "arrow"
                slot = 49
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
              next {
                material = "arrow"
                slot = 53
                name = "&eNext Page"
                lore = ["&7Page {page_next} of {pages}"]
                bedrock.hidden = true
                view.require = [{ condition { type = "compare", left = "{page}", op = "LT", right = "{pages}" } }]
                click.any.actions = [{ type = "page", by = 1 }]
              }
            }
            """.trimIndent()
        )
    }

    private fun vanillaProfile(main: String): String = buildString {
        append(header("A friend's profile menu: opened by clicking them in the list.", "&8%xfriends_selected_name%", 27))
        appendLine(
            """
            items {
              filler { material = "gray_stained_glass_pane", slots = [${(0 until 27).joinToString()}], priority = 100, name = " " }
              friend {
                material = "player_head"
                skull = "%xfriends_selected_name%"
                slot = 13
                name = "%xfriends_selected_star%&f%xfriends_selected_name%"
                lore = [
                  "&7%xfriends_selected_seen%"
                  "&7Status: &f%xfriends_selected_status%"
                  "&7Friends since: &f%xfriends_selected_since%"
                ]
                update = true
              }
              favorite_on {
                material = "yellow_dye"
                slot = 11
                priority = 0
                name = "&6Favorite"
                lore = ["&7Click to remove from favorites"]
                update = true
                view.require = [{ condition { type = "xalifriends:selected", check = "favorite" } }]
                click.any.actions = [{ type = "xalifriends:favorite", player = "%xfriends_selected_uuid%" }]
              }
              favorite_off {
                material = "gray_dye"
                slot = 11
                priority = 10
                name = "&eAdd to Favorites"
                lore = ["&7Favorites are listed first"]
                update = true
                click.any.actions = [{ type = "xalifriends:favorite", player = "%xfriends_selected_uuid%" }]
              }
              remove {
                material = "barrier"
                slot = 15
                name = "&cRemove Friend"
                lore = ["&7Asks you to confirm first"]
                click.any.actions = [{ type = "open", menu = "$REMOVE" }]
              }
              jump {
                material = "ender_pearl"
                slot = 22
                name = "&bJump to %xfriends_selected_name%"
                lore = ["&7%xfriends_selected_seen%", "", "&eClick to go to their server"]
                update = true
                view.require = [{ condition { type = "xalifriends:selected", check = "jumpable" } }]
                click.any.actions = [{ type = "xalifriends:jump", player = "%xfriends_selected_uuid%" }]
              }
              back {
                material = "arrow"
                slot = 18
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun vanillaRemove(main: String): String = buildString {
        append(header("Asks before ending a friendship.", "&8Remove %xfriends_selected_name%?", 27))
        appendLine(
            """
            bedrock {
              mode = "MODAL"
              title = "&8Remove %xfriends_selected_name%?"
              content = "&7End the friendship with &f%xfriends_selected_name%&7?"
              confirm {
                text = "&aRemove"
                actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:$main" }]
              }
              cancel {
                text = "&cKeep"
                actions = [{ type = "open", menu = "$PROFILE" }]
              }
            }
            items {
              filler { material = "gray_stained_glass_pane", slots = [${(0 until 27).joinToString()}], priority = 100, name = " " }
              friend {
                material = "player_head"
                skull = "%xfriends_selected_name%"
                slot = 13
                name = "&f%xfriends_selected_name%"
                lore = ["&7Friends since: &f%xfriends_selected_since%"]
              }
              confirm {
                material = "lime_concrete"
                slot = 11
                name = "&aRemove"
                lore = ["&7End the friendship with %xfriends_selected_name%"]
                click.any.actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:$main" }]
              }
              cancel {
                material = "red_concrete"
                slot = 15
                name = "&cKeep"
                lore = ["&7Go back"]
                click.any.actions = [{ type = "open", menu = "$PROFILE" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun vanillaSettings1(main: String): String = buildString {
        append(header("Settings: each item flips one.", "&8Friend Settings", 36))
        appendLine("items {")
        appendLine("  filler { material = \"gray_stained_glass_pane\", slots = [${(0 until 36).joinToString()}], priority = 100, name = \" \" }")
        val toggles = listOf(
            Toggle("invites", "paper", 10, "Friend Requests"),
            Toggle("notifies", "bell", 12, "Notifications"),
            Toggle("msgs", "writable_book", 14, "Private Messages"),
            Toggle("lastseen", "clock", 16, "Show Last Seen"),
            Toggle("jump", "ender_pearl", 20, "Allow Jumping"),
            Toggle("server", "compass", 24, "Show Current Server"),
        )
        for (toggle in toggles) {
            appendLine(
                indent(
                    """
                    ${toggle.key} {
                      material = "${toggle.material}"
                      slot = ${toggle.slot}
                      name = "&e${toggle.label}"
                      lore = ["&7Current: &f%xfriends_setting_${toggle.key}%", "", "&eClick to change"]
                      update = true
                      click.any.actions = [{ type = "xalifriends:toggle", setting = "${toggle.key}" }]
                    }
                    """.trimIndent(),
                    2,
                )
            )
        }
        appendLine("  status {")
        appendLine("""    material = "name_tag"""")
        appendLine("    slot = 22")
        appendLine("""    name = "&eYour Status"""")
        appendLine("""    lore = ["&7Current: &f%xfriends_status%", "", "&7Left-click to change status", "&7Right-click to clear status"]""")
        appendLine("    update = true")
        appendLine("""    bedrock { left-label = "&eChange Status", right-label = "&cClear Status" }""")
        appendLine("    click.left.actions = [")
        appendLine(statusInput(SETTINGS_1, 6))
        appendLine("    ]")
        appendLine("""    click.right.actions = [{ type = "xalifriends:clear-status" }]""")
        appendLine("  }")
        appendLine(
            indent(
                """
                back {
                  material = "arrow"
                  slot = 31
                  name = "&eBack"
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private class Toggle(val key: String, val material: String, val slot: Int, val label: String)
}
