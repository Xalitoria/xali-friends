# Network and Migration

XaliFriends connects Paper/Folia servers behind Velocity using signed plugin messages and optional Redis pub/sub, and includes an automatic one-time migration from **FriendSystem 4.9.8**.

## Velocity Proxy Architecture

Install `xali-friends-<version>-velocity.jar` on Velocity and `xali-friends-<version>-paper.jar` on each Paper/Folia backend sharing the same MariaDB or MySQL database.

### Signed Plugin Messaging (`xalifriends:main`)

- Paper servers own database access and friendship data; Velocity tracks player locations and relays cross-server events.
- Every frame on `xalifriends:main` is signed with **HMAC-SHA256** (max 32,000 bytes) using Velocity's modern forwarding secret and a UTC timestamp.
- Frames older than 60 seconds, unsigned frames, mismatched secrets, or client-injected frames are dropped.
- Velocity reads the secret from `VELOCITY_FORWARDING_SECRET` or `forwarding-secret-file` in `velocity.toml`. Paper reads it from `proxies.velocity.secret` in `config/paper-global.yml` (see [Velocity Forwarding Secret](Installation#velocity-forwarding-secret)).
- Backend servers check friendship and permission rules; Velocity verifies that the named actor is connected to the sending server.

### Cross-Server Capabilities

- **Online status and server names** — When the first player joins an empty backend server, Velocity sends a chunked player-location snapshot (`Locations`), followed by live deltas (`Joined`, `Moved`, `Left`). Friends see `Online on <server>` (mapped via `proxy.server-names`) unless the friend disabled `server`.
- **Single join/leave alerts** — Friends receive one join alert when a player enters the network and one leave alert on full disconnect, not on server switches. The online-friends join summary also runs once per network login.
- **Cross-server jumping (`/friend jump <friend>`)** — Backend servers validate friendship, the friend's `jump` setting, `proxy.jump`, and `xalifriends.jump`, then request a transfer from Velocity. Velocity re-checks vanish visibility and returns `OFFLINE`, `SAME_SERVER`, `SENT`, or `UNAVAILABLE`.
- **Instant requests and removals** — Requests, acceptances, denials, and removals relay immediately to the target's server, triggering a cache refresh, chat/XaliStaff notification, and (for requests) the `xalifriends:request` activator.
- **Cross-server friends-only PMs** — With XaliChat installed, each server validates private messages against its local friend cache regardless of which server the sender is on.
- **Cross-server vanish** — With **PremiumVanish** installed on Velocity, Velocity evaluates layered permissions (`pv.see.level<n>` ≥ `pv.use.level<n>`, or `pv.see`) for lists, alerts, and `/friend jump`. Paper also reports local SuperVanish/PremiumVanish hide/show events to Velocity (`Vanished`), respecting `xalifriends.vanish.bypass` and `pv.see`.
- **Master language file (`sync-messages`)** — With `sync-messages: true` on Velocity (`plugins/xalifriends/config.yml`) and `proxy.sync-messages: true` on Paper, Velocity owns `plugins/xalifriends/language/<language>.yml`. Velocity pushes it (gzipped and signed) on player joins (debounced 5 seconds per server) and immediately on `/xalifriendsv reload`. Paper applies updates live and caches them in `plugins/XaliFriends/proxy-messages.yml` without modifying local `language/<lang>.yml`.

> [!NOTE]
> Without the Velocity plugin (or with `proxy.enabled: false`), Paper tracks local players only (plus XaliChat's `NetworkPlayers` list if installed). Server names, cross-server join/leave alerts, and `/friend jump` require the Velocity jar.

## Optional Redis Sync

Enable `redis.enable: true` in `plugins/XaliFriends/config.yml` (see [Redis Sync](Configuration#redis-sync-redis)) to add Redis synchronization:

- **Cache invalidation (`<prefix>:events`)** — Every add, accept, deny, remove, favorite, setting toggle, or status change publishes a `RedisFriendEvent`. Other Paper servers reload affected caches immediately instead of waiting for `cache.refresh-seconds`, even without Velocity. When Velocity is also active, Velocity handles notifications so players do not receive duplicates.
- **Shared language files (`<prefix>:messages` / `<prefix>:messages:changed`)** — Uses versioned Redis hashes (newest save wins) so locale edits sync across all servers, including empty ones, when `proxy.sync-messages: true` and `language` matches.

## Migrating from FriendSystem

XaliFriends performs an automatic, one-time migration from **FriendSystem 4.9.8** on startup.

### Schema Changes

XaliFriends creates four prefixed tables (`<prefix>player`, `<prefix>friend`, `<prefix>request`, `<prefix>meta`):

- **Binary UUIDs:** 16-byte binary UUIDs replace 36-character strings in all tables and indexes.
- **Single-row friendships:** Each friendship uses one row (`low_uuid`, `high_uuid`) with independent favorite flags for both sides.
- **UTC epoch timestamps:** All timestamps are stored as UTC milliseconds since the epoch.
- **Indexed lowercase names:** Offline username lookups use an indexed lowercase column.
- **Foreign keys:** `ON DELETE CASCADE` is enforced on SQLite, MariaDB, and MySQL.
- **Legacy field mapping:** Reads `isFavourite` (British spelling) and preserves `invites`, `notifies`, `msgs` (`0`/`1`/`2`), `jump`, `showLastSeen`, `showServer`, `lastSeen`, and `status`. Drops `partyInvites` because XaliFriends has no party system.

### Step-by-Step Migration

> [!WARNING]
> **Back up the database before starting XaliFriends.** Once copying succeeds, XaliFriends **drops the legacy `player`, `friend`, and `request` tables**. If copying fails partway, nothing is dropped and XaliFriends disables itself safely.

1. Stop the server(s) and remove the old FriendSystem jar(s) from Paper and Velocity.
2. Back up the database:
   ```console
   user $ mysqldump -u root -p friends > friends-backup.sql
   ```
   *(For SQLite, copy the legacy `.db` file to a safe backup location.)*
3. Install XaliFriends and configure `database` and `migration`:

   **Same MariaDB/MySQL database** (`migration.legacy-prefix` must differ from `database.table-prefix`):

   **FILE** `plugins/XaliFriends/config.yml`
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
     legacy-time-zone: "Europe/Berlin"   # Set only if legacy MySQL DATETIME values used a different zone than the server JVM
     batch-size: 1000
   ```

   **Separate legacy SQLite file** (copy the file into `plugins/XaliFriends/` or specify an absolute path; SQLite timestamps are read as UTC):

   **FILE** `plugins/XaliFriends/config.yml`
   ```yaml
   migration:
     enabled: true
     legacy-prefix: ""
     legacy-sqlite-file: "friendsystem.db"
     batch-size: 1000
   ```

   *(Set `migration.enabled: false` to skip migration.)*

4. Start the server(s). Migration runs during plugin enable.

### Multi-Server Locking and Idempotency

- **Concurrent startups:** When multiple servers sharing a MariaDB/MySQL database start together, the first server inserts `running:<timestamp>` into `xalifriends_meta` and migrates while others wait. Locks older than 10 minutes are taken over automatically.
- **Corrupt rows:** Invalid UUIDs, self-friendships, and rows pointing to missing `player` records are skipped and counted in the startup log.
- **One-sided friendships:** Legacy friendships missing one of their two rows are still imported cleanly.
- **Drop and record:** After copying completes, legacy `player`, `friend`, and `request` tables are dropped (inside the legacy file when using `legacy-sqlite-file`, leaving an empty `.db` file). Completion and counts are written to `xalifriends_meta` (`done:<timestamp>` and `migration_report`).
- **Verification:** Confirm the following line in the startup log and test `/friend list` in game:
  ```text
  Migrated the original FriendSystem's data and dropped its tables: <N> players, <N> friendships, <N> requests; <N> rows skipped
  ```
