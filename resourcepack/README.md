# Friend GUI packs

**The friend GUI packs** hold the custom textures, button icons, scaled head models, and menu background glyphs for [XaliFriends](../README.md). They are ported from `resources/friendsystem/Resourcepack` (at the workspace root) to Minecraft 26.x, built as zip files, and kept separate from the plugin jars.

## Which zip do I use?

- **Using Nexo?** Use `friends-gui-nexo.zip` — or let XaliFriends install it automatically by setting `packs.handler: nexo` in `config.yml`.
- **Using ItemsAdder?** Use `friends-gui-itemsadder.zip` — or let XaliFriends install it automatically with `packs.handler: itemsadder`.
- **No resource pack plugin?** Use `friends-gui-vanilla.zip`, host it on a web server, and set it in `server.properties`.

## Contents

- [Installation](#installation): [Packs](#packs), [Building](#building), [Publishing](#publishing)
- [Configuration](#configuration): [Glyphs](#glyphs)
- [Technical details (pack formats)](#technical-details-pack-formats): [Pack formats](#pack-formats), [Nexo and ViaVersion](#nexo-and-viaversion)
- [What changed from the original](#what-changed-from-the-original)
- [Troubleshooting](#troubleshooting)
- [Development](#development)
- [See also](#see-also)
- [External resources](#external-resources)
- [License](#license)

## Installation

### Packs

There is one pack per place it can be installed:

| Folder | Zip | Goes |
|---|---|---|
| `vanilla` | `friends-gui-vanilla.zip` | A resource pack: host it and set it in `server.properties`, or send it from a plugin. |
| `nexo` | `friends-gui-nexo.zip` | Unpacked into `plugins/Nexo` (`items/xalifriends.yml`, `glyphs/xalifriends.yml`, `pack/external_packs/xalifriends/`). |
| `itemsadder` | `friends-gui-itemsadder.zip` | Unpacked into `plugins/ItemsAdder` (`contents/xalifriends/`). |

XaliFriends can install the Nexo and ItemsAdder packs itself, see
[The resource pack](../README.md#the-resource-pack). The vanilla pack is installed by hand.

### Building

```console
user $ ./gradlew :friends:resourcepack:zipPacks
```

The zips, and a `.sha256` beside each, are written to `build/libs/friends-packs`. The same files make the same zip, so a
checksum changes only when a pack does.

### Publishing

Attach the zips and their `.sha256` files to a release of the public repository
[Xalitoria/xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) (the plugin's own repository is
private, and a server downloads without signing in). XaliFriends downloads them from the latest release when `packs.handler`
in its `config.yml` is `nexo` or `itemsadder` (the default is `none`, which downloads nothing); `packs.url` is
`https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download`.

## Configuration

### Glyphs

All three packs store their background textures under `textures/ui/` in the `xalifriends` namespace. How you reference them depends on your pack plugin:

- **Nexo:** Uses the `xfriends_` prefix in `glyphs/xalifriends.yml` (written as `<glyph:xfriends_id>`, since Nexo glyph IDs have no namespace).
- **ItemsAdder:** Uses the `xalifriends` namespace (`font_images` in `contents/xalifriends/configs/xalifriends.yml`), written as `:xalifriends:id:` or `<glyph:xalifriends:id>`.
- **Vanilla pack:** Has no named IDs, only the raw Unicode characters listed below.

| Nexo glyph | ItemsAdder font image | Character | Background | Shipped Nexo menus that draw it |
|---|---|---|---|---|
| `xfriends_friends` | `xalifriends:friends` | `ᛧ` | Friend list | `xalifriends:friends` |
| `xfriends_profile` | `xalifriends:profile` | `᛫` | A friend's profile | `xalifriends:profile`, `xalifriends:remove` |
| `xfriends_requests` | `xalifriends:requests` | `᛬` | Friend requests | `xalifriends:requests` |
| `xfriends_settings_1` | `xalifriends:settings_1` | `᛭` | Settings, page 1 (alerts, requests, notifications, private messages) | `xalifriends:settings-1` |
| `xfriends_settings_2` | `xalifriends:settings_2` | `ᛸ` | Settings, page 2 (online time, server, jumping) | `xalifriends:settings-2` |
| `xfriends_settings_1_teleport` | `xalifriends:settings_1_teleport` | `ᛴ` | Settings, page 1 labeled "teleport requests" instead of jumping | none |
| `xfriends_change_status` | `xalifriends:change_status` | `ᛨ` | Anvil screen for changing the status | none |

## Technical details (pack formats)

You only need this section if you support older Minecraft versions with ViaVersion/ViaBackwards or build custom pack overlays — standard 26.x servers work out of the box.

### Pack formats

The resource pack format of 26.1 (and its patches) is 84.0, 26.2 is 88.0, 26.3 is 97.1, and 26.4 (including 26.4.1) is
104.0. The vanilla pack sets `"min_format": 84, "max_format": 104` and nothing else (`pack_format` and `supported_formats`
are refused beside them from format 65 on), which covers all four.

One pack is enough because what it depends on is the same in all of them. The client jars of 26.1, 26.2, 26.3 and 26.4.1
were compared, and these are identical: `items/paper.json`, `items/player_head.json`, `models/item/generated.json`,
`models/item/template_skull.json`, the `range_dispatch` item model and its `custom_model_data` property, the font and
atlas formats, and the pack metadata codec (only an error message in the codec differs). Models look their textures up
in the `items` atlas first and then in `blocks`, from 26.1 through 26.4 alike.

Nexo and ItemsAdder write their own `pack.mcmeta` with overlays per format when they build the pack (Nexo has
`nexo_26_1`, `nexo_26_2` and `nexo_26_3`, ItemsAdder `ia_overlay_26_1_plus` and `ia_overlay_26_2_plus`), so the formats
are theirs to handle there, see [Nexo and ViaVersion](#nexo-and-viaversion).

To check a new Minecraft version, read `pack_version` in the `version.json` inside its client jar and compare the files
listed above.

### Nexo and ViaVersion

This is read from Nexo 1.29.1 (decompiled) and checked by running it on a 26.2 Folia server, with and without
ViaVersion and ViaBackwards 5.12.2.

- **The format range.** Without Via, Nexo's `pack.mcmeta` covers the server's format upward (88-199 on 26.2). With
  ViaVersion installed, Nexo asks Via for the oldest and newest client it accepts and widens the range to match
  (`ClientPackFormats`), but never below format 46 (1.21.4), the first with `items/*.json`: on the test server the range
  came out as 46-199. Clients older than 1.21.4 are not covered by Nexo's pack, whatever Via lets in.
- **The overlays.** Nexo adds one overlay per format step (`nexo_1_21_1` to `nexo_26_3`) and puts into each what that
  version needs differently (the tripwire blockstate and the atlases, in 26.x). `Pack.generation.skip_unsupported_overlays`
  drops those outside the range. Everything else stays at the root, in the newest layout. A pack that gets merged in
  keeps its own overlays, and entries that are not Nexo's are kept in `pack.mcmeta`.
- **Imports (pack merge order):** Nexo builds its final pack in layers: DefaultPack/RequiredPack → `plugins/Nexo/pack/external_packs/` (sorted by leading number, then name) → ModelEngine → `from_location` / `from_url` → `plugins/Nexo/pack/` → Nexo's own items, glyphs, and sounds. Each import's `pack.mcmeta` range is replaced by Nexo's range while keeping its overlays. Keeping the friends pack inside `external_packs/` ensures Nexo's range stays in charge instead of being overwritten by a top-level `plugins/Nexo/pack/pack.mcmeta`.
- **Per-player packs.** `multipack.yml` can send template packs (`plugins/Nexo/pack/template_packs/<id>`) next to the
  main one, optional per player with `/nexo multipack`, or `required: true` for all. The friend pack is not one: it is
  part of the main pack.
- **Older clients (ViaBackwards).** Nexo turns item models of an older layout into the current one when it reads them,
  and can turn them back into `overrides` for formats below 1.21.4 (`LegacyItemOverridesConverter`), but its range never
  goes that low, so that code does not run. It does not rewrite a model that exists in the current layout only.

That last point matters for the two scaled head item definitions (`xalifriends:little_head` and `xalifriends:big_head`). They
use the special model `player_head`, which exists from format 63 (1.21.6). Formats 46-62 (1.21.4 and 1.21.5) call it
`head` with `"kind": "player"`; this was read from the client jars of 1.21.4, 1.21.5, 1.21.6, 1.21.8, 1.21.9 and
1.21.11. The Nexo pack therefore keeps all of its resource pack files in a single external pack at
`pack/external_packs/xalifriends` (with `assets/xalifriends/` alongside its `pack.mcmeta` and the `xalifriends_1_21_4` overlay for
formats 46-62). Nexo merges `pack/external_packs` (`Pack.import.external_packs: true`, the default) before
`pack/assets/` and before generating item models and glyphs, keeps the overlay in its `pack.mcmeta`, and leaves
`plugins/Nexo/pack/assets/` untouched for server-specific overrides.

The vanilla pack does not have this overlay: it starts at format 84 and promises nothing below that. Nothing else in it
differs by format: `range_dispatch` on `custom_model_data` and the `items` atlas are the same from 1.21.4.

> [!NOTE]
> No 1.21.4 or 1.21.5 client was available, so the overlay is checked as data (the tests compare it with the root file)
> and not on a client. ItemsAdder was not examined for Via.

## What changed from the original

- **`pack.mcmeta`**: `pack_format: 15` became the format range above.
- **Item models**: `models/item/paper.json` and `models/item/player_head.json` picked a model by `overrides` on
  `custom_model_data`, which the game has ignored since 1.21.4. `items/paper.json` and `items/player_head.json` now do
  it with a `range_dispatch` on `minecraft:custom_model_data` (thresholds 3700-3722 for the buttons including
  `toggle_gray`, `add`, `back`, and `change_status`, and 5000 and 10050 for the heads) and set `oversized_in_gui: true`
  so the 2x2 big head and multi-slot buttons are not clipped to a 16x16 slot in Minecraft 1.21.6+/26.x. The vanilla
  definition is the fallback. The legacy `models/item` and `models/block` files are gone.
- **Heads**: the two head variants are `special` models on the base models `xalifriends:item/little_head` and `big_head`,
  which now hold only their `display` transform. The original also had an override for `skeleton_skull` (5050) pointing
  at a model that was never in the pack, so it was not carried over.
- **Namespace and atlas**: all custom textures, models, and dedicated `item_model` definitions live under the `xalifriends`
  namespace across all three packs (`buttons/generated/`, `buttons/items/`, and `ui/`; the legacy `required/` folder is
  gone — the transparent hitbox icon lives at `buttons/generated/empty.png`, and vanilla's negative-shift glyphs use
  Minecraft's native `space` font provider instead of a bitmap hack). In the vanilla pack, `atlases/items.json` adds the
  `buttons/` directory source and `assets/xalifriends/items/` exposes direct `xalifriends:<id>` item models alongside
  the `custom_model_data` dispatch in `assets/minecraft/items/{paper,player_head}.json`.
- **Nexo**: the Oraxen folder became Nexo's own layout. Every item sets `Components.item_model: nexo:<id>` (so no
  `custom_model_data` fallback on `minecraft:paper` is needed even when `Pack.generation.prefer_item_models` is disabled
  in Nexo's `settings.yml`); the nine wide buttons (`friend_accept`, `friend_add`, `friend_back`, `friend_change_status`,
  `friend_deny`, `friend_invite`, `friend_jump`, `friend_send`, `friend_teleport`) also set `Pack.oversized_in_gui: true`
  so they render unclipped in 1.21.6+/26.x.
  Scaled player heads use dedicated `item_model` definitions (`xalifriends:little_head` and `xalifriends:big_head` under
  `assets/xalifriends/items/`, plus their `xalifriends_1_21_4` overlay) instead of overriding `minecraft:player_head` with
  `custom_model_data`. All resource pack assets live together under `pack/external_packs/xalifriends/assets/xalifriends/` (zero
  files under `assets/minecraft/`); only Nexo's YAML definitions (`items/xalifriends.yml` and `glyphs/xalifriends.yml`) sit at
  the top of `plugins/Nexo/`. Item ids are the original's with a `friend_` prefix (`friend_like`, `friend_empty`, ...),
  so they do not clash with other Nexo items.
- **ItemsAdder**: moved from the original's `friendsystem` namespace to `xalifriends` (`contents/xalifriends/`, config in `configs/xalifriends.yml`), with matching `buttons/` and `ui/` paths so glyphs and items use `xalifriends:<id>` without needing a prefix.
- **No party**: the original's party screens (the `party` and `member` glyphs) are gone, and so are the two backgrounds with a
  party button or a party setting. `xfriends_friends` (`xalifriends:friends`) and `xfriends_settings_2` (`xalifriends:settings_2`) are the original's `friends_no_party` and `settings2_no_party`.
- **Glyphs:**
  - Renamed across all packs, see [Glyphs](#glyphs).
  - Backgrounds are cropped tightly to the menu frame (`176x236` at `height: 236, ascent: 27` for six-row chests, and `176x182` at `height: 182, ascent: 30` for `change_status`, shifted `-8` pixels left).
  - Interactive buttons (`back`, `change_status`, page arrows) are now real menu items instead of being baked into the background images.
  - Font names: vanilla puts glyphs in `minecraft:default`, **Nexo puts them in `nexo:default`** (so raw JSON text needs `"font": "nexo:default"`), and ItemsAdder uses its own font too.

## Troubleshooting

### The icons are missing in game

Reload the plugin that serves the pack (`/nexo reload`, `/iazip`) and have the client download the pack again. For the
vanilla pack, check that `server.properties` (or the plugin that sends it) points at the current zip and its checksum.

### The pack installer reports a checksum mismatch

The `.sha256` file and the zip come from different builds. Rebuild with `zipPacks` and upload both files of the same run
to the release.

### Limits

- No client was available, so what is checked is the structure, not how it looks. Nexo and ItemsAdder were run with the
  packs on a 26.2 server and generated their packs without complaints, and the vanilla pack is checked by the tests.
- The `itemsadder` folder is ported from the original's (moved into the `xalifriends` namespace), which ItemsAdder handles for 26.x. Its `big_head` and `little_head` models are leftovers that no item uses.
- Packs per client version, and detecting the client's version, are not supported.

## Development

```console
user $ ./gradlew :friends:resourcepack:test
```

`Packs` in `friends/resourcepack/test` checks that:

- every JSON file reads, and the format range covers every 26.x pack version;
- nothing of the legacy layout is left, item definitions pick models that exist, models find their textures in an atlas,
  glyphs point at textures and language files are flat;
- the Nexo and ItemsAdder items, models and glyphs have their files, the Nexo glyphs are the vanilla ones, every Nexo
  asset lives under `pack/external_packs/xalifriends/assets/xalifriends/` (no `assets/minecraft/` overrides), all three
  packs share the exact same `xalifriends` texture set (with no `required/` folder), and the Nexo
  `xalifriends_1_21_4` head overlay matches `assets/xalifriends/items/{little_head,big_head}.json` for clients that call the
  model `head`.

The folders are the sources: edit them, rebuild the zips and attach the new zips to a release.

## See also

- [XaliFriends](../README.md) — the plugin that uses the packs and installs them
- [XaliMenu](../../menu/README.md) — the menus that draw with the glyphs
- [Root README](../../README.md) — the workspace

## External resources

- [Resource pack format](https://minecraft.wiki/w/Resource_pack#Contents) — the pack formats per Minecraft version
- [Nexo](https://docs.nexomc.com/) and [ItemsAdder](https://itemsadder.devs.beer/) — the plugins that serve the packs

## License

Copyright (C) 2026 Xalitoria. Licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`), see [`../LICENSE`](../LICENSE).
