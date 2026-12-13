package dev.versatia.rpg.monsters

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.monsters.kind.KindRegistry
import dev.versatia.rpg.monsters.live.LiveMonsters
import dev.versatia.rpg.monsters.live.MonsterSpawner
import org.bukkit.Location
import org.bukkit.entity.Entity
import org.bukkit.plugin.Plugin

@ExposeSingleton
internal class MonstersImpl(
    private val book: MonsterBook,
    private val live: LiveMonsters,
    private val spawner: MonsterSpawner,
    private val registry: KindRegistry,
) : Monsters {
    override val types: Set<String> get() = book.definitions.monsters.keys

    override fun of(entity: Entity) = live[entity]?.let { MonsterInfo(it.type.id, it.level, it.pack?.type?.id) }

    override fun spawn(type: String, level: Int, location: Location) =
        spawner.spawn(requireNotNull(book.definitions.monsters[type]) { "No monster is called \"$type\"; the monsters: ${types.sorted().joinToString()}" }, level, location, null)

    override fun <T : Any> addAttack(plugin: Plugin, kind: String, attack: MonsterAttack<T>) = registry.add(plugin, kind, attack)

    override fun <T : Any> addTrait(plugin: Plugin, kind: String, trait: MonsterTrait<T>) = registry.add(plugin, kind, trait)
}
