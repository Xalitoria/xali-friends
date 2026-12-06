# XaliFriends Public API

`friends/api` (`net.xalitoria.friends`) exposes only JDK and Bukkit types via Bukkit's `ServicesManager`.

```kotlin
val friends = XaliFriendsApi.get()

// Fast in-memory check (any thread)
val areFriendsNow = friends.areFriendsCached(a, b)

// Authoritative async database lookup
friends.areFriends(a, b).thenAccept { result ->
    // handle result
}

// Check visibility respecting vanish
val seesOnline = friends.isVisibleOnline(viewer, targetUuid)
```

## Events (`net.xalitoria.friends.event`)

Events fire asynchronously so gameplay threads are never blocked; dispatch world/inventory mutations onto the player's scheduler:
`FriendRequestSendEvent`, `FriendRequestAcceptEvent`, `FriendRequestDenyEvent`, `FriendRemoveEvent`, `FriendFavoriteToggleEvent`, `FriendSettingToggleEvent`, `FriendStatusChangeEvent`, `FriendJumpEvent`, `FriendOnlineNotifyEvent`.
