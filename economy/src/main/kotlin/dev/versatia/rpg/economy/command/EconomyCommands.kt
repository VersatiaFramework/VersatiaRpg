package dev.versatia.rpg.economy.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.longArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.economy.Economy
import dev.versatia.rpg.economy.EconomyPlugin
import dev.versatia.rpg.economy.EconomyResult
import dev.versatia.rpg.economy.Money
import dev.versatia.text.arg
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/money` shows a player their own money; `/economy balance|give|take|set [player] [amount]` reads and changes the money
 * of an online player, the sender's own without a name. Registered only while the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object EconomyCommands {
    private const val MONEY = "money"
    private const val ECONOMY = "economy"
    const val MONEY_PERMISSION = "versatia.economy.command.money"
    const val ECONOMY_PERMISSION = "versatia.economy.command.economy"

    private enum class Change(val message: String) { GIVE("given"), TAKE("taken"), SET("set") }

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: EconomyPlugin, economy: Economy, messages: Messages) {
        commandAPICommand(MONEY, plugin) {
            withPermission(MONEY_PERMISSION)
            playerExecutor { player, _ ->
                economy.balance(player)?.let { messages["own-balance"].send(player, arg("money", Money(it))) } ?: messages["no-wallet"].send(player)
            }
        }
        commandAPICommand(ECONOMY, plugin) {
            withPermission(ECONOMY_PERMISSION)
            subcommand("balance") {
                playerArgument(optional = true)
                anyExecutor { sender, args -> withPlayer(sender, messages, args["player"] as String?) { balance(sender, economy, messages, it) } }
            }
            for (change in Change.entries) for (named in listOf(false, true)) subcommand(change.name.lowercase()) {
                if (named) playerArgument()
                longArgument("amount", min = if (change == Change.SET) 0 else 1)
                anyExecutor { sender, args ->
                    withPlayer(sender, messages, args["player"] as String?) { change(sender, economy, messages, it, change, args["amount"] as Long) }
                }
            }
        }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() {
        CommandAPI.unregister(MONEY, true)
        CommandAPI.unregister(ECONOMY, true)
    }

    private fun CommandAPICommand.playerArgument(optional: Boolean = false) =
        stringArgument("player", optional) { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }

    private fun withPlayer(sender: CommandSender, messages: Messages, name: String?, action: (Player) -> Unit) {
        val player = if (name == null) sender as? Player ?: return messages["who"].send(sender)
        else VersatiaEngine.playerOrNull(name) ?: return messages["unknown-player"].send(sender, arg("player", name))
        action(player)
    }

    private fun balance(sender: CommandSender, economy: Economy, messages: Messages, player: Player) =
        economy.balance(player)?.let { messages["balance"].send(sender, arg("player", player), arg("money", Money(it))) }
            ?: messages["player-without-wallet"].send(sender, arg("player", player))

    private fun change(sender: CommandSender, economy: Economy, messages: Messages, player: Player, change: Change, amount: Long) {
        val result = when (change) {
            Change.GIVE -> economy.deposit(player, amount)
            Change.TAKE -> economy.withdraw(player, amount)
            Change.SET -> economy.set(player, amount)
        }
        val balance = arg("balance", Money(economy.balance(player) ?: 0))
        when (result) {
            EconomyResult.DONE -> messages[change.message].send(sender, arg("player", player), arg("money", Money(amount)), balance)
            EconomyResult.NO_WALLET -> messages["player-without-wallet"].send(sender, arg("player", player))
            EconomyResult.INSUFFICIENT -> messages["insufficient"].send(sender, arg("player", player), balance)
            EconomyResult.TOO_MUCH -> messages["too-much"].send(sender, arg("player", player))
        }
    }
}
