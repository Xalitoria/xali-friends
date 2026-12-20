package com.xalitoria.friends.config

import com.charleskorn.kaml.MultiLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlComment
import com.charleskorn.kaml.YamlConfiguration
import com.charleskorn.kaml.YamlMultiLineStringStyle
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.strings.PageMeta
import com.xalitoria.util.strings.SafeFiller
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.serial.message.StringList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path
import com.xalitoria.util.strings.CommandMessages
import com.xalitoria.util.strings.Heading

/** What every heading starts with: the same colors in every Xali plugin. */
private const val HEAD = "${Heading.PREFIX}FRIENDS${Heading.SUFFIX}"

/** Root language-file message model for XaliFriends (`language/<language>.yml`). */
@Serializable
data class MessageConfig(
    val commands: Commands = Commands(),
    val friend: Friend = Friend(),
    val notifications: Notifications = Notifications(),
    val words: Words = Words(),
) {
    /** General command error, reload, pack, and menu feedback templates. */
    @Serializable
    data class Commands(
        @SerialName("no-permission")
        val noPermission: String = CommandMessages.NO_PERMISSION,
        @SerialName("player-only")
        val playerCommandOnly: String = CommandMessages.PLAYER_ONLY,
        @SerialName("unexpected-error")
        val unexpectedError: String = CommandMessages.UNEXPECTED_ERROR,
        @YamlComment("Placeholders: {setting}")
        @SerialName("unknown-setting")
        private val unknownSetting: String = "Unknown setting '{setting}'. Available settings: invites, notifications, messages, lastseen, jump, server, alert.",
        @YamlComment("Placeholders: {value}, {setting}, {valid}")
        @SerialName("invalid-value")
        private val invalidValue: String = "Invalid value '{value}' for {setting}. Valid values: {valid}.",
        @YamlComment("Placeholders: {label}")
        @SerialName("toggle-usage")
        private val toggleUsage: String = "Usage: /{label} toggle <invites|notifications|messages|lastseen|jump|server|alert> [value]",
        @YamlMultiLineStringStyle(MultiLineStringStyle.Literal)
        @YamlComment("Placeholders: {label}")
        private val help: String = """
            $HEAD &dHELP
            &d/{label} &7- Open the friends menu
            &d/{label} &radd|remove|accept|deny <player> &7- Manage friends (accept/deny also take 'all')
            &d/{label} &rfavorite <friend> [true|false] &7- Favorite or unfavorite a friend
            &d/{label} &rlist [page] &7- View your friends list
            &d/{label} &rrequests [page] &7- View pending friend requests
            &d/{label} &rstatus <text> &7- Set your status (&r/{label} removestatus&7 to clear)
            &d/{label} &rjump <friend> &7- Join the server a friend is on
            &d/{label} &rtoggle <invites|notifications|messages|lastseen|jump|server|alert> [value] &7- Change a setting
        """.trimIndent(),
        @SerialName("admin-help")
        @YamlComment("Placeholders: {label}")
        @YamlMultiLineStringStyle(MultiLineStringStyle.Literal)
        private val adminHelp: String = """
            &d/{label} &radmin reload &7- Reload configuration and messages
            &d/{label} &radmin pack update &7- Download and install the menu resource pack
            &d/{label} &radmin menus reset [auto|vanilla|nexo] [menu] &7- Reset shipped menus (keeps existing files as .conf.bak)
        """.trimIndent(),
        val reload: Reload = Reload(),
        val pack: Pack = Pack(),
        val menus: Menus = Menus(),
    ) {
        fun unknownSetting(filler: SafeFiller, setting: String): String = filler.fill(unknownSetting, "setting" to setting)
        fun invalidValue(filler: SafeFiller, value: String, target: String, expected: String): String = filler.fill(
            invalidValue,
            "value"   to value,
            "setting" to target,
            "valid"   to expected,
        )
        fun toggleUsage(filler: SafeFiller, label: String): String = filler.fill(toggleUsage, "label" to label)
        fun help(filler: SafeFiller, label: String, admin: Boolean = false): String =
            filler.fill(help, "label" to label) + if (admin) "\n" + filler.fill(adminHelp, "label" to label) else ""

        /** `/friend admin pack` resource-pack installer feedback templates. */
        @Serializable
        data class Pack(
            val disabled: String = "No resource pack handler is configured (set packs.handler in config.yml).",
            @YamlComment("Placeholders: {plugin}")
            @SerialName("not-installed")
            private val notInstalled: String = "Resource pack handler {plugin} is not installed.",
            @YamlComment("Placeholders: {url}")
            @SerialName("bad-url")
            private val badUrl: String = "Invalid packs.url '{url}': URL must start with https://.",
            @YamlComment("Placeholders: {file}, {detail}, {reload}")
            private val installed: String = "Installed {file} ({detail}). Reload {reload} to apply.",
            @YamlComment("Placeholders: {file}")
            private val current: String = "{file} is already up to date.",
            @YamlComment("Placeholders: {file}, {reason}")
            private val failed: String = "Failed to install {file}: {reason}",
        ) {
            fun notInstalled(filler: SafeFiller, plugin: String): String = filler.fill(notInstalled, "plugin" to plugin)
            fun badUrl(filler: SafeFiller, url: String): String = filler.fill(badUrl, "url" to url)
            fun installed(filler: SafeFiller, file: String, detail: String, reload: String): String = filler.fill(
                installed,
                "file"   to file,
                "detail" to detail,
                "reload" to reload,
            )
            fun current(filler: SafeFiller, file: String): String = filler.fill(current, "file" to file)
            fun failed(filler: SafeFiller, file: String, reason: String): String = filler.fill(failed, "file" to file, "reason" to reason)
        }

        /** `/friend admin reload` feedback templates. */
        @Serializable
        data class Reload(
            val pass: String = CommandMessages.RELOAD_PASS,
            @YamlComment("Placeholders: {reason}")
            private val fail: String = "Reload failed (previous configuration kept): {reason}",
        ) {
            fun fail(filler: SafeFiller, reason: String): String = filler.fill(fail, "reason" to reason)
        }

        /** Menu availability and `/friend admin menus reset` templates. */
        @Serializable
        data class Menus(
            val unavailable: String = "Friend menus are unavailable (XaliMenu is not installed or gui.enabled is false).",
            @YamlComment("Placeholders: {style}")
            @SerialName("bad-style")
            private val badStyle: String = "Unknown menu style '{style}'. Available styles: auto, vanilla, nexo.",
            @YamlComment("Placeholders: {menus}, {style}")
            private val written: String = "Reset shipped menus ({style} style): {menus}. Previous files were backed up as .conf.bak.",
            val current: String = "All selected menus already match the shipped defaults.",
            @YamlComment("Placeholders: {menu}, {available}")
            private val unknown: String = "Unknown menu '{menu}'. Available menus: {available}.",
        ) {
            fun badStyle(filler: SafeFiller, style: String): String = filler.fill(badStyle, "style" to style)
            fun written(filler: SafeFiller, menus: String, style: String): String = filler.fill(written, "menus" to menus, "style" to style)
            fun unknown(filler: SafeFiller, name: String, menus: String): String = filler.fill(unknown, "menu" to name, "available" to menus)
        }
    }

    /** `/friend` request, accept/deny, list, jump, status, and toggle templates. */
    @Serializable
    data class Friend(
        @YamlComment("Placeholders: {player}")
        @SerialName("target-invalid")
        private val targetInvalid: String = "Player '{player}' has never joined the server.",
        val self: String = "You can't do that with yourself.",
        @YamlComment("Two-sided friend request messages. Placeholders: {player} (the other player) and the relational {sender_*}/{target_*} ones, here and in `accepted`, `denied` and `removed`. Set either side to null to silence it.")
        val request: Recipient = Recipient(
            toSender = "Friend request sent to {player}.",
            toTarget = """
                &a{player} &7sent you a friend request.
                  <click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click> <click:run_command:"/friend deny {player}">&c&l[DENY]</click>
            """.trimIndent(),
        ),
        @YamlComment("Placeholders: {player}")
        @SerialName("already-friends")
        private val alreadyFriends: String = "You are already friends with {player}.",
        @YamlComment("Placeholders: {player}")
        @SerialName("already-received")
        private val alreadyReceived: String = "{player} already sent you a friend request. <click:run_command:\"/friend accept {player}\">&d[Click to accept]</click>",
        @YamlComment("Placeholders: {player}")
        @SerialName("already-requested")
        private val alreadyRequested: String = "You already sent a friend request to {player}.",
        @YamlComment("Placeholders: {player}")
        @SerialName("invites-off")
        private val invitesOff: String = "{player} is not accepting friend requests.",
        @YamlComment("Placeholders: {limit}")
        @SerialName("friend-limit")
        private val friendLimit: String = "You have reached your limit of {limit|number} {limit|plural:friend,friends}.",
        val accepted: Recipient = Recipient(
            toSender = "You are now friends with {player}.",
            toTarget = "{player} accepted your friend request.",
        ),
        @YamlComment("Placeholders: {player}")
        @SerialName("no-request")
        private val noRequest: String = "You don't have a pending friend request from {player}.",
        val denied: Recipient = Recipient(
            toSender = "Denied {player}'s friend request.",
            toTarget = "{player} denied your friend request.",
        ),
        val removed: Recipient = Recipient(
            toSender = "Removed {player} from your friends list.",
            toTarget = "{player} removed you from their friends list.",
        ),
        @YamlComment("Placeholders: {player}")
        @SerialName("not-friends")
        private val notFriends: String = "{player} is not on your friends list.",
        @YamlComment("Shown when a friend is added to (true, green) or removed from (false, red) favorites. Placeholders: {player}")
        val favorite: State = State(
            `true` = "Added {player} to your favorites.",
            `false` = "Removed {player} from your favorites.",
        ),
        @YamlComment("Placeholders: {player}")
        @SerialName("favorite-already")
        private val favoriteAlready: String = "{player} is already in your favorites.",
        @YamlComment("Placeholders: {player}")
        @SerialName("favorite-not")
        private val favoriteNot: String = "{player} is not in your favorites.",
        @SerialName("toggle-invites")
        val toggleInvites: State = State("Friend requests enabled.", "Friend requests disabled."),
        @SerialName("toggle-notifications")
        val toggleNotifications: State = State("Friend notifications enabled.", "Friend notifications disabled."),
        @YamlComment("Placeholders: {setting}")
        @SerialName("toggle-messages")
        private val toggleMessages: String = "Private messages: {setting}",
        @SerialName("toggle-last-seen")
        val toggleLastSeen: State = State("Last seen visibility enabled.", "Last seen visibility disabled."),
        @SerialName("toggle-jump")
        val toggleJump: State = State("Friend jumping enabled.", "Friend jumping disabled."),
        @SerialName("toggle-server")
        val toggleServer: State = State("Current server visibility enabled.", "Current server visibility disabled."),
        @SerialName("toggle-alert")
        val toggleAlert: State = State("Join/leave alerts to friends enabled.", "Join/leave alerts to friends disabled."),
        @SerialName("jump-unavailable")
        val jumpUnavailable: String = "Jumping to friends is not available on this server.",
        @YamlComment("Placeholders: {player}")
        @SerialName("jump-offline")
        private val jumpOffline: String = "{player} is currently offline.",
        @YamlComment("Placeholders: {player}")
        @SerialName("jump-denied")
        private val jumpDenied: String = "{player} does not allow friends to jump to them.",
        @YamlComment("Placeholders: {player}")
        @SerialName("jump-same")
        private val jumpSame: String = "You are already on {player}'s server.",
        @YamlComment("Placeholders: {player}, {server}")
        private val jumping: String = "Jumping to {player} on {server}...",
        @YamlComment("Placeholders: {player}")
        @SerialName("jump-failed")
        private val jumpFailed: String = "Could not connect you to {player}'s server.",
        @YamlComment("Placeholders: {status}")
        @SerialName("status-updated")
        private val statusUpdated: String = "Status updated to '{status}'.",
        @YamlComment("{max} is the maximum status length. Supports legacy &, hex, CMI gradients and MiniMessage click/hover tags.")
        @SerialName("status-hint")
        private val statusHint: String = "Set your status with /friend status <text> (max {max} characters). <click:suggest_command:\"/friend status \">&d[Click to type]</click>",
        @SerialName("status-removed")
        val statusRemoved: String = "Your status has been cleared.",
        @SerialName("status-empty")
        val statusEmpty: String = "You don't have a status set.",
        @YamlComment("Placeholders: {max}")
        @SerialName("status-too-long")
        private val statusTooLong: String = "Your status cannot exceed {max} characters.",
        @YamlComment("Paged /friend list layout. Placeholders: {current_page}, {last_page}, {per_page}, {elements}, {line}, {marker}, {name}, {detail}.")
        val list: StringList = StringList(
            element = "{marker} &f{name} &7- {detail}",
            header = "$HEAD &dFriends &7(Page {current_page}/{last_page})",
            footer = null,
        ),
        @YamlComment("Paged /friend requests layout. Placeholders: {current_page}, {last_page}, {per_page}, {elements}, {line}, {name}, {date}.")
        val requests: StringList = StringList(
            element = "&7- &f{name} &7- {date}",
            header = "$HEAD &dFriend Requests &7(Page {current_page}/{last_page})",
            footer = null,
        ),
        @SerialName("page-footer")
        @YamlComment("Placeholders: {command}, {previous_page}, {current_page}, {next_page}, {last_page}, {per_page}, {elements}")
        private val pageFooter: String = "&7Run <click:run_command:\"/{command} {next_page}\">&d/{command} {next_page}</click> &7for the next page.",
        @SerialName("no-friends")
        val noFriends: String = "You don't have any friends yet.",
        @SerialName("no-requests")
        val noRequests: String = "You have no pending friend requests.",
        @SerialName("no-menu")
        val noMenu: String = "The friends menu is unavailable here. Use /friend help.",
    ) {
        fun targetInvalid(filler: SafeFiller, name: String): String = filler.fill(targetInvalid, "player" to name)
        fun sent(filler: SafeFiller, name: String): String? = side(filler, request.toSender, name)
        fun received(filler: SafeFiller, name: String): String? = side(filler, request.toTarget, name)
        fun alreadyFriends(filler: SafeFiller, name: String): String = filler.fill(alreadyFriends, "player" to name)
        fun alreadyReceived(filler: SafeFiller, name: String): String = filler.fill(alreadyReceived, "player" to name)
        fun alreadyRequested(filler: SafeFiller, name: String): String = filler.fill(alreadyRequested, "player" to name)
        fun invitesOff(filler: SafeFiller, name: String): String = filler.fill(invitesOff, "player" to name)
        fun friendLimit(filler: SafeFiller, limit: Int): String = filler.fill(friendLimit, "limit" to limit)
        fun accepted(filler: SafeFiller, name: String): String? = side(filler, accepted.toSender, name)
        fun acceptedOther(filler: SafeFiller, name: String): String? = side(filler, accepted.toTarget, name)
        fun noRequest(filler: SafeFiller, name: String): String = filler.fill(noRequest, "player" to name)
        fun denied(filler: SafeFiller, name: String): String? = side(filler, denied.toSender, name)
        fun deniedOther(filler: SafeFiller, name: String): String? = side(filler, denied.toTarget, name)
        fun removed(filler: SafeFiller, name: String): String? = side(filler, removed.toSender, name)
        fun removedOther(filler: SafeFiller, name: String): String? = side(filler, removed.toTarget, name)
        fun notFriends(filler: SafeFiller, name: String): String = filler.fill(notFriends, "player" to name)
        fun favorite(filler: SafeFiller, added: Boolean, name: String): String? = favorite.get(added)?.let { filler.fill(it, "player" to name) }
        fun favoriteAlready(filler: SafeFiller, name: String): String = filler.fill(favoriteAlready, "player" to name)
        fun favoriteNot(filler: SafeFiller, name: String): String = filler.fill(favoriteNot, "player" to name)
        fun toggleMessages(filler: SafeFiller, state: String): String = filler.fillExcept(toggleMessages, setOf("setting"), "setting" to state)
        fun toggle(key: SettingKey, enabled: Boolean): String? = when (key) {
            INVITES       -> toggleInvites.get(enabled)
            NOTIFICATIONS -> toggleNotifications.get(enabled)
            LAST_SEEN     -> toggleLastSeen.get(enabled)
            JUMP          -> toggleJump.get(enabled)
            SERVER        -> toggleServer.get(enabled)
            ALERT         -> toggleAlert.get(enabled)
            MESSAGES      -> null
        }
        fun jumpOffline(filler: SafeFiller, name: String): String = filler.fill(jumpOffline, "player" to name)
        fun jumpDenied(filler: SafeFiller, name: String): String = filler.fill(jumpDenied, "player" to name)
        fun jumpSame(filler: SafeFiller, name: String): String = filler.fill(jumpSame, "player" to name)
        fun jumping(filler: SafeFiller, name: String, server: String): String = filler.fill(jumping, "player" to name, "server" to server)
        fun jumpFailed(filler: SafeFiller, name: String): String = filler.fill(jumpFailed, "player" to name)
        fun statusUpdated(filler: SafeFiller, status: String): String = filler.fill(statusUpdated, "status" to status)
        fun statusTooLong(filler: SafeFiller, max: Int): String = filler.fill(statusTooLong, "max" to max)
        fun statusHint(filler: SafeFiller, max: Int): String = filler.fill(statusHint, "max" to max)
        fun pageFooter(filler: SafeFiller, page: PageMeta, command: String): String = filler.fillPage(pageFooter, page, command)

        private fun side(filler: SafeFiller, template: String?, player: String): String? = template?.let { filler.fill(it, "player" to player) }
    }

    /** Friend join/leave and login summary notification templates. */
    @Serializable
    data class Notifications(
        @YamlComment("Friend join (true, green) and leave (false, red) notifications. Placeholders: {player}. Set either side to null to disable it.")
        val presence: State = State(
            `true` = "{player} &7joined.",
            `false` = "{player} &7left.",
        ),
        @SerialName("online-friends")
        @YamlComment("Placeholders: {count}")
        private val onlineFriends: String = "&7You have &f{count|number} &7{count|plural:friend,friends} online.",
        @SerialName("waiting-requests")
        @YamlComment("Placeholders: {count}")
        private val waitingRequests: String = "&7You have &f{count|number} &7pending friend {count|plural:request,requests}. <click:run_command:\"/friend requests\">&d[View]</click>",
    ) {
        fun presence(filler: SafeFiller, joined: Boolean, name: String): String? = presence.get(joined)?.let { filler.fill(it, "player" to name) }
        fun onlineFriends(filler: SafeFiller, count: Int): String = filler.fill(onlineFriends, "count" to count)
        fun waitingRequests(filler: SafeFiller, count: Int): String = filler.fill(waitingRequests, "count" to count)
    }

    /** Short words that go into the messages and the menus' placeholders. */
    @Serializable
    data class Words(
        val toggle: State = State(`true` = "On", `false` = "Off"),
        val everyone: String = "&aEveryone",
        @SerialName("friends-only")
        val friendsOnly: String = "&eFriends Only",
        val nobody: String = "&cNo One",
        val online: String = "&aOnline",
        val offline: String = "&7Offline",
        @YamlComment("Placeholders: {date}")
        @SerialName("last-seen")
        private val lastSeen: String = "Last seen: &f{date}",
        @YamlComment("Placeholders: {server}")
        @SerialName("on-server")
        private val onServer: String = "on {server}",
        @SerialName("last-seen-hidden")
        val lastSeenHidden: String = "Last seen: &fHidden",
        val hidden: String = "Hidden",
        val never: String = "Never",
        @SerialName("no-status")
        val noStatus: String = "-",
        @SerialName("favorite-marker")
        val favoriteMarker: String = "&6★",
        @SerialName("plain-marker")
        val plainMarker: String = "&7-",
    ) {
        fun lastSeen(filler: SafeFiller, date: String): String = filler.fill(lastSeen, "date" to date)
        fun onServer(filler: SafeFiller, server: String): String = filler.fillExcept(onServer, setOf("server"), "server" to server)
    }

    companion object {
        const val DEFAULT_LANGUAGE = "en-us"

        /** YAML codec for locale files: renders multi-line messages using literal block scalars (`|-`) without wrapping single-line strings. */
        val YAML: Yaml = Yaml(
            configuration = YamlConfiguration(
                strictMode = false,
                encodeDefaults = true,
                breakScalarsAt = Int.MAX_VALUE,
                multiLineStringStyle = MultiLineStringStyle.Literal,
            ),
        )

        fun encode(config: MessageConfig = MessageConfig()): String = YAML.encodeToString(serializer(), config)

        fun decode(yaml: String): MessageConfig = YAML.decodeFromString(serializer(), yaml)

        /** Resolves `<language>.yml` directly inside [directory], falling back to `en-us.yml` if [language] escapes it. */
        fun resolveFile(directory: Path, language: String, onInvalid: (String) -> Unit = {}): Path {
            val root = directory.toAbsolutePath().normalize()
            val candidate = root.resolve("$language.yml").normalize()
            if (candidate.startsWith(root) && candidate.parent == root) return candidate
            onInvalid(language)
            return root.resolve("$DEFAULT_LANGUAGE.yml")
        }
    }
}
