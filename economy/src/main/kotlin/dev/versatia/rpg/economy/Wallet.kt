package dev.versatia.rpg.economy

import java.util.UUID

/**
 * The money of one character, a row of `wallets`. Immutable: the store saves what changed between two values, so a
 * balance is changed with [deposited], [withdrawn] or `copy`, never in place.
 */
internal data class Wallet(
    val characterId: UUID,
    val balance: Long = 0,
) {
    /** The wallet with [amount] more, or null when the balance would not fit in a `Long`. [amount] must be positive. */
    fun deposited(amount: Long): Wallet? {
        require(amount > 0) { "A deposit must be positive, was $amount." }
        return if (balance > Long.MAX_VALUE - amount) null else copy(balance = balance + amount)
    }

    /** The wallet with [amount] less, or null when it holds less than that. [amount] must be positive. */
    fun withdrawn(amount: Long): Wallet? {
        require(amount > 0) { "A withdrawal must be positive, was $amount." }
        return if (balance < amount) null else copy(balance = balance - amount)
    }
}
