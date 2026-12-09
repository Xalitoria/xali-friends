# Commands and Permissions

All player and server-admin commands live under `/xalifriends` on Paper/Folia, with proxy reload commands under `/xalifriendsv` on Velocity.

## Paper / Folia Commands

**Primary command:** `/xalifriends`
**Aliases:** `/friends`, `/xfriends`, `/friend`, `/xfriend`, `/f` *(all identical; XaliFriends automatically claims these labels if another plugin registered them first)*.

Players can be referenced by **username or UUID**, including offline players (resolved by their last known username).

### Player Subcommands

| Command | Description | Permission |
|---|---|---|
| `/friend` | Opens the configured XaliMenu (`gui.menu`), or prints help when menus are disabled/console. | `xalifriends.friend` |
| `/friend help` | Prints command help (includes admin commands if sender has admin permissions). | `xalifriends.friend` (or admin) |
| `/friend menu` | Explicitly opens the friends GUI menu. | `xalifriends.friend` |
| `/friend add <player>` | Sends a friend request (requires the target to have `invites` enabled). | `xalifriends.friend` |
| `/friend accept <player\|all>` | Accepts a specific pending request, or all pending requests (`all`). | `xalifriends.friend` |
| `/friend deny <player\|all>` | Denies a specific pending request, or all pending requests (`all`). | `xalifriends.friend` |
| `/friend remove <player>` | Removes a player from your friends list. | `xalifriends.friend` |
| `/friend favorite <player> [true\|false]` | Toggles favorite status for a friend, or sets it explicitly (`true`/`false`/`on`/`off`/`yes`/`no`/`enable`/`enabled`/`disable`/`disabled`). Favorites are listed first. | `xalifriends.friend` |
| `/friend list [page]` | Displays your paged friends list in chat. | `xalifriends.friend` |
| `/friend requests [page]` | Displays your paged pending incoming friend requests in chat. | `xalifriends.friend` |
| `/friend status [text]` | Sets your plain-text status (up to 64 characters). Without `<text>`, prints a clickable status hint. | `xalifriends.friend` |
| `/friend removestatus` | Clears your current status. | `xalifriends.friend` |
| `/friend jump <friend>` | Sends you to your friend's server behind Velocity (requires `proxy.jump: true` and the friend's `jump` setting enabled). | `xalifriends.friend` and `xalifriends.jump` |
| `/friend toggle [setting] [value]` | Toggles, cycles, or explicitly sets one of your 7 personal settings. Without arguments, shows usage. | `xalifriends.friend` and `xalifriends.toggle.<setting>` |

### Toggleable Settings & Shorthands

Every setting accepts both its canonical key and English shorthands in `/friend toggle`, XaliMenu actions/conditions, placeholders, and incoming webhooks:

| Canonical Key | Shorthands | Values Accepted | Description |
|---|---|---|---|
| `invites` | `invs`, `inv` | `true`/`false`, `on`/`off`, `yes`/`no`, `enable`/`enabled`, `disable`/`disabled` | Allow incoming friend requests. |
| `notifications` | `notifs`, `notify` | Boolean values above | Receive friend join/leave alerts. |
| `messages` | `msgs`, `msg` | `none`/`nobody`/`noone`/`disabled`/`off`/`false`, `friends`/`friend`/`friends_only`/`friends-only`, `all`/`everyone`/`enabled`/`on`/`true` *(cycles `nobody` → `friends` → `everyone` when omitted)* | Control who can private-message you via XaliChat. |
| `lastseen` | *(none)* | Boolean values above | Show your last-seen timestamp to friends. |
| `jump` | *(none)* | Boolean values above | Allow friends to `/friend jump` to your server. |
| `server` | *(none)* | Boolean values above | Show which Velocity server you are on to friends. |
| `alert` | `alerts` | Boolean values above | Send join/leave alerts to your friends when you connect or disconnect. |

### Paper Admin Subcommands

| Command | Description | Permission |
|---|---|---|
| `/friend admin` | Prints the admin help section. | `xalifriends.reload` or `xalifriends.pack` |
| `/friend admin reload` | Reloads `config.yml`, local messages, integrations (proxy/Redis/webhooks), and enforces locked settings for online players. Keeps the previous config active if YAML parsing fails. | `xalifriends.reload` |
| `/friend admin menus reset [auto\|vanilla\|nexo] [menu]` | Restores all shipped menus (or one named menu) in the specified or configured style into `plugins/XaliFriends/menus/`, backing up replaced files as `<name>.conf.bak`, and reloads the folder in XaliMenu. | `xalifriends.reload` |
| `/friend admin pack update` | Downloads, verifies (SHA-256), and unpacks configured GUI resource packs into Nexo or ItemsAdder off-thread. | `xalifriends.pack` |

## Velocity Commands

**Primary command:** `/xalifriendsv`
**Aliases:** `/friendsv`, `/xfriendsv`

| Command | Description | Permission |
|---|---|---|
| `/xalifriendsv` | Shows proxy relay and `sync-messages` status. | `xalifriendsv.reload` |
| `/xalifriendsv reload` | Reloads Velocity's `config.yml` and master `language/<language>.yml`, pushing the updated messages immediately to every online Paper server. | `xalifriendsv.reload` |

## Permissions

### Paper / Folia Permissions

| Permission | Default | Description |
|---|---|---|
| `xalifriends.friend` | `true` | Allows using player `/friend` commands and XaliMenu friend actions. |
| `xalifriends.jump` | `true` | Allows using `/friend jump <friend>` and the menu jump button. |
| `xalifriends.toggle.invites` | `true` | Allows changing the `invites` setting. |
| `xalifriends.toggle.notifications` | `true` | Allows changing the `notifications` setting. |
| `xalifriends.toggle.messages` | `true` | Allows changing the `messages` setting. |
| `xalifriends.toggle.lastseen` | `true` | Allows changing the `lastseen` setting. |
| `xalifriends.toggle.jump` | `true` | Allows changing the `jump` setting. |
| `xalifriends.toggle.server` | `true` | Allows changing the `server` setting. |
| `xalifriends.toggle.alert` | `true` | Allows changing the `alert` setting. |
| `xalifriends.alert.silent` | `false` | Suppresses join/leave alerts sent to this player's friends (checked on Velocity and Paper) while keeping the player visible as online in lists, menus, and `/friend jump`. |
| `xalifriends.vanish.bypass` | `op` | Allows seeing vanished friends when no vanish plugin's layered permission applies (checked on Paper and Velocity). |
| `xalifriends.group.<group>` | *(none)* | Grants the friend cap defined under `friends.limit.groups.<group>` when `friends.limit.enabled: true`. Players receive the highest limit among all groups they hold plus `default-group`. |
| `xalifriends.reload` | `op` | Allows `/friend admin reload` and `/friend admin menus reset`. |
| `xalifriends.pack` | `op` | Allows `/friend admin pack update`. |

### Velocity Permissions

| Permission | Description |
|---|---|
| `xalifriendsv.reload` | Allows `/xalifriendsv` and `/xalifriendsv reload` on Velocity. |
| `xalifriends.alert.silent` | Suppresses network-wide join/leave broadcasts for this player on Velocity. |
| `xalifriends.vanish.bypass` | Allows seeing friends flagged as server-vanished on Velocity (alongside PremiumVanish's `pv.see` / `pv.see.level<n>`). |

> [!TIP]
> **Locked settings behavior:** If you negate `xalifriends.toggle.<setting>` for a player or group, that setting automatically resets to its `defaults` value in `config.yml` (on join, reload, cache refresh, toggle attempt, or menu/placeholder evaluation), `/friend toggle` rejects changes and hides the setting from tab-completion, and the shipped settings menus replace its toggle with a non-clickable locked icon showing the default value.
