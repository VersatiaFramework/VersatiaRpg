package dev.versatia.rpg.characters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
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
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.LobbyPlace
import dev.versatia.rpg.characters.config.StartPart
import dev.versatia.rpg.characters.selection.SelectionScreen
import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.rpg.characters.skin.Dressed
import dev.versatia.rpg.characters.skin.Skins
import dev.versatia.text.arg
import org.bukkit.Bukkit

/**
 * `/characters <player>` lists anyone's characters, `/characters delete <player> <class>` deletes one, `/characters start`
 * shows and changes what new characters start with, for every class or one class, `/characters lobby` where players who
 * play no character are sent, `/characters skin refresh <player>` puts a player's skin on again, and the skins of their
 * mannequins in the lobby. Registered only while
 * the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object CharactersCommand {
    const val NAME = "characters"
    const val PERMISSION = "versatia.characters.command.characters"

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
    ) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            subcommand("delete") {
                stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                stringArgument("class") { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                anyExecutor { sender, args ->
                    val name = args["player"] as String
                    val classId = args["class"] as String
                    val target = Bukkit.getOfflinePlayerIfCached(name) ?: return@anyExecutor texts.send(sender, "admin.unknown-player", arg("name", name))
                    val player = arg("player", target.name ?: name)
                    sessions.delete(target, classId)
                        .thenSync { deleted -> texts.send(sender, if (deleted == null) "admin.no-character" else "admin.deleted", player, texts.classArgument(classId)) }
                        .onFailureSync { texts.send(sender, "admin.failed", player, arg("error", it.message ?: it.javaClass.simpleName)) }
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
                        stringArgument("class") { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                        playerExecutor { player, args -> lobbyEditor.setMannequin(player, args["class"] as String) }
                    }
                    subcommand("clear") {
                        stringArgument("class") { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                        anyExecutor { sender, args -> lobbyEditor.clearMannequin(sender, args["class"] as String) }
                    }
                    subcommand("tp") {
                        stringArgument("class") { replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes }) }
                        playerExecutor { player, args -> lobbyEditor.teleportToMannequin(player, args["class"] as String) }
                    }
                }
                anyExecutor { sender, _ -> lobbyEditor.show(sender) }
            }
            subcommand("skin") {
                subcommand("refresh") {
                    stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
                    anyExecutor { sender, args ->
                        val name = args["player"] as String
                        val target = VersatiaEngine.playerOrNull(name) ?: return@anyExecutor texts.send(sender, "skin.offline", arg("name", name))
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
            stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
            anyExecutor { sender, args -> lists.showOf(sender, args["player"] as String) }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
