package dev.versatia.rpg.economy.store

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** A purse holds a balance per owner and no entry for an empty wallet. */
class PurseTest {
    private val account = UUID.randomUUID()
    private val character = UUID.randomUUID()

    @Test
    fun `an owner without money has 0`() = assertEquals(0, Purse(account)[character])

    @Test
    fun `money is kept per owner`() = assertEquals(5, Purse(account).with(character, 5)[character])

    @Test
    fun `an empty wallet leaves no entry`() = assertEquals(emptyMap(), Purse(account).with(character, 5).with(character, 0).balances)

    @Test
    fun `a deleted owner takes its money along`() = assertEquals(0, Purse(account).with(character, 5).without(character)[character])
}
