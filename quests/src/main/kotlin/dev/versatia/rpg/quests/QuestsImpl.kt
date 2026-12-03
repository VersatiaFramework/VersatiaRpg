package dev.versatia.rpg.quests

import dev.versatia.di.ExposeSingleton
import dev.versatia.messages.Messages
import dev.versatia.rpg.quests.characters.CharactersLink
import dev.versatia.rpg.quests.characters.NoCharacters
import dev.versatia.rpg.quests.event.QuestCompletedEvent
import dev.versatia.rpg.quests.event.QuestFailedEvent
import dev.versatia.rpg.quests.event.QuestObjectiveChangedEvent
import dev.versatia.rpg.quests.event.QuestRemovedEvent
import dev.versatia.rpg.quests.event.QuestStartEvent
import dev.versatia.rpg.quests.event.QuestStartedEvent
import dev.versatia.rpg.quests.objective.ConditionRegistry
import dev.versatia.rpg.quests.objective.KillTarget
import dev.versatia.rpg.quests.store.Progresses
import dev.versatia.rpg.quests.store.QuestKey
import dev.versatia.text.Presentable
import dev.versatia.text.Text
import dev.versatia.text.arg
import dev.versatia.text.presentation
import java.time.Instant
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

@ExposeSingleton
internal class QuestsImpl(
    private val book: QuestBook,
    private val progresses: Progresses,
    private val text: Text,
    private val messages: Messages,
    private val logger: Logger,
    private val registry: ConditionRegistry,
    private val characters: CharactersLink = NoCharacters,
) : Quests {
    override val ids: Set<String>
        get() {
            book.refresh()
            return book.ids
        }

    override fun status(player: Player, quest: String) = runsOf(player)?.let { it[quest]?.status ?: QuestStatus.NOT_STARTED }

    override fun objective(player: Player, quest: String) = runsOf(player)?.get(quest)?.objective

    override fun active(player: Player) = runsOf(player)?.filterValues { it.status == QuestStatus.ACTIVE }?.keys?.sorted().orEmpty()

    override fun start(player: Player, quest: String, entry: String?, anew: Boolean): QuestResult {
        book.refresh()
        val owner = characters.ownerOf(player) ?: return QuestResult.NO_OWNER
        val definition = book[quest] ?: return QuestResult.UNKNOWN_QUEST
        val key = QuestKey(owner, quest)
        val before = progresses[player][key]
        val run = when (val step = definition.start(before, entry, anew, Instant.now())) {
            is Step.Refused -> return step.result
            is Step.To -> step.run
        }
        val event = QuestStartEvent(player, quest, run.objective, before != null)
        if (!event.callEvent()) {
            player.sendMessage(event.reason ?: messages["denied"].get(arg("quest", nameOf(definition, player))))
            return QuestResult.DENIED
        }
        save(player, key, run)
        messages["started"].send(player, arg("quest", nameOf(definition, player)), arg("objective", textOf(definition, run.objective, player)))
        QuestStartedEvent(player, quest, run.objective).callEvent()
        return QuestResult.DONE
    }

    override fun move(player: Player, quest: String, objective: String) =
        change(player, quest, QuestObjectiveChangedEvent.Cause.MOVE) { definition, run, now -> definition.move(run, objective, now) }

    override fun complete(player: Player, quest: String): QuestResult {
        refusalToComplete(player, quest)?.let { return it }
        objectiveOf(player, quest)?.conditions?.forEach { it.consume(player) }
        return change(player, quest, QuestObjectiveChangedEvent.Cause.COMPLETE) { found, current, now ->
            found.move(current, requireNotNull(found.objectives[requireNotNull(current).objective]?.next), now)
        }
    }

    /** Why [player] cannot complete the objective [quest] is at now, such as [QuestResult.CONDITIONS_UNMET]; null when they can. */
    fun refusalToComplete(player: Player, quest: String): QuestResult? {
        book.refresh()
        if (characters.ownerOf(player) == null) return QuestResult.NO_OWNER
        val definition = book[quest] ?: return QuestResult.UNKNOWN_QUEST
        val run = runsOf(player)?.get(quest)
        if (run?.status != QuestStatus.ACTIVE) return QuestResult.NOT_ACTIVE
        val objective = definition.objectives[run.objective] ?: return QuestResult.UNKNOWN_OBJECTIVE
        if (objective.next == null) return QuestResult.NOT_ALLOWED
        return QuestResult.CONDITIONS_UNMET.takeIf { progressOf(player, run, objective).any { !it.second.isMet } }
    }

    /** What [step] would make of [quest] for [player] now, changing nothing: [QuestResult.DONE] when it would change it. */
    fun trial(player: Player, quest: String, step: (Quest, QuestRun?, Instant) -> Step): QuestResult {
        book.refresh()
        if (characters.ownerOf(player) == null) return QuestResult.NO_OWNER
        val definition = book[quest] ?: return QuestResult.UNKNOWN_QUEST
        return when (val result = step(definition, runsOf(player)?.get(quest), Instant.now())) {
            is Step.Refused -> result.result
            is Step.To -> QuestResult.DONE
        }
    }

    /** The objective the active [quest] of [player] is at; null when it is not active or its file lost it. */
    fun objectiveOf(player: Player, quest: String) =
        runsOf(player)?.get(quest)?.takeIf { it.status == QuestStatus.ACTIVE }?.let { run -> book[quest]?.objectives?.get(run.objective) }

    /** Whether every condition of the objective the active [quest] of [player] is at is met. */
    fun conditionsMet(player: Player, quest: String): Boolean {
        val run = runsOf(player)?.get(quest) ?: return false
        val objective = objectiveOf(player, quest) ?: return false
        return progressOf(player, run, objective).all { it.second.isMet }
    }

    override fun finish(player: Player, quest: String) =
        change(player, quest, QuestObjectiveChangedEvent.Cause.MOVE) { definition, run, now -> definition.move(run, definition.firstOf(ObjectiveType.FINISH), now) }

    override fun fail(player: Player, quest: String) =
        change(player, quest, QuestObjectiveChangedEvent.Cause.MOVE) { definition, run, now -> definition.move(run, definition.firstOf(ObjectiveType.FAIL), now) }

    /** Moves the active [quest] of [player] back to [objective], one leading to the objective it is at. */
    fun back(player: Player, quest: String, objective: String) =
        change(player, quest, QuestObjectiveChangedEvent.Cause.BACK) { definition, run, now -> definition.back(run, objective, now) }

    override fun remove(player: Player, quest: String): QuestResult {
        val owner = characters.ownerOf(player) ?: return QuestResult.NO_OWNER
        val key = QuestKey(owner, quest)
        val before = progresses[player][key] ?: return QuestResult.NOT_STARTED
        progresses.update(player) { it.without(key) }
        persist(player)
        QuestRemovedEvent(player, quest, before.status).callEvent()
        return QuestResult.DONE
    }

    override fun <T : Any> addCondition(plugin: Plugin, kind: String, condition: ObjectiveCondition<T>) = registry.add(plugin, kind, condition)

    /** Each condition of [objective], where [run] is, with how much of it [player] has. */
    fun progressOf(player: Player, run: QuestRun, objective: Objective) =
        objective.conditions.mapIndexed { index, condition -> condition to condition.progress(player, run.counted(index)) }

    /** The active quests of [player] with the objective each is at, which their files still have. */
    fun activeObjectives(player: Player): List<Triple<Quest, QuestRun, Objective>> {
        book.refresh()
        return runsOf(player).orEmpty().mapNotNull { (id, run) ->
            val quest = book[id]?.takeIf { run.status == QuestStatus.ACTIVE } ?: return@mapNotNull null
            quest.objectives[run.objective]?.let { Triple(quest, run, it) }
        }
    }

    /** Completes every active objective of [player] that [completion] completes and whose conditions are met; [where] picks them. */
    fun completeWhere(player: Player, completion: Completion, where: (Objective) -> Boolean = { true }) =
        activeObjectives(player).filter { (_, _, objective) -> objective.completion == completion && where(objective) }
            .map { (quest, run, objective) -> Triple(quest, complete(player, quest.id), progressOf(player, run, objective)) }

    /** Counts a kill of a creature of [type] by [player] toward every kill condition of their active objectives. */
    fun countKill(player: Player, type: EntityType) {
        val owner = characters.ownerOf(player) ?: return
        for ((quest, run, objective) in activeObjectives(player)) {
            var counts = run.counts
            objective.conditions.forEachIndexed { index, condition ->
                val target = condition.value as? KillTarget ?: return@forEachIndexed
                val counted = run.counted(index)
                if (target.type != type || counted >= target.amount) return@forEachIndexed
                counts = counts + (index to counted + 1)
                messages["counted"].send(
                    player, arg("quest", nameOf(quest, player)), arg("condition", condition.describe()), arg("have", counted + 1), arg("need", target.amount),
                )
            }
            if (counts == run.counts) continue
            save(player, QuestKey(owner, quest.id), run.copy(counts = counts))
            if (objective.completion == Completion.AUTO) complete(player, quest.id)
        }
    }

    /** The quests [player] started, by id; null while they play no character. */
    fun runsOf(player: Player) = characters.ownerOf(player)?.let { progresses[player].of(it) }

    /** [quest] in a message, `{quest}`: its title for [player]. */
    fun nameOf(quest: Quest, player: Player) = QuestName(quest.id, text.parse(quest.title, arg("player", player)))

    private fun textOf(quest: Quest, objective: String, player: Player) = textOf(quest.objectives.getValue(objective).text, player)

    /** A text of a quest file, an objective's or a checklist line's, for [player]. */
    fun textOf(input: String, player: Player) = text.parse(input, arg("player", player))

    private fun change(player: Player, quest: String, cause: QuestObjectiveChangedEvent.Cause, step: (Quest, QuestRun?, Instant) -> Step): QuestResult {
        book.refresh()
        val owner = characters.ownerOf(player) ?: return QuestResult.NO_OWNER
        val definition = book[quest] ?: return QuestResult.UNKNOWN_QUEST
        val key = QuestKey(owner, quest)
        val before = progresses[player][key]
        val after = when (val result = step(definition, before, Instant.now())) {
            is Step.Refused -> return result.result
            is Step.To -> result.run
        }
        save(player, key, after)
        val from = requireNotNull(before).objective
        val name = arg("quest", nameOf(definition, player))
        when (after.status) {
            QuestStatus.COMPLETED -> {
                messages["completed"].send(player, name)
                QuestCompletedEvent(player, quest, from, after.objective).callEvent()
            }
            QuestStatus.FAILED -> {
                messages["failed"].send(player, name)
                QuestFailedEvent(player, quest, from, after.objective).callEvent()
            }
            else -> {
                messages["objective"].send(player, name, arg("objective", textOf(definition, after.objective, player)))
                QuestObjectiveChangedEvent(player, quest, from, after.objective, cause).callEvent()
            }
        }
        return QuestResult.DONE
    }

    private fun save(player: Player, key: QuestKey, run: QuestRun) {
        progresses.update(player) { it.with(key, run) }
        persist(player)
    }

    private fun persist(player: Player) = progresses.save(player.uniqueId).onFailureSync { logger.log(Level.SEVERE, "Could not save the quests of ${player.name}", it) }
}

/** A quest in a message, `{quest}`: its title, in the style `quest`; `{quest.id}` is its id. */
internal class QuestName(private val id: String, private val title: Component) : Presentable {
    override val style = "quest"

    override fun presentation() = presentation {
        component { title }
        property("id") { id }
    }
}
