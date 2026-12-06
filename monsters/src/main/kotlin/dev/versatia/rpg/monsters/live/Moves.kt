package dev.versatia.rpg.monsters.live

import org.bukkit.Location
import org.bukkit.entity.Mob

/** Puts this monster at [location]: at once when its chunk is loaded, which keeps the very entity, else when the server has loaded it. */
internal fun Mob.moveTo(location: Location) {
    val world = location.world
    if (world != null && world.isChunkLoaded(location.blockX shr 4, location.blockZ shr 4)) teleport(location) else teleportAsync(location)
}
