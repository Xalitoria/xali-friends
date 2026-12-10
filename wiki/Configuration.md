# Configuration

XaliFriends stores configuration and language files in YAML. Default files are written only when missing and are never overwritten while valid, preserving comments and formatting.

> [!NOTE]
> If a YAML file fails to parse or does not match the current schema on startup (on Paper or Velocity), XaliFriends moves it to `<file>.bak` (or `<file>.bak.<n>` to preserve earlier backups), writes fresh defaults, and logs a warning. During `/friend admin reload` or `/xalifriendsv reload`, parse errors keep the active configuration unchanged.

## Example Configurations

### Single Paper Server (Friend Limits and Nexo GUI)

SQLite storage, rank-based friend limits, 7-day request expiration, and the Nexo GUI resource pack:

**File:** `plugins/XaliFriends/config.yml`
```yaml
debug: false
language: en-us
date-format: "yyyy-MM-dd HH:mm:ss"

friends:
  limit:
    enabled: true
    default-group: default
    groups:
      default: 10
      premium: 30
      premium-plus: 75
      youtuber: 150
      moderator: 500
  request-expiry: 10080   # Minutes (7 days); 0 disables expiration
  per-page: 8

defaults:
  friend-requests: true
  notifications: true
  private-messages: FRIENDS_ONLY
  show-last-seen: true
  jump: true
  show-server: true
  alert: true

notifications:
  online-friends-minimum: 1
  requests-minimum: 1

gui:
  enabled: true
  menu: xalifriends:friends
  style: auto             # Selects 'nexo' when packs.handler is 'nexo', otherwise 'vanilla'
  write-menus: true

packs:
  handler: nexo           # 'none', 'nexo', or 'itemsadder'
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install:
    - friends-gui

database:
  type: sqlite
  table-prefix: xalifriends_
  sqlite:
    filename: xalifriends.db
```

> [!TIP]
> For plain menus without a resource pack, set `packs.handler: none` and `gui.style: vanilla`, then run `/friend admin menus reset vanilla`.

### Multi-Server Network (Velocity, MariaDB, and Redis)

**File:** `plugins/XaliFriends/config.yml` (Paper / Folia backends)
```yaml
language: en-us

database:
  type: mariadb
  table-prefix: xalifriends_
  mysql:
    host: 10.0.0.10
    port: 3306
    database: network_friends
    username: xalifriends
    password: "strong-password"
    use-ssl: false
    pool-size: 10

proxy:
  enabled: true
  jump: true
  sync-messages: true
  server-names:
    lobby: "Hub"
    survival: "Survival"
    skyblock: "Skyblock"
    creative: "Creative"

redis:
  enable: true
  host: 10.0.0.10
  port: 6379
  username: ""
  password: "strong-password"
  ssl: false
  prefix: xalifriends

cache:
  refresh-seconds: 30
```

**File:** `plugins/xalifriends/config.yml` (Velocity proxy)
```yaml
sync-messages: true
language: en-us
```

## Configuration Files

| File | Platform | Purpose |
|---|---|---|
| `plugins/XaliFriends/config.yml` | Paper / Folia | Main server configuration. |
| `plugins/XaliFriends/language/<language>.yml` | Paper / Folia | Local messages (also used as fallback when proxy or Redis message sync is active). |
| `plugins/XaliFriends/proxy-messages.yml` | Paper / Folia | Cached copy of the last language file synced from Velocity or Redis (persists across restarts while `proxy.sync-messages: true`). |
| `plugins/XaliFriends/menus/*.conf` | Paper / Folia | Shipped XaliMenu files (`xalifriends:*`). Written when missing; never overwritten automatically. |
| `plugins/XaliFriends/packs/` | Paper / Folia | SHA-256 markers for installed GUI resource packs. |
| `plugins/xalifriends/config.yml` | Velocity | Proxy settings (`sync-messages` and `language`). |
| `plugins/xalifriends/language/<language>.yml` | Velocity | Master language file pushed to Paper servers when `sync-messages: true`. |

## Paper `config.yml`

### General

| Key | Default | Description |
|---|---|---|
| `debug` | `false` | Enables verbose debug logging in console. |
| `language` | `en-us` | Language file name (without `.yml`) under `plugins/XaliFriends/language/`. Paths escaping `language/` fall back to `en-us`. |
| `date-format` | `yyyy-MM-dd HH:mm:ss` | Java `DateTimeFormatter` pattern for "friends since", "last seen", and request dates. |

### Friends and Limits (`friends`)

| Key | Default | Description |
|---|---|---|
| `friends.limit.enabled` | `false` | Enables per-group friend count limits. |
| `friends.limit.default-group` | `default` | Base group granted to every player regardless of permissions. |
| `friends.limit.groups` | `default: 5`, `premium: 25`, `premium-plus: 50`, `youtuber: 100`, `moderator: 500` | Map of group name to maximum friends. Players receive the highest limit among `default-group` and every `xalifriends.group.<group>` permission they hold. |
| `friends.request-expiry` | `0` | Minutes before an unanswered friend request expires. `0` disables expiration. |
| `friends.per-page` | `5` | Entries shown per page in `/friend list` and `/friend requests`. |

### Default Player Settings (`defaults`)

Applied when a player joins for the first time, and enforced whenever a player lacks the matching `xalifriends.toggle.<setting>` permission.

| Key | Default | Values / Description |
|---|---|---|
| `defaults.friend-requests` | `true` | Accept incoming friend requests (`invites`). |
| `defaults.notifications` | `true` | Receive friend join/leave alerts (`notifications`). |
| `defaults.private-messages` | `FRIENDS_ONLY` | Private message access via XaliChat: `ENABLED` (everyone), `FRIENDS_ONLY` (friends only), or `DISABLED` (nobody). |
| `defaults.show-last-seen` | `true` | Show last-seen timestamp to friends (`lastseen`). |
| `defaults.jump` | `true` | Allow friends to `/friend jump` to this player's server (`jump`). |
| `defaults.show-server` | `true` | Show current Velocity server to friends (`server`). |
| `defaults.alert` | `true` | Send join/leave alerts to friends on connect/disconnect (`alert`). |

### Join Notifications (`notifications`)

| Key | Default | Description |
|---|---|---|
| `notifications.online-friends-minimum` | `1` | Minimum online friends required before displaying the online-friends join summary. |
| `notifications.requests-minimum` | `1` | Minimum pending requests required before displaying the pending-requests join summary. |

### Menus (`gui`)

| Key | Default | Description |
|---|---|---|
| `gui.enabled` | `true` | Enables XaliMenu integration. When `false`, `/friend` prints command help. |
| `gui.menu` | `xalifriends:friends` | Menu ID opened by `/friend` (shipped `xalifriends:*` ID or custom XaliMenu menu name). |
| `gui.style` | `auto` | Style written for missing or reset menus: `auto` (`nexo` when `packs.handler` is `nexo`, else `vanilla`), `vanilla`, or `nexo`. Does not modify existing files. |
| `gui.write-menus` | `true` | Writes missing shipped menus into `plugins/XaliFriends/menus/` on startup and reload. |
| `gui.friends-per-page` | `21` | Page size for legacy placeholder-based friend menus (`%xfriends_friend_<n>_...%`). Catalog menus derive size from `pages.layout`. |
| `gui.requests-per-page` | `21` | Page size for legacy placeholder-based request menus (`%xfriends_request_<n>_...%`). |

### Resource Pack Installer (`packs`)

| Key | Default | Description |
|---|---|---|
| `packs.handler` | `none` | Target pack plugin: `none`, `nexo`, or `itemsadder`. |
| `packs.url` | `https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download` | HTTPS base URL hosting `<pack>-<handler>.zip` and `<pack>-<handler>.zip.sha256`. Plain HTTP URLs are rejected. |
| `packs.install` | `[friends-gui]` | Pack names to download and unpack into `plugins/Nexo/` or `plugins/ItemsAdder/`. |

See [Menus and Resource Packs](Menus-and-Resource-Packs#resource-packs) for details.

### Cache (`cache`)

| Key | Default | Description |
|---|---|---|
| `cache.refresh-seconds` | `30` | Interval in seconds to refresh each online player's in-memory friend snapshot (used by XaliChat PM checks, menus, and placeholders). Velocity and Redis also trigger immediate refreshes on remote changes. |

### Database (`database`)

| Key | Default | Description |
|---|---|---|
| `database.type` | `sqlite` | Storage engine: `sqlite`, `mariadb`, or `mysql`. Use `mariadb` for MariaDB servers. |
| `database.table-prefix` | `xalifriends_` | Table prefix (letters, digits, and underscores only). Requires a restart to change. |
| `database.sqlite.filename` | `xalifriends.db` | SQLite file name inside `plugins/XaliFriends/`. |
| `database.mysql.host` | `localhost` | Remote MariaDB/MySQL host. |
| `database.mysql.port` | `3306` | Remote MariaDB/MySQL port. |
| `database.mysql.database` | `friends` | Database name. |
| `database.mysql.username` | `root` | Database username. |
| `database.mysql.password` | `""` | Database password. |
| `database.mysql.use-ssl` | `false` | Enables SSL/TLS (`sslMode=verify-full` for MariaDB, `useSSL=true` for MySQL). |
| `database.mysql.pool-size` | `10` | Maximum HikariCP connection pool size. |

### Velocity Proxy (`proxy`)

| Key | Default | Description |
|---|---|---|
| `proxy.enabled` | `true` | Enables the signed `xalifriends:main` channel when a forwarding secret is set in `config/paper-global.yml`. |
| `proxy.jump` | `true` | Allows `/friend jump <friend>` from this server. |
| `proxy.sync-messages` | `true` | Applies language files pushed from Velocity or Redis and caches them in `proxy-messages.yml` without altering local `language/<lang>.yml`. |
| `proxy.server-names` | `{}` | Map of Velocity server ID to display name (for example, `survival: "Survival"`). Unlisted servers display their raw Velocity ID. |

### Redis Sync (`redis`)

Optional Redis pub/sub for instant cross-server cache invalidation, notifications without Velocity, and newest-save-wins shared locales.

| Key | Default | Description |
|---|---|---|
| `redis.enable` | `false` | Enables Redis pub/sub (`<prefix>:events`) and shared locales (`<prefix>:messages`). |
| `redis.host` | `localhost` | Redis host. |
| `redis.port` | `6379` | Redis port. |
| `redis.username` | `""` | Optional Redis ACL username. |
| `redis.password` | `""` | Optional Redis password. |
| `redis.ssl` | `false` | Enables TLS for Redis. |
| `redis.prefix` | `xalifriends` | Prefix for all Redis keys and channels. Change per network to isolate shared Redis instances. |

### Webhooks (`webhooks`)

#### Outgoing Webhooks (`webhooks.outgoing`)

Dispatches friend events off-thread through a bounded queue with HTTP 429 `Retry-After` handling and exponential backoff.

| Key | Default | Description |
|---|---|---|
| `webhooks.outgoing.enabled` | `false` | Enables outgoing webhook delivery. |
| `webhooks.outgoing.url` | `""` | Destination `https://` URL (or Discord webhook URL when `format: discord`). |
| `webhooks.outgoing.allow-insecure-http` | `false` | Allows plain `http://` URLs (for local or internal services only). |
| `webhooks.outgoing.format` | `json` | Payload format: `json` (structured event object) or `discord` (Discord embed). |
| `webhooks.outgoing.events` | `[]` | Event filter (empty sends all): `request_sent`, `request_accepted`, `request_denied`, `friend_removed`, `favorite_toggled`, `setting_toggled`, `status_changed`, `friend_jumped`. |
| `webhooks.outgoing.timeout-seconds` | `10` | Per-request timeout in seconds. |
| `webhooks.outgoing.max-retries` | `3` | Maximum retry attempts on transient failures. |
| `webhooks.outgoing.auth.type` | `none` | Auth scheme: `none`, `bearer`, `header`, `basic`, or `hmac-sha256`. |
| `webhooks.outgoing.auth.token` | `""` | Token for `bearer` (`Authorization: Bearer <token>`) or `header` auth. |
| `webhooks.outgoing.auth.header-name` | `X-API-Key` | Custom header name when `auth.type` is `header`. |
| `webhooks.outgoing.auth.username` | `""` | Username for `basic` auth. |
| `webhooks.outgoing.auth.password` | `""` | Password for `basic` auth. |
| `webhooks.outgoing.auth.secret` | `""` | Shared secret for `hmac-sha256` (sends `X-XaliFriends-Timestamp: <epochMs>` and `X-XaliFriends-Signature: sha256=<hex(HMAC-SHA256(secret, "<timestamp>.<body>"))>`). |

**File:** `plugins/XaliFriends/config.yml` (Discord webhook snippet)
```yaml
webhooks:
  outgoing:
    enabled: true
    url: "https://discord.com/api/webhooks/1234567890/your-token"
    format: discord
    events:
      - request_accepted
      - friend_removed
      - status_changed
```

#### Incoming HTTP API (`webhooks.incoming`)

Starts a lightweight authenticated HTTP server for dashboards, bots, and external tools.

| Key | Default | Description |
|---|---|---|
| `webhooks.incoming.enabled` | `false` | Enables the incoming HTTP server. |
| `webhooks.incoming.host` | `127.0.0.1` | Bind address. Keep `127.0.0.1` unless behind a reverse proxy or firewall. |
| `webhooks.incoming.port` | `8193` | TCP listen port. |
| `webhooks.incoming.auth.type` | `bearer` | Required auth scheme: `bearer`, `header`, `basic`, or `hmac-sha256` (`none` is rejected when enabled). |
| `webhooks.incoming.auth.*` | *(same fields as outgoing)* | Validated in constant time. For `hmac-sha256`, sign `"<timestamp>.v1\n<METHOD>\n<rawPathAndQuery>\n<body>"` with `X-XaliFriends-Timestamp` and `X-XaliFriends-Signature: sha256=<hex>`. |
| `webhooks.incoming.max-timestamp-skew-seconds` | `300` | Maximum allowed clock skew for `hmac-sha256` timestamps. |

**Endpoints:**

| Endpoint | Auth Required | Behavior |
|---|---|---|
| `GET /health` | No | Returns `{"ok":true,"status":"ok"}`. |
| `GET /friends/profile?player=<name\|uuid>` | Yes | Returns JSON with `uuid`, `name`, `status`, `friends`, `requests`, and all 7 settings. |
| `POST /friends/action` | Yes | Executes `reload`, `add`, `accept`, `deny`, `remove`, `status`, or `toggle` using JSON body `{"action":"...","actor":"...","target":"...","setting":"...","value":"..."}`. |

### Migration (`migration`)

| Key | Default | Description |
|---|---|---|
| `migration.enabled` | `true` | Runs the one-time FriendSystem 4.9.8 migration on startup if legacy tables exist. |
| `migration.legacy-prefix` | `""` | Table prefix of legacy `player`, `friend`, and `request` tables. Must differ from `database.table-prefix`. |
| `migration.legacy-sqlite-file` | `""` | Path to a separate legacy SQLite file (relative to `plugins/XaliFriends/` or absolute). Leave empty when legacy tables share the current database. |
| `migration.legacy-time-zone` | `""` | IANA time zone (for example, `Europe/Berlin`) of legacy MySQL `DATETIME` columns. Empty uses the JVM default; SQLite is always treated as UTC. |
| `migration.batch-size` | `1000` | Rows inserted per batch during migration. |

## Velocity `config.yml`

Located at `plugins/xalifriends/config.yml`:

| Key | Default | Description |
|---|---|---|
| `sync-messages` | `true` | Pushes Velocity's master language file (`plugins/xalifriends/language/<language>.yml`, gzipped and signed) to every Paper server with `proxy.sync-messages: true`. |
| `language` | `en-us` | Master language file name (without `.yml`) under `plugins/xalifriends/language/`. |

Run `/xalifriendsv reload` on Velocity after editing the master language file to push changes to all online Paper servers.

## Language Files (`language/<lang>.yml`)

Messages support legacy `&` codes, hex colors (`&#RRGGBB`, `&x&R&R&G&G&B&B`), named colors (`{#gold}`), CMI gradients (`{#15803D>}text{#4ADE80<}`), and MiniMessage tags (such as `<click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click>`). Multi-line entries use YAML literal blocks (`|-`).

Structured message entries:

- **`Recipient`** (`to-sender` / `to-target`; set either to `null` to suppress that side): `friend.request`, `friend.accepted`, `friend.denied`, `friend.removed`.
- **`State`** (`true` / `false`; set either to `null` to suppress that state): `friend.favorite`, `friend.toggle-invites`, `friend.toggle-notifications`, `friend.toggle-last-seen`, `friend.toggle-jump`, `friend.toggle-server`, `friend.toggle-alert`, `notifications.presence`, `words.toggle`.
- **`StringList`** (`header`, `element`, optional `footer`): `friend.list`, `friend.requests`.

> [!IMPORTANT]
> Releases up to 0.6 used positional placeholders (`{0}`, `{1}`) and separate `online-friends-one` / `waiting-requests-one` keys. Current releases use named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`). See [Placeholders](Placeholders#internal-message-placeholders).
