package dev.versatia.rpg.quests.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.npcs.dialogue.DialogueCondition
import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.npcs.dialogue.Talk
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestStatus
import dev.versatia.rpg.quests.QuestsImpl

/** What the dialogue condition `quest: {id: landfall, status: active}` asks of a quest; every part given must hold. */
internal class QuestState(val quest: String, val status: QuestStatus?, val objective: String?, val conditionsMet: Boolean?)

/**
 * The dialogue condition `quest`: the player's quest [QuestState.quest] has the `status` given (not-started, active,
 * completed, failed), is at the `objective` given, and has the conditions of its objective met or not
 * (`conditions-met`). With only `id`, it always holds.
 */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class QuestCondition(private val dialogues: Dialogues, private val quests: QuestsImpl, private val book: QuestBook) : DialogueCondition<QuestState> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.condition(QuestAction.NAME, this)

    override fun read(value: DialogueValue): QuestState {
        value.onlyKeys(KEYS)
        val status = value[STATUS].takeUnless { it.isAbsent }?.let { status ->
            val name = status.string()
            QuestStatus.entries.firstOrNull { it.name.lowercase().replace('_', '-') == name }
                ?: status.fail("is \"$name\", which is no status; the statuses are: ${QuestStatus.entries.joinToString { it.name.lowercase().replace('_', '-') }}")
        }
        val objective = value[OBJECTIVE].takeUnless { it.isAbsent }?.let { questName(it, "an objective") }
        if (objective != null && status != null && status != QuestStatus.ACTIVE) value[OBJECTIVE].fail("is given with a status other than active; only an active quest is at an objective")
        val met = value[CONDITIONS_MET].takeUnless { it.isAbsent }?.let { met ->
            when (met.string()) {
                "true" -> true
                "false" -> false
                else -> met.fail("is neither true nor false")
            }
        }
        val id = questId(value[QuestAction.ID])
        val quest = questOf(book, value[QuestAction.ID], id)
        if (objective != null) requireObjective(quest, value[OBJECTIVE], objective)
        return QuestState(id, status, objective, met)
    }

    override fun test(talk: Talk, value: QuestState): Boolean {
        val player = talk.player
        val status = quests.status(player, value.quest) ?: return false
        if (value.status != null && value.status != status) return false
        if (value.objective != null && (status != QuestStatus.ACTIVE || quests.objective(player, value.quest) != value.objective)) return false
        return value.conditionsMet == null || value.conditionsMet == quests.conditionsMet(player, value.quest)
    }

    private companion object {
        const val STATUS = "status"
        const val OBJECTIVE = "objective"
        const val CONDITIONS_MET = "conditions-met"
        val KEYS = listOf(QuestAction.ID, STATUS, OBJECTIVE, CONDITIONS_MET)
    }
}
