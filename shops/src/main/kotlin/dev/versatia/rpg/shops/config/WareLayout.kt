package dev.versatia.rpg.shops.config

/**
 * Where the wares of a shop stand in the upper part of its window: four rows of nine slots, numbered as in a chest,
 * 0 to 8 in the first row and 35 at the bottom right. Pure: the window and the tests place the same way.
 */
internal object WareLayout {
    const val ROWS = 4
    const val COLUMNS = 9
    const val SLOTS = ROWS * COLUMNS

    /** The slots in the order they fill by themselves: down the first column, then down the next one. */
    private val fillOrder = (0 until SLOTS).map { index -> (index % ROWS) * COLUMNS + index / ROWS }

    /**
     * The slot of each of [keys], of which there are at most [SLOTS]: the one it has in [chosen], where no slot is
     * given twice, else, in the order of [keys], the next free one of the order the slots fill in.
     */
    fun place(keys: Collection<String>, chosen: Map<String, Int>): Map<String, Int> {
        val taken = keys.mapNotNullTo(mutableSetOf()) { chosen[it] }
        val free = fillOrder.filterNot { it in taken }.iterator()
        return keys.associateWith { key -> chosen[key] ?: free.next() }
    }
}
