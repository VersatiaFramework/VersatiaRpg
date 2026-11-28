package dev.versatia.rpg.items.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.items.ItemsImpl
import dev.versatia.rpg.items.ItemsPlugin
import dev.versatia.text.arg
import org.bukkit.command.CommandSender
import org.bukkit.inventory.ItemStack

/**
 * `/items list` lists the types of items.yml, `/items give <player> <type> [amount]` gives items of one, what the
 * inventory cannot hold dropped at the player's feet. Registered only while the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object ItemsCommand {
    const val NAME = "items"
    const val PERMISSION = "versatia.items.command.items"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: ItemsPlugin, items: ItemsImpl, messages: Messages) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            subcommand("give") {
                stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                stringArgument("type") { replaceSuggestions(ArgumentSuggestions.stringCollection { items.types.keys }) }
                integerArgument("amount", min = 1, optional = true)
                anyExecutor { sender, args -> give(sender, items, messages, args["player"] as String, args["type"] as String, args["amount"] as Int? ?: 1) }
            }
            subcommand("list") {
                anyExecutor { sender, _ -> list(sender, items, messages) }
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    private fun give(sender: CommandSender, items: ItemsImpl, messages: Messages, name: String, typeId: String, amount: Int) {
        val player = VersatiaEngine.playerOrNull(name) ?: return messages["give.offline"].send(sender, arg("name", name))
        val type = items.types[typeId]
            ?: return messages["give.unknown-type"].send(sender, arg("id", typeId), arg("types", items.types.keys.joinToString().ifEmpty { "-" }))
        val most = ItemStack.of(type.material).maxStackSize
        val stacks = (0 until amount step most).map { items.create(type.id, minOf(most, amount - it)) }
        val shown = stacks.first().clone()
        val leftovers = player.inventory.addItem(*stacks.toTypedArray()).values
        for (leftover in leftovers) player.world.dropItem(player.location, leftover)
        messages["give.given"].send(sender, arg("player", player), arg("amount", amount), arg("item", shown))
        val dropped = leftovers.sumOf { it.amount }
        if (dropped > 0) messages["give.dropped"].send(sender, arg("player", player), arg("amount", dropped))
    }

    private fun list(sender: CommandSender, items: ItemsImpl, messages: Messages) {
        if (items.types.isEmpty()) return messages["list.none"].send(sender)
        messages["list.heading"].send(sender)
        for (id in items.types.keys) messages["list.type"].send(sender, arg("id", id), arg("name", messages["item.$id.name"].get()))
    }
}
