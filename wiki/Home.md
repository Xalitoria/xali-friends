# XaliFriends

**XaliFriends** is a Folia-safe friend system for Paper and Folia 26.x with an optional Velocity 4 proxy relay. It replaces FriendSystem 4.9.8, migrates existing FriendSystem databases into a compact schema, and integrates with the rest of the Xali plugin suite (XaliMenu, XaliChat, XaliStaff) as well as PlaceholderAPI, Nexo, ItemsAdder, PremiumVanish, SuperVanish, and ConditionalEvents.

> [!NOTE]
> XaliFriends focuses strictly on friendships, status lines, privacy controls, and cross-server presence. Parties and separate block/ignore lists are not part of XaliFriends — private-message restrictions are handled through the per-player `messages` privacy setting (`everyone`, `friends`, or `nobody`) with XaliChat.

## Key Features

- **Friends, requests, and favorites** — Send, accept, or deny friend requests by username or UUID (including offline players), accept or deny all pending requests at once, star favorites so they appear first, set optional per-group friend limits, and optionally expire stale requests.
- **Status lines** — Players set a plain-text status up to 64 characters (`/friend status <text>`) displayed in menus and placeholders with player-supplied formatting safely stripped.
- **Per-player privacy and notification toggles** — Seven granular settings (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, and `alert`) controlled by `/friend toggle` or the settings menu, each individually lockable via permissions.
- **Friends-only private messages (XaliChat)** — Integrates with XaliChat's `PrivateMessageGate` so players choose who can message them (`everyone`, `friends`, or `nobody`) across single or multi-server setups.
- **Interactive menus and GUI resource packs (XaliMenu)** — Ships customizable `xalifriends:*` XaliMenu `.conf` files in both `vanilla` and `nexo` styles, native dialogs/anvils/Bedrock forms, and an automatic HTTPS resource pack installer for Nexo and ItemsAdder.
- **Velocity network sync and jumping** — Tracks cross-server online presence, shows which server friends are on, delivers cross-server requests/removals and single network-wide join/leave alerts, enables `/friend jump <friend>`, and optionally pushes a single master language file from Velocity to every Paper server.
- **Optional Redis sync and authenticated webhooks** — Supports instant cross-server cache invalidation and shared locales over Redis, plus authenticated outgoing webhooks (JSON/Discord) and an incoming HTTP query/action API.
- **Vanish and XaliStaff awareness** — Respects PremiumVanish (including layered visibility levels), SuperVanish, and generic `vanished` metadata across lists, menus, tab-completion, join/leave notices, and `/friend jump`, and routes friend notifications to XaliStaff's `friends` channel for modded clients.
- **One-time FriendSystem 4.9.8 migration** — Automatically converts legacy `player`, `friend` (including `isFavourite`), and `request` tables from SQLite or MySQL/MariaDB into XaliFriends' binary-UUID schema.
- **Java/Bukkit Public API and ConditionalEvents** — Provides `net.xalitoria.friends.XaliFriendsApi`, `FriendProfile`, and 9 cancellable Bukkit events usable from Java, Kotlin, or ConditionalEvents.

## Platform Support

| Component | Target Platform | Runtime / Notes |
|---|---|---|
| `xali-friends-<version>-paper.jar` | Paper / Folia 26.x (`api-version: 26.2`) | Java 25, Folia-safe (`folia-supported: true`) |
| `xali-friends-<version>-velocity.jar` | Velocity 4.x | Optional; requires modern player info forwarding |
| `net.xalitoria.friends:api` | Paper / Folia 26.x | Pure Java/Bukkit API published to `https://maven.xali.host/releases` |
| GUI Resource Packs | Minecraft 26.1 – 26.3 (`pack_format` 84–97) | Separate zips in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) |

## Quick Start

1. Place `xali-friends-<version>-paper.jar` in your Paper or Folia server's `plugins/` folder (and optionally `xali-friends-<version>-velocity.jar` in Velocity's `plugins/` folder).
2. Install **XaliMenu** and **PlaceholderAPI** if you want the `/friend` GUI menus; install **XaliChat** if you want friends-only private messaging.
3. Start the server once to generate `plugins/XaliFriends/config.yml`, `plugins/XaliFriends/language/en-us.yml`, and (when XaliMenu and PlaceholderAPI are present) `plugins/XaliFriends/menus/*.conf`.
4. Configure your database (`sqlite`, `mariadb`, or `mysql`) in `config.yml` and restart.
5. Run `/friend` in game to open the friends menu, or `/friend help` to view available commands.

> [!WARNING]
> If your database currently holds tables from **FriendSystem 4.9.8**, back up your database before starting XaliFriends for the first time. XaliFriends migrates the legacy tables on startup and drops them once the copy succeeds. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

## Wiki Pages

| Page | Description |
|---|---|
| [Installation](Installation) | Server requirements, optional integrations, Paper and Velocity installation, database and forwarding-secret setup, and building from source. |
| [Configuration](Configuration) | Complete reference for Paper `config.yml`, `language/<lang>.yml`, Velocity `config.yml`, privacy defaults, limits, Redis, and webhooks. |
| [Commands and Permissions](Commands-and-Permissions) | All player and admin commands, aliases, setting shorthands, and permission nodes with defaults and lock behavior. |
| [Menus and Resource Packs](Menus-and-Resource-Packs) | Shipped `xalifriends:*` XaliMenu files, `vanilla` vs `nexo` styles, resource pack auto-installer, glyphs, and custom menu extensions. |
| [Placeholders](Placeholders) | All `%xfriends_...%` PlaceholderAPI placeholders and internal message placeholders (`SafeFiller`, `Recipient`, `State`, `StringList`). |
| [Network and Migration](Network-and-Migration) | Velocity proxy relay architecture, signed plugin messaging, Redis sync, and migrating databases from FriendSystem 4.9.8. |
| [Public API](Public-API) | Maven/Gradle dependency setup, `XaliFriendsApi`, `FriendProfile`, all 9 Bukkit events, ConditionalEvents recipes, and Folia thread-safety rules. |
| [Troubleshooting](Troubleshooting) | Diagnosing and fixing proxy sync, vanish visibility, menu and resource pack issues, migration errors, and database problems. |
