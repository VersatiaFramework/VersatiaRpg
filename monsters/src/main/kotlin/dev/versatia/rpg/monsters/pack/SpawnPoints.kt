package dev.versatia.rpg.monsters.pack

import kotlin.math.floor

/** A block, by its coordinates, where a pack of a region may appear. */
internal data class SpawnPoint(val x: Int, val y: Int, val z: Int) {
    override fun toString() = "$x $y $z"
}

/**
 * Reads the value `monster-spawns` of a region: a text `x y z`, or a list of them, each text or a map of `x`, `y`
 * and `z`. The numbers may carry decimals, as the debug screen shows them; the block they lie in is the point.
 */
internal object SpawnPoints {
    private val SEPARATORS = Regex("[\\s,;]+")

    /** The points [raw] holds; fails naming what is wrong when it is none. */
    fun parse(raw: Any): List<SpawnPoint> = when (raw) {
        is List<*> -> raw.map { point(it) }.also { require(it.isNotEmpty()) { "is an empty list" } }
        else -> listOf(point(raw))
    }

    private fun point(raw: Any?): SpawnPoint = when (raw) {
        is String -> {
            val numbers = raw.trim().split(SEPARATORS).filter { it.isNotEmpty() }
            require(numbers.size == 3) { "\"$raw\" is not three numbers, x y z" }
            SpawnPoint(block(numbers[0], raw), block(numbers[1], raw), block(numbers[2], raw))
        }
        is Map<*, *> -> SpawnPoint(block(raw["x"], raw), block(raw["y"], raw), block(raw["z"], raw))
        else -> throw IllegalArgumentException("\"$raw\" is neither a text x y z nor a map of x, y and z")
    }

    private fun block(number: Any?, whole: Any): Int {
        val value = when (number) {
            is Number -> number.toDouble()
            is String -> number.toDoubleOrNull()
            else -> null
        }
        require(value != null && value.isFinite()) { "\"$whole\" holds \"$number\", which is no number" }
        return floor(value).toInt()
    }
}
