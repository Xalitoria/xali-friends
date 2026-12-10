package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.external.DefaultMenus.MAIN
import mc.xalitoria.friends.paper.external.DefaultMenus.PROFILE
import mc.xalitoria.friends.paper.external.DefaultMenus.REMOVE
import mc.xalitoria.friends.paper.external.DefaultMenus.REQUESTS
import mc.xalitoria.friends.paper.external.DefaultMenus.SETTINGS_1
import mc.xalitoria.friends.paper.external.DefaultMenus.SETTINGS_2
import mc.xalitoria.friends.paper.external.DefaultMenus.addFriendInput
import mc.xalitoria.friends.paper.external.DefaultMenus.header
import mc.xalitoria.friends.paper.external.DefaultMenus.indent
import mc.xalitoria.friends.paper.external.DefaultMenus.name
import mc.xalitoria.friends.paper.external.DefaultMenus.statusInput

/**
 * Nexo-styled shipped menus: draws the resource pack's GUI backgrounds (`<white><shift:-8><glyph:id></white>`),
 * custom button items (`nexo:friend_*`) and scaled `player_head` `item-model` definitions (`xalifriends:little_head`,
 * `xalifriends:big_head`).
 */
internal object NexoMenus {
    /** The ids of the glyphs in `friends/resourcepack/nexo/glyphs/xalifriends.yml`; `<shift:-8>` moves one onto the chest background. */
    private const val GLYPH_FRIENDS = "xfriends_friends"
    private const val GLYPH_PROFILE = "xfriends_profile"
    private const val GLYPH_REQUESTS = "xfriends_requests"
    private const val GLYPH_SETTINGS_1 = "xfriends_settings_1"
    private const val GLYPH_SETTINGS_2 = "xfriends_settings_2"

    private const val BIG_HEAD_MODEL = "xalifriends:big_head"
    private const val LITTLE_HEAD_MODEL = "xalifriends:little_head"

    fun all(): Map<String, String> = linkedMapOf(
        name(MAIN) to friends(MAIN),
        name(REQUESTS) to requests(MAIN),
        name(PROFILE) to profile(MAIN),
        name(REMOVE) to remove(MAIN),
        name(SETTINGS_1) to settings1(MAIN),
        name(SETTINGS_2) to settings2(MAIN),
    )

    private fun title(glyph: String): String = "<white><shift:-8><glyph:$glyph></white>"

    private fun friends(main: String): String = buildString {
        append(header("The friend list (Nexo pack), opened by /friend.", title(GLYPH_FRIENDS), 54, "&8Friends &7(%xfriends_friends%)"))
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
        appendLine("""    item-model = "$LITTLE_HEAD_MODEL"""")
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
        appendLine(profileItem("profile", "player_head", "slot = 10", main, hidden = false, includeModel = true))
        appendLine(profileItem("profile_hitbox", "nexo:friend_empty", "slots = [0, 1, 9]", main, hidden = true, includeModel = false))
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
        appendLine(addItem("add", "nexo:friend_add", "slot = 5", main, hidden = false))
        appendLine(addItem("add_hitbox", "nexo:friend_empty", "slots = [6, 7]", main, hidden = true))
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

    private fun profileItem(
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
            appendLine("""    item-model = "$BIG_HEAD_MODEL"""")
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

    private fun addItem(key: String, material: String, placement: String, returnMenu: String, hidden: Boolean): String = buildString {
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

    private fun requests(main: String): String = buildString {
        append(header("Friend requests (Nexo pack): one row per request with Accept and Deny buttons.", title(GLYPH_REQUESTS), 54, "&8Requests &7(%xfriends_requests%)"))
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
                    item-model = "$LITTLE_HEAD_MODEL"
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
                material = "nexo:friend_back"
                slot = 48
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
              back_hitbox {
                material = "nexo:friend_empty"
                slots = [49, 50]
                name = "&eBack"
                bedrock.hidden = true
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun profile(main: String): String = buildString {
        append(header("A friend's profile menu (Nexo pack): opened by clicking them in the list.", title(GLYPH_PROFILE), 54, "&8%xfriends_selected_name%"))
        appendLine(
            """
            items {
              friend {
                material = "player_head"
                skull = "%xfriends_selected_name%"
                item-model = "$BIG_HEAD_MODEL"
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
                material = "nexo:friend_back"
                slot = 48
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
              back_hitbox {
                material = "nexo:friend_empty"
                slots = [49, 50]
                name = "&eBack"
                bedrock.hidden = true
                click.any.actions = [{ type = "open", menu = "$main" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun remove(main: String): String = buildString {
        append(header("Asks before ending a friendship (Nexo pack).", title(GLYPH_PROFILE), 54))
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
                item-model = "$BIG_HEAD_MODEL"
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
                material = "nexo:friend_back"
                slot = 48
                name = "&eBack"
                click.any.actions = [{ type = "open", menu = "$PROFILE" }]
              }
              back_hitbox {
                material = "nexo:friend_empty"
                slots = [49, 50]
                name = "&eBack"
                bedrock.hidden = true
                click.any.actions = [{ type = "open", menu = "$PROFILE" }]
              }
            }
            """.trimIndent()
        )
    }

    private fun settings1(main: String): String = buildString {
        append(header("Friend settings page 1 (Nexo pack): alerts, requests, notifications, private messages and status.", title(GLYPH_SETTINGS_1), 54, "&8Friend Settings (1/2)"))
        appendLine("items {")
        appendLine(statusButton(SETTINGS_1))
        appendLine(booleanToggle(SettingKey.ALERT, 10, [11, 12], "Alerts"))
        appendLine(booleanToggle(SettingKey.INVITES, 19, [20, 21, 22, 23, 24], "Friend Requests"))
        appendLine(booleanToggle(SettingKey.NOTIFICATIONS, 28, [29, 30, 31, 32, 33], "Notifications"))
        appendLine(messagesToggle(37, [38, 39, 40, 41, 42, 43]))
        appendLine(
            indent(
                """
                next_page {
                  material = "nexo:friend_arrow_right"
                  slot = 35
                  name = "&eMore Settings"
                  lore = ["&7Last seen, server visibility, jumping"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_2" }]
                }
                back {
                  material = "nexo:friend_back"
                  slot = 48
                  name = "&eBack"
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                back_hitbox {
                  material = "nexo:friend_empty"
                  slots = [49, 50]
                  name = "&eBack"
                  bedrock.hidden = true
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun settings2(main: String): String = buildString {
        append(header("Friend settings page 2 (Nexo pack): last seen, server visibility, jumping and status.", title(GLYPH_SETTINGS_2), 54, "&8Friend Settings (2/2)"))
        appendLine("items {")
        appendLine(statusButton(SETTINGS_2))
        appendLine(booleanToggle(SettingKey.LAST_SEEN, 10, [11, 12, 13, 14, 15, 16], "Show Last Seen"))
        appendLine(booleanToggle(SettingKey.SERVER, 19, [20, 21, 22, 23], "Show Current Server"))
        appendLine(booleanToggle(SettingKey.JUMP, 28, [29, 30, 31], "Allow Jumping"))
        appendLine(
            indent(
                """
                prev_page {
                  material = "nexo:friend_arrow_left"
                  slot = 27
                  name = "&ePrevious Settings"
                  lore = ["&7Alerts, requests, notifications, messages"]
                  click.any.actions = [{ type = "open", menu = "$SETTINGS_1" }]
                }
                back {
                  material = "nexo:friend_back"
                  slot = 48
                  name = "&eBack"
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                back_hitbox {
                  material = "nexo:friend_empty"
                  slots = [49, 50]
                  name = "&eBack"
                  bedrock.hidden = true
                  click.any.actions = [{ type = "open", menu = "$main" }]
                }
                """.trimIndent(),
                2,
            )
        )
        appendLine("}")
    }

    private fun statusButton(returnMenu: String): String = buildString {
        appendLine(statusItem("status", "nexo:friend_change_status", "slot = 2", returnMenu, hidden = false))
        append(statusItem("status_hitbox", "nexo:friend_empty", "slots = [3, 4, 5, 6]", returnMenu, hidden = true))
    }

    private fun statusItem(key: String, material: String, placement: String, returnMenu: String, hidden: Boolean): String = buildString {
        appendLine("  $key {")
        appendLine("""    material = "$material"""")
        appendLine("    $placement")
        appendLine("""    name = "&eChange Status"""")
        appendLine("""    lore = ["&7Current: &f%xfriends_status%", "", "&7Left-click to change status", "&7Right-click to clear status"]""")
        appendLine("    update = true")
        if (hidden) appendLine("    bedrock.hidden = true")
        else appendLine("""    bedrock { left-label = "&eChange Status", right-label = "&cClear Status" }""")
        appendLine("    click.left.actions = [")
        appendLine(statusInput(returnMenu, 6))
        appendLine("    ]")
        appendLine("""    click.right.actions = [{ type = "xalifriends:clear-status" }]""")
        append("  }")
    }

    private fun booleanToggle(setting: SettingKey, slot: Int, labelSlots: List<Int>, label: String): String {
        val key = setting.key
        val permission = Permissions.toggle(setting)
        val slots = labelSlots.joinToString()
        return indent(
            """
            ${key}_locked {
              material = "nexo:friend_toggle_gray"
              slot = $slot
              priority = 0
              name = "&7$label"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&7Locked to default"]
              update = true
              view.require = [{ condition { type = "not", condition { type = "permission", node = "$permission" } } }]
            }
            ${key}_on {
              material = "nexo:friend_toggle_on"
              slot = $slot
              priority = 5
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
            ${key}_label_locked {
              material = "nexo:friend_empty"
              slots = [$slots]
              priority = 0
              name = "&7$label"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&7Locked to default"]
              update = true
              bedrock.hidden = true
              view.require = [{ condition { type = "not", condition { type = "permission", node = "$permission" } } }]
            }
            ${key}_label {
              material = "nexo:friend_empty"
              slots = [$slots]
              priority = 10
              name = "&e$label"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
              update = true
              bedrock.hidden = true
              click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
            }
            """.trimIndent(),
            2,
        )
    }

    private fun messagesToggle(slot: Int, labelSlots: List<Int>): String {
        val setting = SettingKey.MESSAGES
        val key = setting.key
        val permission = Permissions.toggle(setting)
        val slots = labelSlots.joinToString()
        return indent(
            """
            ${key}_locked {
              material = "nexo:friend_toggle_gray"
              slot = $slot
              priority = 0
              name = "&7Private Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&7Locked to default"]
              update = true
              view.require = [{ condition { type = "not", condition { type = "permission", node = "$permission" } } }]
            }
            ${key}_everyone {
              material = "nexo:friend_toggle_on"
              slot = $slot
              priority = 5
              name = "&ePrivate Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
              update = true
              view.require = [{ condition { type = "xalifriends:setting", setting = "$key", value = "everyone" } }]
              click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
            }
            ${key}_friends {
              material = "nexo:friend_toggle_onlyfriends"
              slot = $slot
              priority = 10
              name = "&ePrivate Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
              update = true
              view.require = [{ condition { type = "xalifriends:setting", setting = "$key", value = "friends" } }]
              click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
            }
            ${key}_nobody {
              material = "nexo:friend_toggle_off"
              slot = $slot
              priority = 15
              name = "&ePrivate Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
              update = true
              click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
            }
            ${key}_label_locked {
              material = "nexo:friend_empty"
              slots = [$slots]
              priority = 0
              name = "&7Private Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&7Locked to default"]
              update = true
              bedrock.hidden = true
              view.require = [{ condition { type = "not", condition { type = "permission", node = "$permission" } } }]
            }
            ${key}_label {
              material = "nexo:friend_empty"
              slots = [$slots]
              priority = 10
              name = "&ePrivate Messages"
              lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
              update = true
              bedrock.hidden = true
              click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
            }
            """.trimIndent(),
            2,
        )
    }
}
