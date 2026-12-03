package dev.versatia.rpg.economy

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.economy.characters.CharactersLink
import dev.versatia.rpg.economy.characters.NoCharacters
import dev.versatia.rpg.economy.event.BalanceChangedEvent
import dev.versatia.rpg.economy.store.Purses
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.entity.Player

@ExposeSingleton
internal class EconomyImpl(private val purses: Purses, private val logger: Logger, private val characters: CharactersLink = NoCharacters) : Economy {
    override fun balance(player: Player) = characters.ownerOf(player)?.let { purses[player][it] }

    override fun has(player: Player, amount: Long) = (balance(player) ?: 0) >= amount

    override fun deposit(player: Player, amount: Long): EconomyResult {
        require(amount > 0) { "A deposit is more than 0, not $amount" }
        return change(player) { if (it > Long.MAX_VALUE - amount) null else it + amount }
    }

    override fun withdraw(player: Player, amount: Long): EconomyResult {
        require(amount > 0) { "A withdrawal is more than 0, not $amount" }
        if (!has(player, amount)) return if (balance(player) == null) EconomyResult.NO_WALLET else EconomyResult.INSUFFICIENT
        return change(player) { it - amount }
    }

    override fun set(player: Player, amount: Long): EconomyResult {
        require(amount >= 0) { "A balance is 0 or more, not $amount" }
        return change(player) { amount }
    }

    /** Sets the money of [player] to what [to] makes of it, null when the wallet cannot hold that; saves and announces it. */
    private fun change(player: Player, to: (Long) -> Long?): EconomyResult {
        val owner = characters.ownerOf(player) ?: return EconomyResult.NO_WALLET
        val before = purses[player][owner]
        val after = to(before) ?: return EconomyResult.TOO_MUCH
        purses.update(player) { it.with(owner, after) }
        purses.save(player.uniqueId).onFailureSync { logger.log(Level.SEVERE, "Could not save the money of ${player.name}", it) }
        if (after != before) BalanceChangedEvent(player, before, after).callEvent()
        return EconomyResult.DONE
    }
}
