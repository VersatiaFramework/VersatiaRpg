package dev.versatia.rpg.combat.bow

import java.util.random.RandomGenerator
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.bukkit.util.Vector

/** The stray of an arrow from where its shooter aims. */
internal object BowSpreads {
    /** How far arrows stray at most, in standard deviations; a draw beyond it is drawn again. */
    const val CAP = 3.0

    /**
     * [velocity] turned away from itself by an angle drawn from the circular normal distribution of [sigma] degrees per axis, its speed
     * kept: most arrows land near the aim, fewer the further out, none beyond [CAP] sigmas (the stray from the aim follows Rayleigh).
     */
    fun spread(velocity: Vector, sigma: Double, random: RandomGenerator): Vector {
        val speed = velocity.length()
        if (sigma <= 0.0 || speed == 0.0) return velocity
        var a: Double
        var b: Double
        do {
            a = random.nextGaussian()
            b = random.nextGaussian()
        } while (a * a + b * b > CAP * CAP)
        val direction = velocity.clone().multiply(1 / speed)
        val helper = if (abs(direction.y) < 0.99) Vector(0, 1, 0) else Vector(1, 0, 0)
        val u = direction.clone().crossProduct(helper).normalize()
        val v = direction.clone().crossProduct(u).normalize()
        val angle = Math.toRadians(sigma * hypot(a, b))
        val around = atan2(b, a)
        val side = u.multiply(cos(around)).add(v.multiply(sin(around)))
        return direction.multiply(cos(angle)).add(side.multiply(sin(angle))).multiply(speed)
    }
}
