package dev.versatia.rpg.shops.trade

/**
 * What the transaction math sees of a stack: its size, its room, and whether it stacks with another one the way the
 * server's `addItem` merges stacks. The window and the exchange work on live inventory stacks, the tests on fakes.
 */
internal interface TradedStack {
    var amount: Int
    val max: Int
    /** Whether [other] merges into this stack: the same item in every way that stacking looks at. */
    fun sameAs(other: TradedStack): Boolean
}

/**
 * The inventory math of buying and selling: how much room the storage holds for a stack, how much of an item it holds,
 * and taking an amount out, from the last slot backwards so the hotbar keeps its stacks longest. Which stacks are the
 * item of a trade is said by the caller, per stack, in [isItem]; the room is about stacking, [TradedStack.sameAs].
 * A short take fails and takes nothing. Server thread only.
 */
internal object ShopTransactions {
    /**
     * How many more items like [template] the slots hold room for: empty slots count whole, a stack that merges with
     * [template] what it lacks of its maximum.
     */
    fun spaceFor(slots: List<TradedStack?>, template: TradedStack): Int {
        var room = 0
        for (slot in slots) {
            if (slot == null) room += template.max
            else if (slot.sameAs(template)) room += slot.max - slot.amount
        }
        return room
    }

    fun fits(slots: List<TradedStack?>, template: TradedStack) = spaceFor(slots, template) >= template.amount

    /** How many items the slots hold that [isItem] says are the item of the trade. */
    fun count(slots: List<TradedStack?>, isItem: (TradedStack) -> Boolean) =
        slots.sumOf { slot -> if (slot != null && isItem(slot)) slot.amount else 0 }

    /**
     * As [take], but from the slot [first] before any other, such as the one the player clicked.
     */
    fun takeFirst(slots: MutableList<TradedStack?>, first: Int, amount: Int, isItem: (TradedStack) -> Boolean): Boolean {
        if (count(slots, isItem) < amount) return false
        var left = amount
        val slot = slots[first]
        if (slot != null && isItem(slot)) {
            val taken = minOf(left, slot.amount)
            slot.amount = slot.amount - taken
            if (slot.amount == 0) slots[first] = null
            left -= taken
        }
        return take(slots, left, isItem)
    }

    /**
     * Takes [amount] items that [isItem] says are the item of the trade out of [slots], from the last slot backwards.
     * Returns false, taking nothing, when the slots hold fewer. Stacks that are not the item are never touched.
     */
    fun take(slots: MutableList<TradedStack?>, amount: Int, isItem: (TradedStack) -> Boolean): Boolean {
        if (count(slots, isItem) < amount) return false
        var left = amount
        for (index in slots.indices.reversed()) {
            if (left == 0) break
            val slot = slots[index] ?: continue
            if (!isItem(slot)) continue
            val taken = minOf(left, slot.amount)
            slot.amount = slot.amount - taken
            if (slot.amount == 0) slots[index] = null
            left -= taken
        }
        return true
    }
}
