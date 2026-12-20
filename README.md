# XaliFriends

**XaliFriends** is a friend system for Paper and Folia with an optional Velocity plugin. It replaces FriendSystem 4.9.8, moves that plugin's data into its own tables, and drops the old ones. Parties are not included.

Players get friend requests, favorites, a custom status line, personal privacy settings, and a friend menu (with [XaliMenu](../menu/README.md)). Paired with [XaliChat](../chat/README.md), players can also restrict private messages to friends only. Behind Velocity, the proxy plugin announces joins and leaves across servers, shows which server each friend is on, lets players jump to a friend, and delivers requests across servers (see [Behind Velocity](#behind-velocity)).

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x versions can break things:** This project is still on a `0.x.x` version and in active development. Configs, commands, APIs, and saved data can change or break between updates, so always back up your server and check the release notes or recent commits before updating.

## Contents

- [Installation](#installation): [Requirements](#requirements), [Modules](#modules),
  [Building and installing](#building-and-installing), [Removal](#removal)
- [Configuration](#configuration): [Files](#files), [config.yml](#configyml)
- [Usage](#usage): [Commands](#commands), [Friends-only messages](#friends-only-messages), [The menus](#the-menus),
  [The resource pack](#the-resource-pack)
- [Behind Velocity](#behind-velocity)
- [Redis sync](#redis-sync)
- [Webhooks](#webhooks)
- [API and ConditionalEvents](#api-and-conditionalevents)
- [The database](#the-database)
- [Troubleshooting](#troubleshooting)
- [Development](#development)
- [See also](#see-also)
- [External resources](#external-resources)
- [License](#license)

## Installation

### Requirements

| Software | Needed | Purpose |
|---|---|---|
| Paper or Folia 26.2+ | Yes | The Minecraft server (requires Java 25). |
| Velocity 4 | For a network | Cross-server online status, `/friend jump`, cross-server requests/answers, and synced language files. |
| XaliMenu | No | The friend menus, catalogs, completers, and request activator. Without it, `/friend` prints its help. |
| PlaceholderAPI | No | The `%xfriends_...%` placeholders the menus (and ConditionalEvents) read from. |
| XaliChat | No | Friends-only private messages, see [Friends-only messages](#friends-only-messages). |
| [XaliStaff](../staff/README.md) | No | Declares the `friends` channel and routes join/leave and friend-request notifications to it for players with the mod. |
| PremiumVanish, SuperVanish | No | Hides vanished staff from friends lists, join/leave notices, tab completion, and `/friend jump`. |
| ConditionalEvents | No | Reacts to XaliFriends' Bukkit events in `net.xalitoria.friends.event.*`, see [API and ConditionalEvents](#api-and-conditionalevents). |
| Nexo, ItemsAdder | No | Receive the [resource pack](#the-resource-pack). Loaded before XaliFriends. |

Without any of these the friend commands work.

### Modules

| Module | Description |
|---|---|
| `friends/api` | Public Java/Bukkit-only API (`net.xalitoria.friends.XaliFriendsApi`, `FriendProfile`, and the 9 cancelable Bukkit events in `net.xalitoria.friends.event.*`). Published separately and kept inside the Paper jar. |
| `friends/paper` | The Paper plugin, `xali-friends-<version>-paper.jar`: commands, storage (Exposed over SQLite or MariaDB/MySQL), the cache, the placeholders, Redis sync, authenticated webhooks, the pack installer and hooks into XaliMenu, XaliChat, XaliStaff, vanish plugins and ConditionalEvents. |
| `friends/velocity` | The Velocity plugin, `xali-friends-<version>-velocity.jar`. Tells every server who is where, moves a player to a friend's server, passes requests/answers/removals between servers, and optionally pushes a shared network language file to every server. |
| `friends/common` | What both share: setting models, locale `MessageConfig`, the channel name, the message encodings and the signing. No platform API; targets Java 17. |
| [`friends/resourcepack`](resourcepack/README.md) | The GUI resource packs, built as zips. Not part of any plugin jar. |

### Building and installing

```console
user $ ./gradlew :friends:paper:shadowJar :friends:velocity:shadowJar
```

Copy `build/libs/friends/xali-friends-<version>-paper.jar` into each server's `plugins` folder, and the Velocity jar into
the proxy's. `./gradlew :friends:paper:runServer` and `:friends:velocity:runProxy` start the shared dev server and proxy
with this plugin installed (see the [root README](../README.md#dev-servers)).

The descriptors come from the [Gradle plugin](../xali-gradle/README.md); the `paper { }` and `velocity { }` blocks are in
`friends/build.gradle.kts`.

> [!IMPORTANT]
> On the first start that finds the original FriendSystem's tables, the data is moved and the old tables are dropped.
> Back up the database first, see [Moving the original's data in](#moving-the-originals-data-in).

### Removal

Delete the jars. `plugins/XaliFriends/`, `plugins/XaliFriends/menus` and the tables
`<prefix>player`, `<prefix>friend`, `<prefix>request` and `<prefix>meta` stay. The menus name this plugin's actions, so
delete them too or XaliMenu reports them as broken. The original FriendSystem's tables are gone after the first start,
see [Moving the original's data in](#moving-the-originals-data-in).

## Configuration

### Files

| File | Holds |
|---|---|
| `plugins/XaliFriends/config.yml` | Settings, see [below](#configyml). |
| `plugins/XaliFriends/language/<language>.yml` | Every message, written with the defaults on the first start (used locally, or as fallback when proxy message sync is enabled). |
| `plugins/XaliFriends/proxy-messages.yml` | Last language file synced from the Velocity proxy (kept across restarts while `proxy.sync-messages` is enabled). |
| `plugins/XaliFriends/xalifriends.db` | SQLite database (when `database.type` is `sqlite`). |
| `plugins/XaliFriends/packs/` | Marker of the installed resource pack. |
| `plugins/XaliFriends/menus/*.conf` | The [menus](#the-menus), written when missing and never changed after. |
| `plugins/xalifriends/config.yml` (Velocity) | Proxy settings: `sync-messages`, `language`, and `blocked-servers`. |
| `plugins/xalifriends/language/<language>.yml` (Velocity) | Master network language file pushed to Paper servers when `sync-messages` is enabled. |

A YAML file the plugin writes (the configuration, the language) is written with its defaults when it is missing and
**never rewritten after while valid**, so your comments and layout stay. A setting or message that a later version adds
takes its default until you add it yourself. If an existing file fails to parse or is incompatible with an updated schema
on startup (both Paper and Velocity), the plugin moves it aside as `<file>.bak` (or `<file>.bak.<n>` without overwriting
an earlier backup), writes the defaults in its place, and logs a warning so the server starts cleanly without losing your
old file.

`/friend admin reload` (or `/xalifriends admin reload`) reads the configuration and the messages again without overwriting
any file on parse error, keeping the previous configuration active until you fix it.

### config.yml

| Key | Default | Meaning |
|---|---|---|
| `debug` | `false` | Verbose logging. |
| `language`, `date-format` | `en-us`, `yyyy-MM-dd HH:mm:ss` | Language file, and how dates such as "friends since" and "last seen" are shown. |
| `friends.limit` | off | A limit per group. A player gets the highest limit among the groups they hold the permission `xalifriends.group.<group>` for, and always the default group's. `enabled`, `default-group` and `groups` (group to limit) set it. |
| `friends.request-expiry` | `0` | Minutes a request stays open; `0` keeps it until it is answered. |
| `friends.per-page` | `5` | Lines per page of `/friend list` and `/friend requests`. |
| `defaults` | all on, messages from everyone | What a new player starts with: `friend-requests`, `notifications`, `private-messages` (`ENABLED`, `FRIENDS_ONLY` or `DISABLED`), `show-last-seen`, `jump`, `show-server`, `alert`. |
| `notifications` | `1`, `1` | `online-friends-minimum` and `requests-minimum`: how many friends online, or requests waiting, a joining player needs before being told. |
| `gui` | on | `enabled`, `menu` (the main menu: an id or the name of a menu of your own), `style` (`auto`, `vanilla` or `nexo`), `write-menus`, and legacy `friends-per-page` / `requests-per-page`, see [The menus](#the-menus). |
| `packs` | none | The [resource pack](#the-resource-pack) installer. |
| `cache.refresh-seconds` | `30` | How often each online player's friends are read again. |
| `database` | SQLite | `type` (`sqlite`, `mysql` or `mariadb`), `table-prefix` and the connection settings. `mariadb` uses MariaDB's driver and `mysql` MySQL's; the MySQL driver cannot read MariaDB 11's metadata. |
| `proxy` | on | `enabled`, `jump`, `sync-messages` (use the language file pushed by Velocity, cached in `proxy-messages.yml`) and `server-names` (how a server is called to players), see [Behind Velocity](#behind-velocity). |
| `redis` | off | Optional `util/redis` section (`enable`, `host`, `port`, `username`, `password`, `ssl`, `prefix`) for instant cross-server cache updates and shared language files, see [Redis sync](#redis-sync). |
| `webhooks` | off | `outgoing` (authenticated JSON / Discord webhooks) and `incoming` (authenticated HTTP query/action server), see [Webhooks](#webhooks). |
| `migration` | on | The one-time import, see [Moving the original's data in](#moving-the-originals-data-in). |

## Usage

### Commands

`/xalifriends` is registered with aliases `/friends`, `/xfriends`, `/friend`, `/xfriend` and `/f` (all identical).

| Command | Description |
|---|---|
| `/friend` (or `/friend menu`) | Open the friend menu (or print help when there is no menu or from console). |
| `/friend help` | Show the list of friend commands. |
| `/friend add <player>` | Ask a player to be friends. They need friend requests switched on. |
| `/friend accept <player\|all>`, `deny <player\|all>` | Answer a request. |
| `/friend remove <player>`, `favorite <player> [true\|false]` | End a friendship, or flip/set a favorite (favorites appear first). |
| `/friend list [page]`, `requests [page]` | Show your friends or waiting requests. |
| `/friend status <text>`, `removestatus` | Set or clear your status line (up to 64 characters). |
| `/friend jump <friend>` | Move to the server a friend is on (behind Velocity). |
| `/friend toggle <invites\|notifications\|messages\|lastseen\|jump\|server\|alert> [value]` | Change a setting (or set it directly: `true`/`false`/`on`/`off` for booleans; `none`/`friends`/`all` for `messages`). Shorthands work too: `invs`/`inv`, `notifs`/`notify`, `msgs`/`msg`, `alerts`. |
| `/friend admin reload` | Reload the config and messages. Permission `xalifriends.reload`. |
| `/friend admin menus reset [auto\|vanilla\|nexo] [menu]` | Restore the shipped menus (or one, like `reset profile` or `reset nexo profile`) into `plugins/XaliFriends/menus`, backing up replaced files as `<name>.conf.bak`, and reload them in XaliMenu. Permission `xalifriends.reload`. |
| `/friend admin pack update` | Re-download and install the menu resource pack into Nexo or ItemsAdder, see [The resource pack](#the-resource-pack). Permission `xalifriends.pack`. |
| `/xalifriendsv reload` (Velocity; aliases `/friendsv`, `/xfriendsv`) | Reload Velocity's `config.yml` and master language file, and push updated messages to every online Paper server right away. Permission `xalifriendsv.reload`. |

For `messages`, commands accept `all` (same as `everyone`), `friends`, or `none` (same as `nobody`). Menus and `_state` placeholders always use `everyone`, `friends`, and `nobody`.

Players can be targeted by username or UUID (resolved from the last seen name, so you can add offline players too).

### Permissions

| Permission | Default | Meaning |
|---|---|---|
| `xalifriends.friend` | `true` | Use all player friend commands and menu actions. |
| `xalifriends.jump` | `true` | Use `/friend jump <friend>`. |
| `xalifriends.toggle.<setting>` | `true` | Change that personal setting (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`). Without it, the setting resets to `defaults` in `config.yml`, hides from `/friend toggle`, and shows a locked icon in menus. |
| `xalifriends.alert.silent` | `false` | Join and leave silently without sending friend alerts (still visible in lists and `/friend jump`). |
| `xalifriends.vanish.bypass` | `op` | See vanished friends on Paper when no vanish plugin's layered permission applies. |
| `xalifriends.jump.bypass` | `op` | Jump to servers listed in Velocity's `blocked-servers`. |
| `xalifriends.group.<group>` | `false` | Grants that friend-limit tier when `friends.limit.enabled` is `true` (highest tier wins). |
| `xalifriends.reload`, `xalifriends.pack` | `op` | Run `/friend admin reload` / `menus reset` (`reload`) and `/friend admin pack update` (`pack`). |
| `xalifriendsv.reload` | `op` | Run `/xalifriendsv reload` on Velocity. |

Messages in `language/<language>.yml` support legacy `&` codes, hex (`&#RRGGBB`, `&x&R&R&G&G&B&B`), named colors (`{#gold}`), CMI gradients (`{#15803D>}text{#4ADE80<}`), and MiniMessage tags (like `<click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click>`). Multi-line messages use YAML literal blocks (`|-`), and structured message entries come in three simple shapes:

- **Two-sided notices** (`to-sender` / `to-target`, either set to `null` to silence one side): used for requests, accepts, denies, and removals (`{player}`, `{sender_name}`, `{target_name}`).
- **On/off states** (`true` / `false`, either nullable): used for favorites, boolean toggles, and presence messages.
- **Paged lists** (`header`, `element`, optional `footer`): used for `/friend list` and `/friend requests` (`{current_page}`, `{last_page}`, `{line}`, `{name}`, `{detail}`, `{date}`).

A message names its values, and the comment above it in the language file lists the names it takes: `You are already friends with
{player}.` A translation can use them in any order. `{count|number}` writes a number in the language's digits and
`{count|plural:friend,friends}` picks a form, see "Filling a message" in the [util README](../util/README.md). `friend.page-footer` takes
`{command}`, `{previous_page}`, `{next_page}`, `{current_page}`, `{last_page}`, `{per_page}` and `{elements}`. Names and text that players
typed cannot add formatting or click actions of their own.

> [!IMPORTANT]
> Up to 0.6 messages were filled by position (`{0}`, `{1}`), and `notifications` had separate `online-friends-one` and
> `waiting-requests-one` texts. A `{0}` now shows as written and the `-one` keys are ignored. Edit the language file, or rename it and
> reload to get a fresh one (on the proxy when it is the master file).

### Friends-only messages

With XaliChat, `messages` (aliases `msgs`, `msg`) decides who may send a player private messages: **no one**, **friends only** or **everyone** (the default).
`/xfriend toggle messages` or the settings menu cycles through all three. XaliChat asks this plugin through its `PrivateMessageGate`, for messages from the same
server and from other servers. The sender is told the player is not accepting messages from them. Staff with
`xalichat.bypass.message.ignore` are not stopped. See
[XaliChat](../chat/README.md#working-with-other-plugins).

Each online player's friends and settings are kept in memory (loaded before they join, redone after every change made on
the server and every `cache.refresh-seconds`), because a message cannot wait for a query. A change made on another
server, such as a friend removing the player, reaches the cache at the next refresh. If a player's data did not load,
messages to them are let through rather than blocked.

### The menus

With XaliMenu (0.8.0 or newer) and PlaceholderAPI, XaliFriends ships ready-to-use friend menus:

- **Where files live:** Default menus are saved in `plugins/XaliFriends/menus` under XaliMenu's `xalifriends` [namespace](../menu/README.md#namespaces): `xalifriends:friends`, `requests`, `profile`, `remove` (removal confirmation), `settings-1`, and (in `nexo` style) `settings-2`. `/friend` opens `gui.menu`.
- **Never overwritten:** Missing files are written when `gui.write-menus` is `true`. Once a file exists, it is yours and plugin updates never change it — edit freely and run `/xmenu reload`.
- **Reset command:** Run `/friend admin menus reset [auto|vanilla|nexo] [menu]` to restore the shipped version. Your previous file is backed up beside it as `<name>.conf.bak` (one backup per menu, replaced by the next reset or web editor save), and XaliMenu reloads it.
- **Styles:** `gui.style` picks `vanilla` (plain items), `nexo` (custom GUI backgrounds, `nexo:friend_*` buttons, scaled heads, and Bedrock forms), or `auto` (default: `nexo` when `packs.handler` is `nexo`, otherwise `vanilla`). Switch styles and run `/friend admin menus reset [vanilla|nexo]` to apply.
- **Web editor:** XaliMenu's web editor (0.10.0+) edits and saves these files while keeping their header comments.
- **Old files:** Earlier XaliFriends versions wrote `friends.conf`, `friends-requests.conf`, and `friend-profile.conf` into XaliMenu's own folder. Those files are no longer used (logged on startup). If an old config still has `gui.menu: friends`, switch it to `xalifriends:friends` and delete the old files.

These are ordinary XaliMenu files that you can customize freely. They use XaliMenu's paged **catalogs**, **conditions**, **actions**, and native `input` prompts (dialogs on Java 1.21.6+, anvils on older Java clients, and forms on Bedrock).

**Catalogs** (for `pages.catalog`):

| Catalog | Settings | Element values |
|---|---|---|
| `xalifriends:friends` | `filter`: `all` (default), `online`, `offline` or `favorites`. | `name`, `uuid`, `status`, `online`, `state`, `seen`, `last_seen` (just the last-seen date, or `Hidden`/`Never`), `server`, `jumpable`, `since`, `favorite`, `star` (`"★ "` for favorites, empty otherwise). Values are plain text (XaliMenu shows catalog values verbatim). |
| `xalifriends:requests` | `repeat`: 1 to 9 (default 1); repeats each request so a `pages.matrix` row can hold a head and multi-slot buttons. | `name`, `uuid`, `date`. |

**Conditions** (for `view` and `require` gates):

| Condition | Keys | Holds when |
|---|---|---|
| `xalifriends:setting` | `setting` (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server` or `alert`; shorthands accepted), `value` (`on`/`off`, or `everyone`/`friends`/`nobody` for `messages`). | The viewer's setting matches `value`. |
| `xalifriends:has-requests` | | The viewer has at least one pending friend request. |
| `xalifriends:selected` | `check`: `present`, `favorite`, `jumpable` or `online`. | The friend picked for `xalifriends:profile` satisfies `check`. |

**Actions** (each runs off-thread and then updates the menu according to `after`):

| Action | Keys |
|---|---|
| `xalifriends:add` | `player`: a name or UUID (`{input}` from an `input` prompt). |
| `xalifriends:accept`, `deny` | `player`: a UUID, a name or `all`. Placeholders and `{uuid}` are filled in. |
| `xalifriends:remove`, `jump` | `player` |
| `xalifriends:favorite` | `player`; optional `state` (`true`/`false`/`on`/`off`) to set explicitly instead of toggling. |
| `xalifriends:toggle` | `setting`: `invites`, `notifications`, `messages`, `lastseen`, `jump`, `server` or `alert` (shorthands accepted); optional `value` (`true`/`false`/`on`/`off` or `none`/`friends`/`all`). |
| `xalifriends:status` | `text`: the new status (empty clears it; `{input}` from an `input` prompt). |
| `xalifriends:clear-status` | |
| `xalifriends:select` | `player`: a friend's UUID or name (`{uuid}` from a catalog); also keeps `place` (1-based) for legacy menus. |
| `xalifriends:page` | `list`: `friends` or `requests`; `move`: `next` (the default), `previous` or `first` (for legacy menus). |

`after` says what happens once the work is done: `refresh` (the default; `close` for `jump`), `close`, `none` or
`open:<menu>`. `select` and `page` only set what the next draw shows, so they run at once. A wrong key makes XaliMenu
report the menu as broken. The actions need `xalifriends.friend`, like the commands. Legacy menus written by earlier
versions (using `%xfriends_friend_<n>_...%`, `xalifriends:page` or `/xfriend` player commands) keep working;
`gui.friends-per-page` and `gui.requests-per-page` apply only to those legacy placeholders.

**Completers** (for XaliMenu command arguments, e.g. `suggest = "@xalifriends:friends"`):

| Completer | Suggests |
|---|---|
| `xalifriends:friends` | The viewer's friends (online first). |
| `xalifriends:requests` | Players with a pending incoming request to the viewer (plus `all`). |
| `xalifriends:settings` | Setting keys (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`). |

**Activators** (menus that can open automatically on events):

| Activator | Fires when |
|---|---|
| `xalifriends:request` | A player receives a new friend request (optional `from` filter; exposes `{sender}`, `{sender_uuid}`, `{from}`, and `{from_uuid}` placeholders to the menu). |

```hocon
click.left.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
click.any.actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:xalifriends:friends" }]
```

#### Placeholders

`%xfriends_...%`, for the player the text is for. `name`, `friends`, `online`, `requests`, `status`, `status_raw` and
the `setting_` ones also work for a player who is not online here (another player's profile, a player on another server):
the first request reads them from the database in the background and answers with nothing until that is done, and after
that they come from memory, are read again when 30 seconds old while they keep being asked for, and are dropped when
nobody has asked for ten minutes. The ones about the menu (`page_`, `pages_`, `has_`, `friend_`, `request_` and
`selected_`) are empty for a player who has no menu open on this server.

| Placeholder | Meaning |
|---|---|
| `name` | The player's own name. |
| `friends`, `online`, `requests` | Counts. `status` is the player's own status (`words.no-status` when unset); `status_raw` is empty when unset. A status carries no colors or tags of its own, here and in `friend_<n>_status`: a player typed it. |
| `page_friends`, `pages_friends`, `page_requests`, `pages_requests` | The page a legacy menu is on, and how many there are. |
| `has_next_friends`, `has_previous_friends`, `has_next_requests`, `has_previous_requests` | `true` or `false` (for legacy menus). |
| `setting_invites`, `setting_notifications`, `setting_messages`, `setting_lastseen`, `setting_jump`, `setting_server`, `setting_alert` | A setting as a word (from `words` in the language file); shorthands (`invs`/`inv`, `notifs`/`notify`, `msgs`/`msg`, `alerts`) are also accepted. With `_state` appended (`setting_messages_state`): fixed machine values (`on`/`off`, and `everyone`/`friends`/`nobody` for `messages`). |
| `friend_<n>_<field>` | Place *n* (from 1) of the friends on the current page (legacy menus). Fields: `present`, `name`, `uuid`, `status`, `online`, `state`, `seen` (online, and on which server when that is known and shown), `last_seen` (just the last-seen date, or hidden/never), `server` (empty when unknown or hidden), `jumpable` (`true` when the viewer may jump to them now), `since`, `favorite`, `marker`, `star` (`favorite-marker` + space for favorites, empty otherwise). |
| `request_<n>_<field>` | The same for requests: `present`, `name`, `uuid`, `date`. |
| `selected_<field>` | The friend picked in the menu, with a friend's fields. |

A place with nobody in it answers with nothing (`present` with `false`).

### The resource pack

The glyphs that draw the menu backgrounds and the button icons are the packs of [resourcepack](resourcepack/README.md),
built as zips and not bundled in the plugin. The backgrounds are the
[`xfriends_` glyphs](resourcepack/README.md#glyphs). `packs` in `config.yml` has the plugin fetch them for the plugin that serves
the resource pack. Nothing is downloaded unless a handler is set.

**File** `config.yml`

```yaml
packs:
  handler: none       # none (the default), nexo or itemsadder
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install: [friends-gui]
```

On start (after Nexo or ItemsAdder has enabled) and on `/friend admin pack update`, the plugin downloads `<url>/friends-gui-<handler>.zip.sha256` (for example, `friends-gui-nexo.zip.sha256` or `friends-gui-itemsadder.zip.sha256`). If the checksum changed, it downloads `<url>/friends-gui-<handler>.zip`, checks the hash, and unpacks it into `plugins/Nexo` (for `nexo`) or `plugins/ItemsAdder` (for `itemsadder`) off the main thread. Bad filenames, checksum mismatches, non-`https://` URLs, and missing pack plugins are refused safely without changing existing files. Reload the pack plugin afterward (`/nexo reload` or `/iazip`).

> [!NOTE]
> The default `url` points to the public [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) releases, so servers can download packs without signing in. You can also host the zips yourself and point `url` at your own `https://` download folder.

## Behind Velocity

Install `xali-friends-<version>-velocity.jar` on the proxy and the Paper plugin on each server. They talk over the `xalifriends:main` plugin channel (a hidden message channel between Paper and Velocity). Every message carries a timestamp and an HMAC-SHA256 signature (a secret tamper-proof stamp) made with Velocity's forwarding secret, so forged or replayed messages older than a minute are dropped. Paper reads the secret from `config/paper-global.yml` (`proxies.velocity`), so Velocity modern forwarding must be on. Without a secret, or with `proxy.enabled: false`, each server works on its own. The proxy trusts backend servers to verify friendships.

- **Shared messages.** With `sync-messages: true` in Velocity's `plugins/xalifriends/config.yml` (the default) and
  `proxy.sync-messages: true` on Paper, Velocity owns the single master language file
  (`plugins/xalifriends/language/<language>.yml`). Velocity pushes it (gzipped and signed) to each Paper server when a
  player connects (debounced per server) and immediately on `/xalifriendsv reload` (permission `xalifriendsv.reload`).
  Paper applies updates live and caches the YAML in `plugins/XaliFriends/proxy-messages.yml` so restarts keep the
  synced messages before the first player joins, without ever overwriting the server's local `language/<lang>.yml`. Set
  `proxy.sync-messages: false` on a Paper server (or `sync-messages: false` on Velocity) to manage a server's language
  file locally instead.

- **Who is where.** The proxy tells a server where every player is when someone arrives on it, and tells all servers
  when a player comes onto the network, changes server or leaves. Friends are told once for the network ("Alice
  joined."), not for each server a player passes through, and the "n friends online" summary is for coming onto the
  network only.
- **Servers.** Lists and menus say which server an online friend is on (`Online on survival`), unless the friend turned
  `server` off. `proxy.server-names` renames servers for players.
- **Jump.** `/friend jump <friend>` asks the proxy to send the player to their friend's server. The server checks that
  they are friends, that the friend allows it (`jump` setting) and that `proxy.jump` is on. The proxy checks that the
  player is on the server that asked and refuses servers listed in `blocked-servers` unless the player holds
  `xalifriends.jump.bypass`. The friends menu has a jump button for those who can.
- **Across servers.** A request, an acceptance, a refusal or a removal reaches a player on another server at once and
  reloads their friends there, instead of waiting for the cache refresh.
- **Vanish.** With PremiumVanish on the proxy (and on the servers), a vanished friend is shown as offline, left out of
  the join and leave lines and refused by `/friend jump`, for every friend who may not see them: by PremiumVanish's
  layered levels (`pv.see.level<n>` at least the friend's `pv.use.level<n>`) when they are on, else `pv.see`. A friend who may
  see them still sees them online. On Paper, SuperVanish and PremiumVanish are hooked directly (including hide/show
  events) and other vanish plugins are followed through `vanished` metadata (`xalifriends.vanish.bypass` overrides
  metadata-only vanish). Friends-only private messages are not affected.

### Limits

- Without the proxy plugin, online status is from this server and, with XaliChat, from the proxy's player list. The
  friend's server is not known, and joining and leaving are announced to friends on the same server only.
- The menus do not use shift-click: in testing, a client's shift-clicks reached XaliMenu as a plain click, not as
  `shiftLeft`, so removing a friend asks for confirmation in a menu instead.

## Redis sync

Redis is an optional fast shared memory server. Set `redis.enable: true` in `config.yml` to share instant friend-cache updates and language files across servers through `util/redis` (`RedisConfig`, `RedisLink`, and `VersionedHash`, a version-checked Redis hash):

**File** `config.yml`

```yaml
redis:
  enable: true
  host: 127.0.0.1
  port: 6379
  username: "" # empty when Redis has no ACL users
  password: ""
  ssl: false
  prefix: xalifriends
```

- **Instant cache updates (`<prefix>:events`):** When a player adds, accepts, denies, removes, favorites, changes a setting, or updates their status, other connected Paper servers refresh that player's cached friends right away instead of waiting for `cache.refresh-seconds`.
- **Shared language files (`<prefix>:messages` / `<prefix>:messages:changed`):** Stored in a newest-save-wins `VersionedHash`. When Velocity pushes or reloads the master language file (or `/friend admin reload` runs), other servers pick it up when `proxy.sync-messages: true`.

## Webhooks

### Outgoing webhooks

`webhooks.outgoing` sends friend events (`request_sent`, `request_accepted`, `request_denied`, `friend_removed`, `favorite_toggled`, `setting_toggled`, `status_changed`, `friend_jumped`) to an external URL off the main thread. It uses a bounded background queue, backs off automatically on server errors, and pauses if the receiver asks it to slow down (HTTP 429 `Retry-After` cooldowns).

**File** `config.yml`

```yaml
webhooks:
  outgoing:
    enabled: true
    url: https://example.com/webhooks/friends
    allow-insecure-http: false
    format: json               # json or discord
    events: []                 # empty = all events
    timeout-seconds: 10
    max-retries: 3
    auth:
      type: hmac-sha256        # none, bearer, header, basic, hmac-sha256
      token: ""                # bearer or header token
      header-name: X-API-Key   # custom header name when type is header
      username: ""             # basic auth username
      password: ""             # basic auth password
      secret: change-me        # hmac-sha256 shared secret
```

Supported `auth.type` values:

| Type | Header(s) sent |
|---|---|
| `none` | None |
| `bearer` | `Authorization: Bearer <token>` |
| `header` | `<header-name>: <token>` (default `X-API-Key`) |
| `basic` | `Authorization: Basic <base64(username:password)>` |
| `hmac-sha256` | `X-XaliFriends-Timestamp: <epochMs>` and `X-XaliFriends-Signature: sha256=<hex(HMAC-SHA256(secret, "<timestamp>.<body>"))>` |

### Incoming webhooks

`webhooks.incoming` starts a small built-in HTTP server on `host:port` (defaults to `127.0.0.1:8193`). It checks credentials using timing-safe (constant-time) comparison so attackers cannot guess secrets by measuring response speed. Supported `auth` types are `bearer`, `header`, `basic`, and `hmac-sha256` (`none` is refused so an open server is never exposed).

For `hmac-sha256`, compute `HMAC-SHA256(secret, "<timestamp>.v1\n<METHOD>\n<rawPathAndQuery>\n<body>")` and send `X-XaliFriends-Timestamp` plus `X-XaliFriends-Signature: sha256=<hex>`. Signing this full string protects the method, query string, and body against tampering.

Example string to sign for a `GET` request (note the trailing newline for an empty body):

```text
1735689600000.v1
GET
/friends/profile?player=Steve

```

| Endpoint | Auth | Purpose |
|---|---|---|
| `GET /health` | No | Returns `{"ok":true,"status":"ok"}` for readiness probes. |
| `GET /friends/profile?player=<name\|uuid>` | Yes | Returns the player's profile, settings, and counts as JSON. |
| `POST /friends/action` | Yes | Runs a remote action (`{"action":"toggle"\|"status"\|"remove","actor":"...","target":"...","setting":"...","value":"..."}`). |

Example `curl` request (bearer auth):

```console
user $ curl -H "Authorization: Bearer my-secret-token" "http://127.0.0.1:8193/friends/profile?player=Steve"
```

## API and ConditionalEvents

Other plugins can compile against `net.xalitoria.friends:api` (Java and Bukkit types only, no Kotlin types in signatures)
and look up the runtime service via Bukkit's `ServicesManager`:

```java
XaliFriendsApi api = Bukkit.getServicesManager().load(XaliFriendsApi.class);
```

### Events

Every action fires an asynchronous, cancelable Bukkit event in `net.xalitoria.friends.event.*` before committing to the
database. All events extend `CancellableFriendEvent` with `getPlayer()`, `getActorUuid()`, `getActorName()`,
`isCancelled()`, `setCancelled(boolean)`, `getCancelReason()`, and `setCancelReason(String)`:

| Event | Extra Java getters (also usable in ConditionalEvents) |
|---|---|
| `FriendRequestSendEvent` | `getTargetUuid()`, `getTargetName()` |
| `FriendRequestAcceptEvent` | `getTargetUuid()`, `getTargetName()` |
| `FriendRequestDenyEvent` | `getTargetUuid()`, `getTargetName()` |
| `FriendRemoveEvent` | `getTargetUuid()`, `getTargetName()` |
| `FriendFavoriteToggleEvent` | `getTargetUuid()`, `getTargetName()`, `getFavorite()` |
| `FriendSettingToggleEvent` | `getSetting()`, `getOldValue()`, `getNewValue()` |
| `FriendStatusChangeEvent` | `getOldStatus()`, `getNewStatus()` |
| `FriendJumpEvent` | `getTargetUuid()`, `getTargetName()`, `getTargetServer()` |
| `FriendOnlineNotifyEvent` | `getFriendUuid()`, `getFriendName()`, `getJoined()` |

### ConditionalEvents examples

All 9 events expose standard Java getters for ConditionalEvents' `custom` event type:

```yaml
Events:
  block_friend_requests_in_pvp:
    type: custom
    custom_event_data:
      event: net.xalitoria.friends.event.FriendRequestSendEvent
      player_variable: getPlayer()
      variables_to_capture:
        - '%target%;getTargetName()'
    conditions:
      - '%player_world% == pvp_arena'
    actions:
      default:
        - 'cancel_event: true'
        - 'message: &cYou cannot send friend requests in the PvP arena!'

  celebrate_new_friendship:
    type: custom
    custom_event_data:
      event: net.xalitoria.friends.event.FriendRequestAcceptEvent
      player_variable: getPlayer()
      variables_to_capture:
        - '%friend%;getTargetName()'
    actions:
      default:
        - 'playsound: ENTITY_PLAYER_LEVELUP;1;1.2'
        - 'message: &aYou and %friend% are now friends! Total: %xfriends_friends%'
```

## The database

The plugin has its own compact tables (`xalifriends_player`, `_friend`, `_request` and `_meta`; `database.table-prefix`
changes the prefix), built for size and for lookups rather than to match the original FriendSystem's:

- UUIDs are 16 bytes, not 36 characters of text, in every table and index.
- A friendship is **one row** between the lower UUID and the higher, each side keeping its own favorite, instead of two
  rows that could be left half made or half removed. A player's friends are read from either side, each with an index.
- Times are milliseconds since the epoch, in UTC. The original kept them without a zone: UTC in SQLite, the server's zone
  in MySQL.
- Names have an indexed lowercase column, so finding a player by name is not a scan.
- A foreign key to `player` with `ON DELETE CASCADE` on both friendship sides and on requests.
- Left out: the original's `partyInvites`, since there are no parties. Its `jump` and `showServer` are kept (`jump`,
  `show_server`); a database made before they were added gains them, switched on.

### Moving the original's data in

On the first start that finds the original's `player`, `friend` and `request` tables, the data is copied into the new
tables and the original's tables are then **dropped**: the new ones replace the old storage, and there is no way back.

> [!WARNING]
> Back the database up before the first start (for SQLite, copy the file). That is the server owner's to do. The tables
> are dropped only once everything is copied, so a copy that fails leaves them where they were.

- Same database: the original's tables are looked for next to the new ones (`migration.legacy-prefix`, empty as the
  original had none; it must differ from `database.table-prefix`). For an original SQLite file of its own, set
  `migration.legacy-sqlite-file`. For MySQL times in a zone other than the server's, set `migration.legacy-time-zone`.
- Settings carry over as they were (a "nobody" for messages stays nobody). A friendship's two rows become one; if only
  one of its rows exists, it is carried as it is. Rows that cannot be carried (a UUID that is not one, a friend or
  requester with no `player` row, someone their own friend) are counted and skipped, and the log says how many.
- It is done once: with the original's tables gone, later starts find nothing to move. It is also recorded in
  `xalifriends_meta`. Several servers sharing a database may start together: the first takes a lock row and the others
  wait for it (a lock older than ten minutes is taken over). If it fails, the plugin disables itself with the error and
  the next start tries again (rows already copied are not copied twice).
- With `migration.legacy-sqlite-file`, the tables are dropped from that file, which stays behind empty.
- It runs while the plugin enables, so a very large database delays that start once. Set `migration.enabled: false` to
  skip it.

## Troubleshooting

### `/friend` prints only help

XaliMenu or PlaceholderAPI is missing, or the menu named by `gui.menu` has not been read yet. Install both, check that
`plugins/XaliFriends/menus/friends.conf` exists (`gui.write-menus`) and run `/xmenu reload`.

### Friends on other servers do not show up

The proxy plugin is missing or the forwarding secret could not be read. Check `proxies.velocity.enabled` and `secret` in
`config/paper-global.yml` and see [Behind Velocity](#behind-velocity). Without it, status comes from this server only.

### The plugin disables itself on start

The migration failed or the database cannot be reached. The log names the error. Nothing was dropped when a copy failed,
and the next start tries again.

### The pack download gives a 404

A `404` happens if `packs.url` points at a private repository, a misspelled URL, or a release missing the `.zip` and `.sha256` files. Use the public default URL (`https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download`), or check that your custom `https://` release folder contains both files.

## Development

Sources are under `friends/<submodule>/kotlin`, tests under `friends/<submodule>/test` (see the
[root README](../README.md#source-layout)).

### Source layout

| Where | Holds |
|---|---|
| `friends/api` (`net.xalitoria.friends`) | `XaliFriendsApi`, `FriendProfile`, and `event/FriendEvents.kt` (9 cancelable Bukkit events). Pure Java/Bukkit surface. |
| `friends/common` (`com.xalitoria.friends`) | `model/Settings.kt` (`SettingKey` with aliases, `MessagePrivacy`, `Settings`), `config/MessageConfig.kt`, and `protocol/` (`Message.kt`, `Protocol.kt`: channel name, encodings, gzipped locale sync, signing). No platform API; targets Java 17. |
| `friends/velocity` | `XaliFriends.kt`, `ProxyConfig.kt`, `ProxyMessages.kt`, `Vanish.kt`: tracks who is where, relays requests/answers/jumps, and pushes the master language file to Paper servers. |
| `friends/paper` `XaliFriends.kt`, `FriendsRuntime.kt` | The composition root (`XaliFriends`) and testable runtime contract (`FriendsRuntime`). |
| `api/FriendsApiImpl.kt` | Implementation of `XaliFriendsApi` registered with Bukkit's `ServicesManager`. |
| `command/FriendCommand.kt` | `/xalifriends` (and `/friends`, `/friend`, `/f`): player subcommands and permission-gated `admin` subcommands. |
| `service` | `FriendService` (what the commands and menu actions do, off the main thread, firing Bukkit events), `FriendCache` (`ticks` Flow refresh + `SharedFlow<CacheEvent>`), `Listings`, `Presentation` (vanish-aware dates/online/settings) and `MessageRule`. |
| `data/model` | `Models.kt` (`Profile`, `FriendEntry`, `RequestEntry`, `Snapshot`). |
| `data/db` | The tables, the repositories (`Pairing.kt`, single-transaction `loadSnapshot`, batched `loadSnapshots`, O(1) `hasRequest`/`areFriends`) and `legacy/`. |
| `external` | `MenuHook`, `FriendActions`, `FriendMenuExtensions` (XaliMenu actions, catalogs, conditions, completers, activator), `DefaultMenus` / `NexoMenus` / `VanillaMenus`, `ChatHook`, `StaffHook`, `VanishHook`, `ConditionalEventsHook`, and `FriendsExpansion`. |
| `proxy/ProxyLink.kt` | The server end of the proxy channel. |
| `redis/RedisSync.kt` | Optional `util/redis` pub/sub event bus and `VersionedHash` shared locales. |
| `webhook/WebhookSupport.kt` | Authenticated outgoing webhook dispatcher (`WebhookDispatcher`) and incoming HTTP server (`IncomingWebhookServer`). |
| `pack/PackInstaller.kt` | The resource pack installer for Nexo and ItemsAdder. |

### Testing

| Test | Covers |
|---|---|
| `friends/api` `AddonSurface` | Pure Java/Bukkit API surface: no Kotlin types in signatures, no `$DefaultImpls`, static `getHandlerList()` and `getPlayer()` on all 9 events. |
| `friends/common` `Protocol` | The proxy messages (including compressed locale sync and size guard) and their signing. |
| `friends/velocity` `ProxySyncTest` | Proxy config/language loading, `\|-` literal YAML defaults, no backslash wrapping, syntax validation, and path-traversal protection. |
| `friends/paper` `CommandAndServiceTest` | Every `/xalifriends` command, subcommand, alias, permission check, tab-completion, Bukkit event cancellation, vanish respect, batch snapshots, reactive `SharedFlow<CacheEvent>`, MiniMessage injection escaping, and `FriendsApiImpl`. |
| `friends/paper` `WebhookTest` | Outgoing auth schemes (`none`, `bearer`, `header`, `basic`, `hmac-sha256`), Discord embeds, 429 retry backoff, and incoming HTTP authentication/endpoints. |
| `friends/paper` `FriendRepository`, `MessageRule`, `SettingsTest`, `Upgrade` | Storage, the friends-only message rule, `SettingKey` aliases, `MessageConfig` literal block YAML & XaliChat-style color/click rendering, and columns added to older databases. |
| `friends/paper` `MenuActions`, `ShippedMenusTest` | Menu action `after` forms, key validation, shipped menu writing without overwriting admin edits, `.conf.bak` resets, and legacy file warnings. |
| `friends/paper` `Migration` | The import on SQLite: favorites on either side, one-sided friendships, rows that cannot be carried, time zones, doing it twice, a stopped lock, and the original's tables dropped only after a good copy. |
| `friends/paper` `MysqlMigration` | The same on MariaDB, plus the column types and the cascades. Runs only when `XALI_TEST_MYSQL` is set. |
| `friends/paper` `Messages` | The language file: values filled by name, plurals, the page footer, player text made harmless. |
| `friends/paper` `PackInstall` | The pack installer: checksum files, unpacking into the handler's folder, refused names and mismatches, and the downloader's redirects and size limit. |
| `friends/resourcepack` `Packs` | The packs, see the [pack README](resourcepack/README.md). |

```console
user $ docker run -d --rm --name xali-mariadb-test -p 3307:3306 -e MARIADB_ROOT_PASSWORD=pw mariadb:11
user $ XALI_TEST_MYSQL='jdbc:mariadb://127.0.0.1:3307/?user=root&password=pw' ./gradlew :friends:paper:test --rerun-tasks
```

The relay was tested with two Folia servers behind Velocity and mineflayer bots: arrivals, leaving, switching server,
jumping (allowed, refused, already there), and requests, acceptances, refusals and removals between servers.
With the real PremiumVanish and its layered levels, `chat/live/friends.js` checks the lists, the jump and the join and leave lines of a vanished friend, see
[XaliChat's live test](../chat/README.md#live-test-private-messages-across-servers).

**Adding a menu action**

1. Add the action to `external/FriendActions.kt` and register it in `MenuHook`. It does what the `/xfriend` command of the
   same name does, in the background, then draws again (`after`).
2. Check the viewer has `xalifriends.friend`, like the commands.
3. Use it in `DefaultMenus` if a written menu needs it, and add a case to `MenuActions`. Menus are written only when missing,
   so a changed default reaches existing servers only when the file is deleted.
4. Add a row to the table under [The menus](#the-menus).

**Adding a column or table**

1. Add it to the table object, and make an older database gain it: `Upgrade` tests a column added to an existing table.
2. Keep UUIDs as 16 bytes and times as epoch milliseconds in UTC, like the rest, see [The database](#the-database).

### The reference jars

`resources/friendsystem` (at the workspace root) holds the original plugin's jars, their decompiled sources and its resource packs. The folder is ignored
by git, so a fresh clone does not have it. The sources are the Spigot and Velocity jars decompiled with Vineflower,
trimmed to the plugin's own packages and its resources. To redo them:

```console
user $ vineflower resources/friendsystem/FriendSystem-Spigot-4.9.8.jar   resources/friendsystem/decompiled/paper
user $ vineflower resources/friendsystem/FriendSystem-Velocity-4.9.8.jar resources/friendsystem/decompiled/velocity
```

Where the original keeps things: friendships, requests and parties in `friendsystemvelocity/mysql`, the proxy-side
commands in `commands`, the GUIs (`gui`, `config/GuiConfig`) in the Spigot jar, and the public API and events in
`friendsystemvelocity/api`.

## See also

- [Public API Wiki](wiki/Public-API.md) — `XaliFriendsApi` and async event examples
- [XaliChat](../chat/README.md) — the gate API that limits private messages to friends
- [XaliMenu](../menu/README.md) — the menus and their addon API
- [Friend GUI packs](resourcepack/README.md) — the resource packs
- [Gradle plugin](../xali-gradle/README.md) — descriptors and library loading
- [Root README](../README.md) — the workspace

## External resources

- [PlaceholderAPI](https://wiki.placeholderapi.com/) — the placeholders

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`LICENSE`](LICENSE). The `api` module is licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`api/LICENSE`](api/LICENSE).
