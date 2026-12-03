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
import dev.versatia.rpg.items.ItemsImpl
import dev.versatia.text.arg
import net.kyori.adventure.text.Component

/**
 * The dialogue action `give: friend_sword`: gives the player items, refusing while their inventory has no room for them
 * once the actions written before it of the same list are done.
 */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class GiveItemAction(
    private val dialogues: Dialogues,
    private val dialogueItems: DialogueItems,
    private val items: ItemsImpl,
    private val messages: Messages,
) : DialogueAction<WantedItems> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.action("give", this)

    override fun read(value: DialogueValue) = dialogueItems.read(value).also { wanted ->
        val type = wanted.typeId?.let(items.types::getValue)
        if (type != null && type.requiredParameters.isNotEmpty()) {
            value.fail("names ${type.id}, whose items are made with ${type.requiredParameters.joinToString()}, which a dialogue cannot give")
        }
    }

    // Planned with the other `give` and `take` of the same actions: a `take` before makes room, two `give` fill it together
    override fun check(talk: Talk, value: WantedItems): Component? {
        val planned = dialogueItems.plannedOf(talk)
        planned.slots = placed(planned.slots, dialogueItems.stacksOf(value)) ?: return messages["dialogue.no-room"].get(
            arg("amount", value.amount),
            arg("item", dialogueItems.nameOf(value)),
        )
        return null
    }

    override fun run(talk: Talk, value: WantedItems) {
        val player = talk.player
        // The check made room; what another action filled it with since does not cost the player the items
        player.inventory.addItem(*dialogueItems.stacksOf(value).toTypedArray()).values.forEach { player.world.dropItemNaturally(player.location, it) }
    }
}
