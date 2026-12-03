package dev.versatia.rpg.economy

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.characters.Characters
import org.bukkit.entity.Player

/** What became of a change of a character's money, see [CharacterEconomy]. */
enum class EconomyResult {
    /** The balance was changed. */
    DONE,

    /** The player plays no character, as in the lobby, so there is no wallet. */
    NO_CHARACTER,

    /** The wallet of the character is not in memory yet; it loads when the character is selected. */
    NOT_LOADED,

    /** A withdrawal of more than the wallet holds. */
    INSUFFICIENT,

    /** The amount is not positive (not negative, for a set). */
    INVALID,

    /** The change was refused: the balance would overflow, or the wallet was held by a database transaction. */
    REFUSED,
}

/**
 * The money of the character a player is playing: every character has a wallet of its own. The balance is a whole
 * number of the currency named in `config.yml`. Every call touches memory only, so it is safe on any thread, the
 * server thread included; a change is saved in the background.
 *
 * Other plugins receive this singleton by injection, with VersatiaRpg-Economy in `depend:` and the JAR as `compileOnly`.
 */
@ExposeSingleton
class CharacterEconomy internal constructor(
    private val characters: Characters,
    private val wallets: Wallets,
    private val currency: CurrencySettings,
) {
    /** The money of the character [player] plays, or null when they play none or its wallet is not loaded yet. */
    fun balance(player: Player): Long? {
        val characterId = characters.get(player)?.id ?: return null
        return wallets[characterId]?.balance
    }

    /** Whether the character [player] plays holds at least [amount]. */
    fun has(player: Player, amount: Long): Boolean {
        val held = balance(player) ?: return false
        return held >= amount
    }

    /** Adds [amount], which must be positive, to the character [player] plays. */
    fun deposit(player: Player, amount: Long): EconomyResult {
        if (amount <= 0) return EconomyResult.INVALID
        return change(player) { wallet -> wallet.deposited(amount) }
    }

    /** Takes [amount], which must be positive, from the character [player] plays; nothing is taken without enough. */
    fun withdraw(player: Player, amount: Long): EconomyResult {
        if (amount <= 0) return EconomyResult.INVALID
        return change(player, insufficient = { wallet -> wallet.balance < amount }) { wallet -> wallet.withdrawn(amount) }
    }

    /** Sets the money of the character [player] plays to [amount], which is not negative. */
    fun set(player: Player, amount: Long): EconomyResult {
        if (amount < 0) return EconomyResult.INVALID
        return change(player) { wallet -> wallet.copy(balance = amount) }
    }

    /** [amount] with its currency name in the right Polish form: "1 poteflon", "3 poteflony", "5 poteflonów". */
    fun format(amount: Long): String = currency.format(amount)

    /** The currency name for [amount], without the number. */
    fun currencyName(amount: Long): String = currency.name(amount)

    private fun change(
        player: Player,
        insufficient: (Wallet) -> Boolean = { false },
        transform: (Wallet) -> Wallet?,
    ): EconomyResult {
        val characterId = characters.get(player)?.id ?: return EconomyResult.NO_CHARACTER
        val current = wallets[characterId] ?: return EconomyResult.NOT_LOADED
        if (insufficient(current)) return EconomyResult.INSUFFICIENT
        wallets.tryUpdate(characterId, transform) ?: return EconomyResult.REFUSED
        wallets.save(characterId)
        return EconomyResult.DONE
    }
}
