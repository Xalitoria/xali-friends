package mc.xalitoria.friends.paper.external

import com.xalitoria.friends.model.SettingKey
import mc.xalitoria.friends.paper.XaliFriends
import mc.xalitoria.friends.paper.service.MessageRule
import net.xalitoria.chat.NetworkPlayers
import net.xalitoria.chat.PrivateMessageGate
import org.bukkit.entity.Player
import org.bukkit.plugin.ServicePriority

/**
 * XaliChat's side of this plugin: it asks the gate registered here before it delivers a private message, and it knows
 * who is online on the other servers. Only made when XaliChat is installed, since it loads XaliChat's classes.
 */
class ChatHook(private val plugin: XaliFriends) {
    private val gate = PrivateMessageGate { sender, receiver ->
        val snapshot = plugin.cache.get(receiver.uniqueId)
        val privacy = snapshot?.let { snap ->
            if (plugin.service.canToggle(receiver, SettingKey.MESSAGES)) snap.settings.messages
            else plugin.config.data.defaults.privateMessages
        }
        MessageRule.allows(snapshot, sender, privacy)
    }

    fun register() {
        plugin.server.servicesManager.register(PrivateMessageGate::class.java, gate, plugin, ServicePriority.Normal)
    }

    fun isOnline(name: String, viewer: Player?): Boolean =
        plugin.server.servicesManager.load(NetworkPlayers::class.java)?.isOnline(name, viewer) == true
}
