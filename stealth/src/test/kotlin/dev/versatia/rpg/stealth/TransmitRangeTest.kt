package dev.versatia.rpg.stealth

import dev.versatia.rpg.stealth.TransmitRange.CROUCH
import dev.versatia.rpg.stealth.TransmitRange.valueWith
import kotlin.test.Test
import kotlin.test.assertEquals
import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier
import org.bukkit.attribute.AttributeModifier.Operation

class TransmitRangeTest {
    private val crouch = AttributeModifier(CROUCH, -1.0, Operation.MULTIPLY_SCALAR_1)
    private val head = AttributeModifier(NamespacedKey.minecraft("waypoint_transmit_range_hide"), -1.0, Operation.MULTIPLY_SCALAR_1)
    private val ring = AttributeModifier(NamespacedKey("test", "ring"), 20.0, Operation.ADD_NUMBER)
    private val cloak = AttributeModifier(NamespacedKey("test", "cloak"), -0.5, Operation.ADD_SCALAR)

    @Test
    fun `the value follows vanilla's order of operations`() = assertEquals((100.0 + 20.0) * (1 - 0.5), valueWith(100.0, listOf(cloak, ring), CROUCH, 0.0))

    @Test
    fun `the crouch modifier counts with the configured amount`() {
        assertEquals(0.0, valueWith(100.0, listOf(ring, crouch), CROUCH, -1.0))
        assertEquals(60.0, valueWith(100.0, listOf(ring, crouch), CROUCH, -0.5))
        assertEquals(120.0, valueWith(100.0, listOf(ring, crouch), CROUCH, 0.0))
    }

    @Test
    fun `a worn head still brings the range to 0`() = assertEquals(0.0, valueWith(100.0, listOf(crouch, head), CROUCH, -0.5))

    @Test
    fun `a range never goes below zero`() =
        assertEquals(0.0, valueWith(10.0, listOf(AttributeModifier(NamespacedKey("test", "curse"), -30.0, Operation.ADD_NUMBER)), CROUCH, -1.0))
}
