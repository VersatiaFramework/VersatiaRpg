package dev.versatia.rpg.monsters.attack

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterAttack
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.definition.AttackDefinition
import dev.versatia.rpg.monsters.definition.AttackKind
import dev.versatia.rpg.monsters.definition.DefinitionFiles
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin

/**
 * The kinds of special attacks the files of `attacks/` may name, all added by other plugins. A name belongs to one
 * plugin; what a plugin added goes when it stops. A kind added once the server has started reads the files again.
 */
@LocalBean
internal class AttackRegistry(private val book: MonsterBook) : Listener {
    private class Entry(val plugin: Plugin, val kind: AttackKind, val use: (Mob, LivingEntity, Any) -> Unit)

    private val entries = LinkedHashMap<String, Entry>()

    fun <T : Any> add(plugin: Plugin, name: String, attack: MonsterAttack<T>) {
        require(DefinitionFiles.NAME.matches(name)) { "\"$name\" cannot name a kind of special attack: 1 to 64 lower-case letters, digits, '_' or '-'" }
        val holder = entries[name]?.plugin
        require(holder == null || holder == plugin) { "The kind of special attack \"$name\" belongs to \"${holder?.name}\"" }
        entries[name] = Entry(plugin, AttackKind(attack.keys, attack::read), useOf(attack))
        book.kinds = kinds()
        book.readAgain()
    }

    /** [monster] uses [attack] against [target]; nothing when its kind went meanwhile. */
    fun use(attack: AttackDefinition, monster: Mob, target: LivingEntity) {
        entries[attack.kind]?.use(monster, target, attack.value)
    }

    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        // Not read again: the server may be stopping, and the next reading names what is missing
        if (entries.values.removeIf { it.plugin == event.plugin }) book.kinds = kinds()
    }

    private fun kinds() = entries.mapValues { it.value.kind }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> useOf(attack: MonsterAttack<T>): (Mob, LivingEntity, Any) -> Unit = { monster, target, value -> attack.use(monster, target, value as T) }
}
