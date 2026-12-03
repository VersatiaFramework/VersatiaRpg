package dev.versatia.rpg.quests.objective

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.quests.Completion
import dev.versatia.rpg.quests.QuestResult
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.text.arg
import net.citizensnpcs.api.event.NPCRightClickEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/**
 * A right click on an NPC completes the objectives sent to it with `completion: npc` whose conditions are met, before
 * its dialogue opens; of one whose conditions are not met, the player reads what is missing.
 */
@LocalBean
@ConditionalOnPlugin("Citizens")
internal class NpcCompletion(private val quests: QuestsImpl, private val messages: Messages) : Listener {
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    fun onRightClick(event: NPCRightClickEvent) {
        val player = event.clicker
        for ((quest, result, progress) in quests.completeWhere(player, Completion.NPC) { it.npc == event.npc.id }) {
            if (result != QuestResult.CONDITIONS_UNMET) continue
            messages["missing"].send(player, arg("quest", quests.nameOf(quest, player)))
            for ((condition, have) in progress.filterNot { it.second.isMet })
                messages["missing-line"].send(player, arg("condition", condition.describe()), arg("have", have.have), arg("need", have.need))
        }
    }
}
