package dev.versatia.rpg.economy.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.npcs.dialogue.DialogueCondition
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.economy.EconomyImpl
import dev.versatia.rpg.economy.Money

/** The dialogue condition `money: 5`: the player has at least so many coins. */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class HasMoneyCondition(private val dialogues: Dialogues, private val economy: EconomyImpl) :
    DialogueCondition<Money> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.condition("money", this)

    override fun read(value: DialogueValue) = moneyOf(value)

    override fun test(talk: Talk, value: Money) = economy.has(talk.player, value.amount)
}
