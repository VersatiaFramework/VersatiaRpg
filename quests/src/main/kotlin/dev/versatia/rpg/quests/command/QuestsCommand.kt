package dev.versatia.rpg.quests.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.executors.CommandArguments
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.namespacedKeyArgument
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.quests.ObjectiveType
import dev.versatia.rpg.quests.Quest
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestResult
import dev.versatia.rpg.quests.QuestRun
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.rpg.quests.QuestsPlugin
import dev.versatia.text.arg
import org.bukkit.NamespacedKey
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/quests start|next|back|complete|finish|fail|remove|list` changes and lists the quests of an online player: `start` begins one
 * anew, at a start objective, `next` moves it forward, to a stage its objective leads to or any ending, `back` to an
 * objective leading to the one it is at, `complete` completes its objective when its conditions are met. Registered only while the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object QuestsCommand {
    const val NAME = "quests"
    const val PERMISSION = "versatia.quests.command.quests"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: QuestsPlugin, quests: QuestsImpl, book: QuestBook, messages: Messages) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            anyExecutor { sender, _ -> messages["command.help"].send(sender) }
            subcommand("start") {
                playerAndQuest(book)
                objectiveArgument(quests, book, optional = true) { quest, _ -> quest.all(ObjectiveType.START) }
                anyExecutor { sender, args ->
                    change(sender, quests, book, messages, args, "started") { player, quest -> quests.start(player, quest, args["objective"] as String?, anew = true) }
                }
            }
            subcommand("next") {
                playerAndQuest(book)
                objectiveArgument(quests, book) { quest, run ->
                    run?.let { quest.objectives[it.objective]?.successors.orEmpty() + quest.all(ObjectiveType.FINISH) + quest.all(ObjectiveType.FAIL) }.orEmpty().distinct()
                }
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "moved") { player, quest -> quests.move(player, quest, args["objective"] as String) } }
            }
            subcommand("back") {
                playerAndQuest(book)
                objectiveArgument(quests, book) { quest, run -> run?.let { quest.predecessorsOf(it.objective) }.orEmpty() }
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "moved") { player, quest -> quests.back(player, quest, args["objective"] as String) } }
            }
            subcommand("complete") {
                playerAndQuest(book)
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "completed", quests::complete) }
            }
            subcommand("finish") {
                playerAndQuest(book)
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "finished", quests::finish) }
            }
            subcommand("fail") {
                playerAndQuest(book)
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "failed", quests::fail) }
            }
            subcommand("remove") {
                playerAndQuest(book)
                anyExecutor { sender, args -> change(sender, quests, book, messages, args, "removed", quests::remove) }
            }
            subcommand("list") {
                playerArgument()
                anyExecutor { sender, args -> list(sender, quests, book, messages, args["player"] as String) }
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    private fun CommandAPICommand.playerArgument() =
        stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }

    // A quest's id may hold folders (town/landfall), which a word refuses and a key takes, its namespace left out
    private fun CommandAPICommand.playerAndQuest(book: QuestBook) {
        playerArgument()
        namespacedKeyArgument("quest") { replaceSuggestions(ArgumentSuggestions.stringCollection { book.ids.sorted() }) }
    }

    private fun idOf(key: NamespacedKey) = if (key.namespace == NamespacedKey.MINECRAFT) key.key else key.asString()

    /** An objective, suggested as [choices] makes them of the quest and the run of the player before it. */
    private fun CommandAPICommand.objectiveArgument(quests: QuestsImpl, book: QuestBook, optional: Boolean = false, choices: (Quest, QuestRun?) -> List<String>) =
        stringArgument("objective", optional) {
            replaceSuggestions(
                ArgumentSuggestions.stringCollection { info ->
                    val player = (info.previousArgs()["player"] as? String)?.let(VersatiaEngine::playerOrNull)
                    val quest = (info.previousArgs()["quest"] as? NamespacedKey)?.let(::idOf)?.let(book::get)
                    if (quest == null) emptyList() else choices(quest, player?.let { quests.runsOf(it)?.get(quest.id) })
                },
            )
        }

    private fun change(
        sender: CommandSender,
        quests: QuestsImpl,
        book: QuestBook,
        messages: Messages,
        args: CommandArguments,
        done: String,
        action: (Player, String) -> QuestResult,
    ) {
        book.failure?.let { messages["command.files-failed"].send(sender, arg("error", it)) }
        val name = args["player"] as String
        val player = VersatiaEngine.playerOrNull(name) ?: return messages["command.unknown-player"].send(sender, arg("player", name))
        val id = idOf(args["quest"] as NamespacedKey)
        val result = action(player, id)
        val quest = arg("quest", book[id]?.let { quests.nameOf(it, player) } ?: id)
        val who = arg("player", player)
        val objective = arg("objective", args["objective"] as String? ?: quests.objective(player, id).orEmpty())
        when (result) {
            QuestResult.DONE -> messages["command.$done"].send(sender, who, quest, arg("objective", quests.objective(player, id).orEmpty()))
            QuestResult.NO_OWNER -> messages["command.no-owner"].send(sender, who)
            QuestResult.UNKNOWN_QUEST -> messages["command.unknown-quest"].send(sender, quest, arg("quests", book.ids.sorted().joinToString().ifEmpty { "-" }))
            QuestResult.UNKNOWN_OBJECTIVE -> messages["command.unknown-objective"].send(sender, quest, objective)
            QuestResult.ALREADY_STARTED -> messages["command.already-started"].send(sender, who, quest)
            QuestResult.NOT_STARTED -> messages["command.not-started"].send(sender, who, quest)
            QuestResult.NOT_ACTIVE -> messages["command.not-active"].send(sender, who, quest)
            QuestResult.NOT_ALLOWED -> messages["command.not-allowed"].send(sender, quest, arg("from", quests.objective(player, id).orEmpty()), objective)
            QuestResult.CONDITIONS_UNMET -> messages["command.conditions-unmet"].send(sender, who, quest, objective)
            QuestResult.DENIED -> messages["command.denied"].send(sender, who, quest)
        }
    }

    private fun list(sender: CommandSender, quests: QuestsImpl, book: QuestBook, messages: Messages, name: String) {
        val player = VersatiaEngine.playerOrNull(name) ?: return messages["command.unknown-player"].send(sender, arg("player", name))
        val runs = quests.runsOf(player) ?: return messages["command.no-owner"].send(sender, arg("player", player))
        if (runs.isEmpty()) return messages["command.list-none"].send(sender, arg("player", player))
        messages["command.list-heading"].send(sender, arg("player", player))
        for ((id, run) in runs.toSortedMap()) {
            val quest = arg("quest", book[id]?.let { quests.nameOf(it, player) } ?: id)
            messages["command.list-${run.status.name.lowercase()}"].send(sender, quest, arg("objective", run.objective))
        }
    }
}
