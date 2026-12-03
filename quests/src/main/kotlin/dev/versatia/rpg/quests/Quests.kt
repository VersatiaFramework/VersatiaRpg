package dev.versatia.rpg.quests

import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/**
 * The quests of the players online: those of the character each plays with VersatiaRpg-Characters, every character
 * running quests of its own, else the player's own. A quest is a file of `plugins/VersatiaRpg-Quests/quests/`, named by
 * its id, its path without `.yml` (`town/landfall`), and goes from a start objective through stages to a finish, which
 * completes it, or a fail. VersatiaRpg-Quests exposes it to the plugins started after it; server thread. A change is
 * saved at once, tells the player and fires the events of `dev.versatia.rpg.quests.event`. See docs/quests.md.
 */
interface Quests {
    /** The ids of the quests read. */
    val ids: Set<String>

    /** Where [player] is with [quest]; null while they play no character. */
    fun status(player: Player, quest: String): QuestStatus?

    /** The objective an active [quest] of [player] is at, or the ending an ended one reached; null when they have not started it. */
    fun objective(player: Player, quest: String): String?

    /** The ids of the quests [player] runs now. */
    fun active(player: Player): List<String>

    /**
     * Starts [quest] for [player] at [entry], a start objective, or at its first one; once started, a quest starts again
     * only [anew], which forgets the run before. A plugin may deny the start with
     * [QuestStartEvent][dev.versatia.rpg.quests.event.QuestStartEvent], whose reason the player reads.
     */
    fun start(player: Player, quest: String, entry: String? = null, anew: Boolean = false): QuestResult

    /** Moves the active [quest] of [player] to [objective]: a stage its objective's `next` or `branches` name, or any ending. */
    fun move(player: Player, quest: String, objective: String): QuestResult

    /**
     * Completes the objective the active [quest] of [player] is at, when every condition of it is met: takes what the
     * conditions use up and moves to its `next`.
     */
    fun complete(player: Player, quest: String): QuestResult

    /** Moves the active [quest] of [player] to its first finish, which completes it. */
    fun finish(player: Player, quest: String): QuestResult

    /** Moves the active [quest] of [player] to its first fail, which fails it. */
    fun fail(player: Player, quest: String): QuestResult

    /** Forgets [quest] for [player], who may start it again, whether they run it or ended it. */
    fun remove(player: Player, quest: String): QuestResult

    /**
     * Adds [condition], written under [kind] in the `conditions` of objectives, until [plugin] stops. Register in a
     * `PLUGIN_START_ONLY` function, so the quests, read once the server has started, find it; a kind belongs to one plugin.
     */
    fun <T : Any> addCondition(plugin: Plugin, kind: String, condition: ObjectiveCondition<T>)
}

/** Where a player is with a quest. */
enum class QuestStatus {
    NOT_STARTED,
    ACTIVE,

    /** It reached a finish. */
    COMPLETED,

    /** It reached a fail. */
    FAILED,
}

/** What became of a change of [Quests]. */
enum class QuestResult {
    /** The quest changed. */
    DONE,

    /** The player plays no character, so they have no quests now. */
    NO_OWNER,

    /** No file of quests/ holds the quest. */
    UNKNOWN_QUEST,

    /** The quest has no such objective, or no such start for an entry. */
    UNKNOWN_OBJECTIVE,

    /** The player has started the quest before; start it anew. */
    ALREADY_STARTED,

    /** The player has not started the quest. */
    NOT_STARTED,

    /** The quest is not active: not started, or ended. */
    NOT_ACTIVE,

    /** The quest does not lead from the objective it is at to the one asked for. */
    NOT_ALLOWED,

    /** A condition of the objective is not met. */
    CONDITIONS_UNMET,

    /** A plugin denied the start; the player read why. */
    DENIED,
}
