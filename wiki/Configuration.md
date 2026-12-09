# Configuration

XaliFriends stores its configuration and language files in YAML format. Every generated file is written with defaults only when missing and is **never rewritten while valid**, preserving your comments and layout.

> [!NOTE]
> If an existing YAML file fails to parse or is incompatible with an updated schema on startup (on Paper or Velocity), XaliFriends moves it aside as `<file>.bak` (or `<file>.bak.<n>` without overwriting earlier backups), writes fresh defaults in its place, and logs a warning so the server starts cleanly without losing your old file. During `/friend admin reload` or `/xalifriendsv reload`, a parse error leaves the active configuration unchanged.

## Configuration Files

| File | Platform | Purpose |
|---|---|---|
| `plugins/XaliFriends/config.yml` | Paper / Folia | Main server configuration. |
| `plugins/XaliFriends/language/<language>.yml` | Paper / Folia | Server-local messages (used directly, or as fallback when proxy/Redis message sync is active). |
| `plugins/XaliFriends/proxy-messages.yml` | Paper / Folia | Cached copy of the last language file synced from Velocity or Redis (persists across restarts while `proxy.sync-messages` is enabled). |
| `plugins/XaliFriends/menus/*.conf` | Paper / Folia | Shipped XaliMenu `.conf` files (`xalifriends:*`). Written when missing; never overwritten automatically. |
| `plugins/XaliFriends/packs/` | Paper / Folia | SHA-256 install markers for downloaded GUI resource packs. |
| `plugins/xalifriends/config.yml` | Velocity | Proxy settings (`sync-messages` and `language`). |
| `plugins/xalifriends/language/<language>.yml` | Velocity | Master network language file pushed to Paper servers when `sync-messages: true`. |

## Paper `config.yml`

### General

| Key | Default | Description |
|---|---|---|
| `debug` | `false` | Enables verbose debug logging to the console. |
| `language` | `en-us` | Language file name (without `.yml`) under `plugins/XaliFriends/language/`. Path traversal outside `language/` falls back to `en-us`. |
| `date-format` | `yyyy-MM-dd HH:mm:ss` | Java `DateTimeFormatter` pattern used for "friends since", "last seen", and request dates. |

### Friends and Limits (`friends`)

| Key | Default | Description |
|---|---|---|
| `friends.limit.enabled` | `false` | Enables per-group friend count limits. |
| `friends.limit.default-group` | `default` | Base group every player inherits regardless of permissions. |
| `friends.limit.groups` | `default: 5`, `premium: 25`, `premium-plus: 50`, `youtuber: 100`, `moderator: 500` | Map of group name to maximum friend count. A player receives the highest cap among `default-group` and every `xalifriends.group.<group>` permission they hold. |
| `friends.request-expiry` | `0` | Minutes before an unanswered friend request expires. `0` keeps requests indefinitely. |
| `friends.per-page` | `5` | Entries shown per page in `/friend list` and `/friend requests`. |

```yaml
friends:
  limit:
    enabled: false
    default-group: default
    groups:
      default: 5
      premium: 25
      premium-plus: 50
      youtuber: 100
      moderator: 500
  request-expiry: 0
  per-page: 5
```

### Default Player Settings (`defaults`)

These values apply when a player joins for the first time, and also serve as the enforced value whenever a player lacks the `xalifriends.toggle.<setting>` permission.

| Key | Default | Values / Description |
|---|---|---|
| `defaults.friend-requests` | `true` | Whether the player accepts incoming friend requests (`invites`). |
| `defaults.notifications` | `true` | Whether the player sees friend join/leave notifications (`notifications`). |
| `defaults.private-messages` | `FRIENDS_ONLY` | Who may send private messages via XaliChat: `ENABLED` (everyone), `FRIENDS_ONLY` (friends only), or `DISABLED` (nobody). |
| `defaults.show-last-seen` | `true` | Whether friends can see the player's last-seen timestamp (`lastseen`). |
| `defaults.jump` | `true` | Whether friends can `/friend jump` to this player's server (`jump`). |
| `defaults.show-server` | `true` | Whether friends see which Velocity server this player is currently on (`server`). |
| `defaults.alert` | `true` | Whether friends receive join/leave alerts when this player connects or disconnects (`alert`). |

### Join Notifications (`notifications`)

| Key | Default | Description |
|---|---|---|
| `notifications.online-friends-minimum` | `1` | Minimum online friends required before displaying the online-friends summary on join. |
| `notifications.requests-minimum` | `1` | Minimum pending requests required before displaying the pending-requests summary on join. |

### Menus (`gui`)

| Key | Default | Description |
|---|---|---|
| `gui.enabled` | `true` | Enables XaliMenu integration. When `false`, `/friend` prints command help instead of opening a menu. |
| `gui.menu` | `xalifriends:friends` | Menu ID opened by `/friend` (either a shipped `xalifriends:*` ID or a custom XaliMenu menu name). |
| `gui.style` | `auto` | Visual theme written for shipped menus: `auto` (`nexo` when `packs.handler` is `nexo`, otherwise `vanilla`), `vanilla`, or `nexo`. Only affects newly written or reset menus. |
| `gui.write-menus` | `true` | Writes missing shipped menus into `plugins/XaliFriends/menus/` on startup/reload. Existing files are never overwritten. |
| `gui.friends-per-page` | `21` | Page size for legacy placeholder-based menus (`%xfriends_friend_<n>_...%`). Catalog menus determine size from their `pages.layout`. |
| `gui.requests-per-page` | `21` | Page size for legacy placeholder-based request menus (`%xfriends_request_<n>_...%`). |

### Resource Pack Installer (`packs`)

| Key | Default | Description |
|---|---|---|
| `packs.handler` | `none` | Target resource pack plugin: `none` (disabled), `nexo`, or `itemsadder`. |
| `packs.url` | `https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download` | HTTPS base URL hosting `<pack>-<handler>.zip` and `<pack>-<handler>.zip.sha256`. Non-HTTPS URLs are rejected. |
| `packs.install` | `[friends-gui]` | List of pack names to download and unpack into `plugins/Nexo/` or `plugins/ItemsAdder/`. |

See [Menus and Resource Packs](Menus-and-Resource-Packs#resource-packs) for full installation details.

### Cache (`cache`)

| Key | Default | Description |
|---|---|---|
| `cache.refresh-seconds` | `30` | Interval in seconds to refresh each online player's in-memory friend snapshot (used for XaliChat PM checks, menus, and placeholders). With Velocity or Redis enabled, remote changes also trigger immediate cache reloads. |

### Database (`database`)

| Key | Default | Description |
|---|---|---|
| `database.type` | `sqlite` | Storage engine: `sqlite`, `mariadb`, or `mysql`. Always use `mariadb` for MariaDB servers. |
| `database.table-prefix` | `xalifriends_` | Table prefix (letters, digits, and underscores only). Requires a restart to change. |
| `database.sqlite.filename` | `xalifriends.db` | SQLite file name inside `plugins/XaliFriends/`. |
| `database.mysql.host` | `localhost` | Remote MariaDB/MySQL hostname. |
| `database.mysql.port` | `3306` | Remote MariaDB/MySQL port. |
| `database.mysql.database` | `friends` | Remote database/schema name. |
| `database.mysql.username` | `root` | Database username. |
| `database.mysql.password` | `""` | Database password. |
| `database.mysql.use-ssl` | `false` | Enables SSL/TLS (`sslMode=verify-full` for MariaDB, `useSSL=true` for MySQL). |
| `database.mysql.pool-size` | `10` | Maximum HikariCP connection pool size. |

### Velocity Proxy (`proxy`)

| Key | Default | Description |
|---|---|---|
| `proxy.enabled` | `true` | Enables the signed `xalifriends:main` Velocity channel when a forwarding secret is present in `config/paper-global.yml`. |
| `proxy.jump` | `true` | Allows players on this server to use `/friend jump <friend>`. |
| `proxy.sync-messages` | `true` | Applies language files pushed by Velocity (or Redis) and caches them in `proxy-messages.yml` without overwriting local `language/<lang>.yml`. |
| `proxy.server-names` | `{}` | Map of Velocity server ID to friendly display name shown to players (for example, `survival: "Survival"`). Unlisted servers display their raw Velocity ID. |

### Redis Sync (`redis`)

Optional `util/redis` configuration for instant cross-server cache invalidations, notifications without a Velocity carrier, and newest-save-wins shared locales.

| Key | Default | Description |
|---|---|---|
| `redis.enable` | `false` | Enables Redis pub/sub (`<prefix>:events`) and shared locales (`<prefix>:messages`). |
| `redis.host` | `localhost` | Redis server host. |
| `redis.port` | `6379` | Redis server port. |
| `redis.username` | `""` | Optional Redis ACL username. |
| `redis.password` | `""` | Optional Redis password. |
| `redis.ssl` | `false` | Enables TLS for Redis connections. |
| `redis.prefix` | `xalifriends` | Prefix for all Redis keys and pub/sub channels. Change per network to isolate shared Redis instances. |

```yaml
redis:
  enable: false
  host: localhost
  port: 6379
  username: ""
  password: ""
  ssl: false
  prefix: xalifriends
```

### Webhooks (`webhooks`)

#### Outgoing Webhooks (`webhooks.outgoing`)

Dispatches friend lifecycle events off-thread through a bounded queue with RFC 9110 HTTP 429 `Retry-After` cooldown handling and exponential backoff.

| Key | Default | Description |
|---|---|---|
| `webhooks.outgoing.enabled` | `false` | Enables outgoing webhook delivery. |
| `webhooks.outgoing.url` | `""` | Destination `https://` URL (or Discord webhook URL when `format: discord`). |
| `webhooks.outgoing.allow-insecure-http` | `false` | Allows plain `http://` URLs (intended for local/internal services only). |
| `webhooks.outgoing.format` | `json` | Payload format: `json` (structured event object) or `discord` (Discord embed). |
| `webhooks.outgoing.events` | `[]` | Event filter list (empty sends all): `request_sent`, `request_accepted`, `request_denied`, `friend_removed`, `favorite_toggled`, `setting_toggled`, `status_changed`, `friend_jumped`. |
| `webhooks.outgoing.timeout-seconds` | `10` | Per-request HTTP timeout in seconds. |
| `webhooks.outgoing.max-retries` | `3` | Maximum retry attempts on transient failures. |
| `webhooks.outgoing.auth.type` | `none` | Authentication scheme: `none`, `bearer`, `header`, `basic`, or `hmac-sha256`. |
| `webhooks.outgoing.auth.token` | `""` | Token for `bearer` (`Authorization: Bearer <token>`) or `header` auth. |
| `webhooks.outgoing.auth.header-name` | `X-API-Key` | Custom header name when `auth.type` is `header`. |
| `webhooks.outgoing.auth.username` | `""` | Username for `basic` auth. |
| `webhooks.outgoing.auth.password` | `""` | Password for `basic` auth. |
| `webhooks.outgoing.auth.secret` | `""` | Shared secret for `hmac-sha256` (sends `X-XaliFriends-Timestamp: <epochMs>` and `X-XaliFriends-Signature: sha256=<hex(HMAC-SHA256(secret, "<timestamp>.<body>"))>`). |

#### Incoming HTTP API (`webhooks.incoming`)

Starts a lightweight authenticated HTTP server for dashboards, Discord bots, and external tools.

| Key | Default | Description |
|---|---|---|
| `webhooks.incoming.enabled` | `false` | Enables the incoming HTTP server. |
| `webhooks.incoming.host` | `127.0.0.1` | Bind interface. Keep `127.0.0.1` unless behind a reverse proxy or firewall. |
| `webhooks.incoming.port` | `8193` | TCP listen port. |
| `webhooks.incoming.auth.type` | `bearer` | Required auth scheme: `bearer`, `header`, `basic`, or `hmac-sha256` (`none` is refused when enabled). |
| `webhooks.incoming.auth.*` | *(same fields as outgoing)* | Credentials validated in constant time. For `hmac-sha256`, sign `"<timestamp>.v1\n<METHOD>\n<rawPathAndQuery>\n<body>"` with `X-XaliFriends-Timestamp` and `X-XaliFriends-Signature: sha256=<hex>`. |
| `webhooks.incoming.max-timestamp-skew-seconds` | `300` | Maximum allowed clock skew for `hmac-sha256` timestamps. |

**Incoming Endpoints:**

| Endpoint | Auth Required | Description |
|---|---|---|
| `GET /health` | No | Readiness probe returning `{"ok":true,"status":"ok"}`. |
| `GET /friends/profile?player=<name\|uuid>` | Yes | Returns JSON with the player's `uuid`, `name`, `status`, `friends`, `requests`, and all 7 settings. |
| `POST /friends/action` | Yes | Executes a remote action (`reload`, `add`, `accept`, `deny`, `remove`, `status`, `toggle`) with JSON body `{"action":"...","actor":"...","target":"...","setting":"...","value":"..."}`. |

### Migration (`migration`)

| Key | Default | Description |
|---|---|---|
| `migration.enabled` | `true` | Runs the one-time FriendSystem 4.9.8 import on startup if legacy tables are present. |
| `migration.legacy-prefix` | `""` | Table prefix of the legacy `player`, `friend`, and `request` tables. Must differ from `database.table-prefix`. |
| `migration.legacy-sqlite-file` | `""` | Path to a separate legacy SQLite file (relative to `plugins/XaliFriends/` or absolute). Leave empty when legacy tables are in the same database. |
| `migration.legacy-time-zone` | `""` | IANA time zone (for example, `Europe/Berlin`) of legacy MySQL `DATETIME` columns. Empty uses the server JVM default; SQLite is always treated as UTC. |
| `migration.batch-size` | `1000` | Number of rows inserted per batch during import. |

## Velocity `config.yml`

Located at `plugins/xalifriends/config.yml` on the Velocity proxy:

| Key | Default | Description |
|---|---|---|
| `sync-messages` | `true` | Manages one master language file on Velocity (`plugins/xalifriends/language/<language>.yml`) and pushes it (gzipped and signed) to every Paper server with `proxy.sync-messages: true`. |
| `language` | `en-us` | Master language file name (without `.yml`) under `plugins/xalifriends/language/`. |

Run `/xalifriendsv reload` on Velocity after editing the master language file to push changes to all online Paper servers immediately.

## Language Files (`language/<lang>.yml`)

Messages support legacy `&` codes, hex colors (`&#RRGGBB`, `&x&R&R&G&G&B&B`), named colors (`{#gold}`), CMI gradients (`{#15803D>}text{#4ADE80<}`), and MiniMessage tags (such as `<click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click>`). Multi-line messages use YAML literal blocks (`|-`).

Structured message types use `com.xalitoria.util.serial.message`:

- **`Recipient`** (`to-sender` / `to-target`, either nullable to silence that side): `friend.request`, `friend.accepted`, `friend.denied`, `friend.removed`.
- **`State`** (`true` / `false`, either nullable to silence that state): `friend.favorite`, `friend.toggle-invites`, `friend.toggle-notifications`, `friend.toggle-last-seen`, `friend.toggle-jump`, `friend.toggle-server`, `friend.toggle-alert`, `notifications.presence`, `words.toggle`.
- **`StringList`** (`header`, `element`, optional `footer`): `friend.list`, `friend.requests`.

> [!IMPORTANT]
> Up to version 0.6, messages used positional placeholders (`{0}`, `{1}`) and separate `online-friends-one` / `waiting-requests-one` keys. Current versions use named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`). See [Placeholders](Placeholders#internal-message-placeholders) for the full list.
