# Network and Migration

XaliFriends connects Paper and Folia servers behind Velocity using signed plugin messages and optional Redis sync. It also imports old **FriendSystem 4.9.8** databases automatically.

## Velocity Proxy Architecture

Install `xali-friends-<version>-velocity.jar` on Velocity and `xali-friends-<version>-paper.jar` on every Paper or Folia server sharing the same MariaDB or MySQL database.

### Signed Plugin Messaging (`xalifriends:main`)

- Paper servers read and write the database. Velocity tracks which server each player is on and passes live updates between servers.
- Every message on `xalifriends:main` is signed with **HMAC-SHA256** using Velocity's modern forwarding secret and a timestamp.
- Unsigned messages, messages older than 60 seconds, wrong secrets, and fake packets sent by hacked clients are automatically dropped.
- Velocity reads the secret from `VELOCITY_FORWARDING_SECRET` or `forwarding-secret-file` in `velocity.toml`. Paper reads it from `proxies.velocity.secret` in `config/paper-global.yml` (see [Velocity Forwarding Secret](Installation#velocity-forwarding-secret)).
- Backend servers enforce friendships and permissions. Velocity checks that the named player is actually connected to the sending server.

### Cross-Server Features

| Feature | How It Works |
|---|---|
| **Online status and server names** | Velocity keeps every server updated on who is online and where. Friends see `Online on <server>` (using `proxy.server-names`) unless the player hides their `server` setting. |
| **Single join/leave alerts** | Friends see one join alert when you connect to the network and one leave alert when you leave — not every time you switch servers. |
| **Cross-server `/friend jump`** | Paper checks friendship, the friend's `jump` toggle, `proxy.jump`, and `xalifriends.jump`. Velocity then checks vanish and `blocked-servers` (bypassable with `xalifriends.jump.bypass`) before moving the player. |
| **Instant requests and removals** | Friend requests, accepts, denies, and removals reach the other player's server right away, refreshing caches, sending chat/XaliStaff alerts, and opening `xalifriends:request` popups. |
| **Friends-only private messages** | With [XaliChat](https://wiki.xalitoria.com/xali-chat/), each server checks its friend cache before delivering a private message from any server. |
| **Cross-server vanish** | With **PremiumVanish** installed on both Velocity and Paper, staff only see vanished players at or below their own vanish level (`pv.see.level<n>` vs `pv.use.level<n>`) in friends lists, join/leave alerts, and `/friend jump`. Local vanish toggles on Paper sync across the network too. |
| **Master language file** | With `sync-messages: true` on Velocity and `proxy.sync-messages: true` on Paper, Velocity sends its `language/<lang>.yml` to every backend with at least 1 online player. Keep the file under about `31 KB` once compressed (`31,936` bytes max). Sync updates wait `5` seconds before sending so rapid joins or edits are grouped together. |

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
> When the proxy link is inactive, Paper only sees local players (plus XaliChat's network player list if XaliChat is installed). If you intentionally run without the Velocity jar, set `proxy.enabled: false` in `plugins/XaliFriends/config.yml`. Server names, cross-server join/leave alerts, and `/friend jump` require the Velocity jar.

## Optional Redis Sync

Turn on `redis.enable: true` in `plugins/XaliFriends/config.yml` (see [Redis Sync](Configuration#redis-sync-redis)) to keep caches and language files in sync even when a server has no online players:

**File:** `plugins/XaliFriends/config.yml`
```yaml
redis:
  enable: true
  host: 10.0.0.10
  port: 6379
  password: "strong-redis-password"
  prefix: "xalifriends"
```

- **Instant cache refresh (`<prefix>:events`)** — Any add, accept, deny, remove, favorite, toggle, or status update notifies other servers right away instead of waiting for `cache.refresh-seconds`. When Velocity is running too, Velocity handles alerts so players never get duplicate messages.
- **Shared language files (`<prefix>:messages`)** — Published by Paper on startup or reload (not by Velocity) using key `<prefix>:messages` and channel `<prefix>:messages:changed`. Syncs the newest saved language file across servers using the same `language` with `proxy.sync-messages: true`.

## Migrating from FriendSystem

XaliFriends automatically imports **FriendSystem 4.9.8** data once on startup whenever **all three** legacy tables (`player`, `friend`, and `request`) exist.

### What Changes During Migration

XaliFriends copies your old data into four prefixed tables (`<prefix>player`, `<prefix>friend`, `<prefix>request`, `<prefix>meta`):

- **Compact storage and faster lookups:** Stores UUIDs compactly, indexes offline usernames for fast lookups, and keeps one row per friendship with separate favorite stars for both players.
- **UTC timestamps:** Converts all dates and timestamps cleanly to UTC.
- **Automatic cleanup:** Keeps related friendship and request rows clean when records are deleted.
- **Legacy field mapping:** Reads `isFavourite` (British spelling) and carries over `invites`, `notifies`, `msgs` (`0`/`1`/`2`), `jump`, `showLastSeen`, `showServer`, `lastSeen`, and `status`. Drops `partyInvites` because XaliFriends has no party system.

### Step-by-Step Migration

> [!WARNING]
> **Always back up your database before starting XaliFriends.** Once copying succeeds, XaliFriends **drops the legacy `player`, `friend`, and `request` tables** (including when importing from a separate `legacy-sqlite-file`). If an error happens **while copying**, no old tables are dropped and XaliFriends disables itself safely. If an error happens **during final table cleanup**, some old tables may already be dropped — check your remaining tables and restore your backup if needed.

Follow these four steps in order:

1. **Stop your server(s)** and remove the old FriendSystem jar(s) from Paper and Velocity.
2. **Back up your database** before changing anything:

   ```bash
   mysqldump -u root -p friends > friends-backup.sql
   ```

   *(For SQLite, copy your old `.db` file to a safe backup folder.)*

3. **Install XaliFriends** and configure `database` and `migration` in `plugins/XaliFriends/config.yml` using the **MariaDB / MySQL** or **SQLite** section below (set `migration.enabled: false` if you want to skip migration).
4. **Start your server(s) and check the startup log** as described in [Starting Up and Verifying Migration](#starting-up-and-verifying-migration).

### MariaDB / MySQL

Use this when the legacy tables live in the same MariaDB or MySQL database (`migration.legacy-prefix` must differ from `database.table-prefix`):

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  type: mariadb
  table-prefix: xalifriends_
  remote:
    host: db.internal
    port: 3306
    database: friends
    username: xalifriends
    password: "replace-with-strong-password"

migration:
  enabled: true
  legacy-prefix: ""
  # Leave empty to use your server's default time zone (or set e.g. "Europe/Berlin" if legacy MySQL dates used another zone)
  legacy-time-zone: ""
  batch-size: 1000
```

### SQLite

Copy your old FriendSystem SQLite file into `plugins/XaliFriends/` (or pass an absolute path). `migration.legacy-prefix` must still differ from `database.table-prefix`. SQLite timestamps are always read as UTC, and the legacy tables are dropped from that file once migration finishes:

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

Start your server(s). Migration runs automatically during startup and works safely on multi-server networks:

- **Multi-server lock:** If several servers sharing MariaDB or MySQL boot at once, the first server runs the migration while the others wait cleanly. Stale locks older than 10 minutes are cleared automatically if a server crashed mid-import.
- **Bad rows handled safely:** Broken UUIDs, self-friendships, and rows referencing missing players are skipped and counted in the startup log. One-sided legacy friendships still import cleanly.
- **One-time completion:** Migration only runs when all three legacy tables (`player`, `friend`, and `request`) exist. Once copying succeeds, XaliFriends drops those old tables (including from `legacy-sqlite-file`) and records completion so future restarts skip migration.
- **Verify in-game:** Check the console log and run `/friend list` to confirm everything transferred cleanly:

```text
Migrated the original FriendSystem's data and dropped its tables: 1420 players, 3810 friendships, 94 requests; 3 rows skipped
```
