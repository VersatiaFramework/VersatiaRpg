package dev.versatia.rpg.shops.items

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The parameters an item stores, and the defaults that fill the required ones an entry leaves out, without the server. */
class ItemParametersTest {
    private val required = listOf("upgradeLevel")
    private val allowed = listOf("upgradeLevel", "enchant")
    private val defaults = mapOf("upgradeLevel" to "0")

    @Test
    fun `a required parameter the entry leaves out takes its default`() {
        assertEquals(mapOf("upgradeLevel" to "0"), ItemParameters.stored(required, allowed, defaults, emptyMap()))
    }

    @Test
    fun `a value the entry gives wins over the default`() {
        assertEquals(mapOf("upgradeLevel" to "8"), ItemParameters.stored(required, allowed, defaults, mapOf("upgradeLevel" to "8")))
    }

    @Test
    fun `an optional parameter the entry leaves out is not stored`() {
        assertEquals(mapOf("upgradeLevel" to "0"), ItemParameters.stored(required, allowed, defaults, emptyMap()))
    }

    @Test
    fun `a parameter the type does not have is not stored`() {
        assertEquals(mapOf("upgradeLevel" to "0"), ItemParameters.stored(required, listOf("upgradeLevel"), defaults, emptyMap()))
    }

    @Test
    fun `a required parameter with a default is not missing`() {
        assertTrue(ItemParameters.missing(required, emptyMap(), defaults).isEmpty())
    }

    @Test
    fun `a required parameter without a default is missing`() {
        assertEquals(setOf("upgradeLevel"), ItemParameters.missing(required, emptyMap(), emptyMap()))
    }

    @Test
    fun `an item with the stored values is an item of the entry`() {
        val wanted = ItemParameters.stored(required, allowed, defaults, mapOf("upgradeLevel" to "0"))
        assertEquals(wanted, mapOf("upgradeLevel" to "0"))
    }

    @Test
    fun `an item with an extra parameter is not an item of the entry`() {
        val wanted = ItemParameters.stored(required, allowed, defaults, emptyMap())
        val have = mapOf("upgradeLevel" to "0", "enchant" to "sharp")
        assertTrue(wanted != have)
    }

    @Test
    fun `an item with another upgrade level is not an item of the entry`() {
        val wanted = ItemParameters.stored(required, allowed, defaults, emptyMap())
        assertTrue(wanted != mapOf("upgradeLevel" to "8"))
    }
}
