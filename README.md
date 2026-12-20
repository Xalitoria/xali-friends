# XaliFriends

**XaliFriends** is a Folia-safe friends plugin for Paper, Folia, and Velocity networks. Players can manage friend lists, send requests, favorite friends, jump to friends' servers, adjust privacy settings, browse XaliMenu GUIs with optional custom icons, and migrate existing data from FriendSystem.

**AI assistance:** We use AI to help write code, tests, and docs. A human carefully reviews and tests everything before release.

> [!WARNING]
> **0.x.x — Early Development:** XaliFriends is on `0.8.1` and in active development. Configs, commands, APIs, and saved data can change between minor updates. Back up your server and check the release notes or commit log before updating.

## Documentation

Read the full guides on the **[Xalitoria Wiki](https://wiki.xalitoria.com/xali-friends/)**, or browse the Markdown sources in [`wiki/`](wiki/):

- [Home](wiki/Home.md) — overview and quick start
- [Installation](wiki/Installation.md) — Paper, Folia, and Velocity setup
- [Configuration](wiki/Configuration.md) — `config.yml`, storage, limits, and webhooks
- [Menus and Resource Packs](wiki/Menus-and-Resource-Packs.md) — XaliMenu GUIs and optional Nexo/ItemsAdder pack (see [`resourcepack/`](resourcepack/README.md))
- [Network and Migration](wiki/Network-and-Migration.md) — Velocity relay, Redis sync, and FriendSystem import
- [Commands and Permissions](wiki/Commands-and-Permissions.md) — commands, aliases, and permission nodes
- [Placeholders](wiki/Placeholders.md) — PlaceholderAPI (`%xfriends_...%`) and language placeholders
- [Public API](wiki/Public-API.md) — `net.xalitoria.friends:api` (`0.8.1`, `MPL-2.0`)
- [Troubleshooting](wiki/Troubleshooting.md) — common fixes and diagnostics

## Features

- **Cross-server friend network:** online status, join/leave alerts, favorites, and `/friend jump` across Velocity servers.
- **Privacy controls:** toggle friend requests, private messages (with XaliChat), server jumping, and online visibility.
- **GUIs and custom art:** shipped XaliMenu menus plus an optional resource pack for Nexo, ItemsAdder, or vanilla servers.
- **Migration and webhooks:** import from FriendSystem and integrate external tools via signed HTTP webhooks.

## Requirements

- **Server:** Paper or Folia `26.2+` on **Java 25** (Velocity `4.x` optional for network sync).
- **Optional integrations:** XaliMenu, XaliChat, XaliStaff, PlaceholderAPI, Nexo, ItemsAdder, PremiumVanish, SuperVanish, ConditionalEvents.

## Public API

Add `net.xalitoria.friends:api:0.8.1` as `compileOnly` (never shade it). See [Public API](wiki/Public-API.md).

## Building

From the workspace root (see [`../README.md`](../README.md)):

```console
user $ scripts/xali build friends --jar
```

Paper and Velocity jars are written to `build/libs/friends/`.

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`LICENSE`](LICENSE). The `api` module is licensed under the **Mozilla Public License Version 2.0** (`MPL-2.0`), see [`api/LICENSE`](api/LICENSE).
