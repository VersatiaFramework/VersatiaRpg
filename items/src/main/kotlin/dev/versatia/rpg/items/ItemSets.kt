package dev.versatia.rpg.items

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.config.ItemSettings

/** The sets of items.yml, each with the types it names. */
@LocalBean
internal class ItemSets(private val settings: ItemSettings, private val itemTypes: ItemTypes) {
    val all: Map<String, ItemSet> get() = settings.sets.mapValues { (id, types) -> ItemSet(id, types.map(itemTypes.all::getValue)) }

    /** A set names types items.yml has, and is no type itself, so that `/items give` knows which is meant. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun check() {
        for ((id, types) in settings.sets) {
            check(id !in itemTypes.all) { "items.yml: \"$id\" is both a type and a set; the id of a set must differ from every type's" }
            val unknown = types.filter { it !in itemTypes.all }
            check(unknown.isEmpty()) { "items.yml: the set \"$id\" names ${unknown.joinToString { "\"$it\"" }}, which are no types (types: ${itemTypes.all.keys.joinToString().ifEmpty { "none" }})" }
        }
    }
}
