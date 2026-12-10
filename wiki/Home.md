# XaliFriends

**XaliFriends** is a Folia-safe friend system for Paper and Folia 26.x with an optional Velocity 4 proxy relay. It replaces FriendSystem 4.9.8, migrates legacy FriendSystem databases automatically, and integrates with XaliMenu, XaliChat, XaliStaff, PlaceholderAPI, Nexo, ItemsAdder, PremiumVanish, SuperVanish, and ConditionalEvents.

> [!NOTE]
> XaliFriends handles friendships, status lines, privacy toggles, and cross-server presence only. Parties and separate block or ignore lists are not included; private-message access is controlled by each player's `messages` setting (`everyone`, `friends`, or `nobody`) through XaliChat.

## Features

- **Friends, requests, and favorites** — Add, accept, deny, or remove players by username or UUID, including offline players. Supports accepting or denying all requests at once, starring favorites to list them first, per-group friend limits, and optional request expiration.
- **Status lines** — Players set a plain-text status up to 64 characters with `/friend status <text>`. Formatting codes and tags are stripped before display in menus and placeholders.
- **Per-player privacy settings** — Seven toggles (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, and `alert`) controlled through `/friend toggle` or the settings menu. Any setting can be locked to its default via permissions.
- **Friends-only private messages** — Hooks XaliChat's `PrivateMessageGate` so players choose who may message them (`everyone`, `friends`, or `nobody`) on single servers or across a network.
- **Interactive menus and GUI packs** — Ships `xalifriends:*` XaliMenu `.conf` menus in `vanilla` and `nexo` styles, native input prompts (dialogs, anvils, and Bedrock forms), and an automatic HTTPS pack installer for Nexo and ItemsAdder.
- **Velocity network sync** — Tracks online presence and server names across the network, sends one join/leave alert per network session, delivers requests and removals immediately, enables `/friend jump <friend>`, and optionally syncs one master language file from Velocity to every Paper server.
- **Redis sync and webhooks** — Supports optional Redis pub/sub for instant cache refreshes and shared language files, outgoing webhooks (JSON or Discord embeds), and an authenticated incoming HTTP API.
- **Vanish and XaliStaff support** — Respects PremiumVanish (including layered visibility levels), SuperVanish, and standard `vanished` metadata in lists, menus, tab-completion, alerts, and `/friend jump`. Routes friend alerts to XaliStaff's `friends` channel for modded clients.
- **FriendSystem 4.9.8 migration** — Converts legacy `player`, `friend` (including `isFavourite`), and `request` tables from SQLite, MariaDB, or MySQL into XaliFriends' binary-UUID schema on startup.
- **Public API and ConditionalEvents** — Exposes `net.xalitoria.friends.XaliFriendsApi`, `FriendProfile`, and 9 cancellable Bukkit events for Java, Kotlin, and ConditionalEvents.

## Platform Support

| Component | Target Platform | Notes |
|---|---|---|
| `xali-friends-<version>-paper.jar` | Paper / Folia 26.x (`api-version: 26.2`) | Java 25, `folia-supported: true` |
| `xali-friends-<version>-velocity.jar` | Velocity 4.x | Optional; requires modern player info forwarding |
| `net.xalitoria.friends:api` | Paper / Folia 26.x | Pure Java/Bukkit API at `https://maven.xali.host/releases` |
| GUI Resource Packs | Minecraft 26.1 – 26.3 (`pack_format` 84–97) | Published in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) |

## Quick Start

1. Place `xali-friends-<version>-paper.jar` in `plugins/` on Paper or Folia (and optionally `xali-friends-<version>-velocity.jar` in `plugins/` on Velocity).
2. Install **XaliMenu** and **PlaceholderAPI** for GUI menus, and **XaliChat** for friends-only private messages.
3. Start the server once to generate `plugins/XaliFriends/config.yml`, `plugins/XaliFriends/language/en-us.yml`, and (when XaliMenu and PlaceholderAPI are installed) `plugins/XaliFriends/menus/*.conf`.
4. Configure `database` (`sqlite`, `mariadb`, or `mysql`) in `plugins/XaliFriends/config.yml` and restart.
5. Run `/friend` in game to open the friends menu, or `/friend help` to list commands.

> [!WARNING]
> Back up any database containing **FriendSystem 4.9.8** tables before starting XaliFriends. Legacy tables are migrated on first startup and dropped once copying succeeds. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

## Wiki Pages

| Page | Contents |
|---|---|
| [Installation](Installation) | Requirements, optional integrations, jar installation, database setup, Velocity forwarding secret, and building from source. |
| [Configuration](Configuration) | Example configs and full key reference for Paper `config.yml`, Velocity `config.yml`, language files, limits, Redis, and webhooks. |
| [Commands and Permissions](Commands-and-Permissions) | Common command examples, Paper and Velocity commands, setting shorthands, permission nodes, and a LuckPerms setup. |
| [Menus and Resource Packs](Menus-and-Resource-Packs) | Shipped `xalifriends:*` menus, `vanilla` and `nexo` styles, automatic pack installer, glyphs, and custom XaliMenu extensions. |
| [Placeholders](Placeholders) | `%xfriends_...%` PlaceholderAPI placeholders with scoreboard/menu/chat examples, plus internal language placeholders. |
| [Network and Migration](Network-and-Migration) | Velocity proxy relay, Redis sync, and migrating from FriendSystem 4.9.8. |
| [Public API](Public-API) | Gradle/Maven setup, `XaliFriendsApi`, `FriendProfile`, 9 Bukkit events, ConditionalEvents recipes, and Folia thread safety. |
| [Troubleshooting](Troubleshooting) | Cause-and-fix reference for proxy sync, vanish, menus, resource packs, config errors, and migration issues. |
