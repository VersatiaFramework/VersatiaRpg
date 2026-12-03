package dev.versatia.rpg.economy.store

import java.util.UUID

/** The money of one account: a balance per owner, each of its characters with VersatiaRpg-Characters, else the player. */
internal data class Purse(val account: UUID, val balances: Map<UUID, Long> = emptyMap()) {
    operator fun get(owner: UUID) = balances[owner] ?: 0

    /** The purse with [balance] as the money of [owner]; an empty wallet leaves no entry. */
    fun with(owner: UUID, balance: Long) = copy(balances = if (balance == 0L) balances - owner else balances + (owner to balance))

    fun without(owner: UUID) = copy(balances = balances - owner)
}
