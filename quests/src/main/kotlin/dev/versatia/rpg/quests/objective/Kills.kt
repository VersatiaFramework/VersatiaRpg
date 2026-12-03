package dev.versatia.rpg.quests.objective

import dev.versatia.rpg.quests.ConditionKind
import dev.versatia.rpg.quests.ConditionProgress
import dev.versatia.rpg.quests.QuestValue
import net.kyori.adventure.text.Component
import org.bukkit.entity.EntityType

/** Creatures of [type] a player kills while the objective is active, [amount] of them. */
internal data class KillTarget(val type: EntityType, val amount: Int)

/**
 * The condition `kill: zombie` (`minecraft:zombie`, with `amount`): the kills of the player while the objective is
 * active, counted by Quests in the run, never an NPC's.
 */
internal object Kills {
    const val NAME = "kill"

    val KIND = ConditionKind(
        listOf(AMOUNT),
        { value -> KillTarget(typeOf(value[NAME]), amountOf(value)) },
        { _, value, counted -> (value as KillTarget).let { ConditionProgress(minOf(counted, it.amount), it.amount) } },
        describe = { Component.translatable((it as KillTarget).type.translationKey()) },
    )

    private fun typeOf(value: QuestValue): EntityType {
        val name = value.string()
        val key = name.removePrefix("minecraft:").uppercase()
        return EntityType.entries.firstOrNull { it.name == key && it.isAlive && it != EntityType.PLAYER }
            ?: value.fail("is \"$name\", which names no creature, such as zombie or minecraft:zombie")
    }
}

internal const val AMOUNT = "amount"

/** The `amount` of an entry, 1 without one. */
internal fun amountOf(value: QuestValue) =
    value[AMOUNT].takeUnless { it.isAbsent }?.let { amount -> amount.int().also { if (it < 1) amount.fail("is not a number above 0") } } ?: 1
