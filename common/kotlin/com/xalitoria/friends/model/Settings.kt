package com.xalitoria.friends.model

/**
 * The settings a player can toggle via `/friend toggle` or the settings menu.
 *
 * Each entry has a canonical verbose [key] (used in commands, tab-completion, menus, and placeholders)
 * plus optional English shorthand [aliases] accepted everywhere a setting is parsed.
 */
enum class SettingKey(
    val key: String,
    val aliases: List<String> = [],
) {
    INVITES("invites", ["invs", "inv"]),
    NOTIFICATIONS("notifications", ["notifs", "notify"]),
    MESSAGES("messages", ["msgs", "msg"]),
    LAST_SEEN("lastseen"),
    JUMP("jump"),
    SERVER("server"),
    ALERT("alert", ["alerts"]);

    /** Allowed fixed-form condition values for this setting in XaliMenu (`xalifriends:setting`). */
    val allowedValues: Set<String>
        get() = if (this == MESSAGES) MessagePrivacy.STATE_NAMES else BOOLEAN_VALUES

    /** Default condition value when `value` is omitted in `xalifriends:setting`. */
    val defaultConditionValue: String
        get() = if (this == MESSAGES) MessagePrivacy.ENABLED.stateName else "on"

    /** Canonical tab-completion value suggestions for `/friend toggle <setting> [value]`. */
    fun suggestedValues(): List<String> = if (this == MESSAGES) MESSAGE_SUGGESTIONS else BOOLEAN_SUGGESTIONS

    /** Whether [input] matches this setting's canonical [key] or any of its [aliases] (case-insensitive). */
    fun matches(input: String): Boolean {
        val candidate = input.trim()
        return key.equals(candidate, ignoreCase = true) || aliases.any { it.equals(candidate, ignoreCase = true) }
    }

    companion object {
        private val BOOLEAN_VALUES = setOf("on", "off")
        val BOOLEAN_SUGGESTIONS: List<String> = ["true", "false"]
        val MESSAGE_SUGGESTIONS: List<String> = ["none", "friends", "all"]

        /** Resolves [input] by canonical key or shorthand alias (case-insensitive), or null if unknown. */
        fun of(input: String): SettingKey? = entries.firstOrNull { it.matches(input) }

        /** Parses a human-friendly boolean argument (`true`/`false`/`on`/`off`/`yes`/`no`/`enabled`/`disabled`). */
        fun parseBoolean(input: String): Boolean? = when (input.trim().lowercase()) {
            "true", "on", "yes", "enable", "enabled" -> true
            "false", "off", "no", "disable", "disabled" -> false
            else -> null
        }

        /** Canonical keys in declaration order for help, tab-completion, and validation errors. */
        fun canonicalNames(): List<String> = entries.map { it.key }
    }
}

/** Who may send a player private messages; stored as 0, 1 and 2 in the database. */
enum class MessagePrivacy(val id: Int, val stateName: String) {
    DISABLED(0, "nobody"),
    FRIENDS_ONLY(1, "friends"),
    ENABLED(2, "everyone");

    /** Cycles through the three privacy levels: no one -> friends only -> everyone -> no one. */
    fun toggled(): MessagePrivacy = when (this) {
        DISABLED -> FRIENDS_ONLY
        FRIENDS_ONLY -> ENABLED
        ENABLED -> DISABLED
    }

    companion object {
        /** Fixed machine names accepted by menus and returned by `_state` placeholders. */
        val STATE_NAMES: Set<String> = entries.mapTo(LinkedHashSet()) { it.stateName }

        fun of(id: Int?): MessagePrivacy? = entries.firstOrNull { it.id == id }

        /** Parses command/webhook values (`none`/`nobody`/`disabled`/`off`, `friends`/`friends_only`, `all`/`everyone`/`enabled`/`on`). */
        fun parse(input: String): MessagePrivacy? = when (input.trim().lowercase()) {
            "none", "nobody", "noone", "disabled", "off", "false" -> DISABLED
            "friends", "friend", "friends_only", "friends-only" -> FRIENDS_ONLY
            "all", "everyone", "enabled", "on", "true" -> ENABLED
            else -> null
        }
    }
}

/** A player's per-account friend and privacy settings. */
data class Settings(
    val invites: Boolean = true,
    val notifications: Boolean = true,
    val messages: MessagePrivacy = MessagePrivacy.ENABLED,
    val showLastSeen: Boolean = true,
    /** Whether friends may jump to this player's server. */
    val jump: Boolean = true,
    /** Whether friends are told which server this player is on. */
    val showServer: Boolean = true,
    /** Whether friends are alerted when this player joins or leaves. */
    val alert: Boolean = true,
) {
    /** Returns the boolean value for a boolean [SettingKey] (`false` for [SettingKey.MESSAGES]). */
    fun isEnabled(key: SettingKey): Boolean = when (key) {
        SettingKey.INVITES -> invites
        SettingKey.NOTIFICATIONS -> notifications
        SettingKey.LAST_SEEN -> showLastSeen
        SettingKey.JUMP -> jump
        SettingKey.SERVER -> showServer
        SettingKey.ALERT -> alert
        SettingKey.MESSAGES -> messages != MessagePrivacy.DISABLED
    }

    /** Fixed machine state for [key]: `on`/`off`, or `everyone`/`friends`/`nobody` for [SettingKey.MESSAGES]. */
    fun stateOf(key: SettingKey): String = when (key) {
        SettingKey.INVITES -> booleanState(invites)
        SettingKey.NOTIFICATIONS -> booleanState(notifications)
        SettingKey.MESSAGES -> messages.stateName
        SettingKey.LAST_SEEN -> booleanState(showLastSeen)
        SettingKey.JUMP -> booleanState(jump)
        SettingKey.SERVER -> booleanState(showServer)
        SettingKey.ALERT -> booleanState(alert)
    }

    /** Returns a copy of these settings with [key] flipped (or cycled for [SettingKey.MESSAGES]). */
    fun toggled(key: SettingKey): Settings = when (key) {
        SettingKey.INVITES -> copy(invites = !invites)
        SettingKey.NOTIFICATIONS -> copy(notifications = !notifications)
        SettingKey.MESSAGES -> copy(messages = messages.toggled())
        SettingKey.LAST_SEEN -> copy(showLastSeen = !showLastSeen)
        SettingKey.JUMP -> copy(jump = !jump)
        SettingKey.SERVER -> copy(showServer = !showServer)
        SettingKey.ALERT -> copy(alert = !alert)
    }

    /** Returns a copy of these settings with [key] explicitly set from [raw], or null if [raw] is not valid for [key]. */
    fun withValue(key: SettingKey, raw: String): Settings? = when (key) {
        SettingKey.MESSAGES -> MessagePrivacy.parse(raw)?.let { copy(messages = it) }
        else -> SettingKey.parseBoolean(raw)?.let { enabled ->
            when (key) {
                SettingKey.INVITES -> copy(invites = enabled)
                SettingKey.NOTIFICATIONS -> copy(notifications = enabled)
                SettingKey.LAST_SEEN -> copy(showLastSeen = enabled)
                SettingKey.JUMP -> copy(jump = enabled)
                SettingKey.SERVER -> copy(showServer = enabled)
                SettingKey.ALERT -> copy(alert = enabled)
                SettingKey.MESSAGES -> this
            }
        }
    }

    /** Returns a copy of these settings with [key] set to the value in [other]. */
    fun withSettingFrom(key: SettingKey, other: Settings): Settings = when (key) {
        SettingKey.INVITES -> copy(invites = other.invites)
        SettingKey.NOTIFICATIONS -> copy(notifications = other.notifications)
        SettingKey.MESSAGES -> copy(messages = other.messages)
        SettingKey.LAST_SEEN -> copy(showLastSeen = other.showLastSeen)
        SettingKey.JUMP -> copy(jump = other.jump)
        SettingKey.SERVER -> copy(showServer = other.showServer)
        SettingKey.ALERT -> copy(alert = other.alert)
    }

    /** Resets every setting for which [allowed] returns false to its value in [defaults]. */
    fun enforceDefaults(defaults: Settings, allowed: (SettingKey) -> Boolean): Settings {
        var result = this
        for (key in SettingKey.entries) {
            if (!allowed(key)) result = result.withSettingFrom(key, defaults)
        }
        return result
    }

    private fun booleanState(enabled: Boolean): String = if (enabled) "on" else "off"
}
