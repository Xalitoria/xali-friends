# Network and Migration

XaliFriends supports multi-server Velocity networks with signed plugin messaging, optional Redis pub/sub synchronization, and one-time automatic database migration from **FriendSystem 4.9.8**.

## Velocity Proxy Architecture

Install `xali-friends-<version>-velocity.jar` on Velocity and `xali-friends-<version>-paper.jar` on each backend Paper/Folia server sharing the same MariaDB/MySQL database.

### Signed Plugin Messaging (`xalifriends:main`)

- Paper servers hold the database connection and friendships; Velocity tracks which player is on which server and relays network events.
- Every frame sent over the `xalifriends:main` plugin channel is sealed with **HMAC-SHA256** (`SignedFrames`, max 32,000 bytes) using Velocity's modern forwarding secret plus a UTC timestamp.
- Frames older than 60 seconds, unsigned frames, frames signed with a different secret, or messages injected by a client are dropped.
- Velocity reads the secret from `VELOCITY_FORWARDING_SECRET` or `forwarding-secret-file` in `velocity.toml`. Paper reads it from `proxies.velocity.secret` in `config/paper-global.yml` (see [Velocity Forwarding Secret](Installation#velocity-forwarding-secret)).
- Velocity trusts backend servers to verify friendship/permission checks and verifies that the actor named in a message is actually connected to the originating server.

### Cross-Server Capabilities

- **Network-wide online status and server display** — When a backend server transitions from empty to having a player connected, Velocity sends a full chunked player-location snapshot (`Locations`). Active servers then track live deltas (`Joined`, `Moved`, `Left`). Friends see `Online on <server>` (formatted through `proxy.server-names`), unless the friend disabled their `server` setting.
- **Single network-wide join/leave notifications** — Friends receive one join alert when a player enters the network and one leave alert when they disconnect — not on every server switch. The "online friends" join summary also fires once per network login.
- **Cross-server friend jumping (`/friend jump <friend>`)** — Backend servers validate friendship, the friend's `jump` setting, `proxy.jump`, and `xalifriends.jump`, then ask Velocity to transfer the player. Velocity re-checks vanish visibility and connects the player to the friend's server, reporting `OFFLINE`, `SAME_SERVER`, `SENT`, or `UNAVAILABLE`.
- **Instant cross-server requests, answers, and removals** — Friend requests, acceptances, denials, and removals relay immediately to the target's current server, triggering an immediate cache reload, chat/XaliStaff notification, and (for requests) the `xalifriends:request` XaliMenu activator.
- **Friends-only private messages across servers** — With XaliChat installed, each online player's friend cache is checked locally before delivering private messages from the same or another server.
- **Vanish awareness across servers** — When **PremiumVanish** is installed on Velocity, Velocity checks PremiumVanish's layered visibility (`pv.see.level<n>` ≥ `pv.use.level<n>`, or `pv.see`) to hide vanished staff from friends lists, join/leave notices, and `/friend jump`. Paper servers also report local SuperVanish/PremiumVanish hide/show events to Velocity (`Vanished`), respecting `xalifriends.vanish.bypass` and `pv.see`.
- **Master network language file (`sync-messages`)** — With `sync-messages: true` on Velocity (`plugins/xalifriends/config.yml`) and `proxy.sync-messages: true` on Paper, Velocity owns a single master language file (`plugins/xalifriends/language/<language>.yml`). Velocity pushes it (gzipped and signed) when players join a server (debounced per server every 5 seconds) and immediately on `/xalifriendsv reload`. Paper applies updates live and caches the YAML in `plugins/XaliFriends/proxy-messages.yml` across restarts without touching local `language/<lang>.yml`.

> [!NOTE]
> Without the Velocity plugin (or with `proxy.enabled: false`), Paper tracks local online status only (plus XaliChat's `NetworkPlayers` list if XaliChat is installed). Server names, cross-server join/leave alerts, and `/friend jump` require the Velocity plugin.

## Optional Redis Sync

Enable `redis.enable: true` in `plugins/XaliFriends/config.yml` (see [Redis Sync](Configuration#redis-sync-redis)) to add Redis pub/sub and shared locale synchronization on top of your database:

- **Pub/sub cache invalidation (`<prefix>:events`)** — Every friend add, accept, deny, remove, favorite, setting toggle, or status update publishes a `RedisFriendEvent`. All other Paper servers reload affected online players' caches immediately instead of waiting for `cache.refresh-seconds`, even on networks without Velocity. When Velocity `ProxyLink` is also active, Velocity handles cross-server notifications so players never receive duplicates.
- **Newest-save-wins shared locales (`<prefix>:messages` / `<prefix>:messages:changed`)** — Uses `util/redis` `VersionedHash` so language edits propagate across servers automatically (including empty servers with no player carrier) when `proxy.sync-messages: true` and the configured `language` matches.

## Migrating from FriendSystem

XaliFriends includes an automatic, one-time migration from **FriendSystem 4.9.8** into XaliFriends' compact schema.

### Schema Differences

XaliFriends stores data in four prefixed tables (`<prefix>player`, `<prefix>friend`, `<prefix>request`, `<prefix>meta`):

- **Binary UUIDs:** 16-byte binary UUIDs instead of 36-character strings in every table and index.
- **Single-row friendships:** Each friendship is stored once (`low_uuid`, `high_uuid`) with independent favorite flags for both sides, eliminating half-created or half-deleted friendships.
- **UTC epoch timestamps:** All timestamps are stored as UTC milliseconds since the epoch.
- **Indexed lowercase names:** Player names include an indexed lowercase column for fast offline lookups.
- **Foreign keys with `ON DELETE CASCADE`:** Enforced on SQLite, MariaDB, and MySQL.
- **Legacy column mapping:** Reads FriendSystem's `isFavourite` column (British spelling), preserves `invites`, `notifies`, `msgs` (`0`/`1`/`2`), `jump`, `showLastSeen`, `showServer`, `lastSeen`, and `status`. Drops `partyInvites` because XaliFriends has no party system.

### Step-by-Step Migration

> [!WARNING]
> **Back up your database before starting XaliFriends.** Once all legacy rows are copied successfully, XaliFriends **drops the original `player`, `friend`, and `request` tables** so there is no rollback without a backup. If copying fails partway, nothing is dropped and the plugin disables itself safely.

1. **Stop** your server(s) and remove the old FriendSystem jar(s) from Paper and Velocity.
2. **Back up** your MariaDB/MySQL database (for example, `mysqldump`) or copy your legacy SQLite `.db` file.
3. **Install** XaliFriends jars and start once (or pre-create `plugins/XaliFriends/config.yml`) with your target `database` settings and `migration` flags:
   - **Same MariaDB/MySQL database:** Leave `migration.legacy-prefix: ""` (default) and ensure `database.table-prefix` differs (default `xalifriends_`). If your legacy MySQL `DATETIME` values were stored in a time zone different from the server JVM's zone, set `migration.legacy-time-zone` (for example, `Europe/Berlin`).
   - **Separate legacy SQLite file:** Copy the old SQLite file into `plugins/XaliFriends/` (or specify an absolute path) and set `migration.legacy-sqlite-file: "friendsystem.db"`. SQLite timestamps are always read as UTC.
   - **Batch size:** Adjust `migration.batch-size` (default `1000`) if migrating very large databases.
   - **Skip migration:** Set `migration.enabled: false` if you do not want to import legacy tables.
4. **Start** the server(s). Migration runs during plugin enable.

### Multi-Server Locking & Idempotency

- **Concurrent startups:** If multiple servers sharing a MariaDB/MySQL database start at the same time, the first server inserts a `running:<timestamp>` lock row into `xalifriends_meta` and performs the migration while the others wait. A stale lock older than 10 minutes is automatically taken over.
- **Skipped rows:** Corrupt rows (invalid UUIDs, self-friendships, or friendships/requests referencing missing `player` rows) are skipped and reported in the summary log.
- **One-sided legacy rows:** If a legacy friendship only had one of its two rows, it is still imported cleanly.
- **Drop & record:** After copying completes, legacy `player`, `friend`, and `request` tables are dropped (for `legacy-sqlite-file`, the tables are dropped inside that file, leaving an empty SQLite file behind). Completion and summary counts are recorded in `xalifriends_meta` (`done:<timestamp>` and `migration_report`).
- **Verification:** Check the startup log for `Migrated the original FriendSystem's data and dropped its tables: <N> players, <N> friendships, <N> requests; <N> rows skipped`, then verify `/friend list` and settings in game.
