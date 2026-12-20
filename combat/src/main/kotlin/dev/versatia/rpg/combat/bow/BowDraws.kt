package dev.versatia.rpg.combat.bow

import kotlin.math.roundToInt

/** The draw of a bow: how long a full one takes, and how strong a shorter one is. */
internal object BowDraws {
    /** A full draw is taken in steps of [STEP_HUNDREDTHS] hundredths of a second, from [MIN_HUNDREDTHS] to [MAX_HUNDREDTHS]: the variants a resource pack needs. */
    const val STEP_HUNDREDTHS = 5
    const val MIN_HUNDREDTHS = 25
    const val MAX_HUNDREDTHS = 300

    /** Vanilla's full draw: one second. */
    const val VANILLA_HUNDREDTHS = 100

    /** [seconds] in hundredths, rounded to the nearest step. */
    fun variantOf(seconds: Double) =
        ((seconds * 100 / STEP_HUNDREDTHS).roundToInt() * STEP_HUNDREDTHS).coerceIn(MIN_HUNDREDTHS, MAX_HUNDREDTHS)

    /** The ticks a bow has to be held for a full draw that takes [drawTime] seconds. */
    fun fullTicks(drawTime: Double) = variantOf(drawTime) * 20 / 100

    /** Vanilla's power of a bow drawn for [ticks] when a full draw takes [drawTime] seconds: (t² + 2t) / 3 of the drawn share t, at most 1. */
    fun power(ticks: Int, drawTime: Double): Double {
        val t = ticks / (drawTime * 20)
        return ((t * t + 2 * t) / 3).coerceAtMost(1.0)
    }
}
