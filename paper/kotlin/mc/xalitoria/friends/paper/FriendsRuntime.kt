package mc.xalitoria.friends.paper

import com.xalitoria.util.message.SafeFiller
import com.xalitoria.util.message.localeOf
import com.xalitoria.friends.config.MessageConfig
import com.xalitoria.util.config.YamlFile
import kotlinx.coroutines.CoroutineScope
import mc.xalitoria.friends.paper.data.config.MainConfig
import mc.xalitoria.friends.paper.external.ChatHook
import mc.xalitoria.friends.paper.external.MenuHook
import mc.xalitoria.friends.paper.external.VanishHook
import mc.xalitoria.friends.paper.proxy.ProxyLink
import mc.xalitoria.friends.paper.redis.RedisSync
import mc.xalitoria.friends.paper.service.FriendCache
import mc.xalitoria.friends.paper.service.FriendService
import mc.xalitoria.friends.paper.service.Listings
import mc.xalitoria.friends.paper.service.Presentation
import mc.xalitoria.friends.paper.webhook.WebhookDispatcher
import org.bukkit.Server
import org.bukkit.command.CommandSender
import java.util.logging.Logger

/**
 * Runtime contract implemented by [XaliFriends] and by lightweight test doubles, allowing [FriendService],
 * [FriendCommand], [FriendCache], [Presentation], [Listings], and [mc.xalitoria.friends.paper.api.FriendsApiImpl]
 * to be thoroughly tested against a real SQLite database and real Brigadier dispatcher without a Paper server.
 */
interface FriendsRuntime {
    val bukkitServer: Server
    val log: Logger
    val scope: CoroutineScope
    val config: YamlFile<MainConfig>
    val messages: MessageConfig

    /** Fills the `{name}`s of [messages], writing numbers the way the language does. */
    val filler: SafeFiller get() = SafeFiller(localeOf(config.data.language))
    val cache: FriendCache
    val service: FriendService
    val presentation: Presentation
    val listings: Listings
    val vanish: VanishHook
    val chat: ChatHook?
    val menu: MenuHook?
    val link: ProxyLink?
    val redis: RedisSync?
    val webhooks: WebhookDispatcher?

    fun reload()
    suspend fun installPacks(sender: CommandSender? = null)
    fun requestCutoff(): Long?
    fun runGlobal(block: () -> Unit)
    fun runOwned(sender: CommandSender, block: () -> Unit)
}
