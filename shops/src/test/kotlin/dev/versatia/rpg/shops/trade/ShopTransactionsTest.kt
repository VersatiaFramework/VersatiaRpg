package dev.versatia.rpg.shops.trade

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The inventory math, on fake stacks: same item means the same key. */
class ShopTransactionsTest {
    private data class FakeStack(val key: String, override var amount: Int, override val max: Int = 64) : TradedStack {
        override fun sameAs(other: TradedStack) = other is FakeStack && other.key == key
    }

    private fun slots(vararg stacks: FakeStack?): MutableList<TradedStack?> =
        stacks.map { it as TradedStack? }.toMutableList()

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
    fun `count sums only similar stacks`() {
        val storage = slots(FakeStack("iron", 10), FakeStack("gold", 7), FakeStack("iron", 5))
        assertEquals(15, ShopTransactions.count(storage, FakeStack("iron", 1)))
    }

    @Test
    fun `take removes from the last slots first`() {
        val storage = slots(FakeStack("iron", 10), null, FakeStack("iron", 5))
        assertTrue(ShopTransactions.take(storage, FakeStack("iron", 1), 7))
        assertEquals(8, storage[0]?.amount)
        assertNull(storage[2])
    }

    @Test
    fun `a short take fails and takes nothing`() {
        val storage = slots(FakeStack("iron", 3))
        assertFalse(ShopTransactions.take(storage, FakeStack("iron", 1), 4))
        assertEquals(3, storage[0]?.amount)
    }
}
