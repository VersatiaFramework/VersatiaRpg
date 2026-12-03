package dev.versatia.rpg.quests

import net.kyori.adventure.text.Component
import org.bukkit.entity.Player

/**
 * A kind of condition of objectives, written as an entry of an objective's `conditions` under its name
 * (`- tokens: 3`), added with [Quests.addCondition]; [T] is what [read] makes of the entry. An objective completes when
 * every condition of it is met. Implementations end in `Condition`.
 */
interface ObjectiveCondition<T : Any> {
    /** The keys an entry may hold besides the kind's name, such as `amount`; any other key fails the reading. */
    val keys: List<String> get() = emptyList()

    /**
     * Reads the entry, a map whose key named after the kind holds its value (`value["tokens"]`), when the quests are
     * read; [QuestValue.fail] names a mistake, which keeps the quests from being read.
     */
    fun read(value: QuestValue): T

    /** How much of [value] [player] has now and how much it asks, shown as `3/5`; called on the server thread. */
    fun progress(player: Player, value: T): ConditionProgress

    /** Takes what [value] uses up, once the objective completes with every condition met; nothing by default. */
    fun consume(player: Player, value: T) {}

    /** What [value] asks for, in the journal and in what a player still misses (`Zombie`, `Friend's sword`). */
    fun describe(value: T): Component
}

/** How much of a condition a player has, [have], of what it asks, [need]. */
data class ConditionProgress(val have: Int, val need: Int) {
    val isMet get() = have >= need
}
