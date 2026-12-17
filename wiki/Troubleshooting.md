# Troubleshooting

Quick answers and fixes for common XaliFriends issues on Paper, Folia, and Velocity.

> [!TIP]
> Set `debug: true` in `plugins/XaliFriends/config.yml` and run `/friend admin reload` to log forwarding-secret checks, permission denials, pack downloads, Redis messages, and webhook calls.

## Proxy Sync and Forwarding Secret

### Friends on Other Servers Show as Offline or `/friend jump` Is Unavailable

**Why this happens:** `xali-friends-<version>-velocity.jar` is missing from Velocity, `proxy.enabled` is `false`, or the modern forwarding secret is missing or mismatched. The target server may also be listed in Velocity's `blocked-servers`, or server clocks may be more than 60 seconds apart.

**How to fix it:**

1. Confirm Velocity logs `XaliFriends relay ready on xalifriends:main` on startup.
2. Check modern forwarding and make sure the secret matches on Velocity and every Paper backend:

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

3. Confirm `proxy.enabled: true` and `proxy.jump: true` in `plugins/XaliFriends/config.yml`.
4. Check `blocked-servers` in Velocity's `plugins/xalifriends/config.yml` (players need `xalifriends.jump.bypass` to jump to listed servers).
5. Sync system clocks with NTP across all hosts — signed messages older than 60 seconds are rejected.

### Velocity Logs "Dropped a Message from `<server>` with a Missing or Wrong Signature"

**Why this happens:** Paper had a non-empty `proxies.velocity.secret` so the proxy link started, but that secret does not match Velocity's `forwarding.secret` (or `VELOCITY_FORWARDING_SECRET`), or the two servers' clocks are more than 60 seconds apart. *(By contrast, if Paper's secret is completely blank, Paper stays in standalone mode without sending messages.)*

**How to fix it:**

1. Copy Velocity's exact secret into `config/paper-global.yml` on that Paper server.
2. Sync system clocks with NTP on both machines.
3. Do a **full restart** of the backend server — reloading an already active proxy link does not re-read `paper-global.yml`.

### Language Edits on Paper Are Overwritten or Ignored

**Why this happens:** `proxy.sync-messages: true` is enabled, so Velocity's master language file (`plugins/xalifriends/language/<lang>.yml`) or Redis takes priority over local Paper messages.

**How to fix it:**

- **For one shared network language file:** Edit `plugins/xalifriends/language/<lang>.yml` on Velocity and run `/xalifriendsv reload`.
- **For separate messages per server:** Set `proxy.sync-messages: false` in `plugins/XaliFriends/config.yml` and run `/friend admin reload`.

## Vanish and Silent Alerts

### Vanished Staff Appear Online in Friends Lists or Menus

**Why this happens:** Cross-server vanish needs **PremiumVanish** installed on both Velocity and Paper (SuperVanish is Paper-only). It can also happen if the viewer has a vanish bypass permission, or if another Paper vanish plugin does not set standard `"vanished"` player metadata.

**How to fix it:**

1. **Cross-server networks:** Install **PremiumVanish** on both Velocity and Paper so network lists, join/leave alerts, and `/friend jump` check vanish levels (`pv.see.level<n>` vs `pv.use.level<n>`).
2. **Single-server Paper vanish plugins:** SuperVanish works on Paper directly. For other Paper vanish plugins, confirm they set Bukkit's standard `"vanished"` metadata flag on vanished players.
3. **Check bypass permissions:** Confirm the viewer does not hold `xalifriends.vanish.bypass` (defaults to `op`) or `pv.see`.

### Friends Do Not Receive Join or Leave Alerts

**Why this happens:** One of the alert checks blocked the notification.

**How to fix it:** Run all five checks:

1. The joining player does not hold `xalifriends.alert.silent` (check both Paper and Velocity).
2. The joining player has `alert` enabled (`/friend toggle alert on`).
3. The friend has `notifications` enabled (`/friend toggle notifications on`).
4. The joining player is not vanished to that friend.
5. No plugin listener or ConditionalEvents rule cancels `FriendOnlineNotifyEvent`.

## Menus and Resource Packs

### `/friend` Shows a Menu Error or Prints Help Instead of Opening the GUI

**Why this happens:** If `gui.enabled: true` and XaliMenu (or PlaceholderAPI) is missing — or `gui.menu` failed to load — `/friend` prints a menu-unavailable message. If `gui.enabled: false`, `/friend` prints command help instead.

**How to fix it:**

1. Install **[XaliMenu](https://wiki.xalitoria.com/xali-menu/)** (`0.8.0+`) and **PlaceholderAPI** (or set `gui.enabled: false` if you prefer chat commands like `/friend list`).
2. Check `plugins/XaliFriends/config.yml`:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   gui:
     enabled: true
     menu: xalifriends:friends
   ```

3. Reset the default menus and reload XaliMenu:

   ```text
   /friend admin menus reset
   /xmenu reload
   ```

### Menu Backgrounds Show Strange Symbols (`ᛧ`, `᛫`, `᛬`) or Missing Textures

**Why this happens:** Menus are using the shipped `nexo` layout (which uses `nexo:` custom items and glyphs), but the GUI resource pack has not been installed, rebuilt, or sent to players — or you switched to `nexo` while using ItemsAdder or vanilla hosting.

**How to fix it:**

- **With Nexo:** Set `packs.handler: nexo` and `gui.style: auto` in `plugins/XaliFriends/config.yml`, then reload XaliFriends, download the pack, and rebuild Nexo:

  ```text
  /friend admin reload
  /friend admin pack update
  /nexo reload
  ```

  *(If you previously generated vanilla menus, also run `/friend admin menus reset nexo`.)*

- **With ItemsAdder:** Set `packs.handler: itemsadder` and `gui.style: vanilla` (shipped `nexo` menus reference `nexo:` IDs; customize menus with ItemsAdder font images if you want custom backgrounds), then run:

  ```text
  /friend admin reload
  /friend admin pack update
  /iazip
  ```

- **With manual vanilla hosting:** Download `friends-gui-vanilla.zip` and host it via `server.properties`. Releases ship `.sha256` files, while `server.properties` expects SHA-1 — compute it with `sha1sum friends-gui-vanilla.zip`.
- **Without a resource pack:** Set `gui.style: vanilla` in `plugins/XaliFriends/config.yml` and run:

  ```text
  /friend admin menus reset vanilla
  ```

### `/friend admin pack update` Fails with HTTP 404 or Checksum Mismatch

**Why this happens:** `packs.url` points to a private or missing file (404), the `.zip` and `.sha256` came from different builds, or the URL uses plain `http://`.

**How to fix it:**

1. Make sure `packs.url` starts with `https://` and can be reached publicly:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   packs:
     url: https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download
   ```

2. If you self-host the pack, build both files together and upload them to the same folder:

   ```bash
   ./gradlew :resourcepack:zipPacks
   ```

3. Run `/friend admin reload` and then `/friend admin pack update`.

### Settings Reset Automatically or Show a Gray Locked Icon

**Why this happens:** The player lacks `xalifriends.toggle.<setting>` (for example, it was negated in LuckPerms).

**How to fix it:** Grant or remove the negation on `xalifriends.toggle.<setting>` (all toggle permissions default to `true`):

```text
/lp group default permission unset xalifriends.toggle.server
```

## Configuration and Language Files

### Messages Show Literal `{0}` or `{1}`

**Why this happens:** An older pre-0.7 language file using numbered placeholders is still sitting in `plugins/XaliFriends/language/<lang>.yml` or Velocity's master language file.

**How to fix it:**

1. Rename the old language file (for example, `en-us.yml` to `en-us.old.yml`).
2. Reload to generate a fresh file with named placeholders (`{player}`, `{count|number}`, `{count|plural:friend,friends}`):

   ```text
   /friend admin reload
   ```

   *(Run `/xalifriendsv reload` on Velocity if using `sync-messages: true`.)*

3. Reapply your custom wording using the new named placeholders.

### `config.yml` or `language/<lang>.yml` Was Backed Up as `.bak` on Startup

**Why this happens:** The file had a YAML syntax error or incompatible structure after updating. If a `.bak` file already exists, XaliFriends creates numbered backups (`.bak.1`, `.bak.2`, and so on) so older backups are never overwritten.

**How to fix it:**

1. Read the error line in your startup log.
2. Compare the newest `<file>.bak*` copy against the freshly generated file, fix the mistake, and copy your settings back.
3. Run `/friend admin reload` (or `/xalifriendsv reload` on Velocity).

## Database and FriendSystem Migration

### XaliFriends Disables Itself on Startup

**Why this happens:** The database connection failed, MariaDB was configured with `database.type: mysql`, or FriendSystem migration hit a table-prefix clash or database error.

**How to fix it:**

1. Check the startup error in your console log.
2. **MariaDB 11+ error:** Set `database.type: mariadb`:

   **File:** `plugins/XaliFriends/config.yml`
   ```yaml
   database:
     type: mariadb
   ```

3. **Migration prefix clash:** Make sure `database.table-prefix` (default `xalifriends_`) differs from `migration.legacy-prefix` (default `""`).
4. **Retrying safely:** If migration stops **while copying**, no old tables are dropped and already-copied rows are skipped on the next startup — fix the error and restart. If an error happens during **final table cleanup**, some old tables may already be dropped; check your database tables and restore your backup if needed.

### Another Server Is Migrating FriendSystem Data

**Why this happens:** Another server sharing the same database is currently importing FriendSystem tables, or crashed partway through.

**How to fix it:** Wait for the other server to finish. If it crashed, XaliFriends automatically takes over any migration lock older than 10 minutes.
