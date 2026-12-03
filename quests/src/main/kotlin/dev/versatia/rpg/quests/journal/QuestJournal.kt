package dev.versatia.rpg.quests.journal

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.quests.Quest
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestRun
import dev.versatia.rpg.quests.QuestStatus
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.text.arg
import net.kyori.adventure.inventory.Book
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player

/**
 * The quest journal, a book: the quests the player runs, each with the objective it is at, its checklist and how far its
 * conditions are met, then those completed and those failed.
 */
@LocalBean
internal class QuestJournal(private val quests: QuestsImpl, private val book: QuestBook, private val messages: Messages) {
    /** A quest's name and the lines under it. */
    private class Block(val title: Component, val body: List<Component>)

    /** Opens the journal of [player]; while they play no character they read why instead. */
    fun open(player: Player) {
        book.refresh()
        val runs = quests.runsOf(player) ?: return messages["journal.nobody"].send(player)
        val sections = SECTIONS.flatMap { (status, heading) -> pagesOf(messages["journal.$heading"].get(), blocks(player, runs, status)) }
        val title = messages["journal.title"].get()
        player.openBook(Book.book(title, Component.empty(), sections.ifEmpty { listOf(messages["journal.empty"].get()) }))
    }

    private fun blocks(player: Player, runs: Map<String, QuestRun>, status: QuestStatus) =
        runs.filterValues { it.status == status }.mapNotNull { (id, run) -> book[id]?.let { it to run } }.sortedBy { it.first.title }.map { (quest, run) ->
            val name = arg("quest", quests.nameOf(quest, player))
            Block(messages[if (status == QuestStatus.COMPLETED) "journal.quest-completed" else "journal.quest"].get(name), if (status == QuestStatus.ACTIVE) bodyOf(player, quest, run) else emptyList())
        }

    private fun bodyOf(player: Player, quest: Quest, run: QuestRun): List<Component> {
        val objective = quest.objectives[run.objective] ?: return emptyList()
        val checklist = objective.checklist.map {
            messages[if (it.done) "journal.checklist-done" else "journal.checklist-pending"].get(arg("text", quests.textOf(it.text, player)))
        }
        val conditions = quests.progressOf(player, run, objective).map { (condition, progress) ->
            val state = if (progress.isMet) "met" else "pending"
            // A condition met at once, such as being in a region, reads without counting
            if (progress.need == 1) messages["journal.goal-$state"].get(arg("condition", condition.describe()))
            else messages["journal.condition-$state"].get(arg("condition", condition.describe()), arg("have", progress.have), arg("need", progress.need))
        }
        return listOf(messages["journal.objective"].get(arg("objective", quests.textOf(objective.text, player)))) + checklist + conditions
    }

    /**
     * Packs [blocks] into pages after [heading], which opens the section. A quest's name never ends a page alone, and a
     * quest going on over a page opens it with its name again.
     */
    private fun pagesOf(heading: Component, blocks: List<Block>): List<Component> {
        if (blocks.isEmpty()) return emptyList()
        val pages = mutableListOf<Component>()
        val lines = mutableListOf(heading)
        var used = 1

        fun turn(top: Component) {
            pages += Component.join(JoinConfiguration.newlines(), lines)
            lines.clear()
            lines += top
            used = 1
        }

        fun add(line: Component) {
            lines += line
            used += linesOf(line)
        }

        for (block in blocks) {
            if (used > 1 && used + linesOf(block.title) + (block.body.firstOrNull()?.let(::linesOf) ?: 0) > LINES_PER_PAGE) turn(heading)
            add(block.title)
            for (line in block.body) {
                if (used + linesOf(line) > LINES_PER_PAGE) {
                    turn(Component.empty())
                    add(block.title)
                }
                add(line)
            }
        }
        pages += Component.join(JoinConfiguration.newlines(), lines)
        return pages
    }

    // How many lines of a page a component takes once the book wraps it, counted generously
    private fun linesOf(component: Component) =
        PlainTextComponentSerializer.plainText().serialize(component).split('\n').sumOf { maxOf(1, (it.length + CHARS_PER_LINE - 1) / CHARS_PER_LINE) }

    private companion object {
        const val LINES_PER_PAGE = 14
        const val CHARS_PER_LINE = 18
        val SECTIONS = listOf(QuestStatus.ACTIVE to "active", QuestStatus.COMPLETED to "completed", QuestStatus.FAILED to "failed")
    }
}
