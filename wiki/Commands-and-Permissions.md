# Commands and Permissions

Player and server-admin commands run under `/xalifriends` (or `/friend` / `/f`) on Paper and Folia. Proxy reload commands run under `/xalifriendsv` on Velocity.

## Common Command Examples

### Player Commands

```text
# Open the friends GUI menu
/friend

# View your friends list in chat
/friend list

# Player A (Alex) sends a friend request to Steve (username or UUID, online or offline)
/friend add Steve

# Steve accepts Alex's request (or denies all waiting requests)
/friend accept Alex
/friend deny all

# Once friends, Alex marks Steve as a favorite so Steve appears at the top
/friend favorite Steve true

# Set or clear your status line
/friend status Building at spawn
/friend removestatus

# Jump to a friend's server behind Velocity
/friend jump Steve

# Change privacy settings (full names and shorthands both work)
/friend toggle messages friends
/friend toggle invites off
/friend toggle jump
```

**What you see in-game:**

```text
# Alex runs:
> /friend add Steve
Friend request sent to Steve.

# Steve accepts Alex's request:
> /friend accept Alex
You and Alex are now friends!

# Alex favorites Steve and checks their friends list:
> /friend favorite Steve true
Added Steve to your favorites.

> /friend list
XALIFRIENDS > Friends (Page 1/1)
★ Steve - Online on Survival
- Jordan - Last seen: 2026-04-12 18:40:12
```

### Admin Commands

```text
# Reload config.yml, local language files, hooks, and locked settings
/friend admin reload

# Reset all default menus to Nexo or Vanilla style (backs up old files as .conf.bak)
/friend admin menus reset nexo
/friend admin menus reset vanilla

# Reset a single default menu
/friend admin menus reset profile

# Download, verify, and unpack configured GUI resource packs
/friend admin pack update

# Velocity: reload config and push the master language file to all Paper servers
/xalifriendsv reload
```

## Paper / Folia Commands

**Main command:** `/xalifriends`
**Aliases:** `/friends`, `/xfriends`, `/friend`, `/xfriend`, `/f` *(all work the same way; XaliFriends takes priority on these labels even if another plugin registered them first)*.

Player arguments accept either a **username or UUID**, including offline players found by their last known username.

### Player Subcommands

| Command | Behavior | Permission |
|---|---|---|
| `/friend` | Opens `gui.menu` in XaliMenu. Shows a menu-unavailable message if `gui.enabled: true` and XaliMenu is missing (or the menu is not loaded), or prints help if `gui.enabled: false` or run from console. | `xalifriends.friend` |
| `/friend help` | Prints command help (includes admin commands if you have permission). | `xalifriends.friend` (or admin) |
| `/friend menu` | Opens the friends GUI menu (same as `/friend`: prints help when `gui.enabled: false`, or a menu-unavailable message if XaliMenu is missing). | `xalifriends.friend` |
| `/friend add <player>` | Sends a friend request (requires the target's `invites` setting enabled). | `xalifriends.friend` |
| `/friend accept <player\|all>` | Accepts one pending request or all pending requests (`all`). | `xalifriends.friend` |
| `/friend deny <player\|all>` | Denies one pending request or all pending requests (`all`). | `xalifriends.friend` |
| `/friend remove <player>` | Removes a friend. | `xalifriends.friend` |
| `/friend favorite <player> [true\|false]` | Toggles or sets favorite status (`true`/`false`/`on`/`off`/`yes`/`no`/`enable`/`enabled`/`disable`/`disabled`). Favorites appear at the top of your list. | `xalifriends.friend` |
| `/friend list [page]` | Prints a paged friends list in chat. | `xalifriends.friend` |
| `/friend requests [page]` | Prints paged incoming requests in chat. | `xalifriends.friend` |
| `/friend status [text]` | Sets a plain-text status (up to 64 characters). Without `<text>`, shows a clickable hint. | `xalifriends.friend` |
| `/friend removestatus` | Clears your status line. | `xalifriends.friend` |
| `/friend jump <friend>` | Sends you to a friend's Velocity server (requires `proxy.jump: true`, the friend's `jump` setting enabled, and the server not listed in Velocity's `blocked-servers`). | `xalifriends.friend` and `xalifriends.jump` |
| `/friend toggle [setting] [value]` | Toggles, cycles, or sets one of the 7 personal settings. Without arguments, shows usage. | `xalifriends.friend` and `xalifriends.toggle.<setting>` |

### Toggleable Settings and Shorthands

Full setting names and shorthands work in `/friend toggle`, XaliMenu actions and conditions, placeholders, and incoming webhooks:

| Setting Name | Shorthands | Accepted Values | Effect |
|---|---|---|---|
| `invites` | `invs`, `inv` | `true`/`false`, `on`/`off`, `yes`/`no`, `enable`/`enabled`, `disable`/`disabled` | Allow incoming friend requests. |
| `notifications` | `notifs`, `notify` | Same on/off values above | Receive friend join/leave alerts. |
| `messages` | `msgs`, `msg` | `none`/`nobody`/`noone`/`disabled`/`off`/`false`, `friends`/`friend`/`friends_only`/`friends-only`, `all`/`everyone`/`enabled`/`on`/`true` *(leaving value blank cycles `nobody` -> `friends` -> `everyone`)* | Control private messages through XaliChat. |
| `lastseen` | *(none)* | Same on/off values above | Show your last-seen date to friends. |
| `jump` | *(none)* | Same on/off values above | Let friends `/friend jump` to your server. |
| `server` | *(none)* | Same on/off values above | Show your current Velocity server to friends. |
| `alert` | `alerts` | Same on/off values above | Send join/leave alerts to your friends when you connect or disconnect. |

### Paper Admin Subcommands

| Command | Behavior | Permission |
|---|---|---|
| `/friend admin` | Prints admin command help. | `xalifriends.reload` or `xalifriends.pack` |
| `/friend admin reload` | Reloads `config.yml`, local language files, proxy/Redis/webhook hooks, and locked settings for online players. Keeps active settings if YAML has a syntax error. | `xalifriends.reload` |
| `/friend admin menus reset [auto\|vanilla\|nexo] [menu]` | Restores default menus (all or one) into `plugins/XaliFriends/menus/`, backs up old files as `<name>.conf.bak`, and reloads them in XaliMenu. | `xalifriends.reload` |
| `/friend admin pack update` | Downloads, verifies (SHA-256), and unpacks configured GUI resource packs into Nexo or ItemsAdder. | `xalifriends.pack` |

## Velocity Commands

**Main command:** `/xalifriendsv`
**Aliases:** `/friendsv`, `/xfriendsv`

| Command | Behavior | Permission |
|---|---|---|
| `/xalifriendsv` | Prints proxy relay and `sync-messages` status. | `xalifriendsv.reload` |
| `/xalifriendsv reload` | Reloads Velocity's `config.yml` (including `blocked-servers`) and master `language/<language>.yml`, pushing language updates to all online Paper servers. | `xalifriendsv.reload` |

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
| `xalifriends.alert.silent` | `false` | Hides join/leave alerts to this player's friends (checked on Paper and Velocity) while keeping the player visible in lists, menus, and `/friend jump`. |
| `xalifriends.vanish.bypass` | `op` | Lets this player see vanished friends when no vanish plugin's level permission applies (checked on Paper and Velocity). |
| `xalifriends.group.<group>` | *(none)* | Grants the friend limit under `friends.limit.groups.<group>` when `friends.limit.enabled: true`. A player gets the highest limit from any matching group or `default-group`. |
| `xalifriends.reload` | `op` *(unregistered)* | Allows `/friend admin reload` and `/friend admin menus reset`. |
| `xalifriends.pack` | `op` *(unregistered)* | Allows `/friend admin pack update`. |

*(Note: `xalifriends.reload` and `xalifriends.pack` are not registered upfront in Bukkit's permission list, so they may not appear in some permission browsers, but they still default to `op` automatically.)*

### Velocity Permissions

| Permission | Effect |
|---|---|
| `xalifriendsv.reload` | Allows `/xalifriendsv` and `/xalifriendsv reload`. |
| `xalifriends.jump.bypass` | Allows `/friend jump` into servers listed under `blocked-servers` in Velocity's `config.yml`. |
| `xalifriends.alert.silent` | Suppresses network-wide join/leave alerts for this player on Velocity. |
| `xalifriends.vanish.bypass` | Lets this player see server-vanished friends on Velocity (alongside PremiumVanish's `pv.see` / `pv.see.level<n>`). |

> [!TIP]
> **Locked settings:** Negating `xalifriends.toggle.<setting>` locks that setting to its `defaults` value in `config.yml`. It also blocks `/friend toggle`, hides the setting from tab-completion, and shows a gray locked icon in the default settings menus.

## Quick LuckPerms Setup

Player commands and toggles already default to `true` on Paper. Use these commands to assign rank friend limits, optional locked settings, and staff permissions:

```text
# Default players: these are already true by default (uncomment only if your permission setup denies defaults)
# /lp group default permission set xalifriends.friend true
# /lp group default permission set xalifriends.jump true
# Optional: lock "server" visibility to your config.yml default for regular players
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
/lpv group moderator permission set xalifriends.jump.bypass true
/lpv group admin permission set xalifriendsv.reload true
```
