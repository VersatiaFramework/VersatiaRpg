package dev.versatia.rpg.shops.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.ShopService
import dev.versatia.rpg.shops.Shops
import dev.versatia.rpg.shops.ShopsPlugin
import dev.versatia.text.arg
import org.bukkit.entity.Player

/** `/shop list` names every shop, `/shop open <id>` opens one's window. Registered only while CommandAPI is on the server. */
@ConditionalOnPlugin("CommandAPI")
internal object ShopCommand {
    const val NAME = "shop"
    const val PERMISSION = "versatia.shops.command.shop"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: ShopsPlugin, shops: Shops, messages: Messages) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            stringArgument("shop", optional = true) {
                replaceSuggestions(ArgumentSuggestions.stringCollection { shops.ids() })
            }
            anyExecutor { sender, args ->
                val player = sender as? Player ?: return@anyExecutor messages["shop.who"].send(sender)
                val id = args["shop"] as String?
                if (id == null) {
                    val ids = shops.ids()
                    if (ids.isEmpty()) return@anyExecutor messages["shop.empty"].send(player)
                    messages["shop.list-heading"].send(player)
                    ids.forEach { messages["shop.list-line"].send(player, arg("shop", it)) }
                    return@anyExecutor
                }
                if (!player.hasPermission(ShopService.USE_PERMISSION)) {
                    return@anyExecutor messages["open.no-permission"].send(player)
                }
                shops.open(player, id)
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
