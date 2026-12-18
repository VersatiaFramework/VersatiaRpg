package dev.versatia.rpg.stats.points

/** The pool of points a character has left to give out, derived from its experience level; stored nowhere. */
internal object PointPool {
    /** What a character of [level] was ever given to give out: [starting] points, plus [perLevel] for every level beyond the first (level 0 is one below [starting]), clamped inside Int range. */
    fun earned(level: Int, starting: Int, perLevel: Int): Int {
        val value = starting.toLong() + (level - 1).toLong() * perLevel.toLong()
        return value.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    }

    /** [earned] minus [spentTotal]; negative when more was given out than earned, such as after a lost level. */
    fun available(level: Int, spentTotal: Int, starting: Int, perLevel: Int): Int {
        val value = earned(level, starting, perLevel).toLong() - spentTotal.toLong()
        return value.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    }
}

/** The rules of the distribution window: [staged] changes nothing until confirmed, and never below [base] but to even out a deficit. */
internal object Allocation {
    /** The pool left with [staged] given out at [level]; negative while [staged] gives out more than earned. */
    fun available(level: Int, staged: CharacterPoints, starting: Int, perLevel: Int) =
        PointPool.available(level, staged.total, starting, perLevel)

    /** Whether one more point of any stat may be staged: only while the pool is above zero. */
    fun canPlus(level: Int, staged: CharacterPoints, starting: Int, perLevel: Int) = available(level, staged, starting, perLevel) > 0

    /**
     * Whether one point of [stat] may be taken from [staged]: to undo a staged point (above [base]), or, while the pool
     * is below zero, any point at all, until the deficit is evened out.
     */
    fun canMinus(base: CharacterPoints, staged: CharacterPoints, stat: PointStat, level: Int, starting: Int, perLevel: Int) =
        staged[stat] > base[stat] || (available(level, staged, starting, perLevel) < 0 && staged[stat] > 0)

    /** Whether [staged] may be saved for good: only once it gives out no more than earned. */
    fun canConfirm(level: Int, staged: CharacterPoints, starting: Int, perLevel: Int) = available(level, staged, starting, perLevel) >= 0

    /** How many points [staged] gives out beyond what [level] earned; 0 while it stays within. */
    fun deficit(level: Int, staged: CharacterPoints, starting: Int, perLevel: Int) =
        -available(level, staged, starting, perLevel).coerceAtMost(0)
}
