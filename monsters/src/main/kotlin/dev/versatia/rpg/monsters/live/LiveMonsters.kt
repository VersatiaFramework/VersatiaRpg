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
import org.bukkit.entity.TextDisplay

/** A monster the server runs: its entity (another one with the same UUID when the server made it anew), its type and level, and the pack it belongs to, if any. Server thread only. */
internal class LiveMonster(var entity: Mob, val type: MonsterType, val level: Int, val stats: MonsterLevel, val pack: PackSlot?) {
    /** Whether it died, rather than vanished with its chunk or was removed. */
    var died = false

    /** The text display riding it, with its level, its name and its health bar; null before the first and after the last. */
    var plate: TextDisplay? = null

    /** Whether it stands outside its pack's region, to which it walks back once it has no one to fight. */
    var strayed = false

    /** The player whose chase it gave up for this stay outside its region, whom it does not go after of its own accord until it stands inside again; any other it may. */
    var gaveUpOn: UUID? = null

    /** The way it has gone out of its region, which it walks back along; empty while it is inside. */
    val trail = Trail()

    /** Since when, in milliseconds, it has walked back with no target, or since it reached the last point of its trail; 0 when it is inside or has one. */
    var outsideSince = 0L

    /** Where it stood at the last check that found it inside its region. */
    var lastInside: Crumb? = null

    /** When, in the entity's ticks lived, it may strike again, and look again for someone to attack. */
    var nextBlow = 0
    var nextSearch = 0
    var nextPath = 0

    /** When, in the entity's ticks lived, each special attack may be tried again, by the attack's id. */
    val attacksReady = HashMap<String, Int>()

    /** When, in the entity's ticks lived, each trait may be tried again, by the trait's id. */
    val traitsReady = HashMap<String, Int>()
}

/** Every monster the server runs, by its entity's UUID. Server thread only. */
@LocalBean
internal class LiveMonsters {
    private val monsters = HashMap<UUID, LiveMonster>()

    val all: Collection<LiveMonster> get() = monsters.values

    operator fun get(entity: Entity) = monsters[entity.uniqueId]

    operator fun get(id: UUID) = monsters[id]

    fun add(monster: LiveMonster) {
        monsters[monster.entity.uniqueId] = monster
    }

    /**
     * Forgets the monster of [entity]; what it was, null when it was none. An entity that the monster no longer is,
     * one the server replaced by another with its UUID, leaves the monster as it is.
     */
    fun remove(entity: Entity): LiveMonster? {
        val monster = monsters[entity.uniqueId] ?: return null
        if (monster.entity !== entity) return null
        return monsters.remove(entity.uniqueId)
    }

    /** Makes [entity] the entity of the monster with its UUID, when it is another one; that monster, null when there is none. */
    fun rebind(entity: Mob): LiveMonster? {
        val monster = monsters[entity.uniqueId] ?: return null
        monster.entity = entity
        return monster
    }

    /** Removes every monster from its world, forgotten first so that no pack counts them as gone. */
    @AutoInvoke(Phase.PLUGIN_STOP)
    fun removeAll() {
        val removed = monsters.values.toList()
        monsters.clear()
        removed.forEach {
            it.plate?.remove()
            it.entity.remove()
        }
    }
}
