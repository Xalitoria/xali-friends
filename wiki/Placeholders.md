# Placeholders

XaliFriends registers a **PlaceholderAPI** expansion (`%xfriends_...%`) for scoreboards, menus, chat formats, and ConditionalEvents, and provides **named internal placeholders** in `language/<language>.yml`.

## PlaceholderAPI Expansion (`%xfriends_...%`)

- **Identifier:** `xfriends` (persists across `/papi reload`).
- **Offline support:** `name`, `friends`, `online`, `requests`, `status`, `status_raw`, and `setting_*` work for offline and remote-server players. The first lookup reads asynchronously from the database (returning empty until loaded), refreshes every 30 seconds while requested, and evicts after 10 minutes of inactivity.
- **Menu-scoped placeholders:** `page_*`, `pages_*`, `has_*`, `friend_*`, `request_*`, and `selected_*` apply only to the viewer's open menu on the current server and return empty for offline players.
- **Safety:** `status` and `status_raw` are escaped with `verbatim()` so players cannot inject color codes, gradients, or MiniMessage tags.

### Profile and Count Placeholders

| Placeholder | Output |
|---|---|
| `%xfriends_name%` | Player username. |
| `%xfriends_friends%` | Total friend count. |
| `%xfriends_online%` | Currently online friends visible to the player (vanish-aware). |
| `%xfriends_requests%` | Pending incoming friend requests. |
| `%xfriends_status%` | Status text, or `words.no-status` (`-`) when unset. |
| `%xfriends_status_raw%` | Status text, or empty string when unset (suited for XaliMenu input `initial` values). |

### Setting Placeholders

Replace `<key>` with any canonical setting (`invites`, `notifications`, `messages`, `lastseen`, `jump`, `server`, `alert`) or shorthand (`invs`/`inv`, `notifs`/`notify`, `msgs`/`msg`, `alerts`). When a player lacks `xalifriends.toggle.<setting>`, the `config.yml` default is returned and synced to the database.

| Placeholder | Output |
|---|---|
| `%xfriends_setting_<key>%` | Localized value from `words` in the language file (for example, `On`/`Off`, or `&aEveryone`/`&eFriends Only`/`&cNo One` for `messages`). |
| `%xfriends_setting_<key>_state%` | Fixed machine value: `on` or `off`, and `everyone`, `friends`, or `nobody` for `messages`. |

### Selected Friend Placeholders

Used inside `xalifriends:profile` and `xalifriends:remove` after running `xalifriends:select`:

| Placeholder | Output |
|---|---|
| `%xfriends_selected_present%` | `true` if a friend is selected, else `false`. |
| `%xfriends_selected_name%` | Selected friend's username. |
| `%xfriends_selected_uuid%` | Selected friend's UUID. |
| `%xfriends_selected_status%` | Selected friend's status (or `words.no-status`). |
| `%xfriends_selected_online%` | `true` or `false` (vanish-aware). |
| `%xfriends_selected_state%` | Localized `words.online` or `words.offline`. |
| `%xfriends_selected_seen%` | Online text (with `on <server>` when known and `server` is enabled), or formatted `words.last-seen` / `words.last-seen-hidden`. |
| `%xfriends_selected_last_seen%` | Formatted last-seen date, `words.hidden`, or `words.never`. |
| `%xfriends_selected_server%` | Friendly server name (`proxy.server-names`) when online and `server` is enabled, else empty. |
| `%xfriends_selected_jumpable%` | `true` when the viewer can jump to the selected friend now, else `false`. |
| `%xfriends_selected_since%` | Formatted date the friendship started. |
| `%xfriends_selected_favorite%` | `true` or `false`. |
| `%xfriends_selected_marker%` | `words.favorite-marker` (`&6★`) or `words.plain-marker` (`&7-`). |
| `%xfriends_selected_star%` | `words.favorite-marker` followed by a space for favorites, else empty. |

### Legacy Menu Placeholders

Maintained for older non-catalog menus (catalog menus read `{name}`, `{uuid}`, etc. directly from `xalifriends:friends` and `xalifriends:requests`):

| Placeholder | Output |
|---|---|
| `%xfriends_page_friends%`, `%xfriends_pages_friends%` | Current page and total pages for the legacy friends menu. |
| `%xfriends_page_requests%`, `%xfriends_pages_requests%` | Current page and total pages for the legacy requests menu. |
| `%xfriends_has_next_friends%`, `%xfriends_has_previous_friends%` | `true` or `false`. |
| `%xfriends_has_next_requests%`, `%xfriends_has_previous_requests%` | `true` or `false`. |
| `%xfriends_friend_<n>_<field>%` | 1-based slot `<n>` on the current friends page; accepts every `<field>` under [Selected Friend Placeholders](#selected-friend-placeholders). Empty when unused (`present` returns `false`). |
| `%xfriends_request_<n>_<field>%` | 1-based slot `<n>` on the current requests page; fields: `present`, `name`, `uuid`, `date`. |

## Usage Examples

### TAB Scoreboard

**File:** `plugins/TAB/config.yml` (scoreboard snippet)
```yaml
scoreboards:
  default:
    title: "&d&lSERVER"
    lines:
      - "&7Friends: &a%xfriends_online%&7/&f%xfriends_friends%"
      - "&7Requests: &e%xfriends_requests%"
      - "&7Status: &f%xfriends_status%"
```

Rendered output:
```text
Friends: 3/14
Requests: 2
Status: Building at spawn
```

### XaliMenu Item

**File:** `plugins/XaliMenu/menus/hub.conf` (item snippet)
```hocon
name = "&dFriends &7(&a%xfriends_online%&7/&f%xfriends_friends%&7)"
lore = [
  "&7Status: &f%xfriends_status%"
  "&7Requests: &e%xfriends_requests%"
  "&7Messages: %xfriends_setting_messages%"
  "&7Invites: &f%xfriends_setting_invites%"
]
```

Rendered output:
```text
Friends (3/14)
Status: Building at spawn
Requests: 2
Messages: Friends Only
Invites: On
```

### Chat Hover Tooltip

**File:** `plugins/XaliChat/config.yml` (hover snippet)
```yaml
hover:
  - "&f%xfriends_name%"
  - "&7Status: &f%xfriends_status%"
  - "&7Friends: &a%xfriends_online% online &7(%xfriends_friends% total)"
  - "&7Messages: %xfriends_setting_messages%"
```

Rendered output:
```text
Alex
Status: Exploring the End
Friends: 3 online (14 total)
Messages: Friends Only
```

## Internal Message Placeholders

Templates in `plugins/XaliFriends/language/<language>.yml` (and Velocity's master language file) use named placeholders processed by `SafeFiller`, which escapes player-supplied input automatically via `verbatim()`.

### Formatters

- `{count|number}` — Formats an integer with locale grouping (for example, `1,250`).
- `{count|plural:one,many}` — Selects singular or plural text from the numeric value (for example, `{count|plural:friend,friends}` or `{count|plural:request,requests}`).

### Message Groups and Placeholders

| Message Keys | Placeholders |
|---|---|
| `commands.help`, `commands.admin-help`, `commands.toggle-usage` | `{label}` (invoked alias, e.g. `friend` or `f`) |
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
