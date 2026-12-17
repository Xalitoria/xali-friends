# Public API

The XaliFriends API (`net.xalitoria.friends`) is a pure Java/Bukkit API with no Kotlin types in its public signatures. Both Java and Kotlin plugins can depend on it safely without library version conflicts when two plugins bundle different copies of Kotlin.

XaliFriends includes the API inside `xali-friends-<version>-paper.jar` at runtime. Add `net.xalitoria.friends:api` as `compileOnly` (Gradle) or `provided` (Maven) and never shade it into your jar.

> [!NOTE]
> **Licensing:** The XaliFriends plugin is licensed under **GPL-3.0-or-later**, while this public API (`net.xalitoria.friends:api`) is licensed under **MPL-2.0**.

## Dependency Setup

- **Repository:** `https://maven.xali.host/releases`
- **Artifact:** `net.xalitoria.friends:api:0.8.1`

### Gradle (Kotlin DSL)

**File:** `build.gradle.kts`
```kotlin
repositories {
    maven("https://maven.xali.host/releases")
}

dependencies {
    compileOnly("net.xalitoria.friends:api:0.8.1")
}
```

### Maven

**File:** `pom.xml`
```xml
<repositories>
    <repository>
        <id>xali-releases</id>
        <url>https://maven.xali.host/releases</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>net.xalitoria.friends</groupId>
        <artifactId>api</artifactId>
        <version>0.8.1</version>
        <scope>provided</scope>
    </dependency>
</dependencies>
```

### Plugin Descriptor and Accessing `XaliFriendsApi`

XaliFriends registers `XaliFriendsApi` on Bukkit's `ServicesManager` during `onEnable()`.

#### Required Dependency

If your plugin **always needs** XaliFriends, mark `required: true` in `paper-plugin.yml` (or `depend: [XaliFriends]` in `plugin.yml`):

**File:** `paper-plugin.yml`
```yaml
dependencies:
  server:
    XaliFriends:
      load: BEFORE
      required: true
```

Then fetch the API directly (`XaliFriendsApi.get()` throws if XaliFriends is not loaded):

```kotlin
val friends: XaliFriendsApi = XaliFriendsApi.get()
```

```java
XaliFriendsApi friends = XaliFriendsApi.get();
```

#### Optional Dependency

If XaliFriends is **optional**, set `required: false` in `paper-plugin.yml` (or `softdepend: [XaliFriends]` in `plugin.yml`). Check `isPluginEnabled("XaliFriends")` before loading a separate hook class that imports `net.xalitoria.friends.*`, so your plugin never crashes with `NoClassDefFoundError` when XaliFriends is absent:

```kotlin
if (server.pluginManager.isPluginEnabled("XaliFriends")) {
    FriendsHook(this).enable() // Separate class calling Bukkit.getServicesManager().load(XaliFriendsApi::class.java)
}
```

```java
if (getServer().getPluginManager().isPluginEnabled("XaliFriends")) {
    new FriendsHook(this).enable(); // Separate class calling Bukkit.getServicesManager().load(XaliFriendsApi.class)
}
```

## `XaliFriendsApi` Methods

| Method | Return Type | Threading and Behavior |
|---|---|---|
| `areFriendsCached(UUID first, UUID second)` | `boolean` | Fast in-memory check (safe on any thread). Returns `false` if neither player is cached on this server. |
| `areFriends(UUID first, UUID second)` | `CompletableFuture<Boolean>` | Authoritative async database lookup. |
| `getFriendsCached(UUID player)` | `Set<UUID>` | Unmodifiable snapshot of cached friend UUIDs (empty if not loaded). |
| `getFriends(UUID player)` | `CompletableFuture<Set<UUID>>` | Loads all friend UUIDs from the database asynchronously. |
| `getRequestsCached(UUID player)` | `Set<UUID>` | Unmodifiable snapshot of cached incoming request sender UUIDs waiting on `player`. |
| `getProfileCached(UUID player)` | `@Nullable FriendProfile` | Cached immutable profile, or `null` if not loaded yet (triggers a background load for offline players). |
| `getProfile(UUID player)` | `CompletableFuture<@Nullable FriendProfile>` | Loads `player`'s profile from the database asynchronously. |
| `canMessage(@Nullable UUID sender, UUID receiver)` | `boolean` | Returns whether `sender` (`null` for console, which always returns `true`) may private-message `receiver` under XaliFriends' privacy settings. **Fails open** (`true`) if `receiver` is not cached on this server. |
| `isVisibleOnline(@Nullable Player viewer, UUID target)` | `boolean` | Returns whether `target` appears online to `viewer` (local server, Velocity proxy, or XaliChat fallback), respecting PremiumVanish, SuperVanish, and vanish metadata. When neither local nor Velocity state is available, uses the last saved value it knows (returning `false` for uncached remote targets until loaded). |

## `FriendProfile`

Immutable snapshot (`net.xalitoria.friends.FriendProfile`) using standard Java types:

| Property / Java Getter | Type | Description |
|---|---|---|
| `uuid` / `getUuid()` | `UUID` | Player UUID. |
| `name` / `getName()` | `String` | Last known username. |
| `status` / `getStatus()` | `String` | Status text (empty string when unset). |
| `lastSeen` / `getLastSeen()` | `@Nullable Instant` | Last-seen timestamp in UTC (`null` if never recorded). |
| `invitesEnabled` / `getInvitesEnabled()` | `boolean` | Accepts incoming friend requests. |
| `notificationsEnabled` / `getNotificationsEnabled()` | `boolean` | Receives friend join/leave alerts. |
| `messagePrivacy` / `getMessagePrivacy()` | `String` | Fixed value: `"everyone"`, `"friends"`, or `"nobody"`. |
| `showLastSeen` / `getShowLastSeen()` | `boolean` | Shows last-seen timestamp to friends. |
| `jumpEnabled` / `getJumpEnabled()` | `boolean` | Allows friends to jump to this player's server. |
| `showServer` / `getShowServer()` | `boolean` | Displays current Velocity server to friends. |
| `alertEnabled` / `getAlertEnabled()` | `boolean` | Sends join/leave alerts to friends. |

## Usage Examples

### Kotlin

```kotlin
import net.xalitoria.friends.XaliFriendsApi
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.util.UUID

fun checkAndGreet(plugin: Plugin, viewer: Player, targetUuid: UUID) {
    val api = XaliFriendsApi.get()

    // In-memory check (safe on any Folia thread)
    if (api.areFriendsCached(viewer.uniqueId, targetUuid) && api.isVisibleOnline(viewer, targetUuid)) {
        viewer.sendMessage("Your friend is currently online!")
        return
    }

    // Async database read; hop back to the player's Folia scheduler before messaging them
    api.getProfile(targetUuid).thenAccept { profile ->
        if (profile == null) return@thenAccept
        viewer.scheduler.run(plugin, { _ ->
            viewer.sendMessage("${profile.name}'s status: ${profile.status.ifEmpty { "(none)" }}")
        }, null)
    }
}
```

### Java

```java
import net.xalitoria.friends.FriendProfile;
import net.xalitoria.friends.XaliFriendsApi;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;

public final class FriendHelper {
    public static void inspectFriend(Plugin plugin, Player viewer, UUID targetUuid) {
        XaliFriendsApi api = XaliFriendsApi.get();

        if (api.canMessage(viewer.getUniqueId(), targetUuid)) {
            api.getProfile(targetUuid).thenAccept((FriendProfile profile) -> {
                if (profile == null) return;
                viewer.getScheduler().run(plugin, task -> {
                    viewer.sendMessage(profile.getName() + " privacy: " + profile.getMessagePrivacy());
                }, null);
            });
        }
    }
}
```

## Events (`net.xalitoria.friends.event`)

Every in-game player friend action (commands and XaliMenu clicks) fires a cancelable Bukkit event extending `CancellableFriendEvent` (which extends `FriendEvent`) **before** changing the database. *(Changes made through the incoming HTTP API update storage directly without firing Bukkit events.)*

**Common getters on all 9 events:**

- `getPlayer()` -> `Player` (non-null) — Actor (or notification recipient for `FriendOnlineNotifyEvent`).
- `getActorUuid()` -> `UUID` — `player.getUniqueId()`.
- `getActorName()` -> `String` — `player.getName()`.
- `isCancelled()` -> `boolean` / `setCancelled(boolean)` — Cancel to stop the action.
- `getCancelReason()` -> `String` / `setCancelReason(@Nullable String)` — Optional message sent to `player` when canceled (leave empty if your listener or ConditionalEvents sends its own message). Ignored by `FriendOnlineNotifyEvent`.

| Event | Extra Getters / Mutators | Threading |
|---|---|---|
| `FriendRequestSendEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRequestAcceptEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRequestDenyEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRemoveEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendFavoriteToggleEvent` | `getTargetUuid()`, `getTargetName()`, `getFavorite()` | Async (`isAsynchronous() == true`) |
| `FriendSettingToggleEvent` | `getSetting()`, `getOldValue()`, `getNewValue()` | Async (`isAsynchronous() == true`) |
| `FriendStatusChangeEvent` | `getOldStatus()`, `getNewStatus()`, `setNewStatus(@Nullable String)` | Async (`isAsynchronous() == true`) |
| `FriendJumpEvent` | `getTargetUuid()`, `getTargetName()`, `getTargetServer()` | Async (`isAsynchronous() == true`) |
| `FriendOnlineNotifyEvent` | `getFriendUuid()`, `getFriendName()`, `getJoined()` | Recipient's owning Folia thread (`isAsynchronous() == false`) |

### Folia Thread-Safety Rules

> [!WARNING]
> Eight of the nine events fire **asynchronously** so gameplay threads never stall. Never read or edit blocks, entities, inventories, or world state (such as `event.player.world` or `%player_world%`) directly inside an async listener. Read only thread-safe state, and schedule Bukkit changes on `player.getScheduler().run(plugin, ...)` or the region scheduler. `FriendOnlineNotifyEvent` already runs on the recipient's owning Folia thread.

### Listener Example

*(Call `event.setCancelReason(...)` and `event.setNewStatus(...)` as normal methods in both Kotlin and Java — they are plain getter/setter methods, not Kotlin `var` properties.)*

#### Kotlin

```kotlin
import net.xalitoria.friends.event.FriendRequestSendEvent
import net.xalitoria.friends.event.FriendStatusChangeEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class FriendPolicyListener : Listener {
    // Updated on each player's Folia thread when entering or leaving a duel
    val inDuel: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

    @EventHandler(ignoreCancelled = true)
    fun onRequestSend(event: FriendRequestSendEvent) {
        if (event.getActorUuid() in inDuel) {
            event.isCancelled = true
            event.setCancelReason("You cannot send friend requests during a duel.")
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onStatusChange(event: FriendStatusChangeEvent) {
        // Rewrite status text before saving
        event.setNewStatus(event.getNewStatus().replace("discord.gg/", "[redacted]"))
    }
}
```

#### Java

```java
import net.xalitoria.friends.event.FriendRequestSendEvent;
import net.xalitoria.friends.event.FriendStatusChangeEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FriendPolicyListener implements Listener {
    // Updated on each player's Folia thread when entering or leaving a duel
    public final Set<UUID> inDuel = ConcurrentHashMap.newKeySet();

    @EventHandler(ignoreCancelled = true)
    public void onRequestSend(FriendRequestSendEvent event) {
        if (inDuel.contains(event.getActorUuid())) {
            event.setCancelled(true);
            event.setCancelReason("You cannot send friend requests during a duel.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onStatusChange(FriendStatusChangeEvent event) {
        // Rewrite status text before saving
        event.setNewStatus(event.getNewStatus().replace("discord.gg/", "[redacted]"));
    }
}
```

### ConditionalEvents Integration

All 9 events use standard Java getters that work with ConditionalEvents' `custom` event type.

> [!WARNING]
> **Folia and timing notes before you copy:**
> - All 8 action events (including `FriendRequestSendEvent` and `FriendRequestAcceptEvent`) fire **asynchronously**. On Folia, only check thread-safe placeholders (such as captured event variables or `%xfriends_...%`) — never read world-thread placeholders like `%player_world%`.
> - `FriendRequestAcceptEvent` fires **before** the new friendship is written to the database, so `%xfriends_friends%` still holds the old count until the save finishes.

**File:** `plugins/ConditionalEvents/config.yml`
```yaml
Events:
  block_friend_requests_to_bot:
    type: custom
    custom_event_data:
      event: net.xalitoria.friends.event.FriendRequestSendEvent
      player_variable: getPlayer()
      variables_to_capture:
        - '%target%;getTargetName()'
    conditions:
      - '%target% == AdminBot'
    actions:
      default:
        - 'cancel_event: true'
        - 'message: &cYou cannot send friend requests to AdminBot!'

  celebrate_new_friendship:
    type: custom
    custom_event_data:
      event: net.xalitoria.friends.event.FriendRequestAcceptEvent
      player_variable: getPlayer()
      variables_to_capture:
        - '%friend%;getTargetName()'
    actions:
      default:
        - 'playsound: ENTITY_PLAYER_LEVELUP;1;1.2'
        - 'message: &aWelcome %friend% to your friends list!'
```
