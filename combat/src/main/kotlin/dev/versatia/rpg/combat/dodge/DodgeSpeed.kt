package dev.versatia.rpg.combat.dodge

import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Player

/**
 * How fast a player is against vanilla's walk: their movement speed over a player's base 0.1, 1.0 at vanilla's pace, 0.8
 * when slowed by a fifth. Sprinting does not count, since sneak ends it.
 */
internal object DodgeSpeed {
    const val VANILLA = 0.1

    private val SPRINTING = NamespacedKey.minecraft("sprinting")

    fun of(player: Player): Double {
        val speed = player.getAttribute(Attribute.MOVEMENT_SPEED) ?: return 1.0
        val sprint = speed.getModifier(SPRINTING)?.takeIf { it.operation == AttributeModifier.Operation.MULTIPLY_SCALAR_1 }
        return factor(speed.value, sprint?.amount ?: 0.0)
    }

    /** [speed] over vanilla's, without a sprint that multiplies it by 1 + [sprint]. */
    fun factor(speed: Double, sprint: Double = 0.0) = speed / (1 + sprint) / VANILLA
}
