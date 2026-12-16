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

/**
 * `/items list` lists the types and the sets of items.yml, `/items give <player> <type or set> [amount] [name:value...]`
 * gives items of one type, or of every type of a set, made with the values of their parameters, what the inventory cannot
 * hold dropped at the player's feet. A value goes to every item of a set that has a parameter of the name. Registered
 * only while the CommandAPI plugin is on the server.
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
                stringArgument("type") { replaceSuggestions(ArgumentSuggestions.stringCollection { items.types.keys + items.sets.keys }) }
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
     * The parameters of the type or set [typeId] not given yet in [typed], each as `name:` after the words before it, or the
     * values of the one being typed (`name:value`) when a plugin added it: the argument takes the rest of the line, so a suggestion replaces all of it.
     */
    private fun suggestions(items: ItemsImpl, typeId: String?, typed: String): List<String> {
        val parameters = typeId?.let { items.types[it]?.let(items::parameterNamesOf) ?: items.sets[it]?.let(items::parameterNamesOf) } ?: return emptyList()
        val before = typed.substringBeforeLast(' ', "")
        val given = before.split(' ').map { it.substringBefore(':') }.toSet()
        val prefix = if (before.isEmpty()) "" else "$before "
        val left = parameters.filter { it !in given }
        val current = typed.substringAfterLast(' ').substringBefore(':', "")
        return if (current in left) items.valuesOf(current).map { "$prefix$current:$it" } else left.map { "$prefix$it:" }
    }

    private fun give(sender: CommandSender, items: ItemsImpl, messages: Messages, name: String, typeId: String, options: String) {
        val player = VersatiaEngine.playerOrNull(name) ?: return messages["give.offline"].send(sender, arg("name", name))
        val type = items.types[typeId]
        val set = items.sets[typeId]
        if (type == null && set == null) {
            return messages["give.unknown-type"].send(sender, arg("id", typeId), arg("types", (items.types.keys + items.sets.keys).joinToString().ifEmpty { "-" }))
        }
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
        val id = type?.id ?: typeId
        val known = type?.let(items::parameterNamesOf) ?: items.parameterNamesOf(set!!)
        when (val problem = if (type != null) items.problemOf(type, parameters) else items.problemOf(set!!, parameters)) {
            null -> Unit
            is ParameterProblem.Unknown -> return messages["give.unknown-parameter"].send(
                sender, arg("type", id), arg("name", problem.name), arg("parameters", known.joinToString().ifEmpty { "-" }),
            )
            is ParameterProblem.Missing -> return messages["give.missing-parameter"].send(sender, arg("type", id), arg("name", problem.name))
            is ParameterProblem.UnknownValue -> return messages["give.unknown-value"].send(
                sender, arg("name", problem.name), arg("value", problem.value), arg("values", problem.values.joinToString()),
            )
            is ParameterProblem.BadValue -> return messages["give.bad-value"].send(sender, arg("name", problem.name), arg("value", problem.value))
        }
        val stacks = if (type != null) items.createStacks(type, amount, parameters) else items.createStacks(set!!, amount, parameters)
        val shown = stacks.first().clone()
        val leftovers = player.inventory.addItem(*stacks.toTypedArray()).values
        for (leftover in leftovers) player.world.dropItem(player.location, leftover)
        if (type != null) messages["give.given"].send(sender, arg("player", player), arg("amount", amount), arg("item", shown))
        else messages["give.given-set"].send(sender, arg("player", player), arg("amount", amount), arg("set", id), arg("items", set!!.types.size))
        val dropped = leftovers.sumOf { it.amount }
        if (dropped > 0) messages["give.dropped"].send(sender, arg("player", player), arg("amount", dropped))
    }

    private fun list(sender: CommandSender, items: ItemsImpl, messages: Messages) {
        if (items.types.isEmpty()) return messages["list.none"].send(sender)
        messages["list.heading"].send(sender)
        for (id in items.types.keys) messages["list.type"].send(sender, arg("id", id), arg("name", messages["item.$id.name"].get()))
        if (items.sets.isEmpty()) return
        messages["list.sets-heading"].send(sender)
        for ((id, set) in items.sets) messages["list.set"].send(sender, arg("id", id), arg("types", set.types.joinToString { it.id }))
    }
}
