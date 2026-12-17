# Menus and Resource Packs

Install **[XaliMenu](https://wiki.xalitoria.com/xali-menu/)** (`0.8.0+`) and **PlaceholderAPI** to unlock paged menus and optional GUI resource packs for Nexo, ItemsAdder, or vanilla hosting. XaliFriends also includes clean text prompts: native dialogs on Minecraft Java Edition `1.21.6+`, anvils on older Java versions, and Bedrock forms via Geyser.

## Shipped Menus (`xalifriends:*`)

XaliFriends writes its default menu files to `plugins/XaliFriends/menus/` and registers them with XaliMenu under the `xalifriends` namespace:

| Menu ID | File | Purpose | Styles |
|---|---|---|---|
| `xalifriends:friends` | `friends.conf` | Main friend list opened by `/friend` (`gui.menu`). | `vanilla`, `nexo` |
| `xalifriends:requests` | `requests.conf` | Incoming friend requests with accept and deny buttons. | `vanilla`, `nexo` |
| `xalifriends:profile` | `profile.conf` | Selected friend profile (favorite, jump, remove). | `vanilla`, `nexo` |
| `xalifriends:remove` | `remove.conf` | Confirmation screen before removing a friend. | `vanilla`, `nexo` |
| `xalifriends:settings-1` | `settings-1.conf` | Personal privacy and alert toggles (page 1). | `vanilla`, `nexo` |
| `xalifriends:settings-2` | `settings-2.conf` | Second settings page matching the Nexo GUI pack. | `nexo` only |

> [!NOTE]
> Default menus are written only when missing (`gui.write-menus: true`). Your edits to existing `.conf` files are never overwritten on startup or updates. Edit them directly (or in XaliMenu's web editor on XaliMenu `0.10.0+`) and run `/xmenu reload`.

### Menu Styles: Vanilla vs. Nexo

`gui.style` in `plugins/XaliFriends/config.yml` picks which theme is written for missing or reset menus:

- **`auto`** *(default)* — Writes `nexo` when `packs.handler` is `nexo`, otherwise `vanilla`.
- **`vanilla`** — Uses regular Minecraft items and needs no resource pack.
- **`nexo`** — Uses custom background glyphs (`<white><shift:-8><glyph:xfriends_*></white>`), `nexo:friend_*` buttons, and scaled `player_head` models (`xalifriends:little_head`, `xalifriends:big_head`), while keeping plain `bedrock` titles for Geyser players.

When a player lacks `xalifriends.toggle.<setting>`, both settings menus show a non-clickable locked icon (`nexo:friend_toggle_gray` in `nexo`, `gray_dye` in `vanilla`) displaying the server default.

### Resetting Shipped Menus

Switch styles or restore default menus with:

```text
/friend admin menus reset [auto|vanilla|nexo] [menu]
```

Examples:

- `/friend admin menus reset` — Resets every menu in your configured style.
- `/friend admin menus reset nexo` — Rewrites all menus in `nexo` style.
- `/friend admin menus reset vanilla` — Rewrites all menus in `vanilla` style (and backs up `settings-2.conf` to `settings-2.conf.bak`).
- `/friend admin menus reset profile` or `/friend admin menus reset nexo profile` — Resets only `profile.conf`.

Replaced files are backed up as `<name>.conf.bak`, and XaliMenu reloads the `xalifriends` folder right away.

> [!TIP]
> Older versions put `friends.conf`, `friends-requests.conf`, `friend-profile.conf`, `friends-remove.conf`, `friends-settings-1.conf`, and `friends-settings-2.conf` in `plugins/XaliMenu/menus/`. The five `friends-*` / `friend-*` files are ignored now, though `friends.conf` still opens if `gui.menu` is set to `friends`. Make sure `gui.menu` is `xalifriends:friends`, back up any custom edits, and delete the old files.

## XaliMenu Extensions

You can build your own custom XaliMenu `.conf` menus using every catalog, condition, action, tab-completer, and activator registered by XaliFriends.

### Custom Menu Example

This custom menu lists your online friends using `xalifriends:friends` and shows a requests bell whenever you have pending invites (`xalifriends:has-requests`):

**File:** `plugins/XaliMenu/menus/quick-friends.conf`
```hocon
title = "&8Online Friends &7({page}/{pages})"
size = 45
refresh = 5s

matrix {
  cells = ["#########", "#xxxxxxx#", "#xxxxxxx#", "#xxxxxxx#", "#########"]
  map { "#" = border }
}

pages {
  catalog { type = "xalifriends:friends", filter = "online" }
  layout = ["#########", "#xxxxxxx#", "#xxxxxxx#", "#xxxxxxx#", "#########"]
  cell = "x"
  item {
    material = "player_head"
    skull = "{name}"
    name = "&a{star}{name}"
    lore = [
      "&7Status: &f{status}",
      "&7Server: &b{server}",
      "",
      "&eLeft-click &7to jump to server",
      "&dRight-click &7to view profile"
    ]
    click.left.actions = [{ type = "xalifriends:jump", player = "{uuid}" }]
    click.right.actions = [
      { type = "xalifriends:select", player = "{uuid}" },
      { type = "open", menu = "xalifriends:profile" }
    ]
  }
  empty {
    material = "gray_dye"
    name = "&7No friends are online right now."
  }
}

items {
  border { material = "gray_stained_glass_pane", name = " " }
  requests-alert {
    material = "bell"
    slot = 40
    priority = -1
    view.require = [{ condition { type = "xalifriends:has-requests" } }]
    name = "&ePending Requests &7(%xfriends_requests%)"
    lore = ["&7Click to accept or deny requests."]
    update = true
    click.any.actions = [{ type = "open", menu = "xalifriends:requests" }]
  }
}
```

### Catalogs (`pages.catalog`)

| Catalog | Settings | Element Fields |
|---|---|---|
| `xalifriends:friends` | `filter`: `all` (default), `online`, `offline`, or `favorites`. | `name`, `uuid`, `status`, `online`, `state`, `seen`, `last_seen` (date, `Hidden`, or `Never`), `server`, `jumpable`, `since`, `favorite`, `star` (`"★ "` for favorites, empty otherwise). All values are shown as plain text. |
| `xalifriends:requests` | `repeat`: `1` to `9` (default `1`); repeats each entry so one `pages.matrix` row can hold a player head plus multi-slot accept/deny buttons. | `name`, `uuid`, `date`. |

### Conditions (`view` / `require`)

| Condition | Keys | True When |
|---|---|---|
| `xalifriends:setting` | `setting` (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`; shorthands work), `value` (`on`/`off`, or `everyone`/`friends`/`nobody` for `messages`; defaults to `on` or `everyone`). | The player's active setting matches `value`. |
| `xalifriends:has-requests` | *(none)* | The player has at least one pending friend request. |
| `xalifriends:selected` | `check`: `present`, `favorite`, `jumpable`, or `online`. | The friend selected for `xalifriends:profile` matches `check`. |

### Actions

Actions that change friend data check `xalifriends.friend`, run in the background so gameplay stays smooth, and then run `after`. Valid `after` values: `refresh` (default; `close` for `jump`), `close`, `none`, or `open:<menu>`.

| Action | Keys | Behavior |
|---|---|---|
| `xalifriends:add` | `player` (name or UUID; supports `{input}`), optional `after` | Sends a friend request. |
| `xalifriends:accept` | `player` (UUID, name, or `all`), optional `after` | Accepts one or all pending requests. |
| `xalifriends:deny` | `player` (UUID, name, or `all`), optional `after` | Denies one or all pending requests. |
| `xalifriends:remove` | `player`, optional `after` | Removes a friend. |
| `xalifriends:favorite` | `player`, optional `state` (`true`/`false`/`on`/`off`), optional `after` | Toggles or sets favorite status. |
| `xalifriends:jump` | `player`, optional `after` (default `close`) | Sends the player to the friend's Velocity server. |
| `xalifriends:toggle` | `setting` (full name or shorthand), optional `value`, optional `after` | Toggles, cycles, or sets a personal setting. |
| `xalifriends:status` | `text` (empty clears status; supports `{input}`), optional `after` | Sets or clears the player's status line. |
| `xalifriends:clear-status` | optional `after` | Clears the player's status line. |
| `xalifriends:select` | `player` (UUID or name, such as `{uuid}`) or legacy `place` (1-based) | Selects a friend for `xalifriends:profile` right away. |
| `xalifriends:page` | `list` (`friends` or `requests`), optional `move` (`next`, `previous`, or `first`) | Turns pages in legacy placeholder-based menus. |

Example item buttons using these actions:

**File:** `plugins/XaliFriends/menus/custom.conf` *(separate item snippets)*
```hocon
items {
  # Accept a request from the xalifriends:requests catalog
  accept-btn {
    material = "lime_dye"
    name = "&aAccept"
    click.left.actions = [
      { type = "xalifriends:accept", player = "{uuid}" }
    ]
  }

  # Remove the selected friend and return to the main list
  remove-btn {
    material = "barrier"
    name = "&cRemove Friend"
    click.any.actions = [
      { type = "xalifriends:remove", player = "%xfriends_selected_uuid%", after = "open:xalifriends:friends" }
    ]
  }

  # Cycle private-message privacy (nobody -> friends -> everyone)
  messages-toggle {
    material = "writable_book"
    name = "&ePrivate Messages"
    click.any.actions = [
      { type = "xalifriends:toggle", setting = "messages", after = "refresh" }
    ]
  }
}
```

### Completers and Activator

**Tab-completers** for custom XaliMenu command arguments (for example, `complete { player = ["@xalifriends:friends"] }`):

| Completer | Suggestions |
|---|---|
| `xalifriends:friends` | The player's friends. |
| `xalifriends:requests` | `all` plus players with a pending incoming request (`all` is omitted when you have no pending requests). |
| `xalifriends:settings` | Full setting names (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`). |

**Activator** — Automatically opens a menu when a player receives a friend request:

**File:** `plugins/XaliFriends/menus/request-popup.conf` *(activator snippet)*
```hocon
open-with = [
  { type = "xalifriends:request" }
]
```

- Optional key: `from` (case-insensitive sender name filter).
- Exposes `{from}`, `{sender}`, `{from_uuid}`, and `{sender_uuid}` to the opened menu.

## Resource Packs

GUI backgrounds, custom button textures, and scaled head models live in [xali-friends-resourcepack](https://github.com/Xalitoria/xali-friends-resourcepack). Pick your setup below:

### Nexo

XaliFriends downloads `friends-gui-nexo.zip`, checks its SHA-256 checksum, and unpacks it into `plugins/Nexo/` (`items/xalifriends.yml`, `glyphs/xalifriends.yml`, and `pack/external_packs/xalifriends/`).

**File:** `plugins/XaliFriends/config.yml`
```yaml
gui:
  style: auto # Automatically picks "nexo" when packs.handler is "nexo"

packs:
  handler: nexo
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install:
    - friends-gui
```

Reload XaliFriends first so it reads the new config, then download the pack and rebuild Nexo:

```text
/friend admin reload
/friend admin pack update
/nexo reload
```

> [!TIP]
> If XaliFriends already wrote plain `vanilla` menu files earlier, switch them to the Nexo layout with `/friend admin menus reset nexo`.

### ItemsAdder

XaliFriends downloads `friends-gui-itemsadder.zip`, checks its SHA-256 checksum, and unpacks it into `plugins/ItemsAdder/contents/xalifriends/` so it never clashes with other packs.

**File:** `plugins/XaliFriends/config.yml`
```yaml
packs:
  handler: itemsadder
  url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
  install:
    - friends-gui
```

Reload XaliFriends first, then download and rebuild your ItemsAdder pack:

```text
/friend admin reload
/friend admin pack update
/iazip
```

*(Note: Shipped `nexo` menus use `nexo:` item IDs and glyphs; for ItemsAdder, use `gui.style: vanilla` or build custom menus referencing the ItemsAdder font images below.)*

### Vanilla

Download `friends-gui-vanilla.zip` from [xali-friends-resourcepack Releases](https://github.com/Xalitoria/xali-friends-resourcepack/releases) and host it yourself in `server.properties` (compute its SHA-1 with `sha1sum friends-gui-vanilla.zip`) or a pack-sending plugin.

**File:** `plugins/XaliFriends/config.yml`
```yaml
gui:
  style: vanilla # Use standard Minecraft items if you are not sending the custom GUI pack

packs:
  handler: none
```

### Automatic Pack Installer Notes

> [!NOTE]
> `packs.url` must start with `https://`. If you self-host the pack files, serve both `<pack>-<handler>.zip` and `<pack>-<handler>.zip.sha256` from the same build. XaliFriends checks the SHA-256 hash against `plugins/XaliFriends/packs/` and only re-downloads when the pack changes. For safety, downloads are capped at `100 MB` zipped, `5,000` files, and `200 MB` unpacked.

### Advanced Compatibility

Technical pack-format details for multi-version servers and ViaBackwards setups:

| Pack | Minecraft Versions | `pack.mcmeta` Format Range | Rendering Details |
|---|---|---|---|
| **Vanilla (`friends-gui-vanilla.zip`)** | `26.1`–`26.4.1` | `min_format: 84`, `max_format: 104` | Uses `minecraft:custom_model_data` dispatch and `oversized_in_gui: true` for wide buttons and 2×2 heads. Format 65+ omits legacy `pack_format`. |
| **Nexo (`friends-gui-nexo.zip`)** | `1.21.4+` and `26.x` | `min_format: 46`, `max_format: 199` | Uses `Components.item_model: nexo:<id>`, `Pack.oversized_in_gui: true`, and scaled head models (`xalifriends:little_head`, `xalifriends:big_head`) without touching `assets/minecraft/`. Includes an `xalifriends_1_21_4` overlay (`[46, 62]`) for ViaBackwards `1.21.4`–`1.21.5` clients. |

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
