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
import dev.versatia.rpg.economy.CharacterEconomy
import dev.versatia.rpg.economy.EconomyResult
import dev.versatia.rpg.economy.EconomyPlugin
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.text.arg
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/economy`: a player reads their own wallet; an operator reads and changes the wallet of the character an online
 * player is playing.
 */
@ConditionalOnPlugin("CommandAPI")
@LocalBean
internal class EconomyCommand(
    private val plugin: EconomyPlugin,
    private val economy: CharacterEconomy,
    private val messages: Messages,
) {
    private enum class Change(val messageKey: String) {
        GIVE("economy.given"),
        TAKE("economy.taken"),
        SET("economy.set"),
    }

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = commandAPICommand(NAME, plugin) {
        anyExecutor { sender, _ -> messages["economy.usage"].send(sender) }
        subcommand("balance") {
            withPermission(BALANCE_PERMISSION)
            playerExecutor { player, _ -> showOwnBalance(player) }
        }
        subcommand("check") {
            withPermission(MANAGE_PERMISSION)
            stringArgument("player") { replaceSuggestions(onlinePlayerSuggestions()) }
            anyExecutor { sender, arguments -> check(sender, arguments["player"] as String) }
        }
        changeSubcommand("give", Change.GIVE, min = 1)
        changeSubcommand("take", Change.TAKE, min = 1)
        changeSubcommand("set", Change.SET, min = 0)
    }

    private fun CommandAPICommand.changeSubcommand(name: String, change: Change, min: Long) {
        subcommand(name) {
            withPermission(MANAGE_PERMISSION)
            stringArgument("player") { replaceSuggestions(onlinePlayerSuggestions()) }
            longArgument("amount", min = min)
            anyExecutor { sender, arguments ->
                applyChange(sender, arguments["player"] as String, arguments["amount"] as Long, change)
            }
        }
    }

    private fun showOwnBalance(player: Player) {
        val balance = economy.balance(player)
        if (balance == null) {
            messages["economy.error.own-unavailable"].send(player)
        } else {
            messages["economy.balance.self"].send(player, arg("amount", economy.format(balance)))
        }
    }

    private fun check(sender: CommandSender, playerName: String) {
        val target = VersatiaEngine.playerOrNull(playerName)
            ?: return messages["economy.error.player-not-found"].send(sender, arg("player", playerName))
        val balance = economy.balance(target)
            ?: return messages["economy.error.unavailable"].send(sender, arg("player", target.name))
        messages["economy.balance.other"].send(sender, arg("player", target.name), arg("amount", economy.format(balance)))
    }

    private fun applyChange(sender: CommandSender, playerName: String, amount: Long, change: Change) {
        val target = VersatiaEngine.playerOrNull(playerName)
            ?: return messages["economy.error.player-not-found"].send(sender, arg("player", playerName))
        val result = when (change) {
            Change.GIVE -> economy.deposit(target, amount)
            Change.TAKE -> economy.withdraw(target, amount)
            Change.SET -> economy.set(target, amount)
        }
        val balance = economy.balance(target) ?: 0L
        when (result) {
            EconomyResult.DONE -> messages[change.messageKey].send(
                sender,
                arg("player", target.name),
                arg("amount", economy.format(amount)),
                arg("balance", economy.format(balance)),
            )
            EconomyResult.NO_CHARACTER, EconomyResult.NOT_LOADED ->
                messages["economy.error.unavailable"].send(sender, arg("player", target.name))
            EconomyResult.INSUFFICIENT -> messages["economy.error.insufficient"].send(
                sender,
                arg("player", target.name),
                arg("balance", economy.format(balance)),
            )
            EconomyResult.INVALID, EconomyResult.REFUSED ->
                messages["economy.error.refused"].send(sender, arg("player", target.name))
        }
    }

    /** Online player names. Read from memory, so it can answer on the server thread. */
    private fun onlinePlayerSuggestions(): ArgumentSuggestions<CommandSender> =
        ArgumentSuggestions.strings { VersatiaEngine.onlinePlayers.map(Player::getName).toTypedArray() }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    private companion object {
        const val NAME = "economy"
        const val BALANCE_PERMISSION = "versatia.versatia-rpg-economy.command.economy"
        const val MANAGE_PERMISSION = "versatia.versatia-rpg-economy.command.manage"
    }
}
