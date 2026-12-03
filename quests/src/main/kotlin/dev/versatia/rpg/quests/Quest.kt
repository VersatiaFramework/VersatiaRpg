package dev.versatia.rpg.quests

import net.kyori.adventure.text.Component
import org.bukkit.entity.Player

/**
 * A quest file as read: its [title] and its objectives by id, in the file's order. Every way through them runs from a
 * start objective, through stages, to a finish or a fail, without a loop; the reader makes sure of it.
 */
internal class Quest(val id: String, val title: String, val objectives: Map<String, Objective>) {
    /** The start objective a quest begins at: the first one, or [requested] when it is one; null when [requested] is not. */
    fun entry(requested: String? = null) =
        if (requested == null) firstOf(ObjectiveType.START) else requested.takeIf { objectives[it]?.type == ObjectiveType.START }

    /** Whether a quest at [from] may move to [to]: to any ending, or to a stage its `next` or `branches` name; never to a start. */
    fun allowsMove(from: String, to: String): Boolean {
        val target = objectives[to] ?: return false
        return when {
            target.type == ObjectiveType.START -> false
            target.type.isEnding -> true
            else -> to in objectives[from]?.successors.orEmpty()
        }
    }

    /** Whether any move leads to [id]: every ending does, a stage when an objective names it. */
    fun isReachedByMove(id: String): Boolean {
        val target = objectives[id] ?: return false
        return target.type.isEnding || objectives.values.any { id in it.successors }
    }

    /** The first objective of [type] in the file. */
    fun firstOf(type: ObjectiveType) = objectives.values.first { it.type == type }.id

    /** Every objective of [type], in the file's order. */
    fun all(type: ObjectiveType) = objectives.values.filter { it.type == type }.map(Objective::id)

    /** The objectives naming [id] in their `next` or `branches`, in the file's order: where a step back leads. */
    fun predecessorsOf(id: String) = objectives.values.filter { id in it.successors }.map(Objective::id)
}

/** What reaching an objective means for its quest. */
internal enum class ObjectiveType {
    /** Where a quest begins; nothing moves to it. */
    START,

    /** A stage, when a file names no type. */
    STATE,

    /** Reaching it completes the quest; nothing follows it. */
    FINISH,

    /** Reaching it fails the quest; nothing follows it. */
    FAIL,
    ;

    val key = name.lowercase()
    val isEnding get() = this == FINISH || this == FAIL
}

/** What completes an objective whose conditions are met. */
internal enum class Completion {
    /** Meeting the conditions. */
    AUTO,

    /** A right click on the objective's NPC. */
    NPC,

    /** An action of a dialogue, when no file says otherwise. */
    DIALOGUE,
    ;

    val key = name.lowercase()
}

/**
 * One stage of a quest: what the journal shows ([text], [checklist]), the NPC the player is sent to, within [nearDistance]
 * blocks of which a pointer says "near" (0 shows the distance alone), what completes it, and where it leads: [next] (the
 * first finish when a file names none; null in an ending) and [branches], the other objectives it may move to.
 */
internal class Objective(
    val id: String,
    val text: String,
    val type: ObjectiveType,
    val npc: Int?,
    val nearDistance: Int,
    val completion: Completion,
    val next: String?,
    val branches: List<String>,
    val conditions: List<ObjectiveConditionValue>,
    val checklist: List<ChecklistLine>,
) {
    /** Where the objective may move forward: [next], then [branches]. */
    val successors get() = listOfNotNull(next) + branches
}

/** A line of an objective's checklist, ticked when [done]. */
internal data class ChecklistLine(val text: String, val done: Boolean)

/** A condition of an objective: the name of its kind (`item`, `kill`), what that kind read from the file, and the kind. */
internal class ObjectiveConditionValue(val name: String, val value: Any, val kind: ConditionKind) {
    /** How much of it [player] has; [counted] is what the run counted for it, such as kills. */
    fun progress(player: Player, counted: Int) = kind.progress(player, value, counted)

    fun consume(player: Player) = kind.consume(player, value)

    fun describe() = kind.describe(value)
}

/**
 * A kind of condition: the keys its entry may hold besides its own name, how it reads the entry, and what it makes of
 * what it read for a player; [counted] is what a run counted for the condition, for kinds Quests counts itself.
 */
internal class ConditionKind(
    val keys: List<String>,
    val read: (QuestValue) -> Any,
    val progress: (player: Player, value: Any, counted: Int) -> ConditionProgress = { _, _, _ -> ConditionProgress(0, 1) },
    val consume: (Player, Any) -> Unit = { _, _ -> },
    val describe: (Any) -> Component = { Component.text(it.toString()) },
)
