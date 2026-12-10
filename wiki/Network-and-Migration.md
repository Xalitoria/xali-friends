# Network and Migration

XaliFriends links Paper and Folia servers behind Velocity with signed plugin messages and optional Redis sync, and automatically imports data from **FriendSystem 4.9.8**.

## Velocity Proxy Architecture

Install `xali-friends-<version>-velocity.jar` on Velocity and `xali-friends-<version>-paper.jar` on every Paper or Folia backend sharing the same MariaDB or MySQL database.

### Signed Plugin Messaging (`xalifriends:main`)

- Paper servers read and write the database; Velocity tracks which server each player is on and relays live events between servers.
- Every message on `xalifriends:main` is signed with **HMAC-SHA256** using Velocity's modern forwarding secret and a timestamp.
- Messages older than 60 seconds, unsigned messages, wrong secrets, or client-spoofed messages are automatically dropped.
- Velocity reads the secret from `VELOCITY_FORWARDING_SECRET` or `forwarding-secret-file` in `velocity.toml`. Paper reads it from `proxies.velocity.secret` in `config/paper-global.yml` (see [Velocity Forwarding Secret](Installation#velocity-forwarding-secret)).
- Backend servers enforce friendships and permissions; Velocity verifies that the named player is actually connected to the sending server.

### Cross-Server Features

| Feature | How It Works |
|---|---|
| **Online status and server names** | Velocity keeps every server up to date on who is online and where. Friends see `Online on <server>` (using `proxy.server-names`) unless the player hides their `server` setting. |
| **Single join/leave alerts** | Friends see one join alert when you connect to the network and one leave alert when you disconnect — not every time you switch servers. |
| **Cross-server `/friend jump`** | Paper checks friendship, the friend's `jump` toggle, `proxy.jump`, and `xalifriends.jump`. Velocity then checks vanish and `blocked-servers` (bypassable with `xalifriends.jump.bypass`) before moving the player. |
| **Instant requests and removals** | Friend requests, accepts, denies, and removals reach the other player's server right away, refreshing caches, sending chat/XaliStaff alerts, and triggering `xalifriends:request` menus. |
| **Friends-only private messages** | With [XaliChat](https://wiki.xalitoria.com/xali-chat/), each server checks its friend cache before delivering a private message from any server. |
| **Cross-server vanish** | With **PremiumVanish** on Velocity, layered vanish levels (`pv.see.level<n>` >= `pv.use.level<n>`) apply to friends lists, join/leave alerts, and `/friend jump`. Local vanish toggles on Paper sync across the network too. |
| **Master language file** | With `sync-messages: true` on Velocity and `proxy.sync-messages: true` on Paper, Velocity sends its `language/<lang>.yml` to every backend that has at least 1 connected player (debounced by `5` seconds per server on join, and on `/xalifriendsv reload`). Compressed files over `31,936` bytes are rejected. |

**File:** `plugins/xalifriends/config.yml` *(Velocity proxy)*
```yaml
# Share Velocity's language file with every Paper server
sync-messages: true
language: en-us
# Servers that /friend jump refuses unless the player has xalifriends.jump.bypass
blocked-servers:
  - staff
  - lobby-dev
```

**What you see in-game when jumping to a friend on another server:**

```text
> /friend jump Alex
Jumping to Alex on Survival...
```

*(If Alex is on a server listed in `blocked-servers` and you lack `xalifriends.jump.bypass`, XaliFriends replies: `Could not connect you to Alex's server.` The message `Jumping to friends is not available on this server.` is only sent locally on Paper when `proxy.jump: false` or the proxy link is inactive.)*

> [!NOTE]
> Without the Velocity plugin (or when `proxy.enabled: false`), Paper only sees local players (plus XaliChat's network player list if installed). Server names, cross-server join/leave alerts, and `/friend jump` need the Velocity jar.

## Optional Redis Sync

Turn on `redis.enable: true` in `plugins/XaliFriends/config.yml` (see [Redis Sync](Configuration#redis-sync-redis)) to keep caches and language files in sync even when a server has no online players:

**File:** `plugins/XaliFriends/config.yml`
```yaml
redis:
  enable: true
  host: 127.0.0.1
  port: 6379
  password: "strong-redis-password"
  prefix: "xalifriends"
```

- **Instant cache refresh (`<prefix>:events`)** — Any add, accept, deny, remove, favorite, setting toggle, or status update notifies other servers right away instead of waiting for `cache.refresh-seconds`. When Velocity is running too, Velocity handles alerts so players never get duplicate messages.
- **Shared language files (`<prefix>:messages`)** — Published by Paper on startup or reload (not by Velocity) using key `<prefix>:messages` and channel `<prefix>:messages:changed`. Syncs the newest saved language file across servers that share the same `language` and have `proxy.sync-messages: true`.

## Migrating from FriendSystem

XaliFriends automatically migrates **FriendSystem 4.9.8** data once on startup (when **all three** legacy tables — `player`, `friend`, and `request` — exist).

### What Changes During Migration

XaliFriends copies your old data into four clean prefixed tables (`<prefix>player`, `<prefix>friend`, `<prefix>request`, `<prefix>meta`):

- **Compact storage and faster lookups:** Stores UUIDs compactly, indexes offline usernames for fast lookups, and keeps one clean row per friendship with independent favorite stars for both players.
- **UTC timestamps:** Converts all dates and timestamps cleanly to UTC.
- **Automatic cleanup:** Keeps related friendship and request rows consistent automatically when records are deleted.
- **Legacy field mapping:** Reads `isFavourite` (British spelling) and carries over `invites`, `notifies`, `msgs` (`0`/`1`/`2`), `jump`, `showLastSeen`, `showServer`, `lastSeen`, and `status`. Drops `partyInvites` because XaliFriends has no party system.

### Step-by-Step Migration

> [!WARNING]
> **Back up your database before starting XaliFriends.** Once copying succeeds, XaliFriends **drops the legacy `player`, `friend`, and `request` tables** (including when importing from a separate `legacy-sqlite-file`). If an error happens partway through, nothing is dropped and XaliFriends disables itself safely.

1. Stop your server(s) and remove the old FriendSystem jar(s) from Paper and Velocity.
2. Back up your database:

   ```bash
   mysqldump -u root -p friends > friends-backup.sql
   ```

   *(For SQLite, copy your old `.db` file to a safe backup folder.)*

3. Install XaliFriends and configure `database` and `migration` in `plugins/XaliFriends/config.yml` (set `migration.enabled: false` if you want to skip migration):

### MariaDB / MySQL

Use this when the legacy tables live in the same MariaDB or MySQL database (`migration.legacy-prefix` must differ from `database.table-prefix`):

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  type: mariadb
  table-prefix: xalifriends_
  mysql:
    host: 127.0.0.1
    port: 3306
    database: friends
    username: xalifriends
    password: "strong-password"

migration:
  enabled: true
  legacy-prefix: ""
  # Set only if legacy MySQL dates used a different time zone than your server
  legacy-time-zone: "Europe/Berlin"
  batch-size: 1000
```

### SQLite

Copy your old FriendSystem SQLite file into `plugins/XaliFriends/` (or use an absolute path). `migration.legacy-prefix` must still differ from `database.table-prefix`, even for a separate SQLite file. SQLite timestamps are always treated as UTC, and the legacy tables are dropped from that file once migration finishes:

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  type: sqlite
  table-prefix: xalifriends_
  sqlite:
    filename: xalifriends.db

migration:
  enabled: true
  legacy-prefix: ""
  legacy-sqlite-file: "friendsystem.db"
  batch-size: 1000
```

### Starting Up and Verifying Migration

Start your server(s). Migration runs automatically during startup and is safe across multi-server setups:

- **Multi-server lock:** If several servers sharing MariaDB or MySQL boot at once, the first server runs the migration while the others wait cleanly. Stale locks older than 10 minutes are cleared automatically if a server crashed mid-import.
- **Bad rows handled safely:** Broken UUIDs, self-friendships, and rows referencing missing players are skipped and counted in the startup log. One-sided legacy friendships are still imported cleanly.
- **One-time completion:** Migration only triggers when all three legacy tables (`player`, `friend`, and `request`) exist. Once copying succeeds, those tables are dropped (including from `legacy-sqlite-file`) and XaliFriends records completion so future restarts skip migration.
- **Check the startup log** and run `/friend list` in-game to confirm everything came through:

```text
Migrated the original FriendSystem's data and dropped its tables: 1420 players, 3810 friendships, 94 requests; 3 rows skipped
```
