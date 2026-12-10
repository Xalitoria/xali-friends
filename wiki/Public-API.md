# Public API

The XaliFriends API (`net.xalitoria.friends`) is a pure Java/Bukkit API with no Kotlin types in its public signatures. Both Java plugins and Kotlin plugins can depend on it safely without classloader clashes.

XaliFriends includes the API inside `xali-friends-<version>-paper.jar` at runtime. Add `net.xalitoria.friends:api` as `compileOnly` or `provided` and never shade it into your jar.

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

### Plugin Descriptor

Declare `XaliFriends` in `paper-plugin.yml` (or use `depend` / `softdepend` in `plugin.yml`):

**File:** `paper-plugin.yml`
```yaml
dependencies:
  server:
    XaliFriends:
      load: BEFORE
      required: false
```

## Accessing `XaliFriendsApi`

XaliFriends registers `XaliFriendsApi` on Bukkit's `ServicesManager` during `onEnable()`.

**Kotlin:**

```kotlin
import net.xalitoria.friends.XaliFriendsApi
import org.bukkit.Bukkit

// Hard dependency (throws if XaliFriends is not enabled)
val friends: XaliFriendsApi = XaliFriendsApi.get()

// Soft dependency (returns null if XaliFriends is absent)
val maybeFriends: XaliFriendsApi? = Bukkit.getServicesManager().load(XaliFriendsApi::class.java)
```

**Java:**

```java
import net.xalitoria.friends.XaliFriendsApi;
import org.bukkit.Bukkit;

// Hard dependency (throws if XaliFriends is not enabled)
XaliFriendsApi friends = XaliFriendsApi.get();

// Soft dependency (returns null if XaliFriends is absent)
XaliFriendsApi maybeFriends = Bukkit.getServicesManager().load(XaliFriendsApi.class);
```

## `XaliFriendsApi` Methods

| Method | Return Type | Threading and Behavior |
|---|---|---|
| `areFriendsCached(UUID first, UUID second)` | `boolean` | Fast in-memory check (safe on any thread). Returns `false` if neither player is cached on this server. |
| `areFriends(UUID first, UUID second)` | `CompletableFuture<Boolean>` | Authoritative async database lookup. |
| `getFriendsCached(UUID player)` | `Set<UUID>` | Unmodifiable snapshot of cached friend UUIDs (empty if not loaded). |
| `getFriends(UUID player)` | `CompletableFuture<Set<UUID>>` | Loads all friend UUIDs from the database asynchronously. |
| `getRequestsCached(UUID player)` | `Set<UUID>` | Unmodifiable snapshot of cached incoming request sender UUIDs waiting on `player`. |
| `getProfileCached(UUID player)` | `FriendProfile?` | Cached immutable profile, or `null` if not loaded yet (triggers a background load for offline players). |
| `getProfile(UUID player)` | `CompletableFuture<FriendProfile?>` | Loads `player`'s profile from the database asynchronously. |
| `canMessage(UUID? sender, UUID receiver)` | `boolean` | Returns whether `sender` (`null` for console, which always returns `true`) may private-message `receiver` under XaliFriends' privacy settings. **Fails open** (`true`) if `receiver` is not cached on this server. |
| `isVisibleOnline(Player? viewer, UUID target)` | `boolean` | Returns whether `target` appears online to `viewer` (local server, Velocity proxy, or XaliChat fallback), respecting PremiumVanish, SuperVanish, and vanish metadata. Falls back to `cache.peek(target)` when neither local nor Velocity link is available (returning `false` for uncached remote targets until loaded). |

## `FriendProfile`

Immutable snapshot (`net.xalitoria.friends.FriendProfile`) using standard Java types:

| Property / Java Getter | Type | Description |
|---|---|---|
| `uuid` / `getUuid()` | `UUID` | Player UUID. |
| `name` / `getName()` | `String` | Last known username. |
| `status` / `getStatus()` | `String` | Status text (empty string when unset). |
| `lastSeen` / `getLastSeen()` | `Instant?` | Last-seen timestamp in UTC (`null` if never recorded). |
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

Every friend action fires a cancelable Bukkit event extending `CancellableFriendEvent` (which extends `FriendEvent`) before changing the database.

**Common getters on all 9 events:**

- `getPlayer(): Player` — Actor (or notification recipient for `FriendOnlineNotifyEvent`).
- `getActorUuid(): UUID` — `player.getUniqueId()`.
- `getActorName(): String` — `player.getName()`.
- `isCancelled(): Boolean` / `setCancelled(boolean)` — Cancel to stop the action.
- `getCancelReason(): String` / `setCancelReason(String?)` — Optional message sent to `player` when canceled (leave empty if your listener or ConditionalEvents sends its own message). Ignored by `FriendOnlineNotifyEvent`.

| Event | Extra Getters / Mutators | Threading |
|---|---|---|
| `FriendRequestSendEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRequestAcceptEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRequestDenyEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendRemoveEvent` | `getTargetUuid()`, `getTargetName()` | Async (`isAsynchronous() == true`) |
| `FriendFavoriteToggleEvent` | `getTargetUuid()`, `getTargetName()`, `getFavorite()` | Async (`isAsynchronous() == true`) |
| `FriendSettingToggleEvent` | `getSetting()`, `getOldValue()`, `getNewValue()` | Async (`isAsynchronous() == true`) |
| `FriendStatusChangeEvent` | `getOldStatus()`, `getNewStatus()`, `setNewStatus(String?)` | Async (`isAsynchronous() == true`) |
| `FriendJumpEvent` | `getTargetUuid()`, `getTargetName()`, `getTargetServer()` | Async (`isAsynchronous() == true`) |
| `FriendOnlineNotifyEvent` | `getFriendUuid()`, `getFriendName()`, `getJoined()` | Recipient's owning Folia thread (`isAsynchronous() == false`) |

### Folia Thread-Safety Rules

> [!WARNING]
> Eight of the nine events fire **asynchronously** so gameplay threads never stall. Never read or modify blocks, entities, inventories, or world state (such as `event.player.world`) directly inside an async listener; read only thread-safe state, and schedule Bukkit changes on `player.getScheduler().run(plugin, ...)` or the region scheduler. `FriendOnlineNotifyEvent` already fires on the recipient's owning Folia thread.

### Listener Example

*(Because `getCancelReason()`/`setCancelReason(...)` and `getNewStatus()`/`setNewStatus(...)` are declared as Kotlin functions rather than `var` properties, Kotlin listeners must call the getter/setter methods instead of assigning `event.cancelReason = ...` or `event.newStatus = ...`.)*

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

All 9 events use standard Java getters that work with ConditionalEvents' `custom` event type:

**File:** `plugins/ConditionalEvents/config.yml`
```yaml
Events:
  block_friend_requests_in_pvp:
    type: custom
    custom_event_data:
      event: net.xalitoria.friends.event.FriendRequestSendEvent
      player_variable: getPlayer()
      variables_to_capture:
        - '%target%;getTargetName()'
    conditions:
      - '%player_world% == pvp_arena'
    actions:
      default:
        - 'cancel_event: true'
        - 'message: &cYou cannot send friend requests in the PvP arena!'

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
        - 'message: &aYou and %friend% are now friends! Total: %xfriends_friends%'
```

> [!NOTE]
> `FriendRequestSendEvent` runs asynchronously, and `getPlayer()` can be `null` for offline or proxy-triggered calls. On Folia, avoid `%player_world%` inside that event — use a thread-safe placeholder or a Kotlin/Java listener tracking duel state instead (like the example above).
