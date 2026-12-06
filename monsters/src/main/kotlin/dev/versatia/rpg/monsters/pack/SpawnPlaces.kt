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
 * with a range of heights on the first ground from its top. Ground is a solid block, with `monsters.min-headroom`
 * passable blocks free of water and lava above it, so that no monster appears in a hole it could not stand up in.
 */
internal object SpawnPlaces {
    /** How many columns around a pack's middle each monster tries before it stands on the middle. */
    private const val NEAR_TRIES = 8

    /** How far up or down from a pack's middle its monsters may stand, in a range of heights. */
    const val CLIMB = 3

    /** What a search found: a [place] or none, and how many of the columns it tried lay in a loaded chunk, the only ones that tell whether there is ground. */
    class Search(val place: Location?, val sampled: Int)

    /** A place in [area], at a height of [y] or on the surface, from at most [tries] random columns. */
    fun find(area: PackArea, y: IntRange?, tries: Int, headroom: Int, random: Random): Search {
        var sampled = 0
        repeat(tries) {
            val (x, z) = area.randomColumn(random)
            if (!area.world.isChunkLoaded(x shr 4, z shr 4)) return@repeat
            sampled++
            standing(area.world, x, z, y, headroom, random)?.let { return Search(it, sampled) }
        }
        return Search(null, sampled)
    }

    /** A place in [area] at most [spread] blocks from [center]; [center] itself when none of a few columns has one. */
    fun near(area: PackArea, center: Location, y: IntRange?, spread: Int, headroom: Int, random: Random): Location {
        val heights = y?.let { max(it.first, center.blockY - CLIMB)..min(it.last, center.blockY + CLIMB) }
        repeat(NEAR_TRIES) {
            val x = center.blockX + random.nextInt(-spread, spread + 1)
            val z = center.blockZ + random.nextInt(-spread, spread + 1)
            if (area.contains(x, z)) standing(area.world, x, z, heights, headroom, random)?.let { return it }
        }
        return center.clone()
    }

    /** Where to stand at the block ([x], [y], [z]) a region names: the block itself, or ground within [CLIMB] blocks of it; null when it has none. */
    fun adjust(world: World, x: Int, y: Int, z: Int, headroom: Int, random: Random): Location? {
        val feet = (0..CLIMB).flatMap { listOf(y + it, y - it) }.distinct().firstOrNull { it > world.minHeight && it < world.maxHeight - headroom && canStand(world, x, it, z, headroom) } ?: return null
        return Location(world, x + 0.5, feet.toDouble(), z + 0.5, random.nextFloat() * 360f, 0f)
    }

    /** Whether [headroom] blocks from [location] up are free of solid blocks, so that a monster fits in. */
    fun hasRoom(location: Location, headroom: Int): Boolean {
        val world = location.world ?: return false
        return (location.blockY until location.blockY + headroom).all { world.getBlockAt(location.blockX, it, location.blockZ).isPassable }
    }

    private fun standing(world: World, x: Int, z: Int, y: IntRange?, headroom: Int, random: Random): Location? {
        if (!world.isChunkLoaded(x shr 4, z shr 4)) return null
        val feet = if (y == null) {
            (world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).y + 1).takeIf { canStand(world, x, it, z, headroom) }
        } else {
            (min(y.last, world.maxHeight - headroom - 1) downTo max(y.first, world.minHeight + 1)).firstOrNull { canStand(world, x, it, z, headroom) }
        } ?: return null
        return Location(world, x + 0.5, feet.toDouble(), z + 0.5, random.nextFloat() * 360f, 0f)
    }

    private fun canStand(world: World, x: Int, feet: Int, z: Int, headroom: Int): Boolean {
        val ground = world.getBlockAt(x, feet - 1, z)
        if (!ground.type.isSolid || ground.isLiquid) return false
        return (feet until feet + headroom).all { world.getBlockAt(x, it, z).let { block -> block.isPassable && !block.isLiquid } }
    }
}
