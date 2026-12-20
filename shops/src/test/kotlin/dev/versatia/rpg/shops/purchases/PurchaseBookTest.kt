package dev.versatia.rpg.shops.purchases

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PurchaseBookTest {
    private val book = PurchaseBook()
    private val character = UUID.randomUUID()
    private val helmet = Purchase("pancerze-t1", "iron_helmet")

    @Test
    fun `nothing is known of a character before their purchases are read`() {
        assertNull(book.has(character, helmet))
        book.read(character, emptyList())
        assertEquals(false, book.has(character, helmet))
    }

    @Test
    fun `a purchase counts for its character, its shop and its entry only`() {
        val other = UUID.randomUUID()
        book.read(character, emptyList())
        book.read(other, emptyList())
        book.add(character, helmet)
        assertEquals(true, book.has(character, helmet))
        assertEquals(false, book.has(other, helmet))
        assertEquals(false, book.has(character, helmet.copy(shop = "bronie-t1")))
        assertEquals(false, book.has(character, helmet.copy(entry = "iron_boots")))
    }

    @Test
    fun `a second read keeps what was bought meanwhile, and a deleted character is forgotten`() {
        book.read(character, emptyList())
        book.add(character, helmet)
        book.read(character, emptyList())
        assertEquals(true, book.has(character, helmet))
        book.forget(character)
        assertNull(book.has(character, helmet))
    }
}
