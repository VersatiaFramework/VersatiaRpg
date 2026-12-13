package dev.versatia.rpg.monsters

import org.bukkit.Location
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.plugin.Plugin

/**
 * The monsters of the files of `monsters/`, VersatiaRpg-Monsters exposes it to the plugins started after it; server
 * thread only. Every monster lives as long as the server runs it: none is saved with the world. See docs/monsters.md.
 */
interface Monsters {
    /** The ids of the monster types, the paths of their files without `.yml`. */
    val types: Set<String>

    /** What [entity] is as a monster; null when it is none. */
    fun of(entity: Entity): MonsterInfo?

    /**
     * Spawns a monster of [type] at [level], one of its file's levels, at [location], belonging to no pack; null when
     * a listener of [MonsterSpawnEvent][dev.versatia.rpg.monsters.event.MonsterSpawnEvent] cancelled it. Fails naming
     * the types or the levels when there is no such type or level.
     */
    fun spawn(type: String, level: Int, location: Location): Mob?

    /**
     * Adds the kind [kind] of special attacks, which a file of `attacks/` names under `type`. A kind belongs to one
     * plugin and goes when it stops; added once the server has started, it makes the files be read again.
     */
    fun <T : Any> addAttack(plugin: Plugin, kind: String, attack: MonsterAttack<T>)

    /**
     * Adds the kind [kind] of traits, which a file of `traits/` names under `type`. A kind belongs to one plugin and goes
     * when it stops; added once the server has started, it makes the files be read again.
     */
    fun <T : Any> addTrait(plugin: Plugin, kind: String, trait: MonsterTrait<T>)
}

/** A monster: of the type [type] at [level], in the pack [pack] (the id of its file), null for one spawned alone. */
data class MonsterInfo(val type: String, val level: Int, val pack: String?)

/**
 * A kind of special attack, written as a file of `attacks/` whose `type` names it and added with [Monsters.addAttack];
 * [T] is what [read] makes of the file. A monster whose file lists the attack uses it in place of a blow, at most once
 * every `cooldown-seconds`, with the probability `chance` and from at most `range` blocks away. Implementations end in `Attack`.
 */
interface MonsterAttack<T : Any> {
    /** The keys of the file besides `type`, `cooldown-seconds`, `chance` and `range`; any other key fails the reading. */
    val keys: List<String> get() = emptyList()

    /** Reads the file when the files are read; [MonsterValue.fail] names a mistake, which keeps them from being read. */
    fun read(value: MonsterValue): T

    /** [monster] uses the attack against [target]; on the server thread. */
    fun use(monster: Mob, target: LivingEntity, value: T)
}

/**
 * A kind of trait, written as a file of `traits/` whose `type` names it and added with [Monsters.addTrait]; [T] is what
 * [read] makes of the file. A monster whose file lists the trait uses it besides its blows, at most once every
 * `cooldown-seconds` and with the probability `chance`: a [FightingTrait] while it fights, a [HurtTrait] when a player
 * hurts it. Implementations end in `Trait`.
 */
sealed interface MonsterTrait<T : Any> {
    /** The keys of the file besides `type`, `cooldown-seconds` and `chance`; any other key fails the reading. */
    val keys: List<String> get() = emptyList()

    /** Reads the file when the files are read; [MonsterValue.fail] names a mistake, which keeps them from being read. */
    fun read(value: MonsterValue): T
}

/** A trait tried every second while the monster fights, besides its blows: a sprint, a howl calling its pack. */
interface FightingTrait<T : Any> : MonsterTrait<T> {
    /** [monster] uses the trait while it fights [target]; on the server thread. */
    fun use(monster: Mob, target: LivingEntity, value: T)
}

/** A trait tried whenever a player hurts the monster, before the damage: a dodge, a guard, a rage at low health. */
interface HurtTrait<T : Any> : MonsterTrait<T> {
    /** [monster] uses the trait as [attacker] hurts it, on the server thread; [event] may still be cancelled or its damage changed. */
    fun use(monster: Mob, attacker: Player, event: EntityDamageByEntityEvent, value: T)
}
