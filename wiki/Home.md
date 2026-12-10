# XaliFriends

**XaliFriends** is a Folia-safe friend system for Paper and Folia 26.x with an optional Velocity 4 proxy relay. It replaces FriendSystem 4.9.8, migrates legacy FriendSystem databases automatically, and integrates with XaliMenu, XaliChat, XaliStaff, PlaceholderAPI, Nexo, ItemsAdder, PremiumVanish, SuperVanish, and ConditionalEvents.

> [!NOTE]
> XaliFriends handles friendships, status lines, privacy toggles, and cross-server presence only. Parties and separate block or ignore lists are not included; private-message access is controlled by each player's `messages` setting (`everyone`, `friends`, or `nobody`) through XaliChat.

## Features

- **Friends, requests, and favorites** — Add, accept, deny, star, or remove online and offline players, with per-group friend limits and request expiry.
- **Status lines** — Plain-text statuses up to 64 characters (`/friend status <text>`); formatting codes are stripped automatically.
- **Per-player privacy** — Seven toggles (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`) via `/friend toggle` or the settings GUI.
- **Friends-only PMs** — Hooks XaliChat's `PrivateMessageGate` (`everyone`, `friends`, or `nobody`) locally or across Velocity.
- **Menus and GUI packs** — Ships `vanilla` and `nexo` XaliMenu `.conf` menus with automatic HTTPS pack installation for Nexo and ItemsAdder.
- **Velocity & Redis sync** — Cross-server presence, single network join/leave alerts, `/friend jump`, instant cache invalidation, and shared language files.
- **Vanish & XaliStaff** — Respects PremiumVanish levels and SuperVanish across lists, alerts, and jumps; routes alerts to XaliStaff's `friends` channel.
- **FriendSystem 4.9.8 migration** — Automatic one-time migration of legacy SQLite, MariaDB, or MySQL tables into binary-UUID tables on startup.
- **API & ConditionalEvents** — Exposes `XaliFriendsApi`, `FriendProfile`, and 9 cancellable Bukkit events.

## Platform Support

| Component | Target Platform | Notes |
|---|---|---|
| `xali-friends-<version>-paper.jar` | [Paper](https://papermc.io/downloads/paper) / [Folia](https://papermc.io/software/folia) 26.x (`api-version: 26.2`) | Java 25, `folia-supported: true` |
| `xali-friends-<version>-velocity.jar` | [Velocity](https://papermc.io/downloads/velocity) 4.x | Optional; requires modern player info forwarding |
| `net.xalitoria.friends:api` | Paper / Folia 26.x | Pure Java/Bukkit API at `https://maven.xali.host/releases` |
| GUI Resource Packs | Minecraft 26.1 – 26.3 (`pack_format` 84–97) | Published in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) |

## Quick Start

1. Place `xali-friends-<version>-paper.jar` in `plugins/` on Paper or Folia (and optionally `xali-friends-<version>-velocity.jar` on Velocity).
2. Install **XaliMenu** and **PlaceholderAPI** for GUI menus, and **XaliChat** for friends-only private messages.
3. Start the server once, configure `database` and `proxy` in `config.yml`, and restart:

**File:** `plugins/XaliFriends/config.yml`
```yaml
database:
  type: sqlite           # Use mariadb or mysql across multiple servers
  table-prefix: xalifriends_

menu:
  enabled: true
  style: vanilla         # vanilla or nexo

proxy:
  enabled: false         # Set true behind Velocity with modern forwarding
```

4. Test in game:

```text
/friend                  # Open the friends menu (or list in chat)
/friend add Alex         # Send a friend request
/friend toggle messages  # Cycle everyone -> friends -> nobody
```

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

## External Resources

- **GitHub**: [Xalitoria/xali-friends](https://github.com/Xalitoria/xali-friends) ([Releases](https://github.com/Xalitoria/xali-friends/releases), [Issues](https://github.com/Xalitoria/xali-friends/issues), [License](https://github.com/Xalitoria/xali-friends/blob/main/LICENSE))
- **GUI Resource Packs**: [Xalitoria/xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) ([Releases](https://github.com/Xalitoria/xali-friends-resourcepack/releases))
- **Maven Repository**: [maven.xali.host/releases](https://maven.xali.host/releases) (`net.xalitoria.friends:api`)
- **Documentation**: [PaperMC Docs](https://docs.papermc.io/paper/), [Velocity Docs](https://docs.papermc.io/velocity/), [PlaceholderAPI Wiki](https://wiki.placeholderapi.com/), [Nexo Docs](https://docs.nexomc.com/), [ItemsAdder Docs](https://itemsadder.devs.beer/), [ConditionalEvents Wiki](https://ajneb97.gitbook.io/conditionalevents/)
