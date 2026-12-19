package dev.versatia.rpg.shops

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An entry matches an item by the parameters the entry names only; a parameter it leaves out is no condition. */
class ShopServiceParametersTest {
    @Test
    fun `an item with the named values matches`() {
        assertTrue(ShopService.parametersMatch(mapOf("upgradeLevel" to "0"), mapOf("upgradeLevel" to "0")))
    }

    @Test
    fun `an item with another value of a named parameter does not match`() {
        assertFalse(ShopService.parametersMatch(mapOf("upgradeLevel" to "0"), mapOf("upgradeLevel" to "8")))
    }

    @Test
    fun `an item with an extra parameter the entry does not name still matches`() {
        assertTrue(ShopService.parametersMatch(mapOf("upgradeLevel" to "0"), mapOf("upgradeLevel" to "0", "enchant" to "sharp")))
    }

    @Test
    fun `an item without a parameter the entry names does not match`() {
        assertFalse(ShopService.parametersMatch(mapOf("upgradeLevel" to "0"), emptyMap()))
    }

    @Test
    fun `an entry naming no parameter matches any item`() {
        assertTrue(ShopService.parametersMatch(emptyMap(), mapOf("upgradeLevel" to "8")))
        assertTrue(ShopService.parametersMatch(emptyMap(), emptyMap()))
    }
}
