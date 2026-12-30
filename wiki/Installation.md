# Installation

Install XaliFriends on Paper/Folia (and optionally Velocity), pick a database, connect optional plugins, and set up Velocity's forwarding secret.

## Requirements

### Core Requirements

- **Server:** [Paper](https://papermc.io/downloads/paper) or [Folia](https://papermc.io/software/folia) `26.2+`
- **Java:** Java `25`
- **Proxy (optional):** [Velocity](https://papermc.io/downloads/velocity) `4.x` with modern player info forwarding enabled

### Optional Integrations

XaliFriends runs standalone with no required plugins — all `/friend` chat commands (such as `/friend list`, `/friend add`, and `/friend toggle`) work right away. Optional plugins unlock extra features automatically:

| Plugin | Load Order | What It Adds |
|---|---|---|
| **[XaliMenu](https://wiki.xalitoria.com/xali-menu/)** (`0.8.0+`; `0.10.0+` for web editor) | Before XaliFriends | Powers all `xalifriends:*` menus, catalogs, conditions, actions, tab-completers, and request popups. If XaliMenu is missing while `gui.enabled: true`, `/friend` prints a menu-unavailable error; set `gui.enabled: false` so `/friend` prints help instead. |
| **[PlaceholderAPI](https://hangar.papermc.io/HelpChat/PlaceholderAPI)** | Before XaliFriends | Adds `%xfriends_...%` placeholders for XaliMenu, scoreboards, chat, and ConditionalEvents. Needed alongside XaliMenu for GUI menus. |
| **[XaliChat](https://wiki.xalitoria.com/xali-chat/)** | Before XaliFriends | Enforces each player's `messages` privacy toggle (`everyone`, `friends`, or `nobody`) on private messages. Also provides a network online-status fallback when the proxy link is inactive (set `proxy.enabled: false` if you intentionally run without the Velocity jar). |
| **XaliStaff** | Before XaliFriends | Registers the `friends` alert channel and sends join/leave and request alerts to XaliStaff client mod users. |
| **[PremiumVanish](https://www.spigotmc.org/resources/premiumvanish-stay-hidden-bungee-velocity-support.14404/)** / **[SuperVanish](https://www.spigotmc.org/resources/supervanish-be-invisible.1331/)** | Before XaliFriends | Hides vanished staff from friends lists, join/leave alerts, tab-completion, and `/friend jump`. PremiumVanish also hooks on Velocity for cross-server vanish levels. |
| **[ConditionalEvents](https://www.spigotmc.org/resources/conditionalevents-custom-actions-for-specific-events.82271/)** | Any | Lets you react to or cancel any of the 9 Bukkit events in `net.xalitoria.friends.event.*`. |
| **[Nexo](https://polymart.org/product/6901/nexo)** / **[ItemsAdder](https://www.spigotmc.org/resources/itemsadder.73355/)** | Before XaliFriends | Installs the GUI [resource pack](Menus-and-Resource-Packs#resource-packs) automatically when `packs.handler` is configured. |

## Installing the Jars

### Paper / Folia Servers

1. Download `xali-friends-<version>-paper.jar` from [GitHub Releases](https://github.com/Xalitoria/xali-friends/releases) or build from source.
2. Put the jar into `plugins/` on each backend server.
3. Start the server once to generate `plugins/XaliFriends/config.yml`, `plugins/XaliFriends/language/en-us.yml`, and (when XaliMenu and PlaceholderAPI are installed) `plugins/XaliFriends/menus/*.conf`.
4. Stop the server, edit `plugins/XaliFriends/config.yml`, and start it again.

> [!IMPORTANT]
> Back up any database containing **FriendSystem 4.9.8** tables before starting XaliFriends. On first startup, XaliFriends imports legacy `player`, `friend`, and `request` tables into `xalifriends_*` tables and removes the old tables. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

### Velocity Proxy (Optional)

1. Download `xali-friends-<version>-velocity.jar` from [GitHub Releases](https://github.com/Xalitoria/xali-friends/releases).
2. Put the jar into `plugins/` on your Velocity proxy.
3. Start Velocity once to generate `plugins/xalifriends/config.yml` and `plugins/xalifriends/language/en-us.yml`.
4. Set up modern forwarding with the same secret on Velocity and every Paper server (see [Velocity Forwarding Secret](#velocity-forwarding-secret)).

## Database Setup

XaliFriends supports **SQLite** (default for single servers), **MariaDB**, and **MySQL** (for multi-server networks).

> [!NOTE]
> Restart the server after changing `database` settings so XaliFriends reconnects cleanly. `table-prefix` can only use letters, digits, and underscores.

### Single Server (SQLite)

Works out of the box with no external database. XaliFriends saves data in `plugins/XaliFriends/xalifriends.db`:

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  # Local file database (default for single servers)
  type: sqlite
  # Prefix added to every table name
  table-prefix: xalifriends_
  sqlite:
    # Stored inside plugins/XaliFriends/
    filename: xalifriends.db
```

### Multi-Server Network (MariaDB / MySQL)

Point every Paper server in your network at the same shared database using its private hostname or LAN IP (only use `127.0.0.1` if every Minecraft server and your database run on the exact same machine):

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  # Always use "mariadb" for MariaDB (especially MariaDB 11+), or "mysql" for MySQL
  type: mariadb
  table-prefix: xalifriends_
  remote:
    # Use your shared private DB hostname or LAN IP (127.0.0.1 only works on the same machine)
    host: db.internal
    port: 3306
    database: friends
    username: xalifriends
    password: "replace-with-strong-password"
    # Enable TLS encryption if your database requires it
    use-ssl: false
    pool-size: 10
```

> [!WARNING]
> Always set `database.type: mariadb` when connecting to MariaDB (especially MariaDB 11+). Using `mysql` with MariaDB 11 causes startup errors.

### Database Tables

XaliFriends creates four tables using `table-prefix` (default `xalifriends_`):

- `<prefix>player` — Player profiles, last known usernames, status text, last-seen timestamps, and privacy settings.
- `<prefix>friend` — Active friendships, per-player favorite stars, and friendship start dates.
- `<prefix>request` — Pending friend requests and when they were sent.
- `<prefix>meta` — Schema version and migration status records.

## Velocity Forwarding Secret

Paper and Velocity sign every message on the `xalifriends:main` plugin channel using Velocity's modern forwarding secret so fake messages are rejected.

1. Enable modern forwarding on Velocity:

   **File:** `velocity.toml`
   ```toml
   player-info-forwarding-mode = "modern"
   forwarding-secret-file = "forwarding.secret"
   ```

   *(Velocity also supports the `VELOCITY_FORWARDING_SECRET` environment variable.)*

2. Enable modern forwarding on every Paper/Folia backend with the exact same secret:

   **File:** `config/paper-global.yml`
   ```yaml
   proxies:
     velocity:
       enabled: true
       online-mode: true
       secret: "<exact contents of Velocity's forwarding.secret>"
   ```

3. Keep `proxy.enabled: true` (default) in `plugins/XaliFriends/config.yml`.

> [!NOTE]
> **Missing secret vs. mismatched secret:**
> - **No secret set in `config/paper-global.yml`:** Paper automatically stays in standalone mode without starting the proxy link.
> - **Non-empty secret that does not match Velocity:** Paper still starts the proxy link, and Velocity drops its messages with signature errors.
> - **Changing the secret:** Reloading an already active proxy link does not re-read `paper-global.yml` — do a **full server restart** after fixing the secret.

## Building from Source

You need Java `25`. The repository includes the Gradle wrapper.

Build the Paper and Velocity jars:

```bash
git clone https://github.com/Xalitoria/xali-friends.git
cd xali-friends
./gradlew :paper:shadowJar :velocity:shadowJar
```

Build the GUI resource pack zips and `.sha256` checksum files:

```bash
./gradlew :resourcepack:zipPacks
```

Build outputs:

| Artifact | Path |
|---|---|
| Paper / Folia plugin jar | `build/libs/xali-friends-<version>-paper.jar` |
| Velocity plugin jar | `build/libs/xali-friends-<version>-velocity.jar` |
| Resource pack zips and `.sha256` | `build/libs/friends-packs/` |

## Removal

1. Delete `xali-friends-<version>-paper.jar` (and `xali-friends-<version>-velocity.jar` on Velocity) from `plugins/`.
2. Delete `plugins/XaliFriends/menus/` (or unregister them in XaliMenu) so XaliMenu does not warn about missing `xalifriends:*` actions or catalogs.
3. Data folders (`plugins/XaliFriends/`, `plugins/xalifriends/`) and database tables (`xalifriends_player`, `xalifriends_friend`, `xalifriends_request`, `xalifriends_meta`) stay intact until you delete them yourself.
