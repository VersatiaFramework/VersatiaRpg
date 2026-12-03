package dev.versatia.rpg.economy.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.npcs.dialogue.DialogueAction
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.economy.EconomyImpl
import dev.versatia.rpg.economy.Money
import dev.versatia.text.arg
import net.kyori.adventure.text.Component

/** The dialogue action `take-money: 5`: takes coins from the player's money, refusing while they have less or no wallet. */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class TakeMoneyAction(
    private val dialogues: Dialogues,
    private val economy: EconomyImpl,
    private val messages: Messages,
) : DialogueAction<Money> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.action("take-money", this)

    override fun read(value: DialogueValue) = moneyOf(value)

    override fun check(talk: Talk, value: Money): Component? {
        val planned = talk.plannedMoney(economy)
        val balance = planned.balance ?: return messages["dialogue.no-wallet"].get()
        if (balance < value.amount) return messages["dialogue.insufficient"].get(arg("money", value))
        planned.balance = balance - value.amount
        return null
    }

    override fun run(talk: Talk, value: Money) {
        economy.withdraw(talk.player, value.amount)
    }
}
