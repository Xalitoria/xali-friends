# Configuration

XaliFriends saves settings and messages in YAML files. Missing files are created automatically, and valid files are never overwritten — your edits and comments stay safe.

> [!NOTE]
> If a YAML file has a syntax error on startup (on Paper or Velocity), XaliFriends backs it up to `<file>.bak` (or numbered backups `<file>.bak.1`, `<file>.bak.2`, and so on if an older backup already exists), writes clean defaults, and logs a warning. During `/friend admin reload` or `/xalifriendsv reload`, syntax errors leave your active settings untouched.

## Example Configurations

### Single Server (Friend Limits and Nexo GUI)

SQLite storage, rank-based friend limits, 7-day request expiration, and automatic Nexo GUI pack installation:

**File:** `plugins/XaliFriends/config.yml`
```yaml
# Print extra troubleshooting details to console
debug: false
# Loads plugins/XaliFriends/language/en-us.yml
language: en-us
# Date format for "friends since", "last seen", and request dates
date-format: "yyyy-MM-dd HH:mm:ss"

friends:
  limit:
    # Turn on max friend counts per rank
    enabled: true
    default-group: default
    groups:
      default: 10
      premium: 30
      premium-plus: 75
      youtuber: 150
      moderator: 500
  # Minutes before unanswered requests expire (10080 = 7 days; 0 = never)
  request-expiry: 10080
  # Entries per page in /friend list and /friend requests
  per-page: 8

defaults:
  friend-requests: true
  notifications: true
  # ENABLED (everyone), FRIENDS_ONLY (friends only), or DISABLED (nobody)
  private-messages: ENABLED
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
  # Picks "nexo" when packs.handler is "nexo", otherwise "vanilla"
  style: auto
  write-menus: true

packs:
  # "none", "nexo", or "itemsadder"
  handler: nexo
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

**File:** `plugins/XaliFriends/config.yml` *(Paper / Folia backends)*
```yaml
language: en-us

database:
  type: mariadb
  table-prefix: xalifriends_
  remote:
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
  # Sync language messages pushed from Velocity or Redis
  sync-messages: true
  # Friendly names shown in friends lists and /friend jump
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

**File:** `plugins/xalifriends/config.yml` *(Velocity proxy)*
```yaml
# Push Velocity's language file to every Paper server with proxy.sync-messages: true
sync-messages: true
language: en-us
# Velocity server IDs blocked from /friend jump unless the player has xalifriends.jump.bypass
blocked-servers:
  - staff
  - lobby-dev
```

## Configuration Files

| File | Platform | Purpose |
|---|---|---|
| `plugins/XaliFriends/config.yml` | Paper / Folia | Main server configuration. |
| `plugins/XaliFriends/language/<language>.yml` | Paper / Folia | Local messages (also used as fallback when proxy or Redis message sync is enabled). |
| `plugins/XaliFriends/proxy-messages.yml` | Paper / Folia | Cached copy of the latest language file received from Velocity or Redis. |
| `plugins/XaliFriends/menus/*.conf` | Paper / Folia | Default XaliMenu files (`xalifriends:*`). Written when missing; never overwritten automatically. |
| `plugins/XaliFriends/packs/` | Paper / Folia | Checksum markers for installed GUI resource packs. |
| `plugins/xalifriends/config.yml` | Velocity | Proxy settings (`sync-messages`, `language`, and `blocked-servers`). |
| `plugins/xalifriends/language/<language>.yml` | Velocity | Master language file pushed to Paper servers when `sync-messages: true`. |

## Paper `config.yml`

### General

| Key | Default | Description |
|---|---|---|
| `debug` | `false` | Turns on extra troubleshooting logs in console. |
| `language` | `en-us` | Language file name (without `.yml`) under `plugins/XaliFriends/language/`. |
| `date-format` | `yyyy-MM-dd HH:mm:ss` | Date format for "friends since", "last seen", and request dates. |

### Friends and Limits (`friends`)

| Key | Default | Description |
|---|---|---|
| `friends.limit.enabled` | `false` | Turns on per-group friend limits. |
| `friends.limit.default-group` | `default` | Base group applied to every player even without group permissions. |
| `friends.limit.groups` | `default: 5`, `premium: 25`, `premium-plus: 50`, `youtuber: 100`, `moderator: 500` | Map of group name to maximum friends. A player gets the highest limit from any matching `xalifriends.group.<group>` permission or `default-group`. |
| `friends.request-expiry` | `0` | Minutes before an unanswered friend request expires (`0` disables expiration). |
| `friends.per-page` | `5` | Entries per page in `/friend list` and `/friend requests`. |

### Default Player Settings (`defaults`)

Used when a player joins for the first time, and enforced automatically whenever a player lacks the matching `xalifriends.toggle.<setting>` permission.

| Key | Default | Values / Description |
|---|---|---|
| `defaults.friend-requests` | `true` | Accept incoming friend requests (`invites`). |
| `defaults.notifications` | `true` | Receive friend join/leave alerts (`notifications`). |
| `defaults.private-messages` | `ENABLED` | Private message access through XaliChat: `ENABLED` (`everyone` / `"Everyone"`), `FRIENDS_ONLY` (`friends` / `"Friends Only"`), or `DISABLED` (`nobody` / `"No One"`). |
| `defaults.show-last-seen` | `true` | Show last-seen date to friends (`lastseen`). |
| `defaults.jump` | `true` | Allow friends to `/friend jump` to this player's server (`jump`). |
| `defaults.show-server` | `true` | Show current Velocity server to friends (`server`). |
| `defaults.alert` | `true` | Send join/leave alerts to friends when connecting or disconnecting (`alert`). |

### Join Notifications (`notifications`)

| Key | Default | Description |
|---|---|---|
| `notifications.online-friends-minimum` | `1` | Minimum online friends needed before showing the online-friends join summary. |
| `notifications.requests-minimum` | `1` | Minimum pending requests needed before showing the waiting-requests join summary. |

### Menus (`gui`)

| Key | Default | Description |
|---|---|---|
| `gui.enabled` | `true` | Enables XaliMenu integration. When `false`, `/friend` prints command help. |
| `gui.menu` | `xalifriends:friends` | Menu ID opened by `/friend` (default `xalifriends:*` ID or a custom XaliMenu menu name). |
| `gui.style` | `auto` | Theme written for missing or reset menus: `auto` (`nexo` when `packs.handler` is `nexo`, else `vanilla`), `vanilla`, or `nexo`. Existing files are never touched. |
| `gui.write-menus` | `true` | Writes missing default menus into `plugins/XaliFriends/menus/` on startup and reload. |
| `gui.friends-per-page` | `21` | Page size for legacy placeholder-based friend menus. Catalog menus set their own page size from `pages.layout`. |
| `gui.requests-per-page` | `21` | Page size for legacy placeholder-based request menus. |

### Resource Pack Installer (`packs`)

| Key | Default | Description |
|---|---|---|
| `packs.handler` | `none` | Target pack plugin: `none`, `nexo`, or `itemsadder`. |
| `packs.url` | `https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download` | HTTPS base URL hosting `<pack>-<handler>.zip` and `<pack>-<handler>.zip.sha256`. Plain HTTP URLs are rejected. |
| `packs.install` | `[friends-gui]` | Pack names to download and unpack into `plugins/Nexo/` or `plugins/ItemsAdder/`. |

See [Menus and Resource Packs](Menus-and-Resource-Packs#resource-packs) for full setup details.

### Cache (`cache`)

| Key | Default | Description |
|---|---|---|
| `cache.refresh-seconds` | `30` | How often (in seconds, minimum `5`) each online player's cached friend list refreshes. Velocity and Redis also refresh caches immediately on remote changes. |

### Database (`database`)

| Key | Default | Description |
|---|---|---|
| `database.type` | `sqlite` | Storage engine: `sqlite`, `mariadb`, `mysql`, or `postgresql` (`postgres`). Use `mariadb` for MariaDB servers. |
| `database.table-prefix` | `xalifriends_` | Table prefix (letters, digits, and underscores only). Restart the server after changing it. |
| `database.sqlite.filename` | `xalifriends.db` | SQLite file name inside `plugins/XaliFriends/`. |
| `database.remote.host` | `localhost` | Remote database host. |
| `database.remote.port` | `3306` | Remote database port (`3306` for MariaDB/MySQL, `5432` for PostgreSQL). |
| `database.remote.database` | `friends` | Database name. |
| `database.remote.username` | `root` | Database username (`root` for MariaDB/MySQL, `postgres` for PostgreSQL). |
| `database.remote.password` | `""` | Database password. |
| `database.remote.use-ssl` | `false` | Enables SSL/TLS encryption. |
| `database.remote.pool-size` | `10` | Maximum pooled database connections open at once. |

### Velocity Proxy (`proxy`)

| Key | Default | Description |
|---|---|---|
| `proxy.enabled` | `true` | Turns on the signed `xalifriends:main` Velocity channel when a forwarding secret is set in `config/paper-global.yml`. |
| `proxy.jump` | `true` | Allows `/friend jump <friend>` from this server. |
| `proxy.sync-messages` | `true` | Uses language files pushed from Velocity or Redis (saved in `proxy-messages.yml`) without overwriting your local `language/<lang>.yml`. |
| `proxy.server-names` | `{}` | Map of Velocity server IDs to friendly display names (for example, `survival: "Survival"`). Unlisted servers display their raw Velocity ID. |

### Redis Sync (`redis`)

Optional **Redis pub/sub** (a fast broadcast channel between servers) lets Paper servers refresh friend caches right away, send cross-server alerts without Velocity, and share language files.

| Key | Default | Description |
|---|---|---|
| `redis.enable` | `false` | Enables Redis cache sync (`<prefix>:events`) and shared messages (key `<prefix>:messages` and channel `<prefix>:messages:changed`, published by Paper on startup or reload — not by Velocity). |
| `redis.host` | `localhost` | Redis host. |
| `redis.port` | `6379` | Redis port. |
| `redis.username` | `""` | Optional Redis username. |
| `redis.password` | `""` | Optional Redis password. |
| `redis.ssl` | `false` | Enables TLS for Redis. |
| `redis.prefix` | `xalifriends` | Prefix for all Redis keys and channels. Change per network if sharing one Redis server. |

### Migration (`migration`)

| Key | Default | Description |
|---|---|---|
| `migration.enabled` | `true` | Runs the one-time FriendSystem 4.9.8 import on startup when legacy tables exist. |
| `migration.legacy-prefix` | `""` | Table prefix of the old `player`, `friend`, and `request` tables. Must be different from `database.table-prefix`. |
| `migration.legacy-sqlite-file` | `""` | Path to a separate legacy SQLite file (inside `plugins/XaliFriends/` or an absolute path). Leave empty if old tables live in the same database. |
| `migration.legacy-time-zone` | `""` | Time zone (for example, `Europe/Berlin`) of legacy MySQL `DATETIME` columns. Empty uses the server's default time zone; SQLite is always read as UTC. |
| `migration.batch-size` | `1000` | Rows copied per batch during migration. |

## Advanced: Webhooks and HTTP API (`webhooks`)

Most servers leave webhooks disabled. Turn them on only if you want Discord notifications or a bot/web panel to read or trigger friend actions.

### Outgoing Webhooks (`webhooks.outgoing`)

Sends friend events in the background with automatic retries and rate-limit handling.

| Key | Default | Description |
|---|---|---|
| `webhooks.outgoing.enabled` | `false` | Enables outgoing webhook notifications. |
| `webhooks.outgoing.url` | `""` | Destination `https://` URL (or Discord webhook URL when `format: discord`). |
| `webhooks.outgoing.allow-insecure-http` | `false` | Allows plain `http://` URLs (use only on private local networks). |
| `webhooks.outgoing.format` | `json` | Payload format: `json` (structured JSON) or `discord` (Discord embed). |
| `webhooks.outgoing.events` | `[]` | Event filter (empty sends all): `request_sent`, `request_accepted`, `request_denied`, `friend_removed`, `favorite_toggled`, `setting_toggled`, `status_changed`, `friend_jumped`. |
| `webhooks.outgoing.timeout-seconds` | `10` | Timeout per request in seconds. |
| `webhooks.outgoing.max-retries` | `3` | Maximum retry attempts on temporary errors. |
| `webhooks.outgoing.auth.type` | `none` | Auth method: `none`, `bearer`, `header`, `basic`, or `hmac-sha256`. |
| `webhooks.outgoing.auth.token` | `""` | Token for `bearer` (`Authorization: Bearer <token>`) or `header` auth. |
| `webhooks.outgoing.auth.header-name` | `X-API-Key` | Custom header name when `auth.type` is `header`. |
| `webhooks.outgoing.auth.username` | `""` | Username for `basic` auth. |
| `webhooks.outgoing.auth.password` | `""` | Password for `basic` auth. |
| `webhooks.outgoing.auth.secret` | `""` | Shared secret used when `auth.type` is `hmac-sha256` (see [HMAC Signing Details](#advanced-hmac-signing-and-replay-protection)). |

**File:** `plugins/XaliFriends/config.yml` *(Discord webhook example)*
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

### Incoming HTTP API (`webhooks.incoming`)

Runs a small authenticated HTTP API for dashboards, Discord bots, or web panels.

| Key | Default | Description |
|---|---|---|
| `webhooks.incoming.enabled` | `false` | Turns on the incoming HTTP server (max request body: `64 KB`). Refuses to start if the required auth credentials are blank. |
| `webhooks.incoming.host` | `127.0.0.1` | Bind address. Keep `127.0.0.1` unless behind a reverse proxy or firewall. |
| `webhooks.incoming.port` | `8193` | TCP port to listen on. |
| `webhooks.incoming.auth.type` | `bearer` | Required auth method: `bearer`, `header`, `basic`, or `hmac-sha256` (`none` is not allowed). |
| `webhooks.incoming.auth.*` | *(same fields as outgoing)* | Auth credentials (cannot be blank). |
| `webhooks.incoming.max-timestamp-skew-seconds` | `300` | Maximum clock difference (in seconds) allowed for `hmac-sha256` timestamps. |

**Endpoints:**

| Endpoint | Auth Required | Behavior |
|---|---|---|
| `GET /health` | No | Returns `{"ok":true,"status":"ok"}`. |
| `GET /friends/profile?player=<name\|uuid>` | Yes | Returns JSON with `ok: true`, `uuid`, `name`, `status`, `friends`, `requests`, and all 7 settings (`invites`, `notifications`, `messages`, `showLastSeen`, `jump`, `showServer`, `alert`). Note the exact names `showLastSeen` and `showServer`. |
| `POST /friends/action` | Yes | Runs `reload`, `add`, `accept`, `deny`, `remove`, `status`, or `toggle` with JSON body `{"action":"...","actor":"...","target":"...","setting":"...","value":"..."}`. |

**File:** `plugins/XaliFriends/config.yml` *(incoming API example)*
```yaml
webhooks:
  incoming:
    enabled: true
    host: "127.0.0.1"
    port: 8193
    auth:
      type: bearer
      token: "replace-with-a-long-random-token"
```

Query a player's profile or send a friend request using `curl`:

```bash
# Check server health
curl -s http://127.0.0.1:8193/health
```

**Sample response:**

```json
{"ok":true,"status":"ok"}
```

```bash
# Read Alex's friends profile
curl -s -H "Authorization: Bearer replace-with-a-long-random-token" \
  "http://127.0.0.1:8193/friends/profile?player=Alex"
```

**Sample response:**

```json
{"ok":true,"uuid":"069a79f4-44e9-4726-a5be-fca90e38aaf5","name":"Alex","status":"Building at spawn","friends":14,"requests":2,"invites":true,"notifications":true,"messages":"friends","showLastSeen":true,"jump":true,"showServer":true,"alert":true}
```

```bash
# Send a friend request from Alex to Steve
curl -s -X POST http://127.0.0.1:8193/friends/action \
  -H "Authorization: Bearer replace-with-a-long-random-token" \
  -H "Content-Type: application/json" \
  -d '{"action":"add","actor":"Alex","target":"Steve"}'
```

**Sample response:**

```json
{"ok":true,"message":"Request added"}
```

### Advanced: HMAC Signing and Replay Protection

If you choose `auth.type: hmac-sha256`, every request includes two headers:

- `X-XaliFriends-Timestamp` — current time in **epoch milliseconds** (milliseconds since January 1, 1970 UTC).
- `X-XaliFriends-Signature` — `sha256=<hex>` computed with your shared `secret`.

What gets signed:

- **Outgoing webhooks:** Sign `"<timestamp>.<body>"`.
- **Incoming HTTP API:** Sign `"<timestamp>.v1\n<METHOD>\n<rawPathAndQuery>\n<body>"`. Reused `(timestamp, signature)` pairs are rejected automatically to prevent replay attacks, and timestamps outside `max-timestamp-skew-seconds` are blocked.

## Velocity `config.yml`

Located at `plugins/xalifriends/config.yml`:

| Key | Type | Default | Description |
|---|---|---|---|
| `sync-messages` | Boolean | `true` | Pushes Velocity's master language file (`plugins/xalifriends/language/<language>.yml`) to every Paper server with `proxy.sync-messages: true` and at least 1 online player. Keep the language file under about `31 KB` once compressed (`31,936` bytes max). Sync updates wait `5` seconds before sending so rapid joins or edits are grouped together. |
| `language` | Text | `en-us` | Master language file name (without `.yml`) under `plugins/xalifriends/language/`. |
| `blocked-servers` | List of text | `[]` | Velocity server names that `/friend jump` refuses unless the player has `xalifriends.jump.bypass` (case-insensitive, for example `["staff", "lobby-dev"]`). |

Run `/xalifriendsv reload` on Velocity after editing `config.yml` or the master language file to push changes to all online Paper servers.

## Language Files (`language/<lang>.yml`)

Messages support legacy `&` color codes, hex colors (`&#RRGGBB`, `&x&R&R&G&G&B&B`), named colors (`{#gold}`), CMI gradients (`{#15803D>}text{#4ADE80<}`), and MiniMessage tags (like clickable `[ACCEPT]` buttons). Multi-line messages use YAML literal blocks (`|-`).

Some messages use structured blocks:

- **Two-sided messages** (`to-sender` and `to-target`; set either to `null` to hide that side): `friend.request`, `friend.accepted`, `friend.denied`, `friend.removed`.
- **On/off pair messages** (`true` and `false`; set either to `null` to hide that state): `friend.favorite`, `friend.toggle-invites`, `friend.toggle-notifications`, `friend.toggle-last-seen`, `friend.toggle-jump`, `friend.toggle-server`, `friend.toggle-alert`, `notifications.presence`, `words.toggle`.
- **Paged list messages** (`header`, `element`, optional `footer`): `friend.list`, `friend.requests`.

Here is a short example customizing a few messages:

**File:** `plugins/XaliFriends/language/en-us.yml`
```yaml
friend:
  request:
    to-sender: "&aSent a friend request to &f{player}&a!"
    to-target: |-
      &a{player} &7wants to be your friend!
        <click:run_command:"/friend accept {player}">&a&l[ACCEPT]</click> <click:run_command:"/friend deny {player}">&c&l[DENY]</click>
  friend-limit: "&cYou hit your cap of &f{limit|number} &c{limit|plural:friend,friends}."

notifications:
  presence:
    true: "&8[&a+&8] &f{player} &7is now online."
    false: "&8[&c-&8] &f{player} &7went offline."
```

> [!IMPORTANT]
> Version `0.6` and older used numbered placeholders (`{0}`, `{1}`) and separate `online-friends-one` / `waiting-requests-one` keys. Current releases use named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`). See [Placeholders](Placeholders#internal-message-placeholders).
