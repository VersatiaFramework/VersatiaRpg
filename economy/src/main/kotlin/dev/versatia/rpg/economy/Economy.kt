package dev.versatia.rpg.economy

import org.bukkit.entity.Player

/**
 * The money of the players online, in whole coins: that of the character each plays with VersatiaRpg-Characters, every
 * character having a wallet of its own, else the player's own. VersatiaRpg-Economy exposes it to the plugins started
 * after it; server thread. A change is saved at once and fires [BalanceChangedEvent][dev.versatia.rpg.economy.event.BalanceChangedEvent].
 * Show an amount in a message as [Money]: `arg("price", Money(5))`. See docs/economy.md.
 */
interface Economy {
    /** The money of [player], null while they play no character. */
    fun balance(player: Player): Long?

    /** Whether [player] has at least [amount]. */
    fun has(player: Player, amount: Long): Boolean

    /** Adds [amount], more than 0, to the money of [player]. */
    fun deposit(player: Player, amount: Long): EconomyResult

    /** Takes [amount], more than 0, from the money of [player]; nothing when they have less. */
    fun withdraw(player: Player, amount: Long): EconomyResult

    /** Sets the money of [player] to [amount], 0 or more. */
    fun set(player: Player, amount: Long): EconomyResult
}

/** What became of a change of [Economy]. */
enum class EconomyResult {
    /** The money changed. */
    DONE,

    /** The player plays no character, so they have no wallet. */
    NO_WALLET,

    /** A withdrawal of more than the player has; nothing was taken. */
    INSUFFICIENT,

    /** The wallet cannot hold so much (more than [Long.MAX_VALUE]); nothing was added. */
    TOO_MUCH,
}

/**
 * An amount of money in a message, `{price}`: "5 coins" in the style `money`, the words from the messages of
 * VersatiaRpg-Economy; `{price.amount}` is the number alone.
 */
@JvmInline
value class Money(val amount: Long)
