# Troubleshooting

Common issues, root causes, and solutions for XaliFriends on Paper, Folia, and Velocity.

> [!TIP]
> Set `debug: true` in `plugins/XaliFriends/config.yml` and run `/friend admin reload` to log detailed diagnostics for forwarding-secret checks, command permission denials, pack installs, Redis, and webhook traffic.

## Proxy Sync & Forwarding Secret

### Friends on other servers show as offline or `/friend jump` is unavailable

- **Cause:** `xali-friends-<version>-velocity.jar` is missing from Velocity, `proxy.enabled` is `false`, or Paper cannot read the matching modern forwarding secret.
- **Fix:**
  1. Confirm `xali-friends-<version>-velocity.jar` is loaded on Velocity and logs `XaliFriends relay ready on xalifriends:main`.
  2. Verify `player-info-forwarding-mode = "modern"` in `velocity.toml` and that `proxies.velocity.enabled: true` and `proxies.velocity.secret` in `config/paper-global.yml` match Velocity's `forwarding.secret` (or `VELOCITY_FORWARDING_SECRET`) verbatim.
  3. Confirm `proxy.enabled: true` and `proxy.jump: true` in `plugins/XaliFriends/config.yml`.
  4. Check system clocks across hosts: signed frames older than 60 seconds are rejected for replay protection.

### Velocity logs "Dropped a message from \<server\> with a missing or wrong signature"

- **Cause:** The forwarding secret on that backend server does not match Velocity's secret, or clocks differ by more than 60 seconds.
- **Fix:** Copy the exact secret from Velocity's `forwarding.secret` into that server's `config/paper-global.yml`, sync NTP across machines, and restart or reload.

### Language edits on Paper are overwritten or ignored

- **Cause:** `proxy.sync-messages: true` is active and Velocity's master language file (`plugins/xalifriends/language/<lang>.yml`) or Redis is pushing messages (cached in `plugins/XaliFriends/proxy-messages.yml`).
- **Fix:** Either edit the master file on Velocity and run `/xalifriendsv reload`, or set `proxy.sync-messages: false` on Paper to manage `plugins/XaliFriends/language/<lang>.yml` locally.

## Vanish & Silent Alerts

### Vanished staff still appear online in friends lists or menus

- **Cause:** The vanish plugin is not hooked on both Velocity and Paper, or the viewer holds a bypass permission.
- **Fix:**
  1. On Velocity networks, install **PremiumVanish** on Velocity as well as Paper so cross-server presence and `/friend jump` check layered levels (`pv.see.level<n>` vs `pv.use.level<n>`).
  2. Check whether the viewer has `xalifriends.vanish.bypass` (defaults to `op`) or `pv.see`.
  3. For other vanish plugins on Paper, ensure the plugin sets standard `"vanished"` player metadata.

### Friends are not notified when a player joins or leaves

- **Cause:** One of several checks suppressed the alert.
- **Fix:** Verify:
  1. The joining player does **not** have `xalifriends.alert.silent` (check both Velocity and Paper permissions).
  2. The joining player has their `alert` setting enabled.
  3. The receiving friend has their `notifications` setting enabled.
  4. The joining player is not vanished to that friend.
  5. No listener or ConditionalEvents rule canceled `FriendOnlineNotifyEvent`.

## Menus & Resource Packs

### `/friend` only prints help text instead of opening the GUI

- **Cause:** XaliMenu or PlaceholderAPI is missing, `gui.enabled` is `false`, or XaliMenu has not loaded `gui.menu` yet.
- **Fix:**
  1. Install both **XaliMenu** (0.8.0+) and **PlaceholderAPI**.
  2. Confirm `gui.enabled: true` and `gui.menu: xalifriends:friends` in `config.yml`.
  3. Ensure `plugins/XaliFriends/menus/friends.conf` exists (or run `/friend admin menus reset`), then run `/xmenu reload`.

### Menu backgrounds show raw characters (`ᛧ`, `᛫`, `᛬`) or missing-texture icons

- **Cause:** The friend GUI resource pack is not installed or has not been rebuilt/sent to clients.
- **Fix:**
  1. Verify `packs.handler` (`nexo` or `itemsadder`) is set and run `/friend admin pack update`.
  2. Reload your pack plugin (`/nexo reload` for Nexo, `/iazip` for ItemsAdder) and reconnect so the client downloads the updated pack.
  3. For the `vanilla` pack, confirm `server.properties` (or your pack plugin) serves the latest `friends-gui-vanilla.zip` and matching SHA-1/SHA-256 hash.
  4. If using plain menus without a resource pack, set `gui.style: vanilla` and run `/friend admin menus reset vanilla`.

### `/friend admin pack update` returns HTTP 404 or checksum mismatch

- **404 Not Found:** `packs.url` points to a private repository or missing release asset. Point `packs.url` at a public HTTPS URL hosting both `<pack>-<handler>.zip` and `<pack>-<handler>.zip.sha256`.
- **Checksum mismatch:** The `.zip` and `.sha256` files came from different builds. Rebuild with `./gradlew :friends:resourcepack:zipPacks` and upload both files from the same build.
- **Bad URL:** `packs.url` must begin with `https://` (plain HTTP is refused).

### Settings reset back to default automatically or show a gray locked icon

- **Cause:** The player lacks `xalifriends.toggle.<setting>` (for example, negated in LuckPerms).
- **Fix:** Grant `xalifriends.toggle.<setting>` (or leave it unset, as it defaults to `true`) if you want players to change that setting.

## Configuration & Language Files

### Messages display literal `{0}` or `{1}` placeholders

- **Cause:** An older pre-0.7 language file using positional placeholders is still in `language/<lang>.yml` (or Velocity's master language file).
- **Fix:** Rename the old language file and reload (`/friend admin reload` or `/xalifriendsv reload`) to generate a fresh file with named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`), then re-apply customizations.

### `config.yml` or `language/<lang>.yml` was backed up as `.bak` on startup

- **Cause:** The file contained a YAML syntax error or an incompatible schema after an upgrade.
- **Fix:** Check the startup warning for the exact parse error, compare your saved `<file>.bak` against the newly generated file, fix the syntax, and reload.

## Database & FriendSystem Migration

### XaliFriends disables itself on startup

- **Cause:** The database connection failed, or the one-time FriendSystem migration encountered an error.
- **Fix:**
  1. Read the stack trace in the console log.
  2. **MariaDB 11+ error with MySQL driver:** Change `database.type` from `mysql` to `mariadb`.
  3. **Prefix collision during migration:** Ensure `database.table-prefix` (default `xalifriends_`) is different from `migration.legacy-prefix` (default `""`).
  4. **Safe retry:** If migration fails before finishing, legacy tables are **not** dropped and already-copied rows are skipped on the next attempt. Fix the underlying error and restart.

### Multi-server startup waits on "Another server is migrating the original's data"

- **Cause:** Another server sharing the database is actively importing FriendSystem tables (or crashed mid-migration).
- **Fix:** Wait for the active server to finish. If that server crashed, XaliFriends automatically takes over any lock older than 10 minutes (`xalifriends_meta`).
