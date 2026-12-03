package dev.versatia.rpg.quests.objective

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.quests.ConditionKind
import dev.versatia.rpg.quests.ObjectiveCondition
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestReader
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.plugin.Plugin

/**
 * The kinds of conditions objectives may name: `kill`, which Quests counts itself, and those plugins add, VersatiaRpg-Quests'
 * own `item` and `region` among them. A name belongs to one plugin; what a plugin added goes when it stops. A registration
 * once the server has started reads the quests again.
 */
@LocalBean
internal class ConditionRegistry(private val book: QuestBook) : Listener {
    private class Entry(val plugin: Plugin, val kind: ConditionKind)

    private val kinds = LinkedHashMap<String, Entry>()

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun start() {
        book.kinds = all()
    }

    fun <T : Any> add(plugin: Plugin, name: String, condition: ObjectiveCondition<T>) {
        require(QuestReader.NAME.matches(name)) { "\"$name\" cannot name a kind of condition: ${QuestReader.NAMING}" }
        require(name != Kills.NAME) { "\"${Kills.NAME}\" is a kind of condition of VersatiaRpg-Quests itself" }
        val holder = kinds[name]?.plugin
        require(holder == null || holder == plugin) { "The kind of condition \"$name\" belongs to \"${holder?.name}\"" }
        kinds[name] = Entry(plugin, kindOf(condition))
        book.kinds = all()
        book.readAgain()
    }

    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        // Not read again: the server may be stopping, and the next reading names what is missing
        if (kinds.values.removeIf { it.plugin == event.plugin }) book.kinds = all()
    }

    private fun all() = mapOf(Kills.NAME to Kills.KIND) + kinds.mapValues { it.value.kind }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> kindOf(condition: ObjectiveCondition<T>) = ConditionKind(
        condition.keys,
        condition::read,
        { player, value, _ -> condition.progress(player, value as T) },
        { player, value -> condition.consume(player, value as T) },
        { condition.describe(it as T) },
    )
}
