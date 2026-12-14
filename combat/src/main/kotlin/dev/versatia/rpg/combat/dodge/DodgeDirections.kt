package dev.versatia.rpg.combat.dodge

import kotlin.math.cos
import kotlin.math.sin
import org.bukkit.Input
import org.bukkit.util.Vector

/** Where the movement keys a player holds point, flat and of length 1, for a player looking at [yaw]. */
internal object DodgeDirections {
    /** Null when the keys point nowhere: none held, or only opposite ones. */
    fun of(input: Input, yaw: Float) = of(axis(input.isForward, input.isBackward), axis(input.isLeft, input.isRight), yaw)

    /** [forward] and [left] are 1, 0 or -1 (backward, right); [yaw] in degrees, as a location holds it. */
    fun of(forward: Double, left: Double, yaw: Float): Vector? {
        if (forward == 0.0 && left == 0.0) return null
        val radians = Math.toRadians(yaw.toDouble())
        return Vector(cos(radians) * left - sin(radians) * forward, 0.0, sin(radians) * left + cos(radians) * forward).normalize()
    }

    private fun axis(positive: Boolean, negative: Boolean) = (if (positive) 1.0 else 0.0) - (if (negative) 1.0 else 0.0)
}
