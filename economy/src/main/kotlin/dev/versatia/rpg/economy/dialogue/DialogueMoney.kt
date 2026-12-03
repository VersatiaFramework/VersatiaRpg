package dev.versatia.rpg.economy.dialogue

import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.economy.EconomyImpl
import dev.versatia.rpg.economy.Money

/** Money in the dialogues of VersatiaNpcs: a whole number of coins above 0 in the actions `give-money` and `take-money` and the condition `money`. */
internal fun moneyOf(value: DialogueValue) = Money(value.int().toLong().also { if (it < 1) value.fail("is not a number of coins above 0") })

/** The player's coins as the actions checked so far of one list leave them, null without a wallet: `give-money` and `take-money` plan on it. */
internal class PlannedMoney(var balance: Long?)

/** The coins the checks of this conversation's actions share, starting as the player's. */
internal fun Talk.plannedMoney(economy: EconomyImpl) = plan(PlannedMoney::class) { PlannedMoney(economy.balance(player)) }
