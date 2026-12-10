# Troubleshooting

Common issues, causes, and fixes for XaliFriends on Paper, Folia, and Velocity.

> [!TIP]
> Set `debug: true` in `plugins/XaliFriends/config.yml` and run `/friend admin reload` to log forwarding-secret checks, permission denials, pack downloads, Redis traffic, and webhook requests.

## Proxy Sync and Forwarding Secret

### Friends on other servers show as offline or `/friend jump` is unavailable

**Cause:** `xali-friends-<version>-velocity.jar` is missing from Velocity, `proxy.enabled` is `false`, the modern forwarding secret does not match, or host clocks differ by more than 60 seconds.

**Fix:**
1. Confirm Velocity logs `XaliFriends relay ready on xalifriends:main` on startup.
2. Verify modern forwarding and identical secrets on Velocity and every Paper backend:

   **File:** `velocity.toml`
   ```toml
   player-info-forwarding-mode = "modern"
   forwarding-secret-file = "forwarding.secret"
   ```

   **File:** `config/paper-global.yml`
   ```yaml
   proxies:
     velocity:
       enabled: true
       online-mode: true
       secret: "<exact contents of Velocity's forwarding.secret>"
   ```

3. Verify `proxy.enabled: true` and `proxy.jump: true` in `plugins/XaliFriends/config.yml`.
4. Synchronize system clocks with NTP across all hosts; frames older than 60 seconds are rejected.

### Velocity logs "Dropped a message from `<server>` with a missing or wrong signature"

**Cause:** The backend's `proxies.velocity.secret` does not match Velocity's `forwarding.secret` (or `VELOCITY_FORWARDING_SECRET`), or system clocks differ by more than 60 seconds.

**Fix:**
1. Copy Velocity's exact secret into `config/paper-global.yml` on that Paper server.
2. Check NTP clock synchronization on both machines.
3. Restart or reload the backend server.

### Language edits on Paper are overwritten or ignored

**Cause:** `proxy.sync-messages: true` is active, so Velocity's master language file (`plugins/xalifriends/language/<lang>.yml`) or Redis overrides local messages (cached in `plugins/XaliFriends/proxy-messages.yml`).

**Fix:**
- **Centralized messages:** Edit `plugins/xalifriends/language/<lang>.yml` on Velocity and run `/xalifriendsv reload`.
- **Per-server messages:** Set `proxy.sync-messages: false` in `plugins/XaliFriends/config.yml` and run `/friend admin reload`.

## Vanish and Silent Alerts

### Vanished staff appear online in friends lists or menus

**Cause:** The vanish plugin is not installed on Velocity as well as Paper, the viewer holds a bypass permission, or a custom vanish plugin does not set `"vanished"` metadata.

**Fix:**
1. On Velocity networks, install **PremiumVanish** on Velocity and Paper so cross-server lists and `/friend jump` enforce layered levels (`pv.see.level<n>` vs `pv.use.level<n>`).
2. Check whether the viewer has `xalifriends.vanish.bypass` (defaults to `op`) or `pv.see`.
3. For other Paper vanish plugins, confirm the plugin sets standard `"vanished"` player metadata.

### Friends do not receive join or leave alerts

**Cause:** One of the alert gates suppressed the notification.

**Fix:** Verify all five conditions:
1. The joining player does not hold `xalifriends.alert.silent` (check Paper and Velocity).
2. The joining player has `alert` enabled (`/friend toggle alert on`).
3. The friend has `notifications` enabled (`/friend toggle notifications on`).
4. The joining player is not vanished to that friend.
5. No plugin listener or ConditionalEvents rule cancels `FriendOnlineNotifyEvent`.

## Menus and Resource Packs

### `/friend` prints help text instead of opening the GUI

**Cause:** XaliMenu or PlaceholderAPI is missing, `gui.enabled` is `false`, or XaliMenu has not loaded `gui.menu`.

**Fix:**
1. Install **XaliMenu** (0.8.0+) and **PlaceholderAPI**.
2. Verify `plugins/XaliFriends/config.yml`:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   gui:
     enabled: true
     menu: xalifriends:friends
   ```

3. Regenerate menus and reload XaliMenu:
   ```text
   /friend admin menus reset
   /xmenu reload
   ```

### Menu backgrounds show raw characters (`ᛧ`, `᛫`, `᛬`) or missing textures

**Cause:** Menus use `nexo` style, but the GUI resource pack has not been installed, rebuilt, or sent to clients.

**Fix:**
- **With resource pack:** Set `packs.handler: nexo` (or `itemsadder`) in `plugins/XaliFriends/config.yml`, install and rebuild the pack, then reconnect:
  ```text
  /friend admin pack update
  /nexo reload
  ```
  *(Use `/iazip` instead of `/nexo reload` for ItemsAdder. For manual `vanilla` hosting, serve the latest `friends-gui-vanilla.zip` and matching hash in `server.properties`.)*
- **Without resource pack:** Set `gui.style: vanilla` in `plugins/XaliFriends/config.yml` and run:
  ```text
  /friend admin menus reset vanilla
  ```

### `/friend admin pack update` fails with HTTP 404 or checksum mismatch

**Cause:** `packs.url` points to a private or missing asset (404), `.zip` and `.sha256` came from different builds (mismatch), or the URL uses plain `http://`.

**Fix:**
1. Confirm `packs.url` starts with `https://` and is publicly reachable:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   packs:
     url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
   ```

2. When self-hosting, build both files together and upload them to the same directory:
   ```console
   user $ ./gradlew :resourcepack:zipPacks
   ```
3. Run `/friend admin pack update`.

### Settings reset to default automatically or show a gray locked icon

**Cause:** The player lacks `xalifriends.toggle.<setting>` (for example, negated in LuckPerms).

**Fix:** Grant or unset the negation on `xalifriends.toggle.<setting>` (all toggle permissions default to `true`):
```text
/lp group default permission unset xalifriends.toggle.server
```

## Configuration and Language Files

### Messages display literal `{0}` or `{1}`

**Cause:** A pre-0.7 language file using positional placeholders is still in `plugins/XaliFriends/language/<lang>.yml` or Velocity's master language file.

**Fix:**
1. Rename the old language file (for example, `en-us.yml` → `en-us.old.yml`).
2. Reload to generate a new default file with named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`):
   ```text
   /friend admin reload
   ```
   *(Run `/xalifriendsv reload` on Velocity if using `sync-messages: true`.)*
3. Re-apply custom wording using the named placeholders.

### `config.yml` or `language/<lang>.yml` was backed up as `.bak` on startup

**Cause:** The file contained a YAML syntax error or incompatible schema after an upgrade.

**Fix:**
1. Read the parse error in the startup log.
2. Compare `<file>.bak` against the newly generated file, correct the syntax, and restore your settings.
3. Run `/friend admin reload` (or `/xalifriendsv reload` on Velocity).

## Database and FriendSystem Migration

### XaliFriends disables itself on startup

**Cause:** Database connection failed, MariaDB was configured with `database.type: mysql`, or FriendSystem migration hit a prefix collision or SQL error.

**Fix:**
1. Inspect the console stack trace.
2. **MariaDB 11+ error:** Set `database.type: mariadb`:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   database:
     type: mariadb
   ```

3. **Migration prefix collision:** Ensure `database.table-prefix` (default `xalifriends_`) differs from `migration.legacy-prefix` (default `""`).
4. **Safe retry:** If migration fails before finishing, legacy tables are not dropped and already-copied rows are skipped on the next startup. Fix the cause and restart.

### Multi-server startup waits on "Another server is migrating the original's data"

**Cause:** Another server sharing the database is actively importing FriendSystem tables or crashed mid-migration.

**Fix:** Wait for the active server to finish. If that server crashed, XaliFriends automatically takes over any lock in `xalifriends_meta` older than 10 minutes.
