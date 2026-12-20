package dev.versatia.rpg.shops.purchases

import java.util.UUID

/** One thing bought that is sold once: the entry, by its key, of one shop. The same entry in another shop is another purchase. */
internal data class Purchase(val shop: String, val entry: String)

/**
 * The purchases of the characters whose rows were read, in memory. A character not read yet is told apart from one who
 * bought nothing, so that nothing is sold twice while the database is still answering.
 */
internal class PurchaseBook {
    private val bought = HashMap<UUID, MutableSet<Purchase>>()

    fun isRead(character: UUID): Boolean = character in bought

    /** Takes what the database holds of [character]; what was noted before stays. */
    fun read(character: UUID, purchases: Collection<Purchase>) {
        bought.getOrPut(character, ::HashSet).addAll(purchases)
    }

    /** Whether [character] bought [purchase]; null while their purchases are not read. */
    fun has(character: UUID, purchase: Purchase): Boolean? = bought[character]?.contains(purchase)

    /** Notes a purchase of a character already read. */
    fun add(character: UUID, purchase: Purchase) {
        bought.getValue(character).add(purchase)
    }

    fun forget(character: UUID) {
        bought.remove(character)
    }
}
