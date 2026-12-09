# Placeholders

XaliFriends provides a **PlaceholderAPI** expansion (`%xfriends_...%`) for scoreboards, chat formats, XaliMenu items, and ConditionalEvents, plus **named internal placeholders** inside `language/<language>.yml`.

## PlaceholderAPI Expansion (`%xfriends_...%`)

- **Identifier:** `xfriends` (persists across `/papi reload`).
- **Offline player support:** `name`, `friends`, `online`, `requests`, `status`, `status_raw`, and all `setting_*` placeholders work for offline players or players on other servers. The first lookup reads asynchronously from the database (returning an empty string until loaded), caches in memory with a 30-second refresh while actively requested, and evicts after 10 minutes of inactivity.
- **Menu-scoped placeholders:** `page_*`, `pages_*`, `has_*`, `friend_*`, `request_*`, and `selected_*` apply to the viewer's open menu on the current server and return empty for offline players.
- **Safety:** Player-entered `status` and `status_raw` are passed through `verbatim()` so players cannot inject color codes, gradients, or MiniMessage tags.

### Profile & Count Placeholders

| Placeholder | Output |
|---|---|
| `%xfriends_name%` | The player's username. |
| `%xfriends_friends%` | Total number of friends. |
| `%xfriends_online%` | Number of currently online friends visible to the player (vanish-aware). |
| `%xfriends_requests%` | Number of pending incoming friend requests. |
| `%xfriends_status%` | The player's status text, or `words.no-status` (`-`) when unset. |
| `%xfriends_status_raw%` | The player's status text, or empty string when unset (useful for XaliMenu input `initial` values). |

### Setting Placeholders

Replace `<key>` with any canonical setting (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`) or shorthand (`invs`/`inv`, `notifs`/`notify`, `msgs`/`msg`, `alerts`). If the viewer lacks `xalifriends.toggle.<setting>`, the `config.yml` default is returned immediately and synced to the database.

| Placeholder | Output |
|---|---|
| `%xfriends_setting_<key>%` | Localized word from `words` in the language file (for example, `On`/`Off`, or `&aEveryone`/`&eFriends Only`/`&cNo One` for `messages`). |
| `%xfriends_setting_<key>_state%` | Fixed machine value: `on` or `off`, and `everyone`, `friends`, or `nobody` for `messages`. |

### Selected Friend Placeholders

Used inside `xalifriends:profile` and `xalifriends:remove` after running `xalifriends:select`:

| Placeholder | Output |
|---|---|
| `%xfriends_selected_present%` | `true` if a friend is currently selected, otherwise `false`. |
| `%xfriends_selected_name%` | Selected friend's username. |
| `%xfriends_selected_uuid%` | Selected friend's UUID. |
| `%xfriends_selected_status%` | Selected friend's status (or `words.no-status`). |
| `%xfriends_selected_online%` | `true` or `false` (vanish-aware). |
| `%xfriends_selected_state%` | Localized `words.online` or `words.offline`. |
| `%xfriends_selected_seen%` | Online text (including `on <server>` when known and `server` is enabled), or formatted `words.last-seen` / `words.last-seen-hidden`. |
| `%xfriends_selected_last_seen%` | Formatted last-seen date, `words.hidden`, or `words.never`. |
| `%xfriends_selected_server%` | Friendly server name (from `proxy.server-names`) when online and `server` is enabled, otherwise empty. |
| `%xfriends_selected_jumpable%` | `true` when the viewer can jump to the selected friend right now, otherwise `false`. |
| `%xfriends_selected_since%` | Formatted date the friendship started. |
| `%xfriends_selected_favorite%` | `true` or `false`. |
| `%xfriends_selected_marker%` | `words.favorite-marker` (`&6★`) or `words.plain-marker` (`&7-`). |
| `%xfriends_selected_star%` | `words.favorite-marker` followed by a space for favorites, empty otherwise. |

### Legacy Menu Placeholders

Kept for backwards compatibility with older non-catalog menus (catalog menus use `{name}`, `{uuid}`, etc. directly from `xalifriends:friends` and `xalifriends:requests`):

| Placeholder | Output |
|---|---|
| `%xfriends_page_friends%`, `%xfriends_pages_friends%` | Current page and total pages for the legacy friends menu. |
| `%xfriends_page_requests%`, `%xfriends_pages_requests%` | Current page and total pages for the legacy requests menu. |
| `%xfriends_has_next_friends%`, `%xfriends_has_previous_friends%` | `true` or `false`. |
| `%xfriends_has_next_requests%`, `%xfriends_has_previous_requests%` | `true` or `false`. |
| `%xfriends_friend_<n>_<field>%` | 1-based slot `<n>` on the current friends page; supports every `<field>` listed under [Selected Friend Placeholders](#selected-friend-placeholders). Empty when no friend is in slot `<n>` (`present` returns `false`). |
| `%xfriends_request_<n>_<field>%` | 1-based slot `<n>` on the current requests page; fields: `present`, `name`, `uuid`, `date`. |

## Internal Message Placeholders

Templates in `plugins/XaliFriends/language/<language>.yml` (and Velocity's master language file) use **named placeholders** processed by `SafeFiller`, which automatically escapes player-supplied input via `verbatim()`.

### Formatters

- `{count|number}` — Formats an integer using locale-appropriate digits/grouping.
- `{count|plural:one,many}` — Picks singular or plural words based on the numeric value (for example, `{count|plural:friend,friends}` or `{count|plural:request,requests}`).

### Message Groups & Available Placeholders

| Message Keys | Placeholders |
|---|---|
| `commands.help`, `commands.admin-help`, `commands.toggle-usage` | `{label}` (invoked command alias, e.g. `friend` or `f`) |
| `commands.unknown-setting` | `{setting}` |
| `commands.invalid-value` | `{value}`, `{setting}`, `{valid}` |
| `commands.reload.fail` | `{reason}` |
| `commands.pack.*` | `{plugin}`, `{url}`, `{file}`, `{detail}`, `{reload}`, `{reason}` |
| `commands.menus.*` | `{style}`, `{menus}`, `{menu}`, `{available}` |
| `friend.request`, `friend.accepted`, `friend.denied`, `friend.removed` (`Recipient`: `to-sender` / `to-target`) | `{player}` (the other player), `{sender_name}`, `{target_name}`, plus Paper relational `{sender_*}` / `{target_*}` placeholders when both players are on the same server |
| `friend.target-invalid`, `already-friends`, `already-received`, `already-requested`, `invites-off`, `no-request`, `not-friends`, `favorite`, `favorite-already`, `favorite-not`, `jump-offline`, `jump-denied`, `jump-same`, `jump-failed` | `{player}` |
| `friend.jumping` | `{player}`, `{server}` |
| `friend.friend-limit` | `{limit}` (supports `{limit|number}` and `{limit|plural:friend,friends}`) |
| `friend.toggle-messages` | `{setting}` |
| `friend.status-updated` | `{status}` |
| `friend.status-hint`, `friend.status-too-long` | `{max}` (64) |
| `friend.list` (`StringList`) | Header/footer: `{current_page}`, `{last_page}`, `{per_page}`, `{elements}`. Element: `{line}`, `{marker}`, `{name}`, `{detail}`. |
| `friend.requests` (`StringList`) | Header/footer: `{current_page}`, `{last_page}`, `{per_page}`, `{elements}`. Element: `{line}`, `{name}`, `{date}`. |
| `friend.page-footer` | `{command}`, `{previous_page}`, `{current_page}`, `{next_page}`, `{last_page}`, `{per_page}`, `{elements}` |
| `notifications.presence` (`State`) | `{player}` |
| `notifications.online-friends`, `notifications.waiting-requests` | `{count}` (supports `{count|number}` and `{count|plural:...}`) |
| `words.last-seen`, `words.on-server` | `{date}` / `{server}` |
