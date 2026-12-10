package mc.xalitoria.friends.paper.service

import com.xalitoria.friends.model.MessagePrivacy
import mc.xalitoria.friends.paper.data.model.Snapshot
import java.util.UUID

/** Who a player takes private messages from. */
object MessageRule {
    /**
     * Whether [sender] (null for the console) may message the player whose data is [receiver]. Nothing is known about a
     * player whose data didn't load, which lets the message through rather than silencing everyone while the database is down.
     */
    fun allows(receiver: Snapshot?, sender: UUID?, privacy: MessagePrivacy? = receiver?.settings?.messages): Boolean {
        if (sender == null || receiver == null) return true
        return when (privacy ?: receiver.settings.messages) {
            MessagePrivacy.ENABLED -> true
            MessagePrivacy.FRIENDS_ONLY -> sender in receiver.friendIds
            MessagePrivacy.DISABLED -> false
        }
    }
}
