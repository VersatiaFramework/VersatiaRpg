package dev.versatia.rpg.monsters.pack

import dev.versatia.rpg.monsters.link.PackArea
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import org.bukkit.HeightMap
import org.bukkit.Location
import org.bukkit.World

/**
 * Where a pack may stand: a column of its region in a chunk already loaded, never loading one; on the surface, or
 * with a range of heights on the first ground from its top. Ground is a solid block, with two passable blocks free of
 * water and lava above it.
 */
internal object SpawnPlaces {
    /** How many columns around a pack's middle each monster tries before it stands on the middle. */
    private const val NEAR_TRIES = 8

    /** How far up or down from a pack's middle its monsters may stand, in a range of heights. */
    private const val CLIMB = 3

    /** A place in [area], at a height of [y] or on the surface, from at most [tries] random columns; null when none had one. */
    fun find(area: PackArea, y: IntRange?, tries: Int, random: Random): Location? {
        repeat(tries) {
            val (x, z) = area.randomColumn(random)
            standing(area.world, x, z, y, random)?.let { return it }
        }
        return null
    }

    /** A place in [area] at most [spread] blocks from [center]; [center] itself when none of a few columns has one. */
    fun near(area: PackArea, center: Location, y: IntRange?, spread: Int, random: Random): Location {
        val heights = y?.let { max(it.first, center.blockY - CLIMB)..min(it.last, center.blockY + CLIMB) }
        repeat(NEAR_TRIES) {
            val x = center.blockX + random.nextInt(-spread, spread + 1)
            val z = center.blockZ + random.nextInt(-spread, spread + 1)
            if (area.contains(x, z)) standing(area.world, x, z, heights, random)?.let { return it }
        }
        return center.clone()
    }

    private fun standing(world: World, x: Int, z: Int, y: IntRange?, random: Random): Location? {
        if (!world.isChunkLoaded(x shr 4, z shr 4)) return null
        val feet = if (y == null) {
            (world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).y + 1).takeIf { canStand(world, x, it, z) }
        } else {
            (min(y.last, world.maxHeight - 2) downTo max(y.first, world.minHeight + 1)).firstOrNull { canStand(world, x, it, z) }
        } ?: return null
        return Location(world, x + 0.5, feet.toDouble(), z + 0.5, random.nextFloat() * 360f, 0f)
    }

    private fun canStand(world: World, x: Int, feet: Int, z: Int): Boolean {
        val ground = world.getBlockAt(x, feet - 1, z)
        if (!ground.type.isSolid || ground.isLiquid) return false
        return (feet..feet + 1).all { world.getBlockAt(x, it, z).let { block -> block.isPassable && !block.isLiquid } }
    }
}
