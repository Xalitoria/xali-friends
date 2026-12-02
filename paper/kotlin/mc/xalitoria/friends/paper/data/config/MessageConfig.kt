package mc.xalitoria.friends.paper.data.config

import com.xalitoria.util.message.formatArgs
import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What every heading starts with: the same colors in every Xali plugin. */
private const val HEAD = "{#a0a>}&lXALI{#fff<}&f&lFRIENDS &7>"

@Serializable
data class MessageConfig(
    val commands: Commands = Commands(),
    val friend: Friend = Friend(),
    val notify: Notify = Notify(),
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
        private val unknownSetting: String = "Unknown setting '{0}'. Use: invites, notifies, msgs, lastseen, jump, or server.",
        private val help: String = """
            $HEAD &dHELP
            &d/{0} &7- open the friend menu
            &d/{0} &radd|remove|accept|deny|favorite <player> &7- accept and deny take 'all' too
            &d/{0} &rlist [page] &7- your friends
            &d/{0} &rrequests [page] &7- requests waiting for you
            &d/{0} &rstatus <text> &7- say what you are up to (&rremovestatus&7 clears it)
            &d/{0} &rjump <friend> &7- go to the server a friend is on
            &d/{0} &rtoggle <invites|notifies|msgs|lastseen|jump|server> &7- change a setting
        """.trimIndent(),
        @SerialName("admin-help")
        private val adminHelp: String = """
            &d/{0} &radmin reload &7- reload configuration and messages
            &d/{0} &radmin pack update &7- install the menus' resource pack into Nexo or ItemsAdder
            &d/{0} &radmin menus reset [auto|vanilla|nexo] [menu] &7- put the shipped menus back, keeping yours as .conf.bak
        """.trimIndent(),
        val reload: Reload = Reload(),
        val pack: Pack = Pack(),
        val menus: Menus = Menus(),
    ) {
        fun unknownSetting(setting: String): String = unknownSetting.formatArgs(setting)
        fun help(label: String, admin: Boolean = false): String =
            help.formatArgs(label) + if (admin) "\n" + adminHelp.formatArgs(label) else ""

        @Serializable
        data class Pack(
            val disabled: String = "No pack handler is set (packs.handler in config.yml), so there is nothing to install.",
            @SerialName("not-installed")
            private val notInstalled: String = "The pack handler {0} is not installed.",
            @SerialName("bad-url")
            private val badUrl: String = "packs.url must start with https:// (it is {0}).",
            private val installed: String = "Installed {0} ({1}). Reload {2} to use it.",
            private val current: String = "{0} is up to date.",
            private val failed: String = "Could not install {0}: {1}",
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
        )

        @Serializable
        data class Menus(
            val unavailable: String = "XaliMenu is not enabled or menus are disabled in config.yml.",
            @SerialName("bad-style")
            private val badStyle: String = "Unknown menu style '{0}'; use auto, vanilla or nexo.",
            private val written: String = "Reset to the shipped version ({1} style): {0}. A file that was there is kept beside it as .conf.bak.",
            val current: String = "Nothing to reset: that is already the shipped version.",
            private val unknown: String = "There is no menu {0}. The menus: {1}.",
        ) {
            fun badStyle(style: String): String = badStyle.formatArgs(style)
            fun written(menus: String, style: String): String = written.formatArgs(menus, style)
            fun unknown(name: String, menus: String): String = unknown.formatArgs(name, menus)
        }
    }

    @Serializable
    data class Friend(
        @SerialName("target-invalid")
        private val targetInvalid: String = "No player called {0} has joined.",
        val self: String = "You can't do that with yourself.",
        private val sent: String = "Friend request sent to {0}.",
        private val received: String = "{0} wants to be your friend. &d/friend accept {0} &aor &d/friend deny {0}",
        @SerialName("already-friends")
        private val alreadyFriends: String = "You are already friends with {0}.",
        @SerialName("already-received")
        private val alreadyReceived: String = "{0} has already asked you. &d/friend accept {0}",
        @SerialName("already-requested")
        private val alreadyRequested: String = "You already asked {0}.",
        @SerialName("invites-off")
        private val invitesOff: String = "{0} isn't taking friend requests.",
        @SerialName("friend-limit")
        private val friendLimit: String = "You have reached the limit of {0} friends.",
        private val accepted: String = "You are now friends with {0}.",
        @SerialName("accepted-other")
        private val acceptedOther: String = "{0} accepted your friend request.",
        @SerialName("no-request")
        private val noRequest: String = "{0} has not asked you to be friends.",
        private val denied: String = "Denied {0}'s friend request.",
        @SerialName("denied-other")
        private val deniedOther: String = "{0} denied your friend request.",
        private val removed: String = "{0} is no longer your friend.",
        @SerialName("removed-other")
        private val removedOther: String = "{0} ended your friendship.",
        @SerialName("not-friends")
        private val notFriends: String = "{0} is not your friend.",
        @SerialName("favorite-added")
        private val favoriteAdded: String = "{0} is now a favorite.",
        @SerialName("favorite-removed")
        private val favoriteRemoved: String = "{0} is no longer a favorite.",
        @SerialName("toggle-invites")
        private val toggleInvites: String = "Friend requests: {0}",
        @SerialName("toggle-notifies")
        private val toggleNotifies: String = "Friend notifications: {0}",
        @SerialName("toggle-msgs")
        private val toggleMsgs: String = "Private messages: {0}",
        @SerialName("toggle-last-seen")
        private val toggleLastSeen: String = "Show last seen: {0}",
        @SerialName("toggle-jump")
        private val toggleJump: String = "Allow friend jumping: {0}",
        @SerialName("toggle-server")
        private val toggleServer: String = "Show current server: {0}",
        @SerialName("jump-unavailable")
        val jumpUnavailable: String = "Jumping to a friend isn't available here.",
        @SerialName("jump-offline")
        private val jumpOffline: String = "{0} is not online.",
        @SerialName("jump-denied")
        private val jumpDenied: String = "{0} doesn't let friends jump to them.",
        @SerialName("jump-same")
        private val jumpSame: String = "You are already on {0}'s server.",
        private val jumping: String = "Going to {0} on {1}...",
        @SerialName("jump-failed")
        private val jumpFailed: String = "Could not send you to {0}'s server.",
        @SerialName("status-updated")
        private val statusUpdated: String = "Your status is now '{0}'.",
        @YamlComment("{0} is the longest a status can be. It suggests the command when clicked.")
        @SerialName("status-hint")
        private val statusHint: String = "Type your status after /friend status, up to {0} characters. &d[Click here to start]",
        @SerialName("status-removed")
        val statusRemoved: String = "Your status was removed.",
        @SerialName("status-too-long")
        private val statusTooLong: String = "A status can be {0} characters at most.",
        @SerialName("list-header")
        private val listHeader: String = "$HEAD &dFriends &7(page {0}/{1})",
        @SerialName("list-entry")
        private val listEntry: String = "{0} &f{1} &7- {2}",
        @SerialName("requests-header")
        private val requestsHeader: String = "$HEAD &dRequests &7(page {0}/{1})",
        @SerialName("requests-entry")
        private val requestsEntry: String = "&7- &f{0} &7- {1}",
        @SerialName("page-footer")
        private val pageFooter: String = "&7/{0} {1} to see more",
        @SerialName("no-friends")
        val noFriends: String = "You have no friends yet.",
        @SerialName("no-requests")
        val noRequests: String = "No requests are waiting.",
        @SerialName("no-menu")
        val noMenu: String = "The friend menu isn't available here; use /friend help.",
    ) {
        fun targetInvalid(name: String) = targetInvalid.formatArgs(name)
        fun sent(name: String) = sent.formatArgs(name)
        fun received(name: String) = received.formatArgs(name)
        fun alreadyFriends(name: String) = alreadyFriends.formatArgs(name)
        fun alreadyReceived(name: String) = alreadyReceived.formatArgs(name)
        fun alreadyRequested(name: String) = alreadyRequested.formatArgs(name)
        fun invitesOff(name: String) = invitesOff.formatArgs(name)
        fun friendLimit(limit: Int) = friendLimit.formatArgs(limit)
        fun accepted(name: String) = accepted.formatArgs(name)
        fun acceptedOther(name: String) = acceptedOther.formatArgs(name)
        fun noRequest(name: String) = noRequest.formatArgs(name)
        fun denied(name: String) = denied.formatArgs(name)
        fun deniedOther(name: String) = deniedOther.formatArgs(name)
        fun removed(name: String) = removed.formatArgs(name)
        fun removedOther(name: String) = removedOther.formatArgs(name)
        fun notFriends(name: String) = notFriends.formatArgs(name)
        fun favoriteAdded(name: String) = favoriteAdded.formatArgs(name)
        fun favoriteRemoved(name: String) = favoriteRemoved.formatArgs(name)
        fun toggleInvites(state: String) = toggleInvites.formatArgs(state)
        fun toggleNotifies(state: String) = toggleNotifies.formatArgs(state)
        fun toggleMsgs(state: String) = toggleMsgs.formatArgs(state)
        fun toggleLastSeen(state: String) = toggleLastSeen.formatArgs(state)
        fun toggleJump(state: String) = toggleJump.formatArgs(state)
        fun toggleServer(state: String) = toggleServer.formatArgs(state)
        fun jumpOffline(name: String) = jumpOffline.formatArgs(name)
        fun jumpDenied(name: String) = jumpDenied.formatArgs(name)
        fun jumpSame(name: String) = jumpSame.formatArgs(name)
        fun jumping(name: String, server: String) = jumping.formatArgs(name, server)
        fun jumpFailed(name: String) = jumpFailed.formatArgs(name)
        fun statusUpdated(status: String) = statusUpdated.formatArgs(status)
        fun statusTooLong(max: Int) = statusTooLong.formatArgs(max)
        fun statusHint(max: Int) = statusHint.formatArgs(max)
        fun listHeader(page: Int, pages: Int) = listHeader.formatArgs(page, pages)
        fun listEntry(marker: String, name: String, detail: String) = listEntry.formatArgs(marker, name, detail)
        fun requestsHeader(page: Int, pages: Int) = requestsHeader.formatArgs(page, pages)
        fun requestsEntry(name: String, detail: String) = requestsEntry.formatArgs(name, detail)
        fun pageFooter(command: String, next: Int) = pageFooter.formatArgs(command, next)
    }

    @Serializable
    data class Notify(
        private val join: String = "&a{0} &7joined.",
        private val leave: String = "&c{0} &7left.",
        @SerialName("online-friends-one")
        val onlineFriendsOne: String = "&7You have &f1 &7friend online.",
        @SerialName("online-friends")
        private val onlineFriends: String = "&7You have &f{0} &7friends online.",
        @SerialName("waiting-requests-one")
        val waitingRequestsOne: String = "&7You have &f1 &7friend request waiting. &d/friend requests",
        @SerialName("waiting-requests")
        private val waitingRequests: String = "&7You have &f{0} &7friend requests waiting. &d/friend requests",
    ) {
        fun join(name: String) = join.formatArgs(name)
        fun leave(name: String) = leave.formatArgs(name)
        fun onlineFriends(count: Int) = if (count == 1) onlineFriendsOne else onlineFriends.formatArgs(count)
        fun waitingRequests(count: Int) = if (count == 1) waitingRequestsOne else waitingRequests.formatArgs(count)
    }

    /** Short words that go into the messages and the menus' placeholders. */
    @Serializable
    data class Words(
        val on: String = "&aOn",
        val off: String = "&cOff",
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
}
