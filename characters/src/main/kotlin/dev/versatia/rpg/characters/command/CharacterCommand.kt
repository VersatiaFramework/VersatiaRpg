package dev.versatia.rpg.characters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.session.CharacterSessions

/** `/character` lists the player's character slots, `/character play <class>` plays one. Registered only while the CommandAPI plugin is on the server. */
@ConditionalOnPlugin("CommandAPI")
internal object CharacterCommand {
    const val NAME = "character"
    const val PERMISSION = "versatia.characters.command.character"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: CharactersPlugin, sessions: CharacterSessions, lists: CharacterLists, settings: CharacterSettings) = commandAPICommand(NAME, plugin) {
        withPermission(PERMISSION)
        subcommand("play") {
            stringArgument("class") {
                replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes })
            }
            playerExecutor { player, args -> sessions.play(player, args["class"] as String) }
        }
        playerExecutor { player, _ -> lists.showOwn(player) }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
