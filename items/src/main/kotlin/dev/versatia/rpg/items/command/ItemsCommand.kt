package dev.versatia.rpg.items.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.greedyStringArgument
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
import dev.versatia.rpg.items.ParameterProblem
import dev.versatia.text.arg
import org.bukkit.command.CommandSender
import org.bukkit.inventory.ItemStack

/**
 * `/items list` lists the types of items.yml, `/items give <player> <type> [amount] [name:value...]` gives items of one,
 * made with the values of its parameters, what the inventory cannot hold dropped at the player's feet. Registered only
 * while the CommandAPI plugin is on the server.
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
                greedyStringArgument("options", optional = true) {
                    replaceSuggestions(
                        ArgumentSuggestions.stringCollection { info -> suggestions(items, info.previousArgs()["type"] as? String, info.currentArg()) },
                    )
                }
                anyExecutor { sender, args -> give(sender, items, messages, args["player"] as String, args["type"] as String, args["options"] as String? ?: "") }
            }
            subcommand("list") {
                anyExecutor { sender, _ -> list(sender, items, messages) }
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    /**
     * The parameters of the type [typeId] not given yet in [typed], each as `name:` after the words before it: the
     * argument takes the rest of the line, so a suggestion replaces all of it.
     */
    private fun suggestions(items: ItemsImpl, typeId: String?, typed: String): List<String> {
        val type = typeId?.let(items.types::get) ?: return emptyList()
        val before = typed.substringBeforeLast(' ', "")
        val given = before.split(' ').map { it.substringBefore(':') }.toSet()
        val prefix = if (before.isEmpty()) "" else "$before "
        return type.parameters.filter { it !in given }.map { "$prefix$it:" }
    }

    private fun give(sender: CommandSender, items: ItemsImpl, messages: Messages, name: String, typeId: String, options: String) {
        val player = VersatiaEngine.playerOrNull(name) ?: return messages["give.offline"].send(sender, arg("name", name))
        val type = items.types[typeId]
            ?: return messages["give.unknown-type"].send(sender, arg("id", typeId), arg("types", items.types.keys.joinToString().ifEmpty { "-" }))
        var amount = 1
        val parameters = LinkedHashMap<String, String>()
        for ((index, option) in options.split(' ').filter { it.isNotEmpty() }.withIndex()) {
            val count = option.toIntOrNull()
            when {
                index == 0 && count != null && count >= 1 -> amount = count
                ':' in option -> parameters[option.substringBefore(':')] = option.substringAfter(':')
                else -> return messages["give.bad-option"].send(sender, arg("option", option))
            }
        }
        when (val problem = items.problemOf(type, parameters)) {
            null -> Unit
            is ParameterProblem.Unknown -> return messages["give.unknown-parameter"].send(
                sender, arg("type", type.id), arg("name", problem.name), arg("parameters", type.parameters.joinToString().ifEmpty { "-" }),
            )
            is ParameterProblem.Missing -> return messages["give.missing-parameter"].send(sender, arg("type", type.id), arg("name", problem.name))
            is ParameterProblem.BadValue -> return messages["give.bad-value"].send(sender, arg("name", problem.name), arg("value", problem.value))
        }
        val most = ItemStack.of(type.material).maxStackSize
        val stacks = (0 until amount step most).map { items.create(type.id, minOf(most, amount - it), parameters) }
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
