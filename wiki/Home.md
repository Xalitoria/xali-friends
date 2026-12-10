# XaliFriends

**XaliFriends** is a Folia-safe friend plugin for Paper and Folia 26.2+ with an optional Velocity 4 proxy relay. It replaces FriendSystem 4.9.8, imports old FriendSystem databases automatically, and works with XaliMenu, XaliChat, XaliStaff, PlaceholderAPI, Nexo, ItemsAdder, PremiumVanish, SuperVanish, and ConditionalEvents.

> [!NOTE]
> XaliFriends focuses on friends, status messages, privacy settings, and cross-server online status. It does not include parties or separate block lists. Private-message privacy is controlled through each player's `messages` toggle (`everyone`, `friends`, or `nobody`) when using [XaliChat](https://wiki.xalitoria.com/xali-chat/).

## Features

- **Friends, requests, and favorites** — Add, accept, deny, favorite, or remove online and offline players, with rank-based friend limits and automatic request expiration.
- **Custom status lines** — Players can set a short status up to 64 characters (`/friend status <text>`). XaliFriends stores the trimmed text and treats color codes and tags as plain text when displayed.
- **Seven privacy toggles** — Players control `invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, and `alert` with `/friend toggle` or the settings menu.
- **Friends-only private messages** — Connects to XaliChat to limit private messages to `everyone`, `friends`, or `nobody`, both on one server and across Velocity.
- **Interactive menus and resource packs** — Ships `vanilla` and `nexo` XaliMenu `.conf` layouts plus an automatic HTTPS pack installer for Nexo and ItemsAdder.
- **Velocity and Redis sync** — Shares online status, one-time network join/leave alerts, `/friend jump`, instant cache updates, and a single shared language file across servers.
- **Vanish and XaliStaff support** — Hides vanished staff from friends lists, join/leave alerts, and `/friend jump`, and routes friend alerts to XaliStaff's `friends` channel.
- **Automatic FriendSystem migration** — Upgrades FriendSystem 4.9.8 SQLite, MariaDB, or MySQL databases automatically on first startup.
- **Developer API and ConditionalEvents** — Provides `XaliFriendsApi`, `FriendProfile`, and 9 cancelable Bukkit events.

## Requirements

| Component | Target Platform | Notes |
|---|---|---|
| `xali-friends-<version>-paper.jar` | [Paper](https://papermc.io/downloads/paper) / [Folia](https://papermc.io/software/folia) 26.2+ | Java 25, Folia-safe |
| `xali-friends-<version>-velocity.jar` | [Velocity](https://papermc.io/downloads/velocity) 4.x | Optional; requires modern player info forwarding |
| `net.xalitoria.friends:api` | Paper / Folia 26.2+ | Pure Java/Bukkit API at `https://maven.xali.host/releases` |
| GUI Resource Packs | Minecraft 26.1 – 26.3 (`min_format` `84` – `max_format` `97`) | Hosted in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) |

## Quick Start

1. Put `xali-friends-<version>-paper.jar` into `plugins/` on your Paper or Folia server (and optionally `xali-friends-<version>-velocity.jar` on Velocity).
2. Install **[XaliMenu](https://wiki.xalitoria.com/xali-menu/)** and **PlaceholderAPI** if you want GUI menus, and **[XaliChat](https://wiki.xalitoria.com/xali-chat/)** for friends-only private messages.
3. Start the server once, adjust `database`, `gui`, and `proxy` in `config.yml`, and restart:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   database:
     # Use sqlite for one server, or mariadb/mysql across multiple servers
     type: sqlite
     table-prefix: xalifriends_

   gui:
     # Set false if you only want chat commands (no XaliMenu required)
     enabled: true
     # Menu look: auto, vanilla, or nexo
     style: vanilla

   proxy:
     # Set true behind Velocity with modern forwarding enabled
     enabled: false
   ```

4. Try it in-game:

   ```text
   /friend                  # Open the friends menu (or see help if gui.enabled is false)
   /friend add Alex         # Send a friend request
   /friend toggle messages  # Cycle private messages (nobody -> friends -> everyone)
   /friend list             # View your friends list in chat
   ```

   **What you see in-game:**

   ```text
   (/friend opens the friends menu)

   > /friend add Alex
   Friend request sent to Alex.

   > /friend toggle messages
   Private messages: No One

   > /friend list
   XALIFRIENDS > Friends (Page 1/1)
   ★ Steve - Online on Survival
   - Jordan - Last seen: 2026-04-12 18:40:12
   ```

   *(New players start with `messages` set to `everyone`, so toggling once switches it to `No One`.)*

> [!WARNING]
> Back up any database containing **FriendSystem 4.9.8** tables before starting XaliFriends. On first startup, XaliFriends copies those old tables into its own format and drops the legacy tables once copying finishes. See [Network and Migration](Network-and-Migration#migrating-from-friendsystem).

## Documentation

| Page | Covers |
|---|---|
| [Installation](Installation) | Requirements, optional plugins, installing jars, database setup, Velocity forwarding secret, and building from source. |
| [Configuration](Configuration) | Starter configs and full setting reference for Paper `config.yml`, Velocity `config.yml`, language files, limits, Redis, and webhooks. |
| [Commands and Permissions](Commands-and-Permissions) | Command examples, Paper and Velocity commands, setting shorthands, permissions, and LuckPerms setup. |
| [Menus and Resource Packs](Menus-and-Resource-Packs) | Default `xalifriends:*` menus, `vanilla` and `nexo` styles, automatic pack installer, glyphs, and custom XaliMenu extensions. |
| [Placeholders](Placeholders) | `%xfriends_...%` PlaceholderAPI placeholders with scoreboard, menu, and chat examples, plus language placeholders. |
| [Network and Migration](Network-and-Migration) | Velocity proxy relay, Redis sync, and migrating from FriendSystem 4.9.8. |
| [Public API](Public-API) | Gradle/Maven setup, `XaliFriendsApi`, `FriendProfile`, 9 Bukkit events, ConditionalEvents recipes, and Folia thread safety. |
| [Troubleshooting](Troubleshooting) | Clear fixes for proxy sync, vanish, menus, resource packs, config backups, and migration issues. |

## External Resources

- **GitHub**: [Xalitoria/xali-friends](https://github.com/Xalitoria/xali-friends) ([Releases](https://github.com/Xalitoria/xali-friends/releases), [Issues](https://github.com/Xalitoria/xali-friends/issues), [License](https://github.com/Xalitoria/xali-friends/blob/main/LICENSE))
- **GUI Resource Packs**: [Xalitoria/xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) ([Releases](https://github.com/Xalitoria/xali-friends-resourcepack/releases))
- **Maven Repository**: [maven.xali.host/releases](https://maven.xali.host/releases) (`net.xalitoria.friends:api`)
- **Documentation**: [PaperMC Docs](https://docs.papermc.io/paper/), [Velocity Docs](https://docs.papermc.io/velocity/), [PlaceholderAPI Wiki](https://wiki.placeholderapi.com/), [Nexo Docs](https://docs.nexomc.com/), [ItemsAdder Docs](https://itemsadder.devs.beer/), [ConditionalEvents Wiki](https://ajneb97.gitbook.io/conditionalevents/)
