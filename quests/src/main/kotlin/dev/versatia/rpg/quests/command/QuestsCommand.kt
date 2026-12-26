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
 * `/quests start|next|back|complete|finish|fail|remove|list` changes and lists the quests of an online player, the sender
 * without a name: `start` begins one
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
            questSubcommand("start", quests, book, messages, Objective.OPTIONAL, { quest, _ -> quest.all(ObjectiveType.START) }) { sender, words ->
                change(sender, quests, book, messages, words, "started") { player, quest -> quests.start(player, quest, words.objective, anew = true) }
            }
            questSubcommand("next", quests, book, messages, Objective.REQUIRED, { quest, run ->
                run?.let { quest.objectives[it.objective]?.successors.orEmpty() + quest.all(ObjectiveType.FINISH) + quest.all(ObjectiveType.FAIL) }.orEmpty().distinct()
            }) { sender, words -> change(sender, quests, book, messages, words, "moved") { player, quest -> quests.move(player, quest, words.objective!!) } }
            questSubcommand("back", quests, book, messages, Objective.REQUIRED, { quest, run -> run?.let { quest.predecessorsOf(it.objective) }.orEmpty() }) { sender, words ->
                change(sender, quests, book, messages, words, "moved") { player, quest -> quests.back(player, quest, words.objective!!) }
            }
            questSubcommand("complete", quests, book, messages) { sender, words -> change(sender, quests, book, messages, words, "completed", quests::complete) }
            questSubcommand("finish", quests, book, messages) { sender, words -> change(sender, quests, book, messages, words, "finished", quests::finish) }
            questSubcommand("fail", quests, book, messages) { sender, words -> change(sender, quests, book, messages, words, "failed", quests::fail) }
            questSubcommand("remove", quests, book, messages) { sender, words -> change(sender, quests, book, messages, words, "removed", quests::remove) }
            subcommand("list") {
                stringArgument("player", optional = true) { replaceSuggestions(ArgumentSuggestions.stringCollection { onlineNames() }) }
                anyExecutor { sender, args -> list(sender, quests, book, messages, args["player"] as String?) }
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    private fun onlineNames() = VersatiaEngine.onlinePlayers.map { it.name }

    /**
     * The subcommand [name] of `[player] <quest>`, and of an objective that [choices] suggest, made of the quest and the
     * run of the player. A quest's id may hold folders (town/landfall), which a word refuses and a key takes, its
     * namespace left out, so there are two shapes: one opening with a word, a player or a quest, and one with a key.
     */
    private fun CommandAPICommand.questSubcommand(
        name: String,
        quests: QuestsImpl,
        book: QuestBook,
        messages: Messages,
        objective: Objective = Objective.NONE,
        choices: (Quest, QuestRun?) -> List<String> = { _, _ -> emptyList() },
        run: (CommandSender, QuestWords) -> Unit,
    ) {
        fun wordsOf(args: CommandArguments) = QuestWords.of(
            listOfNotNull(args["player-or-quest"] as String?, (args["quest"] as NamespacedKey?)?.let(::idOf), args["objective"] as String?),
            objective,
        ) { book[it] != null }

        fun objectives(sender: CommandSender, playerName: String?, questId: String?): List<String> {
            val quest = questId?.let(book::get) ?: return emptyList()
            val player = if (playerName == null) sender as? Player else VersatiaEngine.playerOrNull(playerName)
            return choices(quest, player?.let { quests.runsOf(it)?.get(quest.id) })
        }

        for (word in listOf(true, false)) subcommand(name) {
            if (word) stringArgument("player-or-quest") { replaceSuggestions(ArgumentSuggestions.stringCollection { onlineNames() + book.ids.sorted() }) }
            namespacedKeyArgument("quest", optional = word) {
                replaceSuggestions(
                    ArgumentSuggestions.stringCollection { info ->
                        val first = info.previousArgs()["player-or-quest"] as? String
                        // After a quest comes its objective, after a player a quest
                        if (first == null || book[first] == null || VersatiaEngine.playerOrNull(first) != null) book.ids.sorted()
                        else objectives(info.sender(), null, first)
                    },
                )
            }
            if (objective != Objective.NONE) stringArgument("objective", optional = true) {
                replaceSuggestions(
                    ArgumentSuggestions.stringCollection { info ->
                        val args = info.previousArgs()
                        objectives(info.sender(), args["player-or-quest"] as? String, (args["quest"] as? NamespacedKey)?.let(::idOf))
                    },
                )
            }
            anyExecutor { sender, args -> wordsOf(args)?.let { run(sender, it) } ?: messages["command.help"].send(sender) }
        }
    }

    private fun idOf(key: NamespacedKey) = if (key.namespace == NamespacedKey.MINECRAFT) key.key else key.asString()

    /** The online player called [name], or the [sender] without a name; null once the sender was told why there is none. */
    private fun targetOf(sender: CommandSender, name: String?, messages: Messages): Player? =
        if (name == null) sender as? Player ?: null.also { messages["command.who"].send(sender) }
        else VersatiaEngine.playerOrNull(name) ?: null.also { messages["command.unknown-player"].send(sender, arg("player", name)) }

    private fun change(
        sender: CommandSender,
        quests: QuestsImpl,
        book: QuestBook,
        messages: Messages,
        words: QuestWords,
        done: String,
        action: (Player, String) -> QuestResult,
    ) {
        book.failure?.let { messages["command.files-failed"].send(sender, arg("error", it)) }
        val player = targetOf(sender, words.player, messages) ?: return
        val id = words.quest
        val result = action(player, id)
        val quest = arg("quest", book[id]?.let { quests.nameOf(it, player) } ?: id)
        val who = arg("player", player)
        val objective = arg("objective", words.objective ?: quests.objective(player, id).orEmpty())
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

    private fun list(sender: CommandSender, quests: QuestsImpl, book: QuestBook, messages: Messages, name: String?) {
        val player = targetOf(sender, name, messages) ?: return
        val runs = quests.runsOf(player) ?: return messages["command.no-owner"].send(sender, arg("player", player))
        if (runs.isEmpty()) return messages["command.list-none"].send(sender, arg("player", player))
        messages["command.list-heading"].send(sender, arg("player", player))
        for ((id, run) in runs.toSortedMap()) {
            val quest = arg("quest", book[id]?.let { quests.nameOf(it, player) } ?: id)
            messages["command.list-${run.status.name.lowercase()}"].send(sender, quest, arg("objective", run.objective))
        }
    }
}
