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
import org.bukkit.entity.Player

@ExposeSingleton
internal class QuestsImpl(
    private val book: QuestBook,
    private val progresses: Progresses,
    private val text: Text,
    private val messages: Messages,
    private val logger: Logger,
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

    /** The quests [player] started, by id; null while they play no character. */
    fun runsOf(player: Player) = characters.ownerOf(player)?.let { progresses[player].of(it) }

    /** [quest] in a message, `{quest}`: its title for [player]. */
    fun nameOf(quest: Quest, player: Player) = QuestName(quest.id, text.parse(quest.title, arg("player", player)))

    private fun textOf(quest: Quest, objective: String, player: Player) = text.parse(quest.objectives.getValue(objective).text, arg("player", player))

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
