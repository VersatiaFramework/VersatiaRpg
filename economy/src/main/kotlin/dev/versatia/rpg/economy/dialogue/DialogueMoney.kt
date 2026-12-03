package dev.versatia.rpg.economy.dialogue

import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.rpg.economy.Money

/** Money in the dialogues of VersatiaNpcs: a whole number of coins above 0 in the actions `give-money` and `take-money` and the condition `money`. */
internal fun moneyOf(value: DialogueValue) = Money(value.int().toLong().also { if (it < 1) value.fail("is not a number of coins above 0") })
