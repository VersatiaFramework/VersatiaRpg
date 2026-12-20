package dev.versatia.rpg.shops.trade

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The inventory math, on fake stacks: stacks merge by their key, and a trade counts the stacks its predicate names. */
class ShopTransactionsTest {
    private data class FakeStack(val key: String, override var amount: Int, override val max: Int = 64) : TradedStack {
        override fun sameAs(other: TradedStack) = other is FakeStack && other.key == key
    }

    private fun slots(vararg stacks: FakeStack?): MutableList<TradedStack?> =
        stacks.map { it as TradedStack? }.toMutableList()

    private fun isOf(key: String): (TradedStack) -> Boolean = { it is FakeStack && it.key == key }

    @Test
    fun `empty slots fit any stack`() {
        val empty = MutableList<TradedStack?>(36) { null }
        assertTrue(ShopTransactions.fits(empty, FakeStack("diamond", 64)))
    }

    @Test
    fun `a full storage fits nothing more`() {
        val full = slots(*Array(36) { FakeStack("stone", 64) })
        assertFalse(ShopTransactions.fits(full, FakeStack("stone", 1)))
    }

    @Test
    fun `a partial stack leaves room for what it lacks`() {
        val rest = Array(35) { FakeStack("stone", 64) }
        val storage = slots(FakeStack("bread", 60), *rest)
        assertTrue(ShopTransactions.fits(storage, FakeStack("bread", 4)))
        assertFalse(ShopTransactions.fits(storage, FakeStack("bread", 5)))
    }

    @Test
    fun `other items do not count as room`() {
        val storage = slots(*Array(36) { FakeStack("stone", 64) })
        assertFalse(ShopTransactions.fits(storage, FakeStack("bread", 1)))
    }

    @Test
    fun `count sums only the stacks the predicate names`() {
        val storage = slots(FakeStack("iron", 10), FakeStack("gold", 7), FakeStack("iron", 5))
        assertEquals(15, ShopTransactions.count(storage, isOf("iron")))
    }

    @Test
    fun `a sale of a sword takes only the sword, not the stones beside it`() {
        // The sword is in the middle of the storage, with stones in the slots around it
        val storage = slots(FakeStack("stone", 64), FakeStack("sword", 1), FakeStack("stone", 20))
        assertEquals(1, ShopTransactions.count(storage, isOf("sword")))
        assertTrue(ShopTransactions.take(storage, 1, isOf("sword")))
        assertNull(storage[1])
        assertEquals(64, storage[0]?.amount)
        assertEquals(20, storage[2]?.amount)
    }

    @Test
    fun `a sale of stones does not take a sword in the same storage`() {
        val storage = slots(FakeStack("sword", 1), FakeStack("stone", 10))
        assertTrue(ShopTransactions.take(storage, 4, isOf("stone")))
        assertEquals(1, storage[0]?.amount)
        assertEquals(6, storage[1]?.amount)
    }

    @Test
    fun `take removes from the last slots first`() {
        val storage = slots(FakeStack("iron", 10), null, FakeStack("iron", 5))
        assertTrue(ShopTransactions.take(storage, 7, isOf("iron")))
        assertEquals(8, storage[0]?.amount)
        assertNull(storage[2])
    }

    @Test
    fun `a short take fails and takes nothing`() {
        val storage = slots(FakeStack("iron", 3))
        assertFalse(ShopTransactions.take(storage, 4, isOf("iron")))
        assertEquals(3, storage[0]?.amount)
    }

    @Test
    fun `the clicked slot is sold first, the rest from the last one`() {
        val storage = slots(FakeStack("iron", 10), FakeStack("iron", 7), FakeStack("iron", 5))
        assertTrue(ShopTransactions.takeFirst(storage, 0, 12, isOf("iron")))
        assertNull(storage[0])
        assertEquals(7, storage[1]?.amount)
        assertEquals(3, storage[2]?.amount)
        assertFalse(ShopTransactions.takeFirst(storage, 1, 11, isOf("iron")))
        assertEquals(7, storage[1]?.amount)
    }
}
