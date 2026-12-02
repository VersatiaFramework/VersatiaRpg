package dev.versatia.rpg.stealth

import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeInstance
import org.bukkit.attribute.AttributeModifier
import org.bukkit.attribute.AttributeModifier.Operation

/**
 * The range of a player's locator bar dot as stealth reads it: the value of `waypoint_transmit_range`, with the crouch
 * modifier's amount taken from `range.crouch-modifier`. Recomputed from the modifiers only while the player crouches and
 * that amount is not vanilla's; otherwise the attribute's own value.
 */
internal object TransmitRange {
    /** Vanilla's modifier while a player crouches, multiplying the total by (1 + amount). */
    val CROUCH = NamespacedKey.minecraft("waypoint_transmit_range_crouch")

    /** The amount of [CROUCH] in vanilla, bringing the range to 0. */
    const val VANILLA_CROUCH = -1.0

    fun of(attribute: AttributeInstance?, crouchModifier: Double): Double {
        attribute ?: return 0.0
        if (crouchModifier == VANILLA_CROUCH || attribute.getModifier(CROUCH) == null) return attribute.value
        return valueWith(attribute.baseValue, attribute.modifiers, CROUCH, crouchModifier)
    }

    /** Vanilla's value of an attribute, the modifier [key] counting with [amount] instead of its own; never below 0. */
    fun valueWith(base: Double, modifiers: Collection<AttributeModifier>, key: NamespacedKey, amount: Double): Double {
        var added = base
        for (modifier in modifiers) if (modifier.operation == Operation.ADD_NUMBER) added += amountOf(modifier, key, amount)
        var value = added
        for (modifier in modifiers) if (modifier.operation == Operation.ADD_SCALAR) value += added * amountOf(modifier, key, amount)
        for (modifier in modifiers) if (modifier.operation == Operation.MULTIPLY_SCALAR_1) value *= 1 + amountOf(modifier, key, amount)
        return value.coerceAtLeast(0.0)
    }

    private fun amountOf(modifier: AttributeModifier, key: NamespacedKey, amount: Double) = if (modifier.key == key) amount else modifier.amount
}
