package dev.versatia.rpg.monsters.live

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.floor
import org.bukkit.entity.Player

/**
 * Gives a player experience that may be a part of a point: the whole points the usual way, the rest to the progress
 * of the experience bar, a level up when it fills. Server thread only.
 */
internal object Experience {
    /** Gives [player] [amount] experience points. */
    fun give(player: Player, amount: Double) {
        val whole = floor(amount).toInt()
        if (whole > 0) player.giveExp(whole)
        val part = amount - whole
        if (part <= 0.0) return
        val (level, progress) = add(player.level, player.exp.toDouble(), part)
        if (level != player.level) player.level = level
        player.exp = progress.toFloat()
    }

    /** [amount] as a message shows it: at most two decimals, no trailing zeros, at least 0.01 for something. */
    fun show(amount: Double): String {
        if (amount <= 0.0) return "0"
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).max(BigDecimal("0.01")).stripTrailingZeros().toPlainString()
    }

    /** The level and the progress, from 0 up to but not including 1, of [level] with [progress] after [points] more; a level is filled by [toNextLevel] points. */
    fun add(level: Int, progress: Double, points: Double): Pair<Int, Double> {
        var current = level
        var have = progress * toNextLevel(current) + points
        while (have >= toNextLevel(current)) {
            have -= toNextLevel(current)
            current++
        }
        return current to (have / toNextLevel(current)).coerceIn(0.0, MAX_PROGRESS)
    }

    /** How many points fill [level], by the usual formula. */
    fun toNextLevel(level: Int): Int = when {
        level >= 30 -> 112 + (level - 30) * 9
        level >= 15 -> 37 + (level - 15) * 5
        else -> 7 + level * 2
    }

    /** The bar of a player is never full: a full bar is the next level. */
    private const val MAX_PROGRESS = 0.99999
}
