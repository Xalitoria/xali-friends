# Menus and Resource Packs

With **XaliMenu** (0.8.0+) and **PlaceholderAPI** installed, XaliFriends provides interactive friend menus with paged catalogs, native text input prompts (dialogs on Java 1.21.6+, anvils on older Java clients, forms on Bedrock), and optional custom GUI resource packs for Nexo, ItemsAdder, or vanilla hosting.

## Shipped Menus (`xalifriends:*`)

XaliFriends writes its default menu files into `plugins/XaliFriends/menus/` and registers that folder with XaliMenu under the `xalifriends` namespace:

| Menu ID | File | Purpose | Styles |
|---|---|---|---|
| `xalifriends:friends` | `friends.conf` | Main friend list opened by `/friend` (`gui.menu`). | `vanilla`, `nexo` |
| `xalifriends:requests` | `requests.conf` | Pending incoming friend requests with accept/deny controls. | `vanilla`, `nexo` |
| `xalifriends:profile` | `profile.conf` | Selected friend's profile (favorite, jump, remove). | `vanilla`, `nexo` |
| `xalifriends:remove` | `remove.conf` | Confirmation screen before removing a friend. | `vanilla`, `nexo` |
| `xalifriends:settings-1` | `settings-1.conf` | Personal privacy and notification settings (page 1). | `vanilla`, `nexo` |
| `xalifriends:settings-2` | `settings-2.conf` | Second settings page matching the Nexo GUI resource pack. | `nexo` only |

> [!NOTE]
> XaliFriends writes a shipped menu file **only when it is missing** (`gui.write-menus: true`). Once a `.conf` file exists, it belongs to you and is never overwritten on startup or plugin updates. Edit it directly (or through XaliMenu's web editor on XaliMenu 0.10.0+) and run `/xmenu reload`.

### Menu Styles (`vanilla` vs `nexo`)

`gui.style` in `config.yml` controls which style XaliFriends writes for missing or reset menus:

- **`auto`** *(default)* — Uses `nexo` when `packs.handler` is `nexo`, otherwise `vanilla`.
- **`vanilla`** — Plain Minecraft items requiring no resource pack.
- **`nexo`** — Uses the friend GUI resource pack's custom backgrounds (`<white><shift:-18><glyph:xfriends_*></white>`), `nexo:friend_*` button items, and scaled `player_head` item models (`friends:little_head`, `friends:big_head`), while keeping clean `bedrock` titles for Geyser players.

If a player lacks `xalifriends.toggle.<setting>`, both shipped settings menus display a non-clickable locked indicator (`nexo:friend_toggle_gray` in `nexo` style, `gray_dye` in `vanilla` style) showing the server default.

### Resetting Shipped Menus

To switch styles or restore the default shipped menus, run:

```console
user $ /friend admin menus reset [auto|vanilla|nexo] [menu]
```

Examples:
- `/friend admin menus reset` — Resets all menus in the currently configured style.
- `/friend admin menus reset nexo` — Rewrites all menus in the `nexo` style.
- `/friend admin menus reset vanilla` — Rewrites all menus in the `vanilla` style (and sets aside `settings-2.conf` as `settings-2.conf.bak`).
- `/friend admin menus reset profile` or `/friend admin menus reset nexo profile` — Resets only `profile.conf`.

Every replaced file is backed up beside the new file as `<name>.conf.bak` (one backup per menu), and XaliMenu automatically reloads the `xalifriends` folder.

> [!TIP]
> Earlier versions of XaliFriends wrote `friends.conf`, `friends-requests.conf`, `friend-profile.conf`, `friends-remove.conf`, `friends-settings-1.conf`, and `friends-settings-2.conf` directly into `plugins/XaliMenu/menus/`. Those files are no longer used; XaliFriends logs a warning on startup if any remain so you can delete them and set `gui.menu: xalifriends:friends`.

## XaliMenu Extensions

You can build completely custom menus in XaliMenu using the catalogs, conditions, actions, completers, and activator registered by XaliFriends.

### Catalogs (`pages.catalog`)

| Catalog | Settings | Element Values |
|---|---|---|
| `xalifriends:friends` | `filter`: `all` (default), `online`, `offline`, or `favorites`. | `name`, `uuid`, `status`, `online`, `state`, `seen`, `last_seen` (date, `Hidden`, or `Never`), `server`, `jumpable`, `since`, `favorite`, `star` (`"★ "` for favorites, empty otherwise). Values are plain text (shown verbatim by XaliMenu). |
| `xalifriends:requests` | `repeat`: `1` to `9` (default `1`); repeats each request so a `pages.matrix` row can hold a player head plus multi-slot accept/deny buttons. | `name`, `uuid`, `date`. |

### Conditions (`view` / `require`)

| Condition | Keys | True When |
|---|---|---|
| `xalifriends:setting` | `setting` (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`; shorthands accepted), `value` (`on`/`off`, or `everyone`/`friends`/`nobody` for `messages`; defaults to `on` or `friends`). | The viewer's effective setting matches `value`. |
| `xalifriends:has-requests` | *(none)* | The viewer has at least one pending friend request. |
| `xalifriends:selected` | `check`: `present`, `favorite`, `jumpable`, or `online`. | The friend selected for `xalifriends:profile` satisfies `check`. |

### Actions

All mutating actions check `xalifriends.friend`, resolve placeholders on the player's owning Folia thread, execute off-thread, and run `after` back on the player's thread. Valid `after` values are `refresh` (default; `close` for `jump`), `close`, `none`, or `open:<menu>`.

| Action | Keys | Description |
|---|---|---|
| `xalifriends:add` | `player` (name or UUID; supports `{input}`), optional `after` | Sends a friend request. |
| `xalifriends:accept` | `player` (UUID, name, or `all`), optional `after` | Accepts one or all pending requests. |
| `xalifriends:deny` | `player` (UUID, name, or `all`), optional `after` | Denies one or all pending requests. |
| `xalifriends:remove` | `player`, optional `after` | Removes a friend. |
| `xalifriends:favorite` | `player`, optional `state` (`true`/`false`/`on`/`off`), optional `after` | Toggles or explicitly sets favorite status. |
| `xalifriends:jump` | `player`, optional `after` (default `close`) | Jumps to the friend's Velocity server. |
| `xalifriends:toggle` | `setting` (canonical key or shorthand), optional `value`, optional `after` | Toggles, cycles, or sets a personal setting. |
| `xalifriends:status` | `text` (empty clears status; supports `{input}`), optional `after` | Updates or clears the player's status line. |
| `xalifriends:clear-status` | optional `after` | Clears the player's status line. |
| `xalifriends:select` | `player` (UUID or name, e.g. `{uuid}`) or legacy `place` (1-based) | Selects a friend for `xalifriends:profile` (runs immediately). |
| `xalifriends:page` | `list` (`friends` or `requests`), optional `move` (`next`, `previous`, or `first`) | Turns pages in legacy placeholder-based menus (runs immediately). |

```hocon
click.left.actions = [
  { type = "xalifriends:accept", player = "{uuid}" }
]
click.any.actions = [
  { type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:xalifriends:friends" }
]
```

### Completers and Activator

**Tab-completers** for custom XaliMenu command arguments (for example, `suggest = "@xalifriends:friends"`):

| Completer | Suggests |
|---|---|
| `xalifriends:friends` | The viewer's friends. |
| `xalifriends:requests` | `all` plus players with a pending incoming request to the viewer. |
| `xalifriends:settings` | Canonical setting names (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`). |

**Activator** (`open-with = [{ type = "xalifriends:request" }]`):

- Fires when a player receives a new friend request.
- Optional setting: `from` (case-insensitive player name filter).
- Exposes `{from}`, `{sender}`, `{from_uuid}`, and `{sender_uuid}` to the opened menu.

## Resource Packs

The GUI menu backgrounds, button icons, and scaled head models live in the separate [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) repository (source in [resourcepack/README.md](https://github.com/Xalitoria/xali-friends/blob/main/resourcepack/README.md)). Three pack variants are built as deterministic zips:

| Variant | Zip File | Destination |
|---|---|---|
| **Vanilla** | `friends-gui-vanilla.zip` | Host manually and reference in `server.properties` or a pack-sending plugin. |
| **Nexo** | `friends-gui-nexo.zip` | Unpacked into `plugins/Nexo/` (`items/friends.yml`, `glyphs/friends.yml`, `pack/external_packs/friends/`). |
| **ItemsAdder** | `friends-gui-itemsadder.zip` | Unpacked into `plugins/ItemsAdder/` (`contents/xalifriends/`). |

### Automatic Pack Installer (Nexo & ItemsAdder)

Configure `packs` in `plugins/XaliFriends/config.yml`:

```yaml
packs:
  handler: nexo       # none (default), nexo, or itemsadder
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install:
    - friends-gui
```

On startup (after Nexo or ItemsAdder has enabled) and on `/friend admin pack update`:

1. XaliFriends fetches `<url>/friends-gui-<handler>.zip.sha256` off the main thread.
2. If the checksum differs from the marker stored in `plugins/XaliFriends/packs/`, it downloads `<url>/friends-gui-<handler>.zip`, verifies its SHA-256 hash, blocks any path-traversal entries, and unpacks it into `plugins/Nexo/` or `plugins/ItemsAdder/`.
3. Reload your pack plugin afterwards (`/nexo reload` for Nexo, `/iazip` for ItemsAdder).

> [!NOTE]
> `packs.url` must start with `https://`. If your pack release is hosted privately, point `packs.url` at a public or accessible HTTPS mirror hosting both the `.zip` and `.zip.sha256` files from the same build.

### Background Glyphs

| Nexo Glyph (`<glyph:id>`) | ItemsAdder Font Image | Character | Background | Used By Shipped Nexo Menus |
|---|---|---|---|---|
| `xfriends_friends` | `xalifriends:friends` | `ᛧ` | Friend list | `xalifriends:friends` |
| `xfriends_profile` | `xalifriends:profile` | `᛫` | Friend profile | `xalifriends:profile`, `xalifriends:remove` |
| `xfriends_requests` | `xalifriends:requests` | `᛬` | Friend requests | `xalifriends:requests` |
| `xfriends_settings_1` | `xalifriends:settings_1` | `᛭` | Settings page 1 (jumping) | `xalifriends:settings-1` |
| `xfriends_settings_2` | `xalifriends:settings_2` | `ᛸ` | Settings page 2 | `xalifriends:settings-2` |
| `xfriends_settings_1_teleport` | `xalifriends:settings_1_teleport` | `ᛴ` | Settings page 1 ("teleport requests" label) | *(optional)* |
| `xfriends_change_status` | `xalifriends:change_status` | `ᛨ` | Anvil screen for status editing | *(optional)* |

### Minecraft Versions & ViaVersion Notes

- **Vanilla pack:** Declares `"min_format": 84, "max_format": 97`, covering Minecraft 26.1 (84.0), 26.2 (88.0), and 26.3 (97.1), with `range_dispatch` on `minecraft:custom_model_data` and `oversized_in_gui: true` for wide buttons and 2×2 heads.
- **Nexo pack:** Uses `Components.item_model: nexo:<id>`, `Pack.oversized_in_gui: true` on wide buttons, and dedicated head definitions (`friends:little_head`, `friends:big_head`) inside `pack/external_packs/friends/` (zero overrides under `assets/minecraft/`). Includes a `friends_1_21_4` overlay (pack formats 46–62) so ViaBackwards clients on 1.21.4–1.21.5 still render scaled player heads cleanly alongside 1.21.6+ and 26.x clients.
- **ItemsAdder pack:** Uses the `xalifriends` namespace (`contents/xalifriends/`), avoiding conflicts with other packs.
