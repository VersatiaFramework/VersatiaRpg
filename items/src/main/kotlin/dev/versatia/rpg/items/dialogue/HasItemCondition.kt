package dev.versatia.rpg.items.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.npcs.dialogue.DialogueCondition
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk

/** The dialogue condition `item: friend_sword`: the player holds the items, in their inventory without the armour. */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class HasItemCondition(private val dialogues: Dialogues, private val dialogueItems: DialogueItems) : DialogueCondition<WantedItems> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.condition("item", this)

    override fun read(value: DialogueValue) = dialogueItems.read(value)

    override fun test(talk: Talk, value: WantedItems) = dialogueItems.count(talk.player, value) >= value.amount
}
