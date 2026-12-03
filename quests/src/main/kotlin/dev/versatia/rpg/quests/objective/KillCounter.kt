package dev.versatia.rpg.quests.objective

import dev.versatia.di.LocalBean
import dev.versatia.rpg.quests.QuestsImpl
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent

/** Counts the creatures players kill toward the `kill` conditions of their objectives; an NPC of Citizens never counts. */
@LocalBean
internal class KillCounter(private val quests: QuestsImpl) : Listener {
    @EventHandler
    fun onDeath(event: EntityDeathEvent) {
        val entity = event.entity
        val killer = entity.killer ?: return
        if (!entity.hasMetadata(NPC_METADATA)) quests.countKill(killer, entity.type)
    }

    private companion object {
        const val NPC_METADATA = "NPC"
    }
}
