package dev.versatia.rpg.shops.trade

/**
 * What the transaction math sees of a stack: its size, its room, and whether two stacks are the same item.
 * The window and the exchange work on live inventory stacks, the tests on fakes.
 */
internal interface TradedStack {
    var amount: Int
    val max: Int
    fun sameAs(other: TradedStack): Boolean
}

/**
 * The inventory math of buying and selling: how much of a stack a storage holds room for, how much of an item
 * it holds, and taking an amount out, from the last slot backwards so the hotbar keeps its stacks longest.
 * A short take fails and takes nothing. Server thread only.
 */
internal object ShopTransactions {
    /** How many more items like [template] the slots hold room for: empty slots count whole, partial stacks what they lack. */
    fun spaceFor(slots: List<TradedStack?>, template: TradedStack): Int {
        var room = 0
        for (slot in slots) {
            if (slot == null) room += template.max
            else if (slot.sameAs(template)) room += slot.max - slot.amount
        }
        return room
    }

    fun fits(slots: List<TradedStack?>, template: TradedStack) = spaceFor(slots, template) >= template.amount

    /** How many items like [template] the slots hold. */
    fun count(slots: List<TradedStack?>, template: TradedStack) =
        slots.sumOf { slot -> if (slot != null && slot.sameAs(template)) slot.amount else 0 }

    /**
     * Takes [amount] items like [template] out of [slots], from the last slot backwards. Returns false, taking
     * nothing, when the slots hold fewer.
     */
    fun take(slots: MutableList<TradedStack?>, template: TradedStack, amount: Int): Boolean {
        if (count(slots, template) < amount) return false
        var left = amount
        for (index in slots.indices.reversed()) {
            if (left == 0) break
            val slot = slots[index] ?: continue
            if (!slot.sameAs(template)) continue
            val taken = minOf(left, slot.amount)
            slot.amount = slot.amount - taken
            if (slot.amount == 0) slots[index] = null
            left -= taken
        }
        return true
    }
}
