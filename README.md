# XaliFriends

**XaliFriends** is a friend system for Paper and Folia with an optional Velocity plugin. It replaces FriendSystem 4.9.8,
moves that plugin's data into its own tables and drops the old ones. Parties are not part of it.

It provides friend requests, favorites, a status line, per-player settings, a friend menu (with
[XaliMenu](../menu/README.md)) and private messages that can be limited to friends (with
[XaliChat](../chat/README.md)). Behind Velocity, with the proxy plugin, it also tells friends on other servers that
someone came or went, shows which server a friend is on, lets a player jump to a friend and passes requests and answers
on to players on other servers (see [Behind Velocity](#behind-velocity)).

## Contents

- [Installation](#installation): [Requirements](#requirements), [Modules](#modules),
  [Building and installing](#building-and-installing), [Removal](#removal)
- [Configuration](#configuration): [Files](#files), [config.yml](#configyml)
- [Usage](#usage): [Commands](#commands), [Friends-only messages](#friends-only-messages), [The menus](#the-menus),
  [The resource pack](#the-resource-pack)
- [Behind Velocity](#behind-velocity)
- [The database](#the-database)
- [Troubleshooting](#troubleshooting)
- [Development](#development)
- [See also](#see-also)

## Installation

### Requirements

| Plugin | Needed | Purpose |
|---|---|---|
| XaliMenu | No | The friend menus. Without it, `/friend` prints its help. |
| PlaceholderAPI | No | The `%xfriends_...%` placeholders the menus are drawn from. |
| XaliChat | No | Friends-only private messages, see [Friends-only messages](#friends-only-messages). |
| [XaliStaff](../staff/README.md) | No | Declares the `friends` channel and routes join/leave and friend-request notifications to it for players with the mod. |
| Nexo, ItemsAdder | No | Receive the [resource pack](#the-resource-pack). Loaded before XaliFriends. |

Without any of these the friend commands work.

### Modules

| Module | Description |
|---|---|
| `friends/paper` | The Paper plugin, `xali-friends-<version>-paper.jar`: commands, storage (Exposed over SQLite or MariaDB/MySQL), the cache, the placeholders, the pack installer and the hooks into XaliMenu and XaliChat. |
| `friends/velocity` | The Velocity plugin, `xali-friends-<version>-velocity.jar`. Tells every server who is where, moves a player to a friend's server and passes a request, an answer or a removal on to the server the other player is on. |
| `friends/common` | What both share: the channel name, the message encodings and the signing. No platform API; targets Java 17. |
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
| `plugins/XaliFriends/language/<language>.yml` | Every message, written with the defaults on the first start. |
| `plugins/XaliFriends/packs/` | Marker of the installed resource pack. |
| `plugins/XaliFriends/menus/*.conf` | The [menus](#the-menus), written when missing and never changed after. |

A YAML file the plugin writes (the configuration, the language) is written with its defaults when it is missing and
**never rewritten after**, so your comments and layout stay. A setting or message that a later version adds takes its default
until you add it yourself; to get a fresh file with everything in it, rename yours and reload.

`/friend admin reload` (or `/xalifriends admin reload`) reads the configuration and the messages again.

### config.yml

| Key | Default | Meaning |
|---|---|---|
| `debug` | `false` | Verbose logging. |
| `language`, `date-format` | `en-us`, `yyyy-MM-dd HH:mm:ss` | Language file, and how dates such as "friends since" and "last seen" are shown. |
| `friends.limit` | off | A limit per group. A player gets the highest limit among the groups they hold the permission `xalifriends.group.<group>` for, and always the default group's. `enabled`, `default-group` and `groups` (group to limit) set it. |
| `friends.request-expiry` | `0` | Minutes a request stays open; `0` keeps it until it is answered. |
| `friends.per-page` | `5` | Lines per page of `/friend list` and `/friend requests`. |
| `defaults` | all on, messages from friends only | What a new player starts with: `friend-requests`, `notifications`, `private-messages` (`ENABLED`, `FRIENDS_ONLY` or `DISABLED`), `show-last-seen`, `jump`, `show-server`. |
| `notifications` | `1`, `1` | `online-friends-minimum` and `requests-minimum`: how many friends online, or requests waiting, a joining player needs before being told. |
| `gui` | on | `enabled`, `menu` (the main menu: an id or the name of a menu of your own), `style` (`auto`, `vanilla` or `nexo`), `write-menus`, and legacy `friends-per-page` / `requests-per-page`, see [The menus](#the-menus). |
| `packs` | none | The [resource pack](#the-resource-pack) installer. |
| `cache.refresh-seconds` | `30` | How often each online player's friends are read again. |
| `database` | SQLite | `type` (`sqlite`, `mysql` or `mariadb`), `table-prefix` and the connection settings. `mariadb` uses MariaDB's driver and `mysql` MySQL's; the MySQL driver cannot read MariaDB 11's metadata. |
| `proxy` | on | `enabled`, `jump` and `server-names` (how a server is called to players), see [Behind Velocity](#behind-velocity). |
| `migration` | on | The one-time import, see [Moving the original's data in](#moving-the-originals-data-in). |

## Usage

### Commands

`/xalifriends` is registered with aliases `/friends`, `/xfriends`, `/friend`, `/xfriend` and `/f` (all identical).

| Command | Description |
|---|---|
| `/friend` | Open the friend menu (the help, when there is no menu or from console). |
| `/friend add <player>` | Ask a player to be friends. They need friend requests switched on. |
| `/friend accept <player\|all>`, `deny <player\|all>` | Answer a request. |
| `/friend remove <player>`, `favorite <player>` | End a friendship; flip a favorite (favorites are listed first). |
| `/friend list [page]`, `requests [page]` | The friends, and the requests waiting. |
| `/friend status <text>`, `removestatus` | Say what the player is up to (64 characters). |
| `/friend jump <friend>` | Go to the server a friend is on (behind Velocity). |
| `/friend toggle <invites\|notifies\|msgs\|lastseen\|jump\|server>` | Change a setting. |
| `/friend admin reload` | Reload the config and messages. Permission `xalifriends.reload`. |
| `/friend admin menus reset [auto\|vanilla\|nexo] [menu]` | Put the shipped menus, or one (`reset profile`, `reset nexo profile`), back into `plugins/XaliFriends/menus`, keeping each file it replaces as `<name>.conf.bak`, and have XaliMenu read them. Permission `xalifriends.reload`. |
| `/friend admin pack update` | Install the menu resource pack into Nexo or ItemsAdder again, see [The resource pack](#the-resource-pack). Permission `xalifriends.pack`. |

Everyone may use the friend commands (`xalifriends.friend`, default on; `xalifriends.jump`, default on, for `jump`). A
player is named by name or UUID and found by the last name they were seen under, so a request can go to someone who is
offline.

### Friends-only messages

With XaliChat, `msgs` decides who may send a player private messages: **no one**, **friends only** (the default) or **everyone**.
`/xfriend toggle msgs` or the settings menu cycles through all three. XaliChat asks this plugin through its `PrivateMessageGate`, for messages from the same
server and from other servers. The sender is told the player is not accepting messages from them. Staff with
`xalichat.bypass.message.ignore` are not stopped. See
[XaliChat](../chat/README.md#working-with-other-plugins).

Each online player's friends and settings are kept in memory (loaded before they join, redone after every change made on
the server and every `cache.refresh-seconds`), because a message cannot wait for a query. A change made on another
server, such as a friend removing the player, reaches the cache at the next refresh. If a player's data did not load,
messages to them are let through rather than blocked.

### The menus

With XaliMenu and PlaceholderAPI, the default friend menus are kept in `plugins/XaliFriends/menus`, which XaliMenu reads as the [namespace](../menu/README.md#namespaces) `xalifriends`:
`xalifriends:friends`, `requests`, `profile`, `remove` (confirms a removal), `settings-1` and, in the
`nexo` style, `settings-2` (the second settings page matching the resource pack). `/friend` opens the first (`gui.menu`). A menu is written only when its file is missing (`gui.write-menus`): **a file that is there is yours and is never changed**, so edit it and run `/xmenu reload`. An update of the plugin therefore does not change a menu you already have; `/friend admin menus reset` puts the shipped version back, keeping your file beside it as `<name>.conf.bak` (one backup per menu, replaced by the next reset or by a save in the web editor), and has XaliMenu read it. XaliMenu's web editor (0.10.0 or newer) edits and saves them too, keeping the comment at the head of each file. This needs XaliMenu 0.8.0 or newer. An earlier XaliFriends wrote `friends.conf`, `friends-requests.conf`, `friend-profile.conf` and the others into XaliMenu's folder: they are no longer used and the log says so at the start; an old config with `gui.menu: friends` still opens that file until you set `xalifriends:friends` and delete it.
`gui.style` picks the written look: `vanilla` (plain items), `nexo` (the friend GUI pack's backgrounds, `nexo:friend_*`
buttons and scaled heads, with clean `bedrock` titles/forms) or `auto` (the default: `nexo` when `packs.handler` is
`nexo`, otherwise `vanilla`). After switching styles, run `/friend admin menus reset [vanilla|nexo]` to rewrite the menus in the new one.

They are ordinary XaliMenu files: edit them directly. They use XaliMenu's paged
**catalogs**, **conditions**, **actions** and native `input` prompts (for adding a friend and editing status, using
dialogs on Java 1.21.6+, anvils on older Java clients and forms on Bedrock).

**Catalogs** (for `pages.catalog`):

| Catalog | Settings | Element values |
|---|---|---|
| `xalifriends:friends` | `filter`: `all` (default), `online`, `offline` or `favorites`. | `name`, `uuid`, `status`, `online`, `state`, `seen`, `last_seen` (just the last-seen date, or `Hidden`/`Never`), `server`, `jumpable`, `since`, `favorite`, `star` (`"★ "` for favorites, empty otherwise). Values are plain text (XaliMenu shows catalog values verbatim). |
| `xalifriends:requests` | `repeat`: 1 to 9 (default 1); repeats each request so a `pages.matrix` row can hold a head and multi-slot buttons. | `name`, `uuid`, `date`. |

**Conditions** (for `view` and `require` gates):

| Condition | Keys | Holds when |
|---|---|---|
| `xalifriends:setting` | `setting` (`invites`, `notifies`, `msgs`, `lastseen`, `jump` or `server`), `value` (`on`/`off`, or `everyone`/`friends`/`nobody` for `msgs`). | The viewer's setting matches `value`. |
| `xalifriends:has-requests` | | The viewer has at least one pending friend request. |
| `xalifriends:selected` | `check`: `present`, `favorite`, `jumpable` or `online`. | The friend picked for `xalifriends:profile` satisfies `check`. |

**Actions** (each runs off-thread and then updates the menu according to `after`):

| Action | Keys |
|---|---|
| `xalifriends:add` | `player`: a name or UUID (`{input}` from an `input` prompt). |
| `xalifriends:accept`, `deny` | `player`: a UUID, a name or `all`. Placeholders and `{uuid}` are filled in. |
| `xalifriends:remove`, `favorite`, `jump` | `player` |
| `xalifriends:toggle` | `setting`: `invites`, `notifies`, `msgs`, `lastseen`, `jump` or `server`. |
| `xalifriends:status` | `text`: the new status (empty clears it; `{input}` from an `input` prompt). |
| `xalifriends:clear-status` | |
| `xalifriends:select` | `player`: a friend's UUID or name (`{uuid}` from a catalog); also keeps `place` (1-based) for legacy menus. |
| `xalifriends:page` | `list`: `friends` or `requests`; `move`: `next` (the default), `previous` or `first` (for legacy menus). |

`after` says what happens once the work is done: `refresh` (the default; `close` for `jump`), `close`, `none` or
`open:<menu>`. `select` and `page` only set what the next draw shows, so they run at once. A wrong key makes XaliMenu
report the menu as broken. The actions need `xalifriends.friend`, like the commands. Legacy menus written by earlier
versions (using `%xfriends_friend_<n>_...%`, `xalifriends:page` or `/xfriend` player commands) keep working;
`gui.friends-per-page` and `gui.requests-per-page` apply only to those legacy placeholders.

```hocon
click.left.actions = [{ type = "xalifriends:accept", player = "{uuid}" }]
click.any.actions = [{ type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:friends" }]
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
| `friends`, `online`, `requests` | Counts. `status` is the player's own status (`words.no-status` when unset); `status_raw` is empty when unset. |
| `page_friends`, `pages_friends`, `page_requests`, `pages_requests` | The page a legacy menu is on, and how many there are. |
| `has_next_friends`, `has_previous_friends`, `has_next_requests`, `has_previous_requests` | `true` or `false` (for legacy menus). |
| `setting_invites`, `setting_notifies`, `setting_msgs`, `setting_lastseen`, `setting_jump`, `setting_server` | A setting as a word (from `words` in the language file). With `_state` appended (`setting_msgs_state`): fixed machine values (`on`/`off`, and `everyone`/`friends`/`nobody` for `msgs`). |
| `friend_<n>_<field>` | Place *n* (from 1) of the friends on the current page (legacy menus). Fields: `present`, `name`, `uuid`, `status`, `online`, `state`, `seen` (online, and on which server when that is known and shown), `last_seen` (just the last-seen date, or hidden/never), `server` (empty when unknown or hidden), `jumpable` (`true` when the viewer may jump to them now), `since`, `favorite`, `marker`, `star` (`favorite-marker` + space for favorites, empty otherwise). |
| `request_<n>_<field>` | The same for requests: `present`, `name`, `uuid`, `date`. |
| `selected_<field>` | The friend picked in the menu, with a friend's fields. |

A place with nobody in it answers with nothing (`present` with `false`).

### The resource pack

The glyphs that draw the menu backgrounds and the button icons are the packs of [resourcepack](resourcepack/README.md),
built as zips and not bundled in the plugin. `packs` in `config.yml` has the plugin fetch them for the plugin that serves
the resource pack. Nothing is downloaded unless a handler is set.

**File** `config.yml`

```yaml
packs:
  handler: none       # none (the default), nexo or itemsadder
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install: [friends-gui]
```

On start (after Nexo or ItemsAdder has enabled) and on `/friend admin pack update`, the plugin fetches
`<url>/friends-gui-nexo.zip.sha256` and, unless that is the checksum it installed last time,
`<url>/friends-gui-nexo.zip`. It verifies the zip and unpacks it into `plugins/Nexo` (`plugins/ItemsAdder` for
`itemsadder`), off the main thread. A name that would leave that folder, a zip that does not match its checksum, a `url`
that is not `https://` and a missing handler plugin are refused with a message. A failed download changes nothing.
Reload the handler afterwards (`/nexo reload`, `/iazip`).

> [!NOTE]
> The default `url` is the repository's release. The repository is private, so a server that is not logged in to it gets
> a 404. Point `url` at wherever the zips are published.

## Behind Velocity

Put `xali-friends-<version>-velocity.jar` on the proxy and the Paper plugin on each server. The two talk over the
`xalifriends:main` plugin channel, signed with Velocity's forwarding secret (the one XaliChat uses) and with the time each message
was made: a copy older than a minute is refused. The servers read it
from `config/paper-global.yml` (`proxies.velocity`), so modern forwarding has to be on. Without a secret, or with
`proxy.enabled: false`, each server works alone. The proxy plugin has no configuration of its own. It trusts the servers
to have checked that two players are friends.

- **Who is where.** The proxy tells a server where every player is when someone arrives on it, and tells all servers
  when a player comes onto the network, changes server or leaves. Friends are told once for the network ("Alice
  joined."), not for each server a player passes through, and the "n friends online" summary is for coming onto the
  network only.
- **Servers.** Lists and menus say which server an online friend is on (`Online on survival`), unless the friend turned
  `server` off. `proxy.server-names` renames servers for players.
- **Jump.** `/friend jump <friend>` asks the proxy to send the player to their friend's server. The server checks that
  they are friends, that the friend allows it (`jump` setting) and that `proxy.jump` is on. The proxy checks that the
  player is on the server that asked. The friends menu has a jump button for those who can.
- **Across servers.** A request, an acceptance, a refusal or a removal reaches a player on another server at once and
  reloads their friends there, instead of waiting for the cache refresh.
- **Vanish.** With PremiumVanish on the proxy (and on the servers), a vanished friend is shown as offline, left out of
  the join and leave lines and refused by `/friend jump`, for every friend who may not see them: by PremiumVanish's
  layered levels (`pv.see.level<n>` at least the friend's `pv.use.level<n>`) when they are on, else `pv.see`. A friend who may
  see them still sees them online. Another vanish plugin is followed through the `vanished` metadata the server reports.
  Friends-only private messages are not affected.

### Limits

- Without the proxy plugin, online status is from this server and, with XaliChat, from the proxy's player list. The
  friend's server is not known, and joining and leaving are announced to friends on the same server only.
- The menus do not use shift-click: in testing, a client's shift-clicks reached XaliMenu as a plain click, not as
  `shiftLeft`, so removing a friend asks for confirmation in a menu instead.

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

The default `packs.url` points at a private repository. Point it at where the zips are published.

## Development

Sources are under `friends/<submodule>/kotlin`, tests under `friends/<submodule>/test` (see the
[root README](../README.md#source-layout)).

### Source layout

| Where | Holds |
|---|---|
| `friends/common` (`com.xalitoria.friends.protocol`) | `Message.kt` and `Protocol.kt`: the channel name, the message encodings and the signing. No platform API; targets Java 17. |
| `friends/velocity` | `XaliFriends.kt`: tracks who is where and relays requests, answers and jumps. No configuration. |
| `friends/paper` `XaliFriends.kt` | The composition root: wires everything in `onEnable`. |
| `command/FriendCommand.kt` | `/xalifriends` (and `/friends`, `/friend`, `/f`): player subcommands and permission-gated `admin` subcommands. |
| `service` | `FriendService` (what the commands and menu actions do, off the main thread), `FriendCache` (each online player's friends and settings, in memory), `Listings` (the order and pages), `Presentation` (dates, who is online, words for a setting) and `MessageRule` (who a player takes private messages from; the gate XaliChat asks). |
| `data/db` | The tables, the repositories (`Pairing.kt` orders the two UUIDs of a friendship) and `legacy/`, the one-time import of the original's tables. |
| `external` | Everything that names another plugin: `MenuHook`, `FriendActions` and `FriendMenuExtensions` (XaliMenu's actions, catalogs and conditions), `DefaultMenus` (the vanilla and Nexo menu files), `ChatHook` (XaliChat's gate), `StaffHook` (XaliStaff `friends` channel) and `FriendsExpansion` (PlaceholderAPI). |
| `proxy/ProxyLink.kt` | The server end of the proxy channel. |
| `pack/PackInstaller.kt` | The resource pack installer for Nexo and ItemsAdder. |

### Testing

| Test | Covers |
|---|---|
| `friends/common` `Protocol` | The proxy messages and their signing. |
| `friends/paper` `FriendRepository`, `MessageRule`, `Upgrade` | Storage, the friends-only message rule and columns added to older databases. |
| `friends/paper` `MenuActions` | The menu actions' `after` forms, the keys checked when a menu is read, and the written menus clicking through registered actions. |
| `friends/paper` `Migration` | The import on SQLite: favorites on either side, one-sided friendships, rows that cannot be carried, time zones, doing it twice, a stopped lock, and the original's tables dropped only after a good copy. |
| `friends/paper` `MysqlMigration` | The same on MariaDB, plus the column types and the cascades. Runs only when `XALI_TEST_MYSQL` is set. |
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

`friends/ref` holds the original plugin's jars, their decompiled sources and its resource packs. The folder is ignored
by git, so a fresh clone does not have it. The sources are the Spigot and Velocity jars decompiled with Vineflower,
trimmed to the plugin's own packages and its resources. To redo them:

```console
user $ vineflower friends/ref/FriendSystem-Spigot-4.9.8.jar   friends/ref/decompiled/paper
user $ vineflower friends/ref/FriendSystem-Velocity-4.9.8.jar friends/ref/decompiled/velocity
```

Where the original keeps things: friendships, requests and parties in `friendsystemvelocity/mysql`, the proxy-side
commands in `commands`, the GUIs (`gui`, `config/GuiConfig`) in the Spigot jar, and the public API and events in
`friendsystemvelocity/api`.

## See also

- [XaliChat](../chat/README.md) — the gate API that limits private messages to friends
- [XaliMenu](../menu/README.md) — the menus and their addon API
- [Friend GUI packs](resourcepack/README.md) — the resource packs
- [Gradle plugin](../xali-gradle/README.md) — descriptors and library loading
- [Root README](../README.md) — the workspace

## External resources

- [PlaceholderAPI](https://wiki.placeholderapi.com/) — the placeholders
