package dev.versatia.rpg.economy

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class WalletTest {
    private val wallet = Wallet(UUID.randomUUID(), balance = 10)

    @Test
    fun `a deposit adds to the balance`() {
        assertEquals(15, wallet.deposited(5)?.balance)
    }

    @Test
    fun `a deposit that would overflow is refused`() {
        assertNull(Wallet(wallet.characterId, Long.MAX_VALUE - 1).deposited(2))
        assertEquals(Long.MAX_VALUE, Wallet(wallet.characterId, Long.MAX_VALUE - 1).deposited(1)?.balance)
    }

    @Test
    fun `a withdrawal takes from the balance and never goes below zero`() {
        assertEquals(4, wallet.withdrawn(6)?.balance)
        assertEquals(0, wallet.withdrawn(10)?.balance)
        assertNull(wallet.withdrawn(11))
    }

    @Test
    fun `an amount must be positive`() {
        assertFailsWith<IllegalArgumentException> { wallet.deposited(0) }
        assertFailsWith<IllegalArgumentException> { wallet.withdrawn(-1) }
    }
}
