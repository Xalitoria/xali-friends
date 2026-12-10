# Menus and Resource Packs

With **XaliMenu** (0.8.0+) and **PlaceholderAPI** installed, XaliFriends provides paged interactive menus, native text prompts (dialogs on Java 1.21.6+, anvils on older Java clients, forms on Bedrock), and optional GUI resource packs for Nexo, ItemsAdder, or vanilla hosting.

## Shipped Menus (`xalifriends:*`)

XaliFriends writes its default menu files to `plugins/XaliFriends/menus/` and registers the folder in XaliMenu under the `xalifriends` namespace:

| Menu ID | File | Purpose | Styles |
|---|---|---|---|
| `xalifriends:friends` | `friends.conf` | Main friend list opened by `/friend` (`gui.menu`). | `vanilla`, `nexo` |
| `xalifriends:requests` | `requests.conf` | Incoming friend requests with accept/deny buttons. | `vanilla`, `nexo` |
| `xalifriends:profile` | `profile.conf` | Selected friend profile (favorite, jump, remove). | `vanilla`, `nexo` |
| `xalifriends:remove` | `remove.conf` | Confirmation screen before removing a friend. | `vanilla`, `nexo` |
| `xalifriends:settings-1` | `settings-1.conf` | Personal privacy and notification toggles (page 1). | `vanilla`, `nexo` |
| `xalifriends:settings-2` | `settings-2.conf` | Second settings page matching the Nexo GUI pack. | `nexo` only |

> [!NOTE]
> Shipped menus are written only when missing (`gui.write-menus: true`). Existing `.conf` files are never overwritten on startup or plugin updates. Edit them directly (or through XaliMenu's web editor on XaliMenu 0.10.0+) and run `/xmenu reload`.

### Menu Styles (`vanilla` vs `nexo`)

`gui.style` in `plugins/XaliFriends/config.yml` controls which theme is written for missing or reset menus:

- **`auto`** *(default)* — Writes `nexo` when `packs.handler` is `nexo`, otherwise `vanilla`.
- **`vanilla`** — Uses standard Minecraft items with no resource pack required.
- **`nexo`** — Uses custom backgrounds (`<white><shift:-8><glyph:xfriends_*></white>`), `nexo:friend_*` buttons, and scaled `player_head` models (`xalifriends:little_head`, `xalifriends:big_head`), keeping plain `bedrock` titles for Geyser clients.

When a player lacks `xalifriends.toggle.<setting>`, both settings menus display a non-clickable locked icon (`nexo:friend_toggle_gray` in `nexo`, `gray_dye` in `vanilla`) showing the server default.

### Resetting Shipped Menus

To switch styles or restore default menus:

```text
/friend admin menus reset [auto|vanilla|nexo] [menu]
```

Examples:
- `/friend admin menus reset` — Resets all menus in the configured style.
- `/friend admin menus reset nexo` — Rewrites all menus in `nexo` style.
- `/friend admin menus reset vanilla` — Rewrites all menus in `vanilla` style (and moves `settings-2.conf` to `settings-2.conf.bak`).
- `/friend admin menus reset profile` or `/friend admin menus reset nexo profile` — Resets only `profile.conf`.

Replaced files are backed up as `<name>.conf.bak`, and XaliMenu reloads the `xalifriends` folder automatically.

> [!TIP]
> Older versions placed `friends.conf`, `friends-requests.conf`, `friend-profile.conf`, `friends-remove.conf`, `friends-settings-1.conf`, and `friends-settings-2.conf` directly in `plugins/XaliMenu/menus/`. Those files are unused; XaliFriends logs a warning on startup if any remain so they can be deleted and `gui.menu` set to `xalifriends:friends`.

## XaliMenu Extensions

Custom XaliMenu `.conf` files can use all catalogs, conditions, actions, completers, and the activator registered by XaliFriends.

### Catalogs (`pages.catalog`)

| Catalog | Settings | Element Values |
|---|---|---|
| `xalifriends:friends` | `filter`: `all` (default), `online`, `offline`, or `favorites`. | `name`, `uuid`, `status`, `online`, `state`, `seen`, `last_seen` (date, `Hidden`, or `Never`), `server`, `jumpable`, `since`, `favorite`, `star` (`"★ "` for favorites, empty otherwise). Values are plain text (shown verbatim). |
| `xalifriends:requests` | `repeat`: `1` to `9` (default `1`); repeats each entry so one `pages.matrix` row can hold a player head plus multi-slot accept/deny buttons. | `name`, `uuid`, `date`. |

### Conditions (`view` / `require`)

| Condition | Keys | True When |
|---|---|---|
| `xalifriends:setting` | `setting` (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`; shorthands accepted), `value` (`on`/`off`, or `everyone`/`friends`/`nobody` for `messages`; defaults to `on` or `friends`). | Viewer's effective setting matches `value`. |
| `xalifriends:has-requests` | *(none)* | Viewer has at least one pending friend request. |
| `xalifriends:selected` | `check`: `present`, `favorite`, `jumpable`, or `online`. | Selected friend in `xalifriends:profile` satisfies `check`. |

### Actions

Mutating actions verify `xalifriends.friend`, resolve placeholders on the player's owning Folia thread, execute off-thread, and run `after` back on the player's thread. Valid `after` values: `refresh` (default; `close` for `jump`), `close`, `none`, or `open:<menu>`.

| Action | Keys | Behavior |
|---|---|---|
| `xalifriends:add` | `player` (name or UUID; supports `{input}`), optional `after` | Sends a friend request. |
| `xalifriends:accept` | `player` (UUID, name, or `all`), optional `after` | Accepts one or all pending requests. |
| `xalifriends:deny` | `player` (UUID, name, or `all`), optional `after` | Denies one or all pending requests. |
| `xalifriends:remove` | `player`, optional `after` | Removes a friend. |
| `xalifriends:favorite` | `player`, optional `state` (`true`/`false`/`on`/`off`), optional `after` | Toggles or sets favorite status. |
| `xalifriends:jump` | `player`, optional `after` (default `close`) | Sends the player to the friend's Velocity server. |
| `xalifriends:toggle` | `setting` (canonical key or shorthand), optional `value`, optional `after` | Toggles, cycles, or sets a personal setting. |
| `xalifriends:status` | `text` (empty clears status; supports `{input}`), optional `after` | Sets or clears the player's status line. |
| `xalifriends:clear-status` | optional `after` | Clears the player's status line. |
| `xalifriends:select` | `player` (UUID or name, e.g. `{uuid}`) or legacy `place` (1-based) | Selects a friend for `xalifriends:profile` (immediate). |
| `xalifriends:page` | `list` (`friends` or `requests`), optional `move` (`next`, `previous`, or `first`) | Turns pages in legacy placeholder-based menus (immediate). |

**File:** `plugins/XaliFriends/menus/custom.conf` (action snippet)
```hocon
# Accept a request from the xalifriends:requests catalog
click.left.actions = [
  { type = "xalifriends:accept", player = "{uuid}" }
]

# Remove the selected friend and reopen the main list
click.any.actions = [
  { type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:xalifriends:friends" }
]

# Cycle private-message privacy (nobody -> friends -> everyone)
click.any.actions = [
  { type = "xalifriends:toggle", setting = "messages", after = "refresh" }
]
```

### Completers and Activator

**Tab-completers** for custom XaliMenu command arguments (for example, `suggest = "@xalifriends:friends"`):

| Completer | Suggestions |
|---|---|
| `xalifriends:friends` | Viewer's friends. |
| `xalifriends:requests` | `all` plus players with a pending incoming request to the viewer. |
| `xalifriends:settings` | Canonical setting names (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`). |

**Activator** — Opens a menu automatically when a player receives a friend request:

**File:** `plugins/XaliFriends/menus/request-popup.conf` (activator snippet)
```hocon
open-with = [
  { type = "xalifriends:request" }
]
```

- Optional key: `from` (case-insensitive sender name filter).
- Exposes `{from}`, `{sender}`, `{from_uuid}`, and `{sender_uuid}` to the opened menu.

## Resource Packs

GUI backgrounds, button textures, and scaled head models live in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack) (source documentation in [resourcepack/README.md](https://github.com/Xalitoria/xali-friends/blob/main/resourcepack/README.md)). Three zip variants are provided:

| Variant | Zip File | Destination |
|---|---|---|
| **Vanilla** | `friends-gui-vanilla.zip` | Host manually and reference in `server.properties` or a pack-sending plugin. |
| **Nexo** | `friends-gui-nexo.zip` | Unpacked into `plugins/Nexo/` (`items/xalifriends.yml`, `glyphs/xalifriends.yml`, `pack/external_packs/xalifriends/`). |
| **ItemsAdder** | `friends-gui-itemsadder.zip` | Unpacked into `plugins/ItemsAdder/` (`contents/xalifriends/`). |

### Automatic Pack Installer (Nexo and ItemsAdder)

**File:** `plugins/XaliFriends/config.yml`
```yaml
packs:
  handler: nexo       # none (default), nexo, or itemsadder
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install:
    - friends-gui
```

On startup (after Nexo or ItemsAdder enables) and on `/friend admin pack update`:

1. Fetches `<url>/friends-gui-<handler>.zip.sha256` off-thread.
2. Compares the hash against `plugins/XaliFriends/packs/`; if changed, downloads `<url>/friends-gui-<handler>.zip`, verifies SHA-256, rejects path-traversal entries, and unpacks into `plugins/Nexo/` or `plugins/ItemsAdder/`.
3. Reload the pack plugin afterwards (`/nexo reload` for Nexo, `/iazip` for ItemsAdder).

> [!NOTE]
> `packs.url` must start with `https://`. Self-hosted mirrors must serve both `.zip` and `.zip.sha256` from the same build.

### Background Glyphs

| Nexo Glyph (`<glyph:id>`) | ItemsAdder Font Image | Character | Background | Used By Shipped Nexo Menus |
|---|---|---|---|---|
| `xfriends_friends` | `xalifriends:friends` | `ᛧ` | Friend list | `xalifriends:friends` |
| `xfriends_profile` | `xalifriends:profile` | `᛫` | Friend profile | `xalifriends:profile`, `xalifriends:remove` |
| `xfriends_requests` | `xalifriends:requests` | `᛬` | Friend requests | `xalifriends:requests` |
| `xfriends_settings_1` | `xalifriends:settings_1` | `᛭` | Settings page 1 (alerts, requests, notifications, messages) | `xalifriends:settings-1` |
| `xfriends_settings_2` | `xalifriends:settings_2` | `ᛸ` | Settings page 2 (online time, server, jumping) | `xalifriends:settings-2` |
| `xfriends_settings_1_teleport` | `xalifriends:settings_1_teleport` | `ᛴ` | Settings page 1 ("teleport requests" label) | *(optional)* |
| `xfriends_change_status` | `xalifriends:change_status` | `ᛨ` | Anvil screen for status editing | *(optional)* |

### Minecraft Versions and ViaVersion Notes

- **Vanilla pack:** Declares `"min_format": 84, "max_format": 97` for Minecraft 26.1 (84.0), 26.2 (88.0), and 26.3 (97.1), using `range_dispatch` on `minecraft:custom_model_data` and `oversized_in_gui: true` for wide buttons and 2×2 heads.
- **Nexo pack:** Uses `Components.item_model: nexo:<id>`, `Pack.oversized_in_gui: true` on wide buttons, and dedicated head models (`xalifriends:little_head`, `xalifriends:big_head`) inside `pack/external_packs/xalifriends/assets/xalifriends/` with no overrides under `assets/minecraft/`. Includes an `xalifriends_1_21_4` overlay (pack formats 46–62) so ViaBackwards 1.21.4–1.21.5 clients render scaled heads alongside 1.21.6+ and 26.x clients.
- **ItemsAdder pack:** Uses the `xalifriends` namespace (`contents/xalifriends/`) to avoid conflicts with other packs.
