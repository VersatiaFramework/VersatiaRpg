package dev.versatia.rpg.monsters.live

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.definition.MonsterLevel
import dev.versatia.rpg.monsters.definition.MonsterType
import dev.versatia.rpg.monsters.event.MonsterSpawnEvent
import dev.versatia.rpg.monsters.pack.PackSlot
import org.bukkit.Location
import org.bukkit.attribute.Attribute
import org.bukkit.entity.AbstractSkeleton
import org.bukkit.entity.Ageable
import org.bukkit.entity.Mob
import org.bukkit.entity.Phantom
import org.bukkit.entity.Zombie
import org.bukkit.event.entity.CreatureSpawnEvent

/**
 * Brings monsters into the world: an entity of their type's model with the stats of their level, never saved with its
 * chunk, never despawning while its chunk stays loaded, picking nothing up, grown up, unburnt by the sun.
 */
@LocalBean
internal class MonsterSpawner(private val live: LiveMonsters, private val nameplates: Nameplates, private val brain: MonsterBrain) {
    /** A monster of [type] at [level], one of its levels, at [location], in [pack]; null when it could not appear there or a plugin forbade it. */
    fun spawn(type: MonsterType, level: Int, location: Location, pack: PackSlot?): Mob? {
        val stats = requireNotNull(type.levels[level]) { "${type.id} has no level $level; its levels: ${type.levels.keys.joinToString()}" }
        val world = location.world ?: return null
        val entityClass = type.entity.entityClass?.takeIf { Mob::class.java.isAssignableFrom(it) }?.asSubclass(Mob::class.java) ?: return null
        if (!MonsterSpawnEvent(type.id, level, location.clone(), pack?.type?.id).callEvent()) return null
        val mob = world.spawn(location, entityClass, CreatureSpawnEvent.SpawnReason.CUSTOM) { prepare(it, stats) }
        if (!mob.isValid) return null
        val monster = LiveMonster(mob, type, level, stats, pack)
        live.add(monster)
        brain.take(monster)
        nameplates.update(monster)
        return mob
    }

    private fun prepare(mob: Mob, stats: MonsterLevel) {
        mob.isPersistent = false
        mob.removeWhenFarAway = false
        mob.canPickupItems = false
        mob.getAttribute(Attribute.MAX_HEALTH)?.baseValue = stats.health
        mob.getAttribute(Attribute.ATTACK_DAMAGE)?.baseValue = stats.damage
        mob.getAttribute(Attribute.ARMOR)?.baseValue = stats.defense
        mob.health = mob.getAttribute(Attribute.MAX_HEALTH)?.value?.coerceAtMost(stats.health) ?: mob.health
        mob.isCustomNameVisible = true
        (mob as? Ageable)?.setAdult()
        when (mob) {
            is Zombie -> mob.setShouldBurnInDay(false)
            is AbstractSkeleton -> mob.setShouldBurnInDay(false)
            is Phantom -> mob.setShouldBurnInDay(false)
        }
    }
}
