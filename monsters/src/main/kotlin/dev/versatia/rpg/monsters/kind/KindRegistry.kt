package dev.versatia.rpg.monsters.kind

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.FightingTrait
import dev.versatia.rpg.monsters.HurtTrait
import dev.versatia.rpg.monsters.MonsterAttack
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonsterTrait
import dev.versatia.rpg.monsters.definition.AttackDefinition
import dev.versatia.rpg.monsters.definition.DefinitionFiles
import dev.versatia.rpg.monsters.definition.Kind
import dev.versatia.rpg.monsters.definition.TraitDefinition
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin

/**
 * The kinds of special attacks and of traits the files of `attacks/` and `traits/` may name, all added by other
 * plugins. A name belongs to one plugin; what a plugin added goes when it stops. A kind added once the server has
 * started reads the files again.
 */
@LocalBean
internal class KindRegistry(private val book: MonsterBook) : Listener {
    private class Entry<U>(val plugin: Plugin, val kind: Kind, val use: U)

    private val attacks = LinkedHashMap<String, Entry<(Mob, LivingEntity, Any) -> Unit>>()
    private val traits = LinkedHashMap<String, Entry<MonsterTrait<*>>>()

    fun <T : Any> add(plugin: Plugin, name: String, attack: MonsterAttack<T>) {
        attacks.add(plugin, name, "special attack", Entry(plugin, Kind(attack.keys, attack::read), useOf(attack)))
        book.kinds = kinds(attacks)
        book.readAgain()
    }

    fun <T : Any> add(plugin: Plugin, name: String, trait: MonsterTrait<T>) {
        traits.add(plugin, name, "trait", Entry(plugin, Kind(trait.keys, trait::read), trait))
        book.traitKinds = kinds(traits)
        book.readAgain()
    }

    private fun <U> MutableMap<String, Entry<U>>.add(plugin: Plugin, name: String, what: String, entry: Entry<U>) {
        require(DefinitionFiles.NAME.matches(name)) { "\"$name\" cannot name a kind of $what: 1 to 64 lower-case letters, digits, '_' or '-'" }
        val holder = this[name]?.plugin
        require(holder == null || holder == plugin) { "The kind of $what \"$name\" belongs to \"${holder?.name}\"" }
        this[name] = entry
    }

    /** [monster] uses [attack] against [target]; nothing when its kind went meanwhile. */
    fun use(attack: AttackDefinition, monster: Mob, target: LivingEntity) {
        attacks[attack.kind]?.use(monster, target, attack.value)
    }

    /** Whether the kind of [trait] is used while a monster fights: false when it is used when hurt, or went meanwhile. */
    fun isFighting(trait: TraitDefinition) = traits[trait.kind]?.use is FightingTrait<*>

    /** Whether the kind of [trait] is used when a monster is hurt. */
    fun isHurt(trait: TraitDefinition) = traits[trait.kind]?.use is HurtTrait<*>

    @Suppress("UNCHECKED_CAST")
    fun useFighting(trait: TraitDefinition, monster: Mob, target: LivingEntity) {
        (traits[trait.kind]?.use as? FightingTrait<Any>)?.use(monster, target, trait.value)
    }

    @Suppress("UNCHECKED_CAST")
    fun useHurt(trait: TraitDefinition, monster: Mob, attacker: Player, event: EntityDamageByEntityEvent) {
        (traits[trait.kind]?.use as? HurtTrait<Any>)?.use(monster, attacker, event, trait.value)
    }

    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        // Not read again: the server may be stopping, and the next reading names what is missing
        if (attacks.values.removeIf { it.plugin == event.plugin }) book.kinds = kinds(attacks)
        if (traits.values.removeIf { it.plugin == event.plugin }) book.traitKinds = kinds(traits)
    }

    private fun kinds(entries: Map<String, Entry<*>>) = entries.mapValues { it.value.kind }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> useOf(attack: MonsterAttack<T>): (Mob, LivingEntity, Any) -> Unit = { monster, target, value -> attack.use(monster, target, value as T) }
}
