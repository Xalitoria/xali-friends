# XaliFriends Resource Packs

Custom GUI textures, button icons, scaled head models, and menu background glyphs for [XaliFriends](../README.md), targeting Minecraft `26.1`–`26.4` (pack formats `84`–`104`).

For server setup, automatic `packs.handler` downloads, and glyph/menu reference, see **[Menus and Resource Packs](../wiki/Menus-and-Resource-Packs.md)** ([Xalitoria Wiki](https://wiki.xalitoria.com/xali-friends/menus-and-resource-packs/)).

## Packs

| Folder | Zip | Target |
|---|---|---|
| `nexo/` | `friends-gui-nexo.zip` | `plugins/Nexo/` (or auto-installed with `packs.handler: nexo`) |
| `itemsadder/` | `friends-gui-itemsadder.zip` | `plugins/ItemsAdder/` (or auto-installed with `packs.handler: itemsadder`) |
| `vanilla/` | `friends-gui-vanilla.zip` | Hosted resource pack (`server.properties`) |

## Building & Publishing

From the workspace root:

```console
user $ ./gradlew :friends:resourcepack:zipPacks
```

Deterministic zips and `.sha256` checksums are written to `build/libs/friends-packs/`. Attach them to a release of [Xalitoria/xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) so servers can download them automatically.

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`../LICENSE`](../LICENSE).
