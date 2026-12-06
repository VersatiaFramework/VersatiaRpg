package dev.versatia.rpg.monsters.live

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.monsters.definition.MonsterLevel
import dev.versatia.rpg.monsters.definition.MonsterType
import dev.versatia.rpg.monsters.pack.PackSlot
import java.util.UUID
import org.bukkit.entity.Entity
import org.bukkit.entity.Mob

/** A monster the server runs: its entity, its type and level, and the pack it belongs to, if any. Server thread only. */
internal class LiveMonster(val entity: Mob, val type: MonsterType, val level: Int, val stats: MonsterLevel, val pack: PackSlot?) {
    /** Whether it died, rather than vanished with its chunk or was removed. */
    var died = false

    /** Whether it stands outside its pack's region, to which it walks back once it has no one to fight. */
    var strayed = false

    /** The way it has gone out of its region, which it walks back along; empty while it is inside. */
    val trail = Trail()

    /** Where it stood at the last check that found it inside its region. */
    var lastInside: Crumb? = null

    /** The point it walks to now, the least distance it has been from it, and the tick lived by which it must have come nearer. */
    var walkingTo: Crumb? = null
    var bestDistance = Double.MAX_VALUE
    var stuckAt = 0

    /** When, in the entity's ticks lived, it may strike again, and look again for someone to attack. */
    var nextBlow = 0
    var nextSearch = 0
    var nextPath = 0

    /** When, in the entity's ticks lived, each special attack may be tried again, by the attack's id. */
    val attacksReady = HashMap<String, Int>()
}

/** Every monster the server runs, by its entity's UUID. Server thread only. */
@LocalBean
internal class LiveMonsters {
    private val monsters = HashMap<UUID, LiveMonster>()

    val all: Collection<LiveMonster> get() = monsters.values

    operator fun get(entity: Entity) = monsters[entity.uniqueId]

    fun add(monster: LiveMonster) {
        monsters[monster.entity.uniqueId] = monster
    }

    /** Forgets the monster of [entity]; what it was, null when it was none. */
    fun remove(entity: Entity) = monsters.remove(entity.uniqueId)

    /** Removes every monster from its world, forgotten first so that no pack counts them as gone. */
    @AutoInvoke(Phase.PLUGIN_STOP)
    fun removeAll() {
        val removed = monsters.values.toList()
        monsters.clear()
        removed.forEach { it.entity.remove() }
    }
}
