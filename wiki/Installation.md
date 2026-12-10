# Installation

This page covers system requirements, installing XaliFriends on Paper/Folia and Velocity, database setup, Velocity modern forwarding, and building from source.

## Requirements

### Core Requirements

- **Server:** Paper or Folia 26.x (`api-version: 26.2`, `folia-supported: true`).
- **Java:** Java 25.
- **Proxy (optional):** Velocity 4.x with modern player info forwarding enabled.

### Optional Integrations

XaliFriends runs standalone with no required plugins; all `/friend` chat commands work by default. Optional plugins enable extra features automatically:

| Plugin | Load Order | Function |
|---|---|---|
| **[XaliMenu](https://wiki.xalitoria.com/xali-menu/)** (0.8.0+; 0.10.0+ for web editor) | Before XaliFriends | Provides `xalifriends:*` menus, catalogs, conditions, actions, completers, and the `xalifriends:request` activator. Without it, `/friend` prints command help. |
| **[PlaceholderAPI](https://hangar.papermc.io/HelpChat/PlaceholderAPI)** | Before XaliFriends | Registers the `%xfriends_...%` expansion used by XaliMenu, scoreboards, and ConditionalEvents. Required alongside XaliMenu for GUI menus. |
| **[XaliChat](https://wiki.xalitoria.com/xali-chat/)** | Before XaliFriends | Enforces each player's `messages` privacy setting (`everyone`, `friends`, or `nobody`) via `PrivateMessageGate`, and supplies network online status when running without the Velocity jar. |
| **XaliStaff** | Before XaliFriends | Declares the `friends` channel and routes join/leave and request alerts to XaliStaff client mod users. |
| **[PremiumVanish](https://www.spigotmc.org/resources/premiumvanish-stay-hidden-bungee-velocity-support.14404/)** / **[SuperVanish](https://www.spigotmc.org/resources/supervanish-be-invisible.1331/)** | Before XaliFriends | Hides vanished staff from friends lists, join/leave alerts, tab-completion, and `/friend jump`. PremiumVanish also hooks on Velocity for layered cross-server vanish checks. |
| **[ConditionalEvents](https://www.spigotmc.org/resources/conditionalevents-custom-actions-for-specific-events.82271/)** | Any | Listens to or cancels any of the 9 Bukkit events in `net.xalitoria.friends.event.*`. |
| **[Nexo](https://polymart.org/product/6901/nexo)** / **[ItemsAdder](https://www.spigotmc.org/resources/itemsadder.73355/)** | Before XaliFriends | Target plugin for automatic GUI [resource pack](Menus-and-Resource-Packs#resource-packs) installation (`packs.handler`). |

## Installing the Jars

### Paper / Folia Servers

1. Download `xali-friends-<version>-paper.jar` from [Releases](https://github.com/Xalitoria/xali-friends/releases) or build from source.
2. Copy the jar into `plugins/` on each backend server.
3. Start the server once to generate `plugins/XaliFriends/config.yml`, `plugins/XaliFriends/language/en-us.yml`, and (when XaliMenu and PlaceholderAPI are present) `plugins/XaliFriends/menus/*.conf`.
4. Stop the server, edit `plugins/XaliFriends/config.yml`, and start the server again.

> [!IMPORTANT]
> Back up any database containing **FriendSystem 4.9.8** tables before starting XaliFriends. On first startup, XaliFriends migrates legacy `player`, `friend`, and `request` tables into `xalifriends_*` tables and drops the legacy tables. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

### Velocity Proxy (Optional)

1. Download `xali-friends-<version>-velocity.jar` from [Releases](https://github.com/Xalitoria/xali-friends/releases).
2. Copy the jar into `plugins/` on Velocity.
3. Start Velocity once to generate `plugins/xalifriends/config.yml` and `plugins/xalifriends/language/en-us.yml`.
4. Configure modern forwarding with the same secret on Velocity and every Paper server (see [Velocity Forwarding Secret](#velocity-forwarding-secret)).

## Database Setup

XaliFriends supports **SQLite** (default for single servers), **MariaDB**, and **MySQL** (for multi-server networks).

### Single Server (SQLite)

No configuration is needed. XaliFriends creates `plugins/XaliFriends/xalifriends.db` with foreign keys enabled.

### Multi-Server Network (MariaDB / MySQL)

Point every Paper server at the same database.

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  type: mariadb        # Use 'mariadb' for MariaDB, 'mysql' for MySQL
  table-prefix: xalifriends_
  mysql:
    host: 127.0.0.1
    port: 3306
    database: friends
    username: xalifriends
    password: "strong-password"
    use-ssl: false
    pool-size: 10
```

> [!WARNING]
> Set `database.type: mariadb` when connecting to MariaDB (especially MariaDB 11+). The MySQL driver reads `INFORMATION_SCHEMA` metadata that MariaDB does not expose and fails on startup.

XaliFriends creates four tables using `table-prefix` (default `xalifriends_`):

- `<prefix>player` — 16-byte binary UUIDs, last known usernames (with an indexed lowercase column), status text, last-seen timestamp, and privacy settings.
- `<prefix>friend` — One row per friendship (`low_uuid`, `high_uuid`) with per-side favorite flags and start timestamp.
- `<prefix>request` — Pending friend requests with creation timestamps.
- `<prefix>meta` — Schema and migration lock/completion records.

## Velocity Forwarding Secret

Paper and Velocity sign all messages on the `xalifriends:main` plugin channel using HMAC-SHA256 and Velocity's modern forwarding secret.

1. Enable modern forwarding on Velocity:

   **File:** `velocity.toml`
   ```toml
   player-info-forwarding-mode = "modern"
   forwarding-secret-file = "forwarding.secret"
   ```
   *(Velocity also reads the `VELOCITY_FORWARDING_SECRET` environment variable.)*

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

If the secret is missing or mismatched, Paper stays in standalone mode and Velocity drops invalid frames.

## Building from Source

Requires Java 25. The repository includes the Gradle wrapper (Gradle 9.9.2, Kotlin 2.4.21).

Build the Paper and Velocity jars:

```console
user $ git clone https://github.com/Xalitoria/xali-friends.git
user $ cd xali-friends
user $ ./gradlew :paper:shadowJar :velocity:shadowJar
```

Build the GUI resource pack zips and `.sha256` checksums:

```console
user $ ./gradlew :resourcepack:zipPacks
```

Build outputs:

| Artifact | Path |
|---|---|
| Paper / Folia plugin jar | `paper/build/libs/xali-friends-<version>-paper.jar` |
| Velocity plugin jar | `velocity/build/libs/xali-friends-<version>-velocity.jar` |
| Resource pack zips & `.sha256` | `resourcepack/build/libs/friends-packs/` |

## Removal

1. Delete `xali-friends-<version>-paper.jar` (and `xali-friends-<version>-velocity.jar` on Velocity) from `plugins/`.
2. Delete `plugins/XaliFriends/menus/` (or unregister those menus in XaliMenu) to prevent XaliMenu from reporting missing `xalifriends:*` actions, catalogs, and conditions.
3. Data directories (`plugins/XaliFriends/`, `plugins/xalifriends/`) and database tables (`xalifriends_player`, `xalifriends_friend`, `xalifriends_request`, `xalifriends_meta`) remain intact until removed manually.
