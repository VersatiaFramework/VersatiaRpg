package dev.versatia.rpg.monsters.live

import kotlin.math.abs
import kotlin.math.hypot
import org.bukkit.Location
import org.bukkit.World

/** A point of a [Trail], where a monster stood. */
internal data class Crumb(val world: World?, val x: Double, val y: Double, val z: Double) {
    fun toLocation() = Location(world, x, y, z)

    companion object {
        fun of(location: Location) = Crumb(location.world, location.x, location.y, location.z)
    }
}

/**
 * The way a monster of a pack has gone out of its region: the point where it left, then a point every time it got
 * `packs.breadcrumb-distance` blocks from the last one while it chased someone. It walks back along it, last point first. Never kept
 * beyond a monster's stay outside its region. Server thread only.
 */
internal class Trail {
    private val points = ArrayDeque<Crumb>()

    val isEmpty get() = points.isEmpty()

    val size get() = points.size

    /** The point to walk to first, null when none is left. */
    val last: Crumb? get() = points.lastOrNull()

    /** Begins the trail at [start], dropping any older one. */
    fun begin(start: Crumb) {
        points.clear()
        points.addLast(start)
    }

    /** Whether [at] lies at least [spacing] blocks from the last point, or the last is in another world: whether a point is due there. */
    fun due(at: Crumb, spacing: Double): Boolean {
        val previous = points.lastOrNull()
        if (previous != null && previous.world == at.world) {
            val dx = at.x - previous.x
            val dy = at.y - previous.y
            val dz = at.z - previous.z
            if (dx * dx + dy * dy + dz * dz < spacing * spacing) return false
        }
        return true
    }

    /** Adds [at] when a point is [due] there; whether it was added. */
    fun offer(at: Crumb, spacing: Double): Boolean {
        if (!due(at, spacing)) return false
        points.addLast(at)
        if (points.size > MAX_POINTS) points.removeFirst()
        return true
    }

    /**
     * Drops the last points that [at] has reached, within [reach] blocks across and [CLIMB] up or down; how many. The
     * first point, where the monster left its region, stays: it has not come back before it stands in the region.
     */
    fun dropReached(at: Crumb, reach: Double): Int {
        var dropped = 0
        while (points.size > 1) {
            val point = points.last()
            if (point.world != at.world || hypot(point.x - at.x, point.z - at.z) > reach || abs(point.y - at.y) > CLIMB) return dropped
            points.removeLast()
            dropped++
        }
        return dropped
    }

    fun dropLast() {
        points.removeLastOrNull()
    }

    fun clear() = points.clear()

    private companion object {
        /** The most points kept; a longer way loses its oldest, nearest the region. */
        const val MAX_POINTS = 500

        /** How far up or down, in blocks, a point counts as reached. */
        const val CLIMB = 3.0
    }
}
