# Commands and Permissions

Player and server-admin commands are registered under `/xalifriends` on Paper/Folia, and proxy reload commands under `/xalifriendsv` on Velocity.

## Common Command Examples

### Player Commands

```text
# Open the friends GUI menu
/friend

# Send a friend request (by username or UUID, online or offline)
/friend add Steve

# Accept one request, or deny all pending requests
/friend accept Steve
/friend deny all

# Mark a friend as favorite so they sort first
/friend favorite Steve true

# Set or clear a status line
/friend status Building at spawn
/friend removestatus

# Jump to a friend's server behind Velocity
/friend jump Steve

# Change privacy settings (accepts canonical keys and shorthands)
/friend toggle messages friends
/friend toggle invites off
/friend toggle jump
```

### Admin Commands

```text
# Reload config.yml, local language files, hooks, and locked settings
/friend admin reload

# Reset all shipped menus to Nexo or Vanilla style (backs up replaced files as .conf.bak)
/friend admin menus reset nexo
/friend admin menus reset vanilla

# Reset a single shipped menu
/friend admin menus reset profile

# Download, verify, and unpack configured GUI resource packs
/friend admin pack update

# Velocity: reload config and push the master language file to all Paper servers
/xalifriendsv reload
```

## Paper / Folia Commands

**Primary command:** `/xalifriends`
**Aliases:** `/friends`, `/xfriends`, `/friend`, `/xfriend`, `/f` *(identical; XaliFriends claims these labels even if another plugin registered them first)*.

Player arguments accept either a **username or UUID**, including offline players resolved by their last known username.

### Player Subcommands

| Command | Behavior | Permission |
|---|---|---|
| `/friend` | Opens `gui.menu` in XaliMenu, or prints help when menus are disabled or invoked from console. | `xalifriends.friend` |
| `/friend help` | Prints command help (includes admin commands when permitted). | `xalifriends.friend` (or admin) |
| `/friend menu` | Opens the friends GUI menu directly. | `xalifriends.friend` |
| `/friend add <player>` | Sends a friend request (requires the target's `invites` setting enabled). | `xalifriends.friend` |
| `/friend accept <player\|all>` | Accepts one pending request or all pending requests (`all`). | `xalifriends.friend` |
| `/friend deny <player\|all>` | Denies one pending request or all pending requests (`all`). | `xalifriends.friend` |
| `/friend remove <player>` | Removes a friend. | `xalifriends.friend` |
| `/friend favorite <player> [true\|false]` | Toggles or explicitly sets favorite status (`true`/`false`/`on`/`off`/`yes`/`no`/`enable`/`enabled`/`disable`/`disabled`). Favorites sort first. | `xalifriends.friend` |
| `/friend list [page]` | Prints a paged friends list in chat. | `xalifriends.friend` |
| `/friend requests [page]` | Prints paged incoming requests in chat. | `xalifriends.friend` |
| `/friend status [text]` | Sets a plain-text status (max 64 characters). Without `<text>`, prints a clickable hint. | `xalifriends.friend` |
| `/friend removestatus` | Clears the current status. | `xalifriends.friend` |
| `/friend jump <friend>` | Transfers to a friend's Velocity server (requires `proxy.jump: true` and the friend's `jump` setting enabled). | `xalifriends.friend` and `xalifriends.jump` |
| `/friend toggle [setting] [value]` | Toggles, cycles, or sets one of the 7 personal settings. Without arguments, prints usage. | `xalifriends.friend` and `xalifriends.toggle.<setting>` |

### Toggleable Settings and Shorthands

Canonical keys and shorthands work in `/friend toggle`, XaliMenu actions/conditions, placeholders, and incoming webhooks:

| Canonical Key | Shorthands | Accepted Values | Effect |
|---|---|---|---|
| `invites` | `invs`, `inv` | `true`/`false`, `on`/`off`, `yes`/`no`, `enable`/`enabled`, `disable`/`disabled` | Allow incoming friend requests. |
| `notifications` | `notifs`, `notify` | Boolean values above | Receive friend join/leave alerts. |
| `messages` | `msgs`, `msg` | `none`/`nobody`/`noone`/`disabled`/`off`/`false`, `friends`/`friend`/`friends_only`/`friends-only`, `all`/`everyone`/`enabled`/`on`/`true` *(omitting a value cycles `nobody` → `friends` → `everyone`)* | Control private messages through XaliChat. |
| `lastseen` | *(none)* | Boolean values above | Show last-seen timestamp to friends. |
| `jump` | *(none)* | Boolean values above | Allow friends to `/friend jump` to this server. |
| `server` | *(none)* | Boolean values above | Show current Velocity server to friends. |
| `alert` | `alerts` | Boolean values above | Send join/leave alerts to friends on connect/disconnect. |

### Paper Admin Subcommands

| Command | Behavior | Permission |
|---|---|---|
| `/friend admin` | Prints admin command help. | `xalifriends.reload` or `xalifriends.pack` |
| `/friend admin reload` | Reloads `config.yml`, local language files, proxy/Redis/webhook hooks, and locked settings for online players. Preserves active config on YAML parse error. | `xalifriends.reload` |
| `/friend admin menus reset [auto\|vanilla\|nexo] [menu]` | Writes default menus (all or one) into `plugins/XaliFriends/menus/`, backs up replaced files as `<name>.conf.bak`, and reloads the folder in XaliMenu. | `xalifriends.reload` |
| `/friend admin pack update` | Downloads, verifies (SHA-256), and unpacks configured GUI resource packs into Nexo or ItemsAdder off-thread. | `xalifriends.pack` |

## Velocity Commands

**Primary command:** `/xalifriendsv`
**Aliases:** `/friendsv`, `/xfriendsv`

| Command | Behavior | Permission |
|---|---|---|
| `/xalifriendsv` | Prints proxy relay and `sync-messages` status. | `xalifriendsv.reload` |
| `/xalifriendsv reload` | Reloads Velocity's `config.yml` and master `language/<language>.yml`, pushing updates immediately to online Paper servers. | `xalifriendsv.reload` |

## Permissions

### Paper / Folia Permissions

| Permission | Default | Effect |
|---|---|---|
| `xalifriends.friend` | `true` | Allows `/friend` player commands and XaliMenu friend actions. |
| `xalifriends.jump` | `true` | Allows `/friend jump <friend>` and the menu jump button. |
| `xalifriends.toggle.invites` | `true` | Allows changing `invites`. |
| `xalifriends.toggle.notifications` | `true` | Allows changing `notifications`. |
| `xalifriends.toggle.messages` | `true` | Allows changing `messages`. |
| `xalifriends.toggle.lastseen` | `true` | Allows changing `lastseen`. |
| `xalifriends.toggle.jump` | `true` | Allows changing `jump`. |
| `xalifriends.toggle.server` | `true` | Allows changing `server`. |
| `xalifriends.toggle.alert` | `true` | Allows changing `alert`. |
| `xalifriends.alert.silent` | `false` | Suppresses join/leave alerts to this player's friends (checked on Paper and Velocity) while keeping the player visible in lists, menus, and `/friend jump`. |
| `xalifriends.vanish.bypass` | `op` | Allows seeing vanished friends when no vanish plugin's layered permission applies (checked on Paper and Velocity). |
| `xalifriends.group.<group>` | *(none)* | Grants the friend cap under `friends.limit.groups.<group>` when `friends.limit.enabled: true`. Highest matching group plus `default-group` wins. |
| `xalifriends.reload` | `op` | Allows `/friend admin reload` and `/friend admin menus reset`. |
| `xalifriends.pack` | `op` | Allows `/friend admin pack update`. |

### Velocity Permissions

| Permission | Effect |
|---|---|
| `xalifriendsv.reload` | Allows `/xalifriendsv` and `/xalifriendsv reload`. |
| `xalifriends.alert.silent` | Suppresses network-wide join/leave alerts for this player on Velocity. |
| `xalifriends.vanish.bypass` | Allows seeing server-vanished friends on Velocity (alongside PremiumVanish's `pv.see` / `pv.see.level<n>`). |

> [!TIP]
> **Locked settings:** Negating `xalifriends.toggle.<setting>` resets that setting to its `defaults` value in `config.yml` (on join, reload, cache refresh, toggle attempt, or menu/placeholder evaluation), blocks `/friend toggle`, hides it from tab-completion, and shows a non-clickable locked icon in the shipped settings menus.

## Quick LuckPerms Setup

Player commands and toggles default to `true` on Paper. Use these commands to configure rank friend limits, optional locked settings, and staff permissions:

```text
# Default players (player commands and toggles are already true by default)
/lp group default permission set xalifriends.friend true
/lp group default permission set xalifriends.jump true
# Optional: lock 'server' to the config.yml default for default players
# /lp group default permission set xalifriends.toggle.server false

# VIP / donor friend limits (requires friends.limit.enabled: true in config.yml)
/lp group premium permission set xalifriends.group.premium true
/lp group premium-plus permission set xalifriends.group.premium-plus true
/lp group youtuber permission set xalifriends.group.youtuber true

# Staff: higher cap, vanish bypass, silent alerts, and admin commands
/lp group moderator permission set xalifriends.group.moderator true
/lp group moderator permission set xalifriends.vanish.bypass true
/lp group moderator permission set xalifriends.alert.silent true
/lp group admin permission set xalifriends.reload true
/lp group admin permission set xalifriends.pack true

# Velocity proxy (when running LuckPerms on Velocity)
/lpv group moderator permission set xalifriends.vanish.bypass true
/lpv group moderator permission set xalifriends.alert.silent true
/lpv group admin permission set xalifriendsv.reload true
```
