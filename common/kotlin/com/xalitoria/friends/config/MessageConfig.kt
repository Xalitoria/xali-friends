package com.xalitoria.friends.config

import com.charleskorn.kaml.MultiLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlComment
import com.charleskorn.kaml.YamlConfiguration
import com.charleskorn.kaml.YamlMultiLineStringStyle
import com.xalitoria.friends.model.SettingKey
import com.xalitoria.util.message.formatArgs
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.serial.message.StringList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path

/** What every heading starts with: the same colors in every Xali plugin. */
private const val HEAD = "{#a0a>}&lXALI{#fff<}&f&lFRIENDS &7>"

@Serializable
data class MessageConfig(
    val commands: Commands = Commands(),
    val friend: Friend = Friend(),
    val notifications: Notifications = Notifications(),
    val words: Words = Words(),
) {
    @Serializable
    data class Commands(
        @SerialName("no-permission")
        val noPermission: String = "You don't have permission to use this command.",
        @SerialName("player-only")
        val playerCommandOnly: String = "You must be a player to use this command.",
        @SerialName("unexpected-error")
        val unexpectedError: String = "An unexpected error occurred. Please try again.",
        @SerialName("unknown-setting")
        private val unknownSetting: String = "Unknown setting '{0}'. Available settings: invites, notifications, messages, lastseen, jump, server.",
        @SerialName("invalid-value")
        private val invalidValue: String = "Invalid value '{0}' for {1}. Valid values: {2}.",
        @SerialName("toggle-usage")
        private val toggleUsage: String = "Usage: /{0} toggle <invites|notifications|messages|lastseen|jump|server> [value]",
        @YamlMultiLineStringStyle(MultiLineStringStyle.Literal)
        private val help: String = """
            $HEAD &dHELP
            &d/{0} &7- Open the friends menu
            &d/{0} &radd|remove|accept|deny <player> &7- Manage friends (accept/deny also take 'all')
            &d/{0} &rfavorite <friend> [true|false] &7- Favorite or unfavorite a friend
            &d/{0} &rlist [page] &7- View your friends list
            &d/{0} &rrequests [page] &7- View pending friend requests
            &d/{0} &rstatus <text> &7- Set your status (&r/{0} removestatus&7 to clear)
            &d/{0} &rjump <friend> &7- Join the server a friend is on
            &d/{0} &rtoggle <invites|notifications|messages|lastseen|jump|server> [value] &7- Change a setting
        """.trimIndent(),
        @SerialName("admin-help")
        @YamlMultiLineStringStyle(MultiLineStringStyle.Literal)
        private val adminHelp: String = """
            &d/{0} &radmin reload &7- Reload configuration and messages
            &d/{0} &radmin pack update &7- Download and install the menu resource pack
            &d/{0} &radmin menus reset [auto|vanilla|nexo] [menu] &7- Reset shipped menus (keeps existing files as .conf.bak)
        """.trimIndent(),
        val reload: Reload = Reload(),
        val pack: Pack = Pack(),
        val menus: Menus = Menus(),
    ) {
        fun unknownSetting(setting: String): String = unknownSetting.formatArgs(setting)
        fun invalidValue(value: String, target: String, expected: String): String = invalidValue.formatArgs(value, target, expected)
        fun toggleUsage(label: String): String = toggleUsage.formatArgs(label)
        fun help(label: String, admin: Boolean = false): String =
            help.formatArgs(label) + if (admin) "\n" + adminHelp.formatArgs(label) else ""

        @Serializable
        data class Pack(
            val disabled: String = "No resource pack handler is configured (set packs.handler in config.yml).",
            @SerialName("not-installed")
            private val notInstalled: String = "Resource pack handler {0} is not installed.",
            @SerialName("bad-url")
            private val badUrl: String = "Invalid packs.url '{0}': URL must start with https://.",
            private val installed: String = "Installed {0} ({1}). Reload {2} to apply.",
            private val current: String = "{0} is already up to date.",
            private val failed: String = "Failed to install {0}: {1}",
        ) {
            fun notInstalled(plugin: String): String = notInstalled.formatArgs(plugin)
            fun badUrl(url: String): String = badUrl.formatArgs(url)
            fun installed(file: String, detail: String, reload: String): String = installed.formatArgs(file, detail, reload)
            fun current(file: String): String = current.formatArgs(file)
            fun failed(file: String, reason: String): String = failed.formatArgs(file, reason)
        }

        @Serializable
        data class Reload(
            val pass: String = "Configuration reloaded.",
            private val fail: String = "Reload failed (previous configuration kept): {0}",
        ) {
            fun fail(reason: String): String = fail.formatArgs(reason)
        }

        @Serializable
        data class Menus(
            val unavailable: String = "Friend menus are unavailable (XaliMenu is not installed or gui.enabled is false).",
            @SerialName("bad-style")
            private val badStyle: String = "Unknown menu style '{0}'. Available styles: auto, vanilla, nexo.",
            private val written: String = "Reset shipped menus ({1} style): {0}. Previous files were backed up as .conf.bak.",
            val current: String = "All selected menus already match the shipped defaults.",
            private val unknown: String = "Unknown menu '{0}'. Available menus: {1}.",
        ) {
            fun badStyle(style: String): String = badStyle.formatArgs(style)
            fun written(menus: String, style: String): String = written.formatArgs(menus, style)
            fun unknown(name: String, menus: String): String = unknown.formatArgs(name, menus)
        }
    }

    @Serializable
    data class Friend(
        @SerialName("target-invalid")
        private val targetInvalid: String = "Player '{0}' has never joined the server.",
        val self: String = "You can't do that with yourself.",
        @YamlComment("Two-sided friend request messages. Supports {0} (the other player) and relational {sender_*}/{target_*} placeholders. Set either side to null to silence it.")
        val request: Recipient = Recipient(
            toSender = "Friend request sent to {0}.",
            toTarget = """
                &a{0} &7sent you a friend request.
                  <click:run_command:"/friend accept {0}">&a&l[ACCEPT]</click> <click:run_command:"/friend deny {0}">&c&l[DENY]</click>
            """.trimIndent(),
        ),
        @SerialName("already-friends")
        private val alreadyFriends: String = "You are already friends with {0}.",
        @SerialName("already-received")
        private val alreadyReceived: String = "{0} already sent you a friend request. <click:run_command:\"/friend accept {0}\">&d[Click to accept]</click>",
        @SerialName("already-requested")
        private val alreadyRequested: String = "You already sent a friend request to {0}.",
        @SerialName("invites-off")
        private val invitesOff: String = "{0} is not accepting friend requests.",
        @SerialName("friend-limit")
        private val friendLimit: String = "You have reached your limit of {0} friends.",
        val accepted: Recipient = Recipient(
            toSender = "You are now friends with {0}.",
            toTarget = "{0} accepted your friend request.",
        ),
        @SerialName("no-request")
        private val noRequest: String = "You don't have a pending friend request from {0}.",
        val denied: Recipient = Recipient(
            toSender = "Denied {0}'s friend request.",
            toTarget = "{0} denied your friend request.",
        ),
        val removed: Recipient = Recipient(
            toSender = "Removed {0} from your friends list.",
            toTarget = "{0} removed you from their friends list.",
        ),
        @SerialName("not-friends")
        private val notFriends: String = "{0} is not on your friends list.",
        @YamlComment("Shown when a friend is added to (true, green) or removed from (false, red) favorites.")
        val favorite: State = State(
            `true` = "Added {0} to your favorites.",
            `false` = "Removed {0} from your favorites.",
        ),
        @SerialName("favorite-already")
        private val favoriteAlready: String = "{0} is already in your favorites.",
        @SerialName("favorite-not")
        private val favoriteNot: String = "{0} is not in your favorites.",
        @SerialName("toggle-invites")
        val toggleInvites: State = State("Friend requests enabled.", "Friend requests disabled."),
        @SerialName("toggle-notifications")
        val toggleNotifications: State = State("Friend notifications enabled.", "Friend notifications disabled."),
        @SerialName("toggle-messages")
        private val toggleMessages: String = "Private messages: {0}",
        @SerialName("toggle-last-seen")
        val toggleLastSeen: State = State("Last seen visibility enabled.", "Last seen visibility disabled."),
        @SerialName("toggle-jump")
        val toggleJump: State = State("Friend jumping enabled.", "Friend jumping disabled."),
        @SerialName("toggle-server")
        val toggleServer: State = State("Current server visibility enabled.", "Current server visibility disabled."),
        @SerialName("jump-unavailable")
        val jumpUnavailable: String = "Jumping to friends is not available on this server.",
        @SerialName("jump-offline")
        private val jumpOffline: String = "{0} is currently offline.",
        @SerialName("jump-denied")
        private val jumpDenied: String = "{0} does not allow friends to jump to them.",
        @SerialName("jump-same")
        private val jumpSame: String = "You are already on {0}'s server.",
        private val jumping: String = "Jumping to {0} on {1}...",
        @SerialName("jump-failed")
        private val jumpFailed: String = "Could not connect you to {0}'s server.",
        @SerialName("status-updated")
        private val statusUpdated: String = "Status updated to '{0}'.",
        @YamlComment("{0} is the maximum status length. Supports legacy &, hex, CMI gradients and MiniMessage click/hover tags.")
        @SerialName("status-hint")
        private val statusHint: String = "Set your status with /friend status <text> (max {0} characters). <click:suggest_command:\"/friend status \">&d[Click to type]</click>",
        @SerialName("status-removed")
        val statusRemoved: String = "Your status has been cleared.",
        @SerialName("status-empty")
        val statusEmpty: String = "You don't have a status set.",
        @SerialName("status-too-long")
        private val statusTooLong: String = "Your status cannot exceed {0} characters.",
        @YamlComment("Paged /friend list layout. Supports {current_page}, {last_page}, {per_page}, {elements}, {line}, {marker}, {name}, {detail} (and {0}/{1}/{2}).")
        val list: StringList = StringList(
            element = "{marker} &f{name} &7- {detail}",
            header = "$HEAD &dFriends &7(Page {current_page}/{last_page})",
            footer = null,
        ),
        @YamlComment("Paged /friend requests layout. Supports {current_page}, {last_page}, {per_page}, {elements}, {line}, {name}, {date} (and {0}/{1}).")
        val requests: StringList = StringList(
            element = "&7- &f{name} &7- {date}",
            header = "$HEAD &dFriend Requests &7(Page {current_page}/{last_page})",
            footer = null,
        ),
        @SerialName("page-footer")
        private val pageFooter: String = "&7Run <click:run_command:\"/{0} {1}\">&d/{0} {1}</click> &7for the next page.",
        @SerialName("no-friends")
        val noFriends: String = "You don't have any friends yet.",
        @SerialName("no-requests")
        val noRequests: String = "You have no pending friend requests.",
        @SerialName("no-menu")
        val noMenu: String = "The friends menu is unavailable here. Use /friend help.",
    ) {
        fun targetInvalid(name: String) = targetInvalid.formatArgs(name)
        fun sent(name: String): String? = request.formatSender(name)
        fun received(name: String): String? = request.formatTarget(name)
        fun alreadyFriends(name: String) = alreadyFriends.formatArgs(name)
        fun alreadyReceived(name: String) = alreadyReceived.formatArgs(name)
        fun alreadyRequested(name: String) = alreadyRequested.formatArgs(name)
        fun invitesOff(name: String) = invitesOff.formatArgs(name)
        fun friendLimit(limit: Int) = friendLimit.formatArgs(limit)
        fun accepted(name: String): String? = accepted.formatSender(name)
        fun acceptedOther(name: String): String? = accepted.formatTarget(name)
        fun noRequest(name: String) = noRequest.formatArgs(name)
        fun denied(name: String): String? = denied.formatSender(name)
        fun deniedOther(name: String): String? = denied.formatTarget(name)
        fun removed(name: String): String? = removed.formatSender(name)
        fun removedOther(name: String): String? = removed.formatTarget(name)
        fun notFriends(name: String) = notFriends.formatArgs(name)
        fun favorite(added: Boolean, name: String): String? = favorite.get(added)?.formatArgs(name)
        fun favoriteAlready(name: String) = favoriteAlready.formatArgs(name)
        fun favoriteNot(name: String) = favoriteNot.formatArgs(name)
        fun toggleMessages(state: String): String = toggleMessages.formatArgs(state)
        fun toggle(key: SettingKey, enabled: Boolean): String? = when (key) {
            SettingKey.INVITES -> toggleInvites.get(enabled)
            SettingKey.NOTIFICATIONS -> toggleNotifications.get(enabled)
            SettingKey.LAST_SEEN -> toggleLastSeen.get(enabled)
            SettingKey.JUMP -> toggleJump.get(enabled)
            SettingKey.SERVER -> toggleServer.get(enabled)
            SettingKey.MESSAGES -> null
        }
        fun jumpOffline(name: String) = jumpOffline.formatArgs(name)
        fun jumpDenied(name: String) = jumpDenied.formatArgs(name)
        fun jumpSame(name: String) = jumpSame.formatArgs(name)
        fun jumping(name: String, server: String) = jumping.formatArgs(name, server)
        fun jumpFailed(name: String) = jumpFailed.formatArgs(name)
        fun statusUpdated(status: String) = statusUpdated.formatArgs(status)
        fun statusTooLong(max: Int) = statusTooLong.formatArgs(max)
        fun statusHint(max: Int) = statusHint.formatArgs(max)
        fun pageFooter(command: String, next: Int) = pageFooter.formatArgs(command, next)
    }

    @Serializable
    data class Notifications(
        @YamlComment("Friend join (true, green) and leave (false, red) notifications. Set either side to null to disable it.")
        val presence: State = State(
            `true` = "{0} &7joined.",
            `false` = "{0} &7left.",
        ),
        @SerialName("online-friends-one")
        val onlineFriendsOne: String = "&7You have &f1 &7friend online.",
        @SerialName("online-friends")
        private val onlineFriends: String = "&7You have &f{0} &7friends online.",
        @SerialName("waiting-requests-one")
        val waitingRequestsOne: String = "&7You have &f1 &7pending friend request. <click:run_command:\"/friend requests\">&d[View]</click>",
        @SerialName("waiting-requests")
        private val waitingRequests: String = "&7You have &f{0} &7pending friend requests. <click:run_command:\"/friend requests\">&d[View]</click>",
    ) {
        fun presence(joined: Boolean, name: String): String? = presence.get(joined)?.formatArgs(name)
        fun onlineFriends(count: Int) = if (count == 1) onlineFriendsOne else onlineFriends.formatArgs(count)
        fun waitingRequests(count: Int) = if (count == 1) waitingRequestsOne else waitingRequests.formatArgs(count)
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
        @SerialName("last-seen")
        private val lastSeen: String = "Last seen: &f{0}",
        @SerialName("on-server")
        private val onServer: String = "on {0}",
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
        fun lastSeen(date: String) = lastSeen.formatArgs(date)
        fun onServer(server: String) = onServer.formatArgs(server)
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
            return if (candidate.startsWith(root) && candidate.parent == root) candidate else {
                onInvalid(language)
                root.resolve("$DEFAULT_LANGUAGE.yml")
            }
        }
    }
}
