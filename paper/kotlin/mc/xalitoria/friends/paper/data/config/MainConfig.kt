package mc.xalitoria.friends.paper.data.config

import com.charleskorn.kaml.MultiLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlComment
import com.charleskorn.kaml.YamlConfiguration
import com.xalitoria.friends.model.MessagePrivacy
import com.xalitoria.friends.model.Settings
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.redis.RedisConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Root `config.yml` model for XaliFriends on Paper. */
@Serializable
data class MainConfig(
    val debug: Boolean = false,
    val language: String = "en-us",
    @YamlComment("How dates are shown, such as 'friends since' and 'last seen'.")
    @SerialName("date-format")
    val dateFormat: String = "yyyy-MM-dd HH:mm:ss",
    val friends: Friends = Friends(),
    @YamlComment("What a player starts with, the first time they join. They change it with /friend toggle or in the settings menu.")
    val defaults: Defaults = Defaults(),
    val notifications: Notifications = Notifications(),
    @YamlComment("The friend menus are XaliMenu menus; they need XaliMenu and PlaceholderAPI.")
    val gui: Gui = Gui(),
    @YamlComment("The glyphs and button icons of the friend menus, for the plugin that serves your resource pack. Nothing is downloaded unless a handler is set.")
    val packs: Packs = Packs(),
    @YamlComment(
        "Each player's friends and settings are kept in memory while they are online, which is what private messages are",
        "checked against. Changes made on another server show up after this many seconds (or immediately with Redis/Velocity).",
    )
    val cache: Cache = Cache(),
    val database: DatabaseConfig = DatabaseConfig(
        tablePrefix = "xalifriends_",
        sqlite = DatabaseConfig.Sqlite("xalifriends.db"),
        remote = DatabaseConfig.Remote(database = "friends"),
    ),
    @YamlComment(
        "Optional Redis pub/sub for instant cross-server cache invalidations, notifications without a Velocity carrier,",
        "and shared locale syncing across servers with zero players online. Disabled by default.",
    )
    val redis: RedisConfig = RedisConfig(prefix = "xalifriends"),
    @YamlComment(
        "The proxy plugin (XaliFriends on Velocity) tells the servers where players are. It needs Velocity's modern",
        "forwarding: the secret is read from Paper's config/paper-global.yml. Without it everything works for this server alone.",
    )
    val proxy: Proxy = Proxy(),
    @YamlComment("Optional authenticated outgoing and incoming HTTP webhooks for dashboards, bots, and Discord logging.")
    val webhooks: Webhooks = Webhooks(),
    @YamlComment(
        "Moving the original FriendSystem's data in. It happens once, on the first start that finds its tables, and the",
        "original's tables are DROPPED afterwards: back the database up before that start.",
    )
    val migration: Migration = Migration(),
) {
    /** How the written menus look: [Gui.style], with `auto` settled by the pack installer's handler. */
    fun menuStyle(): Gui.Style = when (gui.style) {
        AUTO -> if (packs.handler == Packs.Handler.NEXO) NEXO else VANILLA
        else -> gui.style
    }

    /** Players per page of the friend list for legacy placeholder-based menus (catalog menus size themselves from their layout). */
    fun friendsPerPage(): Int = gui.friendsPerPage.takeIf { it > 0 } ?: 21

    /** Players per page of the request list for legacy placeholder-based menus (catalog menus size themselves from their layout). */
    fun requestsPerPage(): Int = gui.requestsPerPage.takeIf { it > 0 } ?: 21

    /** Friend-list limits, request expiry, and chat paging settings. */
    @Serializable
    data class Friends(
        @YamlComment(
            "A limit per group. A player gets the highest limit among the groups they have the permission",
            "xalifriends.group.<group> for, and always the default group's. false for no limit.",
        )
        val limit: Limit = Limit(),
        @YamlComment("Minutes a friend request stays open; 0 keeps it until it is answered.")
        @SerialName("request-expiry")
        val requestExpiry: Int = 0,
        @YamlComment("Lines per page of /friend list and /friend requests.")
        @SerialName("per-page")
        val perPage: Int = 5,
    ) {
        /** Permission-group friend cap settings. */
        @Serializable
        data class Limit(
            val enabled: Boolean = false,
            @SerialName("default-group")
            val defaultGroup: String = "default",
            val groups: Map<String, Int> = mapOf(
                "default"      to 5,
                "premium"      to 25,
                "premium-plus" to 50,
                "youtuber"     to 100,
                "moderator"    to 500,
            ),
        )
    }

    /** Default privacy and notification flags assigned to players on first join. */
    @Serializable
    data class Defaults(
        @SerialName("friend-requests")
        val friendRequests: Boolean = true,
        val notifications: Boolean = true,
        @YamlComment("ENABLED (everyone), FRIENDS_ONLY or DISABLED (nobody).")
        @SerialName("private-messages")
        val privateMessages: MessagePrivacy = MessagePrivacy.ENABLED,
        @SerialName("show-last-seen")
        val showLastSeen: Boolean = true,
        @YamlComment("Whether friends may jump to a player's server (with the proxy plugin).")
        val jump: Boolean = true,
        @SerialName("show-server")
        @YamlComment("Whether friends are told which server a player is on (with the proxy plugin).")
        val showServer: Boolean = true,
        @YamlComment("Whether friends are alerted when a player joins or leaves.")
        val alert: Boolean = true,
    ) {
        fun settings(): Settings = Settings(
            invites = friendRequests,
            notifications = notifications,
            messages = privateMessages,
            showLastSeen = showLastSeen,
            jump = jump,
            showServer = showServer,
            alert = alert,
        )
    }

    /** Join-time summary thresholds for online friends and pending requests. */
    @Serializable
    data class Notifications(
        @YamlComment("Tell a player who joins how many friends are online, once there are at least this many.")
        @SerialName("online-friends-minimum")
        val onlineFriendsMinimum: Int = 1,
        @YamlComment("The same for requests waiting for them.")
        @SerialName("requests-minimum")
        val requestsMinimum: Int = 1,
    )

    /** XaliMenu GUI style, menu ids, and legacy page-size settings. */
    @Serializable
    data class Gui(
        val enabled: Boolean = true,
        @YamlComment("The main menu /friend opens: an id such as xalifriends:friends, or the name of a menu of your own in plugins/XaliMenu/menus. The others are xalifriends:requests, profile, remove, settings-1 (and settings-2 in the nexo style).")
        val menu: String = "xalifriends:friends",
        @YamlComment(
            "How the written menus look: vanilla (plain items), nexo (the friend GUI pack's backgrounds and buttons, which needs the",
            "pack installed in Nexo) or auto, which is nexo when packs.handler is nexo. Only used when a menu is written: after a change, run /friend admin menus reset.",
        )
        val style: Style = Style.AUTO,
        @YamlComment(
            "Writes the menus that are missing from plugins/XaliFriends/menus (XaliMenu reads them as xalifriends:friends and so on). A file that is there is",
            "never changed: edit it and run /xmenu reload. /friend admin menus reset puts the shipped ones back and keeps yours as .conf.bak.",
        )
        @SerialName("write-menus")
        val writeMenus: Boolean = true,
        @YamlComment("Used only by legacy placeholder-based menus (%xfriends_friend_<n>_...%); paged catalog menus follow their own layout.")
        @SerialName("friends-per-page")
        val friendsPerPage: Int = 21,
        @SerialName("requests-per-page")
        val requestsPerPage: Int = 21,
    ) {
        /** Visual theme selected for shipped XaliMenu files. */
        @Serializable
        enum class Style {
            @SerialName("auto") AUTO,
            @SerialName("vanilla") VANILLA,
            @SerialName("nexo") NEXO,
        }
    }

    /** Resource-pack downloader settings for Nexo/ItemsAdder GUI packs. */
    @Serializable
    data class Packs(
        @YamlComment(
            "The plugin the packs are installed into: none, nexo or itemsadder. With none nothing is downloaded. Reload that plugin",
            "(/nexo reload, /iazip) after the first install and after each update.",
        )
        val handler: Handler = Handler.NONE,
        @YamlComment(
            "Where the zipped packs are downloaded from (https), for example the assets of a GitHub release. Each pack is fetched as",
            "<url>/<pack>-<handler>.zip and checked against <url>/<pack>-<handler>.zip.sha256, and only fetched again when that changes.",
        )
        val url: String = "https://github.com/Xalitoria/xali-friends-resourcepack/releases/latest/download",
        @YamlComment("The packs to install.")
        val install: List<String> = ["friends-gui"],
    ) {
        /** [folder] is the plugin folder under plugins/ that the pack is unpacked into. */
        @Serializable
        enum class Handler(val id: String, val folder: String?) {
            @SerialName("none") NONE("none", null),
            @SerialName("nexo") NEXO("nexo", "Nexo"),
            @SerialName("itemsadder") ITEMSADDER("itemsadder", "ItemsAdder"),
        }
    }

    /** Velocity proxy presence, `/friend jump`, synced messages, and server display-name settings. */
    @Serializable
    data class Proxy(
        val enabled: Boolean = true,
        @YamlComment("Whether /friend jump is on: a friend may be followed to their server.")
        val jump: Boolean = true,
        @SerialName("sync-messages")
        @YamlComment(
            "Use the language messages pushed by the Velocity proxy (plugins/xalifriends/language/<lang>.yml on Velocity)",
            "instead of managing language files on every server. Cached in proxy-messages.yml across restarts.",
        )
        val syncMessages: Boolean = true,
        @YamlComment("How a server is called to players, by the name it has on the proxy: survival: \"Survival\". Others show as they are.")
        @SerialName("server-names")
        val serverNames: Map<String, String> = emptyMap(),
    )

    /** Online friend-snapshot cache refresh interval settings. */
    @Serializable
    data class Cache(
        @SerialName("refresh-seconds")
        val refreshSeconds: Int = 30,
    )

    /** Outgoing event webhook and incoming HTTP API settings. */
    @Serializable
    data class Webhooks(
        val outgoing: Outgoing = Outgoing(),
        val incoming: Incoming = Incoming(),
    ) {
        /** Outgoing webhook payload format. */
        @Serializable
        enum class Format {
            @SerialName("json") JSON,
            @SerialName("discord") DISCORD,
        }

        /** Supported HTTP authentication schemes for webhooks. */
        @Serializable
        enum class AuthType {
            @SerialName("none") NONE,
            @SerialName("bearer") BEARER,
            @SerialName("header") HEADER,
            @SerialName("basic") BASIC,
            @SerialName("hmac-sha256") HMAC_SHA256,
        }

        /** Credentials and method used to authenticate outgoing or incoming webhook requests. */
        @Serializable
        data class Auth(
            @YamlComment("Authentication method: none, bearer, header, basic, or hmac-sha256.")
            val type: AuthType = AuthType.NONE,
            @YamlComment("Token used for bearer or header auth.")
            val token: String = "",
            @SerialName("header-name")
            @YamlComment("Header name used when type is header (e.g. X-API-Key).")
            val headerName: String = "X-API-Key",
            @YamlComment("Username for basic auth.")
            val username: String = "",
            @YamlComment("Password for basic auth.")
            val password: String = "",
            @YamlComment("Shared signing secret for hmac-sha256 (sends X-XaliFriends-Timestamp and X-XaliFriends-Signature: sha256=<hex>).")
            val secret: String = "",
        ) {
            override fun toString(): String = "Auth(type=$type, headerName=$headerName)"
        }

        /** Outgoing webhook target, retry, and event filter settings. */
        @Serializable
        data class Outgoing(
            val enabled: Boolean = false,
            @YamlComment("Destination HTTPS URL (or Discord webhook URL when format is discord).")
            val url: String = "",
            @SerialName("allow-insecure-http")
            @YamlComment("Allow plain http:// URLs (for local/internal services only).")
            val allowInsecureHttp: Boolean = false,
            @YamlComment("Payload format: json (structured event payload) or discord (embed message).")
            val format: Format = Format.JSON,
            val auth: Auth = Auth(),
            @YamlComment("Event types to send (empty sends all): request_sent, request_accepted, request_denied, friend_removed, favorite_toggled, setting_toggled, status_changed, friend_jumped.")
            val events: List<String> = [],
            @SerialName("timeout-seconds")
            val timeoutSeconds: Int = 10,
            @SerialName("max-retries")
            val maxRetries: Int = 3,
        )

        /** Incoming HTTP listener bind address, auth, and replay-window settings. */
        @Serializable
        data class Incoming(
            val enabled: Boolean = false,
            @YamlComment("Interface to bind. Keep 127.0.0.1 unless behind a reverse proxy or firewall.")
            val host: String = "127.0.0.1",
            val port: Int = 8193,
            @YamlComment("Required authentication for incoming requests: bearer, header, or hmac-sha256 (none is refused when enabled).")
            val auth: Auth = Auth(type = AuthType.BEARER),
            @SerialName("max-timestamp-skew-seconds")
            @YamlComment("Maximum clock skew accepted for hmac-sha256 X-XaliFriends-Timestamp headers.")
            val maxTimestampSkewSeconds: Long = 300,
        )
    }

    /** One-time legacy FriendSystem database migration settings. */
    @Serializable
    data class Migration(
        val enabled: Boolean = true,
        @YamlComment(
            "The prefix of the original's tables (player, friend, request), in this database. It must differ from",
            "database.table-prefix. These tables are dropped once their data is copied.",
        )
        @SerialName("legacy-prefix")
        val legacyPrefix: String = "",
        @YamlComment(
            "The original's SQLite file, when it isn't this plugin's own database (a path from this plugin's folder, or an",
            "absolute one). Leave empty when the original's tables are in the database above.",
        )
        @SerialName("legacy-sqlite-file")
        val legacySqliteFile: String = "",
        @YamlComment(
            "The zone the original's MySQL DATETIMEs are in (it kept them without one), such as Europe/Berlin; empty for the",
            "server's. An SQLite file is always UTC.",
        )
        @SerialName("legacy-time-zone")
        val legacyTimeZone: String = "",
        @YamlComment("Rows written to the database at a time.")
        @SerialName("batch-size")
        val batchSize: Int = 1000,
    )

    companion object {
        /** YAML codec for config.yml without column-80 scalar wrapping. */
        val YAML: Yaml = Yaml(
            configuration = YamlConfiguration(
                strictMode = false,
                encodeDefaults = true,
                breakScalarsAt = Int.MAX_VALUE,
                multiLineStringStyle = MultiLineStringStyle.Literal,
            ),
        )
    }
}
