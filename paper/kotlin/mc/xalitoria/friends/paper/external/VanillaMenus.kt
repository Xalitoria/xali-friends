package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import mc.xalitoria.friends.paper.data.constants.Permissions
import mc.xalitoria.friends.paper.external.DefaultMenus.MAIN
import mc.xalitoria.friends.paper.external.DefaultMenus.PROFILE
import mc.xalitoria.friends.paper.external.DefaultMenus.REMOVE
import mc.xalitoria.friends.paper.external.DefaultMenus.REQUESTS
import mc.xalitoria.friends.paper.external.DefaultMenus.SETTINGS_1
import mc.xalitoria.friends.paper.external.DefaultMenus.addFriendInput
import mc.xalitoria.friends.paper.external.DefaultMenus.header
import mc.xalitoria.friends.paper.external.DefaultMenus.indent
import mc.xalitoria.friends.paper.external.DefaultMenus.name
import mc.xalitoria.friends.paper.external.DefaultMenus.statusInput

/** Plain-item shipped menus that require no resource pack. */
internal object VanillaMenus {
    private class Toggle(val setting: SettingKey, val material: String, val slot: Int, val label: String)

    fun all(): Map<String, String> = linkedMapOf(
        name(MAIN) to friends(MAIN),
        name(REQUESTS) to requests(MAIN),
        name(PROFILE) to profile(MAIN),
        name(REMOVE) to remove(MAIN),
        name(SETTINGS_1) to settings1(MAIN),
    )

    private fun friends(main: String): String = buildString {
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

    private fun requests(main: String): String = buildString {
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

    private fun profile(main: String): String = buildString {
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

    private fun remove(main: String): String = buildString {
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

    private fun settings1(main: String): String = buildString {
        append(header("Settings: each item flips one.", "&8Friend Settings", 36))
        appendLine("items {")
        appendLine("  filler { material = \"gray_stained_glass_pane\", slots = [${(0 until 36).joinToString()}], priority = 100, name = \" \" }")
        val toggles = listOf(
            Toggle(SettingKey.ALERT, "note_block", 10, "Alerts"),
            Toggle(SettingKey.INVITES, "paper", 12, "Friend Requests"),
            Toggle(SettingKey.NOTIFICATIONS, "bell", 14, "Notifications"),
            Toggle(SettingKey.MESSAGES, "writable_book", 16, "Private Messages"),
            Toggle(SettingKey.LAST_SEEN, "clock", 19, "Show Last Seen"),
            Toggle(SettingKey.SERVER, "compass", 21, "Show Current Server"),
            Toggle(SettingKey.JUMP, "ender_pearl", 23, "Allow Jumping"),
        )
        for (toggle in toggles) {
            val key = toggle.setting.key
            val permission = Permissions.toggle(toggle.setting)
            appendLine(
                indent(
                    """
                    ${key}_locked {
                      material = "gray_dye"
                      slot = ${toggle.slot}
                      priority = 0
                      name = "&7${toggle.label}"
                      lore = ["&7Current: &f%xfriends_setting_$key%", "", "&7Locked to default"]
                      update = true
                      view.require = [{ condition { type = "not", condition { type = "permission", node = "$permission" } } }]
                    }
                    $key {
                      material = "${toggle.material}"
                      slot = ${toggle.slot}
                      priority = 10
                      name = "&e${toggle.label}"
                      lore = ["&7Current: &f%xfriends_setting_$key%", "", "&eClick to change"]
                      update = true
                      click.any.actions = [{ type = "xalifriends:toggle", setting = "$key" }]
                    }
                    """.trimIndent(),
                    2,
                )
            )
        }
        appendLine("  status {")
        appendLine("""    material = "name_tag"""")
        appendLine("    slot = 25")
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
}
