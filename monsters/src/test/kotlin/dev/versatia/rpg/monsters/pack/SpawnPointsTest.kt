package dev.versatia.rpg.monsters.pack

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The value `monster-spawns` of a region, read in each of the shapes regions.yml may give it. */
class SpawnPointsTest {
    @Test
    fun `a text, a list and a map`() {
        assertEquals(listOf(SpawnPoint(10, 64, -20)), SpawnPoints.parse("10 64 -20"))
        assertEquals(listOf(SpawnPoint(10, 64, -20), SpawnPoint(1, 2, 3)), SpawnPoints.parse(listOf("10, 64, -20", "1 2 3")))
        assertEquals(listOf(SpawnPoint(5, 70, 8)), SpawnPoints.parse(listOf(mapOf("x" to 5, "y" to 70, "z" to 8.9))))
    }

    @Test
    fun `decimals of the debug screen give the block they lie in`() {
        assertEquals(listOf(SpawnPoint(-13, 64, 99)), SpawnPoints.parse("-12.5 64.0 99.99"))
    }

    @Test
    fun `mistakes are named`() {
        assertContains(assertFailsWith<IllegalArgumentException> { SpawnPoints.parse("10 64") }.message.orEmpty(), "is not three numbers")
        assertContains(assertFailsWith<IllegalArgumentException> { SpawnPoints.parse("10 up 3") }.message.orEmpty(), "\"up\", which is no number")
        assertContains(assertFailsWith<IllegalArgumentException> { SpawnPoints.parse(emptyList<String>()) }.message.orEmpty(), "empty list")
        assertContains(assertFailsWith<IllegalArgumentException> { SpawnPoints.parse(42) }.message.orEmpty(), "neither a text")
        assertContains(assertFailsWith<IllegalArgumentException> { SpawnPoints.parse(mapOf("x" to 1, "y" to 2)) }.message.orEmpty(), "which is no number")
    }
}
