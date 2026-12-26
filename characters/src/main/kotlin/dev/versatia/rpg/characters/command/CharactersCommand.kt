package dev.versatia.rpg.characters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.ClearResult
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.LobbyPlace
import dev.versatia.rpg.characters.config.MAX_SLOTS
import dev.versatia.rpg.characters.config.StartPart
import dev.versatia.rpg.characters.selection.SelectionScreen
import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.rpg.characters.skin.Dressed
import dev.versatia.rpg.characters.skin.Skins
import dev.versatia.rpg.characters.store.Rosters
import dev.versatia.text.arg
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/characters [player]` lists anyone's characters, `/characters delete [player] <slot>` deletes one, `/characters class [player] <slot> <class>` gives a character a class (an admin may change one it has, and `none` takes it away), `/characters start`
 * shows and changes what new characters start with, for every class or one class, `/characters lobby` where players who
 * play no character are sent, `/characters skin refresh [player]` puts a player's skin on again, and the skins of their
 * mannequins in the lobby. Without a name, the sender is the player. Registered only while
 * the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object CharactersCommand {
    const val NAME = "characters"
    const val PERMISSION = "versatia.characters.command.characters"

    /** The class argument of `/characters class` that takes a character's class away. */
    const val NO_CLASS = "none"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(
        plugin: CharactersPlugin,
        sessions: CharacterSessions,
        lists: CharacterLists,
        editor: StartEditor,
        lobbyEditor: LobbyEditor,
        skins: Skins,
        screen: SelectionScreen,
        settings: CharacterSettings,
        texts: CharacterTexts,
        rosters: Rosters,
    ) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            for (named in listOf(false, true)) subcommand("delete") {
                if (named) stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                integerArgument("slot", 1, MAX_SLOTS) { replaceSuggestions(ArgumentSuggestions.strings { (1..settings.slots).map { it.toString() }.toTypedArray() }) }
                anyExecutor { sender, args ->
                    val slot = args["slot"] as Int
                    val target = targetOf(sender, args["player"] as String?, texts) ?: return@anyExecutor
                    val player = arg("player", target.name ?: target.uniqueId.toString())
                    sessions.delete(target, slot)
                        .thenSync { deleted ->
                            if (deleted == null) texts.send(sender, "admin.no-character-slot", player, arg("slot", slot))
                            else texts.send(sender, "admin.deleted-slot", player, *texts.slotArguments(slot, deleted.classId))
                        }
                        .onFailureSync { texts.send(sender, "admin.failed", player, arg("error", it.message ?: it.javaClass.simpleName)) }
                }
            }
            for (named in listOf(false, true)) subcommand("class") {
                if (named) stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                integerArgument("slot", 1, MAX_SLOTS) { replaceSuggestions(ArgumentSuggestions.strings { (1..settings.slots).map { it.toString() }.toTypedArray() }) }
                stringArgument("class") { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes + NO_CLASS }) }
                anyExecutor { sender, args ->
                    val slot = args["slot"] as Int
                    val classId = args["class"] as String
                    val target = targetOf(sender, args["player"] as String?, texts) ?: return@anyExecutor
                    val player = arg("player", target.name ?: target.uniqueId.toString())
                    rosters.load(target.uniqueId).thenSync { roster ->
                        val character = roster.ofSlot(slot)?.character ?: return@thenSync texts.send(sender, "admin.no-character-slot", player, arg("slot", slot))
                        // The future completes on the server thread
                        if (classId == NO_CLASS) {
                            sessions.clearClass(character).whenComplete { result, error ->
                                val arguments = arrayOf(player, arg("slot", slot))
                                if (error != null) texts.send(sender, "admin.failed", player, arg("error", error.message ?: error.javaClass.simpleName))
                                else texts.send(sender, "admin.class.${if (result == ClearResult.DENIED) "clear-denied" else result.name.lowercase().replace('_', '-')}", *arguments)
                            }
                            return@thenSync
                        }
                        sessions.assignClass(character, classId, admin = true).whenComplete { result, error ->
                            val arguments = arrayOf(player, arg("slot", slot), texts.classArgument(classId), arg("id", classId), arg("classes", settings.classes.joinToString()))
                            if (error != null) texts.send(sender, "admin.failed", player, arg("error", error.message ?: error.javaClass.simpleName))
                            else texts.send(sender, "admin.class.${result.name.lowercase().replace('_', '-')}", *arguments)
                        }
                    }.onFailureSync { texts.send(sender, "admin.failed", player, arg("error", it.message ?: it.javaClass.simpleName)) }
                }
            }
            subcommand("start") {
                for (part in StartPart.entries) subcommand(part.id) {
                    subcommand("set") {
                        stringArgument("class", optional = true) { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                        playerExecutor { player, args -> editor.set(player, part, args["class"] as String?) }
                    }
                    subcommand("clear") {
                        stringArgument("class", optional = true) { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                        anyExecutor { sender, args -> editor.clear(sender, part, args["class"] as String?) }
                    }
                }
                anyExecutor { sender, _ -> editor.show(sender) }
            }
            subcommand("lobby") {
                subcommand("set") {
                    subcommand(LobbyPlace.NEW_ACCOUNTS.id) { playerExecutor { player, _ -> lobbyEditor.set(player, LobbyPlace.NEW_ACCOUNTS) } }
                    playerExecutor { player, _ -> lobbyEditor.set(player, LobbyPlace.LOBBY) }
                }
                subcommand("clear") {
                    subcommand(LobbyPlace.NEW_ACCOUNTS.id) { anyExecutor { sender, _ -> lobbyEditor.clear(sender, LobbyPlace.NEW_ACCOUNTS) } }
                    anyExecutor { sender, _ -> lobbyEditor.clear(sender, LobbyPlace.LOBBY) }
                }
                subcommand("tp") {
                    subcommand(LobbyPlace.NEW_ACCOUNTS.id) { playerExecutor { player, _ -> lobbyEditor.teleport(player, LobbyPlace.NEW_ACCOUNTS) } }
                    playerExecutor { player, _ -> lobbyEditor.teleport(player, LobbyPlace.LOBBY) }
                }
                subcommand("mannequin") {
                    subcommand("set") {
                        integerArgument("slot", 1, MAX_SLOTS)
                        playerExecutor { player, args -> lobbyEditor.setMannequin(player, args["slot"] as Int) }
                    }
                    subcommand("clear") {
                        integerArgument("slot", 1, MAX_SLOTS)
                        anyExecutor { sender, args -> lobbyEditor.clearMannequin(sender, args["slot"] as Int) }
                    }
                    subcommand("tp") {
                        integerArgument("slot", 1, MAX_SLOTS)
                        playerExecutor { player, args -> lobbyEditor.teleportToMannequin(player, args["slot"] as Int) }
                    }
                }
                anyExecutor { sender, _ -> lobbyEditor.show(sender) }
            }
            subcommand("skin") {
                subcommand("refresh") {
                    stringArgument("player", optional = true) { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                    anyExecutor { sender, args ->
                        val name = args["player"] as String?
                        val target = if (name == null) sender as? Player ?: return@anyExecutor texts.send(sender, "admin.who")
                        else VersatiaEngine.playerOrNull(name) ?: return@anyExecutor texts.send(sender, "skin.offline", arg("name", name))
                        val player = arg("player", target)
                        val dressed = skins.refresh(target)
                        screen.refreshLooks(target)
                        when (dressed) {
                            is Dressed.Look -> texts.send(sender, "skin.refreshed", player, arg("look", dressed.look), arg("rank", dressed.rank))
                            is Dressed.Own -> texts.send(sender, "skin.own", player, arg("look", dressed.look))
                            Dressed.Kept -> texts.send(sender, "skin.kept", player)
                        }
                    }
                }
            }
            stringArgument("player", optional = true) { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
            anyExecutor { sender, args -> targetOf(sender, args["player"] as String?, texts)?.let { lists.showOf(sender, it) } }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    /** The player called [name], online or not, or the [sender] without a name; null once the sender was told why there is none. */
    private fun targetOf(sender: CommandSender, name: String?, texts: CharacterTexts): OfflinePlayer? =
        if (name == null) sender as? Player ?: null.also { texts.send(sender, "admin.who") }
        else Bukkit.getOfflinePlayerIfCached(name) ?: null.also { texts.send(sender, "admin.unknown-player", arg("name", name)) }
}
