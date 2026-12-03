package dev.versatia.rpg.items.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.npcs.dialogue.DialogueAction
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.text.arg

/** The dialogue action `take: friend_sword`: takes items from the player, refusing while they hold fewer. */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class TakeItemAction(private val dialogues: Dialogues, private val dialogueItems: DialogueItems, private val messages: Messages) :
    DialogueAction<WantedItems> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.action("take", this)

    override fun read(value: DialogueValue) = dialogueItems.read(value)

    override fun check(talk: Talk, value: WantedItems) = if (dialogueItems.count(talk.player, value) >= value.amount) null else
        messages["dialogue.missing"].get(arg("amount", value.amount), arg("item", dialogueItems.nameOf(value)))

    override fun run(talk: Talk, value: WantedItems) = dialogueItems.take(talk.player, value)
}
