# Installation

This guide covers requirements, installing XaliFriends on Paper/Folia and Velocity, database setup, Velocity modern forwarding, and building from source.

## Requirements

### Core Requirements

- **Server:** Paper or Folia 26.x (`api-version: 26.2`, `folia-supported: true`).
- **Java:** Java 25.
- **Proxy (optional):** Velocity 4.x with modern player info forwarding enabled.

### Optional Plugin Integrations

XaliFriends runs standalone with zero required plugins — all `/friend` text commands work out of the box. Installing any of the plugins below enables additional features automatically:

| Plugin | Load Order | Purpose |
|---|---|---|
| **XaliMenu** (0.8.0+; 0.10.0+ for web editor) | Loads before XaliFriends | Provides the `xalifriends:*` GUI menus, catalogs, conditions, actions, completers, and the `xalifriends:request` activator. Without it, `/friend` prints help text. |
| **PlaceholderAPI** | Loads before XaliFriends | Registers the `%xfriends_...%` expansion read by XaliMenu menus and ConditionalEvents. Required alongside XaliMenu for the GUI menus. |
| **XaliChat** | Loads before XaliFriends | Hooks XaliChat's `PrivateMessageGate` to enforce each player's `messages` privacy setting (`everyone`, `friends`, or `nobody`) and reads network online status when running without the Velocity jar. |
| **XaliStaff** | Loads before XaliFriends | Declares the `friends` channel and routes join/leave and request notifications into it for players using the XaliStaff client mod. |
| **PremiumVanish** / **SuperVanish** | Loads before XaliFriends | Hides vanished staff from friends lists, join/leave notices, tab-completion, and `/friend jump`. PremiumVanish also hooks on Velocity for cross-server layered vanish checks. |
| **ConditionalEvents** | Any | Lets server admins react to or cancel any of the 9 Bukkit events in `net.xalitoria.friends.event.*`. |
| **Nexo** / **ItemsAdder** | Loads before XaliFriends | Target plugins for the automatic GUI [resource pack](Menus-and-Resource-Packs#resource-packs) installer (`packs.handler`). |

## Installing the Jars

### Paper / Folia Servers

1. Download `xali-friends-<version>-paper.jar` from [Releases](https://github.com/Xalitoria/xali-friends/releases) (or build from source).
2. Drop the jar into each backend server's `plugins/` directory.
3. Start the server once to generate `plugins/XaliFriends/config.yml`, `plugins/XaliFriends/language/en-us.yml`, and (if XaliMenu and PlaceholderAPI are installed) `plugins/XaliFriends/menus/*.conf`.
4. Stop the server, edit `plugins/XaliFriends/config.yml` as needed (especially `database` for multi-server networks), and start the server again.

> [!IMPORTANT]
> If your database contains tables from **FriendSystem 4.9.8**, back up your database before starting XaliFriends. On the first startup that detects legacy `player`, `friend`, and `request` tables, XaliFriends migrates their contents into `xalifriends_*` tables and drops the legacy tables. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

### Velocity Proxy (Optional)

1. Download `xali-friends-<version>-velocity.jar` from [Releases](https://github.com/Xalitoria/xali-friends/releases).
2. Place the jar in your Velocity proxy's `plugins/` directory.
3. Start Velocity once to create `plugins/xalifriends/config.yml` and `plugins/xalifriends/language/en-us.yml`.
4. Ensure modern forwarding is configured identically on Velocity and every Paper server (see [Velocity Forwarding Secret](#velocity-forwarding-secret)).

## Database Setup

XaliFriends uses Exposed over **SQLite** (default for single-server setups), **MariaDB**, or **MySQL** (recommended for multi-server networks).

### Single Server (SQLite)

No extra configuration is required. By default, XaliFriends creates `plugins/XaliFriends/xalifriends.db` with foreign keys enabled.

### Multi-Server Network (MariaDB / MySQL)

Point every Paper server in your network at the same MariaDB or MySQL database in `plugins/XaliFriends/config.yml`:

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
> Always set `database.type: mariadb` when connecting to a MariaDB server (especially MariaDB 11+). The MySQL Connector/J driver queries `INFORMATION_SCHEMA` metadata that MariaDB does not expose and fails on startup.

XaliFriends automatically creates four tables using your `table-prefix` (default `xalifriends_`):

- `<prefix>player` — Player UUIDs (16-byte binary), last known usernames (with indexed lowercase lookup), status, last-seen timestamp, and privacy settings.
- `<prefix>friend` — One row per friendship (ordered low UUID / high UUID) with per-side favorite flags and friendship start timestamp.
- `<prefix>request` — Pending friend requests with creation timestamps.
- `<prefix>meta` — Schema/migration lock and completion metadata.

## Velocity Forwarding Secret

The Paper and Velocity plugins exchange HMAC-SHA256 signed messages over the `xalifriends:main` plugin channel using Velocity's modern forwarding secret.

1. In Velocity's `velocity.toml`, enable modern forwarding and confirm your secret file:
   ```toml
   player-info-forwarding-mode = "modern"
   forwarding-secret-file = "forwarding.secret"
   ```
   *(Velocity also honors the `VELOCITY_FORWARDING_SECRET` environment variable.)*
2. On every Paper/Folia backend server, enable Velocity modern forwarding in `config/paper-global.yml` with the exact same secret:
   ```yaml
   proxies:
     velocity:
       enabled: true
       online-mode: true
       secret: "<exact contents of Velocity's forwarding.secret>"
   ```
3. Keep `proxy.enabled: true` (the default) in each Paper server's `plugins/XaliFriends/config.yml`.

If the secret is missing or does not match, Paper falls back to standalone mode while Velocity drops unsigned or mismatched frames.

## Building from Source

XaliFriends builds with the repository Gradle wrapper (Gradle 9.9.2, Kotlin 2.4.21, Java 25):

```console
user $ git clone https://github.com/Xalitoria/xali-friends.git
user $ cd xali-friends
user $ ./gradlew :paper:shadowJar :velocity:shadowJar
```

To also build the GUI resource pack zips and `.sha256` checksums:

```console
user $ ./gradlew :resourcepack:zipPacks
```

Build outputs:

| Artifact | Location |
|---|---|
| Paper / Folia plugin jar | `paper/build/libs/xali-friends-<version>-paper.jar` |
| Velocity plugin jar | `velocity/build/libs/xali-friends-<version>-velocity.jar` |
| Resource pack zips & `.sha256` | `resourcepack/build/libs/friends-packs/` |

## Removal

1. Delete `xali-friends-<version>-paper.jar` (and `xali-friends-<version>-velocity.jar` on Velocity) from `plugins/`.
2. Remove `plugins/XaliFriends/menus/` (or unregister them in XaliMenu); otherwise XaliMenu reports broken `xalifriends:*` actions, catalogs, and conditions on startup.
3. Data directories (`plugins/XaliFriends/`, `plugins/xalifriends/`) and database tables (`xalifriends_player`, `xalifriends_friend`, `xalifriends_request`, `xalifriends_meta`) remain intact until you remove them manually.
