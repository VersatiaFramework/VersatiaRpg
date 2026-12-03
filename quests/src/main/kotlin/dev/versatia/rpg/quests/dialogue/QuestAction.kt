package dev.versatia.rpg.quests.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.npcs.dialogue.DialogueAction
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.quests.ObjectiveType
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestResult
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.rpg.quests.move
import dev.versatia.rpg.quests.start
import dev.versatia.text.arg
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration

/**
 * What the dialogue action `quest: {id: landfall, action: complete}` does to a quest: `start` it (at the start
 * `objective` names, or its first), `complete` the objective it is at, `finish` or `fail` it, or move it to the
 * objective [action] names.
 */
internal class QuestOperation(val quest: String, val action: String, val objective: String?)

/**
 * The dialogue action `quest`. A choice holding it shows only while it can be done; one completing an objective whose
 * conditions are not met shows what is missing under it.
 */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class QuestAction(
    private val dialogues: Dialogues,
    private val quests: QuestsImpl,
    private val book: QuestBook,
    private val messages: Messages,
    private val logger: Logger,
) : DialogueAction<QuestOperation> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.action(NAME, this)

    override fun read(value: DialogueValue): QuestOperation {
        value.onlyKeys(KEYS)
        val action = questName(value[ACTION], "an action or an objective")
        val objective = value[OBJECTIVE].takeUnless { it.isAbsent }?.let { questName(it, "an objective") }
        if (objective != null && action != START) value[OBJECTIVE].fail("is given for \"$action\"; only start takes an objective, where the quest starts")
        val id = questId(value[ID])
        val quest = questOf(book, value[ID], id)
        if (objective != null) {
            requireObjective(quest, value[OBJECTIVE], objective)
            if (quest != null && quest.objectives.getValue(objective).type != ObjectiveType.START) value[OBJECTIVE].fail("is no start of ${quest.id}; its starts are: ${quest.all(ObjectiveType.START).joinToString()}")
        }
        if (action !in BUILT_IN && quest != null) {
            requireObjective(quest, value[ACTION], action)
            if (!quest.isReachedByMove(action)) value[ACTION].fail("names $action, which no objective of ${quest.id} leads to")
        }
        return QuestOperation(id, action, objective)
    }

    override fun check(talk: Talk, value: QuestOperation): Component? {
        val player = talk.player
        val result = if (value.action == COMPLETE) quests.refusalToComplete(player, value.quest) ?: QuestResult.DONE else quests.trial(player, value.quest) { quest, run, now ->
            when (value.action) {
                START -> quest.start(run, value.objective, false, now)
                FINISH -> quest.move(run, quest.firstOf(ObjectiveType.FINISH), now)
                FAIL -> quest.move(run, quest.firstOf(ObjectiveType.FAIL), now)
                else -> quest.move(run, value.action, now)
            }
        }
        return when (result) {
            QuestResult.DONE -> null
            QuestResult.CONDITIONS_UNMET -> messages["dialogue.conditions-unmet"].get(arg("missing", missing(talk, value.quest)))
            else -> messages["dialogue.unavailable"].get()
        }
    }

    override fun run(talk: Talk, value: QuestOperation) {
        val player = talk.player
        val result = when (value.action) {
            START -> quests.start(player, value.quest, value.objective)
            COMPLETE -> quests.complete(player, value.quest)
            FINISH -> quests.finish(player, value.quest)
            FAIL -> quests.fail(player, value.quest)
            else -> quests.move(player, value.quest, value.action)
        }
        // The check let it through, so only a plugin denying a start, whose reason the player read, or a quest file changed since stops it
        if (result != QuestResult.DONE && result != QuestResult.DENIED) {
            logger.warning("The dialogue \"${talk.dialogue}\" could not ${value.action} the quest \"${value.quest}\" of ${player.name}: $result")
        }
    }

    private fun missing(talk: Talk, quest: String): Component {
        val objective = quests.objectiveOf(talk.player, quest) ?: return Component.empty()
        val run = quests.runsOf(talk.player)?.get(quest) ?: return Component.empty()
        val lines = quests.progressOf(talk.player, run, objective).filterNot { it.second.isMet }.map { (condition, have) ->
            messages["dialogue.condition"].get(arg("condition", condition.describe()), arg("have", have.have), arg("need", have.need))
        }
        return Component.join(JoinConfiguration.commas(true), lines)
    }

    companion object {
        const val NAME = "quest"
        const val ID = "id"
        const val ACTION = "action"
        const val OBJECTIVE = "objective"
        const val START = "start"
        const val COMPLETE = "complete"
        const val FINISH = "finish"
        const val FAIL = "fail"
        val KEYS = listOf(ID, ACTION, OBJECTIVE)
        val BUILT_IN = listOf(START, COMPLETE, FINISH, FAIL)
    }
}
